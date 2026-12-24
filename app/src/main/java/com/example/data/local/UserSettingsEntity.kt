package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
  @PrimaryKey val id: Int = 1,
  val currentAyahId: Int = 1,
  val unlockDisplayEnabled: Boolean = true,
  val cooldownMinutes: Int = 5,
  val lastUnlockTriggeredTimestamp: Long = 0L,
  val selectedReciter: String = "Husary_128kbps", // Mahmoud Khalil Al-Hussary
  val autoPlayAudioOnUnlock: Boolean = false,
  val arabicFontSizeSp: Int = 30,
  val showTranslation: Boolean = true,
  val showTransliteration: Boolean = false,
  val repeatCountGoal: Int = 5,
  val offlineAudioCacheEnabled: Boolean = true,
  val themeDimMode: Boolean = false,
  val versesCount: Int = 1, // Number of verses shown: 1 to 10, default 1
  val verseJumpStep: Int = 1, // Progression jump stride: 1 to versesCount, default 1
  val cacheLimitMb: Int = 100, // Configurable audio cache cap (MB)
  val recitationPauseSeconds: Int = 0, // Pause between consecutive verses (0..10s)
  val blockRepeatCount: Int = 1, // Repeats per displayed verse block (1..10x)
  val wordHidePercent: Int = 40, // Adjustable occlusion percentage (10..100%)
  val dailyNewTarget: Int = 5, // Daily new verses target
  val dailyReviewTarget: Int = 10, // Daily revision verses target
  val quietHoursEnabled: Boolean = false,
  val quietHoursStartMinutes: Int = 22 * 60, // 22:00
  val quietHoursEndMinutes: Int = 6 * 60, // 06:00
  val snoozeUntilTimestamp: Long = 0L,
  val skipNextUnlock: Boolean = false,
  val dailyReviewedCount: Int = 0,
  val dailyNewCount: Int = 0,
  val dailyStatsDate: String = ""
)
