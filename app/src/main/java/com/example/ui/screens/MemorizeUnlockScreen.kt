package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.AyahEntity
import com.example.data.local.UserSettingsEntity
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.ui.components.AudioPlayerSection
import com.example.ui.components.AyahNumberCircle
import com.example.ui.components.BottomActionButtons
import com.example.ui.components.RecallExercisesDialog
import com.example.ui.components.RepetitionStepperBadge
import com.example.ui.components.SnoozeSkipDialog
import com.example.ui.components.TopUnlockBar
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.appendArabicTokenWithHighlighting
import com.example.ui.text.resolveLinkingColor
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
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
 * Never selects Quranic pause marks (Waqf signs) and always leaves at least one anchor word visible
 * per ayah with 2+ memorizable words.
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
    val maxHide = (eligibleIndices.size - 1).coerceAtLeast(1)
    val countToHide = (eligibleIndices.size * safeFraction).roundToInt().coerceIn(1, maxHide)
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
  isTestMode: Boolean = false,
  isBookmarked: Boolean = false,
  nextVerseHint: AyahEntity? = null,
  similarVerses: List<SimilarVerseFinder.SimilarVerseMatch> = emptyList(),
  highlightLinkingWords: Boolean = false,
  linkingWordsColorHex: String = DEFAULT_LINKING_WORDS_COLOR_HEX,
  onFontSizeChanged: (Int) -> Unit = {},
  onWordHidePercentChanged: (Int) -> Unit = {},
  onCycleAudioSpeed: () -> Unit = {},
  onToggleBookmark: (Int) -> Unit = {},
  onSnoozeClicked: (Int) -> Unit = {},
  onSkipSessionClicked: () -> Unit = {},
  onIncrementRepetition: () -> Unit = {},
  onDecrementRepetition: () -> Unit = {},
  onDoneClicked: (ReviewQuality) -> Unit,
  onRepeatClicked: () -> Unit,
  onPreviousClicked: () -> Unit,
  onNextClicked: () -> Unit,
  onToggleAudio: () -> Unit,
  onSelectAudioStartVerse: (Int) -> Unit = {},
  onToggleRepeatSingleVerse: () -> Unit = {},
  onReplayAudio: () -> Unit,
  onSeekAudio: (Long) -> Unit,
  onDismiss: () -> Unit
) {
  val displayAyahs = remember(ayah, ayahs) {
    if (ayahs.isNotEmpty()) ayahs else listOfNotNull(ayah)
  }
  val primaryAyah = displayAyahs.firstOrNull() ?: ayah
  val displayIdsKey = remember(displayAyahs) { displayAyahs.map { it.id } }

  var isOcclusionActive by remember { mutableStateOf(false) }
  var isFirstWordMode by remember { mutableStateOf(false) }
  var hiddenWordKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
  var selectedQuality by remember { mutableStateOf(ReviewQuality.GOOD) }
  var showSnoozeSkipDialog by remember { mutableStateOf(false) }
  var showExercisesDialog by remember { mutableStateOf(false) }

  LaunchedEffect(displayIdsKey) {
    isOcclusionActive = false
    isFirstWordMode = false
    hiddenWordKeys = emptySet()
    selectedQuality = ReviewQuality.GOOD
    if (displayAyahs.isNotEmpty() && audioState.selectedStartIndex !in displayAyahs.indices) {
      onSelectAudioStartVerse(0)
    }
  }

  val activeHideFraction = (settings.wordHidePercent.coerceIn(10, 80)) / 100f

  val toggleRandomOcclusion = {
    if (isOcclusionActive && !isFirstWordMode) {
      isOcclusionActive = false
      hiddenWordKeys = emptySet()
    } else {
      isFirstWordMode = false
      hiddenWordKeys = pickRandomOccludedWords(displayAyahs, hideFraction = activeHideFraction)
      isOcclusionActive = hiddenWordKeys.isNotEmpty()
    }
  }

  val toggleFirstWordRecall = {
    if (isOcclusionActive && isFirstWordMode) {
      isOcclusionActive = false
      isFirstWordMode = false
      hiddenWordKeys = emptySet()
    } else {
      isFirstWordMode = true
      hiddenWordKeys = pickFirstWordRecallHiddenKeys(displayAyahs)
      isOcclusionActive = hiddenWordKeys.isNotEmpty()
    }
  }

  val applyHidePercentage: (Int) -> Unit = { pct ->
    onWordHidePercentChanged(pct)
    isFirstWordMode = false
    hiddenWordKeys = pickRandomOccludedWords(displayAyahs, hideFraction = pct / 100f)
    isOcclusionActive = hiddenWordKeys.isNotEmpty()
  }

  val revealWord: (String) -> Unit = { key ->
    val updated = hiddenWordKeys - key
    hiddenWordKeys = updated
    if (updated.isEmpty()) {
      isOcclusionActive = false
      isFirstWordMode = false
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        brush = Brush.verticalGradient(
          colors = listOf(Color(0xFF071B14), Color(0xFF0D281E), Color(0xFF081611))
        )
      )
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // 1. TOP BAR + METADATA + ACTIVE RECALL CONTROLS
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        TopUnlockBar(
          ayah = primaryAyah,
          isTestMode = isTestMode,
          fontSize = settings.arabicFontSizeSp,
          isBookmarked = isBookmarked,
          onFontSizeChanged = onFontSizeChanged,
          onToggleBookmark = { primaryAyah?.let { onToggleBookmark(it.id) } },
          onOpenSnoozeSkip = { showSnoozeSkipDialog = true },
          onClose = onDismiss
        )

        if (displayAyahs.isNotEmpty()) {
          val first = displayAyahs.first()
          val last = displayAyahs.last()
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            val surahLabel = if (displayAyahs.size > 1) {
              if (first.surahNumber == last.surahNumber) {
                "${first.surahNameEnglish} • ${first.ayahNumberInSurah}–${last.ayahNumberInSurah}"
              } else {
                "${first.surahNameEnglish}:${first.ayahNumberInSurah} → ${last.surahNameEnglish}:${last.ayahNumberInSurah}"
              }
            } else {
              "${first.surahNameEnglish} (${first.surahNameArabic}) • ${first.ayahNumberInSurah}"
            }

            Row(
              modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(16.dp))
                .background(EmeraldDark)
                .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = surahLabel,
                color = GoldLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Spacer(modifier = Modifier.width(8.dp))

            RepetitionStepperBadge(
              currentCount = first.repetitionCount,
              goal = settings.repeatCountGoal,
              onIncrement = onIncrementRepetition,
              onDecrement = onDecrementRepetition
            )
          }

          // Compact horizontally scrollable recall toolbar (zero crowding/overlap)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              onClick = toggleRandomOcclusion,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("occlusion_toggle_button"),
              shape = RoundedCornerShape(12.dp),
              color = if (isOcclusionActive && !isFirstWordMode) GoldPrimary.copy(alpha = 0.22f) else Color(0xFF142B24),
              border = BorderStroke(
                1.dp,
                if (isOcclusionActive && !isFirstWordMode) GoldLight else GoldPrimary.copy(alpha = 0.35f)
              )
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (isOcclusionActive && !isFirstWordMode) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = if (isOcclusionActive) "Show all words" else "Hide random words",
                  tint = if (isOcclusionActive && !isFirstWordMode) GoldLight else Color(0xFFD4E6DF),
                  modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = if (isOcclusionActive && !isFirstWordMode) "Show (${hiddenWordKeys.size})" else "Hide ${settings.wordHidePercent}%",
                  color = if (isOcclusionActive && !isFirstWordMode) GoldLight else Color(0xFFD4E6DF),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }

            Surface(
              onClick = toggleFirstWordRecall,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("first_word_recall_button"),
              shape = RoundedCornerShape(12.dp),
              color = if (isOcclusionActive && isFirstWordMode) GoldPrimary.copy(alpha = 0.22f) else Color(0xFF142B24),
              border = BorderStroke(
                1.dp,
                if (isOcclusionActive && isFirstWordMode) GoldLight else GoldPrimary.copy(alpha = 0.3f)
              )
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.FormatListNumbered,
                  contentDescription = "First-word recall mode",
                  tint = if (isOcclusionActive && isFirstWordMode) GoldLight else Color(0xFFD4E6DF),
                  modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = "1st Word",
                  color = if (isOcclusionActive && isFirstWordMode) GoldLight else Color(0xFFD4E6DF),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }

            listOf(20, 40, 60, 80).forEach { pct ->
              val selected = settings.wordHidePercent == pct && isOcclusionActive && !isFirstWordMode
              Surface(
                onClick = { applyHidePercentage(pct) },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("hide_pct_chip_$pct"),
                shape = RoundedCornerShape(10.dp),
                color = if (selected) GoldPrimary.copy(alpha = 0.28f) else Color(0xFF10241E),
                border = BorderStroke(1.dp, if (selected) GoldLight else Color.White.copy(alpha = 0.14f))
              ) {
                Text(
                  text = "$pct%",
                  color = if (selected) GoldLight else Color(0xFFC5DDD4),
                  fontSize = 11.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                )
              }
            }

            Surface(
              onClick = { showExercisesDialog = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("recall_exercises_button"),
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFF142B24),
              border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.CompareArrows,
                  contentDescription = "Connection and similar verses",
                  tint = GoldLight,
                  modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = "Compare",
                  color = Color(0xFFD4E6DF),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }

          if (!isOcclusionActive && first.surahNumber != 9 && first.ayahNumberInSurah != 1) {
            Text(
              text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ",
              color = GoldLight.copy(alpha = 0.85f),
              fontSize = 14.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      // 2. MIDDLE: Prioritized Scrollable Uthmani Quran Text
      if (displayAyahs.isNotEmpty()) {
        Card(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ayah_arabic_card"),
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = Color(0xFF102820).copy(alpha = 0.95f)),
          border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.35f))
        ) {
          val ayahScrollState = rememberScrollState()
          Box(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(ayahScrollState)
              .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
          ) {
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val badgeSize = (settings.arabicFontSizeSp * 1.30f).dp
            val arabicTextStyle = remember(settings.arabicFontSizeSp) {
              TextStyle(
                fontSize = settings.arabicFontSizeSp.sp,
                lineHeight = (settings.arabicFontSizeSp * 1.85f).sp,
                fontFamily = FontFamily.Serif,
                textDirection = TextDirection.Rtl
              )
            }

            val linkingColor = remember(linkingWordsColorHex) {
              resolveLinkingColor(linkingWordsColorHex, onDarkSurface = true)
            }

            val (annotatedString, inlineContentMap) = remember(
              displayAyahs,
              isOcclusionActive,
              hiddenWordKeys,
              settings.arabicFontSizeSp,
              highlightLinkingWords,
              linkingColor,
              density
            ) {
              val contentMap = mutableMapOf<String, InlineTextContent>()
              val built = buildAnnotatedString {
                displayAyahs.forEachIndexed { ayahIdx, itemAyah ->
                  val cleanArabicText = itemAyah.textArabic.replace("۝", "").trim()
                  val words = cleanArabicText.split(Regex("\\s+")).filter { it.isNotBlank() }

                  words.forEachIndexed { wordIdx, word ->
                    val key = "${itemAyah.id}_$wordIdx"
                    val isWaqfOnly = isStandaloneWaqfToken(word)
                    val (baseWord, trailingWaqf) = if (isWaqfOnly) "" to word else splitTrailingWaqf(word)

                    if (!isWaqfOnly && isOcclusionActive && key in hiddenWordKeys && baseWord.isNotBlank()) {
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
                        .coerceAtMost(settings.arabicFontSizeSp * 1.45f)
                        .sp
                      val verticalPadDp = if (settings.arabicFontSizeSp <= 14) 1.dp else 2.dp
                      val cornerRadiusDp = if (settings.arabicFontSizeSp <= 14) 4.dp else 8.dp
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
                            .background(GoldPrimary.copy(alpha = 0.16f))
                            .border(1.dp, GoldLight.copy(alpha = 0.7f), RoundedCornerShape(cornerRadiusDp))
                            .clickable { revealWord(key) }
                            .testTag("occluded_word_blank"),
                          contentAlignment = Alignment.Center
                        ) {
                          Box(
                            modifier = Modifier
                              .fillMaxWidth(0.55f)
                              .height(if (settings.arabicFontSizeSp <= 14) 1.5.dp else 2.dp)
                              .background(GoldLight.copy(alpha = 0.75f), RoundedCornerShape(1.dp))
                          )
                        }
                      }
                      if (trailingWaqf.isNotEmpty()) {
                        withStyle(SpanStyle(color = GoldLight)) { append(trailingWaqf) }
                      }
                    } else {
                      appendArabicTokenWithHighlighting(
                        rawToken = word,
                        highlightLinkingWords = highlightLinkingWords,
                        linkingColor = linkingColor,
                        waqfColor = GoldLight
                      )
                    }

                    if (wordIdx < words.lastIndex) append(" ")
                  }

                  append("\u200F\u00A0")
                  val medallionId = "inline_ayah_number_${itemAyah.id}"
                  appendInlineContent(medallionId, "\u200F[${itemAyah.ayahNumberInSurah}]\u200F")
                  contentMap[medallionId] = InlineTextContent(
                    Placeholder(
                      width = (settings.arabicFontSizeSp * 1.35f).sp,
                      height = (settings.arabicFontSizeSp * 1.35f).sp,
                      placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                  ) {
                    AyahNumberCircle(
                      number = itemAyah.ayahNumberInSurah,
                      size = badgeSize,
                      modifier = Modifier.testTag("ayah_number_circle")
                    )
                  }
                  if (ayahIdx < displayAyahs.size - 1) append(" \u200F")
                }
              }
              built to contentMap
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
              Text(
                text = annotatedString,
                inlineContent = inlineContentMap,
                color = Color(0xFFFFF7E6),
                textAlign = TextAlign.Center,
                style = arabicTextStyle,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("ayah_arabic_text")
              )
            }
          }
        }
      } else {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(color = GoldPrimary)
        }
      }

      // 3. COMPACT BOTTOM AUDIO + NAVIGATION + SM-2 DONE/REPEAT
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        AudioPlayerSection(
          ayahs = displayAyahs,
          audioState = audioState,
          reciterCode = settings.selectedReciter,
          onToggleAudio = onToggleAudio,
          onSelectStartVerse = onSelectAudioStartVerse,
          onToggleRepeatSingleVerse = onToggleRepeatSingleVerse,
          onReplayAudio = onReplayAudio,
          onSeekAudio = onSeekAudio,
          onCycleSpeed = onCycleAudioSpeed
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          FilledTonalButton(
            onClick = onPreviousClicked,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("nav_previous_button"),
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = Color(0xFF142B24),
              contentColor = GoldLight
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Ayah", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (settings.verseJumpStep > 1) "Prev (-${settings.verseJumpStep})" else "Previous",
              fontSize = 12.sp,
              maxLines = 1
            )
          }

          Text(
            text = "Hifz • ${settings.versesCount} ${if (settings.versesCount == 1) "Ayah" else "Ayat"}",
            color = GoldLight.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
          )

          FilledTonalButton(
            onClick = onNextClicked,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("nav_next_button"),
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = Color(0xFF142B24),
              contentColor = GoldLight
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Text(
              text = if (settings.verseJumpStep > 1) "Next (+${settings.verseJumpStep})" else "Next",
              fontSize = 12.sp,
              maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Ayah", modifier = Modifier.size(16.dp))
          }
        }

        BottomActionButtons(
          selectedQuality = selectedQuality,
          onSelectQuality = { selectedQuality = it },
          onDoneClicked = onDoneClicked,
          onRepeatClicked = onRepeatClicked
        )
      }
    }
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
}
