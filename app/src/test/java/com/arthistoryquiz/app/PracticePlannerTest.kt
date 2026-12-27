package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.domain.CustomPracticePlanner
import com.arthistoryquiz.app.domain.CustomPracticeSpec
import com.arthistoryquiz.app.domain.CustomScopeType
import com.arthistoryquiz.app.domain.PracticePlanner
import org.junit.Assert.assertEquals
import org.junit.Test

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
            q1.uid to QuestionProgress(
                q1.uid, 1, 0, lastCorrect = false, lastAnsweredAt = 100,
                appearanceIndex = 96, mistakeIndex = 32, unresolvedWrongCount = 1,
            ),
            q2.uid to QuestionProgress(
                q2.uid, 1, 1, lastCorrect = true, lastAnsweredAt = 200,
                appearanceIndex = 90,
            ),
            q3.uid to QuestionProgress(
                q3.uid, 2, 0, lastCorrect = false, lastAnsweredAt = 300,
                appearanceIndex = 92, mistakeIndex = 52, unresolvedWrongCount = 2,
            ),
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
    fun `exam type filter intersects multi-valued tags across arbitrary scopes`() {
        val dualTagged = question(
            "b1::q-dual",
            "b1",
            "u1",
            listOf("m-a"),
            setOf(ExamType.POSTGRADUATE, ExamType.TEACHER_QUALIFICATION),
        )
        val customData = data.copy(questions = data.questions + dualTagged)
        val scope = PracticeScope(ScopeKind.BOOK, "b1", title = "书一")
        assertEquals(
            setOf(q1.uid, q2.uid, dualTagged.uid),
            PracticePlanner.filterQuestions(
                customData,
                scope,
                examTypeFilter = setOf(ExamType.POSTGRADUATE),
            ).map { it.uid }.toSet(),
        )
        assertEquals(
            listOf(dualTagged.uid),
            PracticePlanner.filterQuestions(
                customData,
                scope,
                examTypeFilter = setOf(ExamType.TEACHER_QUALIFICATION),
            ).map { it.uid },
        )
        assertEquals(
            setOf(q1.uid, q2.uid, dualTagged.uid),
            PracticePlanner.selectQuestions(
                data = customData,
                scope = scope,
                count = null,
                shuffle = false,
                seed = 1L,
                options = PracticeOptions(examTypeFilter = setOf(ExamType.POSTGRADUATE)),
            ).map { it.uid }.toSet(),
        )
    }

    @Test
    fun `custom practice exam filter constrains the generated question pool`() {
        val spec = CustomPracticeSpec(
            scopeType = CustomScopeType.ALL,
            orderedTypes = listOf(QuestionType.SINGLE, QuestionType.MULTIPLE),
            typeCounts = mapOf(QuestionType.SINGLE to 99, QuestionType.MULTIPLE to 99),
            examTypeFilter = setOf(ExamType.POSTGRADUATE),
        )
        assertEquals(setOf(q1.uid, q2.uid), CustomPracticePlanner.filterScope(data, spec).map { it.uid }.toSet())
        assertEquals(
            listOf(q1.uid, q2.uid),
            CustomPracticePlanner.buildQuestions(data, spec, seed = 7L).map { it.uid },
        )
    }

    @Test
    fun `objective and subjective scopes split by question type`() {
        val mixed = listOf(
            question("mix::single", "mix", "u1", emptyList(), emptySet(), type = QuestionType.SINGLE),
            question("mix::judge", "mix", "u1", emptyList(), emptySet(), type = QuestionType.TRUE_FALSE),
            question("mix::fill", "mix", "u1", emptyList(), emptySet(), type = QuestionType.FILL_BLANK),
            question("mix::term", "mix", "u1", emptyList(), emptySet(), type = QuestionType.TERM_DEFINITION),
            question("mix::short", "mix", "u1", emptyList(), emptySet(), type = QuestionType.SHORT_ANSWER),
            question("mix::essay", "mix", "u1", emptyList(), emptySet(), type = QuestionType.ESSAY),
        )
        val data = BankData(questions = mixed)
        assertEquals(
            setOf("mix::single"),
            PracticePlanner.filterQuestions(
                data,
                PracticeScope(ScopeKind.SINGLE, title = "单选练习"),
            ).map { it.uid }.toSet(),
        )
        assertEquals(
            setOf("mix::single", "mix::judge", "mix::fill"),
            PracticePlanner.filterQuestions(
                data,
                PracticeScope(ScopeKind.OBJECTIVE, title = "客观题专项"),
            ).map { it.uid }.toSet(),
        )
        assertEquals(
            setOf("mix::term", "mix::short", "mix::essay"),
            PracticePlanner.filterQuestions(
                data,
                PracticeScope(ScopeKind.SUBJECTIVE, title = "主观题专项"),
            ).map { it.uid }.toSet(),
        )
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
    fun `module scope can be restricted to one book`() {
        val scope = PracticeScope(
            kind = ScopeKind.MODULE,
            id = "m-shared",
            secondaryId = "b1",
            title = "书一共享模块",
        )
        assertEquals(
            setOf("b1::q1", "b1::q2"),
            PracticePlanner.filterQuestions(data, scope).map { it.uid }.toSet(),
        )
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
        val ordered = PracticePlanner.selectQuestions(
            data = data,
            scope = scope,
            count = 2,
            shuffle = false,
            seed = 42,
            options = PracticeOptions(prioritizeUnseen = false, boostWrongQuestions = false),
        )
        assertEquals(listOf(q1.uid, q2.uid), ordered.map { it.uid })
    }

    @Test
    fun `random selection uses both objective indices without breaking type order`() {
        val firstCounts = mutableMapOf<String, Int>()
        repeat(4_000) { seed ->
            val first = PracticePlanner.orderQuestionsByType(
                questions = data.questions,
                shuffle = true,
                seed = seed.toLong(),
                data = data,
                options = PracticeOptions(prioritizeUnseen = true, boostWrongQuestions = true),
            ).first()
            firstCounts[first.uid] = (firstCounts[first.uid] ?: 0) + 1
        }
        val twiceWrong = firstCounts.getValue(q3.uid)
        val onceWrong = firstCounts.getValue(q1.uid)
        val mastered = firstCounts.getValue(q2.uid)
        assert(twiceWrong > onceWrong)
        assert(onceWrong > mastered)
    }

    @Test
    fun `sequential practice preserves source order regardless of indices`() {
        val ordered = PracticePlanner.orderQuestionsByType(
            questions = data.questions,
            shuffle = false,
            seed = 1L,
            data = data,
            options = PracticeOptions(prioritizeUnseen = true, boostWrongQuestions = true),
        )
        assertEquals(data.questions.map { it.uid }, ordered.map { it.uid })
    }

    @Test
    fun `both switches off produce uniform random order`() {
        val seed = 42L
        val ordered = PracticePlanner.orderQuestionsByType(
            questions = data.questions,
            shuffle = true,
            seed = seed,
            data = data,
            options = PracticeOptions(prioritizeUnseen = false, boostWrongQuestions = false),
        )
        assertEquals(data.questions.shuffled(kotlin.random.Random(seed)).map { it.uid }, ordered.map { it.uid })
    }

    @Test
    fun `each switch independently affects only its factor`() {
        val exposureOnly = mutableMapOf<String, Int>()
        val mistakeOnly = mutableMapOf<String, Int>()
        repeat(2_000) { seed ->
            PracticePlanner.orderQuestionsByType(
                questions = data.questions,
                shuffle = true,
                seed = seed.toLong(),
                data = data,
                options = PracticeOptions(prioritizeUnseen = true, boostWrongQuestions = false),
            ).first().uid.let { exposureOnly[it] = (exposureOnly[it] ?: 0) + 1 }
            PracticePlanner.orderQuestionsByType(
                questions = data.questions,
                shuffle = true,
                seed = seed.toLong(),
                data = data,
                options = PracticeOptions(prioritizeUnseen = false, boostWrongQuestions = true),
            ).first().uid.let { mistakeOnly[it] = (mistakeOnly[it] ?: 0) + 1 }
        }
        assert(exposureOnly.getValue(q2.uid) < exposureOnly.getValue(q1.uid))
        assert(mistakeOnly.getValue(q3.uid) > mistakeOnly.getValue(q2.uid))
    }

    @Test
    fun `subjective questions remain uniform even with large stored mistakes`() {
        val subjective = listOf(
            question("sub::a", "sub", "u", emptyList(), emptySet(), type = QuestionType.ESSAY),
            question("sub::b", "sub", "u", emptyList(), emptySet(), type = QuestionType.ESSAY),
        )
        val subjectiveData = BankData(
            questions = subjective,
            progress = mapOf(
                subjective[0].uid to QuestionProgress(
                    subjective[0].uid,
                    attempts = 20,
                    correctCount = 0,
                    appearanceIndex = 50,
                    mistakeIndex = 500,
                    unresolvedWrongCount = 45,
                ),
            ),
        )
        var firstA = 0
        repeat(2_000) { seed ->
            if (
                PracticePlanner.orderQuestionsByType(
                    questions = subjective,
                    shuffle = true,
                    seed = seed.toLong(),
                    data = subjectiveData,
                    options = PracticeOptions(prioritizeUnseen = true, boostWrongQuestions = true),
                ).first().uid == subjective[0].uid
            ) firstA++
        }
        assert(firstA in 850..1_150)
    }

    @Test
    fun `mastery requires at least eighty five percent accuracy`() {
        assertEquals(true, QuestionProgress("q", attempts = 7, correctCount = 6, lastCorrect = true).isMastered)
        assertEquals(false, QuestionProgress("q", attempts = 10, correctCount = 8, lastCorrect = true).isMastered)
        assertEquals(false, QuestionProgress("q", attempts = 7, correctCount = 6, lastCorrect = false).isMastered)
    }

    @Test
    fun `mixed question types stay grouped in canonical order`() {
        val mixed = listOf(
            question("mix::fill", "mix", "u1", emptyList(), emptySet(), type = QuestionType.FILL_BLANK),
            question("mix::multiple", "mix", "u1", emptyList(), emptySet(), type = QuestionType.MULTIPLE),
            question("mix::single", "mix", "u1", emptyList(), emptySet(), type = QuestionType.SINGLE),
            question("mix::essay", "mix", "u1", emptyList(), emptySet(), type = QuestionType.ESSAY),
            question("mix::judge", "mix", "u1", emptyList(), emptySet(), type = QuestionType.TRUE_FALSE),
        )
        val mixedData = BankData(questions = mixed)
        val scope = PracticeScope(ScopeKind.RANDOM, title = "混合")
        val expected = listOf(
            QuestionType.SINGLE,
            QuestionType.MULTIPLE,
            QuestionType.TRUE_FALSE,
            QuestionType.FILL_BLANK,
            QuestionType.ESSAY,
        )
        assertEquals(
            expected,
            PracticePlanner.selectQuestions(mixedData, scope, count = null, shuffle = false, seed = 1L)
                .map { it.type },
        )
        assertEquals(
            expected,
            PracticePlanner.selectQuestions(mixedData, scope, count = 5, shuffle = true, seed = 42L)
                .map { it.type },
        )
        assertEquals(
            expected.take(3),
            PracticePlanner.selectQuestions(mixedData, scope, count = 3, shuffle = false, seed = 42L)
                .map { it.type },
        )
        val custom = CustomPracticeSpec(
            scopeType = CustomScopeType.ALL,
            orderedTypes = listOf(QuestionType.FILL_BLANK, QuestionType.SINGLE, QuestionType.ESSAY),
            typeCounts = mapOf(
                QuestionType.FILL_BLANK to 1,
                QuestionType.SINGLE to 1,
                QuestionType.ESSAY to 1,
            ),
            shuffleWithinType = false,
        )
        assertEquals(
            listOf(QuestionType.FILL_BLANK, QuestionType.SINGLE, QuestionType.ESSAY),
            CustomPracticePlanner.buildQuestions(mixedData, custom, seed = 1L).map { it.type },
        )
    }

    private fun question(
        uid: String,
        bookId: String,
        unitId: String,
        modules: List<String>,
        examTypes: Set<ExamType>,
        withImage: Boolean = false,
        type: QuestionType = QuestionType.SINGLE,
    ): Question = Question(
        uid = uid,
        bookId = bookId,
        localId = uid.substringAfter("::"),
        type = type,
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
