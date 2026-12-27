package com.arthistoryquiz.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.ExplanationSection
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class SubjectiveExplanationUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun subjectiveExplanationHidesReferenceAnswerAndShowsTextbookLocation() {
        val data = BankData(
            books = listOf(Book("book", "艺术学概论")),
            units = listOf(BookUnit("book", "unit", "第一章 艺术的本质", part = "上编 艺术总论")),
            knowledgePoints = listOf(
                KnowledgePoint(
                    uid = "book::kp",
                    bookId = "book",
                    id = "kp",
                    title = "艺术的本质",
                    unitId = "unit",
                    path = listOf("上编 艺术总论", "第一章 艺术的本质", "第一节 艺术的本质"),
                ),
            ),
        )
        val question = Question(
            uid = "book::essay",
            bookId = "book",
            localId = "essay",
            type = QuestionType.ESSAY,
            stem = "论述艺术的本质",
            options = emptyList(),
            answer = emptySet(),
            unitId = "unit",
            knowledgePoints = listOf("kp"),
            explanation = emptyList(),
            referenceAnswer = "不应在软件中显示的超长参考答案",
            examSource = "示例大学2024年",
        )
        var openedKnowledgePoint = false
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                ExplanationSection(
                    question = question,
                    data = data,
                    onKnowledgePointClick = { openedKnowledgePoint = true },
                )
            }
        }

        rule.onNodeWithText("答案与解析").assertExists()
        rule.onNodeWithText("正确答案：暂无参考答案").assertExists()
        rule.onNodeWithText(
            "本题对应《艺术学概论》上编（艺术总论）第一章（艺术的本质）第一节（艺术的本质）的相关知识点。",
        ).assertExists()
        rule.onNodeWithText("真题出处").assertExists()
        rule.onNodeWithText("示例大学2024年").assertExists()
        rule.onNodeWithText("关联知识点").assertExists()
        rule.onNodeWithText("艺术的本质").performClick()
        rule.onAllNodesWithText("不应在软件中显示", substring = true).assertCountEquals(0)
        assertTrue(openedKnowledgePoint)
    }
}
