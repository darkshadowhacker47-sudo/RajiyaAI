package com.dark.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gray = Color(0xFF808080)

@Composable
fun DarkTheme(light: Boolean, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (light) lightColorScheme(
        primary = Color.Black, onPrimary = Color.White,
        background = Color.White, surface = Color.White,
        onBackground = Color.Black, onSurface = Color.Black, outline = Color(0xFFD9D9D9)
    ) else darkColorScheme(
        primary = Color.White, onPrimary = Color.Black,
        background = Color.Black, surface = Color.Black,
        onBackground = Color.White, onSurface = Color.White, outline = Color(0xFF262626),
        surfaceVariant = Color(0xFF262626), secondaryContainer = Color(0xFF262626)
    ),
    content = { androidx.compose.material3.Surface(content = content) }
)
