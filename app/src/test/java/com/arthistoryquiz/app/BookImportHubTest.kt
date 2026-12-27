package com.arthistoryquiz.app

import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.DEFAULT_ART_BOOKS_REPO
import com.arthistoryquiz.app.data.normalizeGithubRepo
import com.arthistoryquiz.app.data.model.bankLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookImportHubTest {
    @Test
    fun githubRepoInputAcceptsOwnerRepoAndGithubUrls() {
        assertEquals("iop666/Art-Books", normalizeGithubRepo("iop666/Art-Books"))
        assertEquals("owner/repo", normalizeGithubRepo("https://github.com/owner/repo.git"))
        assertEquals("owner/repo", normalizeGithubRepo("github.com/owner/repo/tree/main/books"))
        assertNull(normalizeGithubRepo("not a repo"))
        assertNull(normalizeGithubRepo("https://example.com/owner/repo"))
    }

    @Test
    fun customGithubBookReposArePersistedWithoutDuplicatingDefaultRepo() = runBlocking {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val repository = app.container.settingsRepository
        repository.addGithubBookRepo(DEFAULT_ART_BOOKS_REPO)
        repository.addGithubBookRepo("https://github.com/Example/Books.git")
        repository.addGithubBookRepo("example/books")
        val settings = withTimeout(10_000) {
            repository.settings.first { "Example/Books" in it.githubBookRepos }
        }
        assertEquals(listOf("Example/Books"), settings.githubBookRepos)
        assertTrue(settings.githubBookRepos.none { it.equals(DEFAULT_ART_BOOKS_REPO, ignoreCase = true) })

        repository.removeGithubBookRepo("example/books")
        val cleared = withTimeout(10_000) {
            repository.settings.first { it.githubBookRepos.isEmpty() }
        }
        assertTrue(cleared.githubBookRepos.isEmpty())
    }

    @Test
    fun emptyStandardPackageAndTestBankAreImportable() {
        val empty = """
            {
              "schema": "arthistory.book-package/1",
              "book": {"id":"empty-standard","title":"空标准题库","bankType":"standard"},
              "modules": [], "units": [], "knowledgePoints": [], "questions": []
            }
        """.trimIndent()
        val parsedEmpty = BookPackageParser.parse(empty)
        assertEquals("标准题库", parsedEmpty.book.bankLabel)
        assertTrue(parsedEmpty.questions.isEmpty())

        val testBook = """
            {
              "schema": "arthistory.book-package/1",
              "book": {"id":"test-book","title":"测试","bankType":"test"},
              "modules": [], "units": [], "knowledgePoints": [], "questions": []
            }
        """.trimIndent()
        assertEquals("测试题库", BookPackageParser.parse(testBook).book.bankLabel)
    }
}
