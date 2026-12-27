package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import java.time.LocalDate
import kotlin.random.Random
import kotlin.math.ln

object PracticePlanner {
    val defaultTypeOrder: List<QuestionType> = QuestionType.entries.toList()

    fun filterQuestions(
        data: BankData,
        scope: PracticeScope,
        today: LocalDate = LocalDate.now(),
        examTypeFilter: Set<ExamType> = emptySet(),
    ): List<Question> {
        val scoped = when (scope.kind) {
            ScopeKind.DAILY -> data.questionsOfType(QuestionType.SINGLE)
            ScopeKind.EXAM -> ExamType.fromKey(scope.id)?.let(data::questionsOfExam).orEmpty()
            ScopeKind.SINGLE -> data.questionsOfType(QuestionType.SINGLE)
            ScopeKind.OBJECTIVE -> data.questions.filter { it.type.isObjective }
            ScopeKind.SUBJECTIVE -> data.questions.filter { !it.type.isObjective }
            ScopeKind.BOOK -> data.questionsOfBook(scope.id)
            ScopeKind.UNIT -> data.questionsOfUnit(scope.id, scope.secondaryId.orEmpty())
            ScopeKind.MODULE -> data.questionsOfModule(scope.id).filter { question ->
                scope.secondaryId.isNullOrBlank() || question.bookId == scope.secondaryId
            }
            ScopeKind.RANDOM -> data.questions
            ScopeKind.WRONG -> data.questions
                .filter { data.progress[it.uid]?.isWrong == true }
                .sortedByDescending { data.progress[it.uid]?.lastAnsweredAt ?: 0L }
            ScopeKind.FAVORITES -> data.questions
                .filter { it.uid in data.favorites }
                .sortedByDescending { data.favoriteTimes[it.uid] ?: 0L }
            ScopeKind.CUSTOM -> data.questions
        }
        if (examTypeFilter.isEmpty()) return scoped
        return scoped.filter { question -> question.examTypes.any { it in examTypeFilter } }
    }

    fun countQuestions(
        data: BankData,
        scope: PracticeScope,
        today: LocalDate = LocalDate.now(),
        examTypeFilter: Set<ExamType> = emptySet(),
    ): Int = filterQuestions(data, scope, today, examTypeFilter).size

    fun selectQuestions(
        data: BankData,
        scope: PracticeScope,
        count: Int?,
        shuffle: Boolean,
        seed: Long,
        today: LocalDate = LocalDate.now(),
        options: PracticeOptions = PracticeOptions(),
    ): List<Question> {
        val filtered = filterQuestions(data, scope, today, options.examTypeFilter)
        if (filtered.isEmpty()) return emptyList()
        val grouped = defaultTypeOrder.map { type ->
            val ofType = filtered.filter { it.type == type }
            val ordered = orderWithinType(
                data = data,
                questions = ofType,
                shuffle = shuffle,
                seed = seed + type.ordinal * 7919L,
                options = options,
            )
            type to ordered
        }.filter { (_, items) -> items.isNotEmpty() }
        val requestedCount = count ?: 0
        if (requestedCount <= 0 || requestedCount >= filtered.size) {
            return grouped.flatMap { (_, items) -> items }
        }
        val quotas = mutableMapOf<QuestionType, Int>()
        var remaining = requestedCount
        if (requestedCount >= grouped.size) {
            grouped.forEach { (type, _) ->
                quotas[type] = 1
                remaining--
            }
        }
        while (remaining > 0) {
            var progressed = false
            grouped.forEach { (type, items) ->
                val used = quotas[type] ?: 0
                if (remaining > 0 && used < items.size) {
                    quotas[type] = used + 1
                    remaining--
                    progressed = true
                }
            }
            if (!progressed) break
        }
        return grouped.flatMap { (type, items) ->
            items.take(quotas[type] ?: 0)
        }
    }

    fun orderQuestionsByType(
        questions: List<Question>,
        shuffle: Boolean,
        seed: Long,
        data: BankData? = null,
        options: PracticeOptions = PracticeOptions(),
    ): List<Question> = defaultTypeOrder.flatMap { type ->
        val ofType = questions.filter { it.type == type }
        if (data != null) {
            orderWithinType(
                data = data,
                questions = ofType,
                shuffle = shuffle,
                seed = seed + type.ordinal * 7919L,
                options = options,
            )
        } else if (shuffle) {
            ofType.shuffled(Random(seed + type.ordinal * 7919L))
        } else {
            ofType
        }
    }

