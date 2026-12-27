package com.arthistoryquiz.app.data.model

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

enum class QuestionType(val key: String, val label: String) {
    SINGLE("single", "单选题"),
    MULTIPLE("multiple", "多选题"),
    TRUE_FALSE("true_false", "判断题"),
    FILL_BLANK("fill_blank", "填空题"),
    TERM_DEFINITION("term_definition", "名词解释"),
    SHORT_ANSWER("short_answer", "简答题"),
    ESSAY("essay", "论述题");

    val isChoice: Boolean get() = this == SINGLE || this == MULTIPLE || this == TRUE_FALSE
    val isObjective: Boolean get() = isChoice || this == FILL_BLANK

    companion object {
        fun fromKey(key: String): QuestionType? = entries.firstOrNull { it.key == key }
    }
}

enum class ExamType(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val isOpen: Boolean,
) {
    DAILY(
        "daily",
        "日常刷题",
        "日常",
        "全部书目随机抽取单选题，题量由设置页的日常刷题数量决定。",
        true,
    ),
    POSTGRADUATE(
        "postgraduate",
        "考研",
        "考研",
        "侧重美术史脉络、代表作品、风格流派与理论名词解释。",
        true,
    ),
    TEACHER_QUALIFICATION(
        "teacher_qualification",
        "教师资格考试",
        "教资",
        "覆盖美术学科知识、课程标准与核心素养。",
        false,
    ),
    TEACHER_RECRUITMENT(
        "teacher_recruitment",
        "美术教师招聘",
        "教招",
        "兼顾学科基础、课标理解与教学情境判断。",
        false,
    );

    companion object {
        fun fromKey(key: String): ExamType? = entries.firstOrNull { it.key == key }
    }
}

enum class AnswerMode(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    IMMEDIATE("immediate", "一题一解析", "即时解析", "选定后立即判分并显示答案与解析"),
    DEFERRED("deferred", "提交后解析", "提交后解析", "答题过程不显示对错，交卷后统一判分与回顾"),
    RECITE("recite", "背题模式", "背题模式", "直接显示正确答案、解析与图片说明，可前后翻阅");

    companion object {
        fun fromKey(key: String?): AnswerMode = entries.firstOrNull { it.key == key } ?: IMMEDIATE
    }
}

enum class QuestionDisplayMode(
    val key: String,
    val label: String,
    val description: String,
) {
    ONE_PER_PAGE("one_per_page", "一题一页", "每次展示一道题，适合集中作答与快速切换。"),
    ALL_PAGED("all_paged", "纵向全部展示", "每页纵向展示最多 50 题，超过后分页，适合整卷检查后再交卷。");

    companion object {
        fun fromKey(key: String?): QuestionDisplayMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: ONE_PER_PAGE
    }
}

enum class ItemStatus(val key: String) {
    UNSEEN("unseen"),
    DRAFT("draft"),
    ANSWERED("answered"),
    SKIPPED("skipped");

    companion object {
        fun fromKey(key: String?): ItemStatus = entries.firstOrNull { it.key == key } ?: UNSEEN
    }
}

data class SessionItem(
    val sessionId: String,
    val index: Int,
    val questionUid: String,
    val selected: Set<String> = emptySet(),
    val status: ItemStatus = ItemStatus.UNSEEN,
    val isCorrect: Boolean? = null,
    val elapsedMs: Long = 0L,
    val updatedAt: Long = 0L,
    val appeared: Boolean = false,
) {
    val isProcessed: Boolean
        get() = status == ItemStatus.ANSWERED || status == ItemStatus.SKIPPED
    val hasSelection: Boolean
        get() = selected.isNotEmpty()
}

enum class ScopeKind(val label: String) {
    DAILY("日常刷题"),
    EXAM("考试专项"),
    SINGLE("单选练习"),
    OBJECTIVE("客观题专项"),
    SUBJECTIVE("主观题专项"),
    BOOK("整书练习"),
    UNIT("章节单元"),
    MODULE("同模块联刷"),
    RANDOM("随机组卷"),
    WRONG("错题重做"),
    FAVORITES("收藏练习"),
    CUSTOM("自定义组卷"),
}

data class PracticeScope(
    val kind: ScopeKind,
    val id: String = "",
    val secondaryId: String? = null,
    val title: String,
    val subtitle: String = "",
){
    fun presetKey(): String = listOf(kind.name.lowercase(), id, secondaryId.orEmpty()).joinToString(":")
}

