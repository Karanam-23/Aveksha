package com.example.smartcctv.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.NeonGreen,
    onPrimary = AppColors.Black,
    surface = AppColors.Surface1,
    onSurface = AppColors.TextPrimary,
    background = AppColors.Black,
    onBackground = AppColors.TextPrimary,
    error = AppColors.AlertRed,
    onError = AppColors.TextPrimary
)

@Composable
fun AvekshaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
