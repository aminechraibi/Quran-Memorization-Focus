package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Mutable user memorization state stored separately from immutable Quran text.
 * Updating or downloading Surah text can never overwrite this table.
 */
@Entity(
  tableName = "ayah_progress",
  indices = [
    Index(value = ["nextReviewTimestamp"]),
    Index(value = ["isBookmarked"]),
    Index(value = ["isCompleted"])
  ]
)
data class AyahProgressEntity(
  @PrimaryKey val ayahId: Int,
  val isCompleted: Boolean = false,
  val repetitionCount: Int = 0,
  val lastReviewedTimestamp: Long = 0L,
  val isBookmarked: Boolean = false,
  val easeFactor: Float = 2.5f,
  val intervalDays: Int = 0,
  val reviewRepetitions: Int = 0,
  val nextReviewTimestamp: Long = 0L,
  val difficultyLevel: Int = 0 // 0 = normal, 1 = hard, 2 = very hard
)

/**
 * Tracks daily memorization and revision totals for daily plans & streaks.
 */
@Entity(tableName = "daily_history")
data class DailyHistoryEntity(
  @PrimaryKey val dateKey: String, // yyyy-MM-dd
  val newAyahsCount: Int = 0,
  val reviewedAyahsCount: Int = 0,
  val totalRepetitions: Int = 0
)
