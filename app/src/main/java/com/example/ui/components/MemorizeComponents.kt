package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AyahEntity
import com.example.data.preferences.ThemePreferences
import com.example.memorization.MemorizationMode
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.ui.text.LINKING_WORD_COLOR_OPTIONS
import com.example.ui.text.personalHighlightColorDisplayName
import com.example.ui.text.sanitizePersonalHighlightColorHex
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import java.util.Locale

/**
 * Semantic, flat Material 3 colors for the memorization screen in both Light and Dark themes.
 * Keeps one primary accent (muted gold on dark, emerald on light), reserving red for linking words
 * and warnings only.
 */
@Immutable
data class MemorizePalette(
  val isDark: Boolean,
  val background: Color,
  val surface: Color,
  val controlBg: Color,
  val accent: Color,
  val accentSubtle: Color,
  val onAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val quranText: Color,
  val divider: Color,
  val waqfColor: Color,
  val doneContainer: Color
)

@Composable
fun rememberMemorizePalette(): MemorizePalette {
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.background.luminance() < 0.5f
  return remember(scheme, isDark) {
    if (isDark) {
      MemorizePalette(
        isDark = true,
        background = Color(0xFF061A13),
        surface = Color(0xFF0B241B),
        controlBg = Color(0xFF102C22),
        accent = GoldLight,
        accentSubtle = GoldPrimary.copy(alpha = 0.16f),
        onAccent = Color(0xFF281800),
        textPrimary = Color(0xFFF3F6F4),
        textSecondary = Color(0xFFA6BFB4),
        quranText = Color(0xFFFFF8EA),
        divider = Color.White.copy(alpha = 0.12f),
        waqfColor = GoldLight,
        doneContainer = Color(0xFF1F7A48)
      )
    } else {
      MemorizePalette(
        isDark = false,
        background = scheme.background,
        surface = scheme.surface,
        controlBg = scheme.surfaceVariant,
        accent = EmeraldPrimary,
        accentSubtle = EmeraldPrimary.copy(alpha = 0.12f),
        onAccent = Color.White,
        textPrimary = scheme.onBackground,
        textSecondary = scheme.onSurfaceVariant,
        quranText = Color(0xFF12201B),
        divider = scheme.outlineVariant.copy(alpha = 0.6f),
        waqfColor = GoldDark,
        doneContainer = Color(0xFF1B6E41)
      )
    }
  }
}

/**
 * Flat circular medallion with the Ayah number centered inside.
 */
@Composable
fun AyahNumberCircle(
  number: Int,
  modifier: Modifier = Modifier,
  size: Dp = 32.dp,
  ringColor: Color = GoldPrimary,
  fillColor: Color = EmeraldDark,
  textColor: Color = GoldLight
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(fillColor)
      .border(1.4.dp, ringColor, CircleShape),
    contentAlignment = Alignment.Center
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Text(
        text = "$number",
        color = textColor,
        fontSize = (size.value * 0.42f).sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 1
      )
    }
  }
}

/**
 * Minimal top header: Surah + range on one line, tappable Repetitions: x/y below,
 * Bookmark icon, Overflow menu, and Close button (no redundant Back arrow).
 */
