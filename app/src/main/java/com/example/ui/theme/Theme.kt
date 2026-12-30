package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BitCamColorScheme = darkColorScheme(
    primary = BitBlue,
    onPrimary = BitTextPrimary,
    primaryContainer = BitBlueDark,
    onPrimaryContainer = BitTextPrimary,
    secondary = BitYellow,
    onSecondary = BitBlack,
    background = BitBlack,
    onBackground = BitTextPrimary,
    surface = BitCard,
    onSurface = BitTextPrimary,
    surfaceVariant = BitCardElevated,
    onSurfaceVariant = BitTextSecondary,
    outline = BitDivider,
    error = BitRed,
    onError = BitTextPrimary
)

@Composable
fun BitCamTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BitCamColorScheme,
        typography = Typography,
        content = content
    )
}
