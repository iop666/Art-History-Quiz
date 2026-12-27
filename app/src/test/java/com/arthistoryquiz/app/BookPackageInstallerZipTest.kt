package com.arthistoryquiz.app

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.ImportException
import com.arthistoryquiz.app.data.ImportSource
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.ScopeKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookPackageInstallerZipTest {

    private val app: ArtHistoryQuizApp
        get() = ApplicationProvider.getApplicationContext()

    private suspend fun awaitReady(): AppContainer {
        val container = app.container
        withTimeout(20_000) { container.repository.ready.first { it } }
        return container
    }

    @Test
    fun `local zip installs images offline and reimport keeps progress`() = runBlocking {
        val container = awaitReady()
        val zip = buildZip(
            bookId = "demo-zip",
            title = "示例导入书目",
            withImage = true,
        )
        val first = container.packageInstaller.import(ImportSource.LocalFile(zip))
        assertEquals("demo-zip", first.bookId)
        assertEquals(1, first.questionCount)
        assertEquals(false, first.updated)

        val data = container.repository.data.value
        val book = data.bookById("demo-zip")
        assertNotNull(book)
        assertEquals("local", book!!.source)
        val question = data.questionsOfBook("demo-zip").single()
        assertEquals("demo-zip::dq1", question.uid)
        assertEquals("images/test.jpg", question.image?.src)
        assertEquals("测试来源第1题", question.sourceRef)
        assertEquals("导入测试模块", data.bookModule("demo-zip", "zip-module")?.title)
        assertEquals(listOf("zip-module"), data.moduleIdsOfBook("demo-zip"))
        assertEquals(1, data.questionsOfBookModule("demo-zip", "zip-module").size)
        val imageFile = File(app.filesDir, "packages/demo-zip/images/test.jpg")
        assertTrue("image should be copied into package storage", imageFile.isFile)
        assertEquals("fake-jpeg-bytes", imageFile.readText())

        // Answer once, then re-import the same book id: progress must survive.
        val session = container.repository.createSession(
            scope = PracticeScope(ScopeKind.BOOK, "demo-zip", title = "整书练习"),
            requestedCount = null,
            shuffle = false,
        )!!
        container.repository.recordAnswer(
            sessionId = session.id,
            questionUid = "demo-zip::dq1",
            selected = setOf("A"),
            isCorrect = true,
            elapsedMs = 1200,
        )
        container.repository.completeSession(session.id)

        val second = container.packageInstaller.import(ImportSource.LocalFile(zip))
        assertTrue(second.updated)
        val progress = container.repository.data.value.progress["demo-zip::dq1"]
        assertNotNull(progress)
        assertEquals(1, progress!!.attempts)
        assertEquals(true, progress.lastCorrect)
    }

    @Test
    fun `zip with path traversal is rejected without installing`() = runBlocking {
        val container = awaitReady()
        val zip = buildZip(bookId = "evil-book", title = "恶意路径测试", withImage = false, extraEntry = "../evil.txt")
        val error = runCatching { container.packageInstaller.import(ImportSource.LocalFile(zip)) }.exceptionOrNull()
        assertTrue(error is ImportException)
        assertTrue(error!!.message.orEmpty().contains("不安全的路径"))
        assertEquals(null, container.repository.data.value.bookById("evil-book"))
    }

    @Test
    fun `package reusing a built-in book id is rejected`() = runBlocking {
        val container = awaitReady()
        val zip = buildZip(bookId = "cn-art-brief-standard", title = "冲突书目", withImage = false)
        val error = runCatching { container.packageInstaller.import(ImportSource.LocalFile(zip)) }.exceptionOrNull()
        assertTrue(error is ImportException)
        assertTrue(error!!.message.orEmpty().contains("冲突"))
        // Built-in book remains untouched.
        assertEquals(
            "中国美术简史",
            container.repository.data.value.bookById("cn-art-brief-standard")?.title,
        )
    }

    @Test
    fun `objective question indices persist and reset without erasing attempts`() = runBlocking {
        val container = awaitReady()
        val zip = buildZip(bookId = "demo-index", title = "题目指数测试", withImage = false)
        container.packageInstaller.import(ImportSource.LocalFile(zip))
        val uid = "demo-index::dq1"

        val first = container.repository.createSession(
            scope = PracticeScope(ScopeKind.BOOK, "demo-index", title = "整书练习"),
            requestedCount = 1,
            shuffle = false,
        )!!
        container.repository.recordQuestionAppearance(first.id, 0, uid)
        assertEquals(96, container.repository.data.value.progress[uid]!!.appearanceIndex)
        container.repository.reloadFromDb()
        val appearedOnly = container.repository.data.value.progress[uid]!!
        assertNull(appearedOnly.lastCorrect)
        assertEquals(false, appearedOnly.isWrong)
        container.repository.recordAnswer(first.id, uid, setOf("A"), isCorrect = true, elapsedMs = 800)
        val afterCorrect = container.repository.data.value.progress[uid]!!
        assertEquals(90, afterCorrect.appearanceIndex)
        assertEquals(1, afterCorrect.attempts)
        assertEquals(1, afterCorrect.correctCount)
        container.repository.completeSession(first.id)

        val second = container.repository.createSession(
            scope = PracticeScope(ScopeKind.BOOK, "demo-index", title = "整书练习"),
            requestedCount = 1,
            shuffle = false,
        )!!
        container.repository.recordQuestionAppearance(second.id, 0, uid)
        container.repository.recordAnswer(second.id, uid, setOf("B"), isCorrect = false, elapsedMs = 900)
        val afterWrong = container.repository.data.value.progress[uid]!!
        assertEquals(86, afterWrong.appearanceIndex)
        assertEquals(32, afterWrong.mistakeIndex)
        assertEquals(1, afterWrong.unresolvedWrongCount)
        container.repository.completeSession(second.id)

        assertEquals(1, container.repository.resetQuestionIndices(setOf("demo-index")))
        val reset = container.repository.data.value.progress[uid]!!
        assertEquals(100, reset.appearanceIndex)
        assertEquals(0, reset.mistakeIndex)
        assertEquals(0, reset.unresolvedWrongCount)
        assertEquals(2, reset.attempts)
        assertEquals(1, reset.correctCount)
        assertEquals(false, reset.lastCorrect)
    }

    @Test
    fun `all questions display mode is deferred only and persists with the session`() = runBlocking {
        val container = awaitReady()
        val question = container.repository.data.value.questions.first()
        val immediate = container.repository.createSessionFromQuestions(
            mode = "CUSTOM",
            title = "一题一页",
            subtitle = "",
            questions = listOf(question),
            options = PracticeOptions(
                answerMode = AnswerMode.IMMEDIATE,
                displayMode = QuestionDisplayMode.ALL_PAGED,
            ),
        )!!
        assertEquals(QuestionDisplayMode.ONE_PER_PAGE, immediate.displayMode)

        val deferred = container.repository.createSessionFromQuestions(
            mode = "CUSTOM",
            title = "纵向全部",
            subtitle = "",
            questions = listOf(question),
            options = PracticeOptions(
                answerMode = AnswerMode.DEFERRED,
                displayMode = QuestionDisplayMode.ALL_PAGED,
            ),
        )!!
        assertEquals(QuestionDisplayMode.ALL_PAGED, deferred.displayMode)
        container.repository.reloadFromDb()
        assertEquals(
            QuestionDisplayMode.ALL_PAGED,
            container.repository.data.value.sessions.first { it.id == deferred.id }.displayMode,
        )
    }

    @Test
    fun `random deferred all display session can be created from the full bank`() = runBlocking {
        val container = awaitReady()
        val session = container.repository.createSession(
            scope = PracticeScope(ScopeKind.RANDOM, title = "随机组卷"),
            requestedCount = 20,
            shuffle = true,
            options = PracticeOptions(
                answerMode = AnswerMode.DEFERRED,
                displayMode = QuestionDisplayMode.ALL_PAGED,
            ),
        )
        assertNotNull(session)
        assertEquals(20, session!!.questionUids.size)
        assertEquals(QuestionDisplayMode.ALL_PAGED, session.displayMode)
    }

    private fun buildZip(
        bookId: String,
        title: String,
        withImage: Boolean,
        extraEntry: String? = null,
    ): Uri {
        val manifest = """
            {
              "schema": "arthistory.book-package/1",
              "book": {
                "id": "$bookId",
                "title": "$title",
                "authors": ["测试作者"],
                "publisher": "测试出版社",
                "year": "2026"
              },
              "modules": [{ "id": "zip-module", "title": "导入测试模块" }],
              "units": [{ "id": "u1", "title": "第一单元", "modules": ["zip-module"] }],
              "questions": [
                {
                  "id": "dq1",
                  "type": "single",
                  "stem": "导入测试题目",
                  "sourceRef": "测试来源第1题",
                  ${if (withImage) "\"image\": { \"src\": \"images/test.jpg\", \"alt\": \"测试图片\" }," else ""}
                  "options": [{ "id": "A", "text": "正确选项" }, { "id": "B", "text": "干扰选项" }],
                  "answer": ["A"],
                  "difficulty": 1,
                  "examTypes": ["daily"],
                  "unitId": "u1",
                  "modules": ["zip-module"],
                  "explanation": [
                    { "text": "测试解析", "citations": [{ "unitId": "u1", "locator": "第一单元 · 测试出处" }] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val file = File(app.cacheDir, "package-${bookId}-${System.nanoTime()}.zip")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            // Put files inside a single top-level directory, which the installer supports.
            zip.putNextEntry(ZipEntry("sample-book/book-package.json"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            if (withImage) {
                zip.putNextEntry(ZipEntry("sample-book/images/test.jpg"))
                zip.write("fake-jpeg-bytes".toByteArray())
                zip.closeEntry()
            }
            if (extraEntry != null) {
                zip.putNextEntry(ZipEntry(extraEntry))
                zip.write("bad".toByteArray())
                zip.closeEntry()
            }
        }
        return Uri.fromFile(file)
    }
}
