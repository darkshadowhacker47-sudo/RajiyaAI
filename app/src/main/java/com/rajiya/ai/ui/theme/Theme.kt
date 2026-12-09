package com.rajiya.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RajiyaColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidBlack,
    secondary = ElectricBlue,
    onSecondary = IceWhite,
    background = VoidBlack,
    onBackground = IceWhite,
    surface = NavySurface,
    onSurface = IceWhite,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = MutedBlue,
    outline = ElectricBlue,
    error = ErrorRed
)

/** RAJIYA AI is always dark: a deliberate sci-fi look, independent of the system theme. */
@Composable
fun RajiyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RajiyaColorScheme,
        typography = RajiyaTypography,
        content = content
    )
}
