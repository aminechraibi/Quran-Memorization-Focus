package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
  entities = [
    AyahEntity::class,
    AyahProgressEntity::class,
    DailyHistoryEntity::class,
    UserSettingsEntity::class
  ],
  version = 3,
  exportSchema = true
)
abstract class QuranDatabase : RoomDatabase() {

  abstract fun quranDao(): QuranDao
  abstract fun ayahProgressDao(): AyahProgressDao
  abstract fun settingsDao(): SettingsDao

  companion object {
    @Volatile
    private var INSTANCE: QuranDatabase? = null

    fun getDatabase(context: Context, scope: CoroutineScope? = null): QuranDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance = Room.databaseBuilder(
          context.applicationContext,
          QuranDatabase::class.java,
          "quran_memorizer_db"
        )
          .addMigrations(
            QuranMigrations.MIGRATION_1_2,
            QuranMigrations.MIGRATION_2_3
          )
          .addCallback(object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
              super.onCreate(db)
              scope?.launch(Dispatchers.IO) {
                val database = getDatabase(context)
                database.quranDao().insertAyahsIgnoreConflict(QuranSeedData.initialAyahs)
                database.settingsDao().saveSettings(UserSettingsEntity())
              }
            }
          })
          .build()
        INSTANCE = instance
        instance
      }
    }
  }
}
