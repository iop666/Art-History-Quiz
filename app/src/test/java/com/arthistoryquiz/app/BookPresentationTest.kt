package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.ui.components.resolveCitation
import org.junit.Assert.assertEquals
import org.junit.Test

class BookPresentationTest {
    @Test
    fun `legacy bank suffix stays out of primary title and citation source`() {
        val book = Book(
            id = "cn-art-brief-standard",
            title = "中国美术简史·标准题库",
            subtitle = "真题·官方题·客观题精炼",
        )
        assertEquals("中国美术简史", book.displayTitle)
        assertEquals("标准题库", book.bankLabel)

        val display = resolveCitation(
            Citation(
                bookId = book.id,
                bookTitle = book.title,
                locator = "《中国美术简史》第一编 史前及先秦美术 · 第一章 史前及先秦美术",
            ),
            BankData(books = listOf(book)),
        )
        assertEquals("中国美术简史", display.bookTitle)
        assertEquals("第一编 史前及先秦美术 · 第一章 史前及先秦美术", display.detail)
    }
}
