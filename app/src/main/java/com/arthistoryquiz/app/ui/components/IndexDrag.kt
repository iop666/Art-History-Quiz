package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tanh

internal val PressEaseOut = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
internal val ReleaseEaseOutBack = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

internal const val EdgeRubberBandSlots = 0.085f
private const val ReleaseProjectionSeconds = 0.055f
private const val MaxReleaseProjectionSlots = 0.34f
private const val MaxSnapVelocitySlotsPerSecond = 14f
private const val MinimumFlingSlotsPerSecond = 5f
private const val PressFeedbackDelayMillis = 120L
private val DockSlideEase = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

internal enum class SnapMotion {
    Slide,
    Elastic,
}

internal fun slideDurationMillis(distance: Float): Int =
    (280f + abs(distance) * 75f).toInt().coerceIn(280, 520)

internal fun rubberBandDragPosition(rawPosition: Float, maxIndex: Float): Float {
    if (maxIndex <= 0f) return 0f
    if (rawPosition < 0f) {
        val distance = -rawPosition
        return -EdgeRubberBandSlots * tanh(distance / EdgeRubberBandSlots)
    }
    if (rawPosition > maxIndex) {
        val distance = rawPosition - maxIndex
        return maxIndex + EdgeRubberBandSlots * tanh(distance / EdgeRubberBandSlots)
    }
    return rawPosition
}

internal fun releaseTargetIndex(position: Float, velocitySlotsPerSecond: Float, count: Int): Int {
    val maxIndex = (count - 1).coerceAtLeast(0)
    val projection = (velocitySlotsPerSecond * ReleaseProjectionSeconds)
        .coerceIn(-MaxReleaseProjectionSlots, MaxReleaseProjectionSlots)
    val projectedTarget = (position + projection).roundToInt()
    val target = when {
        velocitySlotsPerSecond >= MinimumFlingSlotsPerSecond -> {
            maxOf(projectedTarget, floor(position).toInt() + 1)
        }
        velocitySlotsPerSecond <= -MinimumFlingSlotsPerSecond -> {
            minOf(projectedTarget, ceil(position).toInt() - 1)
        }
        else -> position.roundToInt()
    }
    return target.coerceIn(0, maxIndex)
}

internal fun snapInitialVelocity(position: Float, velocitySlotsPerSecond: Float, count: Int): Float {
    val maxIndex = (count - 1).coerceAtLeast(0).toFloat()
    val pushingPastStart = position < 0f && velocitySlotsPerSecond < 0f
    val pushingPastEnd = position > maxIndex && velocitySlotsPerSecond > 0f
    if (pushingPastStart || pushingPastEnd) return 0f
    return velocitySlotsPerSecond.coerceIn(
        -MaxSnapVelocitySlotsPerSecond,
        MaxSnapVelocitySlotsPerSecond,
    )
}

internal fun reboundInitialVelocity(position: Float, targetIndex: Int, velocitySlotsPerSecond: Float): Float {
    val delta = targetIndex - position
    return when {
        abs(delta) < 0.001f -> velocitySlotsPerSecond * 0.35f
        velocitySlotsPerSecond * delta > 0f -> velocitySlotsPerSecond * 0.72f
        // Releasing between slots must return to the nearer slot instead of being carried
        // farther away by residual velocity first.
        else -> 0f
    }
}

