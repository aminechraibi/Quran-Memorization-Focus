package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class AppThemeMode(val label: String) {
  LIGHT("Light"),
  DARK("Dark"),
  SYSTEM("System");

  companion object {
    fun fromString(value: String?): AppThemeMode {
      return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LIGHT
    }
  }
}

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

class ThemePreferences(private val context: Context) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val REPEAT_SINGLE_VERSE_AUDIO = booleanPreferencesKey("repeat_single_verse_audio")
  }

  val themeModeFlow: Flow<AppThemeMode> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      AppThemeMode.fromString(prefs[Keys.THEME_MODE])
    }

  val repeatSingleVerseAudioFlow: Flow<Boolean> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      prefs[Keys.REPEAT_SINGLE_VERSE_AUDIO] ?: false
    }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = mode.name
    }
  }

  suspend fun setRepeatSingleVerseAudio(repeatSingle: Boolean) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.REPEAT_SINGLE_VERSE_AUDIO] = repeatSingle
    }
  }

  suspend fun resetPreferences() {
    context.appDataStore.edit { prefs ->
      prefs.clear()
    }
  }
}