/**
 * Options shared by all practice entry points.
 */
data class PracticeOptions(
    val answerMode: AnswerMode = AnswerMode.IMMEDIATE,
    val timerSeconds: Int = 0,
    val endless: Boolean = false,
    val autoNextOnSelect: Boolean = false,
    val totalTimeMinutes: Int = 0,
    val prioritizeUnseen: Boolean = true,
    val boostWrongQuestions: Boolean = true,
    val displayMode: QuestionDisplayMode = QuestionDisplayMode.ONE_PER_PAGE,
    /**
     * Empty means no exam-type restriction. A non-empty set keeps only questions whose
     * multi-valued exam tags intersect this set. This is intentionally separate from
     * [Question.examSource], which records the concrete school/year provenance.
     */
    val examTypeFilter: Set<ExamType> = emptySet(),
)

data class PracticePreset(
    val count: Int? = 20,
    val shuffle: Boolean = true,
    val options: PracticeOptions = PracticeOptions(answerMode = AnswerMode.DEFERRED, timerSeconds = 0, totalTimeMinutes = 0),
)

data class Book(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val bankType: String = "",
    val authors: List<String> = emptyList(),
    val publisher: String = "",
    val year: String = "",
    val description: String = "",
    val colorFrom: Long = 0xFF1E5AA8,
    val colorTo: Long = 0xFF66A6FF,
    val isDefault: Boolean = false,
    val source: String = "builtin",
    val repoUrl: String? = null,
    val version: String? = null,
    val installedAt: Long = 0L,
    val sortOrder: Int = 0,
    val coverImage: String? = null,
    val category: String = "",
    val isbn: String = "",
    val updatedAt: String = "",
    val edition: String = "",
    val seriesId: String = "",
) {
    val authorsText: String get() = authors.joinToString(" / ")
    val editionLine: String
        get() = listOf(publisher, year, edition)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
    val seriesKey: String get() = seriesId.ifBlank { id }
}

fun cleanBookTitle(raw: String): String {
    val suffixes = listOf(
        "·标准题库",
        "·测试题库",
        "·AI题库",
        "·AI 题库",
        "·真题题库",
        "·官方题库",
    )
    return suffixes.firstOrNull { raw.endsWith(it) }
        ?.let { raw.removeSuffix(it).trim() }
        ?: raw.trim()
}

fun cleanLegacyBankMentions(raw: String): String =
    raw.replace("·标准题库", "")
        .replace("·测试题库", "")
        .replace("·AI题库", "")
        .replace("·AI 题库", "")
        .trim()

fun normalizeBankType(rawType: String, bookId: String, title: String): String {
    val normalized = rawType.trim().lowercase()
    return when {
        normalized in setOf("standard", "test", "ai", "mixed") -> normalized
        bookId.endsWith("-standard") || title.contains("标准题库") -> "standard"
        bookId.endsWith("-test") || title.contains("测试题库") -> "test"
        bookId.endsWith("-ai") || title.contains("AI题库") || title.contains("AI 题库") -> "ai"
        else -> ""
    }
}

val Book.displayTitle: String
    get() = cleanBookTitle(title)

fun bankLabelFor(rawType: String, bookId: String, title: String): String =
    when(normalizeBankType(rawType, bookId, title)) {
        "standard" -> "标准题库"
        "test" -> "测试题库"
        "ai" -> "AI题库"
        "mixed" -> "综合题库"
        else -> ""
    }

val Book.bankLabel: String
    get() = bankLabelFor(bankType, id, title)

data class BookUnit(
    val bookId: String,
    val id: String,
    val title: String,
    val order: Int = 0,
    val summary: String = "",
    val modules: List<String> = emptyList(),
    val sections: List<String> = emptyList(),
    val part: String = "",
)

data class ArtModule(
    val id: String,
    val title: String,
    val description: String = "",
    val order: Int = 0,
)

data class BookModule(
    val bookId: String,
    val moduleId: String,
    val title: String,
    val description: String = "",
    val order: Int = 0,
)

