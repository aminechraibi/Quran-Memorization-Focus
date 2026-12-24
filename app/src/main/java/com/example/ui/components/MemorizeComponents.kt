package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.AyahEntity
import com.example.memorization.ReviewQuality
import com.example.memorization.SimilarVerseFinder
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.RepeatAmber
import com.example.ui.theme.SuccessGreen
import java.util.Locale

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
fun TopUnlockBar(
  ayah: AyahEntity?,
  isTestMode: Boolean,
  fontSize: Int,
  isBookmarked: Boolean,
  onFontSizeChanged: (Int) -> Unit,
  onToggleBookmark: () -> Unit,
  onOpenSnoozeSkip: () -> Unit,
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
          .size(32.dp)
          .clip(CircleShape)
          .background(GoldPrimary.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = ayah?.surahNameArabic?.take(2) ?: "قر",
          color = GoldLight,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isTestMode) "Test Unlock Mode" else "Unlock Memorization",
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = ayah?.let { "${it.surahNameEnglish} : ${it.ayahNumberInSurah}" } ?: "Loading...",
          color = GoldLight,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onToggleBookmark,
        modifier = Modifier.testTag("bookmark_ayah_button")
      ) {
        Icon(
          imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
          contentDescription = if (isBookmarked) "Remove difficult verse bookmark" else "Bookmark as difficult verse",
          tint = if (isBookmarked) GoldLight else Color.White.copy(alpha = 0.8f),
          modifier = Modifier.size(20.dp)
        )
      }

      IconButton(
        onClick = onOpenSnoozeSkip,
        modifier = Modifier.testTag("snooze_skip_button")
      ) {
        Icon(
          imageVector = Icons.Default.Snooze,
          contentDescription = "Snooze or skip session",
          tint = Color.White.copy(alpha = 0.85f),
          modifier = Modifier.size(20.dp)
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(Color.White.copy(alpha = 0.1f))
          .border(0.8.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onFontSizeChanged((fontSize - 2).coerceAtLeast(10)) }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("decrease_font_size_button"),
          contentAlignment = Alignment.Center
        ) {
          Text("A-", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text(
          text = "$fontSize",
          color = Color.White,
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium
        )
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onFontSizeChanged((fontSize + 2).coerceAtMost(48)) }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("increase_font_size_button"),
          contentAlignment = Alignment.Center
        ) {
          Text("A+", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
      }

      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("close_unlock_screen_button")
      ) {
        Box(
          modifier = Modifier
            .size(32.dp)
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
fun RepetitionStepperBadge(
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
    val canDecrement = currentCount > 0
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clickable(enabled = canDecrement, onClick = onDecrement)
        .padding(4.dp)
        .testTag("decrement_repetition_button"),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.Remove,
        contentDescription = "Decrease repetition",
        tint = if (canDecrement) Color.White else Color.White.copy(alpha = 0.35f),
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
fun AudioPlayerSection(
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
            text = reciterDisplayName(reciterCode),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          val selectedAyahLabel = ayahs.getOrNull(audioState.selectedStartIndex)
            ?.let { "Ayah ${it.ayahNumberInSurah}" } ?: ""
          val modeLabel = buildString {
            append(if (audioState.repeatSingleVerse) "Repeat 1" else "To end")
            if (audioState.blockRepeatCount > 1) {
              append(" • Loop ${audioState.currentBlockIteration}/${audioState.blockRepeatCount}")
            }
            if (audioState.pauseBetweenVersesSeconds > 0) {
              append(" • ${audioState.pauseBetweenVersesSeconds}s pause")
            }
          }
          Text(
            text = when {
              audioState.isPausingBetweenVerses -> "Recitation pause (${audioState.pauseBetweenVersesSeconds}s)..."
              audioState.isPlaying -> "Playing Ayah ${audioState.activeAyah} • $modeLabel"
              selectedAyahLabel.isNotEmpty() && ayahs.size > 1 -> "Start: $selectedAyahLabel • $modeLabel"
              else -> modeLabel
            },
            color = if (audioState.isPausingBetweenVerses) GoldLight else Color.White.copy(alpha = 0.65f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            onClick = onCycleSpeed,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("audio_speed_chip"),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF1E4637),
            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
          ) {
            Text(
              text = formatSpeedLabel(audioState.playbackSpeed),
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
                  imageVector = if (audioState.isPlaying || audioState.isPausingBetweenVerses) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                  tint = Color(0xFF281800),
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
      }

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
              text = formatAudioTime(audioState.currentPositionMs),
              color = Color.White.copy(alpha = 0.6f),
              fontSize = 10.sp
            )
            Text(
              text = formatAudioTime(audioState.durationMs),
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
fun BottomActionButtons(
  selectedQuality: ReviewQuality,
  onSelectQuality: (ReviewQuality) -> Unit,
  onDoneClicked: (ReviewQuality) -> Unit,
  onRepeatClicked: () -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    // Compact SM-2 recall quality selector row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      ReviewQuality.entries.forEach { quality ->
        val isSelected = selectedQuality == quality
        val accent = when (quality) {
          ReviewQuality.AGAIN -> Color(0xFFE57373)
          ReviewQuality.HARD -> Color(0xFFFFB74D)
          ReviewQuality.GOOD -> Color(0xFF66BB6A)
          ReviewQuality.EASY -> GoldLight
        }
        Surface(
          onClick = { onSelectQuality(quality) },
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("quality_chip_${quality.name.lowercase()}"),
          shape = RoundedCornerShape(10.dp),
          color = if (isSelected) accent.copy(alpha = 0.24f) else Color(0xFF102820),
          border = BorderStroke(
            1.dp,
            if (isSelected) accent else Color.White.copy(alpha = 0.14f)
          )
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
          ) {
            Text(
              text = quality.label,
              color = if (isSelected) accent else Color.White.copy(alpha = 0.72f),
              fontSize = 11.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }
    }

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
        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Repeat", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
      }

      Button(
        onClick = { onDoneClicked(selectedQuality) },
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
        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Done (${selectedQuality.label})", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
      }
    }
  }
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
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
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
    title = {
      Text(
        text = "Connection & Similar Verses",
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // 1. Verse Connection Exercise
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Verse Connection", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        if (nextVerseHint != null) {
          Text(
            text = "Try recalling the opening of ${nextVerseHint.surahNameEnglish} : ${nextVerseHint.ayahNumberInSurah}",
            fontSize = 12.sp
          )
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF102820)
          ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
              Text(
                text = when {
                  revealFullNext -> nextVerseHint.textArabic
                  revealNextVerse -> "$nextOpeningWords ..."
                  else -> "• • •"
                },
                color = GoldLight,
                fontFamily = FontFamily.Serif,
                fontSize = 19.sp,
                lineHeight = 32.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { revealNextVerse = true },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
              Text("First 3 Words", fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                revealNextVerse = true
                revealFullNext = true
              },
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
              Text("Reveal Verse", fontSize = 11.sp, maxLines = 1)
            }
          }
        } else {
          Text(
            text = "Download the next Surah for offline verse-connection exercises.",
            fontSize = 12.sp
          )
        }

        HorizontalDivider()

        // 2. Similar Verses Comparison (Mutashabihat)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Similar Verses (Local Quran)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        if (similarVerses.isEmpty()) {
          Text(
            text = "No closely matching verses found in your downloaded Surahs yet. Download more Surahs in Settings for broader comparison.",
            fontSize = 12.sp
          )
        } else {
          similarVerses.forEach { match ->
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = Color(0xFF132D24))
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    text = "${match.ayah.surahNameEnglish} : ${match.ayah.ayahNumberInSurah}",
                    color = GoldLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = "${(match.similarityScore * 100).toInt()}% match",
                    color = Color(0xFFA7E3C9),
                    fontSize = 10.sp
                  )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                  Text(
                    text = match.ayah.textArabic,
                    color = Color(0xFFFFF7E6),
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

private fun formatAudioTime(millis: Long): String {
  val totalSec = millis / 1000
  val min = totalSec / 60
  val sec = totalSec % 60
  return String.format(Locale.US, "%02d:%02d", min, sec)
}
