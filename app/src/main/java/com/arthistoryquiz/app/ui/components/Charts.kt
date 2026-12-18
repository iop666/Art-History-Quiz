package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.DayActivity
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.min
import kotlin.random.Random

@Composable
fun WeeklyBarChart(
    weekly: List<DayActivity>,
    goal: Int,
    modifier: Modifier = Modifier,
    barColor: Color = ArtTheme.colors.accent,
    maxBarHeight: Dp = 100.dp,
) {
    val colors = ArtTheme.colors
    val maxValue = maxOf(goal.coerceAtLeast(1), weekly.maxOfOrNull { it.count } ?: 0, 1)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        weekly.forEachIndexed { index, day ->
            val target = (day.count.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
            val animated by animateFloatAsState(
                targetValue = target,
                animationSpec = tween(durationMillis = 520, delayMillis = index * 42, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "bar_${day.date}",
            )
            val isToday = index == weekly.lastIndex
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (day.count > 0) day.count.toString() else "",
                    style = ArtType.Caption2,
                    color = if (isToday) colors.accent else colors.labelSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .height(maxBarHeight)
                        .width(16.dp)
                        .clip(ArtShapes.pill)
                        .background(colors.fillTertiary),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val fillHeight = maxBarHeight * animated.coerceAtLeast(if (day.count > 0) 0.08f else 0f)
                    if (day.count > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(fillHeight)
                                .clip(ArtShapes.pill)
                                .background(
                                    if (isToday) {
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(barColor.copy(alpha = 0.72f), barColor),
                                        )
                                    } else {
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(barColor.copy(alpha = 0.35f), barColor.copy(alpha = 0.62f)),
                                        )
                                    },
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = weekdayLabel(day.date.dayOfWeek),
                    style = ArtType.Caption1Medium,
                    color = if (isToday) colors.accent else colors.labelSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun weekdayLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "一"
    DayOfWeek.TUESDAY -> "二"
    DayOfWeek.WEDNESDAY -> "三"
    DayOfWeek.THURSDAY -> "四"
    DayOfWeek.FRIDAY -> "五"
    DayOfWeek.SATURDAY -> "六"
    DayOfWeek.SUNDAY -> "日"
}

private data class ConfettiParticle(
    val x: Float,
    val velocityX: Float,
    val velocityY: Float,
    val gravity: Float,
    val size: Float,
    val colorIndex: Int,
    val rotationSpeed: Float,
    val delay: Float,
    val isCircle: Boolean,
)

@Composable
fun ConfettiBurst(
    trigger: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ArtTheme.colors
    val palette = remember(colors) {
        listOf(colors.accent, colors.orange, colors.purple, colors.green, colors.yellow, colors.pink, colors.cyan)
    }
    val particles = remember {
        val random = Random(20261218)
        List(52) {
            ConfettiParticle(
                x = random.nextFloat(),
                velocityX = (random.nextFloat() - 0.5f) * 0.85f,
                velocityY = 0.55f + random.nextFloat() * 0.55f,
                gravity = 0.95f + random.nextFloat() * 0.5f,
                size = 5f + random.nextFloat() * 7f,
                colorIndex = random.nextInt(7),
                rotationSpeed = (random.nextFloat() - 0.5f) * 820f,
                delay = random.nextFloat() * 0.14f,
                isCircle = random.nextBoolean(),
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger) {
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(durationMillis = 1900, easing = LinearEasing))
        }
    }
    androidx.compose.foundation.Canvas(modifier = modifier.fillMaxSize()) {
        val raw = progress.value
        if (!trigger || raw <= 0f || raw >= 1f) return@Canvas
        val w = size.width
        val h = size.height
        particles.forEach { p ->
            val t = ((raw - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val startX = w * (0.5f + (p.x - 0.5f) * 0.12f)
            val startY = h * 0.34f
            val x = startX + p.velocityX * w * t
            val y = startY - p.velocityY * h * 0.72f * t + p.gravity * h * 0.88f * t * t
            val fade = if (t > 0.72f) ((1f - t) / 0.28f).coerceIn(0f, 1f) else 1f
            val color = palette[p.colorIndex % palette.size].copy(alpha = fade)
            val s = p.size * density
            rotate(degrees = p.rotationSpeed * t, pivot = Offset(x, y)) {
                if (p.isCircle) {
                    drawCircle(color = color, radius = s * 0.52f, center = Offset(x, y))
                } else {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x - s / 2f, y - s * 0.34f),
                        size = Size(s, s * 0.68f),
                        cornerRadius = CornerRadius(s * 0.2f, s * 0.2f),
                    )
                }
            }
        }
    }
}