data class KnowledgePoint(
    val uid: String,
    val bookId: String,
    val id: String,
    val title: String,
    val summary: String = "",
    val modules: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val unitId: String? = null,
    val content: String = "",
    val difficultyIndex: Int = 0,
    val path: List<String> = emptyList(),
    val importance: String = "基础",
    val priority: Int = 1,
    val keyPoints: List<String> = emptyList(),
    val sourceExcerpt: String = "",
    val relatedKnowledgePoints: List<String> = emptyList(),
) {
    val effectiveDifficulty: Int get() = if (difficultyIndex > 0) difficultyIndex else 60
}

data class Citation(
    val bookId: String,
    val bookTitle: String = "",
    val unitId: String? = null,
    val locator: String = "",
    val note: String = "",
    val knowledgePointId: String? = null,
) {
    fun displayLocator(): String = locator.ifBlank { note }
}

data class ExplanationPoint(
    val text: String,
    val citations: List<Citation>,
)

data class KnowledgeDirectoryDetail(
    val title: String,
    val text: String,
)

data class KnowledgeDirectoryEntry(
    val uid: String,
    val bookId: String,
    val id: String,
    val sourceId: String = "",
    val title: String,
    val partId: String = "",
    val partTitle: String = "",
    val chapterIds: List<String> = emptyList(),
    val chapterTitles: List<String> = emptyList(),
    val sectionTitles: List<String> = emptyList(),
    val level: String = "",
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val commonConfusions: List<String> = emptyList(),
    val evidenceBoundaries: String = "",
    val details: List<KnowledgeDirectoryDetail> = emptyList(),
    val atomCount: Int = 0,
    val order: Int = 0,
    val modules: List<String> = emptyList(),
)

data class QuestionImage(
    val src: String,
    val alt: String = "",
    val caption: String = "",
    val credit: String = "",
    val sourceUrl: String = "",
)

data class QuestionOption(
    val id: String,
    val text: String,
    val analysis: String = "",
)

data class Question(
    val uid: String,
    val bookId: String,
    val localId: String,
    val type: QuestionType,
    val stem: String,
    val image: QuestionImage? = null,
    val additionalImages: List<QuestionImage> = emptyList(),
    val options: List<QuestionOption>,
    val answer: Set<String>,
    val difficulty: Int = 2,
    val examTypes: Set<ExamType> = emptySet(),
    val unitId: String,
    val modules: List<String> = emptyList(),
    val knowledgePoints: List<String> = emptyList(),
    val explanation: List<ExplanationPoint>,
    val tip: String? = null,
    val difficultyIndex: Int = 0,
    val variant: String = "standard",
    val referenceAnswer: String = "",
    val scoringPoints: List<String> = emptyList(),
    val sourceRef: String = "",
    val examSource: String = "",
) {
    val allImages: List<QuestionImage>
        get() = listOfNotNull(image) + additionalImages

    fun correctAnswerText(): String {
        if (referenceAnswer.isNotBlank()) return referenceAnswer
        val texts = options.filter { it.id in answer }.map { it.text }
        return texts.joinToString("；").ifBlank { answer.joinToString("、") }
    }

    fun isSelectionCorrect(selected: Set<String>): Boolean {
        if (type != QuestionType.FILL_BLANK) return selected == answer
        val input = normalizeFillText(selected.firstOrNull().orEmpty())
        if (input.isBlank()) return false
        val accepted = (listOf(referenceAnswer) + scoringPoints)
            .map(::normalizeFillText)
            .filter { it.isNotBlank() }
            .toSet()
        return input in accepted
    }

    val effectiveDifficulty: Int
        get() = if (difficultyIndex > 0) difficultyIndex else when (difficulty) {
            1 -> 30
            2 -> 60
            else -> 85
        }
}

private fun normalizeFillText(value: String): String {
    val normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
    return normalized.replace(fillNormalizationPattern, "")
}

private val fillNormalizationPattern = Regex("[\\s\\p{P}\\p{S}]+")

data class QuestionProgress(
    val questionUid: String,
    val attempts: Int = 0,
    val correctCount: Int = 0,
    val lastCorrect: Boolean? = null,
    val lastAnsweredAt: Long = 0L,
    val totalTimeMs: Long = 0L,
    val appearanceIndex: Int = 100,
    val mistakeIndex: Int = 0,
    val unresolvedWrongCount: Int = 0,
) {
    val accuracy: Float get() = if (attempts == 0) 0f else correctCount.toFloat() / attempts
    val isWrong: Boolean get() = lastCorrect == false
    val isMastered: Boolean get() = attempts > 0 && accuracy >= 0.85f && lastCorrect == true
}

