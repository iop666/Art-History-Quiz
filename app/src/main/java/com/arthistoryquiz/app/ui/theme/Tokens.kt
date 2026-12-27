package com.arthistoryquiz.app.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.AccentChoice
import java.util.Locale

/**
 * Design tokens for the iOS 27 / Liquid Glass visual language.
 * Color values follow the kit's Light / Dark variables; motion follows iOS-like springs.
 */
@Immutable
data class ArtColors(
    val dark: Boolean,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val background: Color,
    val groupedPrimary: Color,
    val groupedSecondary: Color,
    val groupedTertiary: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val labelQuaternary: Color,
    val separator: Color,
    val separatorOpaque: Color,
    val fillPrimary: Color,
    val fillSecondary: Color,
    val fillTertiary: Color,
    val fillQuaternary: Color,
    val red: Color,
    val redSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val orange: Color,
    val orangeSoft: Color,
    val yellow: Color,
    val yellowSoft: Color,
    val purple: Color,
    val purpleSoft: Color,
    val pink: Color,
    val pinkSoft: Color,
    val cyan: Color,
    val cyanSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val brown: Color,
    val overlay: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassStrokeTop: Color,
    val glassStrokeBottom: Color,
    val glassShadow: Color,
    val sheetBackground: Color,
    val tabBarFill: Color,
    val tabBarStroke: Color,
    val tabSelectedFill: Color,
    val tabUnselected: Color,
    val cardHighlight: Color,
    val onHero: Color,
    val heroMuted: Color,
)

val LocalArtColors = staticCompositionLocalOf<ArtColors> {
    error("ArtHistoryTheme not provided")
}

object ArtTheme {
    val colors: ArtColors
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalArtColors.current
}

object AccentPalette {
    data class Spec(val light: Long, val dark: Long, val strongLight: Long, val strongDark: Long, val softLight: Long, val softDark: Long)

    private val specs = mapOf(
        AccentChoice.BLUE to Spec(0xFF0088FF, 0xFF0091FF, 0xFF0066D6, 0xFF0073E6, 0xFFE5F3FF, 0xFF0A2540),
        AccentChoice.ORANGE to Spec(0xFFFF8D28, 0xFFFF9230, 0xFFE06B08, 0xFFD97706, 0xFFFFF1E3, 0xFF3B2410),
        AccentChoice.PURPLE to Spec(0xFFCB30E0, 0xFFDB34F0, 0xFF9D1CB0, 0xFFB01FC4, 0xFFF8E8FB, 0xFF341338),
        AccentChoice.GREEN to Spec(0xFF1FAE5A, 0xFF30D158, 0xFF138548, 0xFF1DA84C, 0xFFE4F7EC, 0xFF0E2C1B),
        AccentChoice.RED to Spec(0xFFFF383C, 0xFFFF4245, 0xFFD91F27, 0xFFE02B2F, 0xFFFFE9E9, 0xFF3B1416),
    )
    private val customKeyPattern = Regex("^custom:#([0-9A-Fa-f]{6})$")

    fun parseCustomHex(key: String?): Int? {
        val match = customKeyPattern.matchEntire(key.orEmpty().trim()) ?: return null
        return match.groupValues[1].toInt(16) and 0xFFFFFF
    }

    fun customKey(color: Color): String = customKey(color.toArgb() and 0xFFFFFF)

    fun customKey(rgb: Int): String = String.format(Locale.ROOT, "custom:#%06X", rgb and 0xFFFFFF)

    private fun customSpec(rgb: Int): Spec {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        fun mix(channel: Int, target: Int, amount: Float): Int = (channel + (target - channel) * amount).toInt().coerceIn(0, 255)
        fun mixed(target: Int, amount: Float): Int = (mix(r, target, amount) shl 16) or
            (mix(g, target, amount) shl 8) or mix(b, target, amount)
        val luminance = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        val darkBase = mixed(0xFFFFFF, if (luminance < 0.32f) 0.26f else 0.04f)
        return Spec(
            light = 0xFF000000L or rgb.toLong(),
            dark = 0xFF000000L or darkBase.toLong(),
            strongLight = 0xFF000000L or mixed(0x000000, 0.24f).toLong(),
            strongDark = 0xFF000000L or mixed(0x000000, 0.12f).toLong(),
            softLight = 0xFF000000L or mixed(0xFFFFFF, 0.86f).toLong(),
            softDark = 0xFF000000L or mixed(0x0A0A0C, 0.78f).toLong(),
        )
    }

