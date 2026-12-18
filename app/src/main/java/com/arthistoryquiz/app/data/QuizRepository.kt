package com.arthistoryquiz.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.arthistoryquiz.app.data.db.AppDatabase
import com.arthistoryquiz.app.data.db.JsonCodec
import com.arthistoryquiz.app.data.model.ArtModule
import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.domain.PracticePlanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

class QuizRepository(
    private val context: Context,
    private val dbHelper: AppDatabase,
) {
    private val db: SQLiteDatabase get() = dbHelper.writableDatabase
    private val mutex = Mutex()

    private val _data = MutableStateFlow(BankData())
    val data: StateFlow<BankData> = _data.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    suspend fun initialize() {
        withContext(Dispatchers.IO) {
            seedDefaultBankIfNeeded()
        }
        reloadFromDb()
        _ready.value = true
    }

    suspend fun reloadFromDb() {
        val snapshot = withContext(Dispatchers.IO) { readBankData() }
        _data.value = snapshot
    }

    // region Default bank seeding

    private suspend fun seedDefaultBankIfNeeded() {
        val hasDefault = db.rawQuery("SELECT COUNT(*) FROM books WHERE is_default = 1", null).use { c ->
            c.moveToFirst() && c.getInt(0) > 0
        }
        val storedVersion = getMeta("builtin_bank_version")
        if (!hasDefault || storedVersion != BUILTIN_BANK_VERSION) {
            seedDefaultBank()
            setMeta("builtin_bank_version", BUILTIN_BANK_VERSION)
        }
    }

    /**
     * Replaces the content of bundled books while preserving progress for unchanged question UIDs.
     */
    suspend fun seedDefaultBank() {
        val packages = withContext(Dispatchers.IO) {
            val names = context.assets.list("default-bank")
                ?.filter { it.endsWith(".json") }
                ?.sorted()
                .orEmpty()
            names.map { name ->
                val raw = context.assets.open("default-bank/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
                BookPackageParser.parse(raw, isDefault = true, source = "builtin")
            }
        }
        // Install sequentially so sort order matches file order.
        packages.forEach { pkg ->
            installParsedPackageLocked(pkg, isDefault = true, source = "builtin", repoUrl = pkg.book.repoUrl)
        }
        reloadFromDb()
    }

    suspend fun resetDefaultBooks() {
        seedDefaultBank()
        withContext(Dispatchers.IO) { setMeta("builtin_bank_version", BUILTIN_BANK_VERSION) }
    }

    // endregion

    // region Book package installation

    suspend fun installParsedPackage(
        pkg: ParsedPackage,
        isDefault: Boolean,
        source: String,
        repoUrl: String?,
    ): Book = installParsedPackageLocked(pkg, isDefault, source, repoUrl).also { reloadFromDb() }

    private suspend fun installParsedPackageLocked(
        pkg: ParsedPackage,
        isDefault: Boolean,
        source: String,
        repoUrl: String?,
    ): Book = mutex.withLock {
        val result = withContext(Dispatchers.IO) {
            val writable = db
            var bookResult: Book? = null
            writable.beginTransaction()
            try {
                val existingOrder = writable.rawQuery(
                    "SELECT sort_order, is_default FROM books WHERE id = ?",
                    arrayOf(pkg.book.id),
                ).use { c ->
                    if (c.moveToFirst()) c.getInt(0) to (c.getInt(1) == 1) else null
                }
                if (existingOrder?.second == true && !isDefault) {
                    throw IllegalStateException("书目 ID「${pkg.book.id}」与内置书目冲突，请修改书目包中的 book.id")
                }
                val order = existingOrder?.first ?: (nextBookSortOrder(writable))
                val book = pkg.book.copy(
                    isDefault = isDefault,
                    source = source,
                    repoUrl = repoUrl ?: pkg.book.repoUrl,
                    sortOrder = order,
                )

                val bookValues = bookToValues(book)
                val updatedRows = writable.update("books", bookValues, "id = ?", arrayOf(book.id))
                if (updatedRows == 0) writable.insertOrThrow("books", null, bookValues)

                // Remove old children, then insert the new content.
                writable.delete("units", "book_id = ?", arrayOf(book.id))
                writable.delete("knowledge_points", "book_id = ?", arrayOf(book.id))
                writable.delete("questions", "book_id = ?", arrayOf(book.id))

                pkg.modules.forEach { upsertModule(writable, it) }

                pkg.units.forEach { unit ->
                    val cv = ContentValues().apply {
                        put("book_id", unit.bookId)
                        put("id", unit.id)
                        put("title", unit.title)
                        put("ord", unit.order)
                        put("summary", unit.summary)
                        put("modules", JsonCodec.stringsToJson(unit.modules))
                    }
                    writable.insertOrThrow("units", null, cv)
                }

                pkg.knowledgePoints.forEach { kp ->
                    val cv = ContentValues().apply {
                        put("uid", kp.uid)
                        put("book_id", kp.bookId)
                        put("local_id", kp.id)
                        put("title", kp.title)
                        put("summary", kp.summary)
                        put("modules", JsonCodec.stringsToJson(kp.modules))
                        put("keywords", JsonCodec.stringsToJson(kp.keywords))
                    }
                    writable.insertWithOnConflict("knowledge_points", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }

                pkg.questions.forEach { q ->
                    val cv = ContentValues().apply {
                        put("uid", q.uid)
                        put("book_id", q.bookId)
                        put("local_id", q.localId)
                        put("type", q.type.key)
                        put("stem", q.stem)
                        if (q.image != null) put("image", JsonCodec.imageToJson(q.image)) else putNull("image")
                        put("options", JsonCodec.optionsToJson(q.options))
                        put("answer", JsonCodec.stringSetToJson(q.answer))
                        put("difficulty", q.difficulty)
                        put("exam_types", JsonCodec.examTypesToJson(q.examTypes))
                        put("unit_id", q.unitId)
                        put("modules", JsonCodec.stringsToJson(q.modules))
                        put("knowledge_points", JsonCodec.stringsToJson(q.knowledgePoints))
                        put("explanation", JsonCodec.explanationToJson(q.explanation))
                        if (q.tip != null) put("tip", q.tip) else putNull("tip")
                    }
                    writable.insertWithOnConflict("questions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }

                cleanupOrphans(writable)
                writable.setTransactionSuccessful()
                bookResult = book
            } finally {
                writable.endTransaction()
            }
            bookResult!!
        }
        result
    }

    private fun nextBookSortOrder(db: SQLiteDatabase): Int =
        db.rawQuery("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM books", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 1
        }

    private fun upsertModule(db: SQLiteDatabase, module: ArtModule) {
        val existingTitle = db.rawQuery("SELECT title FROM modules WHERE id = ?", arrayOf(module.id)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        if (existingTitle == null) {
            val cv = ContentValues().apply {
                put("id", module.id)
                put("title", module.title)
                put("description", module.description)
                put("ord", module.order)
            }
            db.insertWithOnConflict("modules", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        } else if (existingTitle == module.id && module.title != module.id) {
            val cv = ContentValues().apply {
                put("title", module.title)
                if (module.description.isNotBlank()) put("description", module.description)
            }
            db.update("modules", cv, "id = ?", arrayOf(module.id))
        }
    }

    private fun cleanupOrphans(db: SQLiteDatabase) {
        db.execSQL("DELETE FROM progress WHERE question_uid NOT IN (SELECT uid FROM questions)")
        db.execSQL("DELETE FROM favorites WHERE question_uid NOT IN (SELECT uid FROM questions)")
        db.execSQL("DELETE FROM attempts WHERE question_uid NOT IN (SELECT uid FROM questions)")
        val validUids = mutableSetOf<String>()
        db.rawQuery("SELECT uid FROM questions", null).use { c ->
            while (c.moveToNext()) validUids += c.getString(0)
        }
        val invalidSessions = mutableListOf<String>()
        db.rawQuery("SELECT id, question_uids FROM sessions", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val uids = JsonCodec.stringsFromJson(c.getString(1))
                if (uids.isEmpty() || uids.any { it !in validUids }) invalidSessions += id
            }
        }
        invalidSessions.forEach { db.delete("sessions", "id = ?", arrayOf(it)) }
    }

    suspend fun deleteBook(bookId: String): Boolean = mutex.withLock {
        val removed = withContext(Dispatchers.IO) {
            val writable = db
            val book = _data.value.bookById(bookId)
            if (book?.isDefault == true) return@withContext false
            val storedDefault = writable.rawQuery("SELECT is_default FROM books WHERE id = ?", arrayOf(bookId)).use { c ->
                if (c.moveToFirst()) c.getInt(0) == 1 else null
            }
            if (storedDefault == null || storedDefault) return@withContext false
            writable.beginTransaction()
            try {
                writable.delete("books", "id = ?", arrayOf(bookId))
                cleanupOrphans(writable)
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
            true
        }
        if (removed) {
            withContext(Dispatchers.IO) {
                File(context.filesDir, "packages/$bookId").deleteRecursively()
            }
            reloadFromDb()
        }
        removed
    }

    // endregion

    // region Practice sessions

    suspend fun createSession(
        scope: PracticeScope,
        requestedCount: Int?,
        shuffle: Boolean,
        seed: Long = System.nanoTime(),
        today: LocalDate = LocalDate.now(),
    ): PracticeSession? {
        val questions = PracticePlanner.selectQuestions(
            data = _data.value,
            scope = scope,
            count = requestedCount,
            shuffle = shuffle,
            seed = seed,
            today = today,
        )
        if (questions.isEmpty()) return null
        return insertSession(
            mode = scope.kind.name,
            title = scope.title,
            subtitle = scope.subtitle,
            questionUids = questions.map { it.uid },
        )
    }

    suspend fun createRetrySession(sourceSessionId: String): PracticeSession? {
        val source = _data.value.sessions.firstOrNull { it.id == sourceSessionId } ?: return null
        val wrongUids = withContext(Dispatchers.IO) {
            db.rawQuery(
                "SELECT DISTINCT question_uid FROM attempts WHERE session_id = ? AND is_correct = 0 ORDER BY id DESC",
                arrayOf(sourceSessionId),
            ).use { c ->
                val list = mutableListOf<String>()
                while (c.moveToNext()) list += c.getString(0)
                list
            }
        }
        val valid = wrongUids.filter { uid -> _data.value.questions.any { it.uid == uid } }
        if (valid.isEmpty()) return null
        return insertSession(
            mode = "REVIEW",
            title = "错题重练",
            subtitle = "来自「${source.title}」",
            questionUids = valid,
        )
    }

    private suspend fun insertSession(
        mode: String,
        title: String,
        subtitle: String,
        questionUids: List<String>,
    ): PracticeSession = mutex.withLock {
        val now = System.currentTimeMillis()
        val session = PracticeSession(
            id = UUID.randomUUID().toString(),
            mode = mode,
            title = title,
            subtitle = subtitle,
            questionUids = questionUids,
            currentIndex = 0,
            correctCount = 0,
            total = questionUids.size,
            startedAt = now,
            finishedAt = null,
            status = PracticeSession.STATUS_ACTIVE,
        )
        withContext(Dispatchers.IO) {
            val writable = db
            writable.beginTransaction()
            try {
                val previousActive = mutableListOf<String>()
                writable.rawQuery("SELECT id FROM sessions WHERE status = ?", arrayOf(PracticeSession.STATUS_ACTIVE)).use { c ->
                    while (c.moveToNext()) previousActive += c.getString(0)
                }
                previousActive.forEach { id ->
                    val cv = ContentValues().apply { put("status", PracticeSession.STATUS_ABANDONED) }
                    writable.update("sessions", cv, "id = ?", arrayOf(id))
                }
                val cv = ContentValues().apply {
                    put("id", session.id)
                    put("mode", session.mode)
                    put("title", session.title)
                    put("subtitle", session.subtitle)
                    put("question_uids", JsonCodec.stringsToJson(session.questionUids))
                    put("current_index", 0)
                    put("correct_count", 0)
                    put("total", session.total)
                    put("started_at", session.startedAt)
                    putNull("finished_at")
                    put("status", session.status)
                }
                writable.insertOrThrow("sessions", null, cv)
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
        val current = _data.value
        _data.value = current.copy(
            sessions = listOf(session) + current.sessions.map {
                if (it.status == PracticeSession.STATUS_ACTIVE) it.copy(status = PracticeSession.STATUS_ABANDONED) else it
            },
        )
        session
    }

    suspend fun recordAnswer(
        sessionId: String,
        questionUid: String,
        selected: Set<String>,
        isCorrect: Boolean,
        elapsedMs: Long,
        answeredAt: Long = System.currentTimeMillis(),
    ): Attempt? = mutex.withLock {
        val safeElapsed = elapsedMs.coerceIn(0L, 3_600_000L)
        val current = _data.value
        val session = current.sessions.firstOrNull { it.id == sessionId } ?: return@withLock null

        val attemptId = withContext(Dispatchers.IO) {
            val writable = db
            var id = -1L
            writable.beginTransaction()
            try {
                val attemptValues = ContentValues().apply {
                    put("question_uid", questionUid)
                    put("selected", JsonCodec.stringSetToJson(selected))
                    put("is_correct", if (isCorrect) 1 else 0)
                    put("elapsed_ms", safeElapsed)
                    put("session_id", sessionId)
                    put("mode", session.mode)
                    put("answered_at", answeredAt)
                }
                id = writable.insertOrThrow("attempts", null, attemptValues)

                val progressExists = writable.rawQuery(
                    "SELECT 1 FROM progress WHERE question_uid = ?",
                    arrayOf(questionUid),
                ).use { it.moveToFirst() }
                if (progressExists) {
                    writable.execSQL(
                        """
                        UPDATE progress SET
                            attempts = attempts + 1,
                            correct_count = correct_count + ?,
                            last_correct = ?,
                            last_answered_at = ?,
                            total_time_ms = total_time_ms + ?
                        WHERE question_uid = ?
                        """.trimIndent(),
                        arrayOf<Any>(
                            if (isCorrect) 1 else 0,
                            if (isCorrect) 1 else 0,
                            answeredAt,
                            safeElapsed,
                            questionUid,
                        ),
                    )
                } else {
                    val progressValues = ContentValues().apply {
                        put("question_uid", questionUid)
                        put("attempts", 1)
                        put("correct_count", if (isCorrect) 1 else 0)
                        put("last_correct", if (isCorrect) 1 else 0)
                        put("last_answered_at", answeredAt)
                        put("total_time_ms", safeElapsed)
                    }
                    writable.insertOrThrow("progress", null, progressValues)
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
            id
        }

        val attempt = Attempt(
            id = attemptId,
            questionUid = questionUid,
            selected = selected,
            isCorrect = isCorrect,
            elapsedMs = safeElapsed,
            sessionId = sessionId,
            mode = session.mode,
            answeredAt = answeredAt,
        )
        val previousProgress = current.progress[questionUid] ?: QuestionProgress(questionUid)
        val newProgress = previousProgress.copy(
            attempts = previousProgress.attempts + 1,
            correctCount = previousProgress.correctCount + if (isCorrect) 1 else 0,
            lastCorrect = isCorrect,
            lastAnsweredAt = answeredAt,
            totalTimeMs = previousProgress.totalTimeMs + safeElapsed,
        )
        val updatedSession = session.copy(
            currentIndex = (session.currentIndex + 1).coerceAtMost(session.questionUids.size),
            correctCount = session.correctCount + if (isCorrect) 1 else 0,
        )
        _data.value = current.copy(
            progress = current.progress + (questionUid to newProgress),
            attempts = current.attempts + attempt,
            sessions = current.sessions.map { if (it.id == session.id) updatedSession else it },
        )
        attempt
    }

    suspend fun completeSession(sessionId: String) {
        val now = System.currentTimeMillis()
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val cv = ContentValues().apply {
                    put("status", PracticeSession.STATUS_COMPLETED)
                    put("finished_at", now)
                }
                db.update("sessions", cv, "id = ?", arrayOf(sessionId))
            }
            val current = _data.value
            _data.value = current.copy(
                sessions = current.sessions.map {
                    if (it.id == sessionId) it.copy(status = PracticeSession.STATUS_COMPLETED, finishedAt = now) else it
                },
            )
        }
    }

    /**
     * Called when leaving a quiz early. Empty sessions are abandoned so the home screen
     * doesn't offer to "resume" zero progress; started sessions stay resumable.
     */
    suspend fun closeSession(sessionId: String) {
        val now = System.currentTimeMillis()
        mutex.withLock {
            val session = _data.value.sessions.firstOrNull { it.id == sessionId } ?: return
            if (session.status != PracticeSession.STATUS_ACTIVE) return
            val newStatus = when {
                session.currentIndex >= session.total -> PracticeSession.STATUS_COMPLETED
                session.currentIndex == 0 -> PracticeSession.STATUS_ABANDONED
                else -> PracticeSession.STATUS_ACTIVE
            }
            withContext(Dispatchers.IO) {
                val cv = ContentValues().apply {
                    put("status", newStatus)
                    if (newStatus == PracticeSession.STATUS_COMPLETED) put("finished_at", now) else putNull("finished_at")
                }
                db.update("sessions", cv, "id = ?", arrayOf(sessionId))
            }
            _data.value = _data.value.copy(
                sessions = _data.value.sessions.map {
                    if (it.id == sessionId) it.copy(
                        status = newStatus,
                        finishedAt = if (newStatus == PracticeSession.STATUS_COMPLETED) now else it.finishedAt,
                    ) else it
                },
            )
        }
    }

    // endregion

    // region Favorites & data management

    suspend fun toggleFavorite(questionUid: String): Boolean = mutex.withLock {
        val current = _data.value
        val isFavorite = questionUid in current.favorites
        val now = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            if (isFavorite) {
                db.delete("favorites", "question_uid = ?", arrayOf(questionUid))
            } else {
                val cv = ContentValues().apply {
                    put("question_uid", questionUid)
                    put("created_at", now)
                }
                db.insertWithOnConflict("favorites", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
        val newFavorites = if (isFavorite) current.favorites - questionUid else current.favorites + questionUid
        val newTimes = if (isFavorite) current.favoriteTimes - questionUid else current.favoriteTimes + (questionUid to now)
        _data.value = current.copy(favorites = newFavorites, favoriteTimes = newTimes)
        !isFavorite
    }

    suspend fun clearLearningData() {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val writable = db
                writable.beginTransaction()
                try {
                    writable.delete("attempts", null, null)
                    writable.delete("progress", null, null)
                    writable.delete("favorites", null, null)
                    writable.delete("sessions", null, null)
                    writable.setTransactionSuccessful()
                } finally {
                    writable.endTransaction()
                }
            }
            val current = _data.value
            _data.value = current.copy(
                progress = emptyMap(),
                favorites = emptySet(),
                favoriteTimes = emptyMap(),
                attempts = emptyList(),
                sessions = emptyList(),
            )
        }
    }

    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val current = _data.value
        val root = JSONObject()
        root.put("schema", "arthistory.learning-backup/1")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("progress", JSONArray().apply {
            current.progress.values.forEach { p ->
                put(
                    JSONObject()
                        .put("questionUid", p.questionUid)
                        .put("attempts", p.attempts)
                        .put("correctCount", p.correctCount)
                        .put("lastCorrect", p.lastCorrect)
                        .put("lastAnsweredAt", p.lastAnsweredAt)
                        .put("totalTimeMs", p.totalTimeMs),
                )
            }
        })
        root.put("favorites", JSONArray().apply {
            current.favorites.forEach { uid ->
                put(JSONObject().put("questionUid", uid).put("createdAt", current.favoriteTimes[uid] ?: 0L))
            }
        })
        root.put("attempts", JSONArray().apply {
            current.attempts.forEach { a ->
                put(
                    JSONObject()
                        .put("questionUid", a.questionUid)
                        .put("selected", JSONArray(a.selected.toList()))
                        .put("isCorrect", a.isCorrect)
                        .put("elapsedMs", a.elapsedMs)
                        .put("sessionId", a.sessionId)
                        .put("mode", a.mode)
                        .put("answeredAt", a.answeredAt),
                )
            }
        })
        root.toString(2)
    }

    // endregion

    // region Database reading

    private fun readBankData(): BankData {
        val readable = dbHelper.readableDatabase
        val books = mutableListOf<Book>()
        readable.query("books", null, null, null, null, null, "sort_order ASC, installed_at ASC").use { c ->
            while (c.moveToNext()) books += c.toBook()
        }
        val bookOrder = books.withIndex().associate { it.value.id to it.index }

        val modules = mutableListOf<ArtModule>()
        readable.query("modules", null, null, null, null, null, "ord ASC, id ASC").use { c ->
            while (c.moveToNext()) {
                modules += ArtModule(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    description = c.getString(c.getColumnIndexOrThrow("description")),
                    order = c.getInt(c.getColumnIndexOrThrow("ord")),
                )
            }
        }

        val units = mutableListOf<BookUnit>()
        readable.query("units", null, null, null, null, null, "ord ASC, id ASC").use { c ->
            while (c.moveToNext()) {
                units += BookUnit(
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    order = c.getInt(c.getColumnIndexOrThrow("ord")),
                    summary = c.getString(c.getColumnIndexOrThrow("summary")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                )
            }
        }
        val sortedUnits = units.sortedWith(compareBy({ bookOrder[it.bookId] ?: Int.MAX_VALUE }, { it.order }, { it.id }))

        val knowledgePoints = mutableListOf<KnowledgePoint>()
        readable.query("knowledge_points", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                knowledgePoints += KnowledgePoint(
                    uid = c.getString(c.getColumnIndexOrThrow("uid")),
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    id = c.getString(c.getColumnIndexOrThrow("local_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    summary = c.getString(c.getColumnIndexOrThrow("summary")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                    keywords = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("keywords"))),
                )
            }
        }

        val questions = mutableListOf<Question>()
        readable.query("questions", null, null, null, null, null, "rowid ASC").use { c ->
            while (c.moveToNext()) {
                val type = QuestionType.fromKey(c.getString(c.getColumnIndexOrThrow("type"))) ?: continue
                val tipIdx = c.getColumnIndexOrThrow("tip")
                val imageIdx = c.getColumnIndexOrThrow("image")
                questions += Question(
                    uid = c.getString(c.getColumnIndexOrThrow("uid")),
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    localId = c.getString(c.getColumnIndexOrThrow("local_id")),
                    type = type,
                    stem = c.getString(c.getColumnIndexOrThrow("stem")),
                    image = if (c.isNull(imageIdx)) null else JsonCodec.imageFromJson(c.getString(imageIdx)),
                    options = JsonCodec.optionsFromJson(c.getString(c.getColumnIndexOrThrow("options"))),
                    answer = JsonCodec.stringSetFromJson(c.getString(c.getColumnIndexOrThrow("answer"))),
                    difficulty = c.getInt(c.getColumnIndexOrThrow("difficulty")),
                    examTypes = JsonCodec.examTypesFromJson(c.getString(c.getColumnIndexOrThrow("exam_types"))),
                    unitId = c.getString(c.getColumnIndexOrThrow("unit_id")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                    knowledgePoints = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("knowledge_points"))),
                    explanation = JsonCodec.explanationFromJson(c.getString(c.getColumnIndexOrThrow("explanation"))),
                    tip = if (c.isNull(tipIdx)) null else c.getString(tipIdx),
                )
            }
        }
        val sortedQuestions = questions.sortedBy { bookOrder[it.bookId] ?: Int.MAX_VALUE }

        val progress = mutableMapOf<String, QuestionProgress>()
        readable.query("progress", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val p = QuestionProgress(
                    questionUid = c.getString(c.getColumnIndexOrThrow("question_uid")),
                    attempts = c.getInt(c.getColumnIndexOrThrow("attempts")),
                    correctCount = c.getInt(c.getColumnIndexOrThrow("correct_count")),
                    lastCorrect = c.getInt(c.getColumnIndexOrThrow("last_correct")) == 1,
                    lastAnsweredAt = c.getLong(c.getColumnIndexOrThrow("last_answered_at")),
                    totalTimeMs = c.getLong(c.getColumnIndexOrThrow("total_time_ms")),
                )
                progress[p.questionUid] = p
            }
        }

        val favorites = mutableSetOf<String>()
        val favoriteTimes = mutableMapOf<String, Long>()
        readable.query("favorites", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(c.getColumnIndexOrThrow("question_uid"))
                favorites += uid
                favoriteTimes[uid] = c.getLong(c.getColumnIndexOrThrow("created_at"))
            }
        }

        val attempts = mutableListOf<Attempt>()
        readable.query("attempts", null, null, null, null, null, "id ASC").use { c ->
            while (c.moveToNext()) {
                attempts += Attempt(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    questionUid = c.getString(c.getColumnIndexOrThrow("question_uid")),
                    selected = JsonCodec.stringSetFromJson(c.getString(c.getColumnIndexOrThrow("selected"))),
                    isCorrect = c.getInt(c.getColumnIndexOrThrow("is_correct")) == 1,
                    elapsedMs = c.getLong(c.getColumnIndexOrThrow("elapsed_ms")),
                    sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
                    mode = c.getString(c.getColumnIndexOrThrow("mode")),
                    answeredAt = c.getLong(c.getColumnIndexOrThrow("answered_at")),
                )
            }
        }

        val sessions = mutableListOf<PracticeSession>()
        readable.query("sessions", null, null, null, null, null, "started_at DESC").use { c ->
            while (c.moveToNext()) {
                val finishedIdx = c.getColumnIndexOrThrow("finished_at")
                sessions += PracticeSession(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    mode = c.getString(c.getColumnIndexOrThrow("mode")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    subtitle = c.getString(c.getColumnIndexOrThrow("subtitle")),
                    questionUids = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("question_uids"))),
                    currentIndex = c.getInt(c.getColumnIndexOrThrow("current_index")),
                    correctCount = c.getInt(c.getColumnIndexOrThrow("correct_count")),
                    total = c.getInt(c.getColumnIndexOrThrow("total")),
                    startedAt = c.getLong(c.getColumnIndexOrThrow("started_at")),
                    finishedAt = if (c.isNull(finishedIdx)) null else c.getLong(finishedIdx),
                    status = c.getString(c.getColumnIndexOrThrow("status")),
                )
            }
        }

        return BankData(
            books = books,
            units = sortedUnits,
            modules = modules,
            knowledgePoints = knowledgePoints,
            questions = sortedQuestions,
            progress = progress,
            favorites = favorites,
            favoriteTimes = favoriteTimes,
            attempts = attempts,
            sessions = sessions,
        )
    }

    private fun Cursor.toBook(): Book = Book(
        id = getString(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        subtitle = getString(getColumnIndexOrThrow("subtitle")),
        authors = JsonCodec.stringsFromJson(getString(getColumnIndexOrThrow("authors"))),
        publisher = getString(getColumnIndexOrThrow("publisher")),
        year = getString(getColumnIndexOrThrow("year")),
        description = getString(getColumnIndexOrThrow("description")),
        colorFrom = getLong(getColumnIndexOrThrow("color_from")),
        colorTo = getLong(getColumnIndexOrThrow("color_to")),
        isDefault = getInt(getColumnIndexOrThrow("is_default")) == 1,
        source = getString(getColumnIndexOrThrow("source")),
        repoUrl = getString(getColumnIndexOrThrow("repo_url")),
        version = getString(getColumnIndexOrThrow("version")),
        installedAt = getLong(getColumnIndexOrThrow("installed_at")),
        sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
    )

    private fun bookToValues(book: Book): ContentValues = ContentValues().apply {
        put("id", book.id)
        put("title", book.title)
        put("subtitle", book.subtitle)
        put("authors", JsonCodec.stringsToJson(book.authors))
        put("publisher", book.publisher)
        put("year", book.year)
        put("description", book.description)
        put("color_from", book.colorFrom)
        put("color_to", book.colorTo)
        put("is_default", if (book.isDefault) 1 else 0)
        put("source", book.source)
        put("repo_url", book.repoUrl)
        put("version", book.version)
        put("installed_at", book.installedAt)
        put("sort_order", book.sortOrder)
    }

    private fun getMeta(key: String): String? =
        dbHelper.readableDatabase.rawQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun setMeta(key: String, value: String) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // endregion

    companion object {
        const val BUILTIN_BANK_VERSION = "2"
    }
}
