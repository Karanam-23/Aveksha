package com.example.smartcctv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Theme data class to pass colors through composition
data class AvekshaColorScheme(
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val borderStrong: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textQuaternary: Color,
    val accent: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val isDark: Boolean,
    val cardElevation: Dp,
    val cardShadowAlpha: Float
)

val AvekshaLightColorScheme = AvekshaColorScheme(
    background      = AvekshaColors.LightBackground,
    surface         = AvekshaColors.LightSurface,
    surface2        = AvekshaColors.LightSurface2,
    surface3        = AvekshaColors.LightSurface3,
    surfaceVariant  = AvekshaColors.LightSurfaceVariant,
    border          = AvekshaColors.LightBorder,
    outline         = AvekshaColors.LightBorder,
    borderStrong    = AvekshaColors.LightBorderStrong,
    divider         = AvekshaColors.LightDivider,
    textPrimary     = AvekshaColors.LightTextPrimary,
    textSecondary   = AvekshaColors.LightTextSecondary,
    textTertiary    = AvekshaColors.LightTextTertiary,
    textQuaternary  = AvekshaColors.LightTextQuaternary,
    accent          = AvekshaColors.Accent,
    isDark          = false,
    cardElevation   = 2.dp,
    cardShadowAlpha = 0.08f
)

val AvekshaDarkColorScheme = AvekshaColorScheme(
    background      = AvekshaColors.DarkBackground,
    surface         = AvekshaColors.DarkSurface,
    surface2        = AvekshaColors.DarkSurface2,
    surface3        = AvekshaColors.DarkSurface3,
    surfaceVariant  = AvekshaColors.DarkSurfaceVariant,
    border          = AvekshaColors.DarkBorder,
    outline         = AvekshaColors.DarkBorder,
    borderStrong    = AvekshaColors.DarkBorderStrong,
    divider         = AvekshaColors.DarkDivider,
    textPrimary     = AvekshaColors.DarkTextPrimary,
    textSecondary   = AvekshaColors.DarkTextSecondary,
    textTertiary    = AvekshaColors.DarkTextTertiary,
    textQuaternary  = AvekshaColors.DarkTextQuaternary,
    accent          = AvekshaColors.Accent,
    isDark          = true,
    cardElevation   = 0.dp,
    cardShadowAlpha = 0f
)

// CompositionLocal
val LocalAvekshaColors = staticCompositionLocalOf { 
    AvekshaLightColorScheme 
}

val LocalAvekshaThemeIsDark = staticCompositionLocalOf { 
    false 
}

// Access anywhere via:
// val colors = LocalAvekshaColors.current

@Composable
fun AvekshaTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (isDark) AvekshaDarkColorScheme 
                 else AvekshaLightColorScheme

    val materialColors = if (isDark) darkColorScheme(
        background = colors.background,
        surface = colors.surface,
        primary = AvekshaColors.Accent,
        onPrimary = Color.White,
        onBackground = colors.textPrimary,
        onSurface = colors.textPrimary,
        outline = colors.border,
        error = AvekshaColors.Danger
    ) else lightColorScheme(
        background = colors.background,
        surface = colors.surface,
        primary = AvekshaColors.Accent,
        onPrimary = Color.White,
        onBackground = colors.textPrimary,
        onSurface = colors.textPrimary,
        outline = colors.border,
        error = AvekshaColors.Danger
    )

    CompositionLocalProvider(
        LocalAvekshaColors provides colors,
        LocalAvekshaThemeIsDark provides isDark
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}

// Convenience extension
object AvekshaTheme {
    val colors: AvekshaColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalAvekshaColors.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalAvekshaThemeIsDark.current
}
