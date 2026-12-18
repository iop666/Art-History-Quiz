package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.domain.PracticePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PracticePlannerTest {

    private val q1 = question("b1::q1", "b1", "u1", listOf("m-shared", "m-a"), setOf(ExamType.POSTGRADUATE), withImage = true)
    private val q2 = question("b1::q2", "b1", "u1", listOf("m-shared"), setOf(ExamType.POSTGRADUATE, ExamType.DAILY))
    private val q3 = question("b2::q1", "b2", "u1", listOf("m-shared", "m-b"), setOf(ExamType.TEACHER_QUALIFICATION, ExamType.DAILY))
    private val q4 = question("b2::q2", "b2", "u2", listOf("m-b"), setOf(ExamType.DAILY), withImage = true)
    private val q5 = question("b2::q3", "b2", "u2", emptyList(), setOf(ExamType.DAILY))
    private val data = BankData(
        books = listOf(Book("b1", "书一"), Book("b2", "书二")),
        units = listOf(
            BookUnit("b1", "u1", "第一单元", 1, modules = listOf("m-shared")),
            BookUnit("b2", "u1", "第一单元", 1, modules = listOf("m-shared")),
            BookUnit("b2", "u2", "第二单元", 2, modules = listOf("m-b")),
        ),
        questions = listOf(q1, q2, q3, q4, q5),
        progress = mapOf(
            q1.uid to QuestionProgress(q1.uid, 1, 0, lastCorrect = false, lastAnsweredAt = 100),
            q2.uid to QuestionProgress(q2.uid, 1, 1, lastCorrect = true, lastAnsweredAt = 200),
            q3.uid to QuestionProgress(q3.uid, 2, 0, lastCorrect = false, lastAnsweredAt = 300),
        ),
        favorites = setOf(q2.uid, q4.uid),
        favoriteTimes = mapOf(q2.uid to 50L, q4.uid to 90L),
    )

    @Test
    fun `exam scope selects only matching exam types`() {
        val scope = PracticeScope(ScopeKind.EXAM, ExamType.POSTGRADUATE.key, title = "考研")
        assertEquals(listOf(q1.uid, q2.uid), PracticePlanner.filterQuestions(data, scope).map { it.uid })
    }

    @Test
    fun `book and unit scopes filter by primary book and unit`() {
        assertEquals(listOf("b1::q1", "b1::q2"), PracticePlanner.filterQuestions(data, PracticeScope(ScopeKind.BOOK, "b1", title = "书一")).map { it.uid })
        assertEquals(
            listOf("b2::q2", "b2::q3"),
            PracticePlanner.filterQuestions(data, PracticeScope(ScopeKind.UNIT, "b2", secondaryId = "u2", title = "第二单元")).map { it.uid },
        )
    }

    @Test
    fun `module scope combines questions across books`() {
        val scope = PracticeScope(ScopeKind.MODULE, "m-shared", title = "共享模块")
        val filtered = PracticePlanner.filterQuestions(data, scope)
        assertEquals(setOf("b1::q1", "b1::q2", "b2::q1"), filtered.map { it.uid }.toSet())
        assertEquals(setOf("b1", "b2"), filtered.map { it.bookId }.toSet())
    }

    @Test
    fun `wrong scope keeps latest wrong answers sorted by time`() {
        val wrong = PracticePlanner.filterQuestions(data, PracticeScope(ScopeKind.WRONG, title = "错题"))
        assertEquals(listOf(q3.uid, q1.uid), wrong.map { it.uid })
    }

    @Test
    fun `favorites scope keeps favorite questions sorted by favorite time`() {
        val favorites = PracticePlanner.filterQuestions(data, PracticeScope(ScopeKind.FAVORITES, title = "收藏"))
        assertEquals(listOf(q4.uid, q2.uid), favorites.map { it.uid })
    }

    @Test
    fun `random scope shuffles deterministically for a seed and respects count`() {
        val scope = PracticeScope(ScopeKind.RANDOM, title = "随机")
        val first = PracticePlanner.selectQuestions(data, scope, count = 3, shuffle = true, seed = 42)
        val second = PracticePlanner.selectQuestions(data, scope, count = 3, shuffle = true, seed = 42)
        assertEquals(3, first.size)
        assertEquals(first.map { it.uid }, second.map { it.uid })
        val ordered = PracticePlanner.selectQuestions(data, scope, count = 2, shuffle = false, seed = 42)
        assertEquals(listOf(q1.uid, q2.uid), ordered.map { it.uid })
    }

    @Test
    fun `daily question is stable for a date and prefers artwork questions`() {
        val date = LocalDate.of(2026, 12, 18)
        val daily = PracticePlanner.dailyQuestion(data, date)!!
        assertEquals(daily.uid, PracticePlanner.dailyQuestion(data, date)!!.uid)
        assertEquals(true, daily.image != null)
        val scope = PracticeScope(ScopeKind.DAILY, title = "每日一题")
        assertEquals(listOf(daily.uid), PracticePlanner.selectQuestions(data, scope, count = 5, shuffle = true, seed = 1, today = date).map { it.uid })
        assertNull(PracticePlanner.dailyQuestion(data.copy(questions = emptyList()), date))
    }

    private fun question(
        uid: String,
        bookId: String,
        unitId: String,
        modules: List<String>,
        examTypes: Set<ExamType>,
        withImage: Boolean = false,
    ): Question = Question(
        uid = uid,
        bookId = bookId,
        localId = uid.substringAfter("::"),
        type = QuestionType.SINGLE,
        stem = "stem-$uid",
        image = if (withImage) QuestionImage(src = "asset://artworks/test.jpg") else null,
        options = listOf(QuestionOption("A", "a"), QuestionOption("B", "b")),
        answer = setOf("A"),
        examTypes = examTypes,
        unitId = unitId,
        modules = modules,
        explanation = emptyList(),
    )
}
