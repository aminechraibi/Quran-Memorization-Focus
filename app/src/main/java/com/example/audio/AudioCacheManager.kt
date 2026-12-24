package com.example.audio

import android.content.Context
import com.example.diagnostics.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

class AudioCacheManager(
  private val context: Context,
  private val client: OkHttpClient = defaultOkHttpClient()
) {

  private val audioCacheDir: File by lazy {
    File(context.cacheDir, "quran_audio").apply {
      if (!exists()) mkdirs()
    }
  }

  private val cacheMutex = Mutex()
  private val inFlightKeys = mutableSetOf<String>()

  @Volatile
  private var maxCacheBytes: Long = DEFAULT_CACHE_LIMIT_MB * BYTES_PER_MB

  fun setCacheLimitMb(limitMb: Int) {
    val clamped = limitMb.coerceIn(MIN_CACHE_LIMIT_MB, MAX_CACHE_LIMIT_MB)
    maxCacheBytes = clamped * BYTES_PER_MB
  }

  fun getCacheLimitMb(): Int = (maxCacheBytes / BYTES_PER_MB).toInt()

  private fun getFileNameForAyah(surah: Int, ayah: Int, reciter: String): String {
    val safeReciter = reciter.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
    return "${safeReciter}_${String.format(Locale.US, "%03d", surah)}_${String.format(Locale.US, "%03d", ayah)}.mp3"
  }

  fun getCachedAudioFile(surah: Int, ayah: Int, reciter: String): File? {
    val file = File(audioCacheDir, getFileNameForAyah(surah, ayah, reciter))
    if (file.exists() && isValidAudioFile(file)) {
      file.setLastModified(System.currentTimeMillis())
      return file
    }
    if (file.exists()) {
      // Remove corrupt leftover file so it can be cleanly re-downloaded
      file.delete()
    }
    return null
  }

  fun isAudioCached(surah: Int, ayah: Int, reciter: String): Boolean {
    return getCachedAudioFile(surah, ayah, reciter) != null
  }

  /**
   * Atomically downloads an MP3 to a temporary file, validates HTTP status, content type,
   * minimum size, and MP3 header signature, then renames it into place and enforces the
   * configured LRU cache limit.
   */
  suspend fun cacheAudioForAyah(surah: Int, ayah: Int, reciter: String, url: String): Boolean =
    withContext(Dispatchers.IO) {
      val fileName = getFileNameForAyah(surah, ayah, reciter)
      val targetFile = File(audioCacheDir, fileName)
      if (targetFile.exists() && isValidAudioFile(targetFile)) {
        targetFile.setLastModified(System.currentTimeMillis())
        return@withContext true
      }

      val acquired = cacheMutex.withLock {
        if (fileName in inFlightKeys) false else {
          inFlightKeys.add(fileName)
          true
        }
      }
      if (!acquired) return@withContext false

      val tempFile = File(audioCacheDir, "$fileName.tmp")
      try {
        if (tempFile.exists()) tempFile.delete()

        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            AppLogger.warn("AudioCacheManager", "HTTP ${response.code} caching $surah:$ayah ($reciter)")
            return@withContext false
          }

          val contentType = response.header("Content-Type")?.lowercase(Locale.US).orEmpty()
          if (contentType.contains("text/html") || contentType.contains("application/json")) {
            AppLogger.warn("AudioCacheManager", "Rejected non-audio Content-Type '$contentType' for $surah:$ayah")
            return@withContext false
          }

          val body = response.body ?: return@withContext false
          body.byteStream().use { input ->
            FileOutputStream(tempFile).use { output ->
              input.copyTo(output, bufferSize = 16 * 1024)
              output.fd.sync()
            }
          }
        }

        if (!isValidAudioFile(tempFile)) {
          AppLogger.warn("AudioCacheManager", "Downloaded audio failed validation for $surah:$ayah ($reciter)")
          tempFile.delete()
          return@withContext false
        }

        // Atomic replace on same directory/filesystem
        if (targetFile.exists()) {
          targetFile.delete()
        }
        val renamed = tempFile.renameTo(targetFile)
        if (!renamed) {
          tempFile.copyTo(targetFile, overwrite = true)
          tempFile.delete()
        }
        targetFile.setLastModified(System.currentTimeMillis())
        evictIfOverLimit()
        true
      } catch (e: Exception) {
        if (tempFile.exists()) tempFile.delete()
        AppLogger.warn("AudioCacheManager", "Failed to cache audio for $surah:$ayah ($reciter)", e)
        false
      } finally {
        cacheMutex.withLock {
          inFlightKeys.remove(fileName)
        }
      }
    }

  /**
   * Removes orphaned temporary files and trims oldest MP3s until total size <= maxCacheBytes.
   */
  fun evictIfOverLimit(limitMb: Int? = null) {
    if (limitMb != null) setCacheLimitMb(limitMb)
    val files = audioCacheDir.listFiles() ?: return
    val mp3Files = mutableListOf<File>()
    for (file in files) {
      if (file.name.endsWith(".tmp")) {
        file.delete()
      } else if (file.isFile) {
        mp3Files.add(file)
      }
    }

    var totalBytes = mp3Files.sumOf { it.length() }
    if (totalBytes <= maxCacheBytes) return

    mp3Files.sortBy { it.lastModified() }
    for (file in mp3Files) {
      if (totalBytes <= maxCacheBytes) break
      val len = file.length()
      if (file.delete()) {
        totalBytes -= len
      }
    }
  }

  fun getCacheSizeBytes(): Long {
    var size = 0L
    audioCacheDir.listFiles()?.forEach { file ->
      if (file.isFile && !file.name.endsWith(".tmp")) {
        size += file.length()
      }
    }
    return size
  }

  fun getCacheSizeFormatted(): String {
    val bytes = getCacheSizeBytes()
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.2f MB", mb)
  }

  fun getCachedFilesCount(): Int {
    return audioCacheDir.listFiles()?.count { it.isFile && !it.name.endsWith(".tmp") } ?: 0
  }

  fun clearAudioCache(): Boolean {
    return try {
      audioCacheDir.listFiles()?.forEach { it.delete() }
      true
    } catch (e: Exception) {
      AppLogger.warn("AudioCacheManager", "Failed clearing audio cache", e)
      false
    }
  }

  companion object {
    const val MIN_CACHE_LIMIT_MB = 20
    const val MAX_CACHE_LIMIT_MB = 500
    const val DEFAULT_CACHE_LIMIT_MB = 100
    private const val BYTES_PER_MB = 1024L * 1024L
    private const val MIN_VALID_MP3_BYTES = 1024L

    internal fun isValidMp3Header(header: ByteArray, bytesRead: Int): Boolean {
      if (bytesRead < 3) return false
      // ID3v2 tag header ("ID3")
      if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
        return true
      }
      // MPEG audio frame sync: 11 set bits (0xFF followed by 0xE0..0xFF)
      val b0 = header[0].toInt() and 0xFF
      val b1 = header[1].toInt() and 0xFF
      return b0 == 0xFF && (b1 and 0xE0) == 0xE0
    }

    internal fun isValidAudioFile(file: File): Boolean {
      if (!file.exists() || !file.isFile || file.length() < MIN_VALID_MP3_BYTES) return false
      return try {
        val header = ByteArray(4)
        val read = file.inputStream().use { it.read(header) }
        isValidMp3Header(header, read)
      } catch (_: Exception) {
        false
      }
    }

    private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }
}
