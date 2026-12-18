package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
    fun completeQuizFlowProducesResultWrongBookAndFavorites() {
        waitText("艺术史刷题")
        // Library -> Books -> 中国美术简史
        clickText("题库")
        clickText("书目")
        waitText("中国美术简史")
        clickText("中国美术简史")
        waitText("书目详情")
        shot("09-book-detail")

        // Unit 4 (五代宋元美术) -> setup sheet -> sequential practice
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("第四编 五代宋元美术"))
        rule.waitForIdle()
        clickText("第四编 五代宋元美术")
        waitText("出题顺序")
        clickText("顺序练习")
        shot("10-practice-setup")
        clickText("开始练习 · 全部 5 题")

        waitText("第 1 / 5 题", substring = true, timeout = 20_000)
        waitText("郭熙", substring = true)
        shot("11-practice-question")
        clickDescription("收藏本题")

        // Q1: 郭熙 -> 《林泉高致》 (correct)
        clickText("《林泉高致》")
        waitText("回答正确")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("答案与解析"))
        rule.waitForIdle()
        shot("12-practice-explanation")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("第四编 五代宋元美术 · 郭熙与《林泉高致》"))
        rule.waitForIdle()
        clickText("第四编 五代宋元美术 · 郭熙与《林泉高致》")
        waitText("解析依据")
        waitText("出处位置")
        shot("12b-citation-sheet")
        clickText("知道了")
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("解析依据").fetchSemanticsNodes().isEmpty()
        }

        // Q2: 董源 -> 披麻皴 (correct)
        clickText("下一题")
        waitText("第 2 / 5 题", substring = true)
        waitText("披麻皴")
        clickText("披麻皴")
        waitText("回答正确")

        // Q3: 王蒙 multiple -> deliberately choose A + D (wrong)
        clickText("下一题")
        waitText("第 3 / 5 题", substring = true)
        waitText("元四家", substring = true)
        shot("13-practice-multiple")
        clickText("为“元四家”之一")
        clickText("提出“逸笔草草，不求形似”的绘画主张")
        waitText("提交答案（已选 2 项）")
        clickText("提交答案（已选 2 项）")
        waitText("回答错误")
        shot("14-practice-wrong-explanation")

        // Q4: 梁楷 -> 减笔写意 (correct)
        clickText("下一题")
        waitText("第 4 / 5 题", substring = true)
        clickText("减笔写意")
        waitText("回答正确")

        // Q5: true_false -> 正确 (correct)
        clickText("下一题")
        waitText("第 5 / 5 题", substring = true)
        clickText("正确")
        waitText("回答正确")
        clickText("查看结果")

        waitText("练习报告", timeout = 20_000)
        shot("15-result")
        rule.mainClock.advanceTimeBy(450)
        shot("16-result-confetti")

        // Back to home, then check records with data
        clickDescription("完成并返回")
        waitText("艺术史刷题")
        clickText("记录")
        waitText("章节掌握")
        shot("17-records-stats")
        clickText("错题本")
        waitText("1 道错题待巩固")
        shot("18-records-wrong")
        rule.onAllNodesWithText("右图所示元代画家王蒙", substring = true)[0].performClick()
        waitText("题目详情")
        shot("18b-question-detail")
        clickDescription("关闭题目详情")
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("题目详情").fetchSemanticsNodes().isEmpty()
        }
        clickText("收藏")
        waitText("已收藏 1 道题")
        shot("19-records-favorites")

        // Settings: switch to dark mode and inspect key screens
        clickText("设置")
        clickText("深色")
        Thread.sleep(250)
        rule.waitForIdle()
        shot("20-settings-dark")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("恢复内置书目"))
        rule.waitForIdle()
        shot("20b-settings-data-dark")
        clickText("首页")
        waitText("艺术史刷题")
        shot("21-home-dark")
        clickText("题库")
        waitText("题库")
        shot("22-library-dark")

        // Import sheet
        clickDescription("导入书目包")
        waitText("导入书目包")
        waitText("从 GitHub 导入")
        shot("23-import-sheet")
        clickText("支持哪些链接与格式？")
        waitText("校验规则")
        shot("24-import-help")
    }
}
