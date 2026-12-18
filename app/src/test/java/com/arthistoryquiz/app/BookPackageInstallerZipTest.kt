package com.arthistoryquiz.app

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.ImportException
import com.arthistoryquiz.app.data.ImportSource
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.ScopeKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        val zip = buildZip(bookId = "cn-art-brief", title = "冲突书目", withImage = false)
        val error = runCatching { container.packageInstaller.import(ImportSource.LocalFile(zip)) }.exceptionOrNull()
        assertTrue(error is ImportException)
        assertTrue(error!!.message.orEmpty().contains("冲突"))
        // Built-in book remains untouched.
        assertEquals("中国美术简史", container.repository.data.value.bookById("cn-art-brief")?.title)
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