@Composable
fun MemorizeHeader(
  passageTitle: String,
  repetitionCount: Int,
  repetitionGoal: Int,
  isBookmarked: Boolean,
  showTranslation: Boolean,
  showTransliteration: Boolean,
  palette: MemorizePalette,
  onRepetitionClicked: () -> Unit,
  onToggleBookmark: () -> Unit,
  onOpenDisplayOptions: () -> Unit,
  onToggleTranslation: () -> Unit,
  onToggleTransliteration: () -> Unit,
  onOpenSnoozeSkip: () -> Unit,
  onOpenExercises: () -> Unit,
  onOpenSettings: (() -> Unit)?,
  onClose: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onRepetitionClicked)
        .padding(vertical = 4.dp)
        .testTag("header_repetition_trigger")
    ) {
      Text(
        text = passageTitle,
        color = palette.textPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "Repetitions: $repetitionCount/$repetitionGoal",
        color = palette.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onToggleBookmark,
        modifier = Modifier
          .semantics { selected = isBookmarked }
          .testTag("bookmark_ayah_button")
      ) {
        Icon(
          imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
          contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark passage",
          tint = if (isBookmarked) palette.accent else palette.textPrimary,
          modifier = Modifier.size(22.dp)
        )
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.testTag("overflow_menu_button")
        ) {
          Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = "More options",
            tint = palette.textPrimary,
            modifier = Modifier.size(22.dp)
          )
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false }
        ) {
          DropdownMenuItem(
            text = { Text("Font & Line Spacing") },
            leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onOpenDisplayOptions()
            }
          )
          DropdownMenuItem(
            text = { Text(if (showTranslation) "Hide Translation" else "Show Translation") },
            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onToggleTranslation()
            }
          )
          DropdownMenuItem(
            text = { Text(if (showTransliteration) "Hide Transliteration" else "Show Transliteration") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onToggleTransliteration()
            }
          )
          DropdownMenuItem(
            text = { Text("Connection & Similar Verses") },
            leadingIcon = { Icon(Icons.Default.CompareArrows, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onOpenExercises()
            }
          )
          DropdownMenuItem(
            text = { Text("Snooze / Skip Session") },
            leadingIcon = { Icon(Icons.Default.Snooze, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onOpenSnoozeSkip()
            }
          )
          if (onOpenSettings != null) {
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text("Display Settings") },
              leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onOpenSettings()
              }
            )
          }
        }
      }

      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("close_unlock_screen_button")
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Close unlock session",
          tint = palette.textPrimary,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

/**
 * Single compact horizontal memorization toolbar:
 * Mode dropdown | Hide dropdown | First Word toggle | Linking words icon toggle.
 */
