package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize

enum class ArtButtonStyle { PRIMARY, TINTED, GLASS, DESTRUCTIVE, PLAIN, ON_HERO }

@Composable
fun ArtButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: ArtButtonStyle = ArtButtonStyle.PRIMARY,
    size: ButtonSize = ButtonSize.LARGE,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = ArtTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val height = when (size) {
        ButtonSize.LARGE -> 54.dp
        ButtonSize.MEDIUM -> 46.dp
        ButtonSize.SMALL -> 36.dp
    }
    val horizontal = when (size) {
        ButtonSize.LARGE -> 26.dp
        ButtonSize.MEDIUM -> 20.dp
        ButtonSize.SMALL -> 14.dp
    }
    val iconSize = when (size) {
        ButtonSize.LARGE -> 20.dp
        ButtonSize.MEDIUM -> 18.dp
        ButtonSize.SMALL -> 15.dp
    }
    val textStyle = when (size) {
        ButtonSize.SMALL -> ArtType.ButtonSmall.copy(fontSize = 14.sp)
        ButtonSize.MEDIUM -> ArtType.ButtonSmall
        ButtonSize.LARGE -> ArtType.Button
    }

    val contentColor = when (style) {
        ArtButtonStyle.PRIMARY, ArtButtonStyle.DESTRUCTIVE -> Color.White
        ArtButtonStyle.TINTED, ArtButtonStyle.PLAIN -> colors.accent
        ArtButtonStyle.GLASS -> colors.labelPrimary
        ArtButtonStyle.ON_HERO -> colors.accentStrong
    }

    var surface = modifier
        .height(height)
        .pressScale(interaction, enabled && !loading, if (size == ButtonSize.SMALL) 0.94f else 0.96f)
        .alpha(if (enabled) 1f else 0.45f)

    surface = when (style) {
        ArtButtonStyle.PRIMARY -> surface
            .shadow(14.dp, ArtShapes.pill, ambientColor = colors.accent.copy(alpha = 0.42f), spotColor = colors.accent.copy(alpha = 0.42f))
            .clip(ArtShapes.pill)
            .background(Brush.verticalGradient(listOf(colors.accent, colors.accentStrong)))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.04f))),
                ArtShapes.pill,
            )
        ArtButtonStyle.DESTRUCTIVE -> surface
            .shadow(12.dp, ArtShapes.pill, ambientColor = colors.red.copy(alpha = 0.34f), spotColor = colors.red.copy(alpha = 0.34f))
            .clip(ArtShapes.pill)
            .background(Brush.verticalGradient(listOf(colors.red, Color(0xFFD51F27))))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.04f))),
                ArtShapes.pill,
            )
        ArtButtonStyle.TINTED -> surface
            .clip(ArtShapes.pill)
            .background(colors.accent.copy(alpha = if (colors.dark) 0.22f else 0.13f))
            .border(1.dp, colors.accent.copy(alpha = 0.14f), ArtShapes.pill)
        ArtButtonStyle.GLASS -> surface.glassSurface(ArtShapes.pill, elevation = 8.dp)
        ArtButtonStyle.PLAIN -> surface
        ArtButtonStyle.ON_HERO -> surface
            .glassSurface(ArtShapes.pill, colorTop = Color.White.copy(alpha = 0.98f), colorBottom = Color(0xFFF1F6FF), elevation = 10.dp)
    }

    Row(
        modifier = surface.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled && !loading,
            role = Role.Button,
            onClick = onClick,
        ).padding(horizontal = horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(iconSize),
                color = contentColor,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(9.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
            if (text.isNotBlank()) Spacer(Modifier.width(if (size == ButtonSize.SMALL) 5.dp else 8.dp))
        }
        if (text.isNotBlank()) {
            Text(
                text = text,
                style = textStyle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ArtIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ArtButtonStyle = ArtButtonStyle.GLASS,
    size: Dp = 46.dp,
    iconSize: Dp = 21.dp,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val colors = ArtTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = CircleShape
    val contentColor = tint ?: when (style) {
        ArtButtonStyle.PRIMARY, ArtButtonStyle.DESTRUCTIVE -> Color.White
        ArtButtonStyle.TINTED, ArtButtonStyle.PLAIN -> colors.accent
        ArtButtonStyle.GLASS, ArtButtonStyle.ON_HERO -> colors.labelPrimary
    }
    var surface = modifier
        .size(size)
        .pressScale(interaction, enabled, 0.90f)
        .alpha(if (enabled) 1f else 0.4f)
    surface = when (style) {
        ArtButtonStyle.PRIMARY -> surface
            .shadow(10.dp, shape, ambientColor = colors.accent.copy(alpha = 0.4f), spotColor = colors.accent.copy(alpha = 0.4f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.accent, colors.accentStrong)))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
        ArtButtonStyle.TINTED -> surface
            .clip(shape)
            .background(colors.accent.copy(alpha = if (colors.dark) 0.22f else 0.13f))
            .border(1.dp, colors.accent.copy(alpha = 0.14f), shape)
        ArtButtonStyle.DESTRUCTIVE -> surface
            .clip(shape)
            .background(colors.red)
            .border(1.dp, Color.White.copy(alpha = 0.3f), shape)
        ArtButtonStyle.PLAIN -> surface
        ArtButtonStyle.GLASS, ArtButtonStyle.ON_HERO -> surface.glassSurface(shape, elevation = 10.dp)
    }
    Box(
        modifier = surface.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun GlassToast(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = ArtTheme.colors
    Row(
        modifier = modifier
            .glassSurface(ArtShapes.pill, colorTop = if (colors.dark) colors.groupedTertiary else colors.groupedSecondary, elevation = 20.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(message, style = ArtType.SubheadlineMedium, color = colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun FullWidthButtonDividerSpacer() {
    Spacer(Modifier.fillMaxWidth().height(12.dp))
}
