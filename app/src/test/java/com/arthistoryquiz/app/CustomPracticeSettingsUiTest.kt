package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollToNode
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.practice.CustomPracticeScreen
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class CustomPracticeSettingsUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun customBuilderExposesPracticeSourceAndRuntimeSettings() {
        val question = Question(
            uid = "book::q1",
            bookId = "book",
            localId = "q1",
            type = QuestionType.SINGLE,
            stem = "单选题示例",
            options = listOf(QuestionOption("A", "正确项"), QuestionOption("B", "干扰项")),
            answer = setOf("A"),
            examTypes = setOf(ExamType.POSTGRADUATE),
            unitId = "unit",
            explanation = emptyList(),
        )
        val data = BankData(
            books = listOf(Book("book", "示例教材")),
            units = listOf(BookUnit("book", "unit", "第一章 示例章节")),
            questions = listOf(question),
        )
        rule.setContent {
            ArtHistoryTheme(UserSettings(defaultAnswerMode = AnswerMode.DEFERRED)) {
                CustomPracticeScreen(
                    data = data,
                    settings = UserSettings(defaultAnswerMode = AnswerMode.DEFERRED),
                    onBack = {},
                    onStart = { _, _, _, _ -> },
                    onSaveTimerSeconds = {},
                )
            }
        }

        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("只做考研真题").fetchSemanticsNodes().isNotEmpty()
        }
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("答题模式"))
        assertTrue(rule.onAllNodesWithText("答题模式").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("题目展示").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("抽题策略").fetchSemanticsNodes().isNotEmpty())
        list.performScrollToNode(hasText("自动下一题"))
        assertTrue(rule.onAllNodesWithText("整卷时间").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("自动下一题").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("无尽模式").fetchSemanticsNodes().isNotEmpty())
    }
}
