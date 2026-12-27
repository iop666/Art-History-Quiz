package com.arthistoryquiz.app

import com.arthistoryquiz.app.ui.components.releaseTargetIndex
import com.arthistoryquiz.app.ui.components.reboundInitialVelocity
import com.arthistoryquiz.app.ui.components.rubberBandDragPosition
import com.arthistoryquiz.app.ui.components.snapInitialVelocity
import com.arthistoryquiz.app.ui.components.IndexDragState
import com.arthistoryquiz.app.ui.components.slideDurationMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexDragTest {
    @Test
    fun rubberBand_tracksFreelyInsideAndResistsOnlyPastEitherEdge() {
        assertEquals(1.35f, rubberBandDragPosition(1.35f, maxIndex = 3f), 0.0001f)

        val beforeStart = rubberBandDragPosition(-0.5f, maxIndex = 3f)
        assertTrue(beforeStart in -0.085f..0f)
        assertTrue(-beforeStart < 0.5f)

        val nearStart = rubberBandDragPosition(-0.02f, maxIndex = 3f)
        assertTrue(nearStart in -0.02f..0f)
        assertTrue(-nearStart < 0.02f)

        val pastEnd = rubberBandDragPosition(3.5f, maxIndex = 3f)
        assertTrue(pastEnd in 3f..3.085f)
        assertTrue(pastEnd - 3f < 0.5f)

        assertEquals(0f, rubberBandDragPosition(-2f, maxIndex = 0f), 0f)
    }

    @Test
    fun releaseTarget_usesNearestSlotWithoutVelocity() {
        assertEquals(0, releaseTargetIndex(position = 0.49f, velocitySlotsPerSecond = 0f, count = 4))
        assertEquals(1, releaseTargetIndex(position = 0.51f, velocitySlotsPerSecond = 0f, count = 4))
        assertEquals(3, releaseTargetIndex(position = 3.1f, velocitySlotsPerSecond = 0f, count = 4))
    }

    @Test
    fun releaseTarget_returnsToNearestSlotForOrdinaryRelease() {
        assertEquals(
            0,
            releaseTargetIndex(position = 0.42f, velocitySlotsPerSecond = 3.8f, count = 4),
        )
        assertEquals(
            1,
            releaseTargetIndex(position = 0.58f, velocitySlotsPerSecond = -3.8f, count = 4),
        )
    }

    @Test
    fun releaseTarget_letsAFlickCrossTheMidpointButNotMergeSlots() {
        assertEquals(1, releaseTargetIndex(position = 0.05f, velocitySlotsPerSecond = 10f, count = 4))
        assertEquals(0, releaseTargetIndex(position = 0.95f, velocitySlotsPerSecond = -10f, count = 4))
        assertEquals(3, releaseTargetIndex(position = 2f, velocitySlotsPerSecond = 10f, count = 4))
        assertEquals(2, releaseTargetIndex(position = 2.05f, velocitySlotsPerSecond = -10f, count = 4))
        assertEquals(1, releaseTargetIndex(position = 0.25f, velocitySlotsPerSecond = 10f, count = 4))
        assertEquals(0, releaseTargetIndex(position = 0.75f, velocitySlotsPerSecond = -10f, count = 4))
        assertEquals(0, releaseTargetIndex(position = 0.25f, velocitySlotsPerSecond = -10f, count = 4))
        assertEquals(3, releaseTargetIndex(position = 3.01f, velocitySlotsPerSecond = 50f, count = 4))
        assertEquals(1, releaseTargetIndex(position = 0.75f, velocitySlotsPerSecond = 0.5f, count = 4))
    }

    @Test
    fun snapVelocity_isClampedAndDropsOutwardVelocityAtEnds() {
        assertEquals(14f, snapInitialVelocity(position = 1.2f, velocitySlotsPerSecond = 30f, count = 4), 0f)
        assertEquals(-14f, snapInitialVelocity(position = 1.2f, velocitySlotsPerSecond = -30f, count = 4), 0f)
        assertEquals(0f, snapInitialVelocity(position = -0.02f, velocitySlotsPerSecond = -8f, count = 4), 0f)
        assertEquals(0f, snapInitialVelocity(position = 3.02f, velocitySlotsPerSecond = 8f, count = 4), 0f)
        assertEquals(-8f, snapInitialVelocity(position = 3.02f, velocitySlotsPerSecond = -8f, count = 4), 0f)
    }

    @Test
    fun reboundVelocity_neverCarriesTheCapsuleAwayFromTheNearestSlot() {
        assertEquals(0f, reboundInitialVelocity(position = 0.42f, targetIndex = 0, velocitySlotsPerSecond = 6f), 0f)
        assertEquals(4.32f, reboundInitialVelocity(position = 0.58f, targetIndex = 1, velocitySlotsPerSecond = 6f), 0.0001f)
        assertEquals(-3.5f, reboundInitialVelocity(position = 1.0005f, targetIndex = 1, velocitySlotsPerSecond = -10f), 0.0001f)
    }

    @Test
    fun clickSlideDuration_growsWithTravelDistance() {
        assertEquals(355, slideDurationMillis(1f))
        assertEquals(505, slideDurationMillis(3f))
        assertEquals(280, slideDurationMillis(0f))
    }

    @Test
    fun pressScaleWaitsForLongHoldAndSkipsInstantTapRelease() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val state = IndexDragState(initialIndex = 0, count = 4, scope = scope)

            state.beginPress()
            assertFalse("pressing down alone must not start a scale animation", state.pressed)
            state.releasePress()
            delay(220)
            assertFalse("an instant tap must never activate press scale", state.pressed)

            state.beginPress()
            delay(80)
            assertFalse("press scale should not fire too early", state.pressed)
            delay(65)
            assertTrue("a sustained hold activates press scale", state.pressed)
            state.releasePress()
            assertFalse("release clears press scale immediately", state.pressed)

            state.beginPress()
            state.beginDrag(0.4f)
            assertTrue("starting a real drag also activates press feedback", state.pressed)
            state.releasePress()
        } finally {
            scope.cancel()
        }
    }
}
