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
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticePreset
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.ThemeMode
import com.arthistoryquiz.app.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Locale

private val Context.appDataStore by preferencesDataStore(name = "arthistory_settings")

class SettingsRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.appDataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME]),
            accentKey = prefs[KEY_ACCENT] ?: AccentChoice.BLUE.key,
            customAccentHex = (prefs[KEY_CUSTOM_ACCENT] ?: 0x0088FF) and 0xFFFFFF,
            dailyGoal = (prefs[KEY_DAILY_GOAL] ?: 20).coerceIn(10, 60),
            autoNext = prefs[KEY_AUTO_NEXT] ?: false,
            shuffleOptions = prefs[KEY_SHUFFLE_OPTIONS] ?: true,
            haptics = prefs[KEY_HAPTICS] ?: true,
            practiceFontScale = (prefs[KEY_FONT_SCALE] ?: 1f).coerceIn(0.85f, 1.4f),
            timerSeconds = (prefs[KEY_TIMER_SECONDS] ?: 0).coerceIn(0, 300),
            defaultAnswerMode = AnswerMode.fromKey(prefs[KEY_ANSWER_MODE]),
            githubBookRepos = decodeGithubRepos(prefs[KEY_GITHUB_BOOK_REPOS]),
            dailyKnowledgeBookIds = prefs[KEY_DAILY_KNOWLEDGE_BOOKS]
                .orEmpty()
                .split(KnowledgeBookSeparator)
                .filter { it.isNotBlank() }
                .toSet(),
            practicePresets = decodePresets(prefs[KEY_PRACTICE_PRESETS]),
            historyLimit = (prefs[KEY_HISTORY_LIMIT] ?: 20).coerceIn(-1, 100),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[KEY_THEME] = mode.key }
    suspend fun setAccent(key: String) = edit { it[KEY_ACCENT] = key }
    suspend fun setCustomAccent(rgb: Int) = edit {
        val safeRgb = rgb and 0xFFFFFF
        it[KEY_CUSTOM_ACCENT] = safeRgb
        it[KEY_ACCENT] = String.format(Locale.ROOT, "custom:#%06X", safeRgb)
    }
    suspend fun setDailyGoal(goal: Int) = edit { it[KEY_DAILY_GOAL] = goal.coerceIn(10, 60) }
    suspend fun setAutoNext(enabled: Boolean) = edit { it[KEY_AUTO_NEXT] = enabled }
    suspend fun setShuffleOptions(enabled: Boolean) = edit { it[KEY_SHUFFLE_OPTIONS] = enabled }
    suspend fun setHaptics(enabled: Boolean) = edit { it[KEY_HAPTICS] = enabled }
    suspend fun setPracticeFontScale(scale: Float) = edit { it[KEY_FONT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    suspend fun setTimerSeconds(seconds: Int) = edit { it[KEY_TIMER_SECONDS] = seconds.coerceIn(0, 300) }
    suspend fun setDefaultAnswerMode(mode: AnswerMode) = edit { it[KEY_ANSWER_MODE] = mode.key }
    suspend fun addGithubBookRepo(repo: String) = edit { prefs ->
        val normalized = normalizeGithubRepo(repo) ?: return@edit
        if (normalized.equals(DEFAULT_ART_BOOKS_REPO, ignoreCase = true)) return@edit
        val existing = decodeGithubRepos(prefs[KEY_GITHUB_BOOK_REPOS])
        if (existing.none { it.equals(normalized, ignoreCase = true) }) {
            prefs[KEY_GITHUB_BOOK_REPOS] = (existing + normalized).joinToString(GithubRepoSeparator)
        }
    }
    suspend fun removeGithubBookRepo(repo: String) = edit { prefs ->
        val existing = decodeGithubRepos(prefs[KEY_GITHUB_BOOK_REPOS])
        prefs[KEY_GITHUB_BOOK_REPOS] = existing
            .filterNot { it.equals(repo, ignoreCase = true) }
            .joinToString(GithubRepoSeparator)
    }
    suspend fun setDailyKnowledgeBooks(bookIds: Set<String>) = edit {
        it[KEY_DAILY_KNOWLEDGE_BOOKS] = bookIds.sorted().joinToString(KnowledgeBookSeparator)
    }
    suspend fun setPracticePreset(scopeKey: String, preset: PracticePreset) = edit { prefs ->
        val all = decodePresets(prefs[KEY_PRACTICE_PRESETS]).toMutableMap()
        all[scopeKey] = preset
        prefs[KEY_PRACTICE_PRESETS] = encodePresets(all)
    }
    suspend fun setHistoryLimit(limit: Int) = edit { it[KEY_HISTORY_LIMIT] = if (limit < 0) -1 else limit.coerceIn(0, 100) }

    suspend fun resetPracticeDefaults() {
        edit {
            it[KEY_FONT_SCALE] = 1f
            it[KEY_TIMER_SECONDS] = 0
            it[KEY_ANSWER_MODE] = AnswerMode.DEFERRED.key
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.appDataStore.edit { block(it) }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_ACCENT = stringPreferencesKey("accent_key")
        val KEY_CUSTOM_ACCENT = intPreferencesKey("custom_accent_hex")
        val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
        val KEY_AUTO_NEXT = booleanPreferencesKey("auto_next")
        val KEY_SHUFFLE_OPTIONS = booleanPreferencesKey("shuffle_options")
        val KEY_HAPTICS = booleanPreferencesKey("haptics")
        val KEY_FONT_SCALE = floatPreferencesKey("practice_font_scale")
        val KEY_TIMER_SECONDS = intPreferencesKey("timer_seconds")
        val KEY_ANSWER_MODE = stringPreferencesKey("default_answer_mode")
        val KEY_GITHUB_BOOK_REPOS = stringPreferencesKey("github_book_repos")
        val KEY_DAILY_KNOWLEDGE_BOOKS = stringPreferencesKey("daily_knowledge_books")
        val KEY_PRACTICE_PRESETS = stringPreferencesKey("practice_presets")
        val KEY_HISTORY_LIMIT = intPreferencesKey("history_limit")
        const val KnowledgeBookSeparator = "\u001F"
        const val GithubRepoSeparator = "\u001F"
    }

    private fun decodeGithubRepos(raw: String?): List<String> = raw
        .orEmpty()
        .split(GithubRepoSeparator)
        .mapNotNull(::normalizeGithubRepo)
        .distinctBy { it.lowercase() }

    private fun decodePresets(raw: String?): Map<String, PracticePreset> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            root.keys().asSequence().associateWith { key ->
                val item = root.getJSONObject(key)
                PracticePreset(
                    count = if (item.isNull("count")) null else item.optInt("count").takeIf { it > 0 },
                    shuffle = item.optBoolean("shuffle", true),
                    options = PracticeOptions(
                        answerMode = AnswerMode.fromKey(item.optString("answerMode")),
                        timerSeconds = item.optInt("timerSeconds", 0).coerceIn(0, 300),
                        endless = item.optBoolean("endless", false),
                        autoNextOnSelect = item.optBoolean("autoNextOnSelect", false),
                        totalTimeMinutes = item.optInt("totalTimeMinutes", 0).coerceIn(0, 600),
                        prioritizeUnseen = item.optBoolean("prioritizeUnseen", true),
                        boostWrongQuestions = item.optBoolean("boostWrongQuestions", true),
                        displayMode = QuestionDisplayMode.fromKey(item.optString("displayMode")),
                        examTypeFilter = item.optJSONArray("examTypeFilter")
                            ?.let { arr ->
                                (0 until arr.length()).mapNotNull { index ->
                                    ExamType.fromKey(arr.optString(index))
                                }.toSet()
                            }
                            .orEmpty(),
                    ),
                )
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodePresets(presets: Map<String, PracticePreset>): String {
        val root = JSONObject()
        presets.forEach { (key, preset) ->
            root.put(
                key,
                JSONObject()
                    .put("count", preset.count ?: JSONObject.NULL)
                    .put("shuffle", preset.shuffle)
                    .put("answerMode", preset.options.answerMode.key)
                    .put("timerSeconds", preset.options.timerSeconds)
                    .put("endless", preset.options.endless)
                    .put("autoNextOnSelect", preset.options.autoNextOnSelect)
                    .put("totalTimeMinutes", preset.options.totalTimeMinutes)
                    .put("prioritizeUnseen", preset.options.prioritizeUnseen)
                    .put("boostWrongQuestions", preset.options.boostWrongQuestions)
                    .put("displayMode", preset.options.displayMode.key)
                    .put("examTypeFilter", org.json.JSONArray(preset.options.examTypeFilter.map { it.key })),
            )
        }
        return root.toString()
    }
}
