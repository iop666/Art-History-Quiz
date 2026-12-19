package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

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
    hazeState: HazeState? = null,
) {
    val colors = ArtTheme.colors
    val count = items.size.coerceAtLeast(1)
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    val dragState = rememberIndexDragState(selectedIndex, count)
    val activeIndex by remember(selectedIndex) {
        derivedStateOf { dragState.activeIndex(selectedIndex) }
    }
    val pressScale by animateFloatAsState(
        targetValue = if (dragState.pressed) 0.94f else 1f,
        animationSpec = if (dragState.pressed) tween(110, easing = PressEaseOut) else tween(300, easing = ReleaseEaseOutBack),
        label = "dockPressScale",
    )
    val dockFill = if (hazeState != null) colors.tabBarFill.copy(alpha = 0.18f) else colors.tabBarFill
    val dockHazeModifier = if (hazeState != null) {
        Modifier.hazeEffect(state = hazeState) {
            blurRadius = 24.dp
            tints = listOf(HazeTint(colors.tabBarFill.copy(alpha = 0.18f)))
            noiseFactor = 0.04f
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .height(66.dp)
            .shadow(24.dp, ArtShapes.pill, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
            .clip(ArtShapes.pill)
            .then(dockHazeModifier)
            .background(dockFill)
            .border(1.dp, colors.glassStrokeTop.copy(alpha = 0.36f), ArtShapes.pill)
            .padding(6.dp),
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
                        state = dragState,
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
                                scaleX = pressScale
                                scaleY = pressScale
                                translationX = dragState.displayPosition * stepPx
                            }
                            .shadow(4.dp, ArtShapes.pill, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
                            .clip(ArtShapes.pill)
                            .background(colors.tabSelectedFill)
                            .border(1.dp, colors.glassStrokeTop.copy(alpha = 0.55f), ArtShapes.pill),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = sideGap),
                    ) {
                        items.forEachIndexed { index, item ->
                            val selected = index == selectedIndex
                            val highlighted = index == activeIndex
                            val tint by animateColorAsState(
                                targetValue = if (highlighted) colors.accent else colors.tabUnselected,
                                animationSpec = tween(140),
                                label = "tabTint",
                            )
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
                                        onClick = { if (!selected) onSelect(item.route) },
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
