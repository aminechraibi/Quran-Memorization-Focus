package com.example

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.UnlockMonitorService
import com.example.ui.screens.MemorizeUnlockScreen
import com.example.ui.theme.QuranMemorizerTheme
import com.example.viewmodel.QuranViewModel

class UnlockAyahActivity : ComponentActivity() {

  private val viewModel: QuranViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    try {
      val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancel(UnlockMonitorService.NOTIFICATION_ID_ALERT)
    } catch (_: Exception) {}

    configureShowOnLockScreen()

    setContent {
      BackHandler {
        dismissUnlockActivity()
      }

      QuranMemorizerTheme(darkTheme = true) {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val primaryId = uiState.currentAyah?.id ?: -1

        MemorizeUnlockScreen(
          ayah = uiState.currentAyah,
          ayahs = uiState.currentAyahs,
          settings = uiState.settings,
          audioState = uiState.audioState,
          isTestMode = false,
          isBookmarked = primaryId in uiState.bookmarkedAyahIds,
          nextVerseHint = uiState.nextVerseHint,
          similarVerses = uiState.similarVerses,
          highlightLinkingWords = uiState.highlightLinkingWords,
          linkingWordsColorHex = uiState.linkingWordsColorHex,
          onFontSizeChanged = { viewModel.setArabicFontSize(it) },
          onWordHidePercentChanged = { viewModel.setWordHidePercent(it) },
          onCycleAudioSpeed = { viewModel.cycleAudioSpeed() },
          onToggleBookmark = { id -> viewModel.toggleBookmark(id) },
          onSnoozeClicked = { mins ->
            viewModel.snoozeUnlock(mins)
            dismissUnlockActivity()
          },
          onSkipSessionClicked = {
            viewModel.skipNextUnlockSession()
            dismissUnlockActivity()
          },
          onIncrementRepetition = { viewModel.incrementCurrentAyahRepetition() },
          onDecrementRepetition = { viewModel.decrementCurrentAyahRepetition() },
          onDoneClicked = { quality ->
            viewModel.onDoneClicked(
              onDismiss = { dismissUnlockActivity() },
              quality = quality
            )
          },
          onRepeatClicked = {
            viewModel.onRepeatClicked {
              dismissUnlockActivity()
            }
          },
          onPreviousClicked = { viewModel.previousAyah() },
          onNextClicked = { viewModel.nextAyah() },
          onToggleAudio = { viewModel.toggleAudioPlayback() },
          onSelectAudioStartVerse = { viewModel.selectAudioStartVerse(it) },
          onToggleRepeatSingleVerse = { viewModel.toggleAudioRepeatSingleVerse() },
          onReplayAudio = { viewModel.replayAudio() },
          onSeekAudio = { viewModel.seekAudio(it) },
          onDismiss = { dismissUnlockActivity() }
        )
      }
    }
  }

  private fun configureShowOnLockScreen() {
    window.addFlags(
      WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
        WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
      val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
      keyguardManager?.requestDismissKeyguard(this, null)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
      )
    }
  }

  private fun dismissUnlockActivity() {
    viewModel.pauseAudio()
    moveTaskToBack(true)
    finishAndRemoveTask()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, android.R.anim.fade_out)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, android.R.anim.fade_out)
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    // Avoid interrupting audio on configuration changes (e.g., rotation)
    if (!isChangingConfigurations) {
      viewModel.pauseAudio()
    }
  }
}
