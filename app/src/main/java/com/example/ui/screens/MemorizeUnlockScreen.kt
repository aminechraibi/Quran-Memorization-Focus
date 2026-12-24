package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.AyahEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.preferences.ThemePreferences
import com.example.memorization.MemorizationMode
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.ui.components.AyahNumberCircle
import com.example.ui.components.CompactAudioToolbar
import com.example.ui.components.DisplayOptionsDialog
import com.example.ui.components.MemorizationToolbar
import com.example.ui.components.MemorizeBottomActions
import com.example.ui.components.MemorizeHeader
import com.example.ui.components.PersonalHighlightDialog
import com.example.ui.components.PersonalHighlightTarget
import com.example.ui.components.RecallExercisesDialog
import com.example.ui.components.RepetitionAdjustDialog
import com.example.ui.components.SnoozeSkipDialog
import com.example.ui.components.VerseNavigationRow
import com.example.ui.components.rememberMemorizePalette
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
import com.example.ui.text.appendArabicTokenWithHighlighting
import com.example.ui.text.personalWordHighlightKey
import com.example.ui.text.resolveLinkingColor
import com.example.ui.text.resolvePersonalHighlightColor
import com.example.ui.text.sanitizePersonalHighlightColorHex
import com.example.ui.theme.EmeraldDark
import kotlin.math.roundToInt
import kotlin.random.Random

private val WAQF_MARKS = setOf(
  '\u06D6', // ۖ (صلى)
  '\u06D7', // ۗ (قلى)
  '\u06D8', // ۘ (مـ)
  '\u06D9', // ۙ (لا)
  '\u06DA', // ۚ (ج)
  '\u06DB', // ۛ (معانقة ۛ ۛ)
  '\u06DC', // ۜ (س)
  '\u06DD', // ۝ (end of ayah)
  '\u06DE', // ۞ (rub el hizb)
  '\u06E9'  // ۩ (sajdah)
)

private val STANDALONE_WAQF_TEXT_TOKENS = setOf(
  "مـ", "م", "لا", "ج", "صلى", "قلى", "س"
)

/**
 * Returns true when a whitespace-delimited token is purely a Quranic pause (Waqf) mark
 * or ornamental symbol rather than a memorizable Arabic word.
 * Voweled words such as "لَا" (with fatha) are intentionally NOT treated as pause marks.
 */
internal fun isStandaloneWaqfToken(token: String): Boolean {
  val trimmed = token.trim()
  if (trimmed.isEmpty()) return true
  if (trimmed in STANDALONE_WAQF_TEXT_TOKENS) return true
  return trimmed.all { it in WAQF_MARKS || it == '\u0640' || it.isWhitespace() }
}

/**
 * Splits a token into its memorizable Arabic base word and any trailing Waqf pause mark(s)
 * so pause signs always stay visible even when the word itself is hidden.
 */
internal fun splitTrailingWaqf(token: String): Pair<String, String> {
  var endIndex = token.length
  while (endIndex > 0 && token[endIndex - 1] in WAQF_MARKS) {
    endIndex--
  }
  return token.substring(0, endIndex) to token.substring(endIndex)
}

/**
 * Selects a random subset of memorizable words per ayah to hide for fill-in-the-blank practice.
 * Never selects Quranic pause marks (Waqf signs). When [hideFraction] is 1.0 (100% mode),
 * hides all eligible memorizable words while keeping Waqf marks visible.
 */
