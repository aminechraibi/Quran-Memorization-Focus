package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.example.data.preferences.AppThemeMode
import com.example.service.UnlockMonitorService
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SurahListScreen
import com.example.ui.theme.QuranMemorizerTheme
import com.example.viewmodel.QuranViewModel

sealed class AppTab(val index: Int, val tag: String, @StringRes val titleRes: Int, val icon: ImageVector) {
  object Home : AppTab(0, "memorize", R.string.nav_memorize, Icons.AutoMirrored.Filled.MenuBook)
  object Surahs : AppTab(1, "quran", R.string.nav_quran, Icons.AutoMirrored.Filled.LibraryBooks)
  object Progress : AppTab(2, "progress", R.string.nav_progress, Icons.Default.Insights)
  object Settings : AppTab(3, "settings", R.string.nav_settings, Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

  companion object {
    const val EXTRA_OPEN_SETTINGS = "open_settings"
  }

  private val viewModel: QuranViewModel by viewModels()
  private var openSettingsTrigger = mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true) {
      openSettingsTrigger.intValue += 1
    }

    // Start background monitor service if enabled
    UnlockMonitorService.startService(this)

    setContent {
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
        QuranAppContent(
          viewModel = viewModel,
          openSettingsRequest = openSettingsTrigger.intValue
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
      openSettingsTrigger.intValue += 1
    }
  }
}

