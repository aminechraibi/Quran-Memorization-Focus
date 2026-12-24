package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {

  @Query("SELECT * FROM user_settings WHERE id = 1")
  fun getSettings(): Flow<UserSettingsEntity?>

  @Query("SELECT * FROM user_settings WHERE id = 1")
  suspend fun getSettingsSync(): UserSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveSettings(settings: UserSettingsEntity)

  @Query("UPDATE user_settings SET currentAyahId = :ayahId WHERE id = 1")
  suspend fun updateCurrentAyahId(ayahId: Int)

  @Query("UPDATE user_settings SET lastUnlockTriggeredTimestamp = :timestamp WHERE id = 1")
  suspend fun updateLastUnlockTimestamp(timestamp: Long)

  @Query("UPDATE user_settings SET unlockDisplayEnabled = :enabled WHERE id = 1")
  suspend fun setUnlockDisplayEnabled(enabled: Boolean)

  @Query("UPDATE user_settings SET cooldownMinutes = :cooldown WHERE id = 1")
  suspend fun setCooldownMinutes(cooldown: Int)

  @Query("UPDATE user_settings SET selectedReciter = :reciter WHERE id = 1")
  suspend fun setSelectedReciter(reciter: String)

  @Query("UPDATE user_settings SET autoPlayAudioOnUnlock = :autoPlay WHERE id = 1")
  suspend fun setAutoPlayAudio(autoPlay: Boolean)

  @Query("UPDATE user_settings SET arabicFontSizeSp = :fontSize WHERE id = 1")
  suspend fun setArabicFontSize(fontSize: Int)

  @Query("UPDATE user_settings SET showTranslation = :show WHERE id = 1")
  suspend fun setShowTranslation(show: Boolean)

  @Query("UPDATE user_settings SET showTransliteration = :show WHERE id = 1")
  suspend fun setShowTransliteration(show: Boolean)

  @Query("UPDATE user_settings SET repeatCountGoal = :goal WHERE id = 1")
  suspend fun setRepeatCountGoal(goal: Int)

  @Query("UPDATE user_settings SET versesCount = :count WHERE id = 1")
  suspend fun setVersesCount(count: Int)

  @Query("UPDATE user_settings SET verseJumpStep = :step WHERE id = 1")
  suspend fun setVerseJumpStep(step: Int)

  @Query("UPDATE user_settings SET cacheLimitMb = :limitMb WHERE id = 1")
  suspend fun setCacheLimitMb(limitMb: Int)

  @Query("UPDATE user_settings SET recitationPauseSeconds = :seconds WHERE id = 1")
  suspend fun setRecitationPauseSeconds(seconds: Int)

  @Query("UPDATE user_settings SET blockRepeatCount = :count WHERE id = 1")
  suspend fun setBlockRepeatCount(count: Int)

  @Query("UPDATE user_settings SET wordHidePercent = :percent WHERE id = 1")
  suspend fun setWordHidePercent(percent: Int)

  @Query("UPDATE user_settings SET dailyNewTarget = :target WHERE id = 1")
  suspend fun setDailyNewTarget(target: Int)

  @Query("UPDATE user_settings SET dailyReviewTarget = :target WHERE id = 1")
  suspend fun setDailyReviewTarget(target: Int)

  @Query("UPDATE user_settings SET quietHoursEnabled = :enabled WHERE id = 1")
  suspend fun setQuietHoursEnabled(enabled: Boolean)

  @Query("UPDATE user_settings SET quietHoursStartMinutes = :startMin, quietHoursEndMinutes = :endMin WHERE id = 1")
  suspend fun setQuietHoursWindow(startMin: Int, endMin: Int)

  @Query("UPDATE user_settings SET snoozeUntilTimestamp = :untilMs WHERE id = 1")
  suspend fun setSnoozeUntil(untilMs: Long)

  @Query("UPDATE user_settings SET skipNextUnlock = :skip WHERE id = 1")
  suspend fun setSkipNextUnlock(skip: Boolean)

  @Query("UPDATE user_settings SET dailyNewCount = :newCount, dailyReviewedCount = :reviewedCount, dailyStatsDate = :dateKey WHERE id = 1")
  suspend fun updateDailyCounters(newCount: Int, reviewedCount: Int, dateKey: String)
}
