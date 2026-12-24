package com.example.data.backup

import com.example.audio.AudioCacheManager
import com.example.data.local.AyahEntity
import com.example.data.local.AyahProgressEntity
import com.example.data.local.DailyHistoryEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
import com.example.ui.text.sanitizeLinkingColorHex
import com.example.ui.text.sanitizePersonalHighlightColorHex
import org.json.JSONArray
import org.json.JSONObject

data class BackupAyahProgress(
  val id: Int,
  val isCompleted: Boolean,
  val repetitionCount: Int,
  val lastReviewedTimestamp: Long,
  val isBookmarked: Boolean = false,
  val easeFactor: Float = 2.5f,
  val intervalDays: Int = 0,
  val reviewRepetitions: Int = 0,
  val nextReviewTimestamp: Long = 0L,
  val difficultyLevel: Int = 0
)

data class BackupDailyHistory(
  val dateKey: String,
  val newAyahsCount: Int,
  val reviewedAyahsCount: Int,
  val totalRepetitions: Int
)

data class ValidatedBackup(
  val schemaVersion: Int,
  val themeMode: AppThemeMode,
  val repeatSingleVerseAudio: Boolean,
  val highlightLinkingWords: Boolean = false,
  val linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
  val personalHighlightsEnabled: Boolean = true,
  val personalHighlightColorHex: String = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
  val personalWordHighlights: Map<String, String> = emptyMap(),
  val settings: UserSettingsEntity,
  val progress: List<BackupAyahProgress>,
  val dailyHistory: List<BackupDailyHistory> = emptyList(),
  val hasDailyHistoryField: Boolean = false
)

sealed class BackupImportResult {
  data class Success(val backup: ValidatedBackup) : BackupImportResult()
  data class Error(val message: String) : BackupImportResult()
}

/**
 * Credential-free JSON backup/restore serializer & validator.
 * Exports schemaVersion = 3 while remaining 100% backward compatible with v1 and v2 backups.
 */
object BackupManager {

  const val SCHEMA_VERSION = 3
  const val MAX_BACKUP_BYTES = 4 * 1024 * 1024 // 4 MB sanity limit

  private val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

  private val ALLOWED_RECITERS = setOf(
    "Husary_128kbps",
    "Husary_Muallim_128kbps",
    "Alafasy_128kbps",
    "Abdul_Basit_Murattal_192kbps",
    "Minshawy_Murattal_128kbps"
  )

