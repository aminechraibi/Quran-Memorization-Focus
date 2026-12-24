package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.OfflineDownloadProgress
import com.example.diagnostics.AppLogger
import com.example.memorization.MemorizationMode
import java.util.Locale
import com.example.ui.components.AudioRepetitionControls
import com.example.ui.components.CompactStepper
import com.example.ui.components.DailyPlanAndRecallCard
import com.example.ui.components.OfflineQuranAndCacheCard
import com.example.ui.components.OptionChip
import com.example.ui.components.QuietHoursAndSessionCard
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.formatSpeedLabel
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
import com.example.ui.text.LINKING_WORD_COLOR_OPTIONS
import com.example.ui.text.appendArabicTokenWithHighlighting
import com.example.ui.text.linkingColorDisplayName
import com.example.ui.text.personalHighlightColorDisplayName
import com.example.ui.text.resolveLinkingColor
import com.example.ui.text.resolvePersonalHighlightColor
import com.example.ui.text.sanitizeLinkingColorHex
import com.example.ui.text.sanitizePersonalHighlightColorHex
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SUPPORT_KOFI_URL = "https://ko-fi.com/P5P21ZQGK2"

private enum class SettingsTab(@StringRes val labelRes: Int, val tag: String) {
  GENERAL(R.string.settings_tab_general, "general"),
  DISPLAY(R.string.settings_tab_display, "display"),
  AUDIO(R.string.settings_tab_audio, "audio"),
  DATA(R.string.settings_tab_data, "data")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: UserSettingsEntity,
  themeMode: AppThemeMode = AppThemeMode.LIGHT,
  defaultMemorizationMode: MemorizationMode = MemorizationMode.HIFZ,
  arabicLineSpacing: Float = ThemePreferences.DEFAULT_ARABIC_LINE_SPACING,
  selectedAudioSpeed: Float = 1.0f,
  highlightLinkingWords: Boolean = false,
  linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
  personalHighlightsEnabled: Boolean = true,
  personalHighlightColorHex: String = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
  cacheSizeFormatted: String,
  cachedCount: Int,
  downloadedSurahsCount: Int = 0,
  offlineDownload: OfflineDownloadProgress = OfflineDownloadProgress(),
  onThemeModeChanged: (AppThemeMode) -> Unit = {},
  onDefaultModeChanged: (MemorizationMode) -> Unit = {},
  onLineSpacingChanged: (Float) -> Unit = {},
  onUnlockEnabledChanged: (Boolean) -> Unit,
  onCooldownChanged: (Int) -> Unit,
  onQuietHoursEnabledChanged: (Boolean) -> Unit = {},
  onQuietHoursWindowChanged: (Int, Int) -> Unit = { _, _ -> },
  onSnoozeClicked: (Int) -> Unit = {},
  onSkipNextClicked: () -> Unit = {},
  onDailyTargetsChanged: (Int, Int) -> Unit = { _, _ -> },
  onWordHidePercentChanged: (Int) -> Unit = {},
  onReciterChanged: (String) -> Unit,
  onAudioSpeedChanged: (Float) -> Unit = {},
  onRecitationPauseChanged: (Int) -> Unit = {},
  onBlockRepeatChanged: (Int) -> Unit = {},
  onCacheLimitChanged: (Int) -> Unit = {},
  onStartDownloadFullQuran: () -> Unit = {},
  onCancelDownloadFullQuran: () -> Unit = {},
  onFontSizeChanged: (Int) -> Unit,
  onHighlightLinkingWordsChanged: (Boolean) -> Unit = {},
  onLinkingWordsColorHexChanged: (String) -> Unit = {},
  onPersonalHighlightsEnabledChanged: (Boolean) -> Unit = {},
  onPersonalHighlightColorHexChanged: (String) -> Unit = {},
  onShowTranslationChanged: (Boolean) -> Unit,
  onShowTransliterationChanged: (Boolean) -> Unit,
  onAutoPlayChanged: (Boolean) -> Unit,
  onRepeatGoalChanged: (Int) -> Unit,
  onVersesCountChanged: (Int) -> Unit = {},
  onVerseJumpStepChanged: (Int) -> Unit = {},
  onClearCache: () -> Unit,
  onRefreshCache: () -> Unit,
  onExportBackupJson: suspend () -> String = { "{}" },
  onImportBackupJson: (String) -> Unit = {},
  onClearAllData: () -> Unit = {},
  onShowMessage: (String) -> Unit = {},
  onLaunchTestUnlock: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val diagnostics by AppLogger.summaryFlow.collectAsStateWithLifecycle()

