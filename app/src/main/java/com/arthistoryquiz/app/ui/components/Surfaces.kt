package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme

/**
 * Liquid Glass base surface derived from the iOS 27 Materials kit:
 * translucent fill, specular top/bottom stroke and a soft ambient shadow.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape = ArtShapes.card,
    colorTop: Color? = null,
    colorBottom: Color? = null,
    elevation: Dp = 16.dp,
    border: Boolean = true,
): Modifier {
    val colors = ArtTheme.colors
    val top = colorTop ?: colors.glassFillTop
    val bottom = colorBottom ?: colors.glassFillBottom
    var modifier = this
    if (elevation > 0.dp) {
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = colors.glassShadow,
            spotColor = colors.glassShadow,
        )
    }
    modifier = modifier
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)))
    if (border) {
        modifier = modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(colors.glassStrokeTop, colors.glassStrokeBottom),
            ),
            shape = shape,
        )
    }
    return modifier
}

@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 640f),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = ArtShapes.card,
    onClick: (() -> Unit)? = null,
    elevation: Dp = 16.dp,
    padding: PaddingValues = PaddingValues(18.dp),
    colorTop: Color? = null,
    colorBottom: Color? = null,
    border: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        Column(
            modifier = modifier
                .pressScale(interaction)
                .glassSurface(shape, colorTop, colorBottom, elevation, border)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(padding),
            content = content,
        )
    } else {
        Column(
            modifier = modifier
                .glassSurface(shape, colorTop, colorBottom, elevation, border)
                .padding(padding),
            content = content,
        )
    }
}

/**
 * Soft, slowly drifting color field behind glass surfaces so translucency reads clearly.
 * Only the draw phase reads the animated phase, keeping recomposition costs at zero.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ArtTheme.colors
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 21000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraPhase",
    )
    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = phase.value
            val w = size.width
            val h = size.height
            val blueAlpha = if (colors.dark) 0.27f else 0.20f
            val warmAlpha = if (colors.dark) 0.13f else 0.14f
            val violetAlpha = if (colors.dark) 0.14f else 0.10f

            fun blob(color: Color, cx: Float, cy: Float, radius: Float) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = color.alpha * 0.35f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(cx, cy),
                )
            }
            blob(colors.accent.copy(alpha = blueAlpha), w * (0.05f + 0.14f * p), h * (0.02f + 0.05f * p), w * 0.86f)
            blob(colors.orange.copy(alpha = warmAlpha), w * (0.98f - 0.18f * p), h * (0.15f + 0.07f * p), w * 0.70f)
            blob(colors.purple.copy(alpha = violetAlpha), w * (0.42f + 0.20f * (p - 0.5f)), h * (0.58f - 0.06f * p), w * 0.78f)
        }
        content()
    }
}

data class CategoryTone(val main: Color, val soft: Color)

@Composable
fun categoryTone(key: String): CategoryTone {
    val c = ArtTheme.colors
    val tones = listOf(
        CategoryTone(c.accent, c.accentSoft),
        CategoryTone(c.orange, c.orangeSoft),
        CategoryTone(c.purple, c.purpleSoft),
        CategoryTone(c.teal, c.tealSoft),
        CategoryTone(c.indigo, c.indigoSoft),
        CategoryTone(c.pink, c.pinkSoft),
        CategoryTone(c.green, c.greenSoft),
        CategoryTone(c.cyan, c.cyanSoft),
    )
    return tones[Math.floorMod(key.hashCode(), tones.size)]
}

/** A compact rounded square used for leading icons across lists and cards. */
@Composable
fun IconTile(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = RoundedCornerShape(13.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.size(size).clip(shape).background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
