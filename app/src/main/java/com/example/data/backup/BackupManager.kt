package com.example.data.backup

import com.example.data.local.AyahEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import org.json.JSONArray
import org.json.JSONObject

data class BackupAyahProgress(
  val id: Int,
  val isCompleted: Boolean,
  val repetitionCount: Int,
  val lastReviewedTimestamp: Long
)

data class ValidatedBackup(
  val schemaVersion: Int,
  val themeMode: AppThemeMode,
  val repeatSingleVerseAudio: Boolean,
  val settings: UserSettingsEntity,
  val progress: List<BackupAyahProgress>
)

sealed class BackupImportResult {
  data class Success(val backup: ValidatedBackup) : BackupImportResult()
  data class Error(val message: String) : BackupImportResult()
}

/**
 * Credential-free JSON backup/restore serializer & validator.
 * Uses Android's built-in org.json to avoid unnecessary dependencies.
 */
object BackupManager {

  const val SCHEMA_VERSION = 1
  const val MAX_BACKUP_BYTES = 2 * 1024 * 1024 // 2 MB sanity limit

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
    allAyahs: List<AyahEntity>
  ): String {
    val root = JSONObject().apply {
      put("format", "quran_memorizer_backup")
      put("schemaVersion", SCHEMA_VERSION)
      put("exportedAtMs", System.currentTimeMillis())

      put("preferences", JSONObject().apply {
        put("themeMode", themeMode.name)
        put("repeatSingleVerseAudio", repeatSingleVerseAudio)
      })

      put("settings", JSONObject().apply {
        put("currentAyahId", settings.currentAyahId.coerceIn(1, 6236))
        put("unlockDisplayEnabled", settings.unlockDisplayEnabled)
        put("cooldownMinutes", settings.cooldownMinutes.coerceIn(0, 1440))
        put("selectedReciter", if (settings.selectedReciter in ALLOWED_RECITERS) settings.selectedReciter else "Husary_128kbps")
        put("autoPlayAudioOnUnlock", settings.autoPlayAudioOnUnlock)
        put("arabicFontSizeSp", settings.arabicFontSizeSp.coerceIn(18, 54))
        put("showTranslation", settings.showTranslation)
        put("showTransliteration", settings.showTransliteration)
        put("repeatCountGoal", settings.repeatCountGoal.coerceIn(1, 50))
        put("offlineAudioCacheEnabled", settings.offlineAudioCacheEnabled)
        put("versesCount", settings.versesCount.coerceIn(1, 10))
        put("verseJumpStep", settings.verseJumpStep.coerceIn(1, settings.versesCount.coerceIn(1, 10)))
      })

      val progressArray = JSONArray()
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
      put("progress", progressArray)
    }

    return root.toString(2)
  }

  fun parseAndValidate(rawJson: String): BackupImportResult {
    if (rawJson.isBlank()) {
      return BackupImportResult.Error("Backup file is empty.")
    }
    if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
      return BackupImportResult.Error("Backup file exceeds the 2 MB limit.")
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
        arabicFontSizeSp = settingsObj.optInt("arabicFontSizeSp", 30).coerceIn(18, 54),
        showTranslation = settingsObj.optBoolean("showTranslation", true),
        showTransliteration = settingsObj.optBoolean("showTransliteration", false),
        repeatCountGoal = settingsObj.optInt("repeatCountGoal", 5).coerceIn(1, 50),
        offlineAudioCacheEnabled = settingsObj.optBoolean("offlineAudioCacheEnabled", true),
        themeDimMode = false,
        versesCount = versesCount,
        verseJumpStep = verseJumpStep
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
              lastReviewedTimestamp = item.optLong("lastReviewedTimestamp", 0L).coerceAtLeast(0L)
            )
          )
        }
      }

      BackupImportResult.Success(
        ValidatedBackup(
          schemaVersion = schemaVersion,
          themeMode = themeMode,
          repeatSingleVerseAudio = repeatSingle,
          settings = settings,
          progress = progressList
        )
      )
    } catch (e: Exception) {
      BackupImportResult.Error("Could not parse backup JSON: ${e.localizedMessage ?: "Invalid JSON"}")
    }
  }
}
