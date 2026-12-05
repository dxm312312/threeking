package com.example.threeking.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val InkColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    secondary = Cinnabar,
    onSecondary = Paper,
    tertiary = Paper,
    background = Ink,
    onBackground = Paper,
    surface = InkSurface,
    onSurface = Paper,
    surfaceVariant = Color(0xFF3A2E22),
    onSurfaceVariant = Paper,
)

@Composable
fun ThreeKingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = InkColorScheme,
        typography = Typography,
        content = content,
    )
}