    private fun spec(choice: AccentChoice, customHex: Int?): Spec =
        if (choice.isCustom) customSpec(customHex ?: 0x0088FF) else specs.getValue(choice)

    fun accent(choice: AccentChoice, dark: Boolean, customHex: Int? = null): Color = Color(spec(choice, customHex).let { if (dark) it.dark else it.light })
    fun strong(choice: AccentChoice, dark: Boolean, customHex: Int? = null): Color = Color(spec(choice, customHex).let { if (dark) it.strongDark else it.strongLight })
    fun soft(choice: AccentChoice, dark: Boolean, customHex: Int? = null): Color = Color(spec(choice, customHex).let { if (dark) it.softDark else it.softLight })
}

fun buildArtColors(
    dark: Boolean,
    choice: AccentChoice,
    customHex: Int? = null,
): ArtColors {
    val accent = AccentPalette.accent(choice, dark, customHex)
    val accentStrong = AccentPalette.strong(choice, dark, customHex)
    val accentSoft = AccentPalette.soft(choice, dark, customHex)
    return if (!dark) {
        ArtColors(
            dark = false,
            accent = accent,
            accentStrong = accentStrong,
            accentSoft = accentSoft,
            onAccent = Color.White,
            background = Color(0xFFF2F2F7),
            groupedPrimary = Color(0xFFF2F2F7),
            groupedSecondary = Color(0xFFFFFFFF),
            groupedTertiary = Color(0xFFF2F2F7),
            labelPrimary = Color(0xFF000000),
            labelSecondary = Color(0x993C3C43),
            labelTertiary = Color(0x4D3C3C43),
            labelQuaternary = Color(0x2E3C3C43),
            separator = Color(0x1F000000),
            separatorOpaque = Color(0xFFC6C6C8),
            fillPrimary = Color(0x33787880),
            fillSecondary = Color(0x29787880),
            fillTertiary = Color(0x1F767680),
            fillQuaternary = Color(0x14747480),
            red = Color(0xFFFF383C),
            redSoft = Color(0xFFFFEBEC),
            green = Color(0xFF34C759),
            greenSoft = Color(0xFFE7F8EC),
            orange = Color(0xFFFF8D28),
            orangeSoft = Color(0xFFFFF1E2),
            yellow = Color(0xFFFFCC00),
            yellowSoft = Color(0xFFFFF7D9),
            purple = Color(0xFFCB30E0),
            purpleSoft = Color(0xFFF8E8FB),
            pink = Color(0xFFFF2D55),
            pinkSoft = Color(0xFFFFE8ED),
            cyan = Color(0xFF00C0E8),
            cyanSoft = Color(0xFFE3F8FD),
            teal = Color(0xFF00B8AA),
            tealSoft = Color(0xFFE0F7F4),
            indigo = Color(0xFF6161F5),
            indigoSoft = Color(0xFFEBEBFE),
            brown = Color(0xFFAC7F5E),
            overlay = Color(0x33000000),
            glassFillTop = Color(0xE0FFFFFF),
            glassFillBottom = Color(0xA6FFFFFF),
            glassStrokeTop = Color(0xF2FFFFFF),
            glassStrokeBottom = Color(0x59FFFFFF),
            glassShadow = Color(0x14000000),
            sheetBackground = Color(0xFFF9F9FB),
            tabBarFill = Color(0xFFF9F9FB),
            tabBarStroke = Color(0xCCFFFFFF),
            tabSelectedFill = Color(0xFFFFFFFF),
            tabUnselected = Color(0x99000000),
            cardHighlight = Color(0xFFFFFFFF),
            onHero = Color.White,
            heroMuted = Color(0xCCFFFFFF),
        )
    } else {
        ArtColors(
            dark = true,
            accent = accent,
            accentStrong = accentStrong,
            accentSoft = accentSoft,
            onAccent = Color.White,
            background = Color(0xFF000000),
            groupedPrimary = Color(0xFF000000),
            groupedSecondary = Color(0xFF1C1C1E),
            groupedTertiary = Color(0xFF2C2C2E),
            labelPrimary = Color(0xFFFFFFFF),
            labelSecondary = Color(0x99EBEBF5),
            labelTertiary = Color(0x4DEBEBF5),
            labelQuaternary = Color(0x2EEBEBF5),
            separator = Color(0x2BFFFFFF),
            separatorOpaque = Color(0xFF38383A),
            fillPrimary = Color(0x3D787880),
            fillSecondary = Color(0x2E787880),
            fillTertiary = Color(0x24787880),
            fillQuaternary = Color(0x1A767680),
            red = Color(0xFFFF4245),
            redSoft = Color(0xFF3A1A1C),
            green = Color(0xFF30D158),
            greenSoft = Color(0xFF132E1D),
            orange = Color(0xFFFF9230),
            orangeSoft = Color(0xFF3A2712),
            yellow = Color(0xFFFFD60A),
            yellowSoft = Color(0xFF3A3312),
            purple = Color(0xFFDB34F0),
            purpleSoft = Color(0xFF33153A),
            pink = Color(0xFFFF3760),
            pinkSoft = Color(0xFF3A1621),
            cyan = Color(0xFF3CD3FE),
            cyanSoft = Color(0xFF0F2F3A),
            teal = Color(0xFF2CD4C5),
            tealSoft = Color(0xFF0D3230),
            indigo = Color(0xFF7C7CFF),
            indigoSoft = Color(0xFF1D1D3D),
            brown = Color(0xFFB78A63),
            overlay = Color(0x7A000000),
            glassFillTop = Color(0x26FFFFFF),
            glassFillBottom = Color(0x12FFFFFF),
            glassStrokeTop = Color(0x42FFFFFF),
            glassStrokeBottom = Color(0x14FFFFFF),
            glassShadow = Color(0x59000000),
            sheetBackground = Color(0xFF1C1C1E),
            tabBarFill = Color(0xFF1C1C1E),
            tabBarStroke = Color(0x29FFFFFF),
            tabSelectedFill = Color(0x2EFFFFFF),
            tabUnselected = Color(0x99EBEBF5),
            cardHighlight = Color(0xFFFFFFFF),
            onHero = Color.White,
            heroMuted = Color(0xB3FFFFFF),
        )
    }
}

