package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit, lossless Room migrations. Destructive migration fallback is intentionally disabled
 * so user memorization progress, bookmarks, and spaced-repetition state are never wiped.
 */
object QuranMigrations {

  /**
   * Defensive v1 -> v2 migration for legacy installs missing multi-verse settings columns.
   */
  val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
      val existingCols = readColumnNames(db, "user_settings")
      if ("versesCount" !in existingCols) {
        db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `versesCount` INTEGER NOT NULL DEFAULT 1")
      }
      if ("verseJumpStep" !in existingCols) {
        db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `verseJumpStep` INTEGER NOT NULL DEFAULT 1")
      }
    }
  }

  /**
   * v2 -> v3 migration:
   * - Creates `ayah_progress` table separated from immutable Quran text (`ayahs`) and copies
   *   all existing user completion, repetition, and timestamp records losslessly.
   * - Creates `daily_history` table for daily memorization/revision plan tracking.
   * - Adds indexes for fast Surah, bookmark, completion, and spaced-repetition queue queries.
   * - Adds configurable cache limit, pause/repeat, hiding %, daily plan, quiet hours, snooze,
   *   and skip-session columns to `user_settings` with safe defaults.
   */
  val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `ayah_progress` (
          `ayahId` INTEGER NOT NULL,
          `isCompleted` INTEGER NOT NULL,
          `repetitionCount` INTEGER NOT NULL,
          `lastReviewedTimestamp` INTEGER NOT NULL,
          `isBookmarked` INTEGER NOT NULL,
          `easeFactor` REAL NOT NULL,
          `intervalDays` INTEGER NOT NULL,
          `reviewRepetitions` INTEGER NOT NULL,
          `nextReviewTimestamp` INTEGER NOT NULL,
          `difficultyLevel` INTEGER NOT NULL,
          PRIMARY KEY(`ayahId`)
        )
        """.trimIndent()
      )

      db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_ayah_progress_nextReviewTimestamp` ON `ayah_progress` (`nextReviewTimestamp`)"
      )
      db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_ayah_progress_isBookmarked` ON `ayah_progress` (`isBookmarked`)"
      )
      db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_ayah_progress_isCompleted` ON `ayah_progress` (`isCompleted`)"
      )
      db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_ayahs_surahNumber` ON `ayahs` (`surahNumber`)"
      )

      // Losslessly copy all existing user progress records out of `ayahs` into `ayah_progress`.
      db.execSQL(
        """
        INSERT OR IGNORE INTO `ayah_progress` (
          `ayahId`,
          `isCompleted`,
          `repetitionCount`,
          `lastReviewedTimestamp`,
          `isBookmarked`,
          `easeFactor`,
          `intervalDays`,
          `reviewRepetitions`,
          `nextReviewTimestamp`,
          `difficultyLevel`
        )
        SELECT
          `id`,
          `isCompleted`,
          `repetitionCount`,
          `lastReviewedTimestamp`,
          0,
          2.5,
          CASE WHEN `isCompleted` = 1 THEN 1 ELSE 0 END,
          CASE WHEN `isCompleted` = 1 THEN 1 ELSE 0 END,
          CASE WHEN `isCompleted` = 1 AND `lastReviewedTimestamp` > 0 THEN `lastReviewedTimestamp` + 86400000 ELSE 0 END,
          0
        FROM `ayahs`
        WHERE `isCompleted` = 1 OR `repetitionCount` > 0 OR `lastReviewedTimestamp` > 0
        """.trimIndent()
      )

      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `daily_history` (
          `dateKey` TEXT NOT NULL,
          `newAyahsCount` INTEGER NOT NULL,
          `reviewedAyahsCount` INTEGER NOT NULL,
          `totalRepetitions` INTEGER NOT NULL,
          PRIMARY KEY(`dateKey`)
        )
        """.trimIndent()
      )

      val settingsCols = readColumnNames(db, "user_settings")
      fun addColumnIfMissing(name: String, definition: String) {
        if (name !in settingsCols) {
          db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `$name` $definition")
        }
      }

      addColumnIfMissing("cacheLimitMb", "INTEGER NOT NULL DEFAULT 100")
      addColumnIfMissing("recitationPauseSeconds", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("blockRepeatCount", "INTEGER NOT NULL DEFAULT 1")
      addColumnIfMissing("wordHidePercent", "INTEGER NOT NULL DEFAULT 40")
      addColumnIfMissing("dailyNewTarget", "INTEGER NOT NULL DEFAULT 5")
      addColumnIfMissing("dailyReviewTarget", "INTEGER NOT NULL DEFAULT 10")
      addColumnIfMissing("quietHoursEnabled", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("quietHoursStartMinutes", "INTEGER NOT NULL DEFAULT 1320")
      addColumnIfMissing("quietHoursEndMinutes", "INTEGER NOT NULL DEFAULT 360")
      addColumnIfMissing("snoozeUntilTimestamp", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("skipNextUnlock", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("dailyReviewedCount", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("dailyNewCount", "INTEGER NOT NULL DEFAULT 0")
      addColumnIfMissing("dailyStatsDate", "TEXT NOT NULL DEFAULT ''")
    }
  }

  private fun readColumnNames(db: SupportSQLiteDatabase, tableName: String): Set<String> {
    val cols = mutableSetOf<String>()
    db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
      val nameIndex = cursor.getColumnIndex("name")
      while (cursor.moveToNext()) {
        if (nameIndex >= 0) cols.add(cursor.getString(nameIndex))
      }
    }
    return cols
  }
}
