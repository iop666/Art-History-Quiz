package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Before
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
class PracticeFlowTest {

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

    private fun waitText(text: String, substring: Boolean = false, timeout: Long = 15_000) {
        rule.waitUntil(timeoutMillis = timeout) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickText(text: String, substring: Boolean = false) {
        waitText(text, substring)
        rule.onAllNodesWithText(text, substring = substring)[0].performClick()
        rule.waitForIdle()
    }

    private fun clickDescription(description: String) {
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription(description).performClick()
        rule.waitForIdle()
    }

    @Test
    fun completeQuizFlowWithRealWorldHistoryBook() {
        waitText("艺术史刷题")
        waitText("刷题形式")
        waitText("单选练习")
        assertTrue(rule.onAllNodesWithText("按考试刷题").fetchSemanticsNodes().isEmpty())
        clickText("题库")
        clickText("书目")
        waitText("艺术学概论")
        waitText("中国美术简史", substring = true)
        waitText("标准题库", substring = true)
        waitText("外国美术简史")
        waitText("个知识主题", substring = true)
        shot("03-library-books")
        clickText("中国美术简史")
        waitText("书目详情")
        shot("09-book-detail")

        // Knowledge point overview from BookDetail
        clickText("打开层级知识目录", substring = true)
        waitText("知识点总览")
        waitText("跳转目录")
        waitText("182 个知识主题", substring = true)
        shot("09b-knowledge-points")
        clickDescription("返回")
        waitText("书目详情")

        // Chapter with plenty of standard-bank questions
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("展开第二章 先秦美术"))
        rule.waitForIdle()
        clickDescription("展开第二章 先秦美术")
        waitText("开始本章练习")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("开始本章练习"))
        rule.waitForIdle()
        clickText("开始本章练习")
        waitText("出题顺序")
        waitText("只做考研真题")
        waitText("只做教师资格考试真题")
        waitText("只做美术教师招聘真题")
        shot("10-practice-setup")
        clickText("顺序练习")
        clickText("10 题")
        val scrollables = rule.onAllNodes(hasScrollAction())
        scrollables[scrollables.fetchSemanticsNodes().lastIndex].performScrollToNode(hasText("开始练习 · 10 题"))
        clickText("开始练习 · 10 题")

        waitText("第 1 / 10 题", substring = true, timeout = 20_000)
        waitText("陶塑", substring = true)
        shot("11-practice-question")
        clickDescription("收藏本题")

        // Q1 deliberately wrong: the pottery finish uses 捏塑加锥划, not 线描.
        clickText("捏塑法加线描法")
        clickText("确定选项")
        waitText("回答错误")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("答案与解析"))
        rule.waitForIdle()
        shot("12-practice-explanation")

        // Q2 correct: Western Zhou bronze inscriptions
        clickText("下一题")
        waitText("第 2 / 10 题", substring = true)
        clickText("金文")
        clickText("确定选项")
        waitText("回答正确")
        clickDescription("题目总览")
        waitText("结束本次练习并查看结果")
        shot("14b-practice-overview-grouped")
        clickText("结束本次练习并查看结果")

        waitText("练习报告", timeout = 20_000)
        waitText("错题回顾")
        waitText("全部题目解析")
        shot("15-result")

        clickText("错题回顾")
        waitText("题目总览")
        clickText("题目总览")
        waitText("点击题号快捷跳转", substring = true)
        shot("16a-wrong-review-overview")
        clickText("继续查看当前题")
        clickDescription("返回")

        clickDescription("完成并返回")
        waitText("艺术史刷题")
        clickText("记录")
        waitText("2 题", substring = true)
        shot("17-records-stats")
        clickText("错题本")
        waitText("1 道错题待巩固")
        shot("18-records-wrong")
        clickText("收藏")
        waitText("已收藏 1 道题")
        shot("19-records-favorites")

        // Settings → dark mode → home dark
        clickText("设置")
        clickText("深色")
        Thread.sleep(300)
        rule.waitForIdle()
        shot("20-settings-dark")
        clickText("首页")
        waitText("艺术史刷题")
        shot("21-home-dark")
        clickText("题库")
        waitText("外国美术简史")
        shot("22-library-dark")

        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        clickText("导入 GitHub 书目包")
        waitText("当前 · 默认书库", substring = true)
        shot("23-import-sheet")
        val importScrollables = rule.onAllNodes(hasScrollAction())
        importScrollables[importScrollables.fetchSemanticsNodes().lastIndex]
            .performScrollToNode(hasText("其他导入方式"))
        waitText("其他导入方式")
        shot("24-import-help")
    }
}
