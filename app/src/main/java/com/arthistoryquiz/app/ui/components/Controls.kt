package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.ui.theme.ArtMotion
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import kotlin.math.roundToInt

@Composable
fun SegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ArtTheme.colors
    val selectedFill = if (colors.dark) Color(0x45FFFFFF) else Color(0xFFFFFFFF)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(ArtShapes.pill)
            .background(colors.fillTertiary)
            .border(1.dp, colors.separator.copy(alpha = colors.separator.alpha * 0.8f), ArtShapes.pill)
            .padding(3.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val count = items.size.coerceAtLeast(1)
            val itemWidth = maxWidth / count
            val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * safeIndex,
                animationSpec = ArtMotion.springDp(),
                label = "segmentedOffset",
            )
            if (items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .shadow(3.dp, ArtShapes.pill, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
                        .clip(ArtShapes.pill)
                        .background(selectedFill)
                        .border(1.dp, colors.glassStrokeTop.copy(alpha = 0.6f), ArtShapes.pill),
                )
            }
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (selected) colors.labelPrimary else colors.labelSecondary,
                        animationSpec = tween(180),
                        label = "segmentedText",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(ArtShapes.pill)
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = ArtType.SubheadlineMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArtSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ArtTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.green else colors.fillPrimary,
        animationSpec = tween(200),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "switchThumb",
    )
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(ArtShapes.pill)
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(28.dp)
                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.2f))
                .clip(CircleShape)
                .background(Color.White)
                .border(0.5.dp, Color.Black.copy(alpha = 0.05f), CircleShape),
        )
    }
}

@Composable
fun ArtSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    step: Float = 0f,
    label: String = "",
) {
    val colors = ArtTheme.colors
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics {
                if (label.isNotBlank()) contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
            },
    ) {
        val width = maxWidth
        val trackHeight = 5.dp
        val thumbSize = 28.dp
        val usable = (width - thumbSize).coerceAtLeast(1.dp)
        val thumbX = usable * fraction
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(valueRange, step, width) {
                    fun updateFromX(x: Float) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val rawFraction = ((x - thumbSize.toPx() / 2f) / (w - thumbSize.toPx()).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        var newValue = valueRange.start + rawFraction * (valueRange.endInclusive - valueRange.start)
                        if (step > 0f) {
                            val stepsCount = ((newValue - valueRange.start) / step).roundToInt()
                            newValue = (valueRange.start + stepsCount * step).coerceIn(valueRange.start, valueRange.endInclusive)
                        }
                        currentOnValueChange(newValue)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        updateFromX(down.position.x)
                        down.consume()
                        drag(down.id) { change ->
                            updateFromX(change.position.x)
                            change.consume()
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbSize / 2f)
                    .width((width - thumbSize).coerceAtLeast(1.dp))
                    .height(trackHeight)
                    .clip(ArtShapes.pill)
                    .background(colors.fillTertiary),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbSize / 2f)
                    .width((usable * fraction).coerceAtLeast(0.dp))
                    .height(trackHeight)
                    .clip(ArtShapes.pill)
                    .background(Brush.horizontalGradient(listOf(colors.accent.copy(alpha = 0.72f), colors.accent))),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbX)
                    .size(thumbSize)
                    .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.22f))
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.04f), CircleShape),
            )
        }
    }
}

@Composable
fun PillTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = ArtTheme.colors.accent,
    filled: Boolean = false,
    icon: ImageVector? = null,
) {
    val contentColor = if (filled) Color.White else color
    Row(
        modifier = modifier
            .clip(ArtShapes.pill)
            .background(if (filled) color else color.copy(alpha = if (ArtTheme.colors.dark) 0.2f else 0.12f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LinearProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = ArtTheme.colors.accent,
    trackColor: Color = ArtTheme.colors.fillTertiary,
    animate: Boolean = true,
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animate) spring(dampingRatio = 0.82f, stiffness = 300f) else tween(0),
        label = "linearProgress",
    )
    val shown = if (animate) animated else target
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(ArtShapes.pill)
            .background(trackColor),
    ) {
        if (shown > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(shown)
                    .clip(ArtShapes.pill)
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.72f), color))),
            )
        }
    }
}

@Composable
fun MasteryRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    strokeWidth: Dp = 9.dp,
    color: Color = ArtTheme.colors.accent,
    trackColor: Color = ArtTheme.colors.fillTertiary,
    animate: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 220f),
        label = "ringProgress",
    )
    val shown = if (animate) animated else target
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (shown > 0.002f) {
                val brush = Brush.sweepGradient(
                    colors = listOf(color.copy(alpha = 0.55f), color, color),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                )
                drawArc(
                    brush = brush,
                    startAngle = -90f,
                    sweepAngle = 360f * shown,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}