    private fun orderWithinType(
        data: BankData,
        questions: List<Question>,
        shuffle: Boolean,
        seed: Long,
        options: PracticeOptions,
    ): List<Question> {
        if (questions.size <= 1) return questions
        if (!shuffle) return questions
        val random = Random(seed)
        if (!options.prioritizeUnseen && !options.boostWrongQuestions) {
            return questions.shuffled(random)
        }
        return weightedShuffle(questions, data, random, options)
    }

    private fun weightedShuffle(
        questions: List<Question>,
        data: BankData,
        random: Random,
        options: PracticeOptions,
    ): List<Question> {
        if (questions.isEmpty()) return emptyList()
        return questions.map { question ->
            val progress = data.progress[question.uid]
            val weight = if (question.type.isObjective) {
                QuestionIndexScorer.combinedWeight(
                    progress = progress,
                    prioritizeUnseen = options.prioritizeUnseen,
                    boostWrongQuestions = options.boostWrongQuestions,
                )
            } else {
                1.0
            }
            val sample = random.nextDouble().coerceIn(1e-12, 1.0 - 1e-12)
            val key = -ln(sample) / weight.coerceAtLeast(1e-9)
            key to question
        }.sortedWith(
            compareBy<Pair<Double, Question>> { it.first }
                .thenBy { it.second.uid },
        ).map { it.second }
    }
}

enum class CustomScopeType(val label: String) {
    ALL("全部题库"),
    BOOKS("按书目 / 单元"),
    KNOWLEDGE_POINTS("按知识点"),
}

data class CustomPracticeSpec(
    val scopeType: CustomScopeType = CustomScopeType.ALL,
    val unitKeys: Set<String> = emptySet(),
    val knowledgePointKeys: Set<String> = emptySet(),
    val orderedTypes: List<QuestionType> = QuestionType.entries.toList(),
    val typeCounts: Map<QuestionType, Int> = emptyMap(),
    val endless: Boolean = false,
    val shuffleWithinType: Boolean = true,
    val examTypeFilter: Set<ExamType> = emptySet(),
)

object CustomPracticePlanner {

    fun filterScope(data: BankData, spec: CustomPracticeSpec): List<Question> {
        val scoped = when (spec.scopeType) {
            CustomScopeType.ALL -> data.questions
            CustomScopeType.BOOKS -> data.questions.filter { "${it.bookId}::${it.unitId}" in spec.unitKeys }
            CustomScopeType.KNOWLEDGE_POINTS -> data.questions.filter { q ->
                q.knowledgePoints.any { kp -> "${q.bookId}::$kp" in spec.knowledgePointKeys }
            }
        }
        if (spec.examTypeFilter.isEmpty()) return scoped
        return scoped.filter { question -> question.examTypes.any { it in spec.examTypeFilter } }
    }

    fun availableCounts(data: BankData, spec: CustomPracticeSpec): Map<QuestionType, Int> {
        val pool = filterScope(data, spec)
        return QuestionType.entries.associateWith { type -> pool.count { it.type == type } }
    }

    /**
     * Selects questions grouped by the requested type order. Inside each type the pool is
     * shuffled (or kept in source order). In endless mode type quotas are ignored and every
     * matching question is included.
     */
    fun buildQuestions(
        data: BankData,
        spec: CustomPracticeSpec,
        seed: Long = System.nanoTime(),
        options: PracticeOptions = PracticeOptions(),
    ): List<Question> {
        val pool = filterScope(data, spec)
        val result = mutableListOf<Question>()
        spec.orderedTypes.distinct().forEachIndexed { index, type ->
            val ofType = pool.filter { it.type == type }
            val ordered = PracticePlanner.orderQuestionsByType(
                questions = ofType,
                shuffle = spec.shuffleWithinType,
                seed = seed + index * 7919L,
                data = data,
                options = options,
            )
            if (spec.endless) {
                result += ordered
            } else {
                val count = (spec.typeCounts[type] ?: 0).coerceIn(0, ordered.size)
                result += ordered.take(count)
            }
        }
        return result
    }
}
