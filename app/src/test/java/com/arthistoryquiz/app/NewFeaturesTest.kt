package com.arthistoryquiz.app

import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.BackupCodec
import com.arthistoryquiz.app.data.ArtBooksBook
import com.arthistoryquiz.app.data.findInstalledArtBooksBook
import com.arthistoryquiz.app.data.githubContentsApiUrl
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.domain.CustomPracticePlanner
import com.arthistoryquiz.app.domain.CustomPracticeSpec
import com.arthistoryquiz.app.domain.CustomScopeType
import com.arthistoryquiz.app.domain.DailyKnowledgePlanner
import com.arthistoryquiz.app.domain.HistoryPlanner
import com.arthistoryquiz.app.ui.practice.PracticeUiState
import com.arthistoryquiz.app.ui.practice.revealSubjectiveAnswerState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NewFeaturesTest {

    @Test
    fun `art books catalog matches split built-in banks by series`() {
        val standard = Book(
            id = "cn-art-brief-standard",
            title = "中国美术简史",
            bankType = "standard",
            seriesId = "cn-art-brief",
            isDefault = true,
        )
        val data = BankData(books = listOf(standard))
        val remote = ArtBooksBook(
            id = "cn-art-brief",
            title = "中国美术简史",
            packagePath = "books/chinese-art-history/cn-art-brief/book-package.json",
        )
        assertEquals(standard, findInstalledArtBooksBook(data, remote))
    }

    @Test
    fun `history planner honors off limited and unlimited settings`() {
        val sessions = (1..5).map { index ->
            PracticeSession(
                id = "s$index",
                mode = "EXAM",
                title = "测试$index",
                questionUids = listOf("q"),
                total = 1,
                status = PracticeSession.STATUS_COMPLETED,
                startedAt = index * 1000L,
                finishedAt = index * 1000L + 500L,
            )
        }
        assertEquals(listOf("s5", "s4", "s3", "s2"), HistoryPlanner.visible(sessions, 4).map { it.id })
        assertTrue(HistoryPlanner.visible(sessions, 0).isEmpty())
        assertEquals(5, HistoryPlanner.visible(sessions, -1).size)
    }

    @Test
    fun `daily knowledge uses six am cycles and stable source filtering`() {
        val data = customData.copy(
            knowledgePoints = customData.knowledgePoints.map { it.copy(summary = "${it.title}摘要", content = "${it.title}正文") },
        )
        val before = ZonedDateTime.of(2026, 12, 20, 5, 59, 0, 0, ZoneOffset.ofHours(8))
        val after = before.plusMinutes(2)
        assertEquals(before.toLocalDate().minusDays(1), DailyKnowledgePlanner.cycleDate(before))
        assertEquals(after.toLocalDate(), DailyKnowledgePlanner.cycleDate(after))
        val first = DailyKnowledgePlanner.select(data, emptySet(), before)!!
        val repeated = DailyKnowledgePlanner.select(data, emptySet(), before.minusMinutes(30))!!
        assertEquals(first.uid, repeated.uid)
        val bookTwo = DailyKnowledgePlanner.select(data, setOf("b2"), after)!!
        assertEquals("b2", bookTwo.bookId)

        val withDirectory = data.copy(
            knowledgeDirectory = listOf(
                KnowledgeDirectoryEntry(
                    uid = "b2::topic",
                    bookId = "b2",
                    id = "topic",
                    title = "知识主题示例",
                    summary = "来自知识基座的主题摘要",
                    atomCount = 3,
                ),
            ),
        )
        val directoryItem = DailyKnowledgePlanner.select(withDirectory, setOf("b2"), after)!!
        assertEquals("topic", directoryItem.entryId)
        assertEquals("知识主题示例", directoryItem.title)
    }

    @Test
    fun `question hint never locks while whole exam timeout does`() {
        val hinted = PracticeUiState(timerExpired = true, selected = setOf("o1"))
        assertFalse(hinted.optionsLocked)
        val locked = PracticeUiState(examTimeExpired = true, selected = setOf("o1"))
        assertTrue(locked.optionsLocked)
        assertFalse(locked.copy(submitted = true).optionsLocked)
    }

    private fun sampleQuestion(
        uid: String,
        bookId: String,
        unitId: String,
        type: QuestionType,
        kps: List<String> = emptyList(),
    ): Question = Question(
        uid = uid,
        bookId = bookId,
        localId = uid.substringAfter("::"),
        type = type,
        stem = "stem-$uid",
        options = listOf(QuestionOption("o1", "甲"), QuestionOption("o2", "乙")),
        answer = if (type == QuestionType.MULTIPLE) setOf("o1", "o2") else setOf("o1"),
        examTypes = setOf(ExamType.DAILY),
        unitId = unitId,
        modules = listOf("m"),
        knowledgePoints = kps,
        explanation = emptyList(),
    )

    private val customData = BankData(
        books = listOf(Book("b1", "书一"), Book("b2", "书二")),
        units = listOf(
            BookUnit("b1", "u1", "第一章", 1, sections = listOf("第一节")),
            BookUnit("b1", "u2", "第二章", 2, sections = listOf("第一节")),
            BookUnit("b2", "u1", "第一章", 1, sections = listOf("第一节")),
        ),
        knowledgePoints = listOf(
            KnowledgePoint("b1::u1-s1", "b1", "u1-s1", "知识点一", unitId = "u1"),
            KnowledgePoint("b1::u2-s1", "b1", "u2-s1", "知识点二", unitId = "u2"),
            KnowledgePoint("b2::u1-s1", "b2", "u1-s1", "知识点三", unitId = "u1"),
        ),
        questions = listOf(
            sampleQuestion("b1::q1", "b1", "u1", QuestionType.SINGLE, listOf("u1-s1")),
            sampleQuestion("b1::q2", "b1", "u1", QuestionType.MULTIPLE, listOf("u1-s1")),
            sampleQuestion("b1::q3", "b1", "u2", QuestionType.TRUE_FALSE, listOf("u2-s1")),
            sampleQuestion("b2::q4", "b2", "u1", QuestionType.SINGLE, listOf("u1-s1")),
            sampleQuestion("b2::q5", "b2", "u1", QuestionType.MULTIPLE, listOf("u1-s1")),
        ),
    )

    @Test
    fun `custom planner filters by book units and knowledge points`() {
        val byUnits = CustomPracticeSpec(
            scopeType = CustomScopeType.BOOKS,
            unitKeys = setOf("b1::u1"),
        )
        assertEquals(listOf("b1::q1", "b1::q2"), CustomPracticePlanner.filterScope(customData, byUnits).map { it.uid })
        assertEquals(1, CustomPracticePlanner.availableCounts(customData, byUnits)[QuestionType.SINGLE])
        assertEquals(1, CustomPracticePlanner.availableCounts(customData, byUnits)[QuestionType.MULTIPLE])
        assertEquals(0, CustomPracticePlanner.availableCounts(customData, byUnits)[QuestionType.TRUE_FALSE])

        val byKp = CustomPracticeSpec(
            scopeType = CustomScopeType.KNOWLEDGE_POINTS,
            knowledgePointKeys = setOf("b2::u1-s1"),
        )
        assertEquals(listOf("b2::q4", "b2::q5"), CustomPracticePlanner.filterScope(customData, byKp).map { it.uid })
    }

    @Test
    fun `custom planner keeps requested type order quotas and endless pool`() {
        val spec = CustomPracticeSpec(
            scopeType = CustomScopeType.ALL,
            orderedTypes = listOf(QuestionType.MULTIPLE, QuestionType.SINGLE, QuestionType.TRUE_FALSE),
            typeCounts = mapOf(QuestionType.MULTIPLE to 1, QuestionType.SINGLE to 2, QuestionType.TRUE_FALSE to 1),
            shuffleWithinType = false,
        )
        val picked = CustomPracticePlanner.buildQuestions(customData, spec, seed = 7)
        assertEquals(4, picked.size)
        assertEquals(listOf(QuestionType.MULTIPLE, QuestionType.SINGLE, QuestionType.SINGLE, QuestionType.TRUE_FALSE), picked.map { it.type })
        assertEquals(listOf("b1::q2", "b1::q1", "b2::q4", "b1::q3"), picked.map { it.uid })

        val endless = CustomPracticePlanner.buildQuestions(customData, spec.copy(endless = true), seed = 7)
        assertEquals(5, endless.size)
        assertEquals(
            listOf(QuestionType.MULTIPLE, QuestionType.MULTIPLE, QuestionType.SINGLE, QuestionType.SINGLE, QuestionType.TRUE_FALSE),
            endless.map { it.type },
        )
    }

    @Test
    fun `github contents api url encodes repository path and ref`() {
        assertEquals(
            "https://api.github.com/repos/iop666/Art-Books/contents/books/chinese-art-history/cn-art-brief/book-package.json?ref=main",
            githubContentsApiUrl("iop666/Art-Books", "books/chinese-art-history/cn-art-brief/book-package.json", "main"),
        )
        assertEquals(
            "https://api.github.com/repos/iop666/Art-Books/contents?ref=feature%2Fv2",
            githubContentsApiUrl("iop666/Art-Books", "", "feature/v2"),
        )
    }

    @Test
    fun `review state helpers follow answer mode and timer rules`() {
        val immediate = PracticeUiState(loading = false, answerMode = AnswerMode.IMMEDIATE)
        assertFalse(immediate.revealAnswer)
        assertFalse(immediate.showCaption)
        assertEquals(immediate.copy(submitted = true), immediate.copy(submitted = true))
        assertTrue(immediate.copy(submitted = true).revealAnswer)
        assertTrue(immediate.copy(submitted = true).showCaption)

        val deferred = PracticeUiState(
            loading = false,
            answerMode = AnswerMode.DEFERRED,
            timerSeconds = 15,
            remainingSeconds = 0,
            timerExpired = true,
        )
        assertFalse(deferred.revealAnswer)
        assertTrue(deferred.canSkip)
        assertFalse(deferred.copy(selected = setOf("o1")).canSkip)

        val recite = PracticeUiState(loading = false, answerMode = AnswerMode.RECITE, timerSeconds = 15)
        assertTrue(recite.revealAnswer)
        assertTrue(recite.showCaption)
        assertFalse(recite.copy(timerExpired = true).canSkip)
    }

    @Test
    fun `immediate subjective questions reveal the answer before advancing`() {
        val essay = Question(
            uid = "b1::essay-1",
            bookId = "b1",
            localId = "essay-1",
            type = QuestionType.ESSAY,
            stem = "论述题示例",
            options = emptyList(),
            answer = emptySet(),
            unitId = "u1",
            referenceAnswer = "参考答案",
            explanation = emptyList(),
        )
        val pending = PracticeUiState(
            loading = false,
            answerMode = AnswerMode.IMMEDIATE,
            questions = listOf(essay),
        )
        assertTrue(pending.currentIsSubjective)
        assertTrue(pending.canRevealSubjectiveAnswer)
        assertFalse(pending.canSubmit)
        assertFalse(pending.revealAnswer)

        val revealed = pending.revealSubjectiveAnswerState(elapsedMs = 1200, now = 42L)
        assertTrue(revealed.revealAnswer)
        assertFalse(revealed.canRevealSubjectiveAnswer)
        assertEquals(1, revealed.doneCount)
        assertNull(revealed.isCorrect)
        assertEquals(ItemStatus.ANSWERED, revealed.currentItem?.status)
    }

    @Test
    fun `subjective review is persisted without creating a graded attempt`() = runBlocking {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val container = app.container
        withTimeout(20_000) { container.repository.ready.first { it } }
        val repo = container.repository
        val subjective = repo.data.value.questions.filter { !it.type.isObjective }.take(2)
        assertEquals(2, subjective.size)
        val session = repo.createSessionFromQuestions(
            mode = "SUBJECTIVE",
            title = "主观题即时解析",
            subtitle = "",
            questions = subjective,
            options = PracticeOptions(answerMode = AnswerMode.IMMEDIATE),
        )!!
        val item = repo.recordSubjectiveReview(
            sessionId = session.id,
            questionUid = subjective.first().uid,
            elapsedMs = 1200,
            answerIndex = 0,
        )!!
        assertEquals(ItemStatus.ANSWERED, item.status)
        assertNull(item.isCorrect)
        assertTrue(repo.data.value.attempts.none { it.sessionId == session.id })
        assertNull(repo.data.value.progress[subjective.first().uid])
    }

    @Test
    fun `backup detects missing books and v1 payloads still parse`() {
        val v1 = """
            {
              "schema": "arthistory.learning-backup/1",
              "progress": [{"questionUid": "gone::q1", "attempts": 2, "correctCount": 1, "lastCorrect": true}],
              "favorites": [{"questionUid": "gone::q1"}]
            }
        """.trimIndent()
        val analysis = BackupCodec.parse(v1, installedBookIds = setOf("cn-art-brief"))
        assertEquals(1, analysis.payload.version)
        assertEquals(1, analysis.totalProgress)
        assertEquals(1, analysis.totalFavorites)
        assertEquals(listOf("gone"), analysis.missingBooks.map { it.id })
        assertEquals(2, analysis.missingRecords)
        assertTrue(analysis.payload.sessions.isEmpty())
    }

    @Test
    fun `deferred session completion endless append and backup restore work together`() = runBlocking {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val container = app.container
        withTimeout(20_000) { container.repository.ready.first { it } }
        val repo = container.repository
        val data = repo.data.value
        assertNotNull(data.bookById("world-art-brief"))
        assertNotNull(data.bookById("art-theory"))
        assertEquals(1181, data.questionsOfBook("art-theory").size)
        assertEquals(2085, data.questionsOfBook("world-art-brief").size)
        assertEquals(null, data.bookById("world-art-brief-ai"))
        assertEquals(null, data.bookById("cn-art-brief-ai"))
        val chapter = data.questionsOfBook("cn-art-brief-standard")
            .filter { it.unitId == "cn-p4-c1" }
            .take(4)
        assertEquals(4, chapter.size)
        val first = chapter[0]
        val third = chapter[2]

        // Deferred session: draft answer on Q1, skip Q2, submit Q3, leave Q4 blank.
        val deferred = repo.createSessionFromQuestions(
            mode = "CUSTOM",
            title = "延时练习",
            subtitle = "",
            questions = chapter,
            options = PracticeOptions(answerMode = AnswerMode.DEFERRED, timerSeconds = 10, endless = true, autoNextOnSelect = true, totalTimeMinutes = 90),
            pool = chapter,
        )!!
        assertEquals(AnswerMode.DEFERRED, deferred.answerMode)
        assertEquals(10, deferred.timerSeconds)
        assertTrue(deferred.endless)
        assertTrue(deferred.autoNextOnSelect)
        assertEquals(90, deferred.totalTimeMinutes)
        repo.saveSessionDraft(deferred.id, 0, first.uid, first.answer)
        repo.skipSessionQuestion(deferred.id, 1, chapter[1].uid)
        repo.recordAnswer(
            sessionId = deferred.id,
            questionUid = third.uid,
            selected = third.answer,
            isCorrect = true,
            elapsedMs = 1500,
            answerIndex = 2,
        )
        val completed = repo.completeDeferredSession(deferred.id)!!
        assertEquals(2, completed.correctCount)
        assertEquals(4, completed.total)

        // Endless pool appends another round of shuffled questions each time the pool is drained.
        assertTrue(repo.appendEndlessQuestions(deferred.id))
        assertEquals(8, repo.data.value.sessions.first { it.id == deferred.id }.questionUids.size)
        assertTrue(repo.appendEndlessQuestions(deferred.id))
        assertEquals(12, repo.data.value.sessions.first { it.id == deferred.id }.questionUids.size)

        // Immediate session with a favorite and real progress for backup round-trip.
        val immediate = repo.createSessionFromQuestions(
            mode = "CUSTOM",
            title = "即时练习",
            subtitle = "",
            questions = listOf(first),
            options = PracticeOptions(answerMode = AnswerMode.IMMEDIATE, timerSeconds = 15),
        )!!
        assertNotNull(
            repo.recordAnswer(
                sessionId = immediate.id,
                questionUid = first.uid,
                selected = first.answer,
                isCorrect = true,
                elapsedMs = 900,
            ),
        )
        repo.completeSession(immediate.id)
        repo.toggleFavorite(first.uid)

        val backup = repo.buildBackupJson()
        val missing = BackupCodec.parse(
            backup,
            installedBookIds = setOf("world-art-brief", "art-theory"),
        )
        assertEquals(listOf("cn-art-brief-standard"), missing.missingBooks.map { it.id })
        assertEquals("中国美术简史", missing.missingBooks.single().title)
        assertTrue(missing.missingRecords >= 2)

        repo.clearLearningData()
        assertTrue(repo.data.value.progress.isEmpty())
        assertTrue(repo.data.value.favorites.isEmpty())
        val saved = BackupCodec.parse(
            backup,
            installedBookIds = setOf(
                "cn-art-brief-standard",
                "art-theory",
                "world-art-brief",
            ),
        ).payload
        assertEquals(4, saved.version)
        val result = repo.importLearningBackup(saved)
        assertTrue(result.importedProgress >= 1)
        assertTrue(result.importedFavorites >= 1)
        assertTrue(result.importedAttempts >= 1)
        // First question was graded once by deferred completion and once by the immediate session.
        assertEquals(2, repo.data.value.progress[first.uid]?.correctCount)
        assertTrue((repo.data.value.progress[first.uid]?.appearanceIndex ?: 100) < 100)
        assertTrue(first.uid in repo.data.value.favorites)
        assertTrue(repo.data.value.sessions.any { it.autoNextOnSelect })
        assertTrue(repo.data.value.sessions.any { it.totalTimeMinutes == 90 })
    }
}