  fun exportToJson(
    settings: UserSettingsEntity,
    themeMode: AppThemeMode,
    repeatSingleVerseAudio: Boolean,
    allAyahs: List<AyahEntity>,
    highlightLinkingWords: Boolean = false,
    linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
    progressEntities: List<AyahProgressEntity> = emptyList(),
    dailyHistoryEntities: List<DailyHistoryEntity> = emptyList(),
    personalHighlightsEnabled: Boolean = true,
    personalHighlightColorHex: String = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
    personalWordHighlights: Map<String, String> = emptyMap()
  ): String {
    val root = JSONObject().apply {
      put("format", "quran_memorizer_backup")
      put("schemaVersion", SCHEMA_VERSION)
      put("exportedAtMs", System.currentTimeMillis())

      put("preferences", JSONObject().apply {
        put("themeMode", themeMode.name)
        put("repeatSingleVerseAudio", repeatSingleVerseAudio)
        put("highlightLinkingWords", highlightLinkingWords)
        put("linkingWordsColorHex", sanitizeLinkingColorHex(linkingWordsColorHex))
        put("personalHighlightsEnabled", personalHighlightsEnabled)
        put("personalHighlightColorHex", sanitizePersonalHighlightColorHex(personalHighlightColorHex))
      })

      val personalHighlightsObj = JSONObject()
      ThemePreferences.sanitizePersonalHighlightsMap(personalWordHighlights).forEach { (key, hex) ->
        personalHighlightsObj.put(key, hex)
      }
      put("personalWordHighlights", personalHighlightsObj)

      put("settings", JSONObject().apply {
        put("currentAyahId", settings.currentAyahId.coerceIn(1, 6236))
        put("unlockDisplayEnabled", settings.unlockDisplayEnabled)
        put("cooldownMinutes", settings.cooldownMinutes.coerceIn(0, 1440))
        put("selectedReciter", if (settings.selectedReciter in ALLOWED_RECITERS) settings.selectedReciter else "Husary_128kbps")
        put("autoPlayAudioOnUnlock", settings.autoPlayAudioOnUnlock)
        put("arabicFontSizeSp", settings.arabicFontSizeSp.coerceIn(10, 54))
        put("showTranslation", settings.showTranslation)
        put("showTransliteration", settings.showTransliteration)
        put("repeatCountGoal", settings.repeatCountGoal.coerceIn(1, 50))
        put("offlineAudioCacheEnabled", settings.offlineAudioCacheEnabled)
        put("versesCount", settings.versesCount.coerceIn(1, 10))
        put("verseJumpStep", settings.verseJumpStep.coerceIn(1, settings.versesCount.coerceIn(1, 10)))
        put("cacheLimitMb", settings.cacheLimitMb.coerceIn(AudioCacheManager.MIN_CACHE_LIMIT_MB, AudioCacheManager.MAX_CACHE_LIMIT_MB))
        put("recitationPauseSeconds", settings.recitationPauseSeconds.coerceIn(0, 10))
        put("blockRepeatCount", settings.blockRepeatCount.coerceIn(1, 10))
        put("wordHidePercent", settings.wordHidePercent.coerceIn(10, 100))
        put("dailyNewTarget", settings.dailyNewTarget.coerceIn(1, 100))
        put("dailyReviewTarget", settings.dailyReviewTarget.coerceIn(1, 200))
        put("quietHoursEnabled", settings.quietHoursEnabled)
        put("quietHoursStartMinutes", settings.quietHoursStartMinutes.coerceIn(0, 1439))
        put("quietHoursEndMinutes", settings.quietHoursEndMinutes.coerceIn(0, 1439))
      })

      val progressArray = JSONArray()
      if (progressEntities.isNotEmpty()) {
        progressEntities
          .filter { it.isCompleted || it.repetitionCount > 0 || it.lastReviewedTimestamp > 0L || it.isBookmarked }
          .forEach { p ->
            progressArray.put(
              JSONObject().apply {
                put("id", p.ayahId)
                put("isCompleted", p.isCompleted)
                put("repetitionCount", p.repetitionCount.coerceAtLeast(0))
                put("lastReviewedTimestamp", p.lastReviewedTimestamp.coerceAtLeast(0L))
                put("isBookmarked", p.isBookmarked)
                put("easeFactor", p.easeFactor.coerceIn(1.3f, 3.5f).toDouble())
                put("intervalDays", p.intervalDays.coerceIn(0, 365))
                put("reviewRepetitions", p.reviewRepetitions.coerceAtLeast(0))
                put("nextReviewTimestamp", p.nextReviewTimestamp.coerceAtLeast(0L))
                put("difficultyLevel", p.difficultyLevel.coerceIn(0, 2))
              }
            )
          }
      } else {
        allAyahs
          .filter { it.isCompleted || it.repetitionCount > 0 || it.lastReviewedTimestamp > 0L }
          .forEach { ayah ->
            progressArray.put(
              JSONObject().apply {
                put("id", ayah.id)
                put("isCompleted", ayah.isCompleted)
                put("repetitionCount", ayah.repetitionCount.coerceAtLeast(0))
                put("lastReviewedTimestamp", ayah.lastReviewedTimestamp.coerceAtLeast(0L))
              }
            )
          }
      }
      put("progress", progressArray)

      val historyArray = JSONArray()
      dailyHistoryEntities
        .filter { DATE_KEY_REGEX.matches(it.dateKey) }
        .forEach { h ->
          historyArray.put(
            JSONObject().apply {
              put("dateKey", h.dateKey)
              put("newAyahsCount", h.newAyahsCount.coerceAtLeast(0))
              put("reviewedAyahsCount", h.reviewedAyahsCount.coerceAtLeast(0))
              put("totalRepetitions", h.totalRepetitions.coerceAtLeast(0))
            }
          )
        }
      put("dailyHistory", historyArray)
    }

    return root.toString(2)
  }