@Composable
fun MemorizationToolbar(
  mode: MemorizationMode,
  isOcclusionActive: Boolean,
  wordHidePercent: Int,
  isFirstWordMode: Boolean,
  highlightLinkingWords: Boolean,
  palette: MemorizePalette,
  onSelectMode: (MemorizationMode) -> Unit,
  onDisableHiding: () -> Unit,
  onSelectHidePercent: (Int) -> Unit,
  onShuffleExercise: () -> Unit,
  onToggleFirstWord: () -> Unit,
  onToggleLinkingWords: () -> Unit
) {
  var modeExpanded by remember { mutableStateOf(false) }
  var hideExpanded by remember { mutableStateOf(false) }
  val isTilawa = mode == MemorizationMode.TILAWA

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // 1. Mode dropdown
    Box {
      Surface(
        onClick = { modeExpanded = true },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("mode_dropdown_button"),
        shape = RoundedCornerShape(10.dp),
        color = palette.accentSubtle,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f))
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = when (mode) {
              MemorizationMode.HIFZ -> Icons.Default.School
              MemorizationMode.TILAWA -> Icons.AutoMirrored.Filled.MenuBook
              MemorizationMode.MURAJAA -> Icons.Default.Refresh
            },
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = when (mode) {
              MemorizationMode.HIFZ -> stringResource(R.string.mode_hifz)
              MemorizationMode.TILAWA -> stringResource(R.string.mode_tilawa)
              MemorizationMode.MURAJAA -> stringResource(R.string.mode_murajaa)
            },
            color = palette.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
          )
          Spacer(modifier = Modifier.width(2.dp))
          Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = "Select mode",
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
          )
        }
      }

      DropdownMenu(
        expanded = modeExpanded,
        onDismissRequest = { modeExpanded = false }
      ) {
        MemorizationMode.entries.forEach { option ->
          DropdownMenuItem(
            text = {
              Column {
                Text(option.label, fontWeight = if (option == mode) FontWeight.Bold else FontWeight.Normal)
                Text(option.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            },
            trailingIcon = if (option == mode) {
              { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else null,
            onClick = {
              modeExpanded = false
              onSelectMode(option)
            }
          )
        }
      }
    }

    VerticalDivider(
      modifier = Modifier.height(22.dp),
      thickness = 1.dp,
      color = palette.divider
    )

    // 2. Hide dropdown (disabled in Tilawa reading mode; includes 1st Word recall)
    Box {
      val hideActive = !isTilawa && isOcclusionActive && !isFirstWordMode
      val firstWordActive = !isTilawa && isFirstWordMode
      val anyRecallActive = hideActive || firstWordActive
      val hideLabel = when {
        isTilawa -> stringResource(R.string.toolbar_hide_off)
        firstWordActive -> stringResource(R.string.toolbar_first_word)
        else -> "Hide $wordHidePercent%"
      }
      Surface(
        onClick = { if (!isTilawa) hideExpanded = true },
        enabled = !isTilawa,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .semantics { selected = anyRecallActive }
          .testTag("hide_dropdown_button"),
        shape = RoundedCornerShape(10.dp),
        color = if (anyRecallActive) palette.accentSubtle else palette.controlBg,
        border = BorderStroke(
          1.dp,
          when {
            isTilawa -> palette.divider
            anyRecallActive -> palette.accent.copy(alpha = 0.7f)
            else -> palette.divider
          }
        )
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = when {
              firstWordActive -> Icons.Default.FormatListNumbered
              hideActive -> Icons.Default.VisibilityOff
              else -> Icons.Default.Visibility
            },
            contentDescription = null,
            tint = when {
              isTilawa -> palette.textSecondary.copy(alpha = 0.45f)
              anyRecallActive -> palette.accent
              else -> palette.textPrimary
            },
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = hideLabel,
            color = when {
              isTilawa -> palette.textSecondary.copy(alpha = 0.45f)
              anyRecallActive -> palette.accent
              else -> palette.textPrimary
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
          )
          Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = "Word hiding options",
            tint = if (isTilawa) palette.textSecondary.copy(alpha = 0.45f) else palette.textSecondary,
            modifier = Modifier.size(16.dp)
          )
        }
      }

      DropdownMenu(
        expanded = hideExpanded,
        onDismissRequest = { hideExpanded = false }
      ) {
        DropdownMenuItem(
          text = { Text("Show All Words (Off)") },
          trailingIcon = if (!isOcclusionActive) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
          } else null,
          onClick = {
            hideExpanded = false
            onDisableHiding()
          }
        )
        HorizontalDivider()
        listOf(20, 40, 60, 80, 100).forEach { pct ->
          val selectedPct = isOcclusionActive && !isFirstWordMode && wordHidePercent == pct
          DropdownMenuItem(
            text = { Text("Hide $pct%") },
            trailingIcon = if (selectedPct) {
              { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
            } else null,
            onClick = {
              hideExpanded = false
              onSelectHidePercent(pct)
            }
          )
        }
        HorizontalDivider()
        DropdownMenuItem(
          text = { Text(stringResource(R.string.toolbar_first_word)) },
          leadingIcon = { Icon(Icons.Default.FormatListNumbered, contentDescription = null) },
          trailingIcon = if (firstWordActive) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
          } else null,
          onClick = {
            hideExpanded = false
            onToggleFirstWord()
          },
          modifier = Modifier.testTag("first_word_recall_button")
        )
        if (isOcclusionActive && !isFirstWordMode) {
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text("New Random Exercise") },
            leadingIcon = { Icon(Icons.Default.Shuffle, contentDescription = null) },
            onClick = {
              hideExpanded = false
              onShuffleExercise()
            }
          )
        }
      }
    }

    // 4. Linking words toggle icon
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(38.dp)
        .clip(CircleShape)
        .background(if (highlightLinkingWords) palette.accentSubtle else palette.controlBg)
        .border(
          1.dp,
          if (highlightLinkingWords) palette.accent.copy(alpha = 0.8f) else palette.divider,
          CircleShape
        )
        .clickable(role = Role.Switch, onClick = onToggleLinkingWords)
        .semantics {
          contentDescription = if (highlightLinkingWords) "Disable linking words highlight" else "Enable linking words highlight"
          selected = highlightLinkingWords
        }
        .testTag("linking_words_toggle_button")
    ) {
      Icon(
        imageVector = Icons.Default.Link,
        contentDescription = null,
        tint = if (highlightLinkingWords) palette.accent else palette.textSecondary,
        modifier = Modifier.size(19.dp)
      )
    }
  }
}

