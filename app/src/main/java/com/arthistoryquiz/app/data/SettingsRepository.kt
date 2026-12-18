package com.arthistoryquiz.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.ThemeMode
import com.arthistoryquiz.app.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore by preferencesDataStore(name = "arthistory_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.appDataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME]),
            accentKey = prefs[KEY_ACCENT] ?: AccentChoice.BLUE.key,
            dailyGoal = (prefs[KEY_DAILY_GOAL] ?: 20).coerceIn(10, 60),
            autoNext = prefs[KEY_AUTO_NEXT] ?: false,
            shuffleOptions = prefs[KEY_SHUFFLE_OPTIONS] ?: true,
            haptics = prefs[KEY_HAPTICS] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[KEY_THEME] = mode.key }
    suspend fun setAccent(key: String) = edit { it[KEY_ACCENT] = key }
    suspend fun setDailyGoal(goal: Int) = edit { it[KEY_DAILY_GOAL] = goal.coerceIn(10, 60) }
    suspend fun setAutoNext(enabled: Boolean) = edit { it[KEY_AUTO_NEXT] = enabled }
    suspend fun setShuffleOptions(enabled: Boolean) = edit { it[KEY_SHUFFLE_OPTIONS] = enabled }
    suspend fun setHaptics(enabled: Boolean) = edit { it[KEY_HAPTICS] = enabled }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.appDataStore.edit { block(it) }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_ACCENT = stringPreferencesKey("accent_key")
        val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
        val KEY_AUTO_NEXT = androidx.datastore.preferences.core.booleanPreferencesKey("auto_next")
        val KEY_SHUFFLE_OPTIONS = androidx.datastore.preferences.core.booleanPreferencesKey("shuffle_options")
        val KEY_HAPTICS = androidx.datastore.preferences.core.booleanPreferencesKey("haptics")
    }
}
