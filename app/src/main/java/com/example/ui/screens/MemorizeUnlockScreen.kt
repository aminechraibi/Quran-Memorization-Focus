package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.AyahEntity
import com.example.data.local.UserSettingsEntity
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.RepeatAmber
import com.example.ui.theme.SuccessGreen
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
  "مـ",
  "م",
  "لا",
  "ج",
  "صلى",
  "قلى",
  "س"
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
 * Selects a random subset of memorizable words (~40% per ayah) to hide for fill-in-the-blank practice.
 * Never selects Quranic pause marks (Waqf signs) and always leaves at least one anchor word visible
 * per ayah with 2+ memorizable words.
 */
internal fun pickRandomOccludedWords(
  ayahs: List<AyahEntity>,
  hideFraction: Float = 0.4f,
  random: Random = Random.Default
): Set<String> {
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
    if (eligibleIndices.isEmpty()) return@forEach
    val maxHide = (eligibleIndices.size - 1).coerceAtLeast(1)
    val countToHide = (eligibleIndices.size * hideFraction).roundToInt().coerceIn(1, maxHide)
    val pickedIndices = eligibleIndices.shuffled(random).take(countToHide)
    pickedIndices.forEach { idx ->
      hidden.add("${ayah.id}_$idx")
    }
  }
  return hidden
}

/**
 * Islamic circular medallion with the Ayah number centered inside.
 */
@Composable
fun AyahNumberCircle(
  number: Int,
  modifier: Modifier = Modifier,
  size: Dp = 36.dp
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(Color(0xFF14382B))
      .border(1.6.dp, GoldPrimary, CircleShape),
    contentAlignment = Alignment.Center
  ) {
    Box(
      modifier = Modifier
        .size((size.value * 0.78f).dp)
        .border(0.9.dp, GoldLight.copy(alpha = 0.7f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
          text = "$number",
          color = GoldLight,
          fontSize = (size.value * 0.40f).sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center
        )
      }
    }
  }
}

