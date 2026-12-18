package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import java.time.LocalDate
import kotlin.random.Random

object PracticePlanner {

    fun dailyQuestion(data: BankData, today: LocalDate): Question? {
        if (data.questions.isEmpty()) return null
        val withImage = data.questions.filter { it.image != null }
        val pool = withImage.ifEmpty { data.questions }
        val index = Math.floorMod(today.toEpochDay(), pool.size.toLong()).toInt()
        return pool[index]
    }

    fun filterQuestions(
        data: BankData,
        scope: PracticeScope,
        today: LocalDate = LocalDate.now(),
    ): List<Question> {
        return when (scope.kind) {
            ScopeKind.EXAM -> data.questions.filter { q -> q.examTypes.any { it.key == scope.id } }
            ScopeKind.BOOK -> data.questions.filter { it.bookId == scope.id }
            ScopeKind.UNIT -> data.questions.filter { it.bookId == scope.id && it.unitId == scope.secondaryId }
            ScopeKind.MODULE -> data.questions.filter { scope.id in it.modules }
            ScopeKind.RANDOM -> data.questions
            ScopeKind.WRONG -> data.questions
                .filter { data.progress[it.uid]?.isWrong == true }
                .sortedByDescending { data.progress[it.uid]?.lastAnsweredAt ?: 0L }
            ScopeKind.FAVORITES -> data.questions
                .filter { it.uid in data.favorites }
                .sortedByDescending { data.favoriteTimes[it.uid] ?: 0L }
            ScopeKind.DAILY -> listOfNotNull(dailyQuestion(data, today))
            ScopeKind.CUSTOM -> data.questions
        }
    }

    fun countQuestions(
        data: BankData,
        scope: PracticeScope,
        today: LocalDate = LocalDate.now(),
    ): Int = filterQuestions(data, scope, today).size

    fun selectQuestions(
        data: BankData,
        scope: PracticeScope,
        count: Int?,
        shuffle: Boolean,
        seed: Long,
        today: LocalDate = LocalDate.now(),
    ): List<Question> {
        val filtered = filterQuestions(data, scope, today)
        val ordered = when {
            scope.kind == ScopeKind.DAILY -> filtered
            shuffle -> filtered.shuffled(Random(seed))
            else -> filtered
        }
        return if (count != null && count > 0) ordered.take(count) else ordered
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
    val orderedTypes: List<QuestionType> = listOf(QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.TRUE_FALSE),
    val typeCounts: Map<QuestionType, Int> = emptyMap(),
    val endless: Boolean = false,
    val shuffleWithinType: Boolean = true,
)

object CustomPracticePlanner {

    fun filterScope(data: BankData, spec: CustomPracticeSpec): List<Question> = when (spec.scopeType) {
        CustomScopeType.ALL -> data.questions
        CustomScopeType.BOOKS -> data.questions.filter { "${it.bookId}::${it.unitId}" in spec.unitKeys }
        CustomScopeType.KNOWLEDGE_POINTS -> data.questions.filter { q ->
            q.knowledgePoints.any { kp -> "${q.bookId}::$kp" in spec.knowledgePointKeys }
        }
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
    ): List<Question> {
        val pool = filterScope(data, spec)
        val result = mutableListOf<Question>()
        spec.orderedTypes.distinct().forEachIndexed { index, type ->
            val ofType = pool.filter { it.type == type }
            val ordered = if (spec.shuffleWithinType) ofType.shuffled(Random(seed + index * 7919L)) else ofType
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
