package com.example.valoranttracker.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ValorantColorScheme = darkColorScheme(
    primary = ValRed,
    onPrimary = Color.White,
    secondary = ValCyan,
    onSecondary = Color.Black,
    tertiary = ValGreen,
    background = ValDarkBg,
    onBackground = ValWhite,
    surface = ValCardBg,
    onSurface = ValWhite,
    surfaceVariant = ValCardAltBg,
    onSurfaceVariant = ValGray,
    outline = ValDivider
)

@Composable
fun ValorantTrackerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ValorantColorScheme,
        typography = Typography,
        content = content
    )
}
