package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.data.local.AyahEntity
import java.util.Locale

private val RECITER_OPTIONS = listOf(
  "Husary_128kbps" to "Al-Husary",
  "Husary_Muallim_128kbps" to "Mu'allim",
  "Alafasy_128kbps" to "Al-Afasy",
  "Abdul_Basit_Murattal_192kbps" to "Abdul Basit",
  "Minshawy_Murattal_128kbps" to "El-Minshawi"
)

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

private fun shortReciterName(code: String): String =
  RECITER_OPTIONS.firstOrNull { it.first == code }?.second ?: "Al-Husary"

/**
 * Minimal, flat single-row audio toolbar with responsive overflow into an expandable bottom sheet
 * for advanced controls, seek slider, offline status, and playback errors.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompactAudioToolbar(
  ayahs: List<AyahEntity>,
  audioState: AudioPlayerState,
  reciterCode: String,
  palette: MemorizePalette,
  onReciterChanged: (String) -> Unit,
  onSelectStartVerse: (Int) -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onToggleAudio: () -> Unit,
  onSpeedChanged: (Float) -> Unit,
  onBlockRepeatChanged: (Int) -> Unit,
  onToggleRepeatSingleVerse: () -> Unit,
  onPauseSecondsChanged: (Int) -> Unit,
  onReplayAudio: () -> Unit,
  onSeekAudio: (Long) -> Unit
) {
  var showAudioSheet by remember { mutableStateOf(false) }
  var reciterMenuExpanded by remember { mutableStateOf(false) }
  var fromMenuExpanded by remember { mutableStateOf(false) }
  var speedMenuExpanded by remember { mutableStateOf(false) }
  var repeatMenuExpanded by remember { mutableStateOf(false) }

  val safeStartIndex = if (ayahs.isEmpty()) 0 else audioState.selectedStartIndex.coerceIn(0, ayahs.lastIndex)
  val fromLabel = ayahs.getOrNull(safeStartIndex)?.let { "From: ${it.ayahNumberInSurah}" } ?: "From: 1"
  val repeatBadge = if (audioState.repeatSingleVerse) "1×" else "×${audioState.blockRepeatCount}"

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      color = palette.surface,
      border = BorderStroke(1.dp, palette.divider)
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 4.dp)
      ) {
        val isCompactWidth = maxWidth < 370.dp

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          if (!isCompactWidth) {
            // Reciter dropdown
            Box {
              Surface(
                onClick = { reciterMenuExpanded = true },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("audio_reciter_dropdown"),
                shape = RoundedCornerShape(10.dp),
                color = palette.controlBg,
                border = BorderStroke(1.dp, palette.divider)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(14.dp)
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = shortReciterName(reciterCode),
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                  )
                  Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select reciter",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                  )
                }
              }

              DropdownMenu(
                expanded = reciterMenuExpanded,
                onDismissRequest = { reciterMenuExpanded = false }
              ) {
                RECITER_OPTIONS.forEach { (id, label) ->
                  DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = if (id == reciterCode) {
                      { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = {
                      reciterMenuExpanded = false
                      onReciterChanged(id)
                    }
                  )
                }
              }
            }

            VerticalDivider(modifier = Modifier.height(20.dp), color = palette.divider)
          }

          // From dropdown
          Box {
            Surface(
              onClick = { fromMenuExpanded = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("audio_from_dropdown"),
              shape = RoundedCornerShape(10.dp),
              color = palette.controlBg,
              border = BorderStroke(1.dp, palette.divider)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = fromLabel,
                  color = palette.textPrimary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  softWrap = false
                )
                Icon(
                  imageVector = Icons.Default.KeyboardArrowDown,
                  contentDescription = "Start verse",
                  tint = palette.textSecondary,
                  modifier = Modifier.size(14.dp)
                )
              }
            }

            DropdownMenu(
              expanded = fromMenuExpanded,
              onDismissRequest = { fromMenuExpanded = false }
            ) {
              ayahs.forEachIndexed { idx, ayah ->
                DropdownMenuItem(
                  text = { Text("${ayah.surahNameEnglish} · ${ayah.ayahNumberInSurah}") },
                  trailingIcon = if (idx == safeStartIndex) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                  } else null,
                  onClick = {
                    fromMenuExpanded = false
                    onSelectStartVerse(idx)
                  }
                )
              }
            }
          }

          // Prev / Play-Pause / Next
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onSkipPrevious,
              enabled = ayahs.size > 1 && safeStartIndex > 0,
              modifier = Modifier.testTag("audio_prev_verse_button")
            ) {
              Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous verse audio",
                tint = if (ayahs.size > 1 && safeStartIndex > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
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
                  .background(palette.accent),
                contentAlignment = Alignment.Center
              ) {
                if (audioState.isLoading) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = palette.onAccent,
                    strokeWidth = 2.dp
                  )
                } else {
                  Icon(
                    imageVector = if (audioState.isPlaying || audioState.isPausingBetweenVerses) {
                      Icons.Default.Pause
                    } else {
                      Icons.Default.PlayArrow
                    },
                    contentDescription = if (audioState.isPlaying) "Pause recitation" else "Play recitation",
                    tint = palette.onAccent,
                    modifier = Modifier.size(22.dp)
                  )
                }
              }
            }

            IconButton(
              onClick = onSkipNext,
              enabled = ayahs.size > 1 && safeStartIndex < ayahs.lastIndex,
              modifier = Modifier.testTag("audio_next_verse_button")
            ) {
              Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next verse audio",
                tint = if (ayahs.size > 1 && safeStartIndex < ayahs.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
              )
            }
          }

          if (!isCompactWidth) {
            // Speed dropdown
            Box {
              Surface(
                onClick = { speedMenuExpanded = true },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("audio_speed_dropdown"),
                shape = RoundedCornerShape(10.dp),
                color = palette.controlBg,
                border = BorderStroke(1.dp, palette.divider)
              ) {
                Text(
                  text = formatSpeedLabel(audioState.playbackSpeed),
                  color = palette.textPrimary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                )
              }

              DropdownMenu(
                expanded = speedMenuExpanded,
                onDismissRequest = { speedMenuExpanded = false }
              ) {
                SPEED_OPTIONS.forEach { speed ->
                  DropdownMenuItem(
                    text = { Text(formatSpeedLabel(speed)) },
                    trailingIcon = if (kotlin.math.abs(audioState.playbackSpeed - speed) < 0.01f) {
                      { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = {
                      speedMenuExpanded = false
                      onSpeedChanged(speed)
                    }
                  )
                }
              }
            }
          }

          // Repeat dropdown (opens quick menu + link to full bottom sheet)
          Box {
            Surface(
              onClick = { repeatMenuExpanded = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("audio_repeat_dropdown"),
              shape = RoundedCornerShape(10.dp),
              color = if (audioState.repeatSingleVerse || audioState.blockRepeatCount > 1) {
                palette.accentSubtle
              } else {
                palette.controlBg
              },
              border = BorderStroke(
                1.dp,
                if (audioState.repeatSingleVerse || audioState.blockRepeatCount > 1) {
                  palette.accent.copy(alpha = 0.65f)
                } else {
                  palette.divider
                }
              )
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = if (audioState.repeatSingleVerse) Icons.Default.RepeatOne else Icons.Default.Repeat,
                  contentDescription = "Audio repeat options",
                  tint = if (audioState.repeatSingleVerse || audioState.blockRepeatCount > 1) palette.accent else palette.textPrimary,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = repeatBadge,
                  color = if (audioState.repeatSingleVerse || audioState.blockRepeatCount > 1) palette.accent else palette.textPrimary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }

            DropdownMenu(
              expanded = repeatMenuExpanded,
              onDismissRequest = { repeatMenuExpanded = false }
            ) {
              DropdownMenuItem(
                text = { Text(if (audioState.repeatSingleVerse) "Mode: Single Verse (Tap for Passage)" else "Mode: Passage (Tap for Single Verse)") },
                leadingIcon = {
                  Icon(if (audioState.repeatSingleVerse) Icons.Default.RepeatOne else Icons.Default.Repeat, contentDescription = null)
                },
                onClick = {
                  repeatMenuExpanded = false
                  onToggleRepeatSingleVerse()
                }
              )
              HorizontalDivider()
              listOf(1, 2, 3, 5, 10).forEach { count ->
                DropdownMenuItem(
                  text = { Text("Repeat audio ×$count") },
                  trailingIcon = if (!audioState.repeatSingleVerse && audioState.blockRepeatCount == count) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                  } else null,
                  onClick = {
                    repeatMenuExpanded = false
                    onBlockRepeatChanged(count)
                  }
                )
              }
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text("Audio Options & Progress…") },
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                onClick = {
                  repeatMenuExpanded = false
                  showAudioSheet = true
                }
              )
            }
          }

          if (isCompactWidth) {
            IconButton(
              onClick = { showAudioSheet = true },
              modifier = Modifier.testTag("audio_more_options_button")
            ) {
              Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "More audio options",
                tint = palette.textPrimary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }
    }

    // Subtle inline status line ONLY when actively pausing, loading, or reporting an error
    AnimatedVisibility(visible = audioState.isPausingBetweenVerses || audioState.errorMessage != null) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = when {
            audioState.errorMessage != null -> audioState.errorMessage
            audioState.isPausingBetweenVerses -> "Pause (${audioState.pauseBetweenVersesSeconds}s) before next recitation…"
            else -> ""
          },
          color = if (audioState.errorMessage != null) MaterialTheme.colorScheme.error else palette.accent,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        if (audioState.errorMessage != null) {
          TextButton(onClick = onReplayAudio) {
            Text("Retry", fontSize = 11.sp)
          }
        }
      }
    }
  }

  if (showAudioSheet) {
    AudioOptionsBottomSheet(
      ayahs = ayahs,
      audioState = audioState,
      reciterCode = reciterCode,
      onReciterChanged = onReciterChanged,
      onSelectStartVerse = onSelectStartVerse,
      onSpeedChanged = onSpeedChanged,
      onBlockRepeatChanged = onBlockRepeatChanged,
      onToggleRepeatSingleVerse = onToggleRepeatSingleVerse,
      onPauseSecondsChanged = onPauseSecondsChanged,
      onReplayAudio = onReplayAudio,
      onSeekAudio = onSeekAudio,
      onDismiss = { showAudioSheet = false }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AudioOptionsBottomSheet(
  ayahs: List<AyahEntity>,
  audioState: AudioPlayerState,
  reciterCode: String,
  onReciterChanged: (String) -> Unit,
  onSelectStartVerse: (Int) -> Unit,
  onSpeedChanged: (Float) -> Unit,
  onBlockRepeatChanged: (Int) -> Unit,
  onToggleRepeatSingleVerse: () -> Unit,
  onPauseSecondsChanged: (Int) -> Unit,
  onReplayAudio: () -> Unit,
  onSeekAudio: (Long) -> Unit,
  onDismiss: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Audio Options", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = if (audioState.isOfflineCached) Icons.Default.CloudDone else Icons.Default.CloudQueue,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (audioState.isOfflineCached) "Offline cached" else "Streaming",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      if (audioState.durationMs > 0) {
        Column {
          Slider(
            value = audioState.currentPositionMs.toFloat().coerceIn(0f, audioState.durationMs.toFloat()),
            onValueChange = { onSeekAudio(it.toLong()) },
            valueRange = 0f..audioState.durationMs.toFloat(),
            modifier = Modifier.fillMaxWidth().testTag("audio_seek_slider")
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(formatAudioTime(audioState.currentPositionMs), fontSize = 11.sp)
            TextButton(onClick = onReplayAudio) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Replay", fontSize = 12.sp)
            }
            Text(formatAudioTime(audioState.durationMs), fontSize = 11.sp)
          }
        }
      }

      Text("Reciter", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RECITER_OPTIONS.forEach { (id, label) ->
          OptionChip(
            label = label,
            selected = reciterCode == id,
            onClick = { onReciterChanged(id) }
          )
        }
      }

      Text("Playback Speed", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SPEED_OPTIONS.forEach { spd ->
          OptionChip(
            label = formatSpeedLabel(spd),
            selected = kotlin.math.abs(audioState.playbackSpeed - spd) < 0.01f,
            onClick = { onSpeedChanged(spd) }
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Repeat Single Verse", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          Text("Otherwise loops the displayed passage", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = audioState.repeatSingleVerse, onCheckedChange = { onToggleRepeatSingleVerse() })
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Audio Repeat Count", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        CompactStepper(
          valueText = "×${audioState.blockRepeatCount}",
          onDecrement = { onBlockRepeatChanged((audioState.blockRepeatCount - 1).coerceAtLeast(1)) },
          onIncrement = { onBlockRepeatChanged((audioState.blockRepeatCount + 1).coerceAtMost(10)) },
          decrementEnabled = audioState.blockRepeatCount > 1,
          incrementEnabled = audioState.blockRepeatCount < 10
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Pause Between Recitations", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        CompactStepper(
          valueText = "${audioState.pauseBetweenVersesSeconds}s",
          onDecrement = { onPauseSecondsChanged((audioState.pauseBetweenVersesSeconds - 1).coerceAtLeast(0)) },
          onIncrement = { onPauseSecondsChanged((audioState.pauseBetweenVersesSeconds + 1).coerceAtMost(10)) },
          decrementEnabled = audioState.pauseBetweenVersesSeconds > 0,
          incrementEnabled = audioState.pauseBetweenVersesSeconds < 10
        )
      }

      if (ayahs.size > 1) {
        Text("Start From Verse", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ayahs.forEachIndexed { idx, item ->
            OptionChip(
              label = "v${item.ayahNumberInSurah}",
              selected = idx == audioState.selectedStartIndex.coerceIn(0, ayahs.lastIndex),
              onClick = { onSelectStartVerse(idx) }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

private fun formatAudioTime(millis: Long): String {
  val totalSec = millis / 1000
  val min = totalSec / 60
  val sec = totalSec % 60
  return String.format(Locale.US, "%02d:%02d", min, sec)
}
