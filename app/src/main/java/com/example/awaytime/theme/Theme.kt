package com.example.awaytime.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = ElectricVioletSoft,
    onPrimary = ObsidianCanvas,
    primaryContainer = ElectricViolet,
    secondary = MindfulEmerald,
    tertiary = SoftCyan,
    background = ObsidianCanvas,
    surface = ObsidianSurface,
    surfaceVariant = ObsidianSurfaceElevated,
    onSecondary = ObsidianCanvas,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder
)

@Composable
fun AwaytimeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