data class Attempt(
    val id: Long,
    val questionUid: String,
    val selected: Set<String>,
    val isCorrect: Boolean,
    val elapsedMs: Long,
    val sessionId: String,
    val mode: String,
    val answeredAt: Long,
)

data class PracticeSession(
    val id: String,
    val mode: String,
    val title: String,
    val subtitle: String = "",
    val questionUids: List<String>,
    val currentIndex: Int = 0,
    val correctCount: Int = 0,
    val total: Int = 0,
    val startedAt: Long = 0L,
    val finishedAt: Long? = null,
    val status: String = STATUS_ACTIVE,
    val answerMode: AnswerMode = AnswerMode.IMMEDIATE,
    val timerSeconds: Int = 0,
    val endless: Boolean = false,
    val poolUids: List<String> = emptyList(),
    val autoNextOnSelect: Boolean = false,
    val totalTimeMinutes: Int = 0,
    val prioritizeUnseen: Boolean = true,
    val boostWrongQuestions: Boolean = true,
    val displayMode: QuestionDisplayMode = QuestionDisplayMode.ONE_PER_PAGE,
) {
    val answeredCount: Int get() = currentIndex.coerceAtMost(questionUids.size)
    val accuracy: Float get() = if (total == 0) 0f else correctCount.toFloat() / total

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_ABANDONED = "abandoned"
    }
}

