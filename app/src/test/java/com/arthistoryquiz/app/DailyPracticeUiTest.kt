package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.domain.DailyPracticePolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class DailyPracticeUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitText(text: String, substring: Boolean = false) {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun completedDailyShowsDoneAndOffersNewRound() {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val repository = app.container.repository
        runBlocking {
            withTimeout(20_000) { repository.ready.first { it } }
            val completed = repository.createSession(
                scope = DailyPracticePolicy.scope(),
                requestedCount = 20,
                shuffle = true,
                options = DailyPracticePolicy.options(),
            )!!
            repository.completeSession(completed.id)
        }

        waitText("艺术史刷题")
        rule.onNodeWithText("题库").performClick()
        waitText("形式")
        rule.onAllNodes(hasScrollToIndexAction())[1].performScrollToNode(hasText("日常刷题"))
        waitText("今日已完成", substring = true)
        waitText("今日已完成，点击可继续开启新的一轮", substring = true)

        rule.onAllNodesWithText("日常刷题")[0].assertHasClickAction()
    }
}