/**
 * Navigation row placed below the reading area and outside the Quran text.
 */
@Composable
fun VerseNavigationRow(
  centerLabel: String,
  palette: MemorizePalette,
  onPrevious: () -> Unit,
  onNext: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    TextButton(
      onClick = onPrevious,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("nav_previous_button"),
      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(20.dp)
      )
      Text(
        text = stringResource(R.string.action_previous),
        color = palette.accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
      )
    }

    Text(
      text = centerLabel,
      color = palette.textSecondary,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
    )

    TextButton(
      onClick = onNext,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("nav_next_button"),
      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
      Text(
        text = stringResource(R.string.action_next),
        color = palette.accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
      )
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

/**
 * Fixed bottom actions: Repeat button + Done (Good) split button.
 * In Tilawa mode, provides a Finish Reading button that does NOT alter memorization progress.
 */
@Composable
fun MemorizeBottomActions(
  mode: MemorizationMode,
  selectedQuality: ReviewQuality,
  isSubmitting: Boolean,
  palette: MemorizePalette,
  onSelectQuality: (ReviewQuality) -> Unit,
  onRepeatClicked: () -> Unit,
  onDoneClicked: (ReviewQuality) -> Unit
) {
  var qualityMenuExpanded by remember { mutableStateOf(false) }
  val isTilawa = mode == MemorizationMode.TILAWA

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Repeat exercise (or Restart in Tilawa)
    OutlinedButton(
      onClick = onRepeatClicked,
      enabled = !isSubmitting,
      modifier = Modifier
        .weight(1f)
        .height(50.dp)
        .testTag("repeat_ayah_button"),
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.75f)),
      colors = ButtonDefaults.outlinedButtonColors(
        containerColor = palette.controlBg,
        contentColor = palette.accent
      ),
      contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
      Icon(
        imageVector = Icons.Default.Repeat,
        contentDescription = null,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = if (isTilawa) stringResource(R.string.action_restart) else stringResource(R.string.action_repeat),
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (isTilawa) {
      // Tilawa: neutral completion that leaves memorization progress untouched
      Button(
        onClick = { if (!isSubmitting) onDoneClicked(ReviewQuality.GOOD) },
        enabled = !isSubmitting,
        modifier = Modifier
          .weight(1.25f)
          .height(50.dp)
          .testTag("done_ayah_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = palette.doneContainer,
          contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 12.dp)
      ) {
        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.action_finish_reading),
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis
        )
      }
    } else {
      // Hifz / Muraja'a: single Done split button with inline difficulty dropdown
      Box(modifier = Modifier.weight(1.25f)) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
          shape = RoundedCornerShape(14.dp),
          color = palette.doneContainer
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = !isSubmitting) {
                  onDoneClicked(selectedQuality)
                }
                .padding(start = 12.dp, end = 6.dp)
                .testTag("done_ayah_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = "Done (${selectedQuality.label})",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
              )
            }

            VerticalDivider(
              modifier = Modifier.height(26.dp),
              thickness = 1.dp,
              color = Color.White.copy(alpha = 0.28f)
            )

            Box(
              modifier = Modifier
                .width(48.dp)
                .fillMaxHeight()
                .clickable(enabled = !isSubmitting) { qualityMenuExpanded = true }
                .semantics { contentDescription = "Select recall difficulty" }
                .testTag("done_quality_dropdown_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        DropdownMenu(
          expanded = qualityMenuExpanded,
          onDismissRequest = { qualityMenuExpanded = false }
        ) {
          ReviewQuality.entries.forEach { quality ->
            val hint = when (quality) {
              ReviewQuality.AGAIN -> "Keep in review queue"
              ReviewQuality.HARD -> "Short review interval"
              ReviewQuality.GOOD -> "Standard schedule"
              ReviewQuality.EASY -> "Longer review interval"
            }
            DropdownMenuItem(
              text = {
                Column {
                  Text(quality.label, fontWeight = if (quality == selectedQuality) FontWeight.Bold else FontWeight.Normal)
                  Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              },
              trailingIcon = if (quality == selectedQuality) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
              } else null,
              onClick = {
                qualityMenuExpanded = false
                onSelectQuality(quality)
              },
              modifier = Modifier.testTag("quality_option_${quality.name.lowercase()}")
            )
          }
        }
      }
    }
  }
}