/**
 * Shared drag + snap state for pill-style selectors (floating dock and segmented controls).
 * Touches interrupt an in-flight spring without jumping. Horizontal drags track the pointer
 * continuously, resist softly at the ends, and release into the settled slot with the gesture's
 * velocity preserved. Discrete taps glide across a fixed-duration Bezier curve instead.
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
        private set
    private var touching = false
    var dragging by mutableStateOf(false)
        private set
    private var animJob: Job? = null
    private var pressFeedbackJob: Job? = null
    private var animationGeneration = 0L
    private var settlingTargetIndex: Int? = null
    private var currentVelocity = 0f

    val displayPosition: Float get() = position

    fun activeIndex(selectedIndex: Int): Int =
        if (dragging) {
            position.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
        } else {
            selectedIndex
        }

    internal fun beginPress() {
        animationGeneration += 1
        animJob?.cancel()
        animJob = null
        settlingTargetIndex = null
        currentVelocity = 0f
        touching = true
        pressFeedbackJob?.cancel()
        pressFeedbackJob = scope.launch {
            delay(PressFeedbackDelayMillis)
            if (touching && !dragging) pressed = true
        }
    }

    internal fun releasePress() {
        touching = false
        pressFeedbackJob?.cancel()
        pressFeedbackJob = null
        pressed = false
    }

    internal fun beginDrag(rawPosition: Float) {
        currentVelocity = 0f
        pressFeedbackJob?.cancel()
        pressFeedbackJob = null
        pressed = true
        dragging = true
        position = rubberBandDragPosition(rawPosition, (count - 1).coerceAtLeast(0).toFloat())
    }

    internal fun setDragPosition(rawPosition: Float) {
        position = rubberBandDragPosition(rawPosition, (count - 1).coerceAtLeast(0).toFloat())
    }

    internal fun settleTo(
        targetIndex: Int,
        initialVelocity: Float? = null,
        motion: SnapMotion = SnapMotion.Slide,
    ) {
        val target = targetIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
        if (settlingTargetIndex == target && animJob != null) return

        val inheritedVelocity = if (animJob != null && motion == SnapMotion.Elastic) currentVelocity else 0f
        val velocity = if (motion == SnapMotion.Elastic) initialVelocity ?: inheritedVelocity else 0f
        animationGeneration += 1
        val generation = animationGeneration
        animJob?.cancel()
        dragging = false
        settlingTargetIndex = target
        currentVelocity = velocity
        val targetValue = target.toFloat()
        val start = position
        if (abs(targetValue - start) < 0.001f && abs(velocity) < 0.05f) {
            position = targetValue
            settlingTargetIndex = null
            animJob = null
            currentVelocity = 0f
            return
        }

        val distance = abs(targetValue - start)
        val reboundVelocity = if (motion == SnapMotion.Elastic) {
            reboundInitialVelocity(start, target, velocity)
        } else {
            0f
        }
        animJob = scope.launch {
            var completed = false
            try {
                if (motion == SnapMotion.Elastic) {
                    animate(
                        initialValue = start,
                        targetValue = targetValue,
                        initialVelocity = reboundVelocity,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = 420f,
                            visibilityThreshold = 0.0005f,
                        ),
                    ) { value, motionVelocity ->
                        if (generation == animationGeneration) {
                            position = value
                            currentVelocity = motionVelocity
                        }
                    }
                } else {
                    animate(
                        initialValue = start,
                        targetValue = targetValue,
                        animationSpec = tween(
                            durationMillis = slideDurationMillis(distance),
                            easing = DockSlideEase,
                        ),
                    ) { value, _ ->
                        if (generation == animationGeneration) {
                            position = value
                            currentVelocity = 0f
                        }
                    }
                }
                completed = true
            } finally {
                if (generation == animationGeneration) {
                    if (completed) position = targetValue
                    animJob = null
                    settlingTargetIndex = null
                    currentVelocity = 0f
                }
            }
        }
    }

    internal fun finishTapWithoutDrag(selectedIndex: Int) {
        releasePress()
        // The child tab already started the selection spring; do not settle back to the old slot.
        if (settlingTargetIndex != null && animJob != null) return
        settleTo(selectedIndex)
    }

    internal fun selectIndex(targetIndex: Int) {
        releasePress()
        dragging = false
        settleTo(targetIndex)
    }

    internal fun animateTo(target: Float) {
        if (dragging || touching) return
        settleTo(target.roundToInt())
    }

    internal fun isSettlingTo(targetIndex: Int): Boolean =
        settlingTargetIndex == targetIndex && animJob != null

    internal fun isHoldingPointer(): Boolean = touching
}

@Composable
fun rememberIndexDragState(selectedIndex: Int, count: Int): IndexDragState {
    val safeCount = count.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val state = remember(safeCount) {
        IndexDragState(selectedIndex.coerceIn(0, safeCount - 1), safeCount, scope)
    }
    LaunchedEffect(selectedIndex, safeCount) {
        val target = selectedIndex.coerceIn(0, (safeCount - 1).coerceAtLeast(0))
        if (!state.dragging && !state.isHoldingPointer() && !state.isSettlingTo(target)) {
            state.animateTo(target.toFloat())
        }
    }
    return state
}

@Composable
fun Modifier.indexDragGesture(
    state: IndexDragState,
    stepPx: Float,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
): Modifier {
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    return pointerInput(state, stepPx, state.count) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            state.beginPress()
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            val startPos = state.position
            var accumulated = 0f
            val slopChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                change.consume()
                accumulated = overSlop
            }
            if (slopChange == null || stepPx <= 0.5f || state.count <= 1) {
                state.finishTapWithoutDrag(currentSelectedIndex)
                return@awaitEachGesture
            }
            velocityTracker.addPosition(slopChange.uptimeMillis, slopChange.position)
            state.beginDrag(startPos + accumulated / stepPx)
            drag(slopChange.id) { change ->
                accumulated += change.position.x - change.previousPosition.x
                if (change.pressed && change.position.x != change.previousPosition.x) {
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                }
                state.setDragPosition(startPos + accumulated / stepPx)
                change.consume()
            }
            val velocitySlotsPerSecond = velocityTracker.calculateVelocity().x / stepPx
            val target = releaseTargetIndex(state.position, velocitySlotsPerSecond, state.count)
            val initialVelocity = snapInitialVelocity(state.position, velocitySlotsPerSecond, state.count)
            state.releasePress()
            state.settleTo(target, initialVelocity, SnapMotion.Elastic)
            if (target != currentSelectedIndex) {
                currentOnSelect(target)
            }
        }
    }
}
