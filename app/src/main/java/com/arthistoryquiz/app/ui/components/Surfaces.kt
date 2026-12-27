package com.arthistoryquiz.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme

/** Translucent material surface with a restrained stroke and ambient shadow. */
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
        .background(top)
    if (border) {
        modifier = modifier.border(
            width = 1.dp,
            color = colors.glassStrokeTop.copy(alpha = minOf(colors.glassStrokeTop.alpha, 0.36f)),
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

/** Neutral system background behind grouped content and translucent materials. */
@Composable
fun SystemBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ArtTheme.colors
    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        content()
    }
}

data class CategoryTone(val main: Color, val soft: Color)

@Composable
fun categoryTone(key: String): CategoryTone {
    val c = ArtTheme.colors
    return when (Math.floorMod(key.hashCode(), 8)) {
        0 -> CategoryTone(c.accent, c.accentSoft)
        1 -> CategoryTone(c.orange, c.orangeSoft)
        2 -> CategoryTone(c.purple, c.purpleSoft)
        3 -> CategoryTone(c.teal, c.tealSoft)
        4 -> CategoryTone(c.indigo, c.indigoSoft)
        5 -> CategoryTone(c.pink, c.pinkSoft)
        6 -> CategoryTone(c.green, c.greenSoft)
        else -> CategoryTone(c.cyan, c.cyanSoft)
    }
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
