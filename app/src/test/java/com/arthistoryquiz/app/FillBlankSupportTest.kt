package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FillBlankSupportTest {
    private val question = Question(
        uid = "test::fill-1",
        bookId = "test",
        localId = "fill-1",
        type = QuestionType.FILL_BLANK,
        stem = "（）是黄河中游分布广泛的新石器时代文化。",
        options = emptyList(),
        answer = emptySet(),
        unitId = "u1",
        explanation = emptyList(),
        referenceAnswer = "仰韶文化",
        scoringPoints = listOf("仰韶文化", "仰韶"),
    )

    @Test
    fun `fill blank grading ignores whitespace and punctuation`() {
        assertTrue(question.isSelectionCorrect(setOf(" 仰韶文化。")))
        assertTrue(question.isSelectionCorrect(setOf("仰韶")))
        assertFalse(question.isSelectionCorrect(setOf("河姆渡文化")))
        assertFalse(question.isSelectionCorrect(emptySet()))
    }
}