@Composable
fun MemorizeUnlockScreen(
  ayah: AyahEntity?,
  ayahs: List<AyahEntity> = emptyList(),
  settings: UserSettingsEntity,
  audioState: AudioPlayerState,
  isTestMode: Boolean = false,
  onFontSizeChanged: (Int) -> Unit = {},
  onCycleAudioSpeed: () -> Unit = {},
  onIncrementRepetition: () -> Unit = {},
  onDecrementRepetition: () -> Unit = {},
  onDoneClicked: () -> Unit,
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

  // Fill-in-the-blank / occlusion state
  var isOcclusionActive by remember { mutableStateOf(false) }
  var hiddenWordKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

  LaunchedEffect(displayIdsKey) {
    isOcclusionActive = false
    hiddenWordKeys = emptySet()
    if (displayAyahs.isNotEmpty() && audioState.selectedStartIndex !in displayAyahs.indices) {
      onSelectAudioStartVerse(0)
    }
  }

  val toggleOcclusion = {
    if (isOcclusionActive) {
      isOcclusionActive = false
      hiddenWordKeys = emptySet()
    } else {
      hiddenWordKeys = pickRandomOccludedWords(displayAyahs)
      isOcclusionActive = hiddenWordKeys.isNotEmpty()
    }
  }

  val revealWord: (String) -> Unit = { key ->
    val updated = hiddenWordKeys - key
    hiddenWordKeys = updated
    if (updated.isEmpty()) {
      isOcclusionActive = false
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        brush = Brush.verticalGradient(
          colors = listOf(
            Color(0xFF071B14),
            Color(0xFF0D281E),
            Color(0xFF081611)
          )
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
      // 1. FIXED TOP SECTION
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        TopUnlockBar(
          ayah = primaryAyah,
          isTestMode = isTestMode,
          fontSize = settings.arabicFontSizeSp,
          onFontSizeChanged = onFontSizeChanged,
          onClose = onDismiss
        )

        Spacer(modifier = Modifier.height(6.dp))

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

          Spacer(modifier = Modifier.height(6.dp))

          // Fill-in-the-blank / Occlusion Toggle Bar
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              onClick = toggleOcclusion,
              modifier = Modifier.testTag("occlusion_toggle_button"),
              shape = RoundedCornerShape(12.dp),
              color = if (isOcclusionActive) GoldPrimary.copy(alpha = 0.22f) else Color(0xFF142B24),
              border = BorderStroke(
                1.dp,
                if (isOcclusionActive) GoldLight else GoldPrimary.copy(alpha = 0.35f)
              )
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (isOcclusionActive) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = if (isOcclusionActive) "Show all words" else "Hide random words",
                  tint = if (isOcclusionActive) GoldLight else Color(0xFFD4E6DF),
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isOcclusionActive) {
                    "Show All (${hiddenWordKeys.size} hidden)"
                  } else {
                    "Hide Random Words"
                  },
                  color = if (isOcclusionActive) GoldLight else Color(0xFFD4E6DF),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1
                )
              }
            }

            if (isOcclusionActive) {
              Text(
                text = "Tap a blank to reveal",
                color = GoldLight.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1
              )
            } else if (first.surahNumber != 9 && first.ayahNumberInSurah != 1) {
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
      }

      // 2. MIDDLE SECTION: Scrollable Arabic text with optional random word occlusion
      if (displayAyahs.isNotEmpty()) {
        Card(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ayah_arabic_card"),
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(
            containerColor = Color(0xFF102820).copy(alpha = 0.95f)
          ),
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

            val (annotatedString, inlineContentMap) = remember(
              displayAyahs,
              isOcclusionActive,
              hiddenWordKeys,
              settings.arabicFontSizeSp,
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
                    val (baseWord, trailingWaqf) = if (isWaqfOnly) {
                      "" to word
                    } else {
                      splitTrailingWaqf(word)
                    }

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
                        withStyle(SpanStyle(color = GoldLight)) {
                          append(trailingWaqf)
                        }
                      }
                    } else if (isWaqfOnly) {
                      withStyle(SpanStyle(color = GoldLight)) {
                        append(word)
                      }
                    } else if (trailingWaqf.isNotEmpty()) {
                      append(baseWord)
                      withStyle(SpanStyle(color = GoldLight)) {
                        append(trailingWaqf)
                      }
                    } else {
                      append(word)
                    }

                    if (wordIdx < words.lastIndex) {
                      append(" ")
                    }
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

                  if (ayahIdx < displayAyahs.size - 1) {
                    append(" \u200F")
                  }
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
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(color = GoldPrimary)
        }
      }

      // 3. FIXED BOTTOM SECTION: Audio Player + Navigation + Repeat/Done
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
          onDoneClicked = onDoneClicked,
          onRepeatClicked = onRepeatClicked
        )
      }
    }
  }
}

@Composable
private fun TopUnlockBar(
  ayah: AyahEntity?,
  isTestMode: Boolean,
  fontSize: Int,
  onFontSizeChanged: (Int) -> Unit,
  onClose: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(GoldPrimary.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = ayah?.surahNameArabic?.take(2) ?: "قر",
          color = GoldLight,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
          text = if (isTestMode) "Test Unlock Mode" else "Unlock Memorization",
          color = Color.White,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = ayah?.let { "${it.surahNameEnglish} : Ayah ${it.ayahNumberInSurah}" } ?: "Loading...",
          color = GoldLight,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(Color.White.copy(alpha = 0.1f))
          .border(0.8.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
          .padding(horizontal = 2.dp)
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onFontSizeChanged((fontSize - 2).coerceAtLeast(10)) }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("decrease_font_size_button"),
          contentAlignment = Alignment.Center
        ) {
          Text("A-", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Text(
          text = "${fontSize}sp",
          color = Color.White,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(horizontal = 2.dp)
        )

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onFontSizeChanged((fontSize + 2).coerceAtMost(48)) }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("increase_font_size_button"),
          contentAlignment = Alignment.Center
        ) {
          Text("A+", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }

      Spacer(modifier = Modifier.width(4.dp))

      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("close_unlock_screen_button")
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Close",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun RepetitionStepperBadge(
  currentCount: Int,
  goal: Int,
  onIncrement: () -> Unit,
  onDecrement: () -> Unit
) {
  val isGoalReached = currentCount >= goal

  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(14.dp))
      .background(if (isGoalReached) SuccessGreen.copy(alpha = 0.2f) else RepeatAmber.copy(alpha = 0.2f))
      .border(
        1.dp,
        if (isGoalReached) SuccessGreen else RepeatAmber.copy(alpha = 0.6f),
        RoundedCornerShape(14.dp)
      )
      .padding(horizontal = 6.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = if (isGoalReached) Icons.Default.CheckCircle else Icons.Default.Repeat,
      contentDescription = null,
      tint = if (isGoalReached) Color(0xFF66BB6A) else Color(0xFFFFB74D),
      modifier = Modifier.size(13.dp)
    )

    Spacer(modifier = Modifier.width(2.dp))

    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clickable(onClick = onDecrement)
        .padding(4.dp),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.Remove,
        contentDescription = "Decrease repetition",
        tint = Color.White,
        modifier = Modifier.size(14.dp)
      )
    }

    Text(
      text = "$currentCount/$goal",
      color = if (isGoalReached) Color(0xFFC8E6C9) else Color(0xFFFFE0B2),
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1
    )

    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clickable(onClick = onIncrement)
        .padding(4.dp),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.Add,
        contentDescription = "Increase repetition",
        tint = Color.White,
        modifier = Modifier.size(14.dp)
      )
    }
  }
}

