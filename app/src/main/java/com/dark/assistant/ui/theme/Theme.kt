package com.dark.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gray = Color(0xFF808080)

@Composable
fun DarkTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Color.White, onPrimary = Color.Black,
        background = Color.Black, surface = Color.Black,
        surfaceVariant = Color(0xFF262626), secondaryContainer = Color(0xFF262626)
    ),
    content = content
)