@Composable
fun RepetitionAdjustDialog(
  currentCount: Int,
  goal: Int,
  onSetCount: (Int) -> Unit,
  onSetGoal: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Repetitions & Goal", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text("Completed", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Exercise repetitions", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          CompactStepper(
            valueText = "$currentCount",
            onDecrement = { onSetCount((currentCount - 1).coerceAtLeast(0)) },
            onIncrement = { onSetCount(currentCount + 1) },
            decrementEnabled = currentCount > 0
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text("Goal", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Target per passage (1–50)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          CompactStepper(
            valueText = "$goal",
            onDecrement = { onSetGoal((goal - 1).coerceAtLeast(1)) },
            onIncrement = { onSetGoal((goal + 1).coerceAtMost(50)) },
            decrementEnabled = goal > 1,
            incrementEnabled = goal < 50
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Done") }
    }
  )
}

@Composable
fun DisplayOptionsDialog(
  fontSizeSp: Int,
  lineSpacing: Float,
  showTranslation: Boolean,
  showTransliteration: Boolean,
  onFontSizeChanged: (Int) -> Unit,
  onLineSpacingChanged: (Float) -> Unit,
  onShowTranslationChanged: (Boolean) -> Unit,
  onShowTransliterationChanged: (Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Display Options", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Font Size", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
          Text("${fontSizeSp}sp", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
          value = fontSizeSp.toFloat().coerceIn(10f, 48f),
          onValueChange = { onFontSizeChanged(it.toInt()) },
          valueRange = 10f..48f,
          colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary
          ),
          modifier = Modifier.testTag("display_font_size_slider")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Line Spacing", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
          Text(String.format(Locale.US, "%.2fx", lineSpacing), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
          value = lineSpacing.coerceIn(
            ThemePreferences.MIN_ARABIC_LINE_SPACING,
            ThemePreferences.MAX_ARABIC_LINE_SPACING
          ),
          onValueChange = { onLineSpacingChanged(it) },
          valueRange = ThemePreferences.MIN_ARABIC_LINE_SPACING..ThemePreferences.MAX_ARABIC_LINE_SPACING,
          colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary
          ),
          modifier = Modifier.testTag("display_line_spacing_slider")
        )

        HorizontalDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Translation", fontSize = 14.sp)
          Switch(checked = showTranslation, onCheckedChange = onShowTranslationChanged)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Transliteration", fontSize = 14.sp)
          Switch(checked = showTransliteration, onCheckedChange = onShowTransliterationChanged)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}

@Composable
fun SnoozeSkipDialog(
  onSnooze: (Int) -> Unit,
  onSkipNext: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Pause Unlock Reminders") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Temporarily snooze unlock popups or skip the next session without changing your schedule.",
          fontSize = 13.sp
        )
        OutlinedButton(
          onClick = { onSnooze(15) },
          modifier = Modifier.fillMaxWidth().testTag("snooze_15m_option")
        ) { Text("Snooze 15 minutes") }
        OutlinedButton(
          onClick = { onSnooze(30) },
          modifier = Modifier.fillMaxWidth().testTag("snooze_30m_option")
        ) { Text("Snooze 30 minutes") }
        OutlinedButton(
          onClick = { onSnooze(60) },
          modifier = Modifier.fillMaxWidth().testTag("snooze_60m_option")
        ) { Text("Snooze 1 hour") }
        Button(
          onClick = onSkipNext,
          modifier = Modifier.fillMaxWidth().testTag("skip_session_option"),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) { Text("Skip Next Unlock Only") }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun RecallExercisesDialog(
  currentAyah: AyahEntity,
  nextVerseHint: AyahEntity?,
  similarVerses: List<SimilarVerseFinder.SimilarVerseMatch>,
  onDismiss: () -> Unit
) {
  var revealNextVerse by remember { mutableStateOf(false) }
  var revealFullNext by remember { mutableStateOf(false) }

  val nextOpeningWords = remember(nextVerseHint) {
    val words = nextVerseHint?.textArabic
      ?.replace("۝", "")
      ?.trim()
      ?.split(Regex("\\s+"))
      ?.filter { it.isNotBlank() }
      ?: emptyList()
    words.take(3).joinToString(" ")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Connection & Similar Verses", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Verse Connection", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (nextVerseHint != null) {
          Text(
            text = "Opening of ${nextVerseHint.surahNameEnglish} · ${nextVerseHint.ayahNumberInSurah}",
            fontSize = 12.sp
          )
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
          ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
              Text(
                text = when {
                  revealFullNext -> nextVerseHint.textArabic
                  revealNextVerse -> "$nextOpeningWords ..."
                  else -> "• • •"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Serif,
                fontSize = 19.sp,
                lineHeight = 32.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { revealNextVerse = true }, modifier = Modifier.weight(1f)) {
              Text("First 3 Words", fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                revealNextVerse = true
                revealFullNext = true
              },
              modifier = Modifier.weight(1f)
            ) { Text("Reveal Verse", fontSize = 11.sp, maxLines = 1) }
          }
        } else {
          Text("Download the next Surah for offline verse-connection exercises.", fontSize = 12.sp)
        }

        HorizontalDivider()

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Similar Verses (Local Quran)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        if (similarVerses.isEmpty()) {
          Text(
            text = "No closely matching verses found in your downloaded Surahs yet.",
            fontSize = 12.sp
          )
        } else {
          similarVerses.forEach { match ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(
                    text = "${match.ayah.surahNameEnglish} · ${match.ayah.ayahNumberInSurah}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = "${(match.similarityScore * 100).toInt()}% match",
                    fontSize = 10.sp
                  )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                  Text(
                    text = match.ayah.textArabic,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    lineHeight = 28.sp,
                    textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth()
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}

data class PersonalHighlightTarget(
  val surahNumber: Int,
  val surahNameEnglish: String,
  val ayahNumberInSurah: Int,
  val wordIndex: Int,
  val wordText: String,
  val existingColorHex: String?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalHighlightDialog(
  target: PersonalHighlightTarget,
  selectedColorHex: String,
  isDark: Boolean,
  onSelectColor: (String) -> Unit,
  onApplyHighlight: () -> Unit,
  onRemoveHighlight: () -> Unit,
  onDismiss: () -> Unit
) {
  val safeHex = sanitizePersonalHighlightColorHex(selectedColorHex)
  val selectedOption = LINKING_WORD_COLOR_OPTIONS.first { it.hex == safeHex }
  val previewColor = Color(if (isDark) selectedOption.darkBackgroundArgb else selectedOption.lightBackgroundArgb)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text("Highlight Word", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
          text = "${target.surahNameEnglish} · ${target.ayahNumberInSurah} · Word ${target.wordIndex + 1}",
          fontSize = 12.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
              text = target.wordText,
              color = previewColor,
              fontFamily = FontFamily.Serif,
              fontSize = 28.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("personal_highlight_word_preview")
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Color", fontSize = 13.sp, fontWeight = FontWeight.Medium)
          Text(
            text = personalHighlightColorDisplayName(safeHex),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = previewColor
          )
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          LINKING_WORD_COLOR_OPTIONS.forEach { option ->
            val isSelected = safeHex == option.hex
            val swatchColor = Color(if (isDark) option.darkBackgroundArgb else option.lightBackgroundArgb)
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.RadioButton, onClick = { onSelectColor(option.hex) })
                .semantics {
                  contentDescription = "${option.name} personal highlight color"
                  selected = isSelected
                }
                .testTag("personal_highlight_swatch_${option.hex}")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(swatchColor)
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

        if (target.existingColorHex != null) {
          OutlinedButton(
            onClick = onRemoveHighlight,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("remove_personal_highlight_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
          ) {
            Text("Remove Highlight")
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onApplyHighlight,
        modifier = Modifier.testTag("apply_personal_highlight_button")
      ) {
        Text("Highlight")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
