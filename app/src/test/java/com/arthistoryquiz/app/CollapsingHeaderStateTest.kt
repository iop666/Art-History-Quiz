package com.arthistoryquiz.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.arthistoryquiz.app.ui.components.CollapsingHeaderState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

class CollapsingHeaderStateTest {

    @Test
    fun expandsWhenInertialScrollReturnsContentToTop() {
        val state = CollapsingHeaderState(
            scope = CoroutineScope(Dispatchers.Unconfined),
            collapseDistancePx = 1_000f,
        )

        state.connection.onPreScroll(
            available = Offset(0f, -600f),
            source = NestedScrollSource.UserInput,
        )
        assertEquals(0.6f, state.progress, 0.001f)

        val consumedByHeader = state.connection.onPostScroll(
            consumed = Offset(0f, 600f),
            available = Offset(0f, 600f),
            source = NestedScrollSource.SideEffect,
        )

        assertEquals(600f, consumedByHeader.y, 0.001f)
        assertEquals(0f, state.progress, 0.001f)
    }

    @Test
    fun expandsOnlyFromDownwardDeltaLeftAfterContentReachesTop() {
        val state = CollapsingHeaderState(
            scope = CoroutineScope(Dispatchers.Unconfined),
            collapseDistancePx = 1_000f,
        )

        state.connection.onPreScroll(
            available = Offset(0f, -600f),
            source = NestedScrollSource.UserInput,
        )
        assertEquals(0.6f, state.progress, 0.001f)

        state.connection.onPostScroll(
            consumed = Offset(0f, 300f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertEquals(0.6f, state.progress, 0.001f)

        val consumedByHeader = state.connection.onPostScroll(
            consumed = Offset(0f, 200f),
            available = Offset(0f, 400f),
            source = NestedScrollSource.UserInput,
        )
        assertEquals(400f, consumedByHeader.y, 0.001f)
        assertEquals(0.2f, state.progress, 0.001f)
    }
}
