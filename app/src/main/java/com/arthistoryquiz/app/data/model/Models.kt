package com.arthistoryquiz.app.data.model

import java.time.LocalDate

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
        "碎片时间巩固基础，按章节与随机模式稳步积累。",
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
) {
    val isProcessed: Boolean
        get() = status == ItemStatus.ANSWERED || status == ItemStatus.SKIPPED
    val hasSelection: Boolean
        get() = selected.isNotEmpty()
}

enum class ScopeKind(val label: String) {
    EXAM("考试专项"),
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
    val timerSeconds: Int = 15,
    val endless: Boolean = false,
    val autoNextOnSelect: Boolean = false,
    val totalTimeMinutes: Int = 0,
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
) {
    val authorsText: String get() = authors.joinToString(" / ")
    val editionLine: String
        get() = listOf(publisher, year).filter { it.isNotBlank() }.joinToString(" · ")
}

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
) {
    val allImages: List<QuestionImage>
        get() = listOfNotNull(image) + additionalImages

    fun correctAnswerText(): String {
        if (referenceAnswer.isNotBlank()) return referenceAnswer
        val texts = options.filter { it.id in answer }.map { it.text }
        return texts.joinToString("；").ifBlank { answer.joinToString("、") }
    }

    val effectiveDifficulty: Int
        get() = if (difficultyIndex > 0) difficultyIndex else when (difficulty) {
            1 -> 30
            2 -> 60
            else -> 85
        }
}

data class QuestionProgress(
    val questionUid: String,
    val attempts: Int = 0,
    val correctCount: Int = 0,
    val lastCorrect: Boolean? = null,
    val lastAnsweredAt: Long = 0L,
    val totalTimeMs: Long = 0L,
) {
    val accuracy: Float get() = if (attempts == 0) 0f else correctCount.toFloat() / attempts
    val isWrong: Boolean get() = lastCorrect == false
    val isMastered: Boolean get() = lastCorrect == true && correctCount >= 2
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
    val timerSeconds: Int = 15,
    val endless: Boolean = false,
    val poolUids: List<String> = emptyList(),
    val autoNextOnSelect: Boolean = false,
    val totalTimeMinutes: Int = 0,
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
    val questions: List<Question> = emptyList(),
    val progress: Map<String, QuestionProgress> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val favoriteTimes: Map<String, Long> = emptyMap(),
    val attempts: List<Attempt> = emptyList(),
    val sessions: List<PracticeSession> = emptyList(),
    val sessionItems: List<SessionItem> = emptyList(),
) {
    val activeSession: PracticeSession?
        get() = sessions.firstOrNull { it.status == PracticeSession.STATUS_ACTIVE }

    fun bookById(id: String): Book? = books.firstOrNull { it.id == id }
    fun unitById(bookId: String, unitId: String): BookUnit? =
        units.firstOrNull { it.bookId == bookId && it.id == unitId }

    fun unitsOfBook(bookId: String): List<BookUnit> =
        units.filter { it.bookId == bookId }.sortedBy { it.order }

    fun questionsOfBook(bookId: String): List<Question> =
        questions.filter { it.bookId == bookId }

    fun questionsOfUnit(bookId: String, unitId: String): List<Question> =
        questions.filter { it.bookId == bookId && it.unitId == unitId }

    fun questionsOfModule(moduleId: String): List<Question> =
        questions.filter { moduleId in it.modules }

    fun moduleById(id: String): ArtModule? = modules.firstOrNull { it.id == id }

    fun moduleTitle(id: String): String = moduleById(id)?.title ?: id

    fun knowledgePointByLocalId(bookId: String, localId: String): KnowledgePoint? =
        knowledgePoints.firstOrNull { it.bookId == bookId && it.id == localId }

    fun knowledgePointsOfBook(bookId: String): List<KnowledgePoint> =
        knowledgePoints.filter { it.bookId == bookId }

    fun itemsOfSession(sessionId: String): List<SessionItem> =
        sessionItems.filter { it.sessionId == sessionId }.sortedBy { it.index }

    fun itemOf(sessionId: String, index: Int): SessionItem? =
        sessionItems.firstOrNull { it.sessionId == sessionId && it.index == index }

    fun sessionProcessedCount(sessionId: String): Int =
        sessionItems.count { it.sessionId == sessionId && it.isProcessed }

    fun sessionDraftOrAnsweredCount(sessionId: String): Int =
        sessionItems.count {
            it.sessionId == sessionId && (it.status == ItemStatus.ANSWERED || (it.status == ItemStatus.DRAFT && it.selected.isNotEmpty()))
        }

    fun questionByUid(uid: String): Question? = questions.firstOrNull { it.uid == uid }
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
    val dailyGoal: Int = 20,
    val autoNext: Boolean = false,
    val shuffleOptions: Boolean = true,
    val haptics: Boolean = true,
    val practiceFontScale: Float = 1f,
    val timerSeconds: Int = 0,
    val defaultAnswerMode: AnswerMode = AnswerMode.DEFERRED,
    val githubToken: String = "",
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
    RED("red", "朱砂红");

    companion object {
        fun fromKey(key: String?): AccentChoice = entries.firstOrNull { it.key == key } ?: BLUE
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
