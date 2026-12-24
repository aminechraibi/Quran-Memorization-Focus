package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

private const val AYAH_WITH_PROGRESS_SELECT = """
  SELECT
    a.id,
    a.surahNumber,
    a.surahNameArabic,
    a.surahNameEnglish,
    a.ayahNumberInSurah,
    a.juzNumber,
    a.textArabic,
    a.textEnglish,
    a.textTransliteration,
    a.audioUrl,
    COALESCE(p.isCompleted, 0) AS isCompleted,
    COALESCE(p.repetitionCount, 0) AS repetitionCount,
    a.isCached,
    COALESCE(p.lastReviewedTimestamp, 0) AS lastReviewedTimestamp
  FROM ayahs a
  LEFT JOIN ayah_progress p ON a.id = p.ayahId
"""

@Dao
interface QuranDao {

  @Query("$AYAH_WITH_PROGRESS_SELECT WHERE a.id = :id")
  fun getAyahById(id: Int): Flow<AyahEntity?>

  @Query("$AYAH_WITH_PROGRESS_SELECT WHERE a.id = :id")
  suspend fun getAyahByIdSync(id: Int): AyahEntity?

  @Query("$AYAH_WITH_PROGRESS_SELECT WHERE a.surahNumber = :surahNumber ORDER BY a.ayahNumberInSurah ASC")
  fun getAyahsBySurah(surahNumber: Int): Flow<List<AyahEntity>>

  @Query("$AYAH_WITH_PROGRESS_SELECT WHERE a.id BETWEEN :startId AND :endId ORDER BY a.id ASC")
  fun getAyahsRange(startId: Int, endId: Int): Flow<List<AyahEntity>>

  @Query("$AYAH_WITH_PROGRESS_SELECT WHERE a.id BETWEEN :startId AND :endId ORDER BY a.id ASC")
  suspend fun getAyahsRangeSync(startId: Int, endId: Int): List<AyahEntity>

  @Query("$AYAH_WITH_PROGRESS_SELECT ORDER BY a.id ASC")
  fun getAllAyahs(): Flow<List<AyahEntity>>

  @Query("$AYAH_WITH_PROGRESS_SELECT ORDER BY a.id ASC")
  suspend fun getAllAyahsSync(): List<AyahEntity>

  @Query("SELECT COUNT(*) FROM ayahs")
  suspend fun getAyahsCount(): Int

  @Query("SELECT COUNT(DISTINCT surahNumber) FROM ayahs")
  suspend fun getDownloadedSurahsCount(): Int

  @Query("SELECT COUNT(*) FROM ayahs WHERE surahNumber = :surahNumber")
  suspend fun getAyahsCountForSurah(surahNumber: Int): Int

  @Query("SELECT COUNT(*) FROM ayah_progress WHERE isCompleted = 1")
  fun getCompletedAyahsCount(): Flow<Int>

  @Query("SELECT COALESCE(SUM(totalRepetitions), 0) FROM daily_history")
  fun getTotalRepetitionsCount(): Flow<Int>

  /**
   * Inserts immutable Quran text rows without overwriting existing progress or rows.
   */
  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAyahsIgnoreConflict(ayahs: List<AyahEntity>)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAyahIgnoreConflict(ayah: AyahEntity)

  /**
   * Updates only immutable Quran text fields for an existing row, preserving user progress.
   */
  @Query(
    """
    UPDATE ayahs
    SET surahNumber = :surahNumber,
        surahNameArabic = :surahNameArabic,
        surahNameEnglish = :surahNameEnglish,
        ayahNumberInSurah = :ayahNumberInSurah,
        juzNumber = :juzNumber,
        textArabic = :textArabic,
        textEnglish = :textEnglish,
        textTransliteration = :textTransliteration,
        audioUrl = :audioUrl,
        isCached = 1
    WHERE id = :id
    """
  )
  suspend fun updateAyahContentOnly(
    id: Int,
    surahNumber: Int,
    surahNameArabic: String,
    surahNameEnglish: String,
    ayahNumberInSurah: Int,
    juzNumber: Int,
    textArabic: String,
    textEnglish: String,
    textTransliteration: String,
    audioUrl: String
  )

  @Transaction
  suspend fun upsertAyahContentPreservingProgress(ayahs: List<AyahEntity>) {
    insertAyahsIgnoreConflict(ayahs)
    for (ayah in ayahs) {
      updateAyahContentOnly(
        id = ayah.id,
        surahNumber = ayah.surahNumber,
        surahNameArabic = ayah.surahNameArabic,
        surahNameEnglish = ayah.surahNameEnglish,
        ayahNumberInSurah = ayah.ayahNumberInSurah,
        juzNumber = ayah.juzNumber,
        textArabic = ayah.textArabic,
        textEnglish = ayah.textEnglish,
        textTransliteration = ayah.textTransliteration,
        audioUrl = ayah.audioUrl
      )
    }
  }

  @Query("DELETE FROM ayahs WHERE textArabic = 'بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ' AND NOT (surahNumber = 1 AND ayahNumberInSurah = 1) AND NOT (surahNumber = 27 AND ayahNumberInSurah = 30)")
  suspend fun deleteCorruptedAyahs()

  @Query("UPDATE ayahs SET isCompleted = 0, repetitionCount = 0, lastReviewedTimestamp = 0")
  suspend fun clearLegacyProgressColumns()
}
