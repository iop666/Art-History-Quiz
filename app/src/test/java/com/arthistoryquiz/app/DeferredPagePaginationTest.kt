package com.arthistoryquiz.app

import com.arthistoryquiz.app.ui.practice.DEFERRED_QUESTIONS_PER_PAGE
import com.arthistoryquiz.app.ui.practice.deferredPageCount
import com.arthistoryquiz.app.ui.practice.deferredPageLabel
import com.arthistoryquiz.app.ui.practice.deferredPageRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeferredPagePaginationTest {
    @Test
    fun pagesContainAtMostFiftyQuestions() {
        assertEquals(50, DEFERRED_QUESTIONS_PER_PAGE)
        assertEquals(1, deferredPageCount(20))
        assertEquals(2, deferredPageCount(51))
        assertEquals(33, deferredPageCount(1649))
        assertEquals(0..49, deferredPageRange(1649, 0))
        assertEquals(50..99, deferredPageRange(1649, 1))
        assertEquals(1600..1648, deferredPageRange(1649, 32))
        assertTrue(deferredPageRange(0, 0).isEmpty())
        assertEquals("共一页", deferredPageLabel(pageIndex = 0, pageCount = 1))
        assertEquals("第1页/共33页", deferredPageLabel(pageIndex = 0, pageCount = 33))
        assertEquals("第33页/共33页", deferredPageLabel(pageIndex = 32, pageCount = 33))
    }
}
