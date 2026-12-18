package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val PressEaseOut = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
internal val ReleaseEaseOutBack = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/**
 * Shared drag + snap state for pill-style selectors (floating dock and segmented controls).
 * Taps animate to the selected slot; horizontal drags follow the pointer continuously and
 * spring to the nearest slot on release. The displayed position is clamped to the slots.
 */
@Stable
class IndexDragState internal constructor(
    initialIndex: Int,
    val count: Int,
    private val scope: CoroutineScope,
) {
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var pressed by mutableStateOf(false)
    var dragging by mutableStateOf(false)
        private set
    private var animJob: Job? = null

    val displayPosition: Float get() = position

    fun activeIndex(selectedIndex: Int): Int =
        if (dragging) position.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0)) else selectedIndex

    internal fun setPosition(value: Float) {
        position = value
    }

    internal fun beginDrag(value: Float) {
        animJob?.cancel()
        animJob = null
        dragging = true
        position = value
    }

    internal fun endDrag() {
        dragging = false
    }

    internal fun animateTo(target: Float) {
        animJob?.cancel()
        val start = position
        if (kotlin.math.abs(target - start) < 0.001f) {
            position = target
            return
        }
        animJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f, visibilityThreshold = 0.001f),
            ) { value, _ ->
                position = value
            }
        }
    }
}

@Composable
fun rememberIndexDragState(selectedIndex: Int, count: Int): IndexDragState {
    val safeCount = count.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val state = remember(safeCount) {
        IndexDragState(selectedIndex.coerceIn(0, safeCount - 1), safeCount, scope)
    }
    LaunchedEffect(selectedIndex, safeCount) {
        if (!state.dragging) {
            state.animateTo(selectedIndex.coerceIn(0, (safeCount - 1).coerceAtLeast(0)).toFloat())
        }
    }
    return state
}

/**
 * Adds horizontal drag handling to a selector. Taps are left unconsumed so child click/select
 * handlers still receive them. [stepPx] is the center-to-center distance between slots.
 */
fun Modifier.indexDragGesture(
    state: IndexDragState,
    stepPx: Float,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
): Modifier = pointerInput(state, stepPx, selectedIndex, state.count) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        state.pressed = true
        val startPos = state.position
        var accumulated = 0f
        val slopChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
            change.consume()
            accumulated = overSlop
        }
        if (slopChange == null || stepPx <= 0.5f || state.count <= 1) {
            state.pressed = false
            return@awaitEachGesture
        }
        val maxIndex = (state.count - 1).toFloat()
        state.beginDrag((startPos + accumulated / stepPx).coerceIn(0f, maxIndex))
        drag(slopChange.id) { change ->
            accumulated += change.position.x - change.previousPosition.x
            state.setPosition((startPos + accumulated / stepPx).coerceIn(0f, maxIndex))
            change.consume()
        }
        state.pressed = false
        state.endDrag()
        val target = state.position.roundToInt().coerceIn(0, state.count - 1)
        if (target != selectedIndex) {
            onSelect(target)
        } else {
            state.animateTo(target.toFloat())
        }
    }
}
