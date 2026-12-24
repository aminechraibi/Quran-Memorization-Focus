package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserSettingsEntity
import com.example.data.repository.OfflineDownloadProgress
import com.example.memorization.QuietHoursEvaluator

@Composable
fun QuietHoursAndSessionCard(
  settings: UserSettingsEntity,
  onQuietHoursEnabledChanged: (Boolean) -> Unit,
  onQuietHoursWindowChanged: (startMinutes: Int, endMinutes: Int) -> Unit,
  onSnoozeClicked: (Int) -> Unit,
  onSkipNextClicked: () -> Unit
) {
  val now = System.currentTimeMillis()
  val isSnoozed = settings.snoozeUntilTimestamp > now

  SettingsSectionHeader(title = "Quiet Hours & Session Controls", icon = Icons.Default.Nightlight)
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Quiet Hours",
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Suppress unlock reminders during sleep or meetings",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
          checked = settings.quietHoursEnabled,
          onCheckedChange = onQuietHoursEnabledChanged,
          modifier = Modifier.testTag("quiet_hours_switch"),
          colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary
          )
        )
      }

      if (settings.quietHoursEnabled) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Start Time", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
          CompactStepper(
            valueText = QuietHoursEvaluator.formatMinutesOfDay(settings.quietHoursStartMinutes),
            onDecrement = {
              val next = (settings.quietHoursStartMinutes - 30 + 1440) % 1440
              onQuietHoursWindowChanged(next, settings.quietHoursEndMinutes)
            },
            onIncrement = {
              val next = (settings.quietHoursStartMinutes + 30) % 1440
              onQuietHoursWindowChanged(next, settings.quietHoursEndMinutes)
            },
            decrementDescription = "Earlier quiet hours start",
            incrementDescription = "Later quiet hours start"
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("End Time", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
          CompactStepper(
            valueText = QuietHoursEvaluator.formatMinutesOfDay(settings.quietHoursEndMinutes),
            onDecrement = {
              val next = (settings.quietHoursEndMinutes - 30 + 1440) % 1440
              onQuietHoursWindowChanged(settings.quietHoursStartMinutes, next)
            },
            onIncrement = {
              val next = (settings.quietHoursEndMinutes + 30) % 1440
              onQuietHoursWindowChanged(settings.quietHoursStartMinutes, next)
            },
            decrementDescription = "Earlier quiet hours end",
            incrementDescription = "Later quiet hours end"
          )
        }
      }

      HorizontalDivider()

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = { if (isSnoozed) onSnoozeClicked(0) else onSnoozeClicked(30) },
          modifier = Modifier.weight(1f).testTag("settings_snooze_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isSnoozed) "Clear Snooze" else "Snooze 30m", fontSize = 12.sp, maxLines = 1)
        }
        OutlinedButton(
          onClick = onSkipNextClicked,
          modifier = Modifier.weight(1f).testTag("settings_skip_next_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Text(
            text = if (settings.skipNextUnlock) "Skip Armed" else "Skip Next",
            fontSize = 12.sp,
            maxLines = 1
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyPlanAndRecallCard(
  settings: UserSettingsEntity,
  onDailyTargetsChanged: (newTarget: Int, reviewTarget: Int) -> Unit,
  onWordHidePercentChanged: (Int) -> Unit
) {
  SettingsSectionHeader(title = "Daily Plan & Active Recall", icon = Icons.Default.EventRepeat)
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Daily New Verses", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          Text("New ayahs to memorize each day", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CompactStepper(
          valueText = "${settings.dailyNewTarget}",
          onDecrement = { onDailyTargetsChanged((settings.dailyNewTarget - 1).coerceAtLeast(1), settings.dailyReviewTarget) },
          onIncrement = { onDailyTargetsChanged((settings.dailyNewTarget + 1).coerceAtMost(50), settings.dailyReviewTarget) },
          decrementEnabled = settings.dailyNewTarget > 1,
          incrementEnabled = settings.dailyNewTarget < 50
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Daily Revision Target", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          Text("Due spaced-repetition verses per day", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CompactStepper(
          valueText = "${settings.dailyReviewTarget}",
          onDecrement = { onDailyTargetsChanged(settings.dailyNewTarget, (settings.dailyReviewTarget - 1).coerceAtLeast(1)) },
          onIncrement = { onDailyTargetsChanged(settings.dailyNewTarget, (settings.dailyReviewTarget + 1).coerceAtMost(100)) },
          decrementEnabled = settings.dailyReviewTarget > 1,
          incrementEnabled = settings.dailyReviewTarget < 100
        )
      }

      HorizontalDivider()

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Default Word-Hiding Percentage", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
      }
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        listOf(20, 40, 60, 80, 100).forEach { pct ->
          OptionChip(
            label = "$pct%",
            selected = settings.wordHidePercent == pct,
            onClick = { onWordHidePercentChanged(pct) },
            modifier = Modifier.testTag("default_hide_pct_$pct")
          )
        }
      }
    }
  }
}

