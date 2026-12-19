package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.github.takahirom.roborazzi.captureRoboImage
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
        clickText("题库")
        clickText("书目")
        waitText("中国美术简史")
        waitText("外国美术简史")
        waitText("知识点", substring = true)
        shot("03-library-books")
        clickText("外国美术简史")
        waitText("书目详情")
        shot("09-book-detail")

        // Knowledge point overview from BookDetail
        clickText("一键查看全部知识点", substring = true)
        waitText("知识点总览")
        waitText("原始美术")
        waitText("难度", substring = true)
        shot("09b-knowledge-points")
        clickDescription("返回")
        waitText("书目详情")

        // Chapter with 4 questions
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("第二章 欧洲中世纪美术"))
        rule.waitForIdle()
        clickText("第二章 欧洲中世纪美术")
        waitText("出题顺序")
        shot("10-practice-setup")
        clickText("顺序练习")
        val scrollables = rule.onAllNodes(hasScrollAction())
        scrollables[scrollables.fetchSemanticsNodes().lastIndex].performScrollToNode(hasText("开始练习 · 10 题"))
        clickText("开始练习 · 10 题")

        waitText("第 1 / 10 题", substring = true, timeout = 20_000)
        waitText("拜占庭", substring = true)
        shot("11-practice-question")
        clickDescription("收藏本题")

        // Q1 correct: Byzantine mosaic style
        clickText("人物平面化、庄严对称，色彩绚丽并大量使用金色背景")
        clickText("确定选项")
        waitText("回答正确")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("答案与解析"))
        rule.waitForIdle()
        shot("12-practice-explanation")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("第二章 欧洲中世纪美术 · 第二节 拜占庭美术"))
        rule.waitForIdle()
        clickText("第二章 欧洲中世纪美术 · 第二节 拜占庭美术")
        waitText("解析依据")
        waitText("出处位置")
        shot("12b-citation-sheet")
        rule.onNodeWithContentDescription("关闭解析依据").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("解析依据").fetchSemanticsNodes().isEmpty()
        }

        // Q2 correct: Romanesque architecture
        clickText("下一题")
        waitText("第 2 / 10 题", substring = true)
        clickText("半圆拱、厚墙、小窗与筒形拱顶或十字拱顶")
        clickText("确定选项")
        waitText("回答正确")

        // Q3 correct: Gothic architecture
        clickText("下一题")
        waitText("第 3 / 10 题", substring = true)
        clickText("骨架券承重使墙体变薄，可开设大面积彩色玻璃窗，内部高耸明亮")
        clickText("确定选项")
        waitText("回答正确")

        // Q4 deliberately wrong: Carolingian Renaissance
        clickText("下一题")
        waitText("第 4 / 10 题", substring = true)
        clickText("意大利文艺复兴")
        clickText("确定选项")
        waitText("回答错误")
        shot("14-practice-wrong-explanation")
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
        waitText("4 题", substring = true)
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

        clickText("导入 GitHub 书目包")
        waitText("从 GitHub 导入")
        shot("23-import-sheet")
        clickText("支持哪些链接与格式？")
        waitText("校验规则")
        shot("24-import-help")
    }
}
