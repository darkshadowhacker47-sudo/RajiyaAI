package com.rajiya.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RajiyaColors = darkColorScheme(
    primary = Cyan,
    onPrimary = SpaceBlack,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    background = SpaceBlack,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = TextMuted
)

@Composable
fun RajiyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RajiyaColors,
        typography = Typography(),
        content = content
    )
}