  var showClearCacheDialog by remember { mutableStateOf(false) }
  var showClearDataDialog by remember { mutableStateOf(false) }
  var showDiagnosticsDialog by remember { mutableStateOf(false) }
  var showClearLogsDialog by remember { mutableStateOf(false) }

  val lifecycleOwner = LocalLifecycleOwner.current
  var canDrawOverlays by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true
    )
  }
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        canDrawOverlays = Settings.canDrawOverlays(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val appInfo = remember(context) {
    readAppPackageInfo(context)
  }

  // Storage Access Framework launchers for JSON Backup & Restore
  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val json = onExportBackupJson()
          withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
              stream.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file.")
          }
          onShowMessage("Backup exported successfully")
        } catch (e: Exception) {
          AppLogger.error("BackupExport", "Failed to export backup JSON", e)
          onShowMessage("Backup export failed: ${e.localizedMessage}")
        }
      }
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val raw = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
              stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to open selected file.")
          }
          onImportBackupJson(raw)
        } catch (e: Exception) {
          AppLogger.error("BackupImport", "Failed to read backup file", e)
          onShowMessage("Could not read backup file: ${e.localizedMessage}")
        }
      }
    }
  }

  // SAF launcher for Diagnostics export
  val exportLogsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/plain")
  ) { uri ->
    if (uri != null) {
      scope.launch {
        try {
          val report = AppLogger.getFormattedReportNow()
          withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
              stream.write(report.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file.")
          }
          onShowMessage("Diagnostics exported")
        } catch (e: Exception) {
          AppLogger.error("Diagnostics", "Failed to export diagnostics report", e)
          onShowMessage("Export failed: ${e.localizedMessage}")
        }
      }
    }
  }

  var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
  val selectedTab = SettingsTab.entries[selectedTabIndex.coerceIn(0, SettingsTab.entries.lastIndex)]
  val listState = rememberLazyListState()

  LaunchedEffect(selectedTabIndex) {
    listState.scrollToItem(0)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    ) {
      Text(
        text = "Settings & Behavior",
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
      )
      Text(
        text = "Customize theme, unlock behavior, recitation, backups, and diagnostics",
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    PrimaryTabRow(
      selectedTabIndex = selectedTab.ordinal,
      containerColor = MaterialTheme.colorScheme.background,
      contentColor = MaterialTheme.colorScheme.primary,
      modifier = Modifier.fillMaxWidth()
    ) {
      SettingsTab.entries.forEach { tab ->
        val label = stringResource(tab.labelRes)
        Tab(
          selected = selectedTab == tab,
          onClick = { selectedTabIndex = tab.ordinal },
          text = {
            Text(
              text = label,
              fontSize = 13.sp,
              fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          },
          modifier = Modifier.testTag("settings_tab_${tab.tag}")
        )
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      contentPadding = PaddingValues(top = 14.dp, bottom = 100.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Test Mode Quick Access Card (General)
      if (selectedTab == SettingsTab.GENERAL) item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Test Full-Screen Unlock",
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
              text = "Preview the unlock screen right now without locking your device.",
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Button(
            onClick = onLaunchTestUnlock,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
            )
          ) {
            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test", maxLines = 1)
          }
        }
      }
    }

    // Theme Selector (Light default, Dark, System) (Display)
    if (selectedTab == SettingsTab.DISPLAY) item {
      SettingsSectionHeader(title = "Appearance", icon = Icons.Default.Palette)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "App Theme",
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Default is Light. Stored locally with Jetpack DataStore.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            AppThemeMode.entries.forEach { mode ->
              OptionChip(
                label = mode.label,
                selected = themeMode == mode,
                onClick = { onThemeModeChanged(mode) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("theme_option_${mode.name.lowercase()}")
              )
            }
          }
        }
      }
    }

    // 1. Unlock Behavior Section (General)
    if (selectedTab == SettingsTab.GENERAL) item {
      SettingsSectionHeader(title = "Unlock Behavior", icon = Icons.Default.Speed)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Show on Phone Unlock",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Launches current Ayah when phone is unlocked",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = settings.unlockDisplayEnabled,
              onCheckedChange = onUnlockEnabledChanged,
              modifier = Modifier.testTag("toggle_unlock_display_switch"),
              colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
              )
            )
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

          Text(
            text = "Cooldown Interval",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Prevents repeated interruptions if unlocking rapidly",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(10.dp))

          val cooldownRows = listOf(
            listOf(0 to "Every unlock", 1 to "1 min"),
            listOf(5 to "5 min", 15 to "15 min"),
            listOf(30 to "30 min", 60 to "1 hour")
          )
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cooldownRows.forEach { rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                rowItems.forEach { (minutes, label) ->
                  OptionChip(
                    label = label,
                    selected = settings.cooldownMinutes == minutes,
                    onClick = { onCooldownChanged(minutes) },
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

          Text(
            text = "Default Unlock Mode",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Starting mode when the memorization screen opens",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MemorizationMode.entries.forEach { mode ->
              OptionChip(
                label = mode.label,
                selected = defaultMemorizationMode == mode,
                onClick = { onDefaultModeChanged(mode) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("default_mode_option_${mode.name.lowercase()}")
              )
            }
          }
        }
      }
    }

    // 1b. Quiet Hours & Session Controls (General)
    if (selectedTab == SettingsTab.GENERAL) item {
      QuietHoursAndSessionCard(
        settings = settings,
        onQuietHoursEnabledChanged = onQuietHoursEnabledChanged,
        onQuietHoursWindowChanged = onQuietHoursWindowChanged,
        onSnoozeClicked = onSnoozeClicked,
        onSkipNextClicked = onSkipNextClicked
      )
    }

    // 1c. Daily Plan & Active Recall Default (General)
    if (selectedTab == SettingsTab.GENERAL) item {
      DailyPlanAndRecallCard(
        settings = settings,
        onDailyTargetsChanged = onDailyTargetsChanged,
        onWordHidePercentChanged = onWordHidePercentChanged
      )
    }

    // 2. Verses Display & Progression Section (Display)
    if (selectedTab == SettingsTab.DISPLAY) item {
      SettingsSectionHeader(title = "Verses Display & Progression", icon = Icons.Default.Tune)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Verses Shown Together",
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Consecutive verses displayed on unlock (1 to 10)",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "${settings.versesCount} ${if (settings.versesCount == 1) "verse" else "verses"} per block",
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CompactStepper(
              valueText = "${settings.versesCount}",
              onDecrement = { if (settings.versesCount > 1) onVersesCountChanged(settings.versesCount - 1) },
              onIncrement = { if (settings.versesCount < 10) onVersesCountChanged(settings.versesCount + 1) },
              decrementEnabled = settings.versesCount > 1,
              incrementEnabled = settings.versesCount < 10,
              decrementDescription = "Decrease verses shown",
              incrementDescription = "Increase verses shown"
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(1, 2, 3, 5, 7, 10).forEach { count ->
              OptionChip(
                label = "${count}v",
                selected = settings.versesCount == count,
                onClick = { onVersesCountChanged(count) }
              )
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

          Text(
            text = "Progression Jump Step",
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = if (settings.versesCount > 1) {
              "Advance by this many verses on Next/Prev or unlock (Max: ${settings.versesCount})"
            } else {
              "Advances by 1 verse on each progression"
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          if (settings.versesCount > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = if (settings.verseJumpStep == 1) {
                  "Rolling review"
                } else if (settings.verseJumpStep == settings.versesCount) {
                  "Next full block"
                } else {
                  "Skip ${settings.verseJumpStep} verses"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              CompactStepper(
                valueText = "+${settings.verseJumpStep}",
                onDecrement = { if (settings.verseJumpStep > 1) onVerseJumpStepChanged(settings.verseJumpStep - 1) },
                onIncrement = { if (settings.verseJumpStep < settings.versesCount) onVerseJumpStepChanged(settings.verseJumpStep + 1) },
                decrementEnabled = settings.verseJumpStep > 1,
                incrementEnabled = settings.verseJumpStep < settings.versesCount,
                decrementDescription = "Decrease jump step",
                incrementDescription = "Increase jump step",
                valueColor = MaterialTheme.colorScheme.secondary
              )
            }

            Spacer(modifier = Modifier.height(8.dp))
            val maxChips = minOf(settings.versesCount, 5)
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              (1..maxChips).forEach { step ->
                val label = when (step) {
                  1 -> "1 • Rolling"
                  settings.versesCount -> "$step • Next block"
                  else -> "Skip $step"
                }
                OptionChip(
                  label = label,
                  selected = settings.verseJumpStep == step,
                  onClick = { onVerseJumpStepChanged(step) },
                  selectedContainerColor = MaterialTheme.colorScheme.secondary,
                  selectedContentColor = MaterialTheme.colorScheme.onSecondary
                )
              }
            }
          }
        }
      }
    }

    // 3. Reliability & Permissions (General)
    if (selectedTab == SettingsTab.GENERAL) item {
      SettingsSectionHeader(title = "Reliability & Permissions", icon = Icons.Default.Security)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Android 10+ Background Behavior",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = "To let the Ayah screen open seamlessly upon unlock, grant 'Display over other apps'. A full-screen notification fallback is also active.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Display Over Other Apps",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = if (canDrawOverlays) "Permission Granted" else "Required for automatic popup",
                fontSize = 11.sp,
                color = if (canDrawOverlays) SuccessGreen else MaterialTheme.colorScheme.error
              )
            }

            if (!canDrawOverlays && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
              Spacer(modifier = Modifier.width(8.dp))
              OutlinedButton(
                onClick = {
                  try {
                    val intent = Intent(
                      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                      Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                  } catch (e: Exception) {
                    AppLogger.warn("SettingsScreen", "Could not open overlay permission settings", e)
                    onShowMessage("Could not open system overlay settings.")
                  }
                },
                shape = RoundedCornerShape(10.dp)
              ) {
                Text("Enable", fontSize = 12.sp)
              }
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

          Text(
            text = "Battery Optimization",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Set to 'Unrestricted' in App Info so unlock detection is not paused by battery saver.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // 4. Audio & Reciter Settings (Audio)
    if (selectedTab == SettingsTab.AUDIO) item {
      SettingsSectionHeader(title = "Audio Recitation", icon = Icons.Default.GraphicEq)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Reciter (EveryAyah)",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(6.dp))

          ReciterDropdown(
            currentReciter = settings.selectedReciter,
            onReciterChanged = onReciterChanged
          )

          Spacer(modifier = Modifier.height(14.dp))

          Text(
            text = "Audio Playback Speed",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { spd ->
              val isSelected = kotlin.math.abs(selectedAudioSpeed - spd) < 0.01f
              OptionChip(
                label = formatSpeedLabel(spd),
                selected = isSelected,
                onClick = { onAudioSpeedChanged(spd) },
                modifier = Modifier.testTag("audio_speed_chip_${spd}")
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Autoplay Audio on Unlock",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Plays recitation automatically when the unlock screen appears",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = settings.autoPlayAudioOnUnlock,
              onCheckedChange = onAutoPlayChanged,
              colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
              )
            )
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Target Repetitions per Ayah",
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "${settings.repeatCountGoal}x",
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.secondary
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(3, 5, 7, 10, 20).forEach { goal ->
              OptionChip(
                label = "${goal}x",
                selected = settings.repeatCountGoal == goal,
                onClick = { onRepeatGoalChanged(goal) }
              )
            }
          }
          Slider(
            value = settings.repeatCountGoal.toFloat().coerceIn(1f, 20f),
            onValueChange = { onRepeatGoalChanged(it.toInt()) },
            valueRange = 1f..20f,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
          )

          HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

          AudioRepetitionControls(
            settings = settings,
            onRecitationPauseChanged = onRecitationPauseChanged,
            onBlockRepeatChanged = onBlockRepeatChanged
          )
        }
      }
    }

    // 5. Display & Typography Settings (Display)
    if (selectedTab == SettingsTab.DISPLAY) item {
      SettingsSectionHeader(title = "Display & Reading", icon = Icons.Default.TextFields)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Arabic Font Size",
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "${settings.arabicFontSizeSp} sp",
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.primary
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("10sp", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
              value = settings.arabicFontSizeSp.toFloat().coerceIn(10f, 48f),
              onValueChange = { onFontSizeChanged(it.toInt()) },
              valueRange = 10f..48f,
              modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .testTag("font_size_slider"),
              colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
              )
            )
            Text("48sp", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }

          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Arabic Line Spacing",
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = String.format(Locale.US, "%.2fx", arabicLineSpacing),
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = MaterialTheme.colorScheme.primary
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("1.4x", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
              value = arabicLineSpacing.coerceIn(
                ThemePreferences.MIN_ARABIC_LINE_SPACING,
                ThemePreferences.MAX_ARABIC_LINE_SPACING
              ),
              onValueChange = { onLineSpacingChanged(it) },
              valueRange = ThemePreferences.MIN_ARABIC_LINE_SPACING..ThemePreferences.MAX_ARABIC_LINE_SPACING,
              modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .testTag("line_spacing_slider"),
              colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
              )
            )
            Text("2.6x", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

          // Highlight Quranic Linking Words (أدوات الربط)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Highlight Linking Words (أدوات الربط)",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Colors Quranic connectors and attached وَ/فَ particles without altering Uthmani text or diacritics.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = highlightLinkingWords,
              onCheckedChange = onHighlightLinkingWordsChanged,
              modifier = Modifier.testTag("highlight_linking_words_switch"),
              colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
              )
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          val safeColorHex = sanitizeLinkingColorHex(linkingWordsColorHex)
          val onDarkPreviewSurface = MaterialTheme.colorScheme.surfaceVariant.luminance() < 0.5f
          val resolvedPreviewColor = resolveLinkingColor(safeColorHex, onDarkPreviewSurface)
          val waqfPreviewColor = if (onDarkPreviewSurface) GoldLight else GoldDark

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Highlight Color",
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              color = if (highlightLinkingWords) {
                MaterialTheme.colorScheme.onSurface
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              }
            )
            Text(
              text = linkingColorDisplayName(safeColorHex),
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (highlightLinkingWords) resolvedPreviewColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            LINKING_WORD_COLOR_OPTIONS.forEach { option ->
              val isSelected = safeColorHex == option.hex
              val swatchColor = Color(if (onDarkPreviewSurface) option.darkBackgroundArgb else option.lightBackgroundArgb)
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .clip(CircleShape)
                  .clickable(
                    enabled = highlightLinkingWords,
                    role = Role.RadioButton,
                    onClick = { onLinkingWordsColorHexChanged(option.hex) }
                  )
                  .semantics {
                    contentDescription = "${option.name} highlight color"
                    selected = isSelected
                  }
                  .testTag("linking_color_swatch_${option.hex}")
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (highlightLinkingWords) swatchColor else swatchColor.copy(alpha = 0.35f))
                    .border(
                      width = if (isSelected) 2.5.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                      shape = CircleShape
                    )
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Live RTL Uthmani Preview
          val previewSample = "وَلَٰكِنَّ أَكْثَرَهُمْ لَا يَعْلَمُونَ ۚ فَسَبِّحْ بِحَمْدِ رَبِّكَ"
          val previewAnnotated = remember(previewSample, highlightLinkingWords, resolvedPreviewColor, waqfPreviewColor) {
            buildAnnotatedString {
              val tokens = previewSample.split(Regex("\\s+")).filter { it.isNotBlank() }
              tokens.forEachIndexed { index, token ->
                appendArabicTokenWithHighlighting(
                  rawToken = token,
                  highlightLinkingWords = highlightLinkingWords,
                  linkingColor = resolvedPreviewColor,
                  waqfColor = waqfPreviewColor
                )
                if (index < tokens.lastIndex) append(" ")
              }
            }
          }

          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = "Preview",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Start)
              )
              Spacer(modifier = Modifier.height(6.dp))
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                  text = previewAnnotated,
                  fontSize = 21.sp,
                  lineHeight = 36.sp,
                  fontFamily = FontFamily.Serif,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

          // Personal Word Highlighting (long-press any visible word)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Personal Word Highlights",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Long-press any visible word to highlight it personally (overrides linking-word color).",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = personalHighlightsEnabled,
              onCheckedChange = onPersonalHighlightsEnabledChanged,
              modifier = Modifier.testTag("personal_highlights_switch"),
              colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
              )
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          val safePersonalHex = sanitizePersonalHighlightColorHex(personalHighlightColorHex)
          val resolvedPersonalColor = resolvePersonalHighlightColor(safePersonalHex, onDarkPreviewSurface)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Default Personal Color",
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              color = if (personalHighlightsEnabled) {
                MaterialTheme.colorScheme.onSurface
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              }
            )
            Text(
              text = personalHighlightColorDisplayName(safePersonalHex),
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (personalHighlightsEnabled) resolvedPersonalColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            LINKING_WORD_COLOR_OPTIONS.forEach { option ->
              val isSelected = safePersonalHex == option.hex
              val swatchColor = Color(if (onDarkPreviewSurface) option.darkBackgroundArgb else option.lightBackgroundArgb)
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .clip(CircleShape)
                  .clickable(
                    enabled = personalHighlightsEnabled,
                    role = Role.RadioButton,
                    onClick = { onPersonalHighlightColorHexChanged(option.hex) }
                  )
                  .semantics {
                    contentDescription = "${option.name} default personal highlight color"
                    selected = isSelected
                  }
                  .testTag("personal_default_color_swatch_${option.hex}")
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (personalHighlightsEnabled) swatchColor else swatchColor.copy(alpha = 0.35f))
                    .border(
                      width = if (isSelected) 2.5.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                      shape = CircleShape
                    )
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

          Text(
            text = "Pure Arabic Hifz Mode",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = "Focuses on Arabic script during unlock review. Use the word-hide button on the memorization screen for random fill-in-the-blank practice.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
          )
        }
      }
    }

    // 5b. Offline Quran Text & Cache Limit (Data)
    if (selectedTab == SettingsTab.DATA) item {
      OfflineQuranAndCacheCard(
        downloadedSurahsCount = downloadedSurahsCount,
        offlineDownload = offlineDownload,
        cacheLimitMb = settings.cacheLimitMb,
        onStartDownloadFullQuran = onStartDownloadFullQuran,
        onCancelDownloadFullQuran = onCancelDownloadFullQuran,
        onCacheLimitChanged = onCacheLimitChanged
      )
    }

    // 6. Backup, Restore & Storage (Data)
    if (selectedTab == SettingsTab.DATA) item {
      SettingsSectionHeader(title = "Backup, Restore & Storage", icon = Icons.Default.Backup)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "Export or restore your memorization progress and preferences as JSON using Storage Access Framework. Backups never include credentials.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = { exportBackupLauncher.launch("quran-memorizer-backup.json") },
              modifier = Modifier
                .weight(1f)
                .testTag("export_backup_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Backup", fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
              onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
              modifier = Modifier
                .weight(1f)
                .testTag("import_backup_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Restore", fontSize = 12.sp, maxLines = 1)
            }
          }

          HorizontalDivider()

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Audio Cache Size",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "$cacheSizeFormatted ($cachedCount files)",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
              onClick = { showClearCacheDialog = true },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Clear Cache", fontSize = 12.sp, maxLines = 1)
            }
          }

          OutlinedButton(
            onClick = { showClearDataDialog = true },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("clear_all_data_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
          ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Clear All Local User Data", fontSize = 12.sp)
          }
        }
      }
    }

    // 7. Diagnostics & Error Logs (Data)
    if (selectedTab == SettingsTab.DATA) item {
      SettingsSectionHeader(title = "Diagnostics", icon = Icons.Default.BugReport)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val sizeKb = diagnostics.sizeBytes / 1024.0
          Text(
            text = "${diagnostics.entryCount} unique issues (${diagnostics.totalOccurrences} occurrences) • ${String.format("%.1f", sizeKb)} KB / 500 KB",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = "Stores only deduplicated warnings, errors, crashes, and device info locally. Credentials and personal data are never logged.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = { showDiagnosticsDialog = true },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("view_logs_button")
            ) {
              Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("View", fontSize = 12.sp)
            }
            OutlinedButton(
              onClick = {
                copyTextToClipboard(context, "Quran Memorizer Diagnostics", AppLogger.getFormattedReportNow())
                onShowMessage("Diagnostics copied to clipboard")
              },
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copy", fontSize = 12.sp)
            }
            OutlinedButton(
              onClick = { exportLogsLauncher.launch("quran-memorizer-diagnostics.txt") },
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Export", fontSize = 12.sp)
            }
            OutlinedButton(
              onClick = { shareText(context, "Quran Memorizer Diagnostics", AppLogger.getFormattedReportNow(), onShowMessage) },
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Share", fontSize = 12.sp)
            }
            OutlinedButton(
              onClick = { showClearLogsDialog = true },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Clear", fontSize = 12.sp)
            }
          }
        }
      }
    }

    // 8. About (reads app name & versionName from PackageManager, NOT BuildConfig) (Data)
    if (selectedTab == SettingsTab.DATA) item {
      SettingsSectionHeader(title = "About", icon = Icons.Default.Info)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = appInfo.appName,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Version ${appInfo.versionName} (Build ${appInfo.versionCode})",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
          )
          Text(
            text = "Memorize the Holy Quran upon phone unlock with authentic Uthmani text, random word occlusion, recitation playback controls, and offline caching.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = "Quran text API: api.alquran.cloud • Audio recitations: EveryAyah",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // 9. Support Card (exact required copy & Ko-fi URL) (Data)
    if (selectedTab == SettingsTab.DATA) item {
      SettingsSectionHeader(title = "Support", icon = Icons.Default.Coffee)
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Support",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
          )
          Text(
            text = "Found this useful? A coffee goes a long way ☕",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSecondaryContainer
          )
          Button(
            onClick = { openExternalUrl(context, SUPPORT_KOFI_URL, onShowMessage) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary
            ),
            modifier = Modifier.testTag("support_coffee_button")
          ) {
            Icon(Icons.Default.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Buy Me a Coffee", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
  }

  // Dialogs
  if (showClearCacheDialog) {
    AlertDialog(
      onDismissRequest = { showClearCacheDialog = false },
      title = { Text("Clear Audio Cache?") },
      text = { Text("This removes downloaded MP3 recitation files. Your memorization progress and settings are kept.") },
      confirmButton = {
        Button(
          onClick = {
            onClearCache()
            showClearCacheDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Clear Cache") }
      },
      dismissButton = {
        TextButton(onClick = { showClearCacheDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showClearDataDialog) {
    AlertDialog(
      onDismissRequest = { showClearDataDialog = false },
      icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
      title = { Text("Clear All Local Data?") },
      text = { Text("This resets all memorization progress, repetition counters, preferences, theme choice, and cached audio. Export a JSON backup first if you want to keep your progress.") },
      confirmButton = {
        Button(
          onClick = {
            onClearAllData()
            showClearDataDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Clear Everything") }
      },
      dismissButton = {
        TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showClearLogsDialog) {
    AlertDialog(
      onDismissRequest = { showClearLogsDialog = false },
      title = { Text("Clear Diagnostic Logs?") },
      text = { Text("Remove all locally stored warnings, errors, and crash entries?") },
      confirmButton = {
        Button(
          onClick = {
            scope.launch { AppLogger.clearLogs() }
            showClearLogsDialog = false
            onShowMessage("Diagnostics cleared")
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Clear Logs") }
      },
      dismissButton = {
        TextButton(onClick = { showClearLogsDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showDiagnosticsDialog) {
    AlertDialog(
      onDismissRequest = { showDiagnosticsDialog = false },
      title = { Text("Diagnostic Report") },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState())
        ) {
          Text(
            text = diagnostics.formattedReport,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showDiagnosticsDialog = false }) { Text("Close") }
      },
      dismissButton = {
        TextButton(
          onClick = {
            copyTextToClipboard(context, "Quran Memorizer Diagnostics", diagnostics.formattedReport)
            onShowMessage("Diagnostics copied")
          }
        ) { Text("Copy") }
      }
    )
  }
}

private data class AppPackageDisplayInfo(
  val appName: String,
  val versionName: String,
  val versionCode: Long
)

private fun readAppPackageInfo(context: Context): AppPackageDisplayInfo {
  val appName = context.getString(R.string.app_name)
  return try {
    val pm = context.packageManager
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      pm.getPackageInfo(context.packageName, 0)
    }
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      info.longVersionCode
    } else {
      @Suppress("DEPRECATION")
      info.versionCode.toLong()
    }
    AppPackageDisplayInfo(
      appName = appName,
      versionName = info.versionName ?: "unknown",
      versionCode = code
    )
  } catch (e: Exception) {
    AppLogger.warn("SettingsScreen", "Failed reading PackageInfo", e)
    AppPackageDisplayInfo(appName = appName, versionName = "unknown", versionCode = 0L)
  }
}

private fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
  try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
  } catch (e: ActivityNotFoundException) {
    onError("No browser app found to open link.")
  } catch (e: Exception) {
    AppLogger.warn("SettingsScreen", "Failed opening external URL", e)
    onError("Could not open link.")
  }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, subject: String, text: String, onError: (String) -> Unit) {
  try {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, subject)
      putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
  } catch (e: Exception) {
    AppLogger.warn("SettingsScreen", "Failed sharing diagnostics", e)
    onError("No app available to share diagnostics.")
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReciterDropdown(
  currentReciter: String,
  onReciterChanged: (String) -> Unit
) {
  var expanded by remember { mutableStateOf(false) }

  val reciters = listOf(
    "Husary_128kbps" to "Mahmoud Khalil Al-Hussary (Murattal)",
    "Husary_Muallim_128kbps" to "Mahmoud Khalil Al-Hussary (Mu'allim)",
    "Alafasy_128kbps" to "Mishary Rashid Al-Afasy",
    "Abdul_Basit_Murattal_192kbps" to "Abdul Basit (Murattal)",
    "Minshawy_Murattal_128kbps" to "Mohamed Siddiq El-Minshawi"
  )

  val currentLabel = reciters.find { it.first == currentReciter }?.second ?: "Mahmoud Khalil Al-Hussary (Murattal)"

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded }
  ) {
    OutlinedTextField(
      value = currentLabel,
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier
        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
        .fillMaxWidth(),
      shape = RoundedCornerShape(12.dp)
    )

    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      reciters.forEach { (id, label) ->
        DropdownMenuItem(
          text = { Text(label, fontSize = 13.sp) },
          onClick = {
            onReciterChanged(id)
            expanded = false
          }
        )
      }
    }
  }
}
