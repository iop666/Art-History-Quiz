package com.arthistoryquiz.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

    @Test
    fun captureCoreScreens() {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText("艺术史刷题").fetchSemanticsNodes().isNotEmpty()
        }
        shot("01-home")

        rule.onNodeWithText("题库").performClick()
        rule.waitForIdle()
        shot("02-library-exam")

        rule.onNodeWithText("书目").performClick()
        rule.waitForIdle()
        shot("03-library-books")

        rule.onNodeWithText("模块").performClick()
        rule.waitForIdle()
        shot("04-library-modules")

        rule.onNodeWithText("记录").performClick()
        rule.waitForIdle()
        shot("05-records-stats")

        rule.onNodeWithText("错题本").performClick()
        rule.waitForIdle()
        shot("06-records-wrong")

        rule.onNodeWithText("收藏").performClick()
        rule.waitForIdle()
        shot("07-records-favorites")

        rule.onNodeWithText("设置").performClick()
        rule.waitForIdle()
        shot("08-settings")

        // Search, question detail sheet and light import sheet
        rule.onNodeWithText("题库").performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("郭熙")
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("找到 ", substring = true).fetchSemanticsNodes().isNotEmpty() && rule.onAllNodesWithText("右图为北宋画家郭熙", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("25-search-results")

        rule.onAllNodesWithText("右图为北宋画家郭熙", substring = true)[0].performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("题目详情").fetchSemanticsNodes().isNotEmpty()
        }
        shot("26-question-detail-light")
        rule.onNodeWithContentDescription("关闭题目详情").performClick()
        rule.waitForIdle()

        rule.onNodeWithContentDescription("导入书目包").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("从 GitHub 导入").fetchSemanticsNodes().isNotEmpty()
        }
        shot("27-import-sheet-light")
        rule.onNodeWithText("支持哪些链接与格式？").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("校验规则").fetchSemanticsNodes().isNotEmpty()
        }
        shot("28-import-help-light")
    }
}
