package com.arthistoryquiz.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.settings.AccentColorPickerSheet
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Assert.assertEquals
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
class AccentColorPickerUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        System.setProperty("roborazzi.test.record", "true")
    }

    @Test
    fun customPickerShowsPaletteControlsAndConfirmsColor() {
        var picked = -1
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                AccentColorPickerSheet(
                    initialHex = 0x336699,
                    onDismiss = {},
                    onConfirm = { picked = it },
                )
            }
        }

        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("自定义强调色").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(rule.onAllNodesWithText("HEX").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("当前 / 新颜色").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("使用此颜色").fetchSemanticsNodes().isNotEmpty())
        rule.waitForIdle()
        val out = File("build/outputs/screenshots").apply { mkdirs() }
        rule.onRoot().captureRoboImage(File(out, "31-custom-accent-picker.png").absolutePath)
        rule.onAllNodesWithText("使用此颜色")[0].performClick()
        assertEquals(0x336699, picked)
    }
}
