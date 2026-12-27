package com.arthistoryquiz.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.arthistoryquiz.app.data.db.AppDatabase
import com.arthistoryquiz.app.data.db.JsonCodec
import com.arthistoryquiz.app.data.model.ArtModule
import com.arthistoryquiz.app.data.model.BookModule
import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.SessionItem
import com.arthistoryquiz.app.domain.PracticePlanner
import com.arthistoryquiz.app.domain.QuestionIndexScorer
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
import kotlin.random.Random

data class BackupImportResult(
    val importedProgress: Int,
    val importedFavorites: Int,
    val importedAttempts: Int,
    val importedSessions: Int,
    val skippedRecords: Int,
)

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
            removeObsoletePilotBook()
            seedDefaultBankIfNeeded()
            migrateQuestionIndicesIfNeeded()
        }
        reloadFromDb()
        _ready.value = true
    }

    suspend fun reloadFromDb() {
        val snapshot = withContext(Dispatchers.IO) { readBankData() }
        _data.value = snapshot
    }

    // region Default bank seeding

    private fun removeObsoletePilotBook() {
        val obsoleteId = "cn-art-brief-ch1-pilot"
        db.delete("books", "id = ?", arrayOf(obsoleteId))
        cleanupOrphans(db)
        File(context.filesDir, "packages/$obsoleteId").deleteRecursively()
    }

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

    private fun migrateQuestionIndicesIfNeeded() {
        if (getMeta("question_index_version") == "1") return
        val objectiveTypes = QuestionType.entries.filter { it.isObjective }.map { it.key }
        val placeholders = objectiveTypes.joinToString(",") { "?" }
        val attemptsByUid = mutableMapOf<String, MutableList<Attempt>>()
        db.rawQuery("SELECT id, question_uid, is_correct, session_id, mode, answered_at FROM attempts ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(1)
                attemptsByUid.getOrPut(uid) { mutableListOf() } += Attempt(
                    id = c.getLong(0),
                    questionUid = uid,
                    selected = emptySet(),
                    isCorrect = c.getInt(2) == 1,
                    elapsedMs = 0L,
                    sessionId = c.getString(3),
                    mode = c.getString(4),
                    answeredAt = c.getLong(5),
                )
            }
        }
        val appearanceCounts = mutableMapOf<String, Int>()
        db.rawQuery(
            "SELECT question_uid, COUNT(*) FROM (SELECT DISTINCT session_id, idx, question_uid FROM session_items) GROUP BY question_uid",
            null,
        ).use { c ->
            while (c.moveToNext()) appearanceCounts[c.getString(0)] = c.getInt(1)
        }
        val updates = mutableListOf<QuestionProgress>()
        db.rawQuery(
            """
            SELECT p.question_uid, p.attempts, p.correct_count, p.last_correct,
                   p.last_answered_at, p.total_time_ms
            FROM progress p
            INNER JOIN questions q ON q.uid = p.question_uid
            WHERE q.type IN ($placeholders)
            """.trimIndent(),
            objectiveTypes.toTypedArray(),
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0)
                val stored = QuestionProgress(
                    questionUid = uid,
                    attempts = c.getInt(1),
                    correctCount = c.getInt(2),
                    lastCorrect = c.getInt(3) == 1,
                    lastAnsweredAt = c.getLong(4),
                    totalTimeMs = c.getLong(5),
                )
                updates += QuestionIndexScorer.replayLegacyIndices(
                    progress = stored,
                    attempts = attemptsByUid[uid].orEmpty(),
                    appearanceCount = appearanceCounts[uid] ?: 0,
                )
            }
        }
        if (updates.isNotEmpty()) {
            db.beginTransaction()
            try {
                updates.forEach { progressToValues(it).let { values -> db.update("progress", values, "question_uid = ?", arrayOf(it.questionUid)) } }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        setMeta("question_index_version", "1")
    }

    /**
     * Replaces bundled default books with the packages in assets/default-bank, removes default
     * books that are no longer shipped, and preserves progress for unchanged question UIDs.
     */
    suspend fun seedDefaultBank() {
        val names = withContext(Dispatchers.IO) {
            context.assets.list("default-bank")
                ?.filter { it.endsWith(".json") }
                ?.sorted()
                .orEmpty()
        }
        // Parse and install one package at a time. Holding all three parsed
        // packages (including the full question banks and knowledge trees)
        // simultaneously doubled peak memory on large imports and could make
        // startup fail on memory-constrained devices.
        val shippedIds = names.map { name ->
            val pkg = withContext(Dispatchers.IO) {
                val raw = context.assets
                    .open("default-bank/$name")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                BookPackageParser.parse(raw, isDefault = true, source = "builtin")
            }
            installParsedPackageLocked(pkg, isDefault = true, source = "builtin", repoUrl = pkg.book.repoUrl)
            pkg.book.id
        }
        withContext(Dispatchers.IO) {
            val writable = db
            writable.beginTransaction()
            try {
                val placeholders = shippedIds.joinToString(",") { "?" }
                val obsolete = mutableListOf<String>()
                writable.rawQuery(
                    "SELECT id FROM books WHERE is_default = 1 AND id NOT IN ($placeholders)",
                    shippedIds.toTypedArray(),
                ).use { c ->
                    while (c.moveToNext()) obsolete += c.getString(0)
                }
                obsolete.forEach { writable.delete("books", "id = ?", arrayOf(it)) }
                shippedIds.forEachIndexed { index, bookId ->
                    val cv = ContentValues().apply { put("sort_order", index + 1) }
                    writable.update("books", cv, "id = ? AND is_default = 1", arrayOf(bookId))
                }
                cleanupOrphans(writable)
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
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
        withContext(Dispatchers.IO) {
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
                val order = existingOrder?.first ?: nextBookSortOrder(writable)
                val book = pkg.book.copy(
                    isDefault = isDefault,
                    source = source,
                    repoUrl = repoUrl ?: pkg.book.repoUrl,
                    sortOrder = order,
                )

                val bookValues = bookToValues(book)
                val updatedRows = writable.update("books", bookValues, "id = ?", arrayOf(book.id))
                if (updatedRows == 0) writable.insertOrThrow("books", null, bookValues)

                writable.delete("units", "book_id = ?", arrayOf(book.id))
                writable.delete("book_modules", "book_id = ?", arrayOf(book.id))
                writable.delete("knowledge_points", "book_id = ?", arrayOf(book.id))
                writable.delete("knowledge_directory", "book_id = ?", arrayOf(book.id))
                writable.delete("questions", "book_id = ?", arrayOf(book.id))

                pkg.modules.forEach { upsertModule(writable, it) }
                pkg.bookModules.forEach { bookModule ->
                    val cv = ContentValues().apply {
                        put("book_id", bookModule.bookId)
                        put("module_id", bookModule.moduleId)
                        put("title", bookModule.title)
                        put("description", bookModule.description)
                        put("ord", bookModule.order)
                    }
                    writable.insertWithOnConflict(
                        "book_modules",
                        null,
                        cv,
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }

                pkg.units.forEach { unit ->
                    val cv = ContentValues().apply {
                        put("book_id", unit.bookId)
                        put("id", unit.id)
                        put("title", unit.title)
                        put("ord", unit.order)
                        put("summary", unit.summary)
                        put("modules", JsonCodec.stringsToJson(unit.modules))
                        put("sections", JsonCodec.stringsToJson(unit.sections))
                        put("part_title", unit.part)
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
                        if (kp.unitId != null) put("unit_id", kp.unitId) else putNull("unit_id")
                        put("content", kp.content)
                        put("difficulty_index", kp.difficultyIndex)
                        put("path", JsonCodec.stringsToJson(kp.path))
                        put("importance", kp.importance)
                        put("priority", kp.priority)
                        put("key_points", JsonCodec.stringsToJson(kp.keyPoints))
                        put("source_excerpt", kp.sourceExcerpt)
                        put("related_knowledge_points", JsonCodec.stringsToJson(kp.relatedKnowledgePoints))
                    }
                    writable.insertWithOnConflict("knowledge_points", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }

                pkg.knowledgeDirectory.forEach { entry ->
                    val cv = ContentValues().apply {
                        put("uid", entry.uid)
                        put("book_id", entry.bookId)
                        put("local_id", entry.id)
                        put("source_id", entry.sourceId)
                        put("title", entry.title)
                        put("part_id", entry.partId)
                        put("part_title", entry.partTitle)
                        put("chapter_ids", JsonCodec.stringsToJson(entry.chapterIds))
                        put("chapter_titles", JsonCodec.stringsToJson(entry.chapterTitles))
                        put("section_titles", JsonCodec.stringsToJson(entry.sectionTitles))
                        put("level", entry.level)
                        put("summary", entry.summary)
                        put("key_points", JsonCodec.stringsToJson(entry.keyPoints))
                        put("common_confusions", JsonCodec.stringsToJson(entry.commonConfusions))
                        put("evidence_boundaries", entry.evidenceBoundaries)
                        put("details", JsonCodec.directoryDetailsToJson(entry.details))
                        put("atom_count", entry.atomCount)
                        put("sort_order", entry.order)
                        put("modules", JsonCodec.stringsToJson(entry.modules))
                    }
                    writable.insertWithOnConflict("knowledge_directory", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }

                pkg.questions.forEach { q ->
                    val cv = ContentValues().apply {
                        put("uid", q.uid)
                        put("book_id", q.bookId)
                        put("local_id", q.localId)
                        put("type", q.type.key)
                        put("stem", q.stem)
                        if (q.image != null) put("image", JsonCodec.imageToJson(q.image)) else putNull("image")
                        put("additional_images", JsonCodec.imagesToJson(q.additionalImages))
                        put("options", JsonCodec.optionsToJson(q.options))
                        put("answer", JsonCodec.stringSetToJson(q.answer))
                        put("difficulty", q.difficulty)
                        put("difficulty_index", q.difficultyIndex)
                        put("exam_types", JsonCodec.examTypesToJson(q.examTypes))
                        put("unit_id", q.unitId)
                        put("modules", JsonCodec.stringsToJson(q.modules))
                        put("knowledge_points", JsonCodec.stringsToJson(q.knowledgePoints))
                        put("explanation", JsonCodec.explanationToJson(q.explanation))
                        if (q.tip != null) put("tip", q.tip) else putNull("tip")
                        put("variant", q.variant)
                        put("reference_answer", q.referenceAnswer)
                        put("scoring_points", JsonCodec.stringsToJson(q.scoringPoints))
                        put("source_ref", q.sourceRef)
                        put("exam_source", q.examSource)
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
        db.execSQL("DELETE FROM session_items WHERE session_id NOT IN (SELECT id FROM sessions)")
        db.execSQL("DELETE FROM session_items WHERE question_uid NOT IN (SELECT uid FROM questions)")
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
        options: PracticeOptions = PracticeOptions(),
    ): PracticeSession? {
        val data = _data.value
        val filtered = PracticePlanner.filterQuestions(data, scope, today, options.examTypeFilter)
        if (filtered.isEmpty()) return null
        val endless = options.endless
        val selected: List<Question>
        val poolUids: List<String>
        if (endless) {
            selected = PracticePlanner.orderQuestionsByType(
                questions = filtered,
                shuffle = shuffle,
                seed = seed,
                data = data,
                options = options,
            )
            poolUids = selected.map { it.uid }
        } else {
            poolUids = emptyList()
            selected = PracticePlanner.selectQuestions(
                data = data,
                scope = scope,
                count = requestedCount,
                shuffle = shuffle,
                seed = seed,
                today = today,
                options = options,
            )
        }
        if (selected.isEmpty()) return null
        return insertSession(
            mode = scope.kind.name,
            title = scope.title,
            subtitle = scope.subtitle,
            questionUids = selected.map { it.uid },
            options = options.copy(endless = endless),
            poolUids = poolUids,
        )
    }

    suspend fun createSessionFromQuestions(
        mode: String,
        title: String,
        subtitle: String,
        questions: List<Question>,
        options: PracticeOptions,
        pool: List<Question> = emptyList(),
    ): PracticeSession? {
        if (questions.isEmpty()) return null
        return insertSession(
            mode = mode,
            title = title,
            subtitle = subtitle,
            questionUids = questions.map { it.uid },
            options = options,
            poolUids = if (options.endless) pool.map { it.uid }.ifEmpty { questions.map { it.uid } } else emptyList(),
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
        val current = _data.value
        val valid = wrongUids.filter { uid -> current.questionByUid(uid) != null }
        if (valid.isEmpty()) return null
        val orderedValid = PracticePlanner.orderQuestionsByType(
            questions = valid.mapNotNull(current::questionByUid),
            shuffle = false,
            seed = 0L,
        ).map { it.uid }
        return insertSession(
            mode = "REVIEW",
            title = "错题重练",
            subtitle = "来自「${source.title}」",
            questionUids = orderedValid,
            options = PracticeOptions(answerMode = com.arthistoryquiz.app.data.model.AnswerMode.IMMEDIATE, timerSeconds = 0, endless = false),
            poolUids = emptyList(),
        )
    }

    private suspend fun insertSession(
        mode: String,
        title: String,
        subtitle: String,
        questionUids: List<String>,
        options: PracticeOptions,
        poolUids: List<String>,
    ): PracticeSession = mutex.withLock {
        val now = System.currentTimeMillis()
        val timerSeconds = options.timerSeconds.coerceIn(0, 300)
        val displayMode = if (options.answerMode == com.arthistoryquiz.app.data.model.AnswerMode.DEFERRED) {
            options.displayMode
        } else {
            QuestionDisplayMode.ONE_PER_PAGE
        }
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
            answerMode = options.answerMode,
            timerSeconds = timerSeconds,
            endless = options.endless,
            poolUids = poolUids,
            autoNextOnSelect = options.autoNextOnSelect,
            totalTimeMinutes = options.totalTimeMinutes.coerceIn(0, 600),
            prioritizeUnseen = options.prioritizeUnseen,
            boostWrongQuestions = options.boostWrongQuestions,
            displayMode = displayMode,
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
                writable.insertOrThrow("sessions", null, sessionToValues(session))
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

    private fun sessionToValues(session: PracticeSession): ContentValues = ContentValues().apply {
        put("id", session.id)
        put("mode", session.mode)
        put("title", session.title)
        put("subtitle", session.subtitle)
        put("question_uids", JsonCodec.stringsToJson(session.questionUids))
        put("current_index", session.currentIndex)
        put("correct_count", session.correctCount)
        put("total", session.total)
        put("started_at", session.startedAt)
        if (session.finishedAt != null) put("finished_at", session.finishedAt) else putNull("finished_at")
        put("status", session.status)
        put("answer_mode", session.answerMode.name)
        put("timer_seconds", session.timerSeconds)
        put("endless", if (session.endless) 1 else 0)
        put("pool_uids", JsonCodec.stringsToJson(session.poolUids))
        put("auto_next_on_select", if (session.autoNextOnSelect) 1 else 0)
        put("total_time_minutes", session.totalTimeMinutes)
        put("prioritize_unseen", if (session.prioritizeUnseen) 1 else 0)
        put("boost_wrong_questions", if (session.boostWrongQuestions) 1 else 0)
        put("display_mode", session.displayMode.name)
    }

    suspend fun updateSessionIndex(sessionId: String, index: Int) {
        mutex.withLock {
            val current = _data.value
            val session = current.sessions.firstOrNull { it.id == sessionId } ?: return
            val safeIndex = index.coerceIn(0, (session.questionUids.size - 1).coerceAtLeast(0))
            if (session.currentIndex == safeIndex) return
            withContext(Dispatchers.IO) {
                val cv = ContentValues().apply { put("current_index", safeIndex) }
                db.update("sessions", cv, "id = ?", arrayOf(sessionId))
            }
            _data.value = _data.value.copy(
                sessions = _data.value.sessions.map { if (it.id == sessionId) it.copy(currentIndex = safeIndex) else it },
            )
        }
    }

    suspend fun recordQuestionAppearance(sessionId: String, index: Int, questionUid: String) {
        mutex.withLock {
            val current = _data.value
            val existing = current.itemOf(sessionId, index)
            if (existing?.appeared == true) return
            val question = current.questionByUid(questionUid)
            val isObjective = question?.type?.isObjective == true
            val previous = current.progress[questionUid] ?: QuestionProgress(questionUid)
            val updatedProgress = QuestionIndexScorer.applyAppearance(previous, isObjective)
            val item = existing?.copy(appeared = true) ?: SessionItem(
                sessionId = sessionId,
                index = index,
                questionUid = questionUid,
                status = ItemStatus.UNSEEN,
                appeared = true,
            )
            withContext(Dispatchers.IO) {
                val writable = db
                writable.beginTransaction()
                try {
                    if (isObjective) upsertProgress(writable, updatedProgress)
                    writable.insertWithOnConflict("session_items", null, sessionItemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
                    writable.setTransactionSuccessful()
                } finally {
                    writable.endTransaction()
                }
            }
            _data.value = current.copy(
                progress = if (isObjective) current.progress + (questionUid to updatedProgress) else current.progress,
                sessionItems = current.sessionItems.filterNot { it.sessionId == sessionId && it.index == index } + item,
            )
        }
    }

    suspend fun saveSessionDraft(sessionId: String, index: Int, questionUid: String, selected: Set<String>) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            val current = _data.value
            val existing = current.itemOf(sessionId, index)
            if (existing?.status == ItemStatus.ANSWERED) return
            val isObjective = current.questionByUid(questionUid)?.type?.isObjective == true
            val needsAppearance = isObjective && existing?.appeared != true
            val updatedProgress = if (needsAppearance) {
                QuestionIndexScorer.applyAppearance(
                    current.progress[questionUid] ?: QuestionProgress(questionUid),
                    isObjective = true,
                )
            } else {
                current.progress[questionUid]
            }
            val newItem = when {
                selected.isNotEmpty() -> SessionItem(
                    sessionId = sessionId,
                    index = index,
                    questionUid = questionUid,
                    selected = selected,
                    status = ItemStatus.DRAFT,
                    isCorrect = null,
                    elapsedMs = existing?.elapsedMs ?: 0L,
                    updatedAt = now,
                    appeared = true,
                )
                existing?.appeared == true -> existing.copy(
                    selected = emptySet(),
                    status = ItemStatus.UNSEEN,
                    isCorrect = null,
                    updatedAt = now,
                    appeared = true,
                )
                else -> null
            }
            withContext(Dispatchers.IO) {
                if (needsAppearance && updatedProgress != null) upsertProgress(db, updatedProgress)
                if (newItem == null) {
                    db.delete("session_items", "session_id = ? AND idx = ?", arrayOf(sessionId, index.toString()))
                } else {
                    db.insertWithOnConflict("session_items", null, sessionItemToValues(newItem), SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            val newItems = current.sessionItems.filterNot { it.sessionId == sessionId && it.index == index } + listOfNotNull(newItem)
            _data.value = current.copy(
                progress = if (needsAppearance && updatedProgress != null) {
                    current.progress + (questionUid to updatedProgress)
                } else {
                    current.progress
                },
                sessionItems = newItems,
            )
        }
    }

    suspend fun skipSessionQuestion(sessionId: String, index: Int, questionUid: String) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            val current = _data.value
            val existing = current.itemOf(sessionId, index)
            if (existing?.status == ItemStatus.ANSWERED) return
            val isObjective = current.questionByUid(questionUid)?.type?.isObjective == true
            val needsAppearance = isObjective && existing?.appeared != true
            val updatedProgress = if (needsAppearance) {
                QuestionIndexScorer.applyAppearance(
                    current.progress[questionUid] ?: QuestionProgress(questionUid),
                    isObjective = true,
                )
            } else {
                current.progress[questionUid]
            }
            val item = SessionItem(
                sessionId = sessionId,
                index = index,
                questionUid = questionUid,
                selected = emptySet(),
                status = ItemStatus.SKIPPED,
                isCorrect = null,
                elapsedMs = existing?.elapsedMs ?: 0L,
                updatedAt = now,
                appeared = existing?.appeared ?: true,
            )
            withContext(Dispatchers.IO) {
                if (needsAppearance && updatedProgress != null) upsertProgress(db, updatedProgress)
                db.insertWithOnConflict("session_items", null, sessionItemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
            }
            _data.value = current.copy(
                progress = if (needsAppearance && updatedProgress != null) {
                    current.progress + (questionUid to updatedProgress)
                } else {
                    current.progress
                },
                sessionItems = current.sessionItems.filterNot { it.sessionId == sessionId && it.index == index } + item,
            )
        }
    }

    private fun sessionItemToValues(item: SessionItem): ContentValues = ContentValues().apply {
        put("session_id", item.sessionId)
        put("idx", item.index)
        put("question_uid", item.questionUid)
        put("selected", JsonCodec.stringSetToJson(item.selected))
        put("status", item.status.key)
        if (item.isCorrect != null) put("is_correct", if (item.isCorrect) 1 else 0) else putNull("is_correct")
        put("elapsed_ms", item.elapsedMs)
        put("updated_at", item.updatedAt)
        put("appeared", if (item.appeared) 1 else 0)
    }

    private fun progressToValues(progress: QuestionProgress): ContentValues = ContentValues().apply {
        put("question_uid", progress.questionUid)
        put("attempts", progress.attempts)
        put("correct_count", progress.correctCount)
        put("last_correct", if (progress.lastCorrect == true) 1 else 0)
        put("last_answered_at", progress.lastAnsweredAt)
        put("total_time_ms", progress.totalTimeMs)
        put("appearance_index", progress.appearanceIndex)
        put("mistake_index", progress.mistakeIndex)
        put("unresolved_wrong_count", progress.unresolvedWrongCount)
    }

    private fun upsertProgress(writable: SQLiteDatabase, progress: QuestionProgress) {
        writable.insertWithOnConflict(
            "progress",
            null,
            progressToValues(progress),
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    /**
     * Persists one graded answer. [answerIndex] defaults to the question's position in the
     * session; session navigation is updated separately via [updateSessionIndex].
     */
    suspend fun recordAnswer(
        sessionId: String,
        questionUid: String,
        selected: Set<String>,
        isCorrect: Boolean,
        elapsedMs: Long,
        answeredAt: Long = System.currentTimeMillis(),
        answerIndex: Int = -1,
    ): Attempt? = mutex.withLock {
        val safeElapsed = elapsedMs.coerceIn(0L, 3_600_000L)
        val current = _data.value
        val session = current.sessions.firstOrNull { it.id == sessionId } ?: return@withLock null
        val idx = if (answerIndex >= 0) answerIndex else session.questionUids.indexOf(questionUid)
        val existingItem = if (idx >= 0) current.itemOf(sessionId, idx) else null
        val isObjective = current.questionByUid(questionUid)?.type?.isObjective == true
        val needsAppearance = isObjective && existingItem?.let {
            !it.appeared && it.status == ItemStatus.UNSEEN && !it.hasSelection
        } != false
        val baseProgress = current.progress[questionUid] ?: QuestionProgress(questionUid)
        val item = if (idx >= 0) SessionItem(
            sessionId = sessionId,
            index = idx,
            questionUid = questionUid,
            selected = selected,
            status = ItemStatus.ANSWERED,
            isCorrect = isCorrect,
            elapsedMs = safeElapsed,
            updatedAt = answeredAt,
            appeared = true,
        ) else null

        val persisted = withContext(Dispatchers.IO) {
            val writable = db
            var result = PersistedAttempt(-1L, baseProgress)
            writable.beginTransaction()
            try {
                result = applyAttemptAndProgress(
                    writable = writable,
                    session = session,
                    questionUid = questionUid,
                    selected = selected,
                    isCorrect = isCorrect,
                    elapsedMs = safeElapsed,
                    answeredAt = answeredAt,
                    previousProgress = baseProgress,
                    isObjective = isObjective,
                    applyAppearance = needsAppearance,
                )
                writable.update(
                    "sessions",
                    ContentValues().apply { put("correct_count", session.correctCount + if (isCorrect) 1 else 0) },
                    "id = ?",
                    arrayOf(sessionId),
                )
                if (item != null) {
                    writable.insertWithOnConflict("session_items", null, sessionItemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
            result
        }

        val attempt = Attempt(
            id = persisted.attemptId,
            questionUid = questionUid,
            selected = selected,
            isCorrect = isCorrect,
            elapsedMs = safeElapsed,
            sessionId = sessionId,
            mode = session.mode,
            answeredAt = answeredAt,
        )
        _data.value = current.copy(
            progress = current.progress + (questionUid to persisted.progress),
            attempts = current.attempts + attempt,
            sessions = current.sessions.map {
                if (it.id == sessionId) it.copy(correctCount = it.correctCount + if (isCorrect) 1 else 0) else it
            },
            sessionItems = if (item != null) current.sessionItems.filterNot { it.sessionId == sessionId && it.index == idx } + item else current.sessionItems,
        )
        attempt
    }

    /**
     * Marks a subjective question as reviewed after its reference answer is revealed.
     * Subjective review is not graded, so it updates only the session item and never
     * creates an accuracy attempt or changes objective question indices.
     */
    suspend fun recordSubjectiveReview(
        sessionId: String,
        questionUid: String,
        elapsedMs: Long,
        reviewedAt: Long = System.currentTimeMillis(),
        answerIndex: Int = -1,
    ): SessionItem? = mutex.withLock {
        val current = _data.value
        val session = current.sessions.firstOrNull { it.id == sessionId } ?: return@withLock null
        val question = current.questionByUid(questionUid) ?: return@withLock null
        if (question.type.isObjective) return@withLock null
        val idx = if (answerIndex >= 0) answerIndex else session.questionUids.indexOf(questionUid)
        if (idx < 0) return@withLock null
        val existing = current.itemOf(sessionId, idx)
        if (existing?.status == ItemStatus.ANSWERED) return@withLock existing
        val safeElapsed = elapsedMs.coerceIn(0L, 3_600_000L)
        val item = SessionItem(
            sessionId = sessionId,
            index = idx,
            questionUid = questionUid,
            selected = emptySet(),
            status = ItemStatus.ANSWERED,
            isCorrect = null,
            elapsedMs = safeElapsed,
            updatedAt = reviewedAt,
            appeared = true,
        )
        withContext(Dispatchers.IO) {
            db.insertWithOnConflict(
                "session_items",
                null,
                sessionItemToValues(item),
                SQLiteDatabase.CONFLICT_REPLACE,
            )
        }
        _data.value = current.copy(
            sessionItems = current.sessionItems.filterNot { it.sessionId == sessionId && it.index == idx } + item,
        )
        item
    }

    private data class PersistedAttempt(
        val attemptId: Long,
        val progress: QuestionProgress,
    )

    private fun applyAttemptAndProgress(
        writable: SQLiteDatabase,
        session: PracticeSession,
        questionUid: String,
        selected: Set<String>,
        isCorrect: Boolean,
        elapsedMs: Long,
        answeredAt: Long,
        previousProgress: QuestionProgress,
        isObjective: Boolean,
        applyAppearance: Boolean,
    ): PersistedAttempt {
        val attemptValues = ContentValues().apply {
            put("question_uid", questionUid)
            put("selected", JsonCodec.stringSetToJson(selected))
            put("is_correct", if (isCorrect) 1 else 0)
            put("elapsed_ms", elapsedMs)
            put("session_id", session.id)
            put("mode", session.mode)
            put("answered_at", answeredAt)
        }
        val id = writable.insertOrThrow("attempts", null, attemptValues)
        val afterAppearance = if (applyAppearance) {
            QuestionIndexScorer.applyAppearance(previousProgress, isObjective)
        } else {
            previousProgress
        }
        val indexed = QuestionIndexScorer.applyAnswer(afterAppearance, isCorrect, isObjective)
        val updated = indexed.copy(
            lastAnsweredAt = answeredAt,
            totalTimeMs = previousProgress.totalTimeMs + elapsedMs,
        )
        upsertProgress(writable, updated)
        return PersistedAttempt(id, updated)
    }

    /**
     * Grades every drafted answer of a deferred session in one transaction, records attempts and
     * progress, marks unanswered items as skipped, and completes the session.
     */
    suspend fun completeDeferredSession(sessionId: String): PracticeSession? {
        val result = mutex.withLock {
            val current = _data.value
            val session = current.sessions.firstOrNull { it.id == sessionId } ?: return@withLock null
            if (session.answerMode != com.arthistoryquiz.app.data.model.AnswerMode.DEFERRED) return@withLock null
            val items = current.itemsOfSession(sessionId).associateBy { it.index }
            val progressByUid = current.progress.toMutableMap()
            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                val writable = db
                writable.beginTransaction()
                try {
                    var correctCount = 0
                    val newItems = mutableListOf<SessionItem>()
                    session.questionUids.forEachIndexed { index, uid ->
                        val item = items[index]
                        val question = current.questionByUid(uid)
                        when {
                            item != null && item.status == ItemStatus.ANSWERED -> {
                                if (item.isCorrect == true) correctCount++
                                newItems += item
                            }
                            item != null && item.selected.isNotEmpty() && question != null -> {
                                val isCorrect = question.isSelectionCorrect(item.selected)
                                val elapsed = if (item.elapsedMs > 0) item.elapsedMs else 1200L
                                val previous = progressByUid[uid] ?: QuestionProgress(uid)
                                val persisted = applyAttemptAndProgress(
                                    writable = writable,
                                    session = session,
                                    questionUid = uid,
                                    selected = item.selected,
                                    isCorrect = isCorrect,
                                    elapsedMs = elapsed,
                                    answeredAt = now,
                                    previousProgress = previous,
                                    isObjective = question.type.isObjective,
                                    applyAppearance = !item.appeared,
                                )
                                progressByUid[uid] = persisted.progress
                                if (isCorrect) correctCount++
                                newItems += item.copy(
                                    status = ItemStatus.ANSWERED,
                                    isCorrect = isCorrect,
                                    elapsedMs = elapsed,
                                    updatedAt = now,
                                    appeared = true,
                                )
                            }
                            else -> {
                                newItems += SessionItem(
                                    sessionId = sessionId,
                                    index = index,
                                    questionUid = uid,
                                    selected = emptySet(),
                                    status = ItemStatus.SKIPPED,
                                    isCorrect = null,
                                    elapsedMs = 0L,
                                    updatedAt = now,
                                    appeared = item?.appeared ?: false,
                                )
                            }
                        }
                    }
                    newItems.forEach { writable.insertWithOnConflict("session_items", null, sessionItemToValues(it), SQLiteDatabase.CONFLICT_REPLACE) }
                    writable.update(
                        "sessions",
                        ContentValues().apply {
                            put("status", PracticeSession.STATUS_COMPLETED)
                            put("finished_at", now)
                            put("correct_count", correctCount)
                        },
                        "id = ?",
                        arrayOf(sessionId),
                    )
                    writable.setTransactionSuccessful()
                } finally {
                    writable.endTransaction()
                }
            }
            session.id
        }
        if (result != null) reloadFromDb()
        return _data.value.sessions.firstOrNull { it.id == result }
    }

    suspend fun appendEndlessQuestions(sessionId: String): Boolean = mutex.withLock {
        val current = _data.value
        val session = current.sessions.firstOrNull { it.id == sessionId } ?: return@withLock false
        if (!session.endless || session.poolUids.isEmpty()) return@withLock false
        val lastUid = session.questionUids.lastOrNull()
        val poolQuestions = session.poolUids.mapNotNull(current::questionByUid)
        var batch = PracticePlanner.orderQuestionsByType(
            questions = poolQuestions,
            shuffle = true,
            seed = System.nanoTime(),
            data = current,
            options = PracticeOptions(
                prioritizeUnseen = session.prioritizeUnseen,
                boostWrongQuestions = session.boostWrongQuestions,
            ),
        ).map { it.uid }
        if (batch.isEmpty()) batch = session.poolUids
        if (batch.size > 1 && batch.first() == lastUid) {
            batch = batch.drop(1) + batch.first()
        }
        val newUids = session.questionUids + batch
        val updated = session.copy(questionUids = newUids, total = newUids.size)
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply {
                put("question_uids", JsonCodec.stringsToJson(newUids))
                put("total", newUids.size)
            }
            db.update("sessions", cv, "id = ?", arrayOf(sessionId))
        }
        _data.value = current.copy(sessions = current.sessions.map { if (it.id == sessionId) updated else it })
        true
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
     * Called when leaving a session early. Sessions without any recorded activity are abandoned;
     * sessions with progress stay resumable.
     */
    suspend fun closeSession(sessionId: String) {
        mutex.withLock {
            val data = _data.value
            val session = data.sessions.firstOrNull { it.id == sessionId } ?: return
            if (session.status != PracticeSession.STATUS_ACTIVE) return
            val hasItems = data.itemsOfSession(sessionId).isNotEmpty()
            val hasProgress = hasItems || session.currentIndex > 0
            val newStatus = if (hasProgress) PracticeSession.STATUS_ACTIVE else PracticeSession.STATUS_ABANDONED
            if (newStatus == PracticeSession.STATUS_ABANDONED) {
                withContext(Dispatchers.IO) {
                    val cv = ContentValues().apply { put("status", newStatus) }
                    db.update("sessions", cv, "id = ?", arrayOf(sessionId))
                }
                _data.value = data.copy(
                    sessions = data.sessions.map { if (it.id == sessionId) it.copy(status = newStatus) else it },
                )
            }
        }
    }

    // endregion

    // region Favorites, data management & backup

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

    suspend fun pruneCompletedSessions(limit: Int) = mutex.withLock {
        if (limit < 0) return@withLock
        val completed = _data.value.sessions
            .filter { it.status == PracticeSession.STATUS_COMPLETED && it.finishedAt != null }
            .sortedByDescending { it.finishedAt ?: 0L }
        val removeIds = completed.drop(limit).map { it.id }
        if (removeIds.isEmpty()) return@withLock
        withContext(Dispatchers.IO) {
            val writable = db
            writable.beginTransaction()
            try {
                removeIds.forEach { writable.delete("sessions", "id = ?", arrayOf(it)) }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
        val removed = removeIds.toSet()
        val current = _data.value
        _data.value = current.copy(sessions = current.sessions.filterNot { it.id in removed })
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
                    writable.delete("session_items", null, null)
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
                sessionItems = emptyList(),
            )
        }
    }

    suspend fun resetQuestionIndices(bookIds: Set<String>): Int = mutex.withLock {
        if (bookIds.isEmpty()) return@withLock 0
        val current = _data.value
        val targets = current.questions.filter { it.bookId in bookIds && it.type.isObjective }
        if (targets.isEmpty()) return@withLock 0
        val uids = targets.map { it.uid }.toSet()
        withContext(Dispatchers.IO) {
            val writable = db
            writable.beginTransaction()
            try {
                targets.forEach { question ->
                    writable.execSQL(
                        """
                        UPDATE progress SET
                            appearance_index = ?,
                            mistake_index = ?,
                            unresolved_wrong_count = ?
                        WHERE question_uid = ?
                        """.trimIndent(),
                        arrayOf<Any>(
                            QuestionIndexScorer.INITIAL_APPEARANCE_INDEX,
                            QuestionIndexScorer.INITIAL_MISTAKE_INDEX,
                            0,
                            question.uid,
                        ),
                    )
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
        val updatedProgress = current.progress.mapValues { (uid, progress) ->
            if (uid in uids) {
                progress.copy(
                    appearanceIndex = QuestionIndexScorer.INITIAL_APPEARANCE_INDEX,
                    mistakeIndex = QuestionIndexScorer.INITIAL_MISTAKE_INDEX,
                    unresolvedWrongCount = 0,
                )
            } else {
                progress
            }
        }
        _data.value = current.copy(progress = updatedProgress)
        targets.size
    }

    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val current = _data.value
        val root = JSONObject()
        root.put("schema", "arthistory.learning-backup/4")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("appVersion", "0.2.0")
        root.put("books", JSONArray().apply {
            current.books.forEach { b ->
                put(
                    JSONObject()
                        .put("id", b.id)
                        .put("title", b.title)
                        .put("authors", JsonCodec.stringsToJson(b.authors))
                        .put("publisher", b.publisher)
                        .put("year", b.year),
                )
            }
        })
        root.put("progress", JSONArray().apply {
            current.progress.values.forEach { p ->
                put(
                    JSONObject()
                        .put("questionUid", p.questionUid)
                        .put("attempts", p.attempts)
                        .put("correctCount", p.correctCount)
                        .put("lastCorrect", p.lastCorrect)
                        .put("lastAnsweredAt", p.lastAnsweredAt)
                        .put("totalTimeMs", p.totalTimeMs)
                        .put("appearanceIndex", p.appearanceIndex)
                        .put("mistakeIndex", p.mistakeIndex)
                        .put("unresolvedWrongCount", p.unresolvedWrongCount),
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
        root.put("sessions", JSONArray().apply {
            current.sessions.forEach { s ->
                put(
                    JSONObject()
                        .put("id", s.id)
                        .put("mode", s.mode)
                        .put("title", s.title)
                        .put("subtitle", s.subtitle)
                        .put("questionUids", JSONArray(s.questionUids))
                        .put("currentIndex", s.currentIndex)
                        .put("correctCount", s.correctCount)
                        .put("total", s.total)
                        .put("startedAt", s.startedAt)
                        .put("finishedAt", s.finishedAt ?: JSONObject.NULL)
                        .put("status", s.status)
                        .put("answerMode", s.answerMode.name)
                        .put("timerSeconds", s.timerSeconds)
                        .put("endless", s.endless)
                        .put("poolUids", JSONArray(s.poolUids))
                        .put("autoNextOnSelect", s.autoNextOnSelect)
                        .put("totalTimeMinutes", s.totalTimeMinutes)
                        .put("prioritizeUnseen", s.prioritizeUnseen)
                        .put("boostWrongQuestions", s.boostWrongQuestions)
                        .put("displayMode", s.displayMode.key),
                )
            }
        })
        root.put("sessionItems", JSONArray().apply {
            current.sessionItems.forEach { item ->
                put(
                    JSONObject()
                        .put("sessionId", item.sessionId)
                        .put("index", item.index)
                        .put("questionUid", item.questionUid)
                        .put("selected", JSONArray(item.selected.toList()))
                        .put("status", item.status.key)
                        .put("isCorrect", item.isCorrect ?: JSONObject.NULL)
                        .put("elapsedMs", item.elapsedMs)
                        .put("updatedAt", item.updatedAt)
                        .put("appeared", item.appeared),
                )
            }
        })
        root.toString(2)
    }

    suspend fun importLearningBackup(payload: BackupPayload): BackupImportResult {
        val result = mutex.withLock {
            withContext(Dispatchers.IO) {
                val writable = db
                var importedProgress = 0
                var importedFavorites = 0
                var importedAttempts = 0
                var importedSessions = 0
                var skipped = 0
                writable.beginTransaction()
                try {
                    val questionTypes = mutableMapOf<String, QuestionType>()
                    writable.rawQuery("SELECT uid, type FROM questions", null).use { c ->
                        while (c.moveToNext()) {
                            val type = QuestionType.fromKey(c.getString(1)) ?: continue
                            questionTypes[c.getString(0)] = type
                        }
                    }
                    val validUids = questionTypes.keys
                    val attemptsByUid = payload.attempts.groupBy { it.questionUid }
                    val appearanceCounts = payload.sessionItems
                        .groupBy { it.questionUid }
                        .mapValues { (_, items) -> items.distinctBy { it.sessionId to it.index }.size }
                    val progressToImport = if (payload.version < 3) {
                        payload.progress.map { progress ->
                            if (questionTypes[progress.questionUid]?.isObjective == true) {
                                QuestionIndexScorer.replayLegacyIndices(
                                    progress = progress,
                                    attempts = attemptsByUid[progress.questionUid].orEmpty(),
                                    appearanceCount = appearanceCounts[progress.questionUid] ?: 0,
                                )
                            } else {
                                progress.copy(
                                    appearanceIndex = QuestionIndexScorer.INITIAL_APPEARANCE_INDEX,
                                    mistakeIndex = QuestionIndexScorer.INITIAL_MISTAKE_INDEX,
                                    unresolvedWrongCount = 0,
                                )
                            }
                        }
                    } else {
                        payload.progress
                    }
                    writable.delete("attempts", null, null)
                    writable.delete("progress", null, null)
                    writable.delete("favorites", null, null)
                    writable.delete("session_items", null, null)
                    writable.delete("sessions", null, null)

                    progressToImport.forEach { p ->
                        if (p.questionUid in validUids) {
                            val cv = ContentValues().apply {
                                put("question_uid", p.questionUid)
                                put("attempts", p.attempts)
                                put("correct_count", p.correctCount)
                                put("last_correct", if (p.lastCorrect == true) 1 else 0)
                                put("last_answered_at", p.lastAnsweredAt)
                                put("total_time_ms", p.totalTimeMs)
                                put("appearance_index", p.appearanceIndex.coerceIn(QuestionIndexScorer.MIN_APPEARANCE_INDEX, QuestionIndexScorer.INITIAL_APPEARANCE_INDEX))
                                put("mistake_index", p.mistakeIndex.coerceAtLeast(0))
                                put("unresolved_wrong_count", p.unresolvedWrongCount.coerceAtLeast(0))
                            }
                            writable.insertWithOnConflict("progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                            importedProgress++
                        } else skipped++
                    }
                    payload.favorites.forEach { (uid, createdAt) ->
                        if (uid in validUids) {
                            val cv = ContentValues().apply {
                                put("question_uid", uid)
                                put("created_at", createdAt)
                            }
                            writable.insertWithOnConflict("favorites", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                            importedFavorites++
                        } else skipped++
                    }
                    payload.attempts.forEach { a ->
                        if (a.questionUid in validUids) {
                            val cv = ContentValues().apply {
                                put("question_uid", a.questionUid)
                                put("selected", JsonCodec.stringSetToJson(a.selected))
                                put("is_correct", if (a.isCorrect) 1 else 0)
                                put("elapsed_ms", a.elapsedMs)
                                put("session_id", a.sessionId)
                                put("mode", a.mode)
                                put("answered_at", a.answeredAt)
                            }
                            writable.insert("attempts", null, cv)
                            importedAttempts++
                        } else skipped++
                    }
                    val itemsBySession = payload.sessionItems.groupBy { it.sessionId }
                    var firstActiveKept = false
                    payload.sessions.forEach { s ->
                        val validQuestions = s.questionUids.filter { it in validUids }
                        if (validQuestions.isEmpty() || validQuestions.size != s.questionUids.size) {
                            skipped++
                            return@forEach
                        }
                        var status = s.status
                        if (status == PracticeSession.STATUS_ACTIVE) {
                            if (firstActiveKept) status = PracticeSession.STATUS_ABANDONED else firstActiveKept = true
                        }
                        val safeSession = s.copy(
                            status = status,
                            total = s.questionUids.size,
                            currentIndex = s.currentIndex.coerceIn(0, (s.questionUids.size - 1).coerceAtLeast(0)),
                        )
                        writable.insertWithOnConflict("sessions", null, sessionToValues(safeSession), SQLiteDatabase.CONFLICT_REPLACE)
                        var itemsAdded = 0
                        itemsBySession[s.id].orEmpty().forEach { item ->
                            if (item.index in s.questionUids.indices && item.questionUid in validUids) {
                                writable.insertWithOnConflict("session_items", null, sessionItemToValues(item.copy(sessionId = s.id)), SQLiteDatabase.CONFLICT_REPLACE)
                                itemsAdded++
                            }
                        }
                        importedSessions++
                    }
                    cleanupOrphans(writable)
                    writable.setTransactionSuccessful()
                } finally {
                    writable.endTransaction()
                }
                BackupImportResult(
                    importedProgress = importedProgress,
                    importedFavorites = importedFavorites,
                    importedAttempts = importedAttempts,
                    importedSessions = importedSessions,
                    skippedRecords = skipped,
                )
            }
        }
        reloadFromDb()
        return result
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

        val bookModules = mutableListOf<BookModule>()
        readable.query(
            "book_modules",
            null,
            null,
            null,
            null,
            null,
            "book_id ASC, ord ASC, module_id ASC",
        ).use { c ->
            while (c.moveToNext()) {
                bookModules += BookModule(
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    moduleId = c.getString(c.getColumnIndexOrThrow("module_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    description = c.getString(c.getColumnIndexOrThrow("description")),
                    order = c.getInt(c.getColumnIndexOrThrow("ord")),
                )
            }
        }

        val units = mutableListOf<BookUnit>()
        readable.query("units", null, null, null, null, null, "ord ASC, id ASC").use { c ->
            while (c.moveToNext()) {
                val sectionCol = c.getColumnIndexOrThrow("sections")
                val partCol = c.getColumnIndexOrThrow("part_title")
                units += BookUnit(
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    order = c.getInt(c.getColumnIndexOrThrow("ord")),
                    summary = c.getString(c.getColumnIndexOrThrow("summary")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                    sections = JsonCodec.stringsFromJson(if (c.isNull(sectionCol)) null else c.getString(sectionCol)),
                    part = if (c.isNull(partCol)) "" else c.getString(partCol),
                )
            }
        }
        val sortedUnits = units.sortedWith(compareBy({ bookOrder[it.bookId] ?: Int.MAX_VALUE }, { it.order }, { it.id }))

        val knowledgePoints = mutableListOf<KnowledgePoint>()
        readable.query("knowledge_points", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val unitCol = c.getColumnIndexOrThrow("unit_id")
                knowledgePoints += KnowledgePoint(
                    uid = c.getString(c.getColumnIndexOrThrow("uid")),
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    id = c.getString(c.getColumnIndexOrThrow("local_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    summary = c.getString(c.getColumnIndexOrThrow("summary")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                    keywords = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("keywords"))),
                    unitId = if (c.isNull(unitCol)) null else c.getString(unitCol),
                    content = c.getString(c.getColumnIndexOrThrow("content")),
                    difficultyIndex = c.getInt(c.getColumnIndexOrThrow("difficulty_index")),
                    path = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("path"))),
                    importance = c.getString(c.getColumnIndexOrThrow("importance")),
                    priority = c.getInt(c.getColumnIndexOrThrow("priority")),
                    keyPoints = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("key_points"))),
                    sourceExcerpt = c.getString(c.getColumnIndexOrThrow("source_excerpt")),
                    relatedKnowledgePoints = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("related_knowledge_points"))),
                )
            }
        }

        val knowledgeDirectory = mutableListOf<KnowledgeDirectoryEntry>()
        readable.query(
            "knowledge_directory",
            null,
            null,
            null,
            null,
            null,
            "book_id ASC, sort_order ASC, local_id ASC",
        ).use { c ->
            while (c.moveToNext()) {
                knowledgeDirectory += KnowledgeDirectoryEntry(
                    uid = c.getString(c.getColumnIndexOrThrow("uid")),
                    bookId = c.getString(c.getColumnIndexOrThrow("book_id")),
                    id = c.getString(c.getColumnIndexOrThrow("local_id")),
                    sourceId = c.getString(c.getColumnIndexOrThrow("source_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    partId = c.getString(c.getColumnIndexOrThrow("part_id")),
                    partTitle = c.getString(c.getColumnIndexOrThrow("part_title")),
                    chapterIds = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("chapter_ids"))),
                    chapterTitles = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("chapter_titles"))),
                    sectionTitles = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("section_titles"))),
                    level = c.getString(c.getColumnIndexOrThrow("level")),
                    summary = c.getString(c.getColumnIndexOrThrow("summary")),
                    keyPoints = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("key_points"))),
                    commonConfusions = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("common_confusions"))),
                    evidenceBoundaries = c.getString(c.getColumnIndexOrThrow("evidence_boundaries")),
                    details = JsonCodec.directoryDetailsFromJson(c.getString(c.getColumnIndexOrThrow("details"))),
                    atomCount = c.getInt(c.getColumnIndexOrThrow("atom_count")),
                    order = c.getInt(c.getColumnIndexOrThrow("sort_order")),
                    modules = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("modules"))),
                )
            }
        }

        val questions = mutableListOf<Question>()
        readable.query("questions", null, null, null, null, null, "rowid ASC").use { c ->
            val uidIdx = c.getColumnIndexOrThrow("uid")
            val bookIdIdx = c.getColumnIndexOrThrow("book_id")
            val localIdIdx = c.getColumnIndexOrThrow("local_id")
            val typeIdx = c.getColumnIndexOrThrow("type")
            val stemIdx = c.getColumnIndexOrThrow("stem")
            val imageIdx = c.getColumnIndexOrThrow("image")
            val additionalImagesIdx = c.getColumnIndexOrThrow("additional_images")
            val optionsIdx = c.getColumnIndexOrThrow("options")
            val answerIdx = c.getColumnIndexOrThrow("answer")
            val difficultyIdx = c.getColumnIndexOrThrow("difficulty")
            val examTypesIdx = c.getColumnIndexOrThrow("exam_types")
            val unitIdIdx = c.getColumnIndexOrThrow("unit_id")
            val modulesIdx = c.getColumnIndexOrThrow("modules")
            val knowledgePointsIdx = c.getColumnIndexOrThrow("knowledge_points")
            val explanationIdx = c.getColumnIndexOrThrow("explanation")
            val tipIdx = c.getColumnIndexOrThrow("tip")
            val difficultyIndexIdx = c.getColumnIndexOrThrow("difficulty_index")
            val variantIdx = c.getColumnIndexOrThrow("variant")
            val referenceAnswerIdx = c.getColumnIndexOrThrow("reference_answer")
            val scoringPointsIdx = c.getColumnIndexOrThrow("scoring_points")
            val sourceRefIdx = c.getColumnIndexOrThrow("source_ref")
            val examSourceIdx = c.getColumnIndexOrThrow("exam_source")
            while (c.moveToNext()) {
                val type = QuestionType.fromKey(c.getString(typeIdx)) ?: continue
                questions += Question(
                    uid = c.getString(uidIdx),
                    bookId = c.getString(bookIdIdx),
                    localId = c.getString(localIdIdx),
                    type = type,
                    stem = c.getString(stemIdx),
                    image = if (c.isNull(imageIdx)) null else JsonCodec.imageFromJson(c.getString(imageIdx)),
                    additionalImages = JsonCodec.imagesFromJson(c.getString(additionalImagesIdx)),
                    options = JsonCodec.optionsFromJson(c.getString(optionsIdx)),
                    answer = JsonCodec.stringSetFromJson(c.getString(answerIdx)),
                    difficulty = c.getInt(difficultyIdx),
                    examTypes = JsonCodec.examTypesFromJson(c.getString(examTypesIdx)),
                    unitId = c.getString(unitIdIdx),
                    modules = JsonCodec.stringsFromJson(c.getString(modulesIdx)),
                    knowledgePoints = JsonCodec.stringsFromJson(c.getString(knowledgePointsIdx)),
                    explanation = JsonCodec.explanationFromJson(c.getString(explanationIdx)),
                    tip = if (c.isNull(tipIdx)) null else c.getString(tipIdx),
                    difficultyIndex = c.getInt(difficultyIndexIdx),
                    variant = c.getString(variantIdx),
                    referenceAnswer = c.getString(referenceAnswerIdx),
                    scoringPoints = JsonCodec.stringsFromJson(c.getString(scoringPointsIdx)),
                    sourceRef = c.getString(sourceRefIdx),
                    examSource = c.getString(examSourceIdx),
                )
            }
        }
        val sortedQuestions = questions.sortedBy { bookOrder[it.bookId] ?: Int.MAX_VALUE }

        val progress = mutableMapOf<String, QuestionProgress>()
        readable.query("progress", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val attempts = c.getInt(c.getColumnIndexOrThrow("attempts"))
                val p = QuestionProgress(
                    questionUid = c.getString(c.getColumnIndexOrThrow("question_uid")),
                    attempts = attempts,
                    correctCount = c.getInt(c.getColumnIndexOrThrow("correct_count")),
                    lastCorrect = if (attempts == 0) null else c.getInt(c.getColumnIndexOrThrow("last_correct")) == 1,
                    lastAnsweredAt = c.getLong(c.getColumnIndexOrThrow("last_answered_at")),
                    totalTimeMs = c.getLong(c.getColumnIndexOrThrow("total_time_ms")),
                    appearanceIndex = c.getInt(c.getColumnIndexOrThrow("appearance_index")),
                    mistakeIndex = c.getInt(c.getColumnIndexOrThrow("mistake_index")),
                    unresolvedWrongCount = c.getInt(c.getColumnIndexOrThrow("unresolved_wrong_count")),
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
                    answerMode = com.arthistoryquiz.app.data.model.AnswerMode.valueOf(
                        c.getString(c.getColumnIndexOrThrow("answer_mode")).takeIf { it in com.arthistoryquiz.app.data.model.AnswerMode.entries.map { m -> m.name } }
                            ?: "IMMEDIATE",
                    ),
                    timerSeconds = c.getInt(c.getColumnIndexOrThrow("timer_seconds")),
                    endless = c.getInt(c.getColumnIndexOrThrow("endless")) == 1,
                    poolUids = JsonCodec.stringsFromJson(c.getString(c.getColumnIndexOrThrow("pool_uids"))),
                    autoNextOnSelect = c.getInt(c.getColumnIndexOrThrow("auto_next_on_select")) == 1,
                    totalTimeMinutes = c.getInt(c.getColumnIndexOrThrow("total_time_minutes")),
                    prioritizeUnseen = c.getInt(c.getColumnIndexOrThrow("prioritize_unseen")) == 1,
                    boostWrongQuestions = c.getInt(c.getColumnIndexOrThrow("boost_wrong_questions")) == 1,
                    displayMode = QuestionDisplayMode.fromKey(c.getString(c.getColumnIndexOrThrow("display_mode"))),
                )
            }
        }

        val sessionItems = mutableListOf<SessionItem>()
        readable.query("session_items", null, null, null, null, null, "session_id ASC, idx ASC").use { c ->
            while (c.moveToNext()) {
                val correctIdx = c.getColumnIndexOrThrow("is_correct")
                sessionItems += SessionItem(
                    sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
                    index = c.getInt(c.getColumnIndexOrThrow("idx")),
                    questionUid = c.getString(c.getColumnIndexOrThrow("question_uid")),
                    selected = JsonCodec.stringSetFromJson(c.getString(c.getColumnIndexOrThrow("selected"))),
                    status = ItemStatus.fromKey(c.getString(c.getColumnIndexOrThrow("status"))),
                    isCorrect = if (c.isNull(correctIdx)) null else c.getInt(correctIdx) == 1,
                    elapsedMs = c.getLong(c.getColumnIndexOrThrow("elapsed_ms")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at")),
                    appeared = c.getInt(c.getColumnIndexOrThrow("appeared")) == 1,
                )
            }
        }

        return BankData(
            books = books,
            units = sortedUnits,
            modules = modules,
            bookModules = bookModules,
            knowledgePoints = knowledgePoints,
            knowledgeDirectory = knowledgeDirectory,
            questions = sortedQuestions,
            progress = progress,
            favorites = favorites,
            favoriteTimes = favoriteTimes,
            attempts = attempts,
            sessions = sessions,
            sessionItems = sessionItems,
        )
    }

    private fun Cursor.toBook(): Book {
        val coverIdx = getColumnIndexOrThrow("cover_image")
        return Book(
            id = getString(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            subtitle = getString(getColumnIndexOrThrow("subtitle")),
            bankType = getString(getColumnIndexOrThrow("bank_type")),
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
            coverImage = if (isNull(coverIdx)) null else getString(coverIdx),
            category = getString(getColumnIndexOrThrow("category")),
            isbn = getString(getColumnIndexOrThrow("isbn")),
            updatedAt = getString(getColumnIndexOrThrow("updated_at")),
            edition = getString(getColumnIndexOrThrow("edition")),
            seriesId = getString(getColumnIndexOrThrow("series_id")),
        )
    }

    private fun bookToValues(book: Book): ContentValues = ContentValues().apply {
        put("id", book.id)
        put("title", book.title)
        put("subtitle", book.subtitle)
        put("bank_type", book.bankType)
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
        if (book.coverImage != null) put("cover_image", book.coverImage) else putNull("cover_image")
        put("category", book.category)
        put("isbn", book.isbn)
        put("updated_at", book.updatedAt)
        put("edition", book.edition)
        put("series_id", book.seriesId)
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
        const val BUILTIN_BANK_VERSION = "24"
    }
}
