package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AyahEntity
import com.example.data.local.DailyHistoryEntity
import com.example.memorization.DifficultyBreakdown
import com.example.memorization.ReviewQuality
import com.example.ui.components.OptionChip
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.RepeatAmber
import com.example.ui.theme.SuccessGreen
import java.util.Locale

@Composable
fun ProgressScreen(
  completedCount: Int,
  totalRepetitions: Int,
  allAyahs: List<AyahEntity>,
  currentStreakDays: Int = 0,
  bestStreakDays: Int = 0,
  difficultyBreakdown: DifficultyBreakdown = DifficultyBreakdown(),
  dueReviewAyahIds: List<Int> = emptyList(),
  bookmarkedAyahIds: Set<Int> = emptySet(),
  recentDailyHistory: List<DailyHistoryEntity> = emptyList(),
  onReviewAyah: (Int) -> Unit,
  onRateAyah: (Int, ReviewQuality) -> Unit = { _, _ -> },
  onToggleBookmark: (Int) -> Unit = {},
  onResetProgress: () -> Unit
) {
  var showResetDialog by remember { mutableStateOf(false) }
  var selectedFilter by remember { mutableIntStateOf(0) } // 0 = Due, 1 = Bookmarked, 2 = Memorized

  val ayahsById = remember(allAyahs) { allAyahs.associateBy { it.id } }
  val dueAyahs = remember(dueReviewAyahIds, ayahsById) {
    dueReviewAyahIds.mapNotNull { ayahsById[it] }
  }
  val bookmarkedAyahs = remember(bookmarkedAyahIds, allAyahs) {
    allAyahs.filter { it.id in bookmarkedAyahIds }
  }
  val completedAyahs = remember(allAyahs) {
    allAyahs.filter { it.isCompleted }
  }

  val displayedAyahs = when (selectedFilter) {
    0 -> dueAyahs
    1 -> bookmarkedAyahs
    else -> completedAyahs
  }

  val totalQuranAyahs = 6236
  val progressPercent = (completedCount.toFloat() / totalQuranAyahs.toFloat()) * 100f

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(horizontal = 16.dp),
    contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Text(
        text = "Memorization Progress",
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
      )
      Text(
        text = "Spaced repetition queue, bookmarks, and daily history",
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
      )
    }

    // Overall Progress Banner
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldDark)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text(
                text = "OVERALL HIFZ",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = GoldLight,
                letterSpacing = 1.sp
              )
              Text(
                text = "$completedCount / $totalQuranAyahs Ayahs",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(GoldPrimary.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = GoldLight,
                modifier = Modifier.size(28.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          LinearProgressIndicator(
            progress = { (completedCount.toFloat() / totalQuranAyahs.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(5.dp)),
            color = GoldPrimary,
            trackColor = Color.White.copy(alpha = 0.15f)
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = String.format(Locale.US, "%.2f%% of the Holy Quran completed", progressPercent),
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.8f)
          )
        }
      }
    }

    // Two-Column Stats Row
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Card(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
            Spacer(modifier = Modifier.height(4.dp))
            Text("$completedCount", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Memorized", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        Card(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Default.Repeat, contentDescription = null, tint = RepeatAmber)
            Spacer(modifier = Modifier.height(4.dp))
            Text("$totalRepetitions", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Repetitions", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    // Streak & Difficulty Summary Row
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Card(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = RepeatAmber)
            Spacer(modifier = Modifier.height(4.dp))
            Text("${currentStreakDays}d", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("stats_current_streak"))
            Text("Streak (Best: ${bestStreakDays}d)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
          }
        }
        Card(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text("Difficulty Ratings", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${difficultyBreakdown.againCount}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                Text("Again", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${difficultyBreakdown.hardCount}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RepeatAmber)
                Text("Hard", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${difficultyBreakdown.masteredCount}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SuccessGreen)
                Text("Good+", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }

    // Compact Recent Daily History
    if (recentDailyHistory.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Recent Daily Activity", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            recentDailyHistory.take(5).forEach { day ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(day.dateKey, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  text = "${day.newAyahsCount} new • ${day.reviewedAyahsCount} rev • ${day.totalRepetitions} rep",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }
        }
      }
    }

    // Filter tabs: Due / Bookmarked / Memorized
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OptionChip(
          label = "Due (${dueAyahs.size})",
          selected = selectedFilter == 0,
          onClick = { selectedFilter = 0 },
          modifier = Modifier.weight(1f).testTag("progress_tab_due")
        )
        OptionChip(
          label = "Saved (${bookmarkedAyahs.size})",
          selected = selectedFilter == 1,
          onClick = { selectedFilter = 1 },
          modifier = Modifier.weight(1f).testTag("progress_tab_bookmarks")
        )
        OptionChip(
          label = "Done (${completedAyahs.size})",
          selected = selectedFilter == 2,
          onClick = { selectedFilter = 2 },
          modifier = Modifier.weight(1f).testTag("progress_tab_done")
        )
      }
    }

    if (displayedAyahs.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(28.dp),
            contentAlignment = Alignment.Center
          ) {
            val emptyMessage = when (selectedFilter) {
              0 -> "No verses due for spaced repetition right now.\nComplete verses on unlock to build your revision queue."
              1 -> "No difficult verses bookmarked yet.\nTap the bookmark icon on any verse to save it here."
              else -> "No completed ayahs yet.\nTap 'Done' when reviewing an ayah on unlock to mark it memorized."
            }
            Text(
              text = emptyMessage,
              textAlign = TextAlign.Center,
              fontSize = 13.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(displayedAyahs, key = { "${selectedFilter}_${it.id}" }) { ayah ->
        val isBookmarked = ayah.id in bookmarkedAyahIds
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Surah ${ayah.surahNameEnglish} : Ayah ${ayah.ayahNumberInSurah}",
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                )
                Text(
                  text = "${ayah.textArabic.take(36)}...",
                  fontFamily = FontFamily.Serif,
                  fontSize = 15.sp,
                  color = MaterialTheme.colorScheme.primary
                )
                Text(
                  text = "Repeated: ${ayah.repetitionCount}x",
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onToggleBookmark(ayah.id) }) {
                  Icon(
                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark verse",
                    tint = if (isBookmarked) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                OutlinedButton(
                  onClick = { onReviewAyah(ayah.id) },
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                  Text("Open", fontSize = 12.sp)
                }
              }
            }

            if (selectedFilter == 0) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                ReviewQuality.entries.forEach { quality ->
                  OutlinedButton(
                    onClick = { onRateAyah(ayah.id, quality) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                  ) {
                    Text(quality.label, fontSize = 11.sp, maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }
    }

    // Reset Progress Button
    item {
      Spacer(modifier = Modifier.height(12.dp))
      OutlinedButton(
        onClick = { showResetDialog = true },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("reset_progress_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
      ) {
        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Reset Memorization Progress")
      }
    }
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
      title = { Text("Reset All Progress?") },
      text = {
        Text("Are you sure you want to reset all completed Ayahs, bookmarks, review schedules, and repetition counters? This action cannot be undone.")
      },
      confirmButton = {
        Button(
          onClick = {
            onResetProgress()
            showResetDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Yes, Reset Progress") }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
      }
    )
  }
}
