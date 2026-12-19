package com.arthistoryquiz.app

import androidx.compose.ui.graphics.Color
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.ui.practice.QuestionOverviewCell
import com.arthistoryquiz.app.ui.practice.groupOverviewCells
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionOverviewGroupingTest {

    @Test
    fun groupsCellsIntoCanonicalQuestionTypeModules() {
        val cells = listOf(
            QuestionType.ESSAY,
            QuestionType.SINGLE,
            QuestionType.MULTIPLE,
            QuestionType.SINGLE,
        ).mapIndexed { index, type ->
            QuestionOverviewCell(
                targetIndex = index,
                question = Question(
                    uid = "q-$index",
                    bookId = "book",
                    localId = "local-$index",
                    type = type,
                    stem = "stem",
                    options = emptyList(),
                    answer = emptySet(),
                    unitId = "unit",
                    explanation = emptyList(),
                ),
                typeOrdinal = 1,
                background = Color.Unspecified,
                foreground = Color.Unspecified,
                isCurrent = false,
            )
        }

        val grouped = groupOverviewCells(cells)

        assertEquals(
            listOf(QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.ESSAY),
            grouped.map { it.first },
        )
        assertEquals(listOf(1, 3), grouped.first().second.map { it.targetIndex })
        assertEquals(listOf(2), grouped[1].second.map { it.targetIndex })
        assertEquals(listOf(0), grouped[2].second.map { it.targetIndex })
    }
}
