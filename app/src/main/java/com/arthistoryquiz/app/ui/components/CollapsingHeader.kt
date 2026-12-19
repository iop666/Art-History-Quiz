package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class CollapsingHeaderState internal constructor(
    private val scope: CoroutineScope,
    private val collapseDistancePx: Float,
) {
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    internal fun onScroll(delta: Float) {
        job?.cancel()
        progress = (progress - delta / collapseDistancePx).coerceIn(0f, 1f)
    }

    fun expand() {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = progress,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) onScroll(available.y)
            return Offset.Zero
        }
    }
}

@Composable
fun rememberCollapsingHeaderState(): CollapsingHeaderState {
    val scope = rememberCoroutineScope()
    val collapseDistancePx = with(LocalDensity.current) { 190.dp.toPx() }
    return remember(scope, collapseDistancePx) { CollapsingHeaderState(scope, collapseDistancePx) }
}

fun Modifier.collapsingHeaderScroll(state: CollapsingHeaderState): Modifier = nestedScroll(state.connection)

@Composable
fun CollapsingHeader(
    title: String,
    progress: Float,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = ArtTheme.colors
    val collapsed = progress.coerceIn(0f, 1f)
    val headerHeight = lerp(112.dp, 54.dp, collapsed)
    val detailsAlpha = (1f - collapsed * 1.35f).coerceIn(0f, 1f)
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background.copy(alpha = (collapsed * 2.5f).coerceIn(0f, 1f)))
                .statusBarsPadding()
                .height(headerHeight)
                .padding(horizontal = 20.dp, vertical = lerp(8.dp, 2.dp, collapsed)),
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow,
                    style = ArtType.Eyebrow,
                    color = colors.accent,
                    modifier = Modifier.alpha(detailsAlpha),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = ArtType.Title1,
                        color = colors.labelPrimary,
                        maxLines = 1,
                    )
                    if (!subtitle.isNullOrBlank() && detailsAlpha > 0.01f) {
                        Text(
                            text = subtitle,
                            style = ArtType.Subheadline,
                            color = colors.labelSecondary.copy(alpha = detailsAlpha),
                            maxLines = 1,
                            modifier = Modifier.alpha(detailsAlpha),
                        )
                    }
                }
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), content = trailing)
            }
        }
        if (collapsed > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(24.dp)
                    .graphicsLayer { translationY = 10.dp.toPx() }
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.background.copy(alpha = collapsed * 0.92f), colors.background.copy(alpha = 0f)),
                        ),
                    ),
            )
        }
    }
}
