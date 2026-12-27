package com.arthistoryquiz.app.data

import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.SessionItem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

data class BackupBookRef(
    val id: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val publisher: String = "",
    val year: String = "",
)

data class MissingBook(
    val id: String,
    val title: String,
)

data class BackupPayload(
    val version: Int = 2,
    val books: List<BackupBookRef> = emptyList(),
    val progress: List<QuestionProgress> = emptyList(),
    val favorites: List<Pair<String, Long>> = emptyList(),
    val attempts: List<Attempt> = emptyList(),
    val sessions: List<PracticeSession> = emptyList(),
    val sessionItems: List<SessionItem> = emptyList(),
)

data class BackupAnalysis(
    val payload: BackupPayload,
    val missingBooks: List<MissingBook>,
    val missingRecords: Int,
    val totalProgress: Int,
    val totalFavorites: Int,
    val totalAttempts: Int,
    val totalSessions: Int,
)

object BackupCodec {

    fun parse(json: String, installedBookIds: Set<String>): BackupAnalysis {
        val root = try {
            JSONObject(json.trim().removePrefix("\uFEFF"))
        } catch (e: JSONException) {
            throw BackupFormatException("不是有效的 JSON 备份文件。")
        }
        val schema = root.optString("schema")
        val version = when {
            schema.startsWith("arthistory.learning-backup/") -> schema.substringAfterLast('/').toIntOrNull() ?: 0
            else -> 0
        }
        if (version !in 1..4) {
            throw BackupFormatException("不支持的备份格式：\"$schema\"（需要 arthistory.learning-backup/1～/4）。")
        }

        val books = mutableListOf<BackupBookRef>()
        root.optJSONArray("books")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val authors = when (val raw = obj.opt("authors")) {
                    is JSONArray -> (0 until raw.length()).mapNotNull { raw.optString(it).takeIf(String::isNotBlank) }
                    is String -> parseStringArray(raw)
                    else -> emptyList()
                }
                books += BackupBookRef(
                    id = id,
                    title = obj.optString("title").trim().ifBlank { id },
                    authors = authors,
                    publisher = obj.optString("publisher").trim(),
                    year = obj.optString("year").trim(),
                )
            }
        }

        val progress = mutableListOf<QuestionProgress>()
        root.optJSONArray("progress")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uid = o.optString("questionUid").trim()
                if (uid.isBlank()) continue
                progress += QuestionProgress(
                    questionUid = uid,
                    attempts = o.optInt("attempts", 0).coerceAtLeast(0),
                    correctCount = o.optInt("correctCount", 0).coerceAtLeast(0),
                    lastCorrect = if (o.isNull("lastCorrect")) null else o.optBoolean("lastCorrect"),
                    lastAnsweredAt = o.optLong("lastAnsweredAt", 0L),
                    totalTimeMs = o.optLong("totalTimeMs", 0L).coerceAtLeast(0L),
                    appearanceIndex = o.optInt("appearanceIndex", 100).coerceIn(50, 100),
                    mistakeIndex = o.optInt("mistakeIndex", 0).coerceAtLeast(0),
                    unresolvedWrongCount = o.optInt("unresolvedWrongCount", 0).coerceAtLeast(0),
                )
            }
        }

        val favorites = mutableListOf<Pair<String, Long>>()
        root.optJSONArray("favorites")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uid = o.optString("questionUid").trim()
                if (uid.isNotBlank()) favorites += uid to o.optLong("createdAt", 0L)
            }
        }

        val attempts = mutableListOf<Attempt>()
        root.optJSONArray("attempts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uid = o.optString("questionUid").trim()
                if (uid.isBlank()) continue
                val selected = mutableSetOf<String>()
                o.optJSONArray("selected")?.let { s ->
                    for (j in 0 until s.length()) selected += s.optString(j)
                }
                attempts += Attempt(
                    id = i.toLong() + 1L,
                    questionUid = uid,
                    selected = selected,
                    isCorrect = o.optBoolean("isCorrect", false),
                    elapsedMs = o.optLong("elapsedMs", 0L).coerceAtLeast(0L),
                    sessionId = o.optString("sessionId").trim(),
                    mode = o.optString("mode").trim().ifBlank { "RANDOM" },
                    answeredAt = o.optLong("answeredAt", 0L),
                )
            }
        }

        val sessions = mutableListOf<PracticeSession>()
        root.optJSONArray("sessions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isBlank()) continue
                val questionUids = arrayStrings(o.optJSONArray("questionUids"))
                if (questionUids.isEmpty()) continue
                val finishedAt = if (o.isNull("finishedAt")) null else o.optLong("finishedAt", 0L)
                sessions += PracticeSession(
                    id = id,
                    mode = o.optString("mode").trim().ifBlank { "RANDOM" },
                    title = o.optString("title").trim().ifBlank { "练习" },
                    subtitle = o.optString("subtitle").trim(),
                    questionUids = questionUids,
                    currentIndex = o.optInt("currentIndex", 0).coerceIn(0, questionUids.size - 1),
                    correctCount = o.optInt("correctCount", 0).coerceAtLeast(0),
                    total = o.optInt("total", questionUids.size).coerceAtLeast(questionUids.size),
                    startedAt = o.optLong("startedAt", 0L),
                    finishedAt = finishedAt,
                    status = o.optString("status").trim().ifBlank { PracticeSession.STATUS_COMPLETED },
                    answerMode = parseAnswerMode(o.optString("answerMode")),
                    timerSeconds = o.optInt("timerSeconds", 0).coerceIn(0, 300),
                    endless = o.optBoolean("endless", false),
                    poolUids = arrayStrings(o.optJSONArray("poolUids")),
                    autoNextOnSelect = o.optBoolean("autoNextOnSelect", false),
                    totalTimeMinutes = o.optInt("totalTimeMinutes", 0).coerceIn(0, 600),
                    prioritizeUnseen = o.optBoolean("prioritizeUnseen", true),
                    boostWrongQuestions = o.optBoolean("boostWrongQuestions", true),
                    displayMode = QuestionDisplayMode.fromKey(o.optString("displayMode")),
                )
            }
        }

        val sessionItems = mutableListOf<SessionItem>()
        root.optJSONArray("sessionItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sid = o.optString("sessionId").trim()
                val uid = o.optString("questionUid").trim()
                if (sid.isBlank() || uid.isBlank()) continue
                sessionItems += SessionItem(
                    sessionId = sid,
                    index = o.optInt("index", 0),
                    questionUid = uid,
                    selected = arrayStrings(o.optJSONArray("selected")).toSet(),
                    status = ItemStatus.fromKey(o.optString("status")),
                    isCorrect = if (o.isNull("isCorrect")) null else o.optBoolean("isCorrect"),
                    elapsedMs = o.optLong("elapsedMs", 0L),
                    updatedAt = o.optLong("updatedAt", 0L),
                    appeared = if (o.has("appeared")) {
                        o.optBoolean("appeared", false)
                    } else {
                        o.optString("status") != ItemStatus.UNSEEN.key || arrayStrings(o.optJSONArray("selected")).isNotEmpty()
                    },
                )
            }
        }

        val payload = BackupPayload(
            version = version,
            books = books,
            progress = progress,
            favorites = favorites,
            attempts = attempts,
            sessions = sessions,
            sessionItems = sessionItems,
        )

        fun bookIdOf(uid: String): String = uid.substringBefore("::", missingDelimiterValue = "")
        val referencedIds = linkedSetOf<String>()
        progress.forEach { referencedIds += bookIdOf(it.questionUid) }
        favorites.forEach { referencedIds += bookIdOf(it.first) }
        attempts.forEach { referencedIds += bookIdOf(it.questionUid) }
        sessions.forEach { s ->
            s.questionUids.forEach { referencedIds += bookIdOf(it) }
            s.poolUids.forEach { referencedIds += bookIdOf(it) }
        }
        sessionItems.forEach { referencedIds += bookIdOf(it.questionUid) }
        val missingIds = referencedIds.filter { it.isNotBlank() && it !in installedBookIds }
        val backupBookMap = books.associateBy { it.id }
        val missingBooks = missingIds.map { id -> MissingBook(id = id, title = backupBookMap[id]?.title ?: id) }
            .sortedWith(compareBy({ it.title }, { it.id }))
        val missingSet = missingIds.toSet()
        var missingRecords = 0
        missingRecords += progress.count { bookIdOf(it.questionUid) in missingSet }
        missingRecords += favorites.count { bookIdOf(it.first) in missingSet }
        missingRecords += attempts.count { bookIdOf(it.questionUid) in missingSet }
        missingRecords += sessionItems.count { bookIdOf(it.questionUid) in missingSet }
        missingRecords += sessions.count { s -> s.questionUids.any { bookIdOf(it) in missingSet } }

        return BackupAnalysis(
            payload = payload,
            missingBooks = missingBooks,
            missingRecords = missingRecords,
            totalProgress = progress.size,
            totalFavorites = favorites.size,
            totalAttempts = attempts.size,
            totalSessions = sessions.size,
        )
    }

    private fun parseAnswerMode(raw: String?): AnswerMode {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return AnswerMode.IMMEDIATE
        AnswerMode.entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.key.equals(value, ignoreCase = true) }
            ?.let { return it }
        return AnswerMode.fromKey(value.lowercase())
    }

    private fun arrayStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotEmpty()) list += s
        }
        return list
    }

    private fun parseStringArray(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.getOrElse { listOf(raw) }
    }
}
