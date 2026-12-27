package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.domain.DailyPracticePolicy
import com.arthistoryquiz.app.domain.PracticePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DailyPracticePolicyTest {

    @Test
    fun `daily bank is every single choice question across all books`() {
        val questions = listOf(
            question("b1::q1", "b1", QuestionType.SINGLE),
            question("b2::q1", "b2", QuestionType.SINGLE),
            question("b2::q2", "b2", QuestionType.MULTIPLE),
            question("b2::q3", "b2", QuestionType.TRUE_FALSE),
            question("b1::q4", "b1", QuestionType.ESSAY),
        )
        val filtered = PracticePlanner.filterQuestions(BankData(questions = questions), DailyPracticePolicy.scope())
        assertEquals(setOf("b1::q1", "b2::q1"), filtered.map { it.uid }.toSet())
    }

    @Test
    fun `daily practice uses fixed options and default count of twenty`() {
        val options = DailyPracticePolicy.options()
        assertEquals(AnswerMode.IMMEDIATE, options.answerMode)
        assertEquals(0, options.timerSeconds)
        assertEquals(0, options.totalTimeMinutes)
        assertFalse(options.endless)
        assertFalse(options.autoNextOnSelect)
        assertEquals(20, UserSettings().dailyGoal)
    }

    @Test
    fun `daily completion is true only for a completed session today`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val today = LocalDate.of(2026, 12, 21)
        fun millisAt(date: LocalDate, hour: Int): Long =
            date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

        val todayCompleted = PracticeSession(
            id = "today",
            mode = "DAILY",
            title = "日常刷题",
            questionUids = listOf("q"),
            status = PracticeSession.STATUS_COMPLETED,
            finishedAt = millisAt(today, 10),
        )
        val activeToday = todayCompleted.copy(id = "active", status = PracticeSession.STATUS_ACTIVE, finishedAt = null)
        val yesterday = todayCompleted.copy(id = "yesterday", finishedAt = millisAt(today.minusDays(1), 23))

        assertTrue(DailyPracticePolicy.isCompletedToday(listOf(todayCompleted), today, zone))
        assertFalse(DailyPracticePolicy.isCompletedToday(listOf(activeToday), today, zone))
        assertFalse(DailyPracticePolicy.isCompletedToday(listOf(yesterday), today, zone))
    }

    private fun question(uid: String, bookId: String, type: QuestionType): Question = Question(
        uid = uid,
        bookId = bookId,
        localId = uid.substringAfter("::"),
        type = type,
        stem = "stem-$uid",
        options = listOf(QuestionOption("A", "甲"), QuestionOption("B", "乙")),
        answer = setOf("A"),
        examTypes = emptySet(),
        unitId = "u1",
        modules = emptyList(),
        explanation = emptyList(),
    )
}
