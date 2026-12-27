package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookModule
import com.arthistoryquiz.app.data.model.ArtModule
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BookInterfaceTest {

    private fun bundledPackages() = listOf(
        File("../app/src/main/assets/default-bank"),
        File("app/src/main/assets/default-bank"),
    ).first { it.isDirectory }
        .listFiles { file -> file.extension == "json" }!!
        .sortedBy { it.name }
        .map { BookPackageParser.parse(it.readText(Charsets.UTF_8), isDefault = true) }

    private fun bankData(): BankData {
        val packages = bundledPackages()
        return BankData(
            books = packages.map { it.book },
            units = packages.flatMap { it.units },
            modules = packages.flatMap { it.modules }.distinctBy { it.id },
            bookModules = packages.flatMap { it.bookModules },
            knowledgePoints = packages.flatMap { it.knowledgePoints },
            knowledgeDirectory = packages.flatMap { it.knowledgeDirectory },
            questions = packages.flatMap { it.questions },
        )
    }

    @Test
    fun `book metadata and per-book module links are parsed`() {
        assertEquals(
            listOf("art-theory", "cn-art-brief-standard", "world-art-brief"),
            bundledPackages().map { it.book.id },
        )
        assertTrue(bundledPackages().none { it.book.bankType == "ai" })
        val standard = bundledPackages().first { it.book.id == "cn-art-brief-standard" }
        assertEquals("cn-art-brief", standard.book.seriesId)
        assertTrue(standard.book.edition.isNotBlank())
        assertEquals(14, standard.bookModules.size)
        assertTrue(standard.bookModules.any { it.moduleId == "chinese-painting" && it.title.isNotBlank() })
        assertTrue(
            standard.knowledgeDirectory
                .all { it.modules.isNotEmpty() },
        )
        assertTrue(
            standard.knowledgeDirectory.all { entry ->
                entry.chapterIds.isNotEmpty() &&
                    entry.chapterIds.none { it == "cn-book-synthesis" } &&
                    entry.chapterIds.all { id -> standard.units.any { it.id == id } }
            },
        )
        assertTrue(
            standard.questions.filter { it.localId.startsWith("obj-") }
                .all { it.sourceRef.isNotBlank() },
        )
    }

    @Test
    fun `module catalog counts textbook series instead of bank packages`() {
        val data = bankData()
        assertEquals(setOf("cn-art-brief"), data.moduleSeriesKeys("chinese-painting"))
        assertTrue(data.questionsOfBookModule("cn-art-brief-standard", "chinese-painting").isNotEmpty())
        assertEquals(
            setOf("cn-art-brief", "world-art-brief"),
            data.moduleSeriesKeys("sculpture-art"),
        )
        assertTrue(data.knowledgeOverviewCountOfModule("chinese-painting") > 0)
        assertTrue("chinese-calligraphy" in data.moduleIdsOfBook("cn-art-brief-standard"))
        assertNotNull(data.bookModule("cn-art-brief-standard", "chinese-painting"))
    }

    @Test
    fun `world knowledge directory maps to units and modules through the software interface`() {
        val world = bundledPackages().first { it.book.id == "world-art-brief" }
        assertEquals(144, world.knowledgeDirectory.size)
        assertTrue(world.knowledgeDirectory.all { it.modules.isNotEmpty() })
        assertTrue(world.knowledgeDirectory.all { entry -> entry.chapterIds.all { id -> world.units.any { it.id == id } } })
        assertTrue(
            world.bookModules.map { it.moduleId }.containsAll(
                world.knowledgeDirectory.flatMap { it.modules }.distinct(),
            ),
        )
        val data = bankData()
        assertTrue(data.knowledgeTopicsOfModule("african-american-art").any { it.bookId == "world-art-brief" })
        assertTrue(data.knowledgeTopicsOfModule("renaissance-art").any { it.bookId == "world-art-brief" })
    }

    @Test
    fun `art theory knowledge directory maps all three parts and the book synthesis into the app interface`() {
        val art = bundledPackages().first { it.book.id == "art-theory" }
        assertEquals("艺术学概论", art.book.title)
        assertEquals(12, art.units.size)
        assertEquals(37, art.knowledgePoints.size)
        assertEquals(195, art.knowledgeDirectory.size)
        assertEquals(
            listOf("上编 艺术总论", "中编 艺术种类", "下编 艺术系统", "全书综合"),
            art.knowledgeDirectory.map { it.partTitle }.distinct(),
        )
        assertTrue(art.knowledgeDirectory.all { it.modules.isNotEmpty() })
        assertTrue(
            art.knowledgeDirectory.all { entry ->
                entry.chapterIds.all { id -> art.units.any { it.id == id } }
            },
        )
        assertTrue(
            art.bookModules.map { it.moduleId }.containsAll(
                art.knowledgeDirectory.flatMap { it.modules }.distinct(),
            ),
        )
        val data = bankData()
        assertEquals(
            setOf("art-theory", "cn-art-brief", "world-art-brief"),
            data.moduleSeriesKeys("art-theory"),
        )
        assertEquals(3, data.books.size)
        assertNotNull(data.bookById("art-theory"))
    }

    @Test
    fun `shared module counts distinct textbook series across multiple bank packages`() {
        val data = BankData(
            books = listOf(
                Book("a-standard", "教材甲", seriesId = "series-a"),
                Book("a-ai", "教材甲", seriesId = "series-a"),
                Book("b-standard", "教材乙", seriesId = "series-b"),
            ),
            modules = listOf(ArtModule("shared", "共享模块")),
            bookModules = listOf(
                BookModule("a-standard", "shared", "共享模块"),
                BookModule("a-ai", "shared", "共享模块"),
                BookModule("b-standard", "shared", "共享模块"),
            ),
        )
        assertEquals(setOf("series-a", "series-b"), data.moduleSeriesKeys("shared"))
    }

    @Test
    fun `directory module links participate in module lookup`() {
        val data = bankData()
        val entry = KnowledgeDirectoryEntry(
            uid = "demo::topic",
            bookId = "demo",
            id = "topic",
            title = "专题",
            chapterIds = listOf("u1"),
            modules = listOf("custom-module"),
        )
        val enriched = data.copy(knowledgeDirectory = data.knowledgeDirectory + entry)
        assertTrue(enriched.knowledgeTopicsOfModule("custom-module").any { it.uid == entry.uid })
    }
}
