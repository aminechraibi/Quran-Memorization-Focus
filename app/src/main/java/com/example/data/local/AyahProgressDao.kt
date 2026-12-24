package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AyahProgressDao {

  @Query("SELECT * FROM ayah_progress")
  fun getAllProgress(): Flow<List<AyahProgressEntity>>

  @Query("SELECT * FROM ayah_progress")
  suspend fun getAllProgressSync(): List<AyahProgressEntity>

  @Query("SELECT * FROM ayah_progress WHERE ayahId = :ayahId")
  suspend fun getProgressSync(ayahId: Int): AyahProgressEntity?

  @Query("SELECT * FROM ayah_progress WHERE isBookmarked = 1 ORDER BY lastReviewedTimestamp DESC")
  fun getBookmarkedProgress(): Flow<List<AyahProgressEntity>>

  @Query(
    """
    SELECT * FROM ayah_progress
    WHERE (isCompleted = 1 OR repetitionCount > 0 OR isBookmarked = 1)
      AND (nextReviewTimestamp <= :nowMs OR nextReviewTimestamp = 0)
    ORDER BY difficultyLevel DESC, nextReviewTimestamp ASC
    """
  )
  fun getDueRevisionQueue(nowMs: Long): Flow<List<AyahProgressEntity>>

  @Query("SELECT COUNT(*) FROM ayah_progress WHERE isCompleted = 1")
  fun getCompletedCount(): Flow<Int>

  @Query("SELECT COALESCE(SUM(totalRepetitions), 0) FROM daily_history")
  fun getTotalRepetitions(): Flow<Int>

  @Query("SELECT COALESCE(SUM(totalRepetitions), 0) FROM daily_history")
  suspend fun getTotalHistoricalRepetitionsSync(): Int

  @Query("SELECT COALESCE(SUM(repetitionCount), 0) FROM ayah_progress")
  suspend fun getTotalProgressRepetitionsSync(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(progress: AyahProgressEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(items: List<AyahProgressEntity>)

  @Query("DELETE FROM ayah_progress")
  suspend fun clearAll()

  @Query("SELECT * FROM daily_history ORDER BY dateKey DESC LIMIT 30")
  fun getRecentDailyHistory(): Flow<List<DailyHistoryEntity>>

  @Query("SELECT * FROM daily_history ORDER BY dateKey DESC")
  fun getAllDailyHistory(): Flow<List<DailyHistoryEntity>>

  @Query("SELECT * FROM daily_history ORDER BY dateKey DESC")
  suspend fun getAllDailyHistorySync(): List<DailyHistoryEntity>

  @Query("SELECT * FROM daily_history WHERE dateKey = :dateKey")
  suspend fun getDailyHistorySync(dateKey: String): DailyHistoryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDailyHistory(entry: DailyHistoryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllDailyHistory(entries: List<DailyHistoryEntity>)

  @Query("DELETE FROM daily_history")
  suspend fun clearDailyHistory()
}
