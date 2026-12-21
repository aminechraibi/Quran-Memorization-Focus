package com.example.diagnostics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LogLevel { WARNING, ERROR, CRASH }

data class DiagnosticLogEntry(
  val key: String,
  val level: LogLevel,
  val tag: String,
  val message: String,
  val stackTrace: String,
  val firstTimestampMs: Long,
  val lastTimestampMs: Long,
  val count: Int
)

data class DiagnosticsSummary(
  val entryCount: Int = 0,
  val totalOccurrences: Int = 0,
  val sizeBytes: Long = 0L,
  val formattedReport: String = "No warnings, errors, or crashes recorded."
)

/**
 * Lightweight, persistent, asynchronous local diagnostics logger.
 * - Strict 500 KB storage cap with automatic oldest-entry eviction.
 * - Deduplicates recurring issues using occurrence counts and first/last timestamps.
 * - Scrubs potential credentials/tokens before persistence.
 * - Never logs personal user data.
 */
object AppLogger {

  const val MAX_LOG_SIZE_BYTES = 500L * 1024L // Strict 500 KB limit
  private const val LOG_DIR = "diagnostics"
  private const val LOG_FILE = "app_diagnostics.json"
  private const val MAX_STACK_TRACE_CHARS = 3000
  private const val MAX_MESSAGE_CHARS = 600

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mutex = Mutex()

  private var appContext: Context? = null
  private var logFile: File? = null
  private var entries: MutableList<DiagnosticLogEntry> = mutableListOf()
  private var initialized = false

  private val _summaryFlow = MutableStateFlow(DiagnosticsSummary())
  val summaryFlow: StateFlow<DiagnosticsSummary> = _summaryFlow.asStateFlow()

