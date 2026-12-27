package com.arthistoryquiz.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.practice.OptionCard
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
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
class OptionCardStateUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        System.setProperty("roborazzi.test.record", "true")
    }

    @Test
    fun missedCorrectMultipleChoiceOptionIsMarkedAsMissed() {
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                OptionCard(
                    index = 0,
                    text = "正确但未选择的选项",
                    selected = false,
                    submitted = true,
                    correct = true,
                    dimmed = false,
                    enabled = false,
                    multiSelect = true,
                    fontScale = 1f,
                    onClick = {},
                )
            }
        }

        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("漏选").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(rule.onAllNodesWithText("正确但未选择的选项").fetchSemanticsNodes().isNotEmpty())
        rule.waitForIdle()
        val out = File("build/outputs/screenshots").apply { mkdirs() }
        rule.onRoot().captureRoboImage(File(out, "32-multiple-choice-missed-option.png").absolutePath)
    }
}
