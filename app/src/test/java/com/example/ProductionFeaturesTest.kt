package com.example

import com.example.data.backup.BackupImportResult
import com.example.data.backup.BackupManager
import com.example.data.local.QuranSeedData
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import com.example.diagnostics.AppLogger
import com.example.diagnostics.DiagnosticLogEntry
import com.example.diagnostics.LogLevel
import com.example.ui.screens.pickRandomOccludedWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionFeaturesTest {

  @Test
  fun `pickRandomOccludedWords hides subset and leaves anchor word`() {
    val ayahs = QuranSeedData.initialAyahs.take(3)
    val hidden1 = pickRandomOccludedWords(ayahs, hideFraction = 0.4f, random = Random(42))
    val hidden2 = pickRandomOccludedWords(ayahs, hideFraction = 0.4f, random = Random(99))

    assertTrue("Should hide at least one word", hidden1.isNotEmpty())
    ayahs.forEach { ayah ->
      val wordCount = ayah.textArabic.replace("۝", "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
      val hiddenForAyah = hidden1.count { it.startsWith("${ayah.id}_") }
      assertTrue("Each ayah should hide at least 1 word", hiddenForAyah >= 1)
      if (wordCount >= 2) {
        assertTrue("Each multi-word ayah must leave at least 1 anchor word visible", hiddenForAyah < wordCount)
      }
    }
    assertNotEquals("Different random seeds should pick different word selections", hidden1, hidden2)
  }

  @Test
  fun `backup export and import round-trip preserves settings and progress`() {
    val sampleAyahs = QuranSeedData.initialAyahs.take(3).mapIndexed { index, ayah ->
      when (index) {
        0 -> ayah.copy(isCompleted = true, repetitionCount = 5, lastReviewedTimestamp = 1_700_000_000_000L)
        1 -> ayah.copy(isCompleted = false, repetitionCount = 2, lastReviewedTimestamp = 1_700_000_005_000L)
        else -> ayah
      }
    }
    val originalSettings = UserSettingsEntity(
      currentAyahId = 2,
      unlockDisplayEnabled = true,
      cooldownMinutes = 15,
      selectedReciter = "Alafasy_128kbps",
      autoPlayAudioOnUnlock = true,
      arabicFontSizeSp = 34,
      showTranslation = true,
      showTransliteration = false,
      repeatCountGoal = 7,
      offlineAudioCacheEnabled = true,
      versesCount = 5,
      verseJumpStep = 3
    )

    val json = BackupManager.exportToJson(
      settings = originalSettings,
      themeMode = AppThemeMode.DARK,
      repeatSingleVerseAudio = true,
      allAyahs = sampleAyahs
    )

    assertFalse("Export must not contain credential keys", json.contains("apiKey", ignoreCase = true))
    assertFalse("Export must not contain password keys", json.contains("password", ignoreCase = true))

    val parsed = BackupManager.parseAndValidate(json)
    assertTrue("Valid exported JSON should import cleanly", parsed is BackupImportResult.Success)
    val backup = (parsed as BackupImportResult.Success).backup

    assertEquals(AppThemeMode.DARK, backup.themeMode)
    assertEquals(true, backup.repeatSingleVerseAudio)
    assertEquals(2, backup.settings.currentAyahId)
    assertEquals(15, backup.settings.cooldownMinutes)
    assertEquals("Alafasy_128kbps", backup.settings.selectedReciter)
    assertEquals(5, backup.settings.versesCount)
    assertEquals(3, backup.settings.verseJumpStep)
    assertEquals(2, backup.progress.size)
    assertEquals(true, backup.progress[0].isCompleted)
    assertEquals(5, backup.progress[0].repetitionCount)
  }

  @Test
  fun `backup validator rejects invalid payloads safely`() {
    assertTrue(BackupManager.parseAndValidate("") is BackupImportResult.Error)
    assertTrue(BackupManager.parseAndValidate("not-json") is BackupImportResult.Error)
    assertTrue(
      BackupManager.parseAndValidate("""{"format":"other_app","schemaVersion":1,"settings":{}}""")
        is BackupImportResult.Error
    )
    assertTrue(
      BackupManager.parseAndValidate("""{"format":"quran_memorizer_backup","schemaVersion":99,"settings":{}}""")
        is BackupImportResult.Error
    )
    assertTrue(
      BackupManager.parseAndValidate(
        """{"format":"quran_memorizer_backup","schemaVersion":1,"settings":{},"progress":[{"id":99999,"repetitionCount":1}]}"""
      ) is BackupImportResult.Error
    )
  }

  @Test
  fun `backup validator clamps out-of-range settings safely`() {
    val json = """
      {
        "format": "quran_memorizer_backup",
        "schemaVersion": 1,
        "preferences": { "themeMode": "UNKNOWN_MODE" },
        "settings": {
          "versesCount": 99,
          "verseJumpStep": 99,
          "selectedReciter": "untrusted_reciter",
          "arabicFontSizeSp": 200
        },
        "progress": []
      }
    """.trimIndent()
    val result = BackupManager.parseAndValidate(json)
    assertTrue(result is BackupImportResult.Success)
    val backup = (result as BackupImportResult.Success).backup
    assertEquals(AppThemeMode.LIGHT, backup.themeMode)
    assertEquals(10, backup.settings.versesCount)
    assertEquals(10, backup.settings.verseJumpStep)
    assertEquals("Husary_128kbps", backup.settings.selectedReciter)
    assertEquals(54, backup.settings.arabicFontSizeSp)
  }

  @Test
  fun `app logger redacts potential secrets`() {
    val fakeApiKey = "AIza" + "SyDummyTestPlaceholderKey1234567890"
    val sanitized = AppLogger.sanitize("Request failed with $fakeApiKey and bearer abc.def.ghi and api_key=mysecret")
    assertFalse("Google API key pattern must be redacted", sanitized.contains(fakeApiKey))
    assertFalse("Bearer token must be redacted", sanitized.contains("abc.def.ghi"))
    assertFalse("Inline api_key must be redacted", sanitized.contains("mysecret"))
    assertTrue(sanitized.contains("[REDACTED]"))
  }

  @Test
  fun `app logger deduplicates recurring issues with counts and timestamps`() {
    val list = mutableListOf<DiagnosticLogEntry>()
    AppLogger.upsertEntryIntoList(list, LogLevel.ERROR, "Audio", "Failed stream 1234567", "", 1000L)
    AppLogger.upsertEntryIntoList(list, LogLevel.ERROR, "Audio", "Failed stream 7654321", "trace", 2500L)
    assertEquals(1, list.size)
    assertEquals(2, list[0].count)
    assertEquals(1000L, list[0].firstTimestampMs)
    assertEquals(2500L, list[0].lastTimestampMs)
    assertEquals("trace", list[0].stackTrace)
  }
}
