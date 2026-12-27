package com.arthistoryquiz.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class AppScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val outDir = File("build/outputs/screenshots").apply { mkdirs() }

    @Before
    fun setUp() {
        System.setProperty("roborazzi.test.record", "true")
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(outDir, "$name.png").absolutePath)
    }

    private fun swipeMainContentUp() {
        val scrollables = rule.onAllNodes(hasScrollAction())
        scrollables[scrollables.fetchSemanticsNodes().lastIndex].performTouchInput { swipeUp() }
    }

    @Test
    fun captureCoreScreens() {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText("艺术史刷题").fetchSemanticsNodes().isNotEmpty()
        }
        shot("01-home")
        rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        shot("01b-home-collapsed-header")

        rule.onNodeWithText("题库").performClick()
        rule.waitForIdle()
        shot("02-library-exam")
        rule.onRoot().performTouchInput {
            swipe(start = Offset(right - 24f, centerY), end = Offset(left + 24f, centerY), durationMillis = 360)
        }
        rule.mainClock.advanceTimeBy(900)
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("中国美术简史", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("02b-library-swipe-books")

        rule.onNodeWithText("书目").performClick()
        rule.waitForIdle()
        shot("03-library-books")

        rule.onNodeWithText("模块").performClick()
        rule.waitForIdle()
        shot("04-library-modules")
        swipeMainContentUp()
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        shot("04b-library-collapsed-header")

        rule.onNodeWithText("记录").performClick()
        rule.waitForIdle()
        shot("05-records-stats")
        rule.onAllNodesWithText("中国美术简史", substring = true)[0].performClick()
        rule.waitForIdle()
        shot("05-records-book-chapters")
        rule.onNodeWithContentDescription("返回").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("历史").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("暂无历史测试").fetchSemanticsNodes().isNotEmpty()
        }
        shot("05-records-swipe-history")
        rule.onNodeWithText("统计").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("累计作答").fetchSemanticsNodes().isNotEmpty()
        }
        swipeMainContentUp()
        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        shot("05a-records-collapsed-header")
        rule.onNodeWithContentDescription("搜索记录").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("搜索已作答、错题或收藏题目").fetchSemanticsNodes().isNotEmpty()
        }
        shot("05b-records-search")
        rule.onNodeWithContentDescription("关闭搜索").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("错题本").performClick()
        rule.waitForIdle()
        shot("06-records-wrong")

        rule.onNodeWithText("收藏").performClick()
        rule.waitForIdle()
        shot("07-records-favorites")

        rule.onNodeWithText("设置").performClick()
        rule.waitForIdle()
        shot("08-settings")
        swipeMainContentUp()
        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        shot("08b-settings-collapsed-header")

        // Search, question detail sheet and light import sheet
        rule.onNodeWithText("题库").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("搜索题库").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("搜索题目、解析、知识点或考试").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasSetTextAction()).performTextInput("郭熙")
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("找到 ", substring = true).fetchSemanticsNodes().isNotEmpty() && rule.onAllNodesWithText("北宋画家郭熙的主要著作", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("25-search-results")

        val searchScrollables = rule.onAllNodes(hasScrollAction())
        searchScrollables[searchScrollables.fetchSemanticsNodes().lastIndex]
            .performScrollToNode(hasText("北宋画家郭熙的主要著作", substring = true))
        rule.waitForIdle()
        rule.onAllNodesWithText("北宋画家郭熙的主要著作", substring = true)[0].performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("题目详情").fetchSemanticsNodes().isNotEmpty()
        }
        shot("26-question-detail-light")
        rule.onNodeWithContentDescription("关闭题目详情").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("书目").performClick()
        rule.waitForIdle()
        swipeMainContentUp()
        rule.waitForIdle()
        rule.onNode(hasText("导入 GitHub", substring = true) and hasClickAction()).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("当前 · 默认书库", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(rule.onAllNodesWithText("默认书库 · 固定仓库", substring = true).fetchSemanticsNodes().isEmpty())
        shot("27-import-sheet-light")
        val importScrollables = rule.onAllNodes(hasScrollAction())
        importScrollables[importScrollables.fetchSemanticsNodes().lastIndex]
            .performScrollToNode(hasText("其他导入方式"))
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("其他导入方式").fetchSemanticsNodes().isNotEmpty()
        }
        shot("28-import-help-light")
    }
}