  fun parseAndValidate(rawJson: String): BackupImportResult {
    if (rawJson.isBlank()) {
      return BackupImportResult.Error("Backup file is empty.")
    }
    if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
      return BackupImportResult.Error("Backup file exceeds the 4 MB limit.")
    }

    return try {
      val root = JSONObject(rawJson)
      val format = root.optString("format", "")
      if (format != "quran_memorizer_backup") {
        return BackupImportResult.Error("Invalid backup file format.")
      }

      val schemaVersion = root.optInt("schemaVersion", -1)
      if (schemaVersion !in 1..SCHEMA_VERSION) {
        return BackupImportResult.Error("Unsupported backup version: $schemaVersion.")
      }

      val prefsObj = root.optJSONObject("preferences")
      val themeMode = AppThemeMode.fromString(prefsObj?.optString("themeMode"))
      val repeatSingle = prefsObj?.optBoolean("repeatSingleVerseAudio", false) ?: false
      val highlightLinking = prefsObj?.optBoolean("highlightLinkingWords", false) ?: false
      val linkingColorHex = sanitizeLinkingColorHex(
        prefsObj?.optString("linkingWordsColorHex", DEFAULT_LINKING_WORDS_COLOR_HEX)
      )
      val personalHighlightsEnabled = prefsObj?.optBoolean("personalHighlightsEnabled", true) ?: true
      val personalHighlightColorHex = sanitizePersonalHighlightColorHex(
        prefsObj?.optString("personalHighlightColorHex", DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX)
      )

      val personalHighlightsObj = root.optJSONObject("personalWordHighlights")
      val personalHighlightsMap = linkedMapOf<String, String>()
      if (personalHighlightsObj != null) {
        val keys = personalHighlightsObj.keys()
        while (keys.hasNext()) {
          val key = keys.next()
          val hex = personalHighlightsObj.optString(key, "")
          if (ThemePreferences.isValidPersonalHighlightKey(key) && hex.isNotBlank()) {
            personalHighlightsMap[key] = sanitizePersonalHighlightColorHex(hex)
          }
        }
      }

      val settingsObj = root.optJSONObject("settings")
        ?: return BackupImportResult.Error("Backup is missing settings data.")

      val versesCount = settingsObj.optInt("versesCount", 1).coerceIn(1, 10)
      val verseJumpStep = settingsObj.optInt("verseJumpStep", 1).coerceIn(1, versesCount)
      val reciterRaw = settingsObj.optString("selectedReciter", "Husary_128kbps")
      val reciter = if (reciterRaw in ALLOWED_RECITERS) reciterRaw else "Husary_128kbps"

      val settings = UserSettingsEntity(
        id = 1,
        currentAyahId = settingsObj.optInt("currentAyahId", 1).coerceIn(1, 6236),
        unlockDisplayEnabled = settingsObj.optBoolean("unlockDisplayEnabled", true),
        cooldownMinutes = settingsObj.optInt("cooldownMinutes", 5).coerceIn(0, 1440),
        lastUnlockTriggeredTimestamp = 0L,
        selectedReciter = reciter,
        autoPlayAudioOnUnlock = settingsObj.optBoolean("autoPlayAudioOnUnlock", false),
        arabicFontSizeSp = settingsObj.optInt("arabicFontSizeSp", 30).coerceIn(10, 54),
        showTranslation = settingsObj.optBoolean("showTranslation", true),
        showTransliteration = settingsObj.optBoolean("showTransliteration", false),
        repeatCountGoal = settingsObj.optInt("repeatCountGoal", 5).coerceIn(1, 50),
        offlineAudioCacheEnabled = settingsObj.optBoolean("offlineAudioCacheEnabled", true),
        themeDimMode = false,
        versesCount = versesCount,
        verseJumpStep = verseJumpStep,
        cacheLimitMb = settingsObj.optInt("cacheLimitMb", AudioCacheManager.DEFAULT_CACHE_LIMIT_MB)
          .coerceIn(AudioCacheManager.MIN_CACHE_LIMIT_MB, AudioCacheManager.MAX_CACHE_LIMIT_MB),
        recitationPauseSeconds = settingsObj.optInt("recitationPauseSeconds", 0).coerceIn(0, 10),
        blockRepeatCount = settingsObj.optInt("blockRepeatCount", 1).coerceIn(1, 10),
        wordHidePercent = settingsObj.optInt("wordHidePercent", 40).coerceIn(10, 100),
        dailyNewTarget = settingsObj.optInt("dailyNewTarget", 5).coerceIn(1, 100),
        dailyReviewTarget = settingsObj.optInt("dailyReviewTarget", 10).coerceIn(1, 200),
        quietHoursEnabled = settingsObj.optBoolean("quietHoursEnabled", false),
        quietHoursStartMinutes = settingsObj.optInt("quietHoursStartMinutes", 22 * 60).coerceIn(0, 1439),
        quietHoursEndMinutes = settingsObj.optInt("quietHoursEndMinutes", 6 * 60).coerceIn(0, 1439)
      )

      val progressList = mutableListOf<BackupAyahProgress>()
      val progressArray = root.optJSONArray("progress")
      if (progressArray != null) {
        if (progressArray.length() > 6236) {
          return BackupImportResult.Error("Backup contains too many progress records.")
        }
        for (i in 0 until progressArray.length()) {
          val item = progressArray.optJSONObject(i) ?: continue
          val id = item.optInt("id", -1)
          if (id !in 1..6236) {
            return BackupImportResult.Error("Invalid ayah ID in backup: $id.")
          }
          val reps = item.optInt("repetitionCount", 0)
          if (reps < 0 || reps > 100_000) {
            return BackupImportResult.Error("Invalid repetition count for ayah $id.")
          }
          progressList.add(
            BackupAyahProgress(
              id = id,
              isCompleted = item.optBoolean("isCompleted", false),
              repetitionCount = reps,
              lastReviewedTimestamp = item.optLong("lastReviewedTimestamp", 0L).coerceAtLeast(0L),
              isBookmarked = item.optBoolean("isBookmarked", false),
              easeFactor = item.optDouble("easeFactor", 2.5).toFloat().coerceIn(1.3f, 3.5f),
              intervalDays = item.optInt("intervalDays", 0).coerceIn(0, 365),
              reviewRepetitions = item.optInt("reviewRepetitions", 0).coerceAtLeast(0),
              nextReviewTimestamp = item.optLong("nextReviewTimestamp", 0L).coerceAtLeast(0L),
              difficultyLevel = item.optInt("difficultyLevel", 0).coerceIn(0, 2)
            )
          )
        }
      }

      val hasDailyHistory = root.has("dailyHistory")
      val historyList = mutableListOf<BackupDailyHistory>()
      val historyArray = root.optJSONArray("dailyHistory")
      if (historyArray != null) {
        val maxEntries = 3650
        val count = minOf(historyArray.length(), maxEntries)
        for (i in 0 until count) {
          val item = historyArray.optJSONObject(i) ?: continue
          val dateKey = item.optString("dateKey", "")
          if (!DATE_KEY_REGEX.matches(dateKey)) continue
          historyList.add(
            BackupDailyHistory(
              dateKey = dateKey,
              newAyahsCount = item.optInt("newAyahsCount", 0).coerceAtLeast(0),
              reviewedAyahsCount = item.optInt("reviewedAyahsCount", 0).coerceAtLeast(0),
              totalRepetitions = item.optInt("totalRepetitions", 0).coerceAtLeast(0)
            )
          )
        }
      }

      BackupImportResult.Success(
        ValidatedBackup(
          schemaVersion = schemaVersion,
          themeMode = themeMode,
          repeatSingleVerseAudio = repeatSingle,
          highlightLinkingWords = highlightLinking,
          linkingWordsColorHex = linkingColorHex,
          personalHighlightsEnabled = personalHighlightsEnabled,
          personalHighlightColorHex = personalHighlightColorHex,
          personalWordHighlights = personalHighlightsMap,
          settings = settings,
          progress = progressList,
          dailyHistory = historyList,
          hasDailyHistoryField = hasDailyHistory
        )
      )
    } catch (e: Exception) {
      BackupImportResult.Error("Could not parse backup JSON: ${e.localizedMessage ?: "Invalid JSON"}")
    }
  }
}
