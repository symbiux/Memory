package com.symbiux.memory.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// Large rounded corners for cards, photos, and floating controls.
val MemoryShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

// True when the user turned on "Remove animations" in Android Accessibility settings.
val LocalReduceMotion = staticCompositionLocalOf { false }

// Tracks whether the active theme is dark so components can pick exact contrast colours.
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private fun buildLightScheme(accent: AccentOption) = lightColorScheme(
    primary = accent.color,
    onPrimary = Color.White,
    primaryContainer = accent.softContainerLight,
    onPrimaryContainer = LightText,
    secondary = LightSecondaryText,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightText,
    background = LightBackground,
    onBackground = LightText,
    surface = LightCard,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightSecondaryText,
    surfaceContainerLowest = LightCard,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightCard,
    surfaceContainerHigh = Color(0xFFECEFF4),
    surfaceContainerHighest = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFDFE5EC),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private fun buildDarkScheme(accent: AccentOption) = darkColorScheme(
    primary = accent.color,
    onPrimary = Color.White,
    primaryContainer = accent.softContainerDark,
    onPrimaryContainer = DarkText,
    secondary = DarkSecondaryText,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkText,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkCard,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkSecondaryText,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = Color(0xFF131B24),
    surfaceContainer = DarkCard,
    surfaceContainerHigh = Color(0xFF212D3C),
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF263342),
    error = Color(0xFFFF897D),
    onError = Color(0xFF690005)
)

private fun buildAmoledScheme(accent: AccentOption) = darkColorScheme(
    primary = accent.color,
    onPrimary = Color.White,
    primaryContainer = accent.softContainerDark,
    onPrimaryContainer = DarkText,
    secondary = DarkSecondaryText,
    onSecondary = AmoledBackground,
    secondaryContainer = AmoledSurfaceVariant,
    onSecondaryContainer = DarkText,
    background = AmoledBackground,
    onBackground = DarkText,
    surface = AmoledCard,
    onSurface = DarkText,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = DarkSecondaryText,
    surfaceContainerLowest = AmoledBackground,
    surfaceContainerLow = Color(0xFF070A0E),
    surfaceContainer = AmoledCard,
    surfaceContainerHigh = Color(0xFF131922),
    surfaceContainerHighest = AmoledSurfaceVariant,
    outline = AmoledOutline,
    outlineVariant = Color(0xFF1D2430),
    error = Color(0xFFFF897D),
    onError = Color(0xFF690005)
)

@Composable
fun MemoryTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accent: AccentOption = AccentOption.COBALT,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    // Read the phone's animation scale so we turn off transitions if "Remove animations" is on.
    val reduceMotion = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val scheme = when {
        !isDark -> buildLightScheme(accent)
        amoledBlack -> buildAmoledScheme(accent)
        else -> buildDarkScheme(accent)
    }

    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MemoryTypography,
            shapes = MemoryShapes
        ) {
            androidx.compose.material3.ProvideTextStyle(
                value = MemoryTypography.bodyLarge,
                content = content
            )
        }
    }
}