  private val secretPatterns = listOf(
    Regex("AIza[0-9A-Za-z\\-_]{20,}"),
    Regex("(?i)(api[_-]?key|secret|token|password|authorization)\\s*[:=]\\s*['\"]?[^\\s'\",;}]+"),
    Regex("(?i)bearer\\s+[A-Za-z0-9\\-._~+/]+=*"),
    Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z ]*PRIVATE KEY-----")
  )

  @Volatile
  private var crashHandlerInstalled = false

  fun init(context: Context) {
    if (initialized && appContext != null) return
    val ctx = context.applicationContext
    appContext = ctx
    val dir = File(ctx.filesDir, LOG_DIR)
    if (!dir.exists()) dir.mkdirs()
    logFile = File(dir, LOG_FILE)
    initialized = true

    installCrashHandler()
    scope.launch {
      mutex.withLock {
        loadFromDiskLocked()
        publishSummaryLocked()
      }
    }
  }

  private fun installCrashHandler() {
    if (crashHandlerInstalled) return
    crashHandlerInstalled = true
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      try {
        recordSync(
          level = LogLevel.CRASH,
          tag = "UncaughtException",
          message = "Thread '${thread.name}': ${throwable.message ?: throwable.javaClass.simpleName}",
          throwable = throwable
        )
      } catch (_: Throwable) {
        // Never block process termination if logging fails
      } finally {
        previousHandler?.uncaughtException(thread, throwable)
      }
    }
  }

  fun warn(tag: String, message: String, throwable: Throwable? = null) {
    enqueue(LogLevel.WARNING, tag, message, throwable)
  }

  fun error(tag: String, message: String, throwable: Throwable? = null) {
    enqueue(LogLevel.ERROR, tag, message, throwable)
  }

  private fun enqueue(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
    if (!initialized) return
    val now = System.currentTimeMillis()
    val cleanMsg = sanitize(message).take(MAX_MESSAGE_CHARS)
    val cleanTag = sanitize(tag).take(64)
    val stack = throwable?.let { formatStackTrace(it) } ?: ""

    scope.launch {
      mutex.withLock {
        upsertEntryLocked(level, cleanTag, cleanMsg, stack, now)
        persistLocked()
        publishSummaryLocked()
      }
    }
  }

  private fun recordSync(level: LogLevel, tag: String, message: String, throwable: Throwable?) {
    val now = System.currentTimeMillis()
    val cleanMsg = sanitize(message).take(MAX_MESSAGE_CHARS)
    val cleanTag = sanitize(tag).take(64)
    val stack = throwable?.let { formatStackTrace(it) } ?: ""
    synchronized(this) {
      if (logFile == null) {
        val ctx = appContext ?: return
        val dir = File(ctx.filesDir, LOG_DIR)
        if (!dir.exists()) dir.mkdirs()
        logFile = File(dir, LOG_FILE)
      }
      loadFromDiskLocked()
      upsertEntryLocked(level, cleanTag, cleanMsg, stack, now)
      persistLocked()
      publishSummaryLocked()
    }
  }

  suspend fun clearLogs() {
    mutex.withLock {
      entries.clear()
      try {
        logFile?.delete()
      } catch (_: Exception) {
      }
      publishSummaryLocked()
    }
  }

  fun getFormattedReportNow(): String = _summaryFlow.value.formattedReport

  internal fun sanitize(input: String): String {
    var result = input
    for (pattern in secretPatterns) {
      result = pattern.replace(result, "[REDACTED]")
    }
    return result
  }

  internal fun buildDedupKey(level: LogLevel, tag: String, message: String): String {
    val normalized = message
      .replace(Regex("\\b\\d{6,}\\b"), "<num>")
      .replace(Regex("0x[0-9a-fA-F]+"), "<hex>")
      .trim()
      .lowercase(Locale.US)
    return "${level.name}|$tag|$normalized"
  }

  internal fun upsertEntryIntoList(
    list: MutableList<DiagnosticLogEntry>,
    level: LogLevel,
    tag: String,
    message: String,
    stackTrace: String,
    timestampMs: Long
  ) {
    val key = buildDedupKey(level, tag, message)
    val existingIndex = list.indexOfFirst { it.key == key }
    if (existingIndex >= 0) {
      val existing = list[existingIndex]
      list[existingIndex] = existing.copy(
        lastTimestampMs = maxOf(existing.lastTimestampMs, timestampMs),
        count = existing.count + 1,
        stackTrace = if (stackTrace.isNotBlank()) stackTrace else existing.stackTrace
      )
    } else {
      list.add(
        DiagnosticLogEntry(
          key = key,
          level = level,
          tag = tag,
          message = message,
          stackTrace = stackTrace,
          firstTimestampMs = timestampMs,
          lastTimestampMs = timestampMs,
          count = 1
        )
      )
    }
  }

  private fun upsertEntryLocked(
    level: LogLevel,
    tag: String,
    message: String,
    stackTrace: String,
    timestampMs: Long
  ) {
    upsertEntryIntoList(entries, level, tag, message, stackTrace, timestampMs)
  }

  private fun serializeLocked(): ByteArray {
    val array = JSONArray()
    entries.forEach { entry ->
      array.put(
        JSONObject().apply {
          put("key", entry.key)
          put("level", entry.level.name)
          put("tag", entry.tag)
          put("message", entry.message)
          put("stackTrace", entry.stackTrace)
          put("firstTimestampMs", entry.firstTimestampMs)
          put("lastTimestampMs", entry.lastTimestampMs)
          put("count", entry.count)
        }
      )
    }
    return array.toString().toByteArray(Charsets.UTF_8)
  }

  private fun persistLocked() {
    val file = logFile ?: return
    // Enforce strict 500 KB cap by evicting oldest entries first (by lastTimestampMs)
    var bytes = serializeLocked()
    while (bytes.size > MAX_LOG_SIZE_BYTES && entries.isNotEmpty()) {
      val oldestIdx = entries.indices.minByOrNull { entries[it].lastTimestampMs } ?: 0
      entries.removeAt(oldestIdx)
      bytes = serializeLocked()
    }
    try {
      file.parentFile?.let { if (!it.exists()) it.mkdirs() }
      file.writeBytes(bytes)
    } catch (_: Exception) {
    }
  }

  private fun loadFromDiskLocked() {
    val file = logFile ?: return
    if (!file.exists()) {
      entries.clear()
      return
    }
    try {
      val raw = file.readText(Charsets.UTF_8)
      if (raw.isBlank()) {
        entries.clear()
        return
      }
      val array = JSONArray(raw)
      val loaded = mutableListOf<DiagnosticLogEntry>()
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val level = try {
          LogLevel.valueOf(obj.optString("level", LogLevel.ERROR.name))
        } catch (_: Exception) {
          LogLevel.ERROR
        }
        val tag = obj.optString("tag", "App")
        val msg = obj.optString("message", "")
        loaded.add(
          DiagnosticLogEntry(
            key = obj.optString("key", buildDedupKey(level, tag, msg)),
            level = level,
            tag = tag,
            message = msg,
            stackTrace = obj.optString("stackTrace", ""),
            firstTimestampMs = obj.optLong("firstTimestampMs", 0L),
            lastTimestampMs = obj.optLong("lastTimestampMs", 0L),
            count = obj.optInt("count", 1).coerceAtLeast(1)
          )
        )
      }
      entries = loaded
    } catch (_: Exception) {
      entries.clear()
    }
  }

  private fun publishSummaryLocked() {
    val sizeBytes = logFile?.takeIf { it.exists() }?.length() ?: 0L
    val totalOccurrences = entries.sumOf { it.count }
    val report = formatReport(entries, appContext, sizeBytes)
    _summaryFlow.value = DiagnosticsSummary(
      entryCount = entries.size,
      totalOccurrences = totalOccurrences,
      sizeBytes = sizeBytes,
      formattedReport = report
    )
  }

  private fun formatStackTrace(throwable: Throwable): String {
    val sw = StringWriter()
    PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
    return sanitize(sw.toString()).take(MAX_STACK_TRACE_CHARS)
  }

  private fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return "unknown"
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(ms))
  }

  private fun getAppVersionInfo(context: Context?): Pair<String, Long> {
    if (context == null) return "unknown" to 0L
    return try {
      val pm = context.packageManager
      val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
      }
      val vName = pkgInfo.versionName ?: "unknown"
      val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        pkgInfo.versionCode.toLong()
      }
      vName to vCode
    } catch (_: Exception) {
      "unknown" to 0L
    }
  }

  fun formatReport(
    entriesList: List<DiagnosticLogEntry>,
    context: Context?,
    sizeBytes: Long
  ): String {
    val (versionName, versionCode) = getAppVersionInfo(context)
    val sb = StringBuilder()
    sb.appendLine("=== Quran Memorizer Diagnostics ===")
    sb.appendLine("Generated: ${formatTimestamp(System.currentTimeMillis())}")
    sb.appendLine("App Version: $versionName (build $versionCode)")
    sb.appendLine("Android: API ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE ?: "unknown"})")
    sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    sb.appendLine("Log Size: ${sizeBytes} B / ${MAX_LOG_SIZE_BYTES} B (limit 500 KB)")
    sb.appendLine("Unique Issues: ${entriesList.size}")
    sb.appendLine()

    if (entriesList.isEmpty()) {
      sb.appendLine("No warnings, errors, or crashes recorded.")
      return sb.toString()
    }

    entriesList.sortedByDescending { it.lastTimestampMs }.forEachIndexed { idx, entry ->
      sb.appendLine("[${idx + 1}] ${entry.level.name} | ${entry.tag} | occurrences=${entry.count}")
      sb.appendLine("First: ${formatTimestamp(entry.firstTimestampMs)}")
      sb.appendLine("Last : ${formatTimestamp(entry.lastTimestampMs)}")
      sb.appendLine("Msg  : ${entry.message}")
      if (entry.stackTrace.isNotBlank()) {
        sb.appendLine("Stack:")
        sb.appendLine(entry.stackTrace.trimEnd())
      }
      sb.appendLine("---")
    }
    return sb.toString()
  }
}