object ArtShapes {
    val card = RoundedCornerShape(28.dp)
    val cardLarge = RoundedCornerShape(34.dp)
    val cardSmall = RoundedCornerShape(20.dp)
    val option = RoundedCornerShape(22.dp)
    val pill = RoundedCornerShape(100.dp)
    val field = RoundedCornerShape(22.dp)
    val sheet = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)
    val artwork = RoundedCornerShape(24.dp)
}

object ArtMotion {
    val standard: CubicBezierEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val accelerate: CubicBezierEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    const val FAST_MS = 180
    const val MEDIUM_MS = 320
    const val SLOW_MS = 540

    fun <T> springFast(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = 720f)
    fun <T> springMedium(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.80f, stiffness = 420f)
    fun <T> springBouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.62f, stiffness = 460f)
    fun springSlide(): FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.86f, stiffness = 340f)
    fun springDp(): FiniteAnimationSpec<androidx.compose.ui.unit.Dp> = spring(dampingRatio = 0.82f, stiffness = 420f)
    fun <T> tweenMedium(): FiniteAnimationSpec<T> = tween(durationMillis = MEDIUM_MS, easing = standard)
    fun <T> tweenFast(): FiniteAnimationSpec<T> = tween(durationMillis = FAST_MS, easing = standard)
}

val BottomSheetCorner: Dp = 38.dp
