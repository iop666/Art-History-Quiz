package com.arthistoryquiz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.ConfettiBurst
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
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
class ConfettiScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        System.setProperty("roborazzi.test.record", "true")
    }

    @Test
    fun confettiParagraphDrawsParticlesMidAnimation() {
        val outDir = File("build/outputs/screenshots").apply { mkdirs() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220))) {
                    ConfettiBurst(trigger = true, modifier = Modifier.fillMaxSize())
                }
            }
        }
        rule.mainClock.advanceTimeBy(80)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(620)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(outDir, "confetti-check.png").absolutePath)
    }
}
