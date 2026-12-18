package com.arthistoryquiz.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.AnswerMode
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
            practiceFontScale = (prefs[KEY_FONT_SCALE] ?: 1f).coerceIn(0.85f, 1.4f),
            timerSeconds = (prefs[KEY_TIMER_SECONDS] ?: 15).coerceIn(0, 300),
            defaultAnswerMode = AnswerMode.fromKey(prefs[KEY_ANSWER_MODE]),
            githubToken = prefs[KEY_GITHUB_TOKEN].orEmpty(),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[KEY_THEME] = mode.key }
    suspend fun setAccent(key: String) = edit { it[KEY_ACCENT] = key }
    suspend fun setDailyGoal(goal: Int) = edit { it[KEY_DAILY_GOAL] = goal.coerceIn(10, 60) }
    suspend fun setAutoNext(enabled: Boolean) = edit { it[KEY_AUTO_NEXT] = enabled }
    suspend fun setShuffleOptions(enabled: Boolean) = edit { it[KEY_SHUFFLE_OPTIONS] = enabled }
    suspend fun setHaptics(enabled: Boolean) = edit { it[KEY_HAPTICS] = enabled }
    suspend fun setPracticeFontScale(scale: Float) = edit { it[KEY_FONT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    suspend fun setTimerSeconds(seconds: Int) = edit { it[KEY_TIMER_SECONDS] = seconds.coerceIn(0, 300) }
    suspend fun setDefaultAnswerMode(mode: AnswerMode) = edit { it[KEY_ANSWER_MODE] = mode.key }
    suspend fun setGithubToken(token: String) = edit { it[KEY_GITHUB_TOKEN] = token.trim() }

    suspend fun resetPracticeDefaults() {
        edit {
            it[KEY_FONT_SCALE] = 1f
            it[KEY_TIMER_SECONDS] = 15
            it[KEY_ANSWER_MODE] = AnswerMode.IMMEDIATE.key
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.appDataStore.edit { block(it) }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_ACCENT = stringPreferencesKey("accent_key")
        val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
        val KEY_AUTO_NEXT = booleanPreferencesKey("auto_next")
        val KEY_SHUFFLE_OPTIONS = booleanPreferencesKey("shuffle_options")
        val KEY_HAPTICS = booleanPreferencesKey("haptics")
        val KEY_FONT_SCALE = floatPreferencesKey("practice_font_scale")
        val KEY_TIMER_SECONDS = intPreferencesKey("timer_seconds")
        val KEY_ANSWER_MODE = stringPreferencesKey("default_answer_mode")
        val KEY_GITHUB_TOKEN = stringPreferencesKey("github_token")
    }
}