data class BankData(
    val books: List<Book> = emptyList(),
    val units: List<BookUnit> = emptyList(),
    val modules: List<ArtModule> = emptyList(),
    val knowledgePoints: List<KnowledgePoint> = emptyList(),
    val knowledgeDirectory: List<KnowledgeDirectoryEntry> = emptyList(),
    val questions: List<Question> = emptyList(),
    val progress: Map<String, QuestionProgress> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val favoriteTimes: Map<String, Long> = emptyMap(),
    val attempts: List<Attempt> = emptyList(),
    val sessions: List<PracticeSession> = emptyList(),
    val sessionItems: List<SessionItem> = emptyList(),
    val bookModules: List<BookModule> = emptyList(),
) {
    private val booksById by lazy { books.associateBy(Book::id) }
    private val modulesById by lazy { modules.associateBy(ArtModule::id) }
    private val unitsByBook by lazy {
        units.groupBy(BookUnit::bookId).mapValues { (_, values) ->
            values.sortedBy(BookUnit::order)
        }
    }
    private val unitByBookAndId by lazy {
        units.associateBy { it.bookId to it.id }
    }
    private val bookModulesByBook by lazy {
        bookModules.groupBy(BookModule::bookId).mapValues { (_, values) ->
            values.sortedWith(compareBy(BookModule::order, BookModule::moduleId))
        }
    }
    private val bookModuleByKey by lazy {
        bookModules.associateBy { it.bookId to it.moduleId }
    }
    private val knowledgePointsByBook by lazy { knowledgePoints.groupBy(KnowledgePoint::bookId) }
    private val knowledgePointByKey by lazy {
        knowledgePoints.associateBy { it.bookId to it.id }
    }
    private val knowledgeDirectoryByBook by lazy {
        knowledgeDirectory.groupBy(KnowledgeDirectoryEntry::bookId).mapValues { (_, values) ->
            values.sortedBy(KnowledgeDirectoryEntry::order)
        }
    }
    private val questionsByBook by lazy { questions.groupBy(Question::bookId) }
    private val questionsByUnit by lazy {
        questions.groupBy { it.bookId to it.unitId }
    }
    private val questionsByType by lazy { questions.groupBy(Question::type) }
    private val questionsByExam by lazy {
        val grouped = ExamType.entries.associateWith { mutableListOf<Question>() }
        questions.forEach { question ->
            question.examTypes.forEach { exam -> grouped[exam]?.add(question) }
        }
        grouped.mapValues { (_, values) -> values.toList() }
    }
    private val questionsByModule by lazy {
        val grouped = mutableMapOf<String, MutableList<Question>>()
        questions.forEach { question ->
            question.modules.forEach { moduleId -> grouped.getOrPut(moduleId) { mutableListOf() } += question }
        }
        grouped.mapValues { (_, values) -> values.toList() }
    }
    private val questionsByBookModule by lazy {
        val grouped = mutableMapOf<Pair<String, String>, MutableList<Question>>()
        questions.forEach { question ->
            question.modules.forEach { moduleId ->
                grouped.getOrPut(question.bookId to moduleId) { mutableListOf() } += question
            }
        }
        grouped.mapValues { (_, values) -> values.toList() }
    }
    private val moduleIdsByBook by lazy {
        books.associate { book ->
            val ordered = linkedSetOf<String>()
            bookModulesByBook[book.id].orEmpty().forEach { ordered += it.moduleId }
            unitsByBook[book.id].orEmpty().forEach { ordered += it.modules }
            knowledgePointsByBook[book.id].orEmpty().forEach { ordered += it.modules }
            knowledgeDirectoryByBook[book.id].orEmpty().forEach { ordered += it.modules }
            questionsByBook[book.id].orEmpty().forEach { ordered += it.modules }
            book.id to ordered.toList()
        }
    }
    private val booksByModule by lazy {
        val grouped = mutableMapOf<String, MutableList<Book>>()
        moduleIdsByBook.forEach { (bookId, moduleIds) ->
            val book = booksById[bookId] ?: return@forEach
            moduleIds.forEach { moduleId -> grouped.getOrPut(moduleId) { mutableListOf() } += book }
        }
        grouped
    }
    private val knowledgeDirectoryByModule by lazy {
        val grouped = mutableMapOf<String, MutableList<KnowledgeDirectoryEntry>>()
        knowledgeDirectory.forEach { entry ->
            entry.modules.forEach { moduleId ->
                grouped.getOrPut(moduleId) { mutableListOf() } += entry
            }
        }
        grouped
    }
    private val knowledgePointsByModule by lazy {
        val grouped = mutableMapOf<String, MutableList<KnowledgePoint>>()
        knowledgePoints.forEach { point ->
            point.modules.forEach { moduleId ->
                grouped.getOrPut(moduleId) { mutableListOf() } += point
            }
        }
        grouped
    }
    private val sessionItemsBySession by lazy {
        sessionItems.groupBy(SessionItem::sessionId).mapValues { (_, values) ->
            values.sortedBy(SessionItem::index)
        }
    }
    private val sessionItemByKey by lazy {
        sessionItems.associateBy { it.sessionId to it.index }
    }
    private val questionsByUid by lazy { questions.associateBy(Question::uid) }

    val activeSession: PracticeSession?
        get() = sessions.firstOrNull { it.status == PracticeSession.STATUS_ACTIVE }

    fun bookById(id: String): Book? = booksById[id]
    fun unitById(bookId: String, unitId: String): BookUnit? =
        unitByBookAndId[bookId to unitId]

    fun unitsOfBook(bookId: String): List<BookUnit> =
        unitsByBook[bookId].orEmpty()

    fun questionsOfBook(bookId: String): List<Question> =
        questionsByBook[bookId].orEmpty()

    fun questionsOfUnit(bookId: String, unitId: String): List<Question> =
        questionsByUnit[bookId to unitId].orEmpty()

    fun questionsOfType(type: QuestionType): List<Question> =
        questionsByType[type].orEmpty()

    fun questionCountOfType(type: QuestionType): Int =
        questionsByType[type]?.size ?: 0

    fun questionsOfExam(exam: ExamType): List<Question> =
        questionsByExam[exam].orEmpty()

    fun questionsOfModule(moduleId: String): List<Question> =
        questionsByModule[moduleId].orEmpty()

    fun moduleById(id: String): ArtModule? = modulesById[id]

    fun moduleTitle(id: String): String = moduleById(id)?.title ?: id

    fun bookModulesOfBook(bookId: String): List<BookModule> =
        bookModulesByBook[bookId].orEmpty()

    fun bookModule(bookId: String, moduleId: String): BookModule? =
        bookModuleByKey[bookId to moduleId]

    fun moduleIdsOfBook(bookId: String): List<String> = moduleIdsByBook[bookId].orEmpty()

    fun questionsOfBookModule(bookId: String, moduleId: String): List<Question> =
        questionsByBookModule[bookId to moduleId].orEmpty()

    fun booksForModule(moduleId: String): List<Book> =
        booksByModule[moduleId].orEmpty()

    fun moduleSeriesKeys(moduleId: String): Set<String> =
        booksForModule(moduleId).map { it.seriesKey }.toSet()

    fun knowledgeTopicsOfModule(moduleId: String): List<KnowledgeDirectoryEntry> {
        val explicit = knowledgeDirectoryByModule[moduleId].orEmpty()
        if (explicit.isNotEmpty()) return explicit
        return knowledgeDirectory.filter { entry ->
            entry.chapterIds.any { chapterId ->
                unitByBookAndId[entry.bookId to chapterId]?.modules?.contains(moduleId) == true
            }
        }
    }

    fun knowledgeOverviewCountOfModule(moduleId: String): Int =
        knowledgeTopicsOfModule(moduleId).size.takeIf { it > 0 }
            ?: (knowledgePointsByModule[moduleId]?.size ?: 0)

    fun knowledgePointByLocalId(bookId: String, localId: String): KnowledgePoint? =
        knowledgePointByKey[bookId to localId]

    fun knowledgePointsOfBook(bookId: String): List<KnowledgePoint> =
        knowledgePointsByBook[bookId].orEmpty()

    fun knowledgeDirectoryOfBook(bookId: String): List<KnowledgeDirectoryEntry> =
        knowledgeDirectoryByBook[bookId].orEmpty()

    fun knowledgeOverviewCount(bookId: String): Int =
        knowledgeDirectoryOfBook(bookId).size.takeIf { it > 0 }
            ?: knowledgePointsOfBook(bookId).size

    fun itemsOfSession(sessionId: String): List<SessionItem> =
        sessionItemsBySession[sessionId].orEmpty()

    fun itemOf(sessionId: String, index: Int): SessionItem? =
        sessionItemByKey[sessionId to index]

    fun sessionProcessedCount(sessionId: String): Int =
        itemsOfSession(sessionId).count { it.isProcessed }

    fun sessionDraftOrAnsweredCount(sessionId: String): Int =
        itemsOfSession(sessionId).count {
            it.status == ItemStatus.ANSWERED || (it.status == ItemStatus.DRAFT && it.selected.isNotEmpty())
        }

    fun questionByUid(uid: String): Question? = questionsByUid[uid]
}