@Composable
fun QuranAppContent(
  viewModel: QuranViewModel,
  openSettingsRequest: Int = 0
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val allAyahs by (viewModel.getApplication<QuranApplication>()).repository.allAyahs
    .collectAsStateWithLifecycle(initialValue = emptyList())

  var currentTab by remember { mutableIntStateOf(if (openSettingsRequest > 0) 3 else 0) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(openSettingsRequest) {
    if (openSettingsRequest > 0) {
      currentTab = 3
    }
  }

  // Request notification permission on Android 13+
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { /* handled gracefully */ }
  )

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  LaunchedEffect(uiState.userMessage) {
    uiState.userMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearUserMessage()
    }
  }

  // Back handling when not on Home screen
  BackHandler(enabled = currentTab != 0) {
    currentTab = 0
  }

  val launchUnlockScreen = {
    val intent = Intent(context, UnlockAyahActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surface,
          modifier = Modifier.testTag("main_navigation_bar")
        ) {
          val tabs = listOf(AppTab.Home, AppTab.Surahs, AppTab.Progress, AppTab.Settings)
          tabs.forEach { tab ->
            val labelText = stringResource(tab.titleRes)
            NavigationBarItem(
              selected = currentTab == tab.index,
              onClick = { currentTab = tab.index },
              icon = { Icon(tab.icon, contentDescription = labelText) },
              label = { Text(labelText, fontSize = 11.sp, maxLines = 1) },
              modifier = Modifier.testTag("nav_tab_${tab.tag}"),
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
              )
            )
          }
        }
      }
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        when (currentTab) {
          0 -> HomeScreen(
            uiState = uiState,
            onLaunchTestUnlock = launchUnlockScreen,
            onSelectSurahAndAyah = { surah, ayah -> viewModel.selectSurahAndAyah(surah, ayah) },
            onNavigateToSurahs = { currentTab = 1 },
            onOpenProgress = { currentTab = 2 },
            onClearSnooze = { viewModel.snoozeUnlock(0) },
            onOpenSettings = { currentTab = 3 }
          )

          1 -> SurahListScreen(
            selectedSurahNumber = uiState.selectedSurahNumber,
            surahAyahs = uiState.selectedSurahAyahs,
            currentAyahId = uiState.settings.currentAyahId,
            bookmarkedAyahIds = uiState.bookmarkedAyahIds,
            isDownloading = uiState.isSurahDownloading,
            highlightLinkingWords = uiState.highlightLinkingWords,
            linkingWordsColorHex = uiState.linkingWordsColorHex,
            personalHighlightsEnabled = uiState.personalHighlightsEnabled,
            personalWordHighlights = uiState.personalWordHighlights,
            onSelectSurah = { viewModel.loadSelectedSurah(it) },
            onSelectAyahToMemorize = { viewModel.selectAyahToMemorize(it) },
            onToggleBookmark = { viewModel.toggleBookmark(it) },
            onToggleAudioForAyah = { viewModel.toggleAudioPlayback(it) },
            onDownloadSurah = { viewModel.downloadSurah(it) },
            playingAyahNumber = if (uiState.audioState.isPlaying) uiState.audioState.activeAyah else null
          )

          2 -> ProgressScreen(
            completedCount = uiState.completedCount,
            totalRepetitions = uiState.totalRepetitions,
            allAyahs = allAyahs,
            currentStreakDays = uiState.currentStreakDays,
            bestStreakDays = uiState.bestStreakDays,
            difficultyBreakdown = uiState.difficultyBreakdown,
            dueReviewAyahIds = uiState.dueReviewAyahIds,
            bookmarkedAyahIds = uiState.bookmarkedAyahIds,
            recentDailyHistory = uiState.recentDailyHistory,
            onReviewAyah = { ayahId ->
              viewModel.selectAyahToMemorize(ayahId)
              currentTab = 0
            },
            onRateAyah = { ayahId, quality -> viewModel.reviewAyahWithQuality(ayahId, quality) },
            onToggleBookmark = { viewModel.toggleBookmark(it) },
            onResetProgress = { viewModel.resetAllProgress() }
          )

          3 -> SettingsScreen(
            settings = uiState.settings,
            themeMode = uiState.themeMode,
            defaultMemorizationMode = uiState.defaultMemorizationMode,
            arabicLineSpacing = uiState.arabicLineSpacing,
            selectedAudioSpeed = uiState.audioState.playbackSpeed,
            highlightLinkingWords = uiState.highlightLinkingWords,
            linkingWordsColorHex = uiState.linkingWordsColorHex,
            personalHighlightsEnabled = uiState.personalHighlightsEnabled,
            personalHighlightColorHex = uiState.personalHighlightColorHex,
            cacheSizeFormatted = uiState.cacheSizeFormatted,
            cachedCount = uiState.cachedAyahsCount,
            downloadedSurahsCount = uiState.downloadedSurahsCount,
            offlineDownload = uiState.offlineDownload,
            onThemeModeChanged = { viewModel.setThemeMode(it) },
            onDefaultModeChanged = { viewModel.setDefaultMemorizationMode(it) },
            onLineSpacingChanged = { viewModel.setArabicLineSpacing(it) },
            onUnlockEnabledChanged = { viewModel.setUnlockEnabled(it) },
            onCooldownChanged = { viewModel.setCooldownMinutes(it) },
            onQuietHoursEnabledChanged = { viewModel.setQuietHoursEnabled(it) },
            onQuietHoursWindowChanged = { start, end -> viewModel.setQuietHoursWindow(start, end) },
            onSnoozeClicked = { viewModel.snoozeUnlock(it) },
            onSkipNextClicked = { viewModel.skipNextUnlockSession() },
            onDailyTargetsChanged = { newT, revT -> viewModel.setDailyTargets(newT, revT) },
            onWordHidePercentChanged = { viewModel.setWordHidePercent(it) },
            onReciterChanged = { viewModel.setSelectedReciter(it) },
            onAudioSpeedChanged = { viewModel.setAudioSpeed(it) },
            onRecitationPauseChanged = { viewModel.setRecitationPauseSeconds(it) },
            onBlockRepeatChanged = { viewModel.setBlockRepeatCount(it) },
            onCacheLimitChanged = { viewModel.setCacheLimitMb(it) },
            onStartDownloadFullQuran = { viewModel.startDownloadFullQuran() },
            onCancelDownloadFullQuran = { viewModel.cancelDownloadFullQuran() },
            onFontSizeChanged = { viewModel.setArabicFontSize(it) },
            onHighlightLinkingWordsChanged = { viewModel.setHighlightLinkingWords(it) },
            onLinkingWordsColorHexChanged = { viewModel.setLinkingWordsColorHex(it) },
            onPersonalHighlightsEnabledChanged = { viewModel.setPersonalHighlightsEnabled(it) },
            onPersonalHighlightColorHexChanged = { viewModel.setPersonalHighlightColorHex(it) },
            onShowTranslationChanged = { viewModel.setShowTranslation(it) },
            onShowTransliterationChanged = { viewModel.setShowTransliteration(it) },
            onAutoPlayChanged = { viewModel.setAutoPlay(it) },
            onRepeatGoalChanged = { viewModel.setRepeatCountGoal(it) },
            onVersesCountChanged = { viewModel.setVersesCount(it) },
            onVerseJumpStepChanged = { viewModel.setVerseJumpStep(it) },
            onClearCache = { viewModel.clearAudioCache() },
            onRefreshCache = { viewModel.refreshCacheInfo() },
            onExportBackupJson = { viewModel.exportBackupJson() },
            onImportBackupJson = { viewModel.importBackupJson(it) },
            onClearAllData = { viewModel.clearAllUserData() },
            onShowMessage = { viewModel.showMessage(it) },
            onLaunchTestUnlock = launchUnlockScreen
          )
        }
      }
    }
  }
}
