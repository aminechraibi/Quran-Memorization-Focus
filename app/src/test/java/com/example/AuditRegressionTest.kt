package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import com.example.audio.AudioCacheManager
import com.example.data.backup.BackupImportResult
import com.example.data.backup.BackupManager
import com.example.data.local.AyahEntity
import com.example.data.local.AyahProgressEntity
import com.example.data.local.QuranDatabase
import com.example.data.local.QuranMigrations
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import com.example.data.repository.QuranRepository
import com.example.memorization.MemorizationMode
import com.example.memorization.QuietHoursEvaluator
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.memorization.SpacedRepetitionScheduler
import com.example.ui.screens.pickFirstWordRecallHiddenKeys
import com.example.ui.screens.pickRandomOccludedWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditRegressionTest {

  private fun sampleAyah(id: Int, text: String, surah: Int = 1, num: Int = id): AyahEntity =
    AyahEntity(
      id = id,
      surahNumber = surah,
      surahNameArabic = "تست",
      surahNameEnglish = "Test",
      ayahNumberInSurah = num,
      juzNumber = 1,
      textArabic = text,
      textEnglish = "",
      textTransliteration = "",
      audioUrl = ""
    )

  @Test
  fun `migration 2 to 3 preserves progress and creates separated tables and indexes`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("migration_test_v2.db")
    if (dbFile.exists()) dbFile.delete()
    dbFile.parentFile?.mkdirs()

    val legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    legacyDb.execSQL(
      """
      CREATE TABLE `ayahs` (
        `id` INTEGER NOT NULL,
        `surahNumber` INTEGER NOT NULL,
        `surahNameArabic` TEXT NOT NULL,
        `surahNameEnglish` TEXT NOT NULL,
        `ayahNumberInSurah` INTEGER NOT NULL,
        `juzNumber` INTEGER NOT NULL,
        `textArabic` TEXT NOT NULL,
        `textEnglish` TEXT NOT NULL,
        `textTransliteration` TEXT NOT NULL,
        `audioUrl` TEXT NOT NULL,
        `isCompleted` INTEGER NOT NULL,
        `repetitionCount` INTEGER NOT NULL,
        `isCached` INTEGER NOT NULL,
        `lastReviewedTimestamp` INTEGER NOT NULL,
        PRIMARY KEY(`id`)
      )
      """.trimIndent()
    )
    legacyDb.execSQL(
      """
      CREATE TABLE `user_settings` (
        `id` INTEGER NOT NULL,
        `currentAyahId` INTEGER NOT NULL,
        `unlockDisplayEnabled` INTEGER NOT NULL,
        `cooldownMinutes` INTEGER NOT NULL,
        `lastUnlockTriggeredTimestamp` INTEGER NOT NULL,
        `selectedReciter` TEXT NOT NULL,
        `autoPlayAudioOnUnlock` INTEGER NOT NULL,
        `arabicFontSizeSp` INTEGER NOT NULL,
        `showTranslation` INTEGER NOT NULL,
        `showTransliteration` INTEGER NOT NULL,
        `repeatCountGoal` INTEGER NOT NULL,
        `offlineAudioCacheEnabled` INTEGER NOT NULL,
        `themeDimMode` INTEGER NOT NULL,
        `versesCount` INTEGER NOT NULL,
        `verseJumpStep` INTEGER NOT NULL,
        PRIMARY KEY(`id`)
      )
      """.trimIndent()
    )
    legacyDb.execSQL(
      """
      INSERT INTO `ayahs` VALUES (1, 1, 'الفاتحة', 'Al-Fatihah', 1, 1, 'بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ', '', '', '', 1, 7, 1, 1700000000000)
      """.trimIndent()
    )
    legacyDb.execSQL(
      """
      INSERT INTO `user_settings` VALUES (1, 3, 1, 15, 0, 'Husary_128kbps', 0, 26, 1, 0, 5, 1, 0, 2, 2)
      """.trimIndent()
    )
    legacyDb.version = 2
    legacyDb.close()

    val migratedRoomDb = Room.databaseBuilder(context, QuranDatabase::class.java, dbFile.name)
      .addMigrations(QuranMigrations.MIGRATION_1_2, QuranMigrations.MIGRATION_2_3)
      .allowMainThreadQueries()
      .build()

    try {
      val progress = migratedRoomDb.ayahProgressDao().getProgressSync(1)
      assertNotNull(progress)
      assertTrue(progress!!.isCompleted)
      assertEquals(7, progress.repetitionCount)
      assertEquals(1700000000000L, progress.lastReviewedTimestamp)

      val settings = migratedRoomDb.settingsDao().getSettingsSync()
      assertNotNull(settings)
      assertEquals(3, settings!!.currentAyahId)
      assertEquals(2, settings.versesCount)
      assertEquals(100, settings.cacheLimitMb)
      assertEquals(40, settings.wordHidePercent)
      assertFalse(settings.quietHoursEnabled)
    } finally {
      migratedRoomDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `spaced repetition scheduler handles good easy hard and again ratings`() {
    val base = AyahProgressEntity(ayahId = 1, easeFactor = 2.5f, intervalDays = 0, reviewRepetitions = 0)
    val now = 1_700_000_000_000L

    val firstGood = SpacedRepetitionScheduler.computeNext(base, ReviewQuality.GOOD, now)
    assertEquals(1, firstGood.intervalDays)
    assertEquals(1, firstGood.reviewRepetitions)
    assertTrue(firstGood.isCompleted)

    val secondGood = SpacedRepetitionScheduler.computeNext(
      base.copy(intervalDays = firstGood.intervalDays, reviewRepetitions = firstGood.reviewRepetitions, easeFactor = firstGood.easeFactor),
      ReviewQuality.GOOD,
      now
    )
    assertEquals(3, secondGood.intervalDays)
    assertEquals(2, secondGood.reviewRepetitions)

    val thirdEasy = SpacedRepetitionScheduler.computeNext(
      base.copy(intervalDays = secondGood.intervalDays, reviewRepetitions = secondGood.reviewRepetitions, easeFactor = secondGood.easeFactor),
      ReviewQuality.EASY,
      now
    )
    assertTrue(thirdEasy.intervalDays > 7)
    assertTrue(thirdEasy.easeFactor in 1.3f..3.5f)

    val lapsed = SpacedRepetitionScheduler.computeNext(
      base.copy(intervalDays = 10, reviewRepetitions = 4, easeFactor = 2.5f, isCompleted = true),
      ReviewQuality.AGAIN,
      now
    )
    assertEquals(0, lapsed.intervalDays)
    assertEquals(0, lapsed.reviewRepetitions)
    assertFalse("AGAIN must keep passage unmastered in the review queue", lapsed.isCompleted)
    assertTrue("AGAIN must mark passage immediately due", lapsed.nextReviewTimestamp <= now)
    assertEquals(2, lapsed.difficultyLevel)

    val due = base.copy(isCompleted = true, nextReviewTimestamp = now - 1000L)
    assertTrue(SpacedRepetitionScheduler.isDueForReview(due, now))
    assertFalse(SpacedRepetitionScheduler.isDueForReview(base, now))
  }

  @Test
  fun `quiet hours evaluator supports normal and overnight ranges`() {
    assertFalse(QuietHoursEvaluator.isInsideQuietWindow(false, 23 * 60, 22 * 60, 6 * 60))
    assertTrue(QuietHoursEvaluator.isInsideQuietWindow(true, 23 * 60, 22 * 60, 6 * 60))
    assertTrue(QuietHoursEvaluator.isInsideQuietWindow(true, 2 * 60, 22 * 60, 6 * 60))
    assertFalse(QuietHoursEvaluator.isInsideQuietWindow(true, 12 * 60, 22 * 60, 6 * 60))
    assertTrue(QuietHoursEvaluator.isInsideQuietWindow(true, 10 * 60, 9 * 60, 11 * 60))
    assertEquals("22:00", QuietHoursEvaluator.formatMinutesOfDay(22 * 60))
  }

  @Test
  fun `similar verse finder returns real overlapping matches only`() {
    val target = sampleAyah(1, "إِنَّ ٱللَّهَ غَفُورٌ رَّحِيمٌ")
    val similar = sampleAyah(2, "وَقَالَ إِنَّ ٱللَّهَ غَفُورٌ رَّحِيمٌ")
    val unrelated = sampleAyah(3, "قُلْ هُوَ ٱللَّهُ أَحَدٌ")

    val matches = SimilarVerseFinder.findSimilar(target, listOf(target, similar, unrelated))
    assertEquals(1, matches.size)
    assertEquals(2, matches.first().ayah.id)
    assertTrue(matches.first().similarityScore >= 0.5f)
  }

  @Test
  fun `audio cache validator accepts mp3 headers and rejects html or short payloads`() {
    assertTrue(AudioCacheManager.isValidMp3Header("ID3\u0003".toByteArray(), 4))
    assertTrue(AudioCacheManager.isValidMp3Header(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte()), 3))
    assertFalse(AudioCacheManager.isValidMp3Header("<!DO".toByteArray(), 4))
    assertFalse(AudioCacheManager.isValidMp3Header("{\"er".toByteArray(), 4))
    assertFalse(AudioCacheManager.isValidMp3Header(byteArrayOf(0xFF.toByte()), 1))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = AudioCacheManager(context)
    manager.clearAudioCache()
    val cacheDir = File(context.cacheDir, "quran_audio").apply { mkdirs() }
    val tmpFile = File(cacheDir, "orphan.mp3.tmp").apply { writeBytes(ByteArray(128)) }
    assertTrue(tmpFile.exists())
    manager.evictIfOverLimit(limitMb = 20)
    assertFalse("Orphaned .tmp files must be removed during eviction", tmpFile.exists())
  }

  @Test
  fun `backup v2 round trips sm2 bookmarks and new settings while accepting v1`() {
    val settings = UserSettingsEntity(
      currentAyahId = 12,
      cacheLimitMb = 250,
      recitationPauseSeconds = 4,
      blockRepeatCount = 3,
      wordHidePercent = 60,
      dailyNewTarget = 8,
      dailyReviewTarget = 20,
      quietHoursEnabled = true,
      quietHoursStartMinutes = 23 * 60,
      quietHoursEndMinutes = 5 * 60
    )
    val progress = listOf(
      AyahProgressEntity(
        ayahId = 12,
        isCompleted = true,
        repetitionCount = 9,
        lastReviewedTimestamp = 1700000000000L,
        isBookmarked = true,
        easeFactor = 2.6f,
        intervalDays = 6,
        reviewRepetitions = 3,
        nextReviewTimestamp = 1700500000000L,
        difficultyLevel = 1
      )
    )

    val jsonV2 = BackupManager.exportToJson(
      settings = settings,
      themeMode = AppThemeMode.DARK,
      repeatSingleVerseAudio = true,
      allAyahs = emptyList(),
      highlightLinkingWords = true,
      linkingWordsColorHex = "#EF5350",
      progressEntities = progress
    )

    val resultV2 = BackupManager.parseAndValidate(jsonV2)
    assertTrue(resultV2 is BackupImportResult.Success)
    val parsed = (resultV2 as BackupImportResult.Success).backup
    assertEquals(2, parsed.schemaVersion)
    assertEquals(250, parsed.settings.cacheLimitMb)
    assertEquals(4, parsed.settings.recitationPauseSeconds)
    assertEquals(3, parsed.settings.blockRepeatCount)
    assertEquals(60, parsed.settings.wordHidePercent)
    assertTrue(parsed.settings.quietHoursEnabled)
    assertEquals(1, parsed.progress.size)
    assertTrue(parsed.progress.first().isBookmarked)
    assertEquals(6, parsed.progress.first().intervalDays)
  }

  @Test
  fun `occlusion helpers respect custom percentage and first-word recall`() {
    val ayah = sampleAyah(1, "وَإِنَّا لَمُبْتَلُونَ بِكَلِمَاتٍ كَثِيرَةٍ وَٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَالَمِينَ")
    val low = pickRandomOccludedWords(listOf(ayah), hideFraction = 0.2f, random = Random(1))
    val high = pickRandomOccludedWords(listOf(ayah), hideFraction = 0.8f, random = Random(1))
    assertTrue("Expected higher hide fraction (${high.size}) > lower (${low.size})", high.size > low.size)

    val firstWordHidden = pickFirstWordRecallHiddenKeys(listOf(ayah))
    assertFalse("First word must remain visible", "1_0" in firstWordHidden)
    assertTrue("Remaining words must be hidden", firstWordHidden.size == 7)

    val fullHidden = pickRandomOccludedWords(listOf(ayah), hideFraction = 1.0f, random = Random(1))
    assertEquals("100% mode must hide all 8 memorizable words", 8, fullHidden.size)
  }

  @Test
  fun `memorization mode parsing defaults safely to hifz`() {
    assertEquals(MemorizationMode.HIFZ, MemorizationMode.fromString(null))
    assertEquals(MemorizationMode.HIFZ, MemorizationMode.fromString("UNKNOWN"))
    assertEquals(MemorizationMode.TILAWA, MemorizationMode.fromString("TILAWA"))
    assertEquals(MemorizationMode.MURAJAA, MemorizationMode.fromString("MURAJAA"))
  }

  @Test
  fun `backup preserves 100 percent word hiding preference`() {
    val json = BackupManager.exportToJson(
      settings = UserSettingsEntity(wordHidePercent = 100),
      themeMode = AppThemeMode.LIGHT,
      repeatSingleVerseAudio = false,
      allAyahs = emptyList()
    )
    val result = BackupManager.parseAndValidate(json)
    assertTrue(result is BackupImportResult.Success)
    assertEquals(100, (result as BackupImportResult.Success).backup.settings.wordHidePercent)
  }

  @Test
  fun `unlock trigger debounces duplicate broadcasts and allows next unlock`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QuranDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      db.settingsDao().saveSettings(UserSettingsEntity(unlockDisplayEnabled = true, cooldownMinutes = 0))
      val repo = QuranRepository(
        quranDao = db.quranDao(),
        progressDao = db.ayahProgressDao(),
        settingsDao = db.settingsDao(),
        audioCacheManager = AudioCacheManager(context)
      )
      val baseTime = 1_700_000_000_000L

      val first = repo.evaluateAndConsumeUnlockTrigger(nowMs = baseTime, minuteOfDay = 12 * 60)
      assertTrue("First unlock must trigger", first.shouldTrigger)

      val dup = repo.evaluateAndConsumeUnlockTrigger(nowMs = baseTime + 500L, minuteOfDay = 12 * 60)
      assertFalse("Duplicate broadcast within 3s must be debounced", dup.shouldTrigger)
      assertEquals("debounce", dup.reason)

      val next = repo.evaluateAndConsumeUnlockTrigger(nowMs = baseTime + 4_000L, minuteOfDay = 12 * 60)
      assertTrue("Unlock after debounce window must trigger when cooldown is 0", next.shouldTrigger)
    } finally {
      db.close()
    }
  }
}
