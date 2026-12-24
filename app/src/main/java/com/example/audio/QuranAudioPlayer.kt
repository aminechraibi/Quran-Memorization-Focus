package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.example.data.local.AyahEntity
import com.example.data.local.QuranSeedData
import com.example.diagnostics.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlayerState(
  val isPlaying: Boolean = false,
  val isLoading: Boolean = false,
  val isPausingBetweenVerses: Boolean = false,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val activeSurah: Int = 0,
  val activeAyah: Int = 0,
  val selectedStartIndex: Int = 0,
  val repeatSingleVerse: Boolean = false,
  val pauseBetweenVersesSeconds: Int = 0,
  val blockRepeatCount: Int = 1,
  val currentBlockIteration: Int = 1,
  val isOfflineCached: Boolean = false,
  val errorMessage: String? = null
)

class QuranAudioPlayer(
  private val context: Context,
  private val cacheManager: AudioCacheManager
) {

  private var mediaPlayer: MediaPlayer? = null
  private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
  private var progressTrackerJob: Job? = null
  private var pauseDelayJob: Job? = null
  private var currentPlaylist: List<Pair<Int, Int>> = emptyList()
  private var currentPlaylistIndex: Int = 0
  private var currentReciter: String = "Husary_128kbps"
  private var lastPlayedFromPlaylist: Boolean = false
  private var completedBlockRepeats: Int = 0

  private val _playerState = MutableStateFlow(AudioPlayerState())
  val playerState: StateFlow<AudioPlayerState> = _playerState.asStateFlow()

  fun setRepeatSingleVerse(repeatSingle: Boolean) {
    _playerState.update { it.copy(repeatSingleVerse = repeatSingle) }
  }

  fun setPauseBetweenVersesSeconds(seconds: Int) {
    _playerState.update { it.copy(pauseBetweenVersesSeconds = seconds.coerceIn(0, 10)) }
  }

  fun setBlockRepeatCount(count: Int) {
    _playerState.update { it.copy(blockRepeatCount = count.coerceIn(1, 10)) }
  }

  fun setSelectedStartIndex(index: Int, maxSize: Int) {
    val safeIndex = if (maxSize <= 0) 0 else index.coerceIn(0, maxSize - 1)
    _playerState.update { it.copy(selectedStartIndex = safeIndex) }
  }

  fun playAyahsFromIndex(
    ayahs: List<AyahEntity>,
    startIndex: Int,
    reciter: String,
    repeatSingleVerse: Boolean = _playerState.value.repeatSingleVerse
  ) {
    if (ayahs.isEmpty()) return
    val safeStart = startIndex.coerceIn(0, ayahs.size - 1)
    currentPlaylist = ayahs.map { it.surahNumber to it.ayahNumberInSurah }
    currentPlaylistIndex = safeStart
    currentReciter = reciter
    lastPlayedFromPlaylist = true
    completedBlockRepeats = 0
    _playerState.update {
      it.copy(
        selectedStartIndex = safeStart,
        repeatSingleVerse = repeatSingleVerse,
        currentBlockIteration = 1
      )
    }
    val target = currentPlaylist[safeStart]
    playAyah(target.first, target.second, reciter, preservePlaylist = true)
  }

  fun playAyahsSequence(ayahs: List<AyahEntity>, reciter: String) {
    val startIdx = _playerState.value.selectedStartIndex.coerceIn(0, (ayahs.size - 1).coerceAtLeast(0))
    playAyahsFromIndex(ayahs, startIdx, reciter, _playerState.value.repeatSingleVerse)
  }

  fun togglePlaylist(
    ayahs: List<AyahEntity>,
    reciter: String,
    startIndex: Int = _playerState.value.selectedStartIndex,
    repeatSingleVerse: Boolean = _playerState.value.repeatSingleVerse
  ) {
    if (ayahs.isEmpty()) return
    val safeStart = startIndex.coerceIn(0, ayahs.size - 1)
    val state = _playerState.value
    val target = ayahs[safeStart]
    val playlistMatches = currentPlaylist == ayahs.map { it.surahNumber to it.ayahNumberInSurah }
    val activeMatches = state.activeSurah == target.surahNumber && state.activeAyah == target.ayahNumberInSurah

    if (pauseDelayJob?.isActive == true) {
      pause()
      return
    }

    if (mediaPlayer != null && playlistMatches && (state.isPlaying || activeMatches || lastPlayedFromPlaylist)) {
      _playerState.update { it.copy(repeatSingleVerse = repeatSingleVerse) }
      if (state.isPlaying) {
        pause()
      } else {
        resume()
      }
    } else {
      playAyahsFromIndex(ayahs, safeStart, reciter, repeatSingleVerse)
    }
  }

  fun playAyah(
    surah: Int,
    ayah: Int,
    reciter: String = "Husary_128kbps",
    directUrl: String? = null,
    preservePlaylist: Boolean = false
  ) {
    if (!preservePlaylist) {
      currentPlaylist = emptyList()
      currentPlaylistIndex = 0
      lastPlayedFromPlaylist = false
      completedBlockRepeats = 0
    }
    currentReciter = reciter

    try {
      release()
      _playerState.update {
        it.copy(
          isLoading = true,
          isPausingBetweenVerses = false,
          errorMessage = null,
          activeSurah = surah,
          activeAyah = ayah
        )
      }

      val cachedFile = cacheManager.getCachedAudioFile(surah, ayah, reciter)
      val isCached = cachedFile != null
      val audioSourceUri = if (cachedFile != null) {
        Uri.fromFile(cachedFile)
      } else {
        val url = directUrl ?: QuranSeedData.formatAudioUrl(surah, ayah, reciter)
        Uri.parse(url)
      }
      _playerState.update { it.copy(isOfflineCached = isCached) }

      mediaPlayer = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .build()
        )
        setDataSource(context, audioSourceUri)
        setOnPreparedListener { mp ->
          _playerState.update {
            it.copy(
              isLoading = false,
              isPlaying = true,
              isPausingBetweenVerses = false,
              durationMs = mp.duration.toLong().coerceAtLeast(0L),
              currentPositionMs = 0L
            )
          }
          try {
            mp.start()
          } catch (e: IllegalStateException) {
            AppLogger.warn("QuranAudioPlayer", "Failed to start MediaPlayer", e)
            return@setOnPreparedListener
          }
          applySpeedToPlayer(mp, _playerState.value.playbackSpeed)
          startProgressTracking()
        }
        setOnCompletionListener {
          handleTrackCompleted(surah, ayah)
        }
        setOnErrorListener { _, what, extra ->
          val msg = "Audio playback error ($what, $extra). Check connection or cache."
          AppLogger.error("QuranAudioPlayer", msg)
          _playerState.update {
            it.copy(
              isLoading = false,
              isPlaying = false,
              isPausingBetweenVerses = false,
              errorMessage = msg
            )
          }
          stopProgressTracking()
          true
        }
        prepareAsync()
      }
    } catch (e: Exception) {
      val msg = "Could not initialize audio: ${e.localizedMessage}"
      AppLogger.error("QuranAudioPlayer", msg, e)
      _playerState.update {
        it.copy(
          isLoading = false,
          isPlaying = false,
          isPausingBetweenVerses = false,
          errorMessage = msg
        )
      }
    }
  }

  private fun handleTrackCompleted(surah: Int, ayah: Int) {
    val state = _playerState.value
    val pauseMs = state.pauseBetweenVersesSeconds.coerceIn(0, 10) * 1000L

    fun scheduleNext(action: () -> Unit) {
      if (pauseMs <= 0L) {
        action()
      } else {
        stopProgressTracking()
        pauseDelayJob?.cancel()
        _playerState.update { it.copy(isPlaying = false, isPausingBetweenVerses = true, currentPositionMs = it.durationMs) }
        pauseDelayJob = scope.launch {
          delay(pauseMs)
          _playerState.update { it.copy(isPausingBetweenVerses = false) }
          action()
        }
      }
    }

    if (state.repeatSingleVerse) {
      scheduleNext {
        if (currentPlaylist.isNotEmpty() && currentPlaylistIndex in currentPlaylist.indices) {
          val current = currentPlaylist[currentPlaylistIndex]
          playAyah(current.first, current.second, currentReciter, preservePlaylist = true)
        } else {
          playAyah(surah, ayah, currentReciter, preservePlaylist = false)
        }
      }
    } else if (currentPlaylist.isNotEmpty() && currentPlaylistIndex < currentPlaylist.size - 1) {
      currentPlaylistIndex++
      val nextAyah = currentPlaylist[currentPlaylistIndex]
      scheduleNext {
        _playerState.update { it.copy(selectedStartIndex = currentPlaylistIndex) }
        playAyah(nextAyah.first, nextAyah.second, currentReciter, preservePlaylist = true)
      }
    } else if (currentPlaylist.isNotEmpty() && completedBlockRepeats + 1 < state.blockRepeatCount) {
      completedBlockRepeats++
      val startIdx = state.selectedStartIndex.coerceIn(0, currentPlaylist.lastIndex)
      currentPlaylistIndex = 0
      val restartAyah = currentPlaylist.first()
      scheduleNext {
        _playerState.update {
          it.copy(
            selectedStartIndex = 0.coerceAtMost(startIdx),
            currentBlockIteration = completedBlockRepeats + 1
          )
        }
        playAyah(restartAyah.first, restartAyah.second, currentReciter, preservePlaylist = true)
      }
    } else {
      completedBlockRepeats = 0
      _playerState.update {
        it.copy(
          isPlaying = false,
          isPausingBetweenVerses = false,
          currentBlockIteration = 1,
          currentPositionMs = it.durationMs
        )
      }
      stopProgressTracking()
    }
  }

  private fun applySpeedToPlayer(mp: MediaPlayer, speed: Float) {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M && speed != 1.0f) {
      try {
        val params = mp.playbackParams
        params.speed = speed
        mp.playbackParams = params
      } catch (e: Exception) {
        AppLogger.warn("QuranAudioPlayer", "Failed to apply playback speed", e)
      }
    }
  }

  fun pause() {
    cancelPauseDelay()
    mediaPlayer?.let {
      try {
        if (it.isPlaying) {
          it.pause()
        }
      } catch (_: IllegalStateException) {
      }
    }
    _playerState.update { s -> s.copy(isPlaying = false, isPausingBetweenVerses = false) }
    stopProgressTracking()
  }

  fun resume() {
    cancelPauseDelay()
    mediaPlayer?.let {
      try {
        if (!it.isPlaying) {
          it.start()
          _playerState.update { s -> s.copy(isPlaying = true) }
          startProgressTracking()
        }
      } catch (e: IllegalStateException) {
        AppLogger.warn("QuranAudioPlayer", "Resume failed on MediaPlayer", e)
      }
    }
  }

  fun togglePlayPause(surah: Int, ayah: Int, reciter: String) {
    val state = _playerState.value
    if (state.isPausingBetweenVerses) {
      pause()
      return
    }
    if (state.activeSurah == surah && state.activeAyah == ayah && mediaPlayer != null) {
      if (state.isPlaying) {
        pause()
      } else {
        resume()
      }
    } else {
      playAyah(surah, ayah, reciter, preservePlaylist = false)
    }
  }

  fun seekTo(positionMs: Long) {
    mediaPlayer?.let {
      try {
        it.seekTo(positionMs.toInt())
        _playerState.update { s -> s.copy(currentPositionMs = positionMs) }
      } catch (_: IllegalStateException) {
      }
    }
  }

  fun setPlaybackSpeed(speed: Float) {
    _playerState.update { it.copy(playbackSpeed = speed) }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
      try {
        mediaPlayer?.let { mp ->
          val params = mp.playbackParams
          params.speed = speed
          mp.playbackParams = params
        }
      } catch (e: Exception) {
        AppLogger.warn("QuranAudioPlayer", "Failed to update playback speed to $speed", e)
      }
    }
  }

  fun cyclePlaybackSpeed(): Float {
    val current = _playerState.value.playbackSpeed
    val next = when (current) {
      0.75f -> 1.0f
      1.0f -> 1.25f
      1.25f -> 1.5f
      1.5f -> 2.0f
      2.0f -> 3.0f
      else -> 0.75f
    }
    setPlaybackSpeed(next)
    return next
  }

  fun skipToPreviousVerse(ayahs: List<AyahEntity>, reciter: String) {
    if (ayahs.isEmpty()) return
    val currentIdx = _playerState.value.selectedStartIndex.coerceIn(0, ayahs.lastIndex)
    val prevIdx = (currentIdx - 1).coerceAtLeast(0)
    playAyahsFromIndex(ayahs, prevIdx, reciter, _playerState.value.repeatSingleVerse)
  }

  fun skipToNextVerse(ayahs: List<AyahEntity>, reciter: String) {
    if (ayahs.isEmpty()) return
    val currentIdx = _playerState.value.selectedStartIndex.coerceIn(0, ayahs.lastIndex)
    val nextIdx = (currentIdx + 1).coerceAtMost(ayahs.lastIndex)
    playAyahsFromIndex(ayahs, nextIdx, reciter, _playerState.value.repeatSingleVerse)
  }

  fun isVerseCached(surah: Int, ayah: Int, reciter: String): Boolean {
    return cacheManager.isAudioCached(surah, ayah, reciter)
  }

  fun replay() {
    cancelPauseDelay()
    completedBlockRepeats = 0
    val state = _playerState.value
    if (currentPlaylist.isNotEmpty()) {
      val idx = state.selectedStartIndex.coerceIn(0, currentPlaylist.size - 1)
      currentPlaylistIndex = idx
      val target = currentPlaylist[idx]
      _playerState.update { it.copy(currentBlockIteration = 1) }
      playAyah(target.first, target.second, currentReciter, preservePlaylist = true)
    } else if (mediaPlayer != null) {
      seekTo(0)
      try {
        mediaPlayer?.start()
        _playerState.update { it.copy(isPlaying = true) }
        startProgressTracking()
      } catch (_: IllegalStateException) {
      }
    } else if (state.activeSurah > 0 && state.activeAyah > 0) {
      playAyah(state.activeSurah, state.activeAyah, currentReciter, preservePlaylist = false)
    }
  }

  private fun startProgressTracking() {
    stopProgressTracking()
    progressTrackerJob = scope.launch {
      while (isActive) {
        mediaPlayer?.let { mp ->
          try {
            if (mp.isPlaying) {
              val current = mp.currentPosition.toLong()
              val dur = mp.duration.toLong().coerceAtLeast(1L)
              _playerState.update { it.copy(currentPositionMs = current, durationMs = dur) }
            }
          } catch (_: IllegalStateException) {
            stopProgressTracking()
          }
        }
        delay(250)
      }
    }
  }

  private fun stopProgressTracking() {
    progressTrackerJob?.cancel()
    progressTrackerJob = null
  }

  private fun cancelPauseDelay() {
    pauseDelayJob?.cancel()
    pauseDelayJob = null
  }

  fun release() {
    cancelPauseDelay()
    stopProgressTracking()
    try {
      mediaPlayer?.stop()
    } catch (_: Exception) {
    }
    try {
      mediaPlayer?.release()
    } catch (_: Exception) {
    } finally {
      mediaPlayer = null
      _playerState.update { it.copy(isPlaying = false, isLoading = false, isPausingBetweenVerses = false) }
    }
  }
}