internal fun pickRandomOccludedWords(
  ayahs: List<AyahEntity>,
  hideFraction: Float = 0.4f,
  random: Random = Random.Default
): Set<String> {
  val hidden = mutableSetOf<String>()
  val safeFraction = hideFraction.coerceIn(0.1f, 1.0f)
  ayahs.forEach { ayah ->
    val words = ayah.textArabic
      .replace("۝", "")
      .trim()
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }
    val eligibleIndices = words.indices.filter { idx ->
      val token = words[idx]
      !isStandaloneWaqfToken(token) && splitTrailingWaqf(token).first.isNotBlank()
    }
    if (eligibleIndices.isEmpty()) return@forEach
    val countToHide = if (safeFraction >= 0.99f) {
      eligibleIndices.size
    } else {
      val maxHide = (eligibleIndices.size - 1).coerceAtLeast(1)
      (eligibleIndices.size * safeFraction).roundToInt().coerceIn(1, maxHide)
    }
    eligibleIndices.shuffled(random).take(countToHide).forEach { idx ->
      hidden.add("${ayah.id}_$idx")
    }
  }
  return hidden
}

/**
 * Hides every eligible word except the first memorizable word of each ayah (First-Word Recall mode).
 */
internal fun pickFirstWordRecallHiddenKeys(ayahs: List<AyahEntity>): Set<String> {
  val hidden = mutableSetOf<String>()
  ayahs.forEach { ayah ->
    val words = ayah.textArabic
      .replace("۝", "")
      .trim()
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }
    val eligibleIndices = words.indices.filter { idx ->
      val token = words[idx]
      !isStandaloneWaqfToken(token) && splitTrailingWaqf(token).first.isNotBlank()
    }
    eligibleIndices.drop(1).forEach { idx ->
      hidden.add("${ayah.id}_$idx")
    }
  }
  return hidden
}

