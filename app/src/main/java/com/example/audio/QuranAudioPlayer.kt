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
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val activeSurah: Int = 0,
  val activeAyah: Int = 0,
  val selectedStartIndex: Int = 0,
  val repeatSingleVerse: Boolean = false,
  val errorMessage: String? = null
)

class QuranAudioPlayer(
  private val context: Context,
  private val cacheManager: AudioCacheManager
) {

  private var mediaPlayer: MediaPlayer? = null
  private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
  private var progressTrackerJob: Job? = null
  private var currentPlaylist: List<Pair<Int, Int>> = emptyList()
  private var currentPlaylistIndex: Int = 0
  private var currentReciter: String = "Husary_128kbps"
  private var lastPlayedFromPlaylist: Boolean = false

  private val _playerState = MutableStateFlow(AudioPlayerState())
  val playerState: StateFlow<AudioPlayerState> = _playerState.asStateFlow()

  fun setRepeatSingleVerse(repeatSingle: Boolean) {
    _playerState.update { it.copy(repeatSingleVerse = repeatSingle) }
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
    _playerState.update {
      it.copy(
        selectedStartIndex = safeStart,
        repeatSingleVerse = repeatSingleVerse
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
    }
    currentReciter = reciter

    try {
      release()
      _playerState.update {
        it.copy(
          isLoading = true,
          errorMessage = null,
          activeSurah = surah,
          activeAyah = ayah
        )
      }

      val cachedFile = cacheManager.getCachedAudioFile(surah, ayah, reciter)
      val audioSourceUri = if (cachedFile != null) {
        Uri.fromFile(cachedFile)
      } else {
        val url = directUrl ?: QuranSeedData.formatAudioUrl(surah, ayah, reciter)
        Uri.parse(url)
      }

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
              durationMs = mp.duration.toLong().coerceAtLeast(0L),
              currentPositionMs = 0L
            )
          }
          mp.start()
          if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            try {
              val currentSpeed = _playerState.value.playbackSpeed
              if (currentSpeed != 1.0f) {
                val params = mp.playbackParams
                params.speed = currentSpeed
                mp.playbackParams = params
              }
            } catch (e: Exception) {
              AppLogger.warn("QuranAudioPlayer", "Failed to apply playback speed", e)
            }
          }
          startProgressTracking()
        }
        setOnCompletionListener {
          val repeatOne = _playerState.value.repeatSingleVerse
          if (repeatOne) {
            // Repeat the exact same verse seamlessly
            if (currentPlaylist.isNotEmpty() && currentPlaylistIndex in currentPlaylist.indices) {
              val current = currentPlaylist[currentPlaylistIndex]
              playAyah(current.first, current.second, currentReciter, preservePlaylist = true)
            } else {
              playAyah(surah, ayah, currentReciter, preservePlaylist = false)
            }
          } else if (currentPlaylist.isNotEmpty() && currentPlaylistIndex < currentPlaylist.size - 1) {
            // Continue sequentially to the end of the displayed block
            currentPlaylistIndex++
            val nextAyah = currentPlaylist[currentPlaylistIndex]
            _playerState.update { it.copy(selectedStartIndex = currentPlaylistIndex) }
            playAyah(nextAyah.first, nextAyah.second, currentReciter, preservePlaylist = true)
          } else {
            _playerState.update { it.copy(isPlaying = false, currentPositionMs = it.durationMs) }
            stopProgressTracking()
          }
        }
        setOnErrorListener { _, what, extra ->
          val msg = "Audio playback error ($what, $extra). Please check your internet connection."
          AppLogger.error("QuranAudioPlayer", msg)
          _playerState.update {
            it.copy(
              isLoading = false,
              isPlaying = false,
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
          errorMessage = msg
        )
      }
    }
  }

  fun pause() {
    mediaPlayer?.let {
      if (it.isPlaying) {
        it.pause()
        _playerState.update { s -> s.copy(isPlaying = false) }
        stopProgressTracking()
      }
    }
  }

  fun resume() {
    mediaPlayer?.let {
      if (!it.isPlaying) {
        it.start()
        _playerState.update { s -> s.copy(isPlaying = true) }
        startProgressTracking()
      }
    }
  }

  fun togglePlayPause(surah: Int, ayah: Int, reciter: String) {
    val state = _playerState.value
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
      it.seekTo(positionMs.toInt())
      _playerState.update { s -> s.copy(currentPositionMs = positionMs) }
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
      1.0f -> 1.25f
      1.25f -> 1.5f
      1.5f -> 2.0f
      2.0f -> 3.0f
      else -> 1.0f
    }
    setPlaybackSpeed(next)
    return next
  }

  fun replay() {
    val state = _playerState.value
    if (currentPlaylist.isNotEmpty()) {
      val idx = state.selectedStartIndex.coerceIn(0, currentPlaylist.size - 1)
      currentPlaylistIndex = idx
      val target = currentPlaylist[idx]
      playAyah(target.first, target.second, currentReciter, preservePlaylist = true)
    } else if (mediaPlayer != null) {
      seekTo(0)
      mediaPlayer?.start()
      _playerState.update { it.copy(isPlaying = true) }
      startProgressTracking()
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

  fun release() {
    stopProgressTracking()
    try {
      mediaPlayer?.stop()
      mediaPlayer?.release()
    } catch (_: Exception) {
    } finally {
      mediaPlayer = null
      _playerState.update { it.copy(isPlaying = false, isLoading = false) }
    }
  }
}
