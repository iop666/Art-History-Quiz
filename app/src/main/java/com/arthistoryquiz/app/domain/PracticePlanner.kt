package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.Question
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
