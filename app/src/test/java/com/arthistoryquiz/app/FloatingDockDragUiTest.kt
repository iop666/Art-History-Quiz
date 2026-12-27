package com.arthistoryquiz.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.FloatingTabBar
import com.arthistoryquiz.app.ui.components.IndexDragState
import com.arthistoryquiz.app.ui.components.TabBarItem
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class FloatingDockDragUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val items = listOf(
        TabBarItem("home", "首页", Icons.Filled.Home),
        TabBarItem("library", "题库", Icons.Filled.Search),
        TabBarItem("records", "记录", Icons.Filled.Star),
        TabBarItem("settings", "设置", Icons.Filled.Settings),
    )

    private fun setDock(
        selected: () -> Int,
        onSelected: (Int) -> Unit,
        onState: (IndexDragState) -> Unit = {},
    ) {
        rule.setContent {
            val scope = rememberCoroutineScope()
            val dragState = remember { IndexDragState(0, items.size, scope) }
            onState(dragState)
            ArtHistoryTheme(UserSettings()) {
                Column {
                    Text("selected:${selected()}", Modifier.testTag("dock-selection"))
                    FloatingTabBar(
                        items = items,
                        selectedRoute = items[selected()].route,
                        onSelect = { route -> onSelected(items.indexOfFirst { it.route == route }) },
                        modifier = Modifier.testTag("dock"),
                        dragState = dragState,
                    )
                }
            }
        }
    }

    @Test
    fun dragAcrossMidpointAdvancesToNextSlot() {
        var selected by mutableIntStateOf(0)
        setDock({ selected }, { selected = it })

        rule.onNodeWithTag("dock").performTouchInput {
            val y = height / 2f
            swipe(
                start = Offset(width * 0.15f, y),
                end = Offset(width * 0.38f, y),
                durationMillis = 350,
            )
        }

        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        rule.onNodeWithTag("dock-selection").assertTextEquals("selected:1")
    }

    @Test
    fun shortFastFlickAdvancesToAdjacentSlot() {
        var selected by mutableIntStateOf(0)
        setDock({ selected }, { selected = it })

        rule.onNodeWithTag("dock").performTouchInput {
            val y = height / 2f
            swipe(
                start = Offset(width * 0.18f, y),
                end = Offset(width * 0.255f, y),
                durationMillis = 50,
            )
        }

        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        rule.onNodeWithTag("dock-selection").assertTextEquals("selected:1")
    }

    @Test
    fun slowDragReleasedBeforeMidpointReturnsToCurrentSlot() {
        var selected by mutableIntStateOf(0)
        setDock({ selected }, { selected = it })

        rule.onNodeWithTag("dock").performTouchInput {
            val y = height / 2f
            swipe(
                start = Offset(width * 0.18f, y),
                end = Offset(width * 0.23f, y),
                durationMillis = 420,
            )
        }

        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        rule.onNodeWithTag("dock-selection").assertTextEquals("selected:0")
    }

    @Test
    fun rapidTapsRetargetInFlightSpringAndReachLastTappedSlot() {
        var selected by mutableIntStateOf(0)
        setDock({ selected }, { selected = it })
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("题库").performClick()
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithText("记录").performClick()
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithText("设置").performClick()
        rule.mainClock.advanceTimeBy(1_200)

        rule.onNodeWithTag("dock-selection").assertTextEquals("selected:3")
    }

    @Test
    fun tapAnimationIsVisibleAtAnIntermediateFrame() {
        var selected by mutableIntStateOf(0)
        lateinit var dragState: IndexDragState
        setDock({ selected }, { selected = it }, { dragState = it })
        rule.mainClock.autoAdvance = false
        val before = dragState.position

        rule.onNodeWithText("设置").performClick()
        rule.mainClock.advanceTimeBy(80)
        val midway = dragState.position
        rule.mainClock.advanceTimeBy(1_200)
        val after = dragState.position

        assertTrue(
            "pill should move on the first animation frames (before=$before, midway=$midway, after=$after)",
            midway > before + 0.2f,
        )
        assertTrue(
            "midway frame should still be visibly travelling (before=$before, midway=$midway, after=$after)",
            midway in 0.2f..2.6f,
        )
        rule.onNodeWithTag("dock-selection").assertTextEquals("selected:3")
    }
}
