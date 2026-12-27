package com.arthistoryquiz.app.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.ThemeMode
import com.arthistoryquiz.app.data.model.UserSettings

@Composable
fun resolveDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ArtHistoryTheme(
    settings: UserSettings,
    content: @Composable () -> Unit,
) {
    val dark = resolveDarkTheme(settings.themeMode)
    val accent = AccentChoice.fromKey(settings.accentKey)
    val colors = remember(dark, accent, settings.customAccentHex) {
        buildArtColors(dark, accent, settings.customAccentHex)
    }
    val colorScheme = remember(colors, dark) {
        if (dark) {
            darkColorScheme(
                primary = colors.accent,
                onPrimary = Color.White,
                primaryContainer = colors.accentSoft,
                onPrimaryContainer = colors.accent,
                secondary = colors.accent,
                onSecondary = Color.White,
                background = colors.background,
                onBackground = colors.labelPrimary,
                surface = colors.groupedSecondary,
                onSurface = colors.labelPrimary,
                surfaceVariant = colors.groupedTertiary,
                onSurfaceVariant = colors.labelSecondary,
                outline = colors.separatorOpaque,
                outlineVariant = colors.separator,
                error = colors.red,
                onError = Color.White,
                scrim = Color.Black,
            )
        } else {
            lightColorScheme(
                primary = colors.accent,
                onPrimary = Color.White,
                primaryContainer = colors.accentSoft,
                onPrimaryContainer = colors.accent,
                secondary = colors.accent,
                onSecondary = Color.White,
                background = colors.background,
                onBackground = colors.labelPrimary,
                surface = colors.groupedSecondary,
                onSurface = colors.labelPrimary,
                surfaceVariant = colors.groupedTertiary,
                onSurfaceVariant = colors.labelSecondary,
                outline = colors.separatorOpaque,
                outlineVariant = colors.separator,
                error = colors.red,
                onError = Color.White,
                scrim = Color.Black,
            )
        }
    }
    val typography = remember { ArtType.materialTypography() }
    val shapes = remember {
        Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(24.dp),
            large = RoundedCornerShape(30.dp),
            extraLarge = RoundedCornerShape(38.dp),
        )
    }

    val view = LocalView.current
    DisposableEffect(view, dark, colors.background) {
        val window = (view.context as? Activity)?.window
        if (!view.isInEditMode && window != null) {
            val background = ColorDrawable(colors.background.toArgb())
            val applyWindow = {
                // Keep the native window background in sync with the Compose theme so a light
                // theme switch never reveals the previous dark window surface for a frame.
                window.setBackgroundDrawable(background)
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                applyWindow()
            } else {
                view.post { applyWindow() }
            }
        }
        onDispose { }
    }

    CompositionLocalProvider(LocalArtColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
