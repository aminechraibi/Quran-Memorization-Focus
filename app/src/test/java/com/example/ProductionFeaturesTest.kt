package com.example

import com.example.data.backup.BackupImportResult
import com.example.data.backup.BackupManager
import com.example.data.local.AyahEntity
import com.example.data.local.QuranSeedData
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import com.example.diagnostics.AppLogger
import com.example.diagnostics.DiagnosticLogEntry
import com.example.diagnostics.LogLevel
import com.example.ui.screens.isStandaloneWaqfToken
import com.example.ui.screens.pickRandomOccludedWords
import com.example.ui.screens.splitTrailingWaqf
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.QuranLinkingWordsHighlighter
import com.example.ui.text.sanitizeLinkingColorHex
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

  @Test
  fun `waqf pause marks are never occluded and trailing marks stay separated`() {
    val standaloneMarks = listOf("مـ", "لا", "ج", "صلى", "قلى", "ۖ", "ۗ", "ۘ", "ۙ", "ۚ", "ۛ", "ۜ", "ۛۛ")
    standaloneMarks.forEach { mark ->
      assertTrue("Expected '$mark' to be treated as Waqf mark", isStandaloneWaqfToken(mark))
    }
    assertFalse("Voweled Arabic word 'لَا' must remain memorizable", isStandaloneWaqfToken("لَا"))

    val (base, trailing) = splitTrailingWaqf("ٱللَّهِۖ")
    assertEquals("ٱللَّهِ", base)
    assertEquals("ۖ", trailing)

    val ayahWithWaqf = AyahEntity(
      id = 999,
      surahNumber = 2,
      surahNameArabic = "البقرة",
      surahNameEnglish = "Al-Baqarah",
      ayahNumberInSurah = 2,
      juzNumber = 1,
      textArabic = "ذَٰلِكَ ٱلْكِتَٰبُ لَا رَيْبَ ۛ فِيهِ ۛ مـ صلى قلى ج لا ۖ ۗ ۚ",
      textEnglish = "This is the Book",
      textTransliteration = "",
      audioUrl = ""
    )
    val tokens = ayahWithWaqf.textArabic.split(Regex("\\s+")).filter { it.isNotBlank() }

    repeat(15) { seed ->
      val hiddenPartial = pickRandomOccludedWords(listOf(ayahWithWaqf), hideFraction = 0.8f, random = Random(seed))
      hiddenPartial.forEach { key ->
        val idx = key.substringAfter("_").toInt()
        assertFalse(
          "Waqf mark token '${tokens[idx]}' at index $idx must never be hidden",
          isStandaloneWaqfToken(tokens[idx])
        )
      }
      assertTrue(
        "Partial hiding should leave at least one memorizable word visible",
        hiddenPartial.size < tokens.count { !isStandaloneWaqfToken(it) }
      )

      val hiddenFull = pickRandomOccludedWords(listOf(ayahWithWaqf), hideFraction = 1.0f, random = Random(seed))
      hiddenFull.forEach { key ->
        val idx = key.substringAfter("_").toInt()
        assertFalse(
          "Waqf mark token '${tokens[idx]}' at index $idx must never be hidden at 100%",
          isStandaloneWaqfToken(tokens[idx])
        )
      }
      assertEquals(
        "100% hiding must occlude all memorizable words while keeping Waqf marks visible",
        tokens.count { !isStandaloneWaqfToken(it) },
        hiddenFull.size
      )
    }
  }

  @Test
  fun `backup preserves minimum 10sp arabic font size`() {
    val settings = UserSettingsEntity(arabicFontSizeSp = 10)
    val json = BackupManager.exportToJson(
      settings = settings,
      themeMode = AppThemeMode.LIGHT,
      repeatSingleVerseAudio = false,
      allAyahs = emptyList()
    )
    val parsed = BackupManager.parseAndValidate(json)
    assertTrue(parsed is BackupImportResult.Success)
    assertEquals(10, (parsed as BackupImportResult.Success).backup.settings.arabicFontSizeSp)
  }

  @Test
  fun `linking words highlighter matches standalone and attached particles without altering text`() {
    val standaloneWords = listOf("إِنَّ", "ثُمَّ", "فَلَمَّا", "وَلَٰكِنْ", "أَوْ", "إِذَا", "قَدْ", "لَا")
    standaloneWords.forEach { word ->
      val ranges = QuranLinkingWordsHighlighter.findHighlightRanges(word)
      assertEquals("Expected full highlight for '$word'", 1, ranges.size)
      assertEquals(0, ranges.first().first)
      assertEquals(word.lastIndex, ranges.first().last)
    }

    val attachedWords = listOf("وَٱلشَّمْسِ", "فَسَيَجْعَلُ")
    attachedWords.forEach { word ->
      val ranges = QuranLinkingWordsHighlighter.findHighlightRanges(word)
      assertEquals("Expected prefix highlight for '$word'", 1, ranges.size)
      val highlighted = word.substring(ranges.first().first, ranges.first().last + 1)
      assertTrue(
        "Only prefix particle should be highlighted in '$word', got '$highlighted'",
        highlighted.length < word.length && (highlighted.startsWith("و") || highlighted.startsWith("ف"))
      )
    }

    val nonLinkingWords = listOf("وَجَدَ", "وَلَدَ", "فَتَحَ", "فَعَلَ", "كَانَ", "لَيْلًا", "مـ", "لا", "ج", "صلى", "قلى", "ۛ")
    nonLinkingWords.forEach { word ->
      assertTrue(
        "Word/mark '$word' must not be highlighted as a linking word",
        QuranLinkingWordsHighlighter.findHighlightRanges(word).isEmpty()
      )
    }

    assertEquals(DEFAULT_LINKING_WORDS_COLOR_HEX, sanitizeLinkingColorHex(null))
    assertEquals(DEFAULT_LINKING_WORDS_COLOR_HEX, sanitizeLinkingColorHex("INVALID"))
    assertEquals("4DD0E1", sanitizeLinkingColorHex("#4dd0e1"))
  }

  @Test
  fun `backup round-trips linking word preferences and stays backward compatible`() {
    val json = BackupManager.exportToJson(
      settings = UserSettingsEntity(),
      themeMode = AppThemeMode.LIGHT,
      repeatSingleVerseAudio = false,
      highlightLinkingWords = true,
      linkingWordsColorHex = "4DD0E1",
      allAyahs = emptyList()
    )
    val parsed = BackupManager.parseAndValidate(json)
    assertTrue(parsed is BackupImportResult.Success)
    val backup = (parsed as BackupImportResult.Success).backup
    assertTrue(backup.highlightLinkingWords)
    assertEquals("4DD0E1", backup.linkingWordsColorHex)

    val legacyV1Json = """
      {
        "format": "quran_memorizer_backup",
        "schemaVersion": 1,
        "preferences": { "themeMode": "LIGHT" },
        "settings": { "versesCount": 1, "verseJumpStep": 1 },
        "progress": []
      }
    """.trimIndent()
    val legacyParsed = BackupManager.parseAndValidate(legacyV1Json)
    assertTrue(legacyParsed is BackupImportResult.Success)
    val legacyBackup = (legacyParsed as BackupImportResult.Success).backup
    assertFalse(legacyBackup.highlightLinkingWords)
    assertEquals(DEFAULT_LINKING_WORDS_COLOR_HEX, legacyBackup.linkingWordsColorHex)
  }
}
