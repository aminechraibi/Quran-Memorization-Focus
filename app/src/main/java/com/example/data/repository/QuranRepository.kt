package com.example.data.repository

import android.content.Context
import com.example.audio.AudioCacheManager
import com.example.data.backup.ValidatedBackup
import com.example.data.local.AyahEntity
import com.example.data.local.AyahProgressDao
import com.example.data.local.AyahProgressEntity
import com.example.data.local.DailyHistoryEntity
import com.example.data.local.QuranDao
import com.example.data.local.QuranDatabase
import com.example.data.local.QuranSeedData
import com.example.data.local.SettingsDao
import com.example.data.local.UserSettingsEntity
import com.example.data.model.QuranSurahDirectory
import com.example.data.remote.QuranApiService
import com.example.diagnostics.AppLogger
import com.example.memorization.QuietHoursEvaluator
import com.example.memorization.ReviewQuality
import com.example.memorization.SpacedRepetitionScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

data class UnlockTriggerDecision(
  val shouldTrigger: Boolean,
  val reason: String? = null
)

data class OfflineDownloadProgress(
  val isRunning: Boolean = false,
  val completedSurahs: Int = 0,
  val totalSurahs: Int = 114,
  val failedSurahs: Int = 0,
  val currentSurahName: String = ""
)

