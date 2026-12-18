package com.arthistoryquiz.app

import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.BookPackageInstaller
import com.arthistoryquiz.app.data.ImportException
import com.arthistoryquiz.app.data.ImportSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookPackageInstallerRemoteTest {

    private val app: ArtHistoryQuizApp
        get() = ApplicationProvider.getApplicationContext()

    private suspend fun awaitReady(): AppContainer {
        val container = app.container
        withTimeout(20_000) { container.repository.ready.first { it } }
        return container
    }

    @Test
    fun `remote json manifest downloads relative images into offline storage`() = runBlocking {
        val container = awaitReady()
        val installer = BookPackageInstaller(app, container.repository, allowInsecureHttp = true)
        MockWebServer().use { server ->
            server.start()
            val base = server.url("/pkg").toString().trimEnd('/')
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody(manifestJson(bookId = "remote-json", imageSrc = "images/remote.jpg")),
            )
            server.enqueue(MockResponse().setResponseCode(200).setBody("remote-image-bytes"))

            val progress = mutableListOf<String>()
            val summary = installer.import(ImportSource.Remote("$base/book-package.json")) { progress += it }

            assertEquals("remote-json", summary.bookId)
            assertEquals(1, summary.questionCount)
            assertTrue(progress.isNotEmpty())
            val first = server.takeRequest()
            assertEquals("/pkg/book-package.json", first.path)
            val second = server.takeRequest()
            assertEquals("/pkg/images/remote.jpg", second.path)
            val saved = File(app.filesDir, "packages/remote-json/images/remote.jpg")
            assertTrue(saved.isFile)
            assertEquals("remote-image-bytes", saved.readText())
            assertEquals("https://github.com/demo/remote-json", container.repository.data.value.bookById("remote-json")?.repoUrl)
        }
    }

    @Test
    fun `remote zip release package installs and updates existing book`() = runBlocking {
        val container = awaitReady()
        val installer = BookPackageInstaller(app, container.repository, allowInsecureHttp = true)
        val zipBytes = buildZipBytes(bookId = "remote-zip", title = "远程 ZIP 书目", withImage = true)
        MockWebServer().use { server ->
            server.start()
            val url = server.url("/releases/download/v1/book.zip").toString()
            server.enqueue(MockResponse().setResponseCode(200).setBody(okio.Buffer().write(zipBytes)))

            val first = installer.import(ImportSource.Remote(url))
            assertEquals("remote-zip", first.bookId)
            assertEquals(false, first.updated)
            assertTrue(File(app.filesDir, "packages/remote-zip/images/test.jpg").isFile)

            server.enqueue(MockResponse().setResponseCode(200).setBody(okio.Buffer().write(zipBytes)))
            val second = installer.import(ImportSource.Remote(url))
            assertEquals(true, second.updated)
            assertEquals(1, container.repository.data.value.questionsOfBook("remote-zip").size)
        }
    }

    @Test
    fun `plain http links are rejected outside tests`() = runBlocking {
        val container = awaitReady()
        val installer = BookPackageInstaller(app, container.repository)
        val error = runCatching { installer.import(ImportSource.Remote("http://example.com/book-package.json")) }.exceptionOrNull()
        assertTrue(error is ImportException)
        assertTrue(error!!.message.orEmpty().contains("仅支持 HTTPS"))
    }

    private fun manifestJson(bookId: String, imageSrc: String): String = """
        {
          "schema": "arthistory.book-package/1",
          "book": { "id": "$bookId", "title": "远程书目", "repoUrl": "https://github.com/demo/$bookId" },
          "modules": [{ "id": "remote-module", "title": "远程模块" }],
          "units": [{ "id": "u1", "title": "第一单元", "modules": ["remote-module"] }],
          "questions": [
            {
              "id": "rq1",
              "type": "single",
              "stem": "远程导入题目",
              "image": { "src": "$imageSrc", "alt": "远程配图" },
              "options": [{ "id": "A", "text": "甲" }, { "id": "B", "text": "乙" }],
              "answer": ["A"],
              "examTypes": ["daily"],
              "unitId": "u1",
              "modules": ["remote-module"],
              "explanation": [{ "text": "解析", "citations": [{ "unitId": "u1" }] }]
            }
          ]
        }
    """.trimIndent()

    private fun buildZipBytes(bookId: String, title: String, withImage: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("book-package.json"))
            zip.write(manifestJson(bookId = bookId, imageSrc = "images/test.jpg").replace("远程书目", title).toByteArray())
            zip.closeEntry()
            if (withImage) {
                zip.putNextEntry(ZipEntry("images/test.jpg"))
                zip.write("zip-image-bytes".toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
