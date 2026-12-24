package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.QuranApplication
import com.example.audio.AudioPlayerState
import com.example.audio.QuranAudioPlayer
import com.example.data.backup.BackupImportResult
import com.example.data.backup.BackupManager
import com.example.data.local.AyahEntity
import com.example.data.local.AyahProgressEntity
import com.example.data.local.DailyHistoryEntity
import com.example.data.local.QuranSeedData
import com.example.data.local.UserSettingsEntity
import com.example.data.model.QuranSurahDirectory
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.OfflineDownloadProgress
import com.example.data.repository.QuranRepository
import com.example.diagnostics.AppLogger
import com.example.memorization.DifficultyBreakdown
import com.example.memorization.MemorizationMode
import com.example.memorization.MemorizationStatsCalculator
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.service.UnlockMonitorService
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
import com.example.ui.text.sanitizeLinkingColorHex
import com.example.ui.text.sanitizePersonalHighlightColorHex
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuranUiState(
  val currentAyah: AyahEntity? = null,
  val currentAyahs: List<AyahEntity> = emptyList(),
  val settings: UserSettingsEntity = UserSettingsEntity(),
  val themeMode: AppThemeMode = AppThemeMode.LIGHT,
  val defaultMemorizationMode: MemorizationMode = MemorizationMode.HIFZ,
  val arabicLineSpacing: Float = ThemePreferences.DEFAULT_ARABIC_LINE_SPACING,
  val highlightLinkingWords: Boolean = false,
  val linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
  val personalHighlightsEnabled: Boolean = true,
  val personalHighlightColorHex: String = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
  val personalWordHighlights: Map<String, String> = emptyMap(),
  val completedCount: Int = 0,
  val totalRepetitions: Int = 0,
  val currentStreakDays: Int = 0,
  val bestStreakDays: Int = 0,
  val difficultyBreakdown: DifficultyBreakdown = DifficultyBreakdown(),
  val selectedSurahAyahs: List<AyahEntity> = emptyList(),
  val selectedSurahNumber: Int = 1,
  val audioState: AudioPlayerState = AudioPlayerState(),
  val cacheSizeFormatted: String = "0.00 MB",
  val cachedAyahsCount: Int = 0,
  val downloadedSurahsCount: Int = 0,
  val offlineDownload: OfflineDownloadProgress = OfflineDownloadProgress(),
  val progressByAyahId: Map<Int, AyahProgressEntity> = emptyMap(),
  val bookmarkedAyahIds: Set<Int> = emptySet(),
  val dueReviewAyahIds: List<Int> = emptyList(),
  val recentDailyHistory: List<DailyHistoryEntity> = emptyList(),
  val allDailyHistory: List<DailyHistoryEntity> = emptyList(),
  val similarVerses: List<SimilarVerseFinder.SimilarVerseMatch> = emptyList(),
  val nextVerseHint: AyahEntity? = null,
  val isSurahDownloading: Boolean = false,
  val userMessage: String? = null
)

class QuranViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as QuranApplication
  private val repository: QuranRepository = app.repository
  private val audioPlayer: QuranAudioPlayer = app.audioPlayer
  private val audioCacheManager = app.audioCacheManager
  private val themePreferences: ThemePreferences = app.themePreferences

  private var selectedSurahJob: Job? = null
  private var fullDownloadJob: Job? = null

  @Volatile
  private var cancelFullDownloadRequested: Boolean = false

  private val _uiState = MutableStateFlow(
    QuranUiState(
      currentAyah = QuranSeedData.initialAyahs.first(),
      currentAyahs = listOf(QuranSeedData.initialAyahs.first()),
      selectedSurahAyahs = QuranSeedData.initialAyahs.filter { it.surahNumber == 1 }
    )
  )
  val uiState: StateFlow<QuranUiState> = _uiState.asStateFlow()

  val audioState: StateFlow<AudioPlayerState> = audioPlayer.playerState

  init {
    viewModelScope.launch {
      repository.settingsFlow.collect { settings ->
        val safeSettings = settings ?: UserSettingsEntity()
        audioPlayer.setPauseBetweenVersesSeconds(safeSettings.recitationPauseSeconds)
        audioPlayer.setBlockRepeatCount(safeSettings.blockRepeatCount)
        audioCacheManager.setCacheLimitMb(safeSettings.cacheLimitMb)

        val count = safeSettings.versesCount.coerceIn(1, 10)
        val ayahsList = repository.getAyahsBlock(safeSettings.currentAyahId, count)
        val currAyah = ayahsList.firstOrNull()
          ?: repository.getAyahByIdSync(safeSettings.currentAyahId)
          ?: QuranSeedData.initialAyahs.first()

        _uiState.update {
          it.copy(
            settings = safeSettings,
            currentAyah = currAyah,
            currentAyahs = ayahsList
          )
        }
        refreshExerciseContext(currAyah, ayahsList)
      }
    }

    viewModelScope.launch {
      repository.completedAyahsCount.collect { completed ->
        _uiState.update { it.copy(completedCount = completed) }
      }
    }

    viewModelScope.launch {
      repository.totalRepetitionsCount.collect { repetitions ->
        _uiState.update { it.copy(totalRepetitions = repetitions) }
      }
    }

    viewModelScope.launch {
      repository.allProgressFlow.collect { progressList ->
        val map = progressList.associateBy { it.ayahId }
        val bookmarks = progressList.filter { it.isBookmarked }.map { it.ayahId }.toSet()
        _uiState.update { state ->
          val stats = MemorizationStatsCalculator.compute(progressList, state.allDailyHistory)
          state.copy(
            progressByAyahId = map,
            bookmarkedAyahIds = bookmarks,
            currentStreakDays = stats.currentStreakDays,
            bestStreakDays = stats.bestStreakDays,
            difficultyBreakdown = stats.difficultyBreakdown
          )
        }
      }
    }

    viewModelScope.launch {
      repository.getDueRevisionQueueFlow().collect { dueList ->
        _uiState.update { it.copy(dueReviewAyahIds = dueList.map { p -> p.ayahId }) }
      }
    }

    viewModelScope.launch {
      repository.recentDailyHistoryFlow.collect { history ->
        _uiState.update { it.copy(recentDailyHistory = history) }
      }
    }

    viewModelScope.launch {
      repository.allDailyHistoryFlow.collect { allHistory ->
        _uiState.update { state ->
          val stats = MemorizationStatsCalculator.compute(state.progressByAyahId.values.toList(), allHistory)
          state.copy(
            allDailyHistory = allHistory,
            currentStreakDays = stats.currentStreakDays,
            bestStreakDays = stats.bestStreakDays,
            difficultyBreakdown = stats.difficultyBreakdown
          )
        }
      }
    }

    viewModelScope.launch {
      audioPlayer.playerState.collect { aState ->
        _uiState.update { it.copy(audioState = aState) }
      }
    }

    viewModelScope.launch {
      themePreferences.themeModeFlow.collect { mode ->
        _uiState.update { it.copy(themeMode = mode) }
      }
    }

    viewModelScope.launch {
      themePreferences.repeatSingleVerseAudioFlow.collect { repeatSingle ->
        audioPlayer.setRepeatSingleVerse(repeatSingle)
      }
    }

    viewModelScope.launch {
      themePreferences.highlightLinkingWordsFlow.collect { enabled ->
        _uiState.update { it.copy(highlightLinkingWords = enabled) }
      }
    }

    viewModelScope.launch {
      themePreferences.linkingWordsColorHexFlow.collect { hex ->
        _uiState.update { it.copy(linkingWordsColorHex = sanitizeLinkingColorHex(hex)) }
      }
    }

    viewModelScope.launch {
      themePreferences.personalHighlightsEnabledFlow.collect { enabled ->
        _uiState.update { it.copy(personalHighlightsEnabled = enabled) }
      }
    }

    viewModelScope.launch {
      themePreferences.personalHighlightColorHexFlow.collect { hex ->
        _uiState.update { it.copy(personalHighlightColorHex = sanitizePersonalHighlightColorHex(hex)) }
      }
    }

    viewModelScope.launch {
      themePreferences.personalWordHighlightsFlow.collect { map ->
        _uiState.update { it.copy(personalWordHighlights = map) }
      }
    }

    viewModelScope.launch {
      themePreferences.defaultMemorizationModeFlow.collect { mode ->
        _uiState.update { it.copy(defaultMemorizationMode = mode) }
      }
    }

    viewModelScope.launch {
      themePreferences.arabicLineSpacingFlow.collect { spacing ->
        _uiState.update { it.copy(arabicLineSpacing = spacing) }
      }
    }

    loadSelectedSurah(1)
    refreshCacheInfo()
  }

  private fun refreshExerciseContext(currAyah: AyahEntity, currentBlock: List<AyahEntity>) {
    viewModelScope.launch {
      val lastId = currentBlock.lastOrNull()?.id ?: currAyah.id
      val nextVerse = if (lastId < 6236) repository.getAyahByIdSync(lastId + 1) else null
      val localPool = repository.getAllAyahsSync()
      val matches = SimilarVerseFinder.findSimilar(currAyah, localPool, maxResults = 4)
      _uiState.update {
        it.copy(
          nextVerseHint = nextVerse,
          similarVerses = matches
        )
      }
    }
  }

  fun loadSelectedSurah(surahNumber: Int) {
    _uiState.update { it.copy(selectedSurahNumber = surahNumber) }
    selectedSurahJob?.cancel()
    selectedSurahJob = viewModelScope.launch {
      repository.getAyahsBySurah(surahNumber).collect { ayahs ->
        _uiState.update { it.copy(selectedSurahAyahs = ayahs) }
      }
    }
  }

  fun onDoneClicked(
    onDismiss: () -> Unit,
    quality: ReviewQuality = ReviewQuality.GOOD,
    mode: MemorizationMode = uiState.value.defaultMemorizationMode
  ) {
    if (mode == MemorizationMode.TILAWA) {
      // Tilawa mode never modifies memorization progress or schedules.
      audioPlayer.pause()
      onDismiss()
      return
    }
    viewModelScope.launch {
      val state = uiState.value
      val currentId = state.settings.currentAyahId
      val nextId = if (mode == MemorizationMode.MURAJAA) {
        repository.reviewAyahWithQuality(currentId, quality)
        val queue = prioritizeReviewQueue(state)
        val nextInQueue = queue.firstOrNull { it != currentId }
        if (nextInQueue != null) {
          repository.setCurrentAyah(nextInQueue)
          nextInQueue
        } else {
          currentId
        }
      } else {
        repository.markDoneAndAdvance(currentId, quality)
      }
      val count = state.settings.versesCount.coerceIn(1, 10)
      val nextAyahs = repository.getAyahsBlock(nextId, count)
      val first = nextAyahs.firstOrNull()
      _uiState.update {
        it.copy(
          settings = it.settings.copy(currentAyahId = nextId),
          currentAyah = first,
          currentAyahs = nextAyahs
        )
      }
      if (first != null) refreshExerciseContext(first, nextAyahs)
      audioPlayer.pause()
      onDismiss()
    }
  }

  private fun prioritizeReviewQueue(state: QuranUiState): List<Int> {
    // Prioritize scheduled due passages first, then bookmarked/difficult passages.
    return (state.dueReviewAyahIds + state.bookmarkedAyahIds.toList()).distinct()
  }

  fun jumpToNextReviewPassageIfAvailable() {
    val state = uiState.value
    val queue = prioritizeReviewQueue(state)
    val currentId = state.settings.currentAyahId
    if (queue.isNotEmpty() && currentId !in queue) {
      selectAyahToMemorize(queue.first())
    }
  }

  fun navigateNextForMode(mode: MemorizationMode) {
    if (mode == MemorizationMode.MURAJAA) {
      val queue = prioritizeReviewQueue(uiState.value)
      if (queue.isNotEmpty()) {
        val currentIdx = queue.indexOf(uiState.value.settings.currentAyahId)
        val targetId = if (currentIdx in queue.indices) {
          queue[(currentIdx + 1) % queue.size]
        } else {
          queue.first()
        }
        selectAyahToMemorize(targetId)
        return
      }
    }
    nextAyah()
  }

  fun navigatePreviousForMode(mode: MemorizationMode) {
    if (mode == MemorizationMode.MURAJAA) {
      val queue = prioritizeReviewQueue(uiState.value)
      if (queue.isNotEmpty()) {
        val currentIdx = queue.indexOf(uiState.value.settings.currentAyahId)
        val targetId = if (currentIdx in queue.indices) {
          queue[(currentIdx - 1 + queue.size) % queue.size]
        } else {
          queue.first()
        }
        selectAyahToMemorize(targetId)
        return
      }
    }
    previousAyah()
  }

  fun reviewAyahWithQuality(ayahId: Int, quality: ReviewQuality) {
    viewModelScope.launch {
      repository.reviewAyahWithQuality(ayahId, quality)
      _uiState.update { it.copy(userMessage = "Scheduled next review (${quality.label})") }
    }
  }

  fun toggleBookmark(ayahId: Int) {
    viewModelScope.launch {
      val nowBookmarked = repository.toggleBookmark(ayahId)
      _uiState.update {
        it.copy(userMessage = if (nowBookmarked) "Bookmarked as difficult verse" else "Bookmark removed")
      }
    }
  }

  fun onRepeatClicked(
    onDismiss: () -> Unit = {},
    dismissAfter: Boolean = true
  ) {
    viewModelScope.launch {
      val state = uiState.value
      val ayahs = if (state.currentAyahs.isNotEmpty()) state.currentAyahs else listOfNotNull(state.currentAyah)
      repository.repeatPassage(ayahs.map { it.id })
      val count = state.settings.versesCount.coerceIn(1, 10)
      val updatedAyahs = repository.getAyahsBlock(state.settings.currentAyahId, count)
      _uiState.update {
        it.copy(
          currentAyah = updatedAyahs.firstOrNull(),
          currentAyahs = updatedAyahs
        )
      }
      if (dismissAfter) {
        audioPlayer.pause()
        onDismiss()
      }
    }
  }

  fun snoozeUnlock(minutes: Int) {
    viewModelScope.launch {
      repository.snoozeForMinutes(minutes)
      _uiState.update {
        it.copy(userMessage = if (minutes > 0) "Unlock reminders snoozed for $minutes min" else "Snooze cleared")
      }
    }
  }

  fun skipNextUnlockSession() {
    viewModelScope.launch {
      repository.setSkipNextUnlock(true)
      _uiState.update { it.copy(userMessage = "Next unlock session will be skipped") }
    }
  }

  fun nextAyah() {
    viewModelScope.launch {
      val state = uiState.value
      val jump = state.settings.verseJumpStep.coerceAtLeast(1)
      val nextId = (state.settings.currentAyahId + jump).coerceAtMost(6236)
      repository.setCurrentAyah(nextId)
      val count = state.settings.versesCount.coerceIn(1, 10)
      val ayahs = repository.getAyahsBlock(nextId, count)
      val first = ayahs.firstOrNull()
      _uiState.update {
        it.copy(
          currentAyah = first,
          currentAyahs = ayahs
        )
      }
      if (first != null) refreshExerciseContext(first, ayahs)
      audioPlayer.pause()
    }
  }

  fun previousAyah() {
    viewModelScope.launch {
      val state = uiState.value
      val jump = state.settings.verseJumpStep.coerceAtLeast(1)
      val prevId = (state.settings.currentAyahId - jump).coerceAtLeast(1)
      repository.setCurrentAyah(prevId)
      val count = state.settings.versesCount.coerceIn(1, 10)
      val ayahs = repository.getAyahsBlock(prevId, count)
      val first = ayahs.firstOrNull()
      _uiState.update {
        it.copy(
          currentAyah = first,
          currentAyahs = ayahs
        )
      }
      if (first != null) refreshExerciseContext(first, ayahs)
      audioPlayer.pause()
    }
  }

  fun selectAyahToMemorize(ayahId: Int) {
    viewModelScope.launch {
      repository.setCurrentAyah(ayahId)
      val count = uiState.value.settings.versesCount.coerceIn(1, 10)
      val ayahs = repository.getAyahsBlock(ayahId, count)
      val ayah = ayahs.firstOrNull() ?: repository.getAyahOrFallback(ayahId)
      _uiState.update {
        it.copy(
          currentAyah = ayah,
          currentAyahs = ayahs,
          userMessage = "Active Ayah set to Ayah $ayahId"
        )
      }
      if (ayah != null) refreshExerciseContext(ayah, ayahs)
    }
  }

  fun selectSurahAndAyah(surahNumber: Int, ayahNumberInSurah: Int) {
    val surahInfo = QuranSurahDirectory.getSurahByNumber(surahNumber) ?: return
    val clampedAyah = ayahNumberInSurah.coerceIn(1, surahInfo.numberOfAyahs)
    val globalId = QuranSurahDirectory.getGlobalAyahId(surahNumber, clampedAyah)
    viewModelScope.launch {
      repository.setCurrentAyah(globalId)
      val count = uiState.value.settings.versesCount.coerceIn(1, 10)
      val ayahs = repository.getAyahsBlock(globalId, count)
      val ayah = ayahs.firstOrNull() ?: repository.getAyahOrFallback(globalId)
      _uiState.update {
        it.copy(
          currentAyah = ayah,
          currentAyahs = ayahs,
          userMessage = "Selected Surah ${surahInfo.nameEnglish} (${surahInfo.nameArabic}) : Ayah $clampedAyah"
        )
      }
      if (ayah != null) refreshExerciseContext(ayah, ayahs)
    }
  }

  fun toggleAudioPlayback(ayah: AyahEntity? = null) {
    val reciter = uiState.value.settings.selectedReciter
    val currentAyahs = uiState.value.currentAyahs
    val aState = uiState.value.audioState
    if (ayah == null && currentAyahs.size > 1) {
      audioPlayer.togglePlaylist(
        ayahs = currentAyahs,
        reciter = reciter,
        startIndex = aState.selectedStartIndex,
        repeatSingleVerse = aState.repeatSingleVerse
      )
    } else {
      val targetAyah = ayah ?: uiState.value.currentAyah ?: return
      audioPlayer.togglePlayPause(targetAyah.surahNumber, targetAyah.ayahNumberInSurah, reciter)
    }
  }

  fun selectAudioStartVerse(index: Int) {
    val currentAyahs = uiState.value.currentAyahs
    if (currentAyahs.isEmpty()) return
    val safeIndex = index.coerceIn(0, currentAyahs.size - 1)
    val wasPlaying = uiState.value.audioState.isPlaying
    audioPlayer.setSelectedStartIndex(safeIndex, currentAyahs.size)
    if (wasPlaying) {
      audioPlayer.playAyahsFromIndex(
        ayahs = currentAyahs,
        startIndex = safeIndex,
        reciter = uiState.value.settings.selectedReciter,
        repeatSingleVerse = uiState.value.audioState.repeatSingleVerse
      )
    }
  }

  fun toggleAudioRepeatSingleVerse() {
    val newRepeatSingle = !uiState.value.audioState.repeatSingleVerse
    audioPlayer.setRepeatSingleVerse(newRepeatSingle)
    viewModelScope.launch {
      themePreferences.setRepeatSingleVerseAudio(newRepeatSingle)
    }
  }

  fun pauseAudio() = audioPlayer.pause()
  fun replayAudio() = audioPlayer.replay()
  fun seekAudio(positionMs: Long) = audioPlayer.seekTo(positionMs)
  fun cycleAudioSpeed() = audioPlayer.cyclePlaybackSpeed()
  fun setAudioSpeed(speed: Float) = audioPlayer.setPlaybackSpeed(speed)

  fun skipAudioPrevious() {
    val state = uiState.value
    audioPlayer.skipToPreviousVerse(state.currentAyahs, state.settings.selectedReciter)
  }

  fun skipAudioNext() {
    val state = uiState.value
    audioPlayer.skipToNextVerse(state.currentAyahs, state.settings.selectedReciter)
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { themePreferences.setThemeMode(mode) }
  }

  fun setDefaultMemorizationMode(mode: MemorizationMode) {
    viewModelScope.launch { themePreferences.setDefaultMemorizationMode(mode) }
  }

  fun setArabicLineSpacing(multiplier: Float) {
    viewModelScope.launch { themePreferences.setArabicLineSpacing(multiplier) }
  }

  fun setHighlightLinkingWords(enabled: Boolean) {
    viewModelScope.launch { themePreferences.setHighlightLinkingWords(enabled) }
  }

  fun setLinkingWordsColorHex(hex: String) {
    viewModelScope.launch { themePreferences.setLinkingWordsColorHex(sanitizeLinkingColorHex(hex)) }
  }

  fun setPersonalHighlightsEnabled(enabled: Boolean) {
    viewModelScope.launch { themePreferences.setPersonalHighlightsEnabled(enabled) }
  }

  fun setPersonalHighlightColorHex(hex: String) {
    viewModelScope.launch { themePreferences.setPersonalHighlightColorHex(sanitizePersonalHighlightColorHex(hex)) }
  }

  fun setPersonalWordHighlight(
    surahNumber: Int,
    ayahNumberInSurah: Int,
    wordIndex: Int,
    colorHex: String
  ) {
    viewModelScope.launch {
      themePreferences.setPersonalWordHighlight(surahNumber, ayahNumberInSurah, wordIndex, colorHex)
    }
  }

  fun removePersonalWordHighlight(
    surahNumber: Int,
    ayahNumberInSurah: Int,
    wordIndex: Int
  ) {
    viewModelScope.launch {
      themePreferences.removePersonalWordHighlight(surahNumber, ayahNumberInSurah, wordIndex)
    }
  }

  suspend fun exportBackupJson(): String {
    val state = uiState.value
    val allAyahs = repository.getAllAyahsSync()
    val allProgress = repository.getAllProgressSync()
    val allHistory = repository.getAllDailyHistorySync()
    return BackupManager.exportToJson(
      settings = state.settings,
      themeMode = state.themeMode,
      repeatSingleVerseAudio = state.audioState.repeatSingleVerse,
      allAyahs = allAyahs,
      highlightLinkingWords = state.highlightLinkingWords,
      linkingWordsColorHex = state.linkingWordsColorHex,
      progressEntities = allProgress,
      dailyHistoryEntities = allHistory,
      personalHighlightsEnabled = state.personalHighlightsEnabled,
      personalHighlightColorHex = state.personalHighlightColorHex,
      personalWordHighlights = state.personalWordHighlights
    )
  }

  fun importBackupJson(rawJson: String) {
    viewModelScope.launch {
      when (val result = BackupManager.parseAndValidate(rawJson)) {
        is BackupImportResult.Success -> {
          val backup = result.backup
          repository.restoreBackup(backup)
          themePreferences.setThemeMode(backup.themeMode)
          themePreferences.setRepeatSingleVerseAudio(backup.repeatSingleVerseAudio)
          themePreferences.setHighlightLinkingWords(backup.highlightLinkingWords)
          themePreferences.setLinkingWordsColorHex(backup.linkingWordsColorHex)
          themePreferences.setPersonalHighlightsEnabled(backup.personalHighlightsEnabled)
          themePreferences.setPersonalHighlightColorHex(backup.personalHighlightColorHex)
          themePreferences.replacePersonalWordHighlights(backup.personalWordHighlights)
          audioPlayer.setRepeatSingleVerse(backup.repeatSingleVerseAudio)
          audioPlayer.setPauseBetweenVersesSeconds(backup.settings.recitationPauseSeconds)
          audioPlayer.setBlockRepeatCount(backup.settings.blockRepeatCount)
          val count = backup.settings.versesCount.coerceIn(1, 10)
          val ayahs = repository.getAyahsBlock(backup.settings.currentAyahId, count)
          _uiState.update {
            it.copy(
              currentAyah = ayahs.firstOrNull(),
              currentAyahs = ayahs,
              themeMode = backup.themeMode,
              highlightLinkingWords = backup.highlightLinkingWords,
              linkingWordsColorHex = backup.linkingWordsColorHex,
              personalHighlightsEnabled = backup.personalHighlightsEnabled,
              personalHighlightColorHex = backup.personalHighlightColorHex,
              personalWordHighlights = backup.personalWordHighlights,
              userMessage = "Backup restored (${backup.progress.size} progress entries)"
            )
          }
          refreshCacheInfo()
        }
        is BackupImportResult.Error -> {
          AppLogger.warn("BackupImport", "Invalid backup rejected: ${result.message}")
          _uiState.update { it.copy(userMessage = "Import failed: ${result.message}") }
        }
      }
    }
  }

  fun clearAllUserData() {
    viewModelScope.launch {
      repository.resetAllProgress()
      repository.updateSettings(UserSettingsEntity())
      themePreferences.resetPreferences()
      audioCacheManager.clearAudioCache()
      audioPlayer.release()
      audioPlayer.setRepeatSingleVerse(false)
      val firstAyahs = repository.getAyahsBlock(1, 1)
      refreshCacheInfo()
      _uiState.update {
        it.copy(
          currentAyah = firstAyahs.firstOrNull(),
          currentAyahs = firstAyahs,
          themeMode = AppThemeMode.LIGHT,
          highlightLinkingWords = false,
          linkingWordsColorHex = DEFAULT_LINKING_WORDS_COLOR_HEX,
          personalHighlightsEnabled = true,
          personalHighlightColorHex = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
          personalWordHighlights = emptyMap(),
          userMessage = "All local user data and cache cleared"
        )
      }
    }
  }

  fun showMessage(message: String) {
    _uiState.update { it.copy(userMessage = message) }
  }

  fun updateCurrentAyahRepetition(count: Int) {
    viewModelScope.launch {
      val safeCount = count.coerceAtLeast(0)
      val state = uiState.value
      val currentId = state.settings.currentAyahId
      repository.setAyahRepetitionCount(currentId, safeCount)
      val updatedAyah = repository.getAyahByIdSync(currentId)
      _uiState.update { prev ->
        val updatedList = if (updatedAyah != null) {
          prev.currentAyahs.map { if (it.id == currentId) updatedAyah else it }
        } else {
          prev.currentAyahs
        }
        prev.copy(
          currentAyah = updatedAyah ?: prev.currentAyah,
          currentAyahs = updatedList
        )
      }
    }
  }

  fun incrementCurrentAyahRepetition() {
    viewModelScope.launch {
      val currentAyah = uiState.value.currentAyah ?: return@launch
      updateCurrentAyahRepetition(currentAyah.repetitionCount + 1)
    }
  }

  fun decrementCurrentAyahRepetition() {
    viewModelScope.launch {
      val currentAyah = uiState.value.currentAyah ?: return@launch
      updateCurrentAyahRepetition((currentAyah.repetitionCount - 1).coerceAtLeast(0))
    }
  }

  fun setUnlockEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setUnlockDisplayEnabled(enabled)
      if (enabled) UnlockMonitorService.startService(app) else UnlockMonitorService.stopService(app)
    }
  }

  fun setCooldownMinutes(minutes: Int) {
    viewModelScope.launch { repository.setCooldownMinutes(minutes) }
  }

  fun setSelectedReciter(reciter: String) {
    viewModelScope.launch {
      repository.setSelectedReciter(reciter)
      audioPlayer.release()
      refreshCacheInfo()
    }
  }

  fun setArabicFontSize(sizeSp: Int) {
    viewModelScope.launch { repository.setArabicFontSize(sizeSp) }
  }

  fun setShowTranslation(show: Boolean) {
    viewModelScope.launch { repository.setShowTranslation(show) }
  }

  fun setShowTransliteration(show: Boolean) {
    viewModelScope.launch { repository.setShowTransliteration(show) }
  }

  fun setAutoPlay(autoPlay: Boolean) {
    viewModelScope.launch { repository.setAutoPlayAudio(autoPlay) }
  }

  fun setRepeatCountGoal(goal: Int) {
    viewModelScope.launch { repository.setRepeatCountGoal(goal) }
  }

  fun setVersesCount(count: Int) {
    viewModelScope.launch {
      val clamped = count.coerceIn(1, 10)
      val clampedJump = uiState.value.settings.verseJumpStep.coerceIn(1, clamped)
      repository.setVersesCount(clamped)
      val currentId = uiState.value.settings.currentAyahId
      val ayahs = repository.getAyahsBlock(currentId, clamped)
      _uiState.update {
        it.copy(
          settings = it.settings.copy(versesCount = clamped, verseJumpStep = clampedJump),
          currentAyahs = ayahs,
          currentAyah = ayahs.firstOrNull(),
          userMessage = "Displaying $clamped ${if (clamped == 1) "verse" else "verses"} at once"
        )
      }
    }
  }

  fun setVerseJumpStep(step: Int) {
    viewModelScope.launch {
      val maxStep = uiState.value.settings.versesCount.coerceIn(1, 10)
      val clamped = step.coerceIn(1, maxStep)
      repository.setVerseJumpStep(clamped)
      _uiState.update {
        it.copy(userMessage = "Jump progression step set to $clamped ${if (clamped == 1) "verse" else "verses"}")
      }
    }
  }

  fun setCacheLimitMb(limitMb: Int) {
    viewModelScope.launch {
      repository.setCacheLimitMb(limitMb)
      refreshCacheInfo()
    }
  }

  fun setRecitationPauseSeconds(seconds: Int) {
    viewModelScope.launch {
      val clamped = seconds.coerceIn(0, 10)
      audioPlayer.setPauseBetweenVersesSeconds(clamped)
      repository.setRecitationPauseSeconds(clamped)
    }
  }

  fun setBlockRepeatCount(count: Int) {
    viewModelScope.launch {
      val clamped = count.coerceIn(1, 10)
      audioPlayer.setBlockRepeatCount(clamped)
      repository.setBlockRepeatCount(clamped)
    }
  }

  fun setWordHidePercent(percent: Int) {
    viewModelScope.launch { repository.setWordHidePercent(percent.coerceIn(10, 100)) }
  }

  fun setDailyTargets(newTarget: Int, reviewTarget: Int) {
    viewModelScope.launch { repository.setDailyTargets(newTarget, reviewTarget) }
  }

  fun setQuietHoursEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setQuietHoursEnabled(enabled) }
  }

  fun setQuietHoursWindow(startMinutes: Int, endMinutes: Int) {
    viewModelScope.launch { repository.setQuietHoursWindow(startMinutes, endMinutes) }
  }

  fun startDownloadFullQuran() {
    if (fullDownloadJob?.isActive == true) return
    cancelFullDownloadRequested = false
    fullDownloadJob = viewModelScope.launch {
      val result = repository.downloadAllMissingSurahs(
        isCancelled = { cancelFullDownloadRequested },
        onProgress = { progress ->
          _uiState.update { it.copy(offlineDownload = progress) }
        }
      )
      refreshCacheInfo()
      val msg = when {
        cancelFullDownloadRequested -> "Offline download paused (${result.completedSurahs}/${result.totalSurahs} Surahs)"
        result.failedSurahs == 0 -> "Complete Hafs Quran cached offline (${result.completedSurahs}/114 Surahs)"
        else -> "Downloaded ${result.completedSurahs}/114 Surahs (${result.failedSurahs} failed — retry anytime)"
      }
      _uiState.update { it.copy(userMessage = msg) }
    }
  }

  fun cancelDownloadFullQuran() {
    cancelFullDownloadRequested = true
  }

  fun resetAllProgress() {
    viewModelScope.launch {
      repository.resetAllProgress()
      val resetAyah = repository.getAyahByIdSync(1)
      _uiState.update {
        it.copy(
          currentAyah = resetAyah,
          currentAyahs = listOfNotNull(resetAyah),
          userMessage = "Memorization progress has been reset"
        )
      }
    }
  }

  fun clearUserMessage() {
    _uiState.update { it.copy(userMessage = null) }
  }

  fun refreshCacheInfo() {
    viewModelScope.launch {
      val downloadedSurahs = repository.getDownloadedSurahsCount()
      _uiState.update {
        it.copy(
          cacheSizeFormatted = audioCacheManager.getCacheSizeFormatted(),
          cachedAyahsCount = audioCacheManager.getCachedFilesCount(),
          downloadedSurahsCount = downloadedSurahs
        )
      }
    }
  }

  fun clearAudioCache() {
    audioCacheManager.clearAudioCache()
    refreshCacheInfo()
    _uiState.update { it.copy(userMessage = "Audio cache cleared") }
  }

  fun downloadSurah(surahNumber: Int) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSurahDownloading = true) }
      val success = repository.downloadSurahOnline(surahNumber)
      _uiState.update { it.copy(isSurahDownloading = false) }
      if (success) {
        loadSelectedSurah(surahNumber)
        _uiState.update {
          it.copy(userMessage = "Surah ${QuranSurahDirectory.getSurahByNumber(surahNumber)?.nameEnglish} downloaded for offline use")
        }
      } else {
        _uiState.update {
          it.copy(userMessage = "Could not download Surah. Please check internet connection.")
        }
      }
      refreshCacheInfo()
    }
  }

  override fun onCleared() {
    selectedSurahJob?.cancel()
    cancelFullDownloadRequested = true
    super.onCleared()
  }
}
