package com.arthistoryquiz.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class DisplayModeUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitText(text: String, substring: Boolean = false) {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickText(text: String) {
        waitText(text)
        rule.onAllNodesWithText(text)[0].performClick()
        rule.waitForIdle()
    }

    @Test
    fun allQuestionsModeRequiresDeferredAndPaginatesAtFifty() {
        waitText("艺术史刷题")
        clickText("题库")
        clickText("随机组卷")
        waitText("题目展示")

        clickText("即时解析")
        waitText("仅“提交后解析”支持纵向全部展示", substring = true)
        clickText("提交后解析")
        clickText("纵向全部展示")
        waitText("开始练习 · 20 题")
        rule.onAllNodesWithText("开始练习 · 20 题")[0].performScrollTo().performClick()
        rule.waitForIdle()
        waitText("纵向全部 · 第 1-20 / 20 题", substring = true)
        waitText("共一页")
        waitText("交卷")
        rule.onAllNodesWithText("上一页").assertCountEquals(0)
        rule.onAllNodesWithText("下一页").assertCountEquals(0)
    }
}