private fun reciterDisplayName(code: String): String = when {
  code.startsWith("Husary_Muallim") -> "Al-Hussary (Mu'allim)"
  code.startsWith("Husary") -> "Al-Hussary"
  code.startsWith("Alafasy") -> "Al-Afasy"
  code.startsWith("Abdul_Basit") -> "Abdul Basit"
  code.startsWith("Minshawy") -> "El-Minshawi"
  else -> "Al-Hussary"
}

@Composable
private fun AudioPlayerSection(
  ayahs: List<AyahEntity>,
  audioState: AudioPlayerState,
  reciterCode: String,
  onToggleAudio: () -> Unit,
  onSelectStartVerse: (Int) -> Unit,
  onToggleRepeatSingleVerse: () -> Unit,
  onReplayAudio: () -> Unit,
  onSeekAudio: (Long) -> Unit,
  onCycleSpeed: () -> Unit
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F261E)),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Recitation (${reciterDisplayName(reciterCode)})",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          val selectedAyahLabel = ayahs.getOrNull(audioState.selectedStartIndex)
            ?.let { "Ayah ${it.ayahNumberInSurah}" } ?: ""
          val modeLabel = if (audioState.repeatSingleVerse) "Repeat 1" else "Play to end"
          Text(
            text = if (audioState.isPlaying) {
              "Playing Ayah ${audioState.activeAyah} • $modeLabel"
            } else if (selectedAyahLabel.isNotEmpty() && ayahs.size > 1) {
              "Start: $selectedAyahLabel • $modeLabel"
            } else {
              modeLabel
            },
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          // Playback Speed Chip
          Surface(
            onClick = onCycleSpeed,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("audio_speed_chip"),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF1E4637),
            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
          ) {
            val speedLabel = when (audioState.playbackSpeed) {
              1.0f -> "1x"
              1.25f -> "1.25x"
              1.5f -> "1.5x"
              2.0f -> "2x"
              3.0f -> "3x"
              else -> "${audioState.playbackSpeed}x"
            }
            Text(
              text = speedLabel,
              color = GoldLight,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
          }

          IconButton(
            onClick = onReplayAudio,
            modifier = Modifier.testTag("audio_replay_button")
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = "Replay Audio",
              tint = GoldLight,
              modifier = Modifier.size(18.dp)
            )
          }

          IconButton(
            onClick = onToggleAudio,
            modifier = Modifier.testTag("audio_play_pause_button")
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(GoldPrimary),
              contentAlignment = Alignment.Center
            ) {
              if (audioState.isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = Color(0xFF281800),
                  strokeWidth = 2.dp
                )
              } else {
                Icon(
                  imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                  tint = Color(0xFF281800),
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
      }

      // Verse start selector + Repeat-1 vs Continue-to-end toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (ayahs.size > 1) {
          Row(
            modifier = Modifier
              .weight(1f)
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "From:",
              color = Color.White.copy(alpha = 0.65f),
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1
            )
            val sameSurah = ayahs.all { it.surahNumber == ayahs.first().surahNumber }
            ayahs.forEachIndexed { idx, item ->
              val isSelected = idx == audioState.selectedStartIndex.coerceIn(0, ayahs.lastIndex)
              val label = if (sameSurah) "v${item.ayahNumberInSurah}" else "${item.surahNumber}:${item.ayahNumberInSurah}"
              Surface(
                onClick = { onSelectStartVerse(idx) },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("audio_verse_chip_$idx"),
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) GoldPrimary else Color(0xFF17352B),
                border = BorderStroke(
                  1.dp,
                  if (isSelected) GoldLight else Color.White.copy(alpha = 0.16f)
                )
              ) {
                Text(
                  text = label,
                  color = if (isSelected) Color(0xFF281800) else Color(0xFFD4E6DF),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
        }

        // Mode toggle: Repeat selected verse vs Continue until end
        Surface(
          onClick = onToggleRepeatSingleVerse,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("audio_repeat_mode_button"),
          shape = RoundedCornerShape(10.dp),
          color = if (audioState.repeatSingleVerse) RepeatAmber.copy(alpha = 0.28f) else Color(0xFF17352B),
          border = BorderStroke(
            1.dp,
            if (audioState.repeatSingleVerse) Color(0xFFFFB74D) else EmeraldPrimary
          )
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = if (audioState.repeatSingleVerse) Icons.Default.RepeatOne else Icons.AutoMirrored.Filled.PlaylistPlay,
              contentDescription = if (audioState.repeatSingleVerse) "Repeat this verse" else "Continue until end",
              tint = if (audioState.repeatSingleVerse) Color(0xFFFFB74D) else Color(0xFFA7E3C9),
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (audioState.repeatSingleVerse) "Repeat 1" else "To End",
              color = if (audioState.repeatSingleVerse) Color(0xFFFFE0B2) else Color(0xFFD4F3E7),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }

      if (audioState.durationMs > 0) {
        Column {
          Slider(
            value = audioState.currentPositionMs.toFloat().coerceIn(0f, audioState.durationMs.toFloat()),
            onValueChange = { onSeekAudio(it.toLong()) },
            valueRange = 0f..audioState.durationMs.toFloat(),
            colors = SliderDefaults.colors(
              thumbColor = GoldLight,
              activeTrackColor = GoldPrimary,
              inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(26.dp)
              .testTag("audio_seek_slider")
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = formatTime(audioState.currentPositionMs),
              color = Color.White.copy(alpha = 0.6f),
              fontSize = 10.sp
            )
            Text(
              text = formatTime(audioState.durationMs),
              color = Color.White.copy(alpha = 0.6f),
              fontSize = 10.sp
            )
          }
        }
      }

      AnimatedVisibility(visible = audioState.errorMessage != null) {
        Text(
          text = audioState.errorMessage ?: "",
          color = Color(0xFFFF8A80),
          fontSize = 10.sp
        )
      }
    }
  }
}

@Composable
private fun BottomActionButtons(
  onDoneClicked: () -> Unit,
  onRepeatClicked: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Button(
      onClick = onRepeatClicked,
      modifier = Modifier
        .weight(1f)
        .height(48.dp)
        .testTag("repeat_ayah_button"),
      shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = Color(0xFF332008),
        contentColor = Color(0xFFFFB74D)
      ),
      border = BorderStroke(1.5.dp, Color(0xFFE65100))
    ) {
      Icon(
        imageVector = Icons.Default.Repeat,
        contentDescription = null,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Repeat",
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        maxLines = 1
      )
    }

    Button(
      onClick = onDoneClicked,
      modifier = Modifier
        .weight(1f)
        .height(48.dp)
        .testTag("done_ayah_button"),
      shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = EmeraldPrimary,
        contentColor = Color.White
      )
    ) {
      Icon(
        imageVector = Icons.Default.CheckCircle,
        contentDescription = null,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Done",
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        maxLines = 1
      )
    }
  }
}

private fun formatTime(millis: Long): String {
  val totalSec = millis / 1000
  val min = totalSec / 60
  val sec = totalSec % 60
  return String.format("%02d:%02d", min, sec)
}