data class ImportedBookSummary(
    val bookId: String,
    val title: String,
    val questionCount: Int,
    val updated: Boolean,
)

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentKey: String = "blue",
    val customAccentHex: Int = 0x0088FF,
    val dailyGoal: Int = 20,
    val autoNext: Boolean = false,
    val shuffleOptions: Boolean = true,
    val haptics: Boolean = true,
    val practiceFontScale: Float = 1f,
    val timerSeconds: Int = 0,
    val defaultAnswerMode: AnswerMode = AnswerMode.DEFERRED,
    val githubBookRepos: List<String> = emptyList(),
    val dailyKnowledgeBookIds: Set<String> = emptySet(),
    val practicePresets: Map<String, PracticePreset> = emptyMap(),
    val historyLimit: Int = 20,
)

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AccentChoice(val key: String, val label: String) {
    BLUE("blue", "海湾蓝"),
    ORANGE("orange", "暖阳橙"),
    PURPLE("purple", "鸢尾紫"),
    GREEN("green", "松石绿"),
    RED("red", "朱砂红"),
    CUSTOM("custom", "自定义");

    val isCustom: Boolean get() = this == CUSTOM

    companion object {
        val presets: List<AccentChoice> get() = entries.filterNot { it.isCustom }

        fun fromKey(key: String?): AccentChoice = when {
            key?.startsWith("custom:") == true || key == CUSTOM.key -> CUSTOM
            else -> presets.firstOrNull { it.key == key } ?: BLUE
        }
    }
}

data class DayActivity(
    val date: LocalDate,
    val count: Int,
    val correct: Int,
)

data class LearningStats(
    val totalAttempts: Int = 0,
    val totalCorrect: Int = 0,
    val totalTimeMs: Long = 0L,
    val answeredDistinct: Int = 0,
    val masteredCount: Int = 0,
    val wrongCount: Int = 0,
    val favoriteCount: Int = 0,
    val todayCount: Int = 0,
    val todayCorrect: Int = 0,
    val streakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val weekly: List<DayActivity> = emptyList(),
) {
    val accuracy: Float get() = if (totalAttempts == 0) 0f else totalCorrect.toFloat() / totalAttempts
}