class QuranRepository(
  private val quranDao: QuranDao,
  private val progressDao: AyahProgressDao,
  private val settingsDao: SettingsDao,
  private val audioCacheManager: AudioCacheManager,
  private val apiService: QuranApiService = QuranApiService.create(),
  private val backgroundScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

  private val unlockMutex = Mutex()

  val settingsFlow: Flow<UserSettingsEntity?> = settingsDao.getSettings()
  val completedAyahsCount: Flow<Int> = progressDao.getCompletedCount()
  val totalRepetitionsCount: Flow<Int> = progressDao.getTotalRepetitions()
  val allAyahs: Flow<List<AyahEntity>> = quranDao.getAllAyahs()
  val allProgressFlow: Flow<List<AyahProgressEntity>> = progressDao.getAllProgress()
  val bookmarkedProgressFlow: Flow<List<AyahProgressEntity>> = progressDao.getBookmarkedProgress()
  val recentDailyHistoryFlow: Flow<List<DailyHistoryEntity>> = progressDao.getRecentDailyHistory()
  val allDailyHistoryFlow: Flow<List<DailyHistoryEntity>> = progressDao.getAllDailyHistory()

  fun getDueRevisionQueueFlow(nowMs: Long = System.currentTimeMillis()): Flow<List<AyahProgressEntity>> =
    progressDao.getDueRevisionQueue(nowMs)

  suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
    try {
      quranDao.deleteCorruptedAyahs()
    } catch (e: Exception) {
      AppLogger.warn("QuranRepository", "Failed to purge corrupted ayah records", e)
    }

    val count = quranDao.getAyahsCount()
    if (count < QuranSeedData.initialAyahs.size) {
      quranDao.insertAyahsIgnoreConflict(QuranSeedData.initialAyahs)
    }

    var settings = settingsDao.getSettingsSync()
    if (settings == null) {
      settings = UserSettingsEntity()
      settingsDao.saveSettings(settings)
    }

    // Apply configured audio cache cap and prune orphaned temp files
    audioCacheManager.evictIfOverLimit(settings.cacheLimitMb)

    // Roll daily counters when date changes
    rollDailyStatsIfNeeded(settings)

    // Backfill lifetime repetition history once when upgrading from versions without daily_history
    backfillLegacyHistoryIfEmpty()

    // Prefetch only Surah 1, 2, and current surah if missing locally
    val currentSurah = QuranSurahDirectory.surahs.lastOrNull { it.startAyahGlobalId <= settings.currentAyahId }?.number ?: 1
    prefetchSurahs(setOf(1, 2, currentSurah))
  }

  private suspend fun backfillLegacyHistoryIfEmpty(nowMs: Long = System.currentTimeMillis()) {
    val existingHistory = progressDao.getAllDailyHistorySync()
    if (existingHistory.isNotEmpty()) return
    val legacyTotalReps = progressDao.getTotalProgressRepetitionsSync()
    if (legacyTotalReps <= 0) return
    val progressRows = progressDao.getAllProgressSync()
    val latestTs = progressRows.maxOfOrNull { it.lastReviewedTimestamp } ?: 0L
    val dateKey = SpacedRepetitionScheduler.todayDateKey(if (latestTs > 0L) latestTs else nowMs)
    progressDao.upsertDailyHistory(
      DailyHistoryEntity(
        dateKey = dateKey,
        newAyahsCount = 0,
        reviewedAyahsCount = 0,
        totalRepetitions = legacyTotalReps
      )
    )
  }

  private suspend fun rollDailyStatsIfNeeded(settings: UserSettingsEntity, nowMs: Long = System.currentTimeMillis()): UserSettingsEntity {
    val today = SpacedRepetitionScheduler.todayDateKey(nowMs)
    if (settings.dailyStatsDate != today) {
      settingsDao.updateDailyCounters(0, 0, today)
      return settings.copy(dailyNewCount = 0, dailyReviewedCount = 0, dailyStatsDate = today)
    }
    return settings
  }

  fun prefetchSurahs(surahNumbers: Set<Int>) {
    backgroundScope.launch {
      for (num in surahNumbers) {
        val count = quranDao.getAyahsCountForSurah(num)
        val info = QuranSurahDirectory.getSurahByNumber(num)
        if (info != null && count < info.numberOfAyahs) {
          downloadSurahOnline(num)
        }
      }
    }
  }

  fun getAyahById(id: Int): Flow<AyahEntity?> = quranDao.getAyahById(id)

  suspend fun getAyahByIdSync(id: Int): AyahEntity? = quranDao.getAyahByIdSync(id)

  fun getAyahsBySurah(surahNumber: Int): Flow<List<AyahEntity>> =
    quranDao.getAyahsBySurah(surahNumber)

  fun getAyahsRange(startId: Int, endId: Int): Flow<List<AyahEntity>> =
    quranDao.getAyahsRange(startId, endId)

  suspend fun getDownloadedSurahsCount(): Int = withContext(Dispatchers.IO) {
    var complete = 0
    for (surah in QuranSurahDirectory.surahs) {
      val localCount = quranDao.getAyahsCountForSurah(surah.number)
      if (localCount >= surah.numberOfAyahs) complete++
    }
    complete
  }

  /**
   * Downloads any missing Hafs ('quran-uthmani') Surahs for complete offline access.
   * Preserves all user progress and never fabricates Quran text.
   */
  suspend fun downloadAllMissingSurahs(
    isCancelled: () -> Boolean,
    onProgress: (OfflineDownloadProgress) -> Unit
  ): OfflineDownloadProgress = withContext(Dispatchers.IO) {
    val total = QuranSurahDirectory.surahs.size
    var completed = 0
    var failed = 0

    for (surah in QuranSurahDirectory.surahs) {
      if (isCancelled()) break
      val existingCount = quranDao.getAyahsCountForSurah(surah.number)
      if (existingCount >= surah.numberOfAyahs) {
        completed++
        onProgress(OfflineDownloadProgress(true, completed, total, failed, surah.nameEnglish))
        continue
      }
      onProgress(OfflineDownloadProgress(true, completed, total, failed, surah.nameEnglish))
      val ok = downloadSurahOnline(surah.number)
      if (ok) {
        completed++
      } else {
        failed++
      }
      onProgress(OfflineDownloadProgress(true, completed, total, failed, surah.nameEnglish))
      delay(80L) // polite pacing to avoid rate limiting
    }

    val finalProgress = OfflineDownloadProgress(false, completed, total, failed, "")
    onProgress(finalProgress)
    finalProgress
  }

  private suspend fun incrementDailyStats(newAyahDelta: Int, reviewedDelta: Int, repetitionDelta: Int, nowMs: Long = System.currentTimeMillis()) {
    val today = SpacedRepetitionScheduler.todayDateKey(nowMs)
    val settings = rollDailyStatsIfNeeded(settingsDao.getSettingsSync() ?: UserSettingsEntity(), nowMs)
    val updatedNew = settings.dailyNewCount + newAyahDelta
    val updatedReviewed = settings.dailyReviewedCount + reviewedDelta
    settingsDao.updateDailyCounters(updatedNew, updatedReviewed, today)

    val existingHistory = progressDao.getDailyHistorySync(today) ?: DailyHistoryEntity(dateKey = today)
    progressDao.upsertDailyHistory(
      existingHistory.copy(
        newAyahsCount = existingHistory.newAyahsCount + newAyahDelta,
        reviewedAyahsCount = existingHistory.reviewedAyahsCount + reviewedDelta,
        totalRepetitions = existingHistory.totalRepetitions + repetitionDelta
      )
    )
  }

  suspend fun markDoneAndAdvance(currentAyahId: Int, quality: ReviewQuality = ReviewQuality.GOOD): Int = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    val settings = settingsDao.getSettingsSync()
    val jumpStep = settings?.verseJumpStep?.coerceAtLeast(1) ?: 1
    val versesCount = settings?.versesCount?.coerceIn(1, 10) ?: 1
    // Only mark the ayahs exiting the window so rolling overlap (jumpStep < versesCount)
    // does not prematurely complete or increment the next passage's repetition counter.
    val completedCountInBlock = minOf(jumpStep, versesCount)
    val completedIds = (0 until completedCountInBlock)
      .map { (currentAyahId + it).coerceAtMost(6236) }
      .distinct()

    var newlyCompleted = 0
    var reviewed = 0

    for (aId in completedIds) {
      val existing = progressDao.getProgressSync(aId) ?: AyahProgressEntity(ayahId = aId)
      val wasCompleted = existing.isCompleted
      val schedule = SpacedRepetitionScheduler.computeNext(existing, quality, now)
      progressDao.upsert(
        existing.copy(
          isCompleted = schedule.isCompleted,
          repetitionCount = existing.repetitionCount + 1,
          lastReviewedTimestamp = now,
          easeFactor = schedule.easeFactor,
          intervalDays = schedule.intervalDays,
          reviewRepetitions = schedule.reviewRepetitions,
          nextReviewTimestamp = schedule.nextReviewTimestamp,
          difficultyLevel = schedule.difficultyLevel
        )
      )
      if (!wasCompleted && schedule.isCompleted) newlyCompleted++ else reviewed++
    }

    incrementDailyStats(newlyCompleted, reviewed, completedIds.size, now)

    val nextAyahId = (currentAyahId + jumpStep).coerceAtMost(6236)
    settingsDao.updateCurrentAyahId(nextAyahId)

    cacheSurroundingAyahs(nextAyahId)
    nextAyahId
  }

  suspend fun reviewAyahWithQuality(ayahId: Int, quality: ReviewQuality) = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    val existing = progressDao.getProgressSync(ayahId) ?: AyahProgressEntity(ayahId = ayahId)
    val wasCompleted = existing.isCompleted
    val schedule = SpacedRepetitionScheduler.computeNext(existing, quality, now)
    progressDao.upsert(
      existing.copy(
        isCompleted = schedule.isCompleted,
        repetitionCount = existing.repetitionCount + 1,
        lastReviewedTimestamp = now,
        easeFactor = schedule.easeFactor,
        intervalDays = schedule.intervalDays,
        reviewRepetitions = schedule.reviewRepetitions,
        nextReviewTimestamp = schedule.nextReviewTimestamp,
        difficultyLevel = schedule.difficultyLevel
      )
    )
    incrementDailyStats(
      newAyahDelta = if (!wasCompleted && schedule.isCompleted) 1 else 0,
      reviewedDelta = if (wasCompleted || !schedule.isCompleted) 1 else 0,
      repetitionDelta = 1,
      nowMs = now
    )
  }

  suspend fun toggleBookmark(ayahId: Int): Boolean = withContext(Dispatchers.IO) {
    val existing = progressDao.getProgressSync(ayahId) ?: AyahProgressEntity(ayahId = ayahId)
    val newBookmarked = !existing.isBookmarked
    progressDao.upsert(
      existing.copy(
        isBookmarked = newBookmarked,
        difficultyLevel = if (newBookmarked) maxOf(existing.difficultyLevel, 1) else existing.difficultyLevel,
        lastReviewedTimestamp = if (existing.lastReviewedTimestamp == 0L) System.currentTimeMillis() else existing.lastReviewedTimestamp
      )
    )
    newBookmarked
  }

  /**
   * Records a single memorization repetition for the active ayah or passage without marking
   * any verse completed or reviewed, and without advancing to the next ayah.
   */
  suspend fun repeatPassage(ayahIds: List<Int>, nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
    val uniqueIds = ayahIds.distinct()
    if (uniqueIds.isEmpty()) return@withContext
    for (id in uniqueIds) {
      val existing = progressDao.getProgressSync(id) ?: AyahProgressEntity(ayahId = id)
      progressDao.upsert(
        existing.copy(
          repetitionCount = existing.repetitionCount + 1,
          lastReviewedTimestamp = nowMs
        )
      )
    }
    incrementDailyStats(newAyahDelta = 0, reviewedDelta = 0, repetitionDelta = 1, nowMs = nowMs)
  }

  suspend fun repeatAyah(currentAyahId: Int) = repeatPassage(listOf(currentAyahId))

  suspend fun setAyahRepetitionCount(ayahId: Int, count: Int) = withContext(Dispatchers.IO) {
    val existing = progressDao.getProgressSync(ayahId) ?: AyahProgressEntity(ayahId = ayahId)
    progressDao.upsert(
      existing.copy(
        repetitionCount = count.coerceAtLeast(0),
        lastReviewedTimestamp = System.currentTimeMillis()
      )
    )
  }

  suspend fun setCurrentAyah(ayahId: Int) = withContext(Dispatchers.IO) {
    val ayah = getAyahOrFallback(ayahId)
    if (ayah != null) {
      settingsDao.updateCurrentAyahId(ayahId)
      cacheSurroundingAyahs(ayahId)
    }
  }

  suspend fun resetAllProgress() = withContext(Dispatchers.IO) {
    progressDao.clearAll()
    progressDao.clearDailyHistory()
    quranDao.clearLegacyProgressColumns()
    val today = SpacedRepetitionScheduler.todayDateKey()
    settingsDao.updateDailyCounters(0, 0, today)
    settingsDao.updateCurrentAyahId(1)
  }

  suspend fun getAllAyahsSync(): List<AyahEntity> = withContext(Dispatchers.IO) {
    quranDao.getAllAyahsSync()
  }

  suspend fun getAllProgressSync(): List<AyahProgressEntity> = withContext(Dispatchers.IO) {
    progressDao.getAllProgressSync()
  }

  suspend fun getAllDailyHistorySync(): List<DailyHistoryEntity> = withContext(Dispatchers.IO) {
    progressDao.getAllDailyHistorySync()
  }

  suspend fun restoreBackup(backup: ValidatedBackup) = withContext(Dispatchers.IO) {
    settingsDao.saveSettings(backup.settings)
    progressDao.clearAll()
    progressDao.clearDailyHistory()
    quranDao.clearLegacyProgressColumns()

    val entities = mutableListOf<AyahProgressEntity>()
    for (item in backup.progress) {
      if (quranDao.getAyahByIdSync(item.id) == null) {
        val seed = QuranSeedData.initialAyahs.find { it.id == item.id }
        if (seed != null) quranDao.insertAyahIgnoreConflict(seed)
      }
      entities.add(
        AyahProgressEntity(
          ayahId = item.id,
          isCompleted = item.isCompleted,
          repetitionCount = item.repetitionCount,
          lastReviewedTimestamp = item.lastReviewedTimestamp,
          isBookmarked = item.isBookmarked,
          easeFactor = item.easeFactor,
          intervalDays = item.intervalDays,
          reviewRepetitions = item.reviewRepetitions,
          nextReviewTimestamp = item.nextReviewTimestamp,
          difficultyLevel = item.difficultyLevel
        )
      )
    }
    if (entities.isNotEmpty()) {
      progressDao.upsertAll(entities)
    }

    val today = SpacedRepetitionScheduler.todayDateKey()
    if (backup.hasDailyHistoryField) {
      val historyEntities = backup.dailyHistory.map {
        DailyHistoryEntity(
          dateKey = it.dateKey,
          newAyahsCount = it.newAyahsCount,
          reviewedAyahsCount = it.reviewedAyahsCount,
          totalRepetitions = it.totalRepetitions
        )
      }
      if (historyEntities.isNotEmpty()) {
        progressDao.upsertAllDailyHistory(historyEntities)
      }
      val todayRow = historyEntities.firstOrNull { it.dateKey == today }
      settingsDao.updateDailyCounters(
        todayRow?.newAyahsCount ?: 0,
        todayRow?.reviewedAyahsCount ?: 0,
        today
      )
    } else {
      // Preserve historical repetition totals when importing legacy v1/v2 backups
      val legacyTotalReps = entities.sumOf { it.repetitionCount.coerceAtLeast(0) }
      if (legacyTotalReps > 0) {
        val latestTs = entities.maxOfOrNull { it.lastReviewedTimestamp } ?: 0L
        val dateKey = SpacedRepetitionScheduler.todayDateKey(if (latestTs > 0L) latestTs else System.currentTimeMillis())
        progressDao.upsertDailyHistory(
          DailyHistoryEntity(
            dateKey = dateKey,
            newAyahsCount = 0,
            reviewedAyahsCount = 0,
            totalRepetitions = legacyTotalReps
          )
        )
      }
      settingsDao.updateDailyCounters(0, 0, today)
    }

    audioCacheManager.evictIfOverLimit(backup.settings.cacheLimitMb)
  }

  suspend fun updateSettings(settings: UserSettingsEntity) = withContext(Dispatchers.IO) {
    settingsDao.saveSettings(settings)
    audioCacheManager.evictIfOverLimit(settings.cacheLimitMb)
  }

  suspend fun setUnlockDisplayEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setUnlockDisplayEnabled(enabled)
  }

  suspend fun setCooldownMinutes(minutes: Int) = withContext(Dispatchers.IO) {
    settingsDao.setCooldownMinutes(minutes.coerceIn(0, 1440))
  }

  suspend fun setSelectedReciter(reciter: String) = withContext(Dispatchers.IO) {
    settingsDao.setSelectedReciter(reciter)
  }

  suspend fun setAutoPlayAudio(autoPlay: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setAutoPlayAudio(autoPlay)
  }

  suspend fun setArabicFontSize(fontSize: Int) = withContext(Dispatchers.IO) {
    settingsDao.setArabicFontSize(fontSize.coerceIn(10, 54))
  }

  suspend fun setShowTranslation(show: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setShowTranslation(show)
  }

  suspend fun setShowTransliteration(show: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setShowTransliteration(show)
  }

  suspend fun setRepeatCountGoal(goal: Int) = withContext(Dispatchers.IO) {
    settingsDao.setRepeatCountGoal(goal.coerceIn(1, 50))
  }

  suspend fun setVersesCount(count: Int) = withContext(Dispatchers.IO) {
    val clampedCount = count.coerceIn(1, 10)
    settingsDao.setVersesCount(clampedCount)
    val settings = settingsDao.getSettingsSync()
    if (settings != null && settings.verseJumpStep > clampedCount) {
      settingsDao.setVerseJumpStep(clampedCount)
    }
  }

  suspend fun setVerseJumpStep(step: Int) = withContext(Dispatchers.IO) {
    val settings = settingsDao.getSettingsSync()
    val maxStep = settings?.versesCount?.coerceIn(1, 10) ?: 10
    val clampedStep = step.coerceIn(1, maxStep)
    settingsDao.setVerseJumpStep(clampedStep)
  }

  suspend fun setCacheLimitMb(limitMb: Int) = withContext(Dispatchers.IO) {
    val clamped = limitMb.coerceIn(AudioCacheManager.MIN_CACHE_LIMIT_MB, AudioCacheManager.MAX_CACHE_LIMIT_MB)
    settingsDao.setCacheLimitMb(clamped)
    audioCacheManager.evictIfOverLimit(clamped)
  }

  suspend fun setRecitationPauseSeconds(seconds: Int) = withContext(Dispatchers.IO) {
    settingsDao.setRecitationPauseSeconds(seconds.coerceIn(0, 10))
  }

  suspend fun setBlockRepeatCount(count: Int) = withContext(Dispatchers.IO) {
    settingsDao.setBlockRepeatCount(count.coerceIn(1, 10))
  }

  suspend fun setWordHidePercent(percent: Int) = withContext(Dispatchers.IO) {
    settingsDao.setWordHidePercent(percent.coerceIn(10, 100))
  }

  suspend fun setDailyTargets(newTarget: Int, reviewTarget: Int) = withContext(Dispatchers.IO) {
    settingsDao.setDailyNewTarget(newTarget.coerceIn(1, 100))
    settingsDao.setDailyReviewTarget(reviewTarget.coerceIn(1, 200))
  }

  suspend fun setQuietHoursEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setQuietHoursEnabled(enabled)
  }

  suspend fun setQuietHoursWindow(startMinutes: Int, endMinutes: Int) = withContext(Dispatchers.IO) {
    settingsDao.setQuietHoursWindow(startMinutes.coerceIn(0, 1439), endMinutes.coerceIn(0, 1439))
  }

  suspend fun snoozeForMinutes(minutes: Int) = withContext(Dispatchers.IO) {
    val until = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
    settingsDao.setSnoozeUntil(until)
  }

  suspend fun setSkipNextUnlock(skip: Boolean) = withContext(Dispatchers.IO) {
    settingsDao.setSkipNextUnlock(skip)
  }

  private fun isValidAyah(ayah: AyahEntity): Boolean {
    if (ayah.textArabic.trim() == "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ") {
      return (ayah.surahNumber == 1 && ayah.ayahNumberInSurah == 1) ||
        (ayah.surahNumber == 27 && ayah.ayahNumberInSurah == 30)
    }
    return ayah.textArabic.isNotBlank()
  }

  suspend fun getAyahsBlock(startAyahId: Int, count: Int): List<AyahEntity> = withContext(Dispatchers.IO) {
    val safeCount = count.coerceIn(1, 10)
    val neededIds = (0 until safeCount).map { (startAyahId + it).coerceAtMost(6236) }.distinct()

    val existing = quranDao.getAyahsRangeSync(neededIds.first(), neededIds.last())
      .filter { neededIds.contains(it.id) && isValidAyah(it) }

    val missingIds = neededIds.filter { id -> existing.none { it.id == id } }
    if (missingIds.isNotEmpty()) {
      val surahsToFetch = missingIds.mapNotNull { id ->
        QuranSurahDirectory.surahs.lastOrNull { it.startAyahGlobalId <= id }?.number
      }.distinct()

      for (surahNum in surahsToFetch) {
        downloadSurahOnline(surahNum)
      }
    }

    val updated = quranDao.getAyahsRangeSync(neededIds.first(), neededIds.last())
      .filter { neededIds.contains(it.id) && isValidAyah(it) }
      .sortedBy { it.id }

    if (updated.isNotEmpty()) {
      return@withContext updated
    }

    neededIds.mapNotNull { id ->
      QuranSeedData.initialAyahs.find { it.id == id } ?: getAyahOrFallback(id)
    }
  }

  /**
   * Atomically evaluates unlock enablement, skip-next-session, snooze, quiet hours, and
   * clock-skew-safe cooldown under a mutex, recording the trigger timestamp if allowed.
   */
  suspend fun evaluateAndConsumeUnlockTrigger(
    nowMs: Long = System.currentTimeMillis(),
    minuteOfDay: Int = currentMinuteOfDay(nowMs)
  ): UnlockTriggerDecision = withContext(Dispatchers.IO) {
    unlockMutex.withLock {
      val settings = settingsDao.getSettingsSync() ?: return@withLock UnlockTriggerDecision(true)
      if (!settings.unlockDisplayEnabled) {
        return@withLock UnlockTriggerDecision(false, "disabled")
      }
      if (settings.skipNextUnlock) {
        settingsDao.setSkipNextUnlock(false)
        return@withLock UnlockTriggerDecision(false, "skipped_once")
      }
      if (settings.snoozeUntilTimestamp > nowMs) {
        return@withLock UnlockTriggerDecision(false, "snoozed")
      }
      if (
        QuietHoursEvaluator.isInsideQuietWindow(
          enabled = settings.quietHoursEnabled,
          minuteOfDay = minuteOfDay,
          startMinutes = settings.quietHoursStartMinutes,
          endMinutes = settings.quietHoursEndMinutes
        )
      ) {
        return@withLock UnlockTriggerDecision(false, "quiet_hours")
      }
      if (settings.lastUnlockTriggeredTimestamp > 0L) {
        val elapsed = nowMs - settings.lastUnlockTriggeredTimestamp
        val minIntervalMillis = maxOf(settings.cooldownMinutes * 60_000L, 3_000L)
        // Guard against clock jumping backwards (elapsed < 0 means allow trigger and reset timestamp)
        if (elapsed in 0 until minIntervalMillis) {
          val reason = if (settings.cooldownMinutes > 0 && elapsed >= 3_000L) "cooldown" else "debounce"
          return@withLock UnlockTriggerDecision(false, reason)
        }
      }

      settingsDao.updateLastUnlockTimestamp(nowMs)
      UnlockTriggerDecision(true)
    }
  }

  suspend fun recordUnlockTriggered() = withContext(Dispatchers.IO) {
    settingsDao.updateLastUnlockTimestamp(System.currentTimeMillis())
  }

  suspend fun isCooldownActive(): Boolean = withContext(Dispatchers.IO) {
    val settings = settingsDao.getSettingsSync() ?: return@withContext false
    if (!settings.unlockDisplayEnabled) return@withContext true
    if (settings.snoozeUntilTimestamp > System.currentTimeMillis()) return@withContext true
    if (settings.cooldownMinutes <= 0) return@withContext false

    val lastTrigger = settings.lastUnlockTriggeredTimestamp
    if (lastTrigger <= 0L) return@withContext false
    val elapsed = System.currentTimeMillis() - lastTrigger
    val cooldownMillis = settings.cooldownMinutes * 60_000L
    elapsed in 0 until cooldownMillis
  }

  suspend fun getAyahOrFallback(id: Int): AyahEntity? = withContext(Dispatchers.IO) {
    val local = quranDao.getAyahByIdSync(id)
    if (local != null && isValidAyah(local)) {
      return@withContext local
    }

    val seed = QuranSeedData.initialAyahs.find { it.id == id }
    if (seed != null) {
      quranDao.insertAyahIgnoreConflict(seed)
      return@withContext quranDao.getAyahByIdSync(id) ?: seed
    }

    val surahInfo = QuranSurahDirectory.surahs.lastOrNull { it.startAyahGlobalId <= id }
      ?: QuranSurahDirectory.surahs.first()

    val success = downloadSurahOnline(surahInfo.number)
    if (success) {
      val fetched = quranDao.getAyahByIdSync(id)
      if (fetched != null && isValidAyah(fetched)) {
        return@withContext fetched
      }
    }

    val offset = (id - surahInfo.startAyahGlobalId) + 1
    val reciter = settingsDao.getSettingsSync()?.selectedReciter ?: "Husary_128kbps"
    AyahEntity(
      id = id,
      surahNumber = surahInfo.number,
      surahNameArabic = surahInfo.nameArabic,
      surahNameEnglish = surahInfo.nameEnglish,
      ayahNumberInSurah = offset.coerceAtLeast(1),
      juzNumber = 1,
      textArabic = "﴿ سورة ${surahInfo.nameArabic} - آية $offset ﴾",
      textEnglish = "Ayah $offset of Surah ${surahInfo.nameEnglish}",
      textTransliteration = "Surah ${surahInfo.nameEnglish} : Ayah $offset",
      audioUrl = QuranSeedData.formatAudioUrl(surahInfo.number, offset.coerceAtLeast(1), reciter)
    )
  }

  suspend fun cacheSurroundingAyahs(centerAyahId: Int) = withContext(Dispatchers.IO) {
    val settings = settingsDao.getSettingsSync()
    val reciter = settings?.selectedReciter ?: "Husary_128kbps"
    val cacheAudio = settings?.offlineAudioCacheEnabled ?: true
    if (!cacheAudio) return@withContext

    audioCacheManager.setCacheLimitMb(settings?.cacheLimitMb ?: AudioCacheManager.DEFAULT_CACHE_LIMIT_MB)
    val startId = (centerAyahId - 5).coerceAtLeast(1)
    val endId = (centerAyahId + 5).coerceAtMost(6236)
    val ayahs = quranDao.getAyahsRangeSync(startId, endId)
    for (ayah in ayahs) {
      if (!audioCacheManager.isAudioCached(ayah.surahNumber, ayah.ayahNumberInSurah, reciter)) {
        val url = QuranSeedData.formatAudioUrl(ayah.surahNumber, ayah.ayahNumberInSurah, reciter)
        audioCacheManager.cacheAudioForAyah(ayah.surahNumber, ayah.ayahNumberInSurah, reciter, url)
      }
    }
  }

  suspend fun downloadSurahOnline(surahNumber: Int): Boolean = withContext(Dispatchers.IO) {
    try {
      val response = apiService.getSurahEditions(surahNumber)
      if (response.isSuccessful) {
        val data = response.body()?.data ?: return@withContext false
        val uthmaniEdition = data.find { it.ayahs.isNotEmpty() } ?: return@withContext false
        val englishEdition = data.getOrNull(1)

        val surahInfo = QuranSurahDirectory.getSurahByNumber(surahNumber)
        val entities = uthmaniEdition.ayahs.mapIndexed { index, remoteAyah ->
          val enText = englishEdition?.ayahs?.getOrNull(index)?.text ?: "Translation not available"
          AyahEntity(
            id = remoteAyah.number,
            surahNumber = surahNumber,
            surahNameArabic = surahInfo?.nameArabic ?: uthmaniEdition.name,
            surahNameEnglish = surahInfo?.nameEnglish ?: uthmaniEdition.englishName,
            ayahNumberInSurah = remoteAyah.numberInSurah,
            juzNumber = remoteAyah.juz,
            textArabic = remoteAyah.text,
            textEnglish = enText,
            textTransliteration = "Surah ${surahInfo?.nameEnglish} : Ayah ${remoteAyah.numberInSurah}",
            audioUrl = QuranSeedData.formatAudioUrl(surahNumber, remoteAyah.numberInSurah)
          )
        }
        // Immutable content write — NEVER overwrites ayah_progress!
        quranDao.upsertAyahContentPreservingProgress(entities)
        true
      } else {
        AppLogger.warn("QuranRepository", "Surah $surahNumber download failed: HTTP ${response.code()}")
        false
      }
    } catch (e: Exception) {
      AppLogger.error("QuranRepository", "Error downloading Surah $surahNumber", e)
      false
    }
  }

  private fun currentMinuteOfDay(nowMs: Long): Int {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
  }

  companion object {
    @Volatile
    private var INSTANCE: QuranRepository? = null

    fun getInstance(context: Context): QuranRepository {
      return INSTANCE ?: synchronized(this) {
        val db = QuranDatabase.getDatabase(context)
        val cacheManager = AudioCacheManager(context)
        val instance = QuranRepository(db.quranDao(), db.ayahProgressDao(), db.settingsDao(), cacheManager)
        INSTANCE = instance
        instance
      }
    }
  }
}