@Composable
fun MemorizeUnlockScreen(
  ayah: AyahEntity?,
  ayahs: List<AyahEntity> = emptyList(),
  settings: UserSettingsEntity,
  audioState: AudioPlayerState,
  defaultMode: MemorizationMode = MemorizationMode.HIFZ,
  arabicLineSpacing: Float = ThemePreferences.DEFAULT_ARABIC_LINE_SPACING,
  isTestMode: Boolean = false,
  isBookmarked: Boolean = false,
  nextVerseHint: AyahEntity? = null,
  similarVerses: List<SimilarVerseFinder.SimilarVerseMatch> = emptyList(),
  highlightLinkingWords: Boolean = false,
  linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
  personalHighlightsEnabled: Boolean = true,
  personalHighlightColorHex: String = DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX,
  personalWordHighlights: Map<String, String> = emptyMap(),
  onSetPersonalWordHighlight: (surahNumber: Int, ayahNumberInSurah: Int, wordIndex: Int, colorHex: String) -> Unit = { _, _, _, _ -> },
  onRemovePersonalWordHighlight: (surahNumber: Int, ayahNumberInSurah: Int, wordIndex: Int) -> Unit = { _, _, _ -> },
  onFontSizeChanged: (Int) -> Unit = {},
  onLineSpacingChanged: (Float) -> Unit = {},
  onWordHidePercentChanged: (Int) -> Unit = {},
  onToggleTranslation: () -> Unit = {},
  onToggleTransliteration: () -> Unit = {},
  onToggleLinkingWords: () -> Unit = {},
  onReciterChanged: (String) -> Unit = {},
  onAudioSpeedChanged: (Float) -> Unit = {},
  onSkipAudioPrevious: () -> Unit = {},
  onSkipAudioNext: () -> Unit = {},
  onBlockRepeatChanged: (Int) -> Unit = {},
  onRecitationPauseChanged: (Int) -> Unit = {},
  onToggleBookmark: (Int) -> Unit = {},
  onSnoozeClicked: (Int) -> Unit = {},
  onSkipSessionClicked: () -> Unit = {},
  onSetRepetitionCount: (Int) -> Unit = {},
  onSetRepetitionGoal: (Int) -> Unit = {},
  onEnterMurajaaMode: () -> Unit = {},
  onOpenSettings: (() -> Unit)? = null,
  onDoneClicked: (ReviewQuality, MemorizationMode) -> Unit,
  onRepeatClicked: (Boolean) -> Unit,
  onPreviousClicked: (MemorizationMode) -> Unit,
  onNextClicked: (MemorizationMode) -> Unit,
  onToggleAudio: () -> Unit,
  onSelectAudioStartVerse: (Int) -> Unit = {},
  onToggleRepeatSingleVerse: () -> Unit = {},
  onReplayAudio: () -> Unit,
  onSeekAudio: (Long) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = rememberMemorizePalette()
  val displayAyahs = remember(ayah, ayahs) {
    if (ayahs.isNotEmpty()) ayahs else listOfNotNull(ayah)
  }
  val primaryAyah = displayAyahs.firstOrNull() ?: ayah
  val displayPassageKey = remember(displayAyahs) {
    displayAyahs.joinToString(",") { it.id.toString() }
  }

  // Persist active mode and exercise state across recompositions & configuration changes
  var activeModeName by rememberSaveable { mutableStateOf(defaultMode.name) }
  var hasUserChangedMode by rememberSaveable { mutableStateOf(false) }
  val activeMode = MemorizationMode.fromString(activeModeName)

  var lastPassageKey by rememberSaveable { mutableStateOf("") }
  var isOcclusionActive by rememberSaveable { mutableStateOf(false) }
  var isFirstWordMode by rememberSaveable { mutableStateOf(false) }
  var hiddenKeysSerialized by rememberSaveable { mutableStateOf("") }
  var selectedQualityName by rememberSaveable { mutableStateOf(ReviewQuality.GOOD.name) }
  var isSubmitting by remember { mutableStateOf(false) }

  var showRepetitionDialog by remember { mutableStateOf(false) }
  var showDisplayOptionsDialog by remember { mutableStateOf(false) }
  var showSnoozeSkipDialog by remember { mutableStateOf(false) }
  var showExercisesDialog by remember { mutableStateOf(false) }
  var highlightTarget by remember { mutableStateOf<PersonalHighlightTarget?>(null) }
  var highlightSelectedHex by remember { mutableStateOf(sanitizePersonalHighlightColorHex(personalHighlightColorHex)) }
  var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

  val hiddenWordKeys = remember(hiddenKeysSerialized) {
    if (hiddenKeysSerialized.isBlank()) emptySet()
    else hiddenKeysSerialized.split(",").filter { it.isNotBlank() }.toSet()
  }
  val selectedQuality = remember(selectedQualityName) {
    ReviewQuality.entries.firstOrNull { it.name == selectedQualityName } ?: ReviewQuality.GOOD
  }

  // Apply configured default mode before the user explicitly switches modes
  LaunchedEffect(defaultMode) {
    if (!hasUserChangedMode) {
      activeModeName = defaultMode.name
    }
  }

  // Preserve hidden-word positions while staying on the same passage; reset on passage change
  LaunchedEffect(displayPassageKey) {
    isSubmitting = false
    if (displayPassageKey.isNotEmpty() && lastPassageKey != displayPassageKey) {
      lastPassageKey = displayPassageKey
      isOcclusionActive = false
      isFirstWordMode = false
      hiddenKeysSerialized = ""
      selectedQualityName = ReviewQuality.GOOD.name
    }
    if (displayAyahs.isNotEmpty() && audioState.selectedStartIndex !in displayAyahs.indices) {
      onSelectAudioStartVerse(0)
    }
  }

  val setHiddenKeys: (Set<String>) -> Unit = { keys ->
    hiddenKeysSerialized = keys.joinToString(",")
  }

  val handleSelectMode: (MemorizationMode) -> Unit = { newMode ->
    hasUserChangedMode = true
    activeModeName = newMode.name
    when (newMode) {
      MemorizationMode.TILAWA -> {
        isOcclusionActive = false
        isFirstWordMode = false
        setHiddenKeys(emptySet())
      }
      MemorizationMode.MURAJAA -> {
        onEnterMurajaaMode()
      }
      MemorizationMode.HIFZ -> Unit
    }
  }

  val handleDisableHiding: () -> Unit = {
    isOcclusionActive = false
    isFirstWordMode = false
    setHiddenKeys(emptySet())
  }

  val handleSelectHidePercent: (Int) -> Unit = { pct ->
    val clamped = pct.coerceIn(10, 100)
    onWordHidePercentChanged(clamped)
    isFirstWordMode = false
    val nextKeys = pickRandomOccludedWords(displayAyahs, hideFraction = clamped / 100f)
    setHiddenKeys(nextKeys)
    isOcclusionActive = nextKeys.isNotEmpty()
  }

  val handleShuffleExercise: () -> Unit = {
    val clamped = settings.wordHidePercent.coerceIn(10, 100)
    isFirstWordMode = false
    val nextKeys = pickRandomOccludedWords(displayAyahs, hideFraction = clamped / 100f)
    setHiddenKeys(nextKeys)
    isOcclusionActive = nextKeys.isNotEmpty()
  }

  val handleToggleFirstWord: () -> Unit = {
    if (isOcclusionActive && isFirstWordMode) {
      handleDisableHiding()
    } else {
      isFirstWordMode = true
      val nextKeys = pickFirstWordRecallHiddenKeys(displayAyahs)
      setHiddenKeys(nextKeys)
      isOcclusionActive = nextKeys.isNotEmpty()
    }
  }

  val revealWord: (String) -> Unit = { key ->
    val updated = hiddenWordKeys - key
    setHiddenKeys(updated)
    if (updated.isEmpty()) {
      isOcclusionActive = false
      isFirstWordMode = false
    }
  }

  val passageTitle = remember(displayAyahs) {
    if (displayAyahs.isEmpty()) {
      "Quran Memorizer"
    } else {
      val first = displayAyahs.first()
      val last = displayAyahs.last()
      when {
        displayAyahs.size == 1 -> "${first.surahNameEnglish} · ${first.ayahNumberInSurah}"
        first.surahNumber == last.surahNumber -> "${first.surahNameEnglish} · ${first.ayahNumberInSurah}–${last.ayahNumberInSurah}"
        else -> "${first.surahNameEnglish}:${first.ayahNumberInSurah} → ${last.surahNameEnglish}:${last.ayahNumberInSurah}"
      }
    }
  }

  val navCenterLabel = remember(displayAyahs.size, activeMode) {
    val unit = if (displayAyahs.size == 1) "Ayah" else "Ayat"
    "${displayAyahs.size} $unit · ${activeMode.label}"
  }

  val isTilawa = activeMode == MemorizationMode.TILAWA
  val effectiveOcclusionActive = !isTilawa && isOcclusionActive
  val safeLineSpacing = arabicLineSpacing.coerceIn(
    ThemePreferences.MIN_ARABIC_LINE_SPACING,
    ThemePreferences.MAX_ARABIC_LINE_SPACING
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
    ) {
      // 1. Minimal Header (no redundant Back arrow)
      MemorizeHeader(
        passageTitle = passageTitle,
        repetitionCount = primaryAyah?.repetitionCount ?: 0,
        repetitionGoal = settings.repeatCountGoal,
        isBookmarked = isBookmarked,
        showTranslation = settings.showTranslation,
        showTransliteration = settings.showTransliteration,
        palette = palette,
        onRepetitionClicked = { if (primaryAyah != null) showRepetitionDialog = true },
        onToggleBookmark = { primaryAyah?.let { onToggleBookmark(it.id) } },
        onOpenDisplayOptions = { showDisplayOptionsDialog = true },
        onToggleTranslation = onToggleTranslation,
        onToggleTransliteration = onToggleTransliteration,
        onOpenSnoozeSkip = { showSnoozeSkipDialog = true },
        onOpenExercises = { showExercisesDialog = true },
        onOpenSettings = onOpenSettings,
        onClose = onDismiss
      )

      // 2. Single Compact Memorization Toolbar
      MemorizationToolbar(
        mode = activeMode,
        isOcclusionActive = effectiveOcclusionActive,
        wordHidePercent = settings.wordHidePercent.coerceIn(10, 100),
        isFirstWordMode = !isTilawa && isFirstWordMode,
        highlightLinkingWords = highlightLinkingWords,
        palette = palette,
        onSelectMode = handleSelectMode,
        onDisableHiding = handleDisableHiding,
        onSelectHidePercent = handleSelectHidePercent,
        onShuffleExercise = handleShuffleExercise,
        onToggleFirstWord = handleToggleFirstWord,
        onToggleLinkingWords = onToggleLinkingWords
      )

      // 3. Full-height, borderless scrollable Quran reading area (no auto-Bismillah)
      if (displayAyahs.isNotEmpty()) {
        val scrollState = rememberScrollState()
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("ayah_arabic_card"),
          contentAlignment = Alignment.Center
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val safeFontSizeSp = settings.arabicFontSizeSp.coerceIn(10, 48)
            val badgeSize = (safeFontSizeSp * 1.25f).coerceAtLeast(18f).dp
            val arabicTextStyle = remember(safeFontSizeSp, safeLineSpacing) {
              TextStyle(
                fontSize = safeFontSizeSp.sp,
                lineHeight = (safeFontSizeSp * safeLineSpacing).sp,
                fontFamily = FontFamily.Serif,
                textDirection = TextDirection.Rtl
              )
            }

            val linkingColor = remember(linkingWordsColorHex, palette.isDark) {
              resolveLinkingColor(linkingWordsColorHex, onDarkSurface = palette.isDark)
            }

            val circleFillColor = remember(palette) {
              if (palette.isDark) EmeraldDark else palette.accentSubtle
            }

            val (annotatedString, inlineContentMap, visibleWordRanges) = remember(
              displayAyahs,
              effectiveOcclusionActive,
              hiddenWordKeys,
              safeFontSizeSp,
              safeLineSpacing,
              highlightLinkingWords,
              linkingColor,
              personalHighlightsEnabled,
              personalWordHighlights,
              palette.isDark,
              palette.waqfColor,
              palette.accent,
              palette.accentSubtle,
              circleFillColor,
              density
            ) {
              val contentMap = mutableMapOf<String, InlineTextContent>()
              val wordRanges = mutableListOf<VisibleWordRange>()
              val built = buildAnnotatedString {
                displayAyahs.forEachIndexed { ayahIdx, itemAyah ->
                  val cleanArabicText = itemAyah.textArabic.replace("۝", "").trim()
                  val words = cleanArabicText.split(Regex("\\s+")).filter { it.isNotBlank() }

                  words.forEachIndexed { wordIdx, word ->
                    val key = "${itemAyah.id}_$wordIdx"
                    val isWaqfOnly = isStandaloneWaqfToken(word)
                    val (baseWord, trailingWaqf) = if (isWaqfOnly) "" to word else splitTrailingWaqf(word)
                    val isHiddenWord = !isWaqfOnly && effectiveOcclusionActive && key in hiddenWordKeys && baseWord.isNotBlank()

                    if (isHiddenWord) {
                      val slotId = "occluded_$key"
                      val measured = textMeasurer.measure(
                        text = baseWord,
                        style = arabicTextStyle,
                        maxLines = 1,
                        softWrap = false
                      )
                      val exactWidthSp = with(density) { measured.size.width.toSp() }
                      val exactHeightSp = with(density) { measured.size.height.toSp() }
                        .value
                        .coerceAtMost(safeFontSizeSp * 1.45f)
                        .sp
                      val verticalPadDp = if (safeFontSizeSp <= 14) 1.dp else 2.dp
                      val cornerRadiusDp = if (safeFontSizeSp <= 14) 4.dp else 8.dp
                      appendInlineContent(slotId, baseWord)
                      contentMap[slotId] = InlineTextContent(
                        Placeholder(
                          width = exactWidthSp,
                          height = exactHeightSp,
                          placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                        )
                      ) {
                        Box(
                          modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = verticalPadDp)
                            .clip(RoundedCornerShape(cornerRadiusDp))
                            .background(palette.accentSubtle)
                            .border(1.dp, palette.accent.copy(alpha = 0.65f), RoundedCornerShape(cornerRadiusDp))
                            .clickable { revealWord(key) }
                            .semantics { contentDescription = "Tap to reveal hidden word" }
                            .testTag("occluded_word_blank"),
                          contentAlignment = Alignment.Center
                        ) {
                          Box(
                            modifier = Modifier
                              .fillMaxWidth(0.55f)
                              .height(if (safeFontSizeSp <= 14) 1.5.dp else 2.dp)
                              .background(palette.accent.copy(alpha = 0.75f), RoundedCornerShape(1.dp))
                          )
                        }
                      }
                      if (trailingWaqf.isNotEmpty()) {
                        withStyle(SpanStyle(color = palette.waqfColor)) { append(trailingWaqf) }
                      }
                    } else {
                      val personalKey = personalWordHighlightKey(
                        surahNumber = itemAyah.surahNumber,
                        ayahNumberInSurah = itemAyah.ayahNumberInSurah,
                        wordIndex = wordIdx
                      )
                      val personalHex = if (personalHighlightsEnabled && !isWaqfOnly) {
                        personalWordHighlights[personalKey]
                      } else {
                        null
                      }
                      val personalColor = personalHex?.let {
                        resolvePersonalHighlightColor(it, onDarkSurface = palette.isDark)
                      }
                      val startOffset = length
                      appendArabicTokenWithHighlighting(
                        rawToken = word,
                        highlightLinkingWords = highlightLinkingWords,
                        linkingColor = linkingColor,
                        waqfColor = palette.waqfColor,
                        personalHighlightColor = personalColor
                      )
                      if (!isWaqfOnly && baseWord.isNotBlank()) {
                        wordRanges.add(
                          VisibleWordRange(
                            start = startOffset,
                            end = startOffset + baseWord.length,
                            surahNumber = itemAyah.surahNumber,
                            surahNameEnglish = itemAyah.surahNameEnglish,
                            ayahNumberInSurah = itemAyah.ayahNumberInSurah,
                            wordIndex = wordIdx,
                            wordText = baseWord
                          )
                        )
                      }
                    }

                    if (wordIdx < words.lastIndex) append(" ")
                  }

                  append("\u200F\u00A0")
                  val medallionId = "inline_ayah_number_${itemAyah.id}"
                  appendInlineContent(medallionId, "\u200F[${itemAyah.ayahNumberInSurah}]\u200F")
                  contentMap[medallionId] = InlineTextContent(
                    Placeholder(
                      width = (safeFontSizeSp * 1.32f).coerceAtLeast(18f).sp,
                      height = (safeFontSizeSp * 1.32f).coerceAtLeast(18f).sp,
                      placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                  ) {
                    AyahNumberCircle(
                      number = itemAyah.ayahNumberInSurah,
                      size = badgeSize,
                      ringColor = palette.accent,
                      fillColor = circleFillColor,
                      textColor = palette.accent,
                      modifier = Modifier.testTag("ayah_number_circle")
                    )
                  }
                  if (ayahIdx < displayAyahs.size - 1) append(" \u200F")
                }
              }
              Triple(built, contentMap, wordRanges)
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
              Text(
                text = annotatedString,
                inlineContent = inlineContentMap,
                color = palette.quranText,
                textAlign = TextAlign.Center,
                style = arabicTextStyle,
                onTextLayout = { layout -> textLayoutResult = layout },
                modifier = Modifier
                  .fillMaxWidth()
                  .pointerInput(
                    personalHighlightsEnabled,
                    visibleWordRanges,
                    personalWordHighlights,
                    personalHighlightColorHex
                  ) {
                    if (!personalHighlightsEnabled) return@pointerInput
                    detectTapGestures(
                      onLongPress = { position ->
                        val layout = textLayoutResult ?: return@detectTapGestures
                        val charOffset = layout.getOffsetForPosition(position)
                        val match = visibleWordRanges.firstOrNull { charOffset in it.start until it.end }
                          ?: visibleWordRanges.firstOrNull { charOffset == it.end }
                          ?: return@detectTapGestures
                        val bbox = try {
                          layout.getBoundingBox(charOffset.coerceIn(match.start, (match.end - 1).coerceAtLeast(match.start)))
                        } catch (_: Exception) {
                          return@detectTapGestures
                        }
                        val marginPx = 12f
                        if (position.x < bbox.left - marginPx || position.x > bbox.right + marginPx ||
                          position.y < bbox.top - marginPx || position.y > bbox.bottom + marginPx
                        ) {
                          return@detectTapGestures
                        }
                        val key = personalWordHighlightKey(
                          match.surahNumber,
                          match.ayahNumberInSurah,
                          match.wordIndex
                        )
                        val existingHex = personalWordHighlights[key]
                        highlightSelectedHex = sanitizePersonalHighlightColorHex(
                          existingHex ?: personalHighlightColorHex
                        )
                        highlightTarget = PersonalHighlightTarget(
                          surahNumber = match.surahNumber,
                          surahNameEnglish = match.surahNameEnglish,
                          ayahNumberInSurah = match.ayahNumberInSurah,
                          wordIndex = match.wordIndex,
                          wordText = match.wordText,
                          existingColorHex = existingHex
                        )
                      }
                    )
                  }
                  .testTag("ayah_arabic_text")
              )
            }

            if (settings.showTransliteration) {
              val translitLines = displayAyahs.filter { it.textTransliteration.isNotBlank() }
              if (translitLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  translitLines.forEach { item ->
                    Text(
                      text = "${item.ayahNumberInSurah}. ${item.textTransliteration}",
                      color = palette.textSecondary,
                      fontSize = 13.sp,
                      lineHeight = 19.sp,
                      fontStyle = FontStyle.Italic,
                      textAlign = TextAlign.Start,
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                }
              }
            }

            if (settings.showTranslation) {
              val transLines = displayAyahs.filter { it.textEnglish.isNotBlank() }
              if (transLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  transLines.forEach { item ->
                    Text(
                      text = "${item.ayahNumberInSurah}. ${item.textEnglish}",
                      color = palette.textPrimary.copy(alpha = 0.88f),
                      fontSize = 14.sp,
                      lineHeight = 21.sp,
                      fontWeight = FontWeight.Normal,
                      textAlign = TextAlign.Start,
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(color = palette.accent)
        }
      }

      // 4. Verse Navigation (below reading area, outside Quran text)
      VerseNavigationRow(
        centerLabel = navCenterLabel,
        palette = palette,
        onPrevious = { onPreviousClicked(activeMode) },
        onNext = { onNextClicked(activeMode) }
      )

      Spacer(modifier = Modifier.height(4.dp))

      // 5. Compact Audio Toolbar (expandable bottom sheet for secondary options)
      CompactAudioToolbar(
        ayahs = displayAyahs,
        audioState = audioState,
        reciterCode = settings.selectedReciter,
        palette = palette,
        onReciterChanged = onReciterChanged,
        onSelectStartVerse = onSelectAudioStartVerse,
        onSkipPrevious = onSkipAudioPrevious,
        onSkipNext = onSkipAudioNext,
        onToggleAudio = onToggleAudio,
        onSpeedChanged = onAudioSpeedChanged,
        onBlockRepeatChanged = onBlockRepeatChanged,
        onToggleRepeatSingleVerse = onToggleRepeatSingleVerse,
        onPauseSecondsChanged = onRecitationPauseChanged,
        onReplayAudio = onReplayAudio,
        onSeekAudio = onSeekAudio
      )

      Spacer(modifier = Modifier.height(6.dp))
      HorizontalDivider(color = palette.divider)
      Spacer(modifier = Modifier.height(4.dp))

      // 6. Two Fixed Primary Bottom Actions (Repeat + Done split button)
      MemorizeBottomActions(
        mode = activeMode,
        selectedQuality = selectedQuality,
        isSubmitting = isSubmitting,
        palette = palette,
        onSelectQuality = { quality -> selectedQualityName = quality.name },
        onRepeatClicked = {
          if (isTilawa) {
            // Tilawa Restart: replay from start of passage without changing progress
            onSelectAudioStartVerse(0)
            onReplayAudio()
          } else {
            // Hifz / Muraja'a Repeat: increment exercise counter once, save, and close without advancing
            if (!isSubmitting) {
              isSubmitting = true
              onRepeatClicked(true)
            }
          }
        },
        onDoneClicked = { quality ->
          if (!isSubmitting) {
            isSubmitting = true
            onDoneClicked(quality, activeMode)
          }
        }
      )

      Spacer(modifier = Modifier.height(6.dp))
    }
  }

  if (showRepetitionDialog && primaryAyah != null) {
    RepetitionAdjustDialog(
      currentCount = primaryAyah.repetitionCount,
      goal = settings.repeatCountGoal,
      onSetCount = onSetRepetitionCount,
      onSetGoal = onSetRepetitionGoal,
      onDismiss = { showRepetitionDialog = false }
    )
  }

  if (showDisplayOptionsDialog) {
    DisplayOptionsDialog(
      fontSizeSp = settings.arabicFontSizeSp,
      lineSpacing = safeLineSpacing,
      showTranslation = settings.showTranslation,
      showTransliteration = settings.showTransliteration,
      onFontSizeChanged = onFontSizeChanged,
      onLineSpacingChanged = onLineSpacingChanged,
      onShowTranslationChanged = { if (it != settings.showTranslation) onToggleTranslation() },
      onShowTransliterationChanged = { if (it != settings.showTransliteration) onToggleTransliteration() },
      onDismiss = { showDisplayOptionsDialog = false }
    )
  }

  if (showSnoozeSkipDialog) {
    SnoozeSkipDialog(
      onSnooze = { mins ->
        showSnoozeSkipDialog = false
        onSnoozeClicked(mins)
      },
      onSkipNext = {
        showSnoozeSkipDialog = false
        onSkipSessionClicked()
      },
      onDismiss = { showSnoozeSkipDialog = false }
    )
  }

  if (showExercisesDialog && primaryAyah != null) {
    RecallExercisesDialog(
      currentAyah = primaryAyah,
      nextVerseHint = nextVerseHint,
      similarVerses = similarVerses,
      onDismiss = { showExercisesDialog = false }
    )
  }

  val activeHighlightTarget = highlightTarget
  if (activeHighlightTarget != null) {
    PersonalHighlightDialog(
      target = activeHighlightTarget,
      selectedColorHex = highlightSelectedHex,
      isDark = palette.isDark,
      onSelectColor = { highlightSelectedHex = it },
      onApplyHighlight = {
        onSetPersonalWordHighlight(
          activeHighlightTarget.surahNumber,
          activeHighlightTarget.ayahNumberInSurah,
          activeHighlightTarget.wordIndex,
          highlightSelectedHex
        )
        highlightTarget = null
      },
      onRemoveHighlight = {
        onRemovePersonalWordHighlight(
          activeHighlightTarget.surahNumber,
          activeHighlightTarget.ayahNumberInSurah,
          activeHighlightTarget.wordIndex
        )
        highlightTarget = null
      },
      onDismiss = { highlightTarget = null }
    )
  }
}

private data class VisibleWordRange(
  val start: Int,
  val end: Int,
  val surahNumber: Int,
  val surahNameEnglish: String,
  val ayahNumberInSurah: Int,
  val wordIndex: Int,
  val wordText: String
)
