package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.memorization.MemorizationMode
import com.example.ui.text.DEFAULT_LINKING_WORDS_COLOR_HEX
import com.example.ui.text.DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
import com.example.ui.text.personalWordHighlightKey
import com.example.ui.text.sanitizeLinkingColorHex
import com.example.ui.text.sanitizePersonalHighlightColorHex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONObject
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
    val HIGHLIGHT_LINKING_WORDS = booleanPreferencesKey("highlight_linking_words")
    val LINKING_WORDS_COLOR_HEX = stringPreferencesKey("linking_words_color_hex")
    val PERSONAL_HIGHLIGHTS_ENABLED = booleanPreferencesKey("personal_highlights_enabled")
    val PERSONAL_HIGHLIGHT_COLOR_HEX = stringPreferencesKey("personal_highlight_color_hex")
    val PERSONAL_WORD_HIGHLIGHTS_JSON = stringPreferencesKey("personal_word_highlights_json")
    val DEFAULT_MEMORIZATION_MODE = stringPreferencesKey("default_memorization_mode")
    val ARABIC_LINE_SPACING = floatPreferencesKey("arabic_line_spacing")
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

  val highlightLinkingWordsFlow: Flow<Boolean> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      prefs[Keys.HIGHLIGHT_LINKING_WORDS] ?: false
    }

  val linkingWordsColorHexFlow: Flow<String> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      sanitizeLinkingColorHex(prefs[Keys.LINKING_WORDS_COLOR_HEX] ?: DEFAULT_LINKING_WORDS_COLOR_HEX)
    }

  val personalHighlightsEnabledFlow: Flow<Boolean> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      prefs[Keys.PERSONAL_HIGHLIGHTS_ENABLED] ?: true
    }

  val personalHighlightColorHexFlow: Flow<String> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      sanitizePersonalHighlightColorHex(prefs[Keys.PERSONAL_HIGHLIGHT_COLOR_HEX] ?: DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX)
    }

  val personalWordHighlightsFlow: Flow<Map<String, String>> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      decodePersonalHighlights(prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON])
    }

  val defaultMemorizationModeFlow: Flow<MemorizationMode> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      MemorizationMode.fromString(prefs[Keys.DEFAULT_MEMORIZATION_MODE])
    }

  val arabicLineSpacingFlow: Flow<Float> = context.appDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      (prefs[Keys.ARABIC_LINE_SPACING] ?: DEFAULT_ARABIC_LINE_SPACING)
        .coerceIn(MIN_ARABIC_LINE_SPACING, MAX_ARABIC_LINE_SPACING)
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

  suspend fun setHighlightLinkingWords(enabled: Boolean) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.HIGHLIGHT_LINKING_WORDS] = enabled
    }
  }

  suspend fun setLinkingWordsColorHex(hex: String) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.LINKING_WORDS_COLOR_HEX] = sanitizeLinkingColorHex(hex)
    }
  }

  suspend fun setPersonalHighlightsEnabled(enabled: Boolean) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.PERSONAL_HIGHLIGHTS_ENABLED] = enabled
    }
  }

  suspend fun setPersonalHighlightColorHex(hex: String) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.PERSONAL_HIGHLIGHT_COLOR_HEX] = sanitizePersonalHighlightColorHex(hex)
    }
  }

  suspend fun setPersonalWordHighlight(
    surahNumber: Int,
    ayahNumberInSurah: Int,
    wordIndex: Int,
    colorHex: String
  ) {
    val key = personalWordHighlightKey(surahNumber, ayahNumberInSurah, wordIndex)
    if (!isValidPersonalHighlightKey(key)) return
    val safeHex = sanitizePersonalHighlightColorHex(colorHex)
    context.appDataStore.edit { prefs ->
      val current = decodePersonalHighlights(prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON]).toMutableMap()
      current[key] = safeHex
      prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON] = encodePersonalHighlights(current)
    }
  }

  suspend fun removePersonalWordHighlight(
    surahNumber: Int,
    ayahNumberInSurah: Int,
    wordIndex: Int
  ) {
    val key = personalWordHighlightKey(surahNumber, ayahNumberInSurah, wordIndex)
    context.appDataStore.edit { prefs ->
      val current = decodePersonalHighlights(prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON]).toMutableMap()
      if (current.remove(key) != null) {
        prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON] = encodePersonalHighlights(current)
      }
    }
  }

  suspend fun replacePersonalWordHighlights(highlights: Map<String, String>) {
    val sanitized = sanitizePersonalHighlightsMap(highlights)
    context.appDataStore.edit { prefs ->
      prefs[Keys.PERSONAL_WORD_HIGHLIGHTS_JSON] = encodePersonalHighlights(sanitized)
    }
  }

  suspend fun setDefaultMemorizationMode(mode: MemorizationMode) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.DEFAULT_MEMORIZATION_MODE] = mode.name
    }
  }

  suspend fun setArabicLineSpacing(multiplier: Float) {
    context.appDataStore.edit { prefs ->
      prefs[Keys.ARABIC_LINE_SPACING] = multiplier.coerceIn(MIN_ARABIC_LINE_SPACING, MAX_ARABIC_LINE_SPACING)
    }
  }

  suspend fun resetPreferences() {
    context.appDataStore.edit { prefs ->
      prefs.clear()
    }
  }

  companion object {
    const val DEFAULT_ARABIC_LINE_SPACING = 1.85f
    const val MIN_ARABIC_LINE_SPACING = 1.4f
    const val MAX_ARABIC_LINE_SPACING = 2.6f
    private val PERSONAL_KEY_REGEX = Regex("^\\d{1,3}:\\d{1,3}:\\d{1,4}$")

    fun isValidPersonalHighlightKey(key: String): Boolean {
      if (!PERSONAL_KEY_REGEX.matches(key)) return false
      val parts = key.split(":")
      val surah = parts[0].toIntOrNull() ?: return false
      val ayah = parts[1].toIntOrNull() ?: return false
      val word = parts[2].toIntOrNull() ?: return false
      return surah in 1..114 && ayah in 1..286 && word in 0..1000
    }

    fun sanitizePersonalHighlightsMap(raw: Map<String, String>): Map<String, String> {
      val result = linkedMapOf<String, String>()
      raw.forEach { (key, hex) ->
        if (isValidPersonalHighlightKey(key)) {
          result[key] = sanitizePersonalHighlightColorHex(hex)
        }
      }
      return result
    }

    fun encodePersonalHighlights(highlights: Map<String, String>): String {
      val obj = JSONObject()
      sanitizePersonalHighlightsMap(highlights).forEach { (key, hex) ->
        obj.put(key, hex)
      }
      return obj.toString()
    }

    fun decodePersonalHighlights(rawJson: String?): Map<String, String> {
      if (rawJson.isNullOrBlank()) return emptyMap()
      return try {
        val obj = JSONObject(rawJson)
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
          val key = keys.next()
          val value = obj.optString(key, "")
          if (isValidPersonalHighlightKey(key) && value.isNotBlank()) {
            map[key] = sanitizePersonalHighlightColorHex(value)
          }
        }
        map
      } catch (_: Exception) {
        emptyMap()
      }
    }
  }
}
