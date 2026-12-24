package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.AppThemeMode
import com.example.service.UnlockMonitorService
import com.example.ui.screens.MemorizeUnlockScreen
import com.example.ui.theme.QuranMemorizerTheme
import com.example.viewmodel.QuranViewModel

class UnlockAyahActivity : ComponentActivity() {

  private val viewModel: QuranViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    try {
      val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancel(UnlockMonitorService.NOTIFICATION_ID_ALERT)
    } catch (_: Exception) {}

    configureShowOnLockScreen()

    setContent {
      BackHandler {
        dismissUnlockActivity()
      }

      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val isDarkTheme = when (uiState.themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
      }

      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window ?: return@SideEffect
          val controller = WindowCompat.getInsetsController(window, view)
          controller.isAppearanceLightStatusBars = !isDarkTheme
          controller.isAppearanceLightNavigationBars = !isDarkTheme
        }
      }

      QuranMemorizerTheme(darkTheme = isDarkTheme) {
        val primaryId = uiState.currentAyah?.id ?: -1

        MemorizeUnlockScreen(
          ayah = uiState.currentAyah,
          ayahs = uiState.currentAyahs,
          settings = uiState.settings,
          audioState = uiState.audioState,
          defaultMode = uiState.defaultMemorizationMode,
          arabicLineSpacing = uiState.arabicLineSpacing,
          isTestMode = false,
          isBookmarked = primaryId in uiState.bookmarkedAyahIds,
          nextVerseHint = uiState.nextVerseHint,
          similarVerses = uiState.similarVerses,
          highlightLinkingWords = uiState.highlightLinkingWords,
          linkingWordsColorHex = uiState.linkingWordsColorHex,
          personalHighlightsEnabled = uiState.personalHighlightsEnabled,
          personalHighlightColorHex = uiState.personalHighlightColorHex,
          personalWordHighlights = uiState.personalWordHighlights,
          onSetPersonalWordHighlight = { surah, ayahInSurah, wordIdx, hex ->
            viewModel.setPersonalWordHighlight(surah, ayahInSurah, wordIdx, hex)
          },
          onRemovePersonalWordHighlight = { surah, ayahInSurah, wordIdx ->
            viewModel.removePersonalWordHighlight(surah, ayahInSurah, wordIdx)
          },
          onFontSizeChanged = { viewModel.setArabicFontSize(it) },
          onLineSpacingChanged = { viewModel.setArabicLineSpacing(it) },
          onWordHidePercentChanged = { viewModel.setWordHidePercent(it) },
          onToggleTranslation = { viewModel.setShowTranslation(!uiState.settings.showTranslation) },
          onToggleTransliteration = { viewModel.setShowTransliteration(!uiState.settings.showTransliteration) },
          onToggleLinkingWords = { viewModel.setHighlightLinkingWords(!uiState.highlightLinkingWords) },
          onReciterChanged = { viewModel.setSelectedReciter(it) },
          onAudioSpeedChanged = { viewModel.setAudioSpeed(it) },
          onSkipAudioPrevious = { viewModel.skipAudioPrevious() },
          onSkipAudioNext = { viewModel.skipAudioNext() },
          onBlockRepeatChanged = { viewModel.setBlockRepeatCount(it) },
          onRecitationPauseChanged = { viewModel.setRecitationPauseSeconds(it) },
          onToggleBookmark = { id -> viewModel.toggleBookmark(id) },
          onSnoozeClicked = { mins ->
            viewModel.snoozeUnlock(mins)
            dismissUnlockActivity()
          },
          onSkipSessionClicked = {
            viewModel.skipNextUnlockSession()
            dismissUnlockActivity()
          },
          onSetRepetitionCount = { count -> viewModel.updateCurrentAyahRepetition(count) },
          onSetRepetitionGoal = { goal -> viewModel.setRepeatCountGoal(goal) },
          onEnterMurajaaMode = { viewModel.jumpToNextReviewPassageIfAvailable() },
          onOpenSettings = {
            val intent = Intent(this, MainActivity::class.java).apply {
              putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
          },
          onDoneClicked = { quality, mode ->
            viewModel.onDoneClicked(
              onDismiss = { dismissUnlockActivity() },
              quality = quality,
              mode = mode
            )
          },
          onRepeatClicked = { dismissAfter ->
            viewModel.onRepeatClicked(
              onDismiss = { dismissUnlockActivity() },
              dismissAfter = dismissAfter
            )
          },
          onPreviousClicked = { mode -> viewModel.navigatePreviousForMode(mode) },
          onNextClicked = { mode -> viewModel.navigateNextForMode(mode) },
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
