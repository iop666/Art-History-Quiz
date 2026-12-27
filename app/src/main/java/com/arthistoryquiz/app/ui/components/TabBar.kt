package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType

private const val DockHeightDp = 66f
private const val DockInsetDp = 6f
private const val SelectedBorderAlpha = 0.55f

private data class OpaqueCapsuleColors(
    val fillTop: Color,
    val fillBottom: Color,
    val rimTop: Color,
    val rimBottom: Color,
)

private fun compositeOpaque(
    foreground: Color,
    background: Color,
    alpha: Float = foreground.alpha,
): Color {
    val coverage = alpha.coerceIn(0f, 1f)
    val backgroundWeight = 1f - coverage
    return Color(
        red = foreground.red * coverage + background.red * backgroundWeight,
        green = foreground.green * coverage + background.green * backgroundWeight,
        blue = foreground.blue * coverage + background.blue * backgroundWeight,
        alpha = 1f,
    )
}

data class TabBarItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun FloatingTabBar(
    items: List<TabBarItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    dragState: IndexDragState? = null,
) {
    val colors = ArtTheme.colors
    val count = items.size.coerceAtLeast(1)
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    val activeDragState = dragState ?: rememberIndexDragState(selectedIndex, count)
    val activeIndex by remember(selectedIndex) {
        derivedStateOf { activeDragState.activeIndex(selectedIndex) }
    }
    val pressed = activeDragState.pressed
    // Read the animated value only inside graphicsLayer so press/drag frames update the
    // capsule layer without recomposing the four tabs or their labels.
    val jellyProgress by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = if (pressed) 0.68f else 0.52f,
            stiffness = if (pressed) 720f else 560f,
            visibilityThreshold = 0.001f,
        ),
        label = "dockJellyProgress",
    )

    val dockBottom = remember(
        colors.dark,
        colors.tabBarFill,
        colors.groupedPrimary,
    ) {
        if (colors.dark) {
            lerp(colors.tabBarFill, Color.Black, 0.34f)
        } else {
            lerp(colors.tabBarFill, colors.groupedPrimary, 0.72f)
        }
    }
    val dockFillBrush = remember(colors.tabBarFill, dockBottom) {
        Brush.verticalGradient(listOf(colors.tabBarFill, dockBottom))
    }
    val dockShadow = remember(colors.dark) {
        // Figma Tab Bars / Materials export: outer shadow is dy 8, blur 7.5, black 2% light
        // and 4% dark. Android's native elevation shadow maps closest without runtime blur work.
        Color.Black.copy(alpha = if (colors.dark) 0.04f else 0.02f)
    }
    val capsuleColors = remember(
        colors.tabSelectedFill,
        colors.glassStrokeTop,
        colors.tabBarFill,
        dockBottom,
    ) {
        // The dock is opaque and fixed, so pre-composite the capsule over its known backdrop once.
        // The capsule then draws only opaque colors with no alpha blending.
        val backdropTop = lerp(colors.tabBarFill, dockBottom, DockInsetDp / DockHeightDp)
        val backdropBottom = lerp(
            colors.tabBarFill,
            dockBottom,
            (DockHeightDp - DockInsetDp) / DockHeightDp,
        )
        val fillTop = compositeOpaque(colors.tabSelectedFill, backdropTop)
        val fillBottom = compositeOpaque(colors.tabSelectedFill, backdropBottom)
        OpaqueCapsuleColors(
            fillTop = fillTop,
            fillBottom = fillBottom,
            rimTop = compositeOpaque(colors.glassStrokeTop, fillTop, SelectedBorderAlpha),
            rimBottom = compositeOpaque(colors.glassStrokeTop, fillBottom, SelectedBorderAlpha),
        )
    }
    val selectedFillBrush = remember(capsuleColors) {
        if (capsuleColors.fillTop == capsuleColors.fillBottom) {
            SolidColor(capsuleColors.fillTop)
        } else {
            Brush.verticalGradient(listOf(capsuleColors.fillTop, capsuleColors.fillBottom))
        }
    }
    val selectedRimBrush = remember(capsuleColors) {
        if (capsuleColors.rimTop == capsuleColors.rimBottom) {
            SolidColor(capsuleColors.rimTop)
        } else {
            Brush.verticalGradient(listOf(capsuleColors.rimTop, capsuleColors.rimBottom))
        }
    }
    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .height(DockHeightDp.dp)
            .shadow(8.dp, ArtShapes.pill, ambientColor = dockShadow, spotColor = dockShadow)
            .clip(ArtShapes.pill)
            .background(dockFillBrush)
            .padding(DockInsetDp.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Geometry: selected capsule = one slot + 12dp; adjacent centers are `step` apart,
            // and the icon row is inset by sideGap so both ends stay flush with the inner bounds.
            val capW: Dp = maxWidth / count + 12.dp
            val step: Dp = if (count > 1) (maxWidth - capW) / (count - 1) else 0.dp
            val sideGap: Dp = ((capW - step) / 2f).coerceAtLeast(0.dp)
            val density = LocalDensity.current
            val stepPx = with(density) { step.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .indexDragGesture(
                        state = activeDragState,
                        stepPx = stepPx,
                        selectedIndex = selectedIndex,
                        onSelect = { index -> items.getOrNull(index)?.let { onSelect(it.route) } },
                    ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .width(capW)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val rawPosition = activeDragState.displayPosition
                                val maxPosition = (count - 1).coerceAtLeast(0).toFloat()
                                val clampedPosition = rawPosition.coerceIn(0f, maxPosition)
                                val edgePull = when {
                                    rawPosition < 0f -> -rawPosition
                                    rawPosition > maxPosition -> rawPosition - maxPosition
                                    else -> 0f
                                }
                                val edgeSquash = (edgePull / EdgeRubberBandSlots).coerceIn(0f, 1f)
                                val jelly = jellyProgress
                                val pressSquash = jelly.coerceAtLeast(0f)
                                // Keep horizontal scale at or below 1 and clamp translation to the
                                // track, so the selected capsule can never cross either side.
                                scaleX = 1f - (0.045f * pressSquash + 0.018f * edgeSquash)
                                scaleY = (1f - 0.055f * jelly + 0.012f * edgeSquash)
                                    .coerceIn(0.94f, 1.03f)
                                translationX = clampedPosition * stepPx
                            }
                            .shadow(4.dp, ArtShapes.pill, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
                            .clip(ArtShapes.pill)
                            .background(selectedFillBrush)
                            .border(1.dp, selectedRimBrush, ArtShapes.pill),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = sideGap),
                    ) {
                        items.forEachIndexed { index, item ->
                            val selected = index == selectedIndex
                            val highlighted = index == activeIndex
                            val tint = if (highlighted) colors.accent else colors.tabUnselected
                            val interaction = remember(item.route) { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(ArtShapes.pill)
                                    .selectable(
                                        selected = selected,
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = {
                                            if (!selected) {
                                                activeDragState.selectIndex(index)
                                                onSelect(item.route)
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        style = ArtType.Caption2.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = tint,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun statusBarTopPadding(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun navigationBarBottomPadding(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
