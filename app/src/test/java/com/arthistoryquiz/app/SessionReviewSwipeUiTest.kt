package com.arthistoryquiz.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.practice.SessionReviewScreen
import com.arthistoryquiz.app.ui.practice.SessionReviewScope
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class SessionReviewSwipeUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val session = PracticeSession(
        id = "review-session",
        mode = "RANDOM",
        title = "随机练习",
        questionUids = listOf("q1", "q2"),
        total = 2,
        status = PracticeSession.STATUS_COMPLETED,
    )

    private val data = BankData(
        questions = listOf(
            question("q1", "第一道回顾题目"),
            question("q2", "第二道回顾题目"),
        ),
        attempts = listOf(
            Attempt(1, "q1", setOf("b"), false, 1_000, session.id, session.mode, 2),
            Attempt(2, "q2", setOf("b"), false, 1_000, session.id, session.mode, 3),
        ),
        sessions = listOf(session),
    )

    private fun question(uid: String, stem: String) = Question(
        uid = uid,
        bookId = "book",
        localId = uid,
        type = QuestionType.SINGLE,
        stem = stem,
        options = listOf(QuestionOption("a", "正确项"), QuestionOption("b", "错误项")),
        answer = setOf("a"),
        unitId = "unit",
        explanation = emptyList(),
        examSource = "测试大学2024年",
    )

    @Test
    fun horizontalSwipesMoveBetweenReviewQuestionsInBothDirections() {
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                SessionReviewScreen(
                    session = session,
                    data = data,
                    scope = SessionReviewScope.ALL_QUESTIONS,
                    onBack = {},
                )
            }
        }

        rule.waitUntil {
            rule.onAllNodesWithText("第一道回顾题目").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil {
            rule.onAllNodesWithText("真题出处").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.waitUntil {
            rule.onAllNodesWithText("2 / 2", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil {
            rule.onAllNodesWithText("第二道回顾题目").fetchSemanticsNodes().isNotEmpty()
        }

        rule.onRoot().performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.waitUntil {
            rule.onAllNodesWithText("1 / 2", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