@Composable
fun AudioRepetitionControls(
  settings: UserSettingsEntity,
  onRecitationPauseChanged: (Int) -> Unit,
  onBlockRepeatChanged: (Int) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Recitation Pause Between Verses", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Silent gap after each ayah to recite from memory", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      CompactStepper(
        valueText = "${settings.recitationPauseSeconds}s",
        onDecrement = { onRecitationPauseChanged((settings.recitationPauseSeconds - 1).coerceAtLeast(0)) },
        onIncrement = { onRecitationPauseChanged((settings.recitationPauseSeconds + 1).coerceAtMost(10)) },
        decrementEnabled = settings.recitationPauseSeconds > 0,
        incrementEnabled = settings.recitationPauseSeconds < 10
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Verse Block Repeat Count", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Repeats the active block automatically (1–10x)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      CompactStepper(
        valueText = "${settings.blockRepeatCount}x",
        onDecrement = { onBlockRepeatChanged((settings.blockRepeatCount - 1).coerceAtLeast(1)) },
        onIncrement = { onBlockRepeatChanged((settings.blockRepeatCount + 1).coerceAtMost(10)) },
        decrementEnabled = settings.blockRepeatCount > 1,
        incrementEnabled = settings.blockRepeatCount < 10
      )
    }
  }
}

@Composable
fun OfflineQuranAndCacheCard(
  downloadedSurahsCount: Int,
  offlineDownload: OfflineDownloadProgress,
  cacheLimitMb: Int,
  onStartDownloadFullQuran: () -> Unit,
  onCancelDownloadFullQuran: () -> Unit,
  onCacheLimitChanged: (Int) -> Unit
) {
  SettingsSectionHeader(title = "Offline Quran & Cache Limit", icon = Icons.Default.CloudDownload)
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "Hafs 'an 'Asim (quran-uthmani): $downloadedSurahsCount / 114 Surahs cached",
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = "Downloads verified Uthmani text from api.alquran.cloud without altering existing progress. Warsh text is not bundled because no verified Warsh text edition is provided by api.alquran.cloud.",
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (offlineDownload.isRunning) {
        LinearProgressIndicator(
          progress = { (offlineDownload.completedSurahs.toFloat() / offlineDownload.totalSurahs.coerceAtLeast(1)).coerceIn(0f, 1f) },
          modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "${offlineDownload.completedSurahs}/114 • ${offlineDownload.currentSurahName}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary
          )
          OutlinedButton(onClick = onCancelDownloadFullQuran) {
            Text("Pause", fontSize = 12.sp)
          }
        }
      } else {
        Button(
          onClick = onStartDownloadFullQuran,
          enabled = downloadedSurahsCount < 114,
          modifier = Modifier.fillMaxWidth().testTag("download_full_quran_button"),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
          Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (downloadedSurahsCount >= 114) "All 114 Hafs Surahs Cached" else "Download All 114 Hafs Surahs",
            fontSize = 12.sp,
            maxLines = 1
          )
        }
      }

      HorizontalDivider()

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("Audio Cache Limit", fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Text("$cacheLimitMb MB", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
      }
      Slider(
        value = cacheLimitMb.toFloat().coerceIn(20f, 500f),
        onValueChange = { onCacheLimitChanged(((it / 10f).toInt() * 10).coerceIn(20, 500)) },
        valueRange = 20f..500f,
        colors = SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary
        )
      )
    }
  }
}
