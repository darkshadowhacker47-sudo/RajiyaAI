package com.dark.assistant

import android.graphics.Color
import android.os.Bundle
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.dark.assistant.data.DarkPreferences
import com.dark.assistant.ui.settings.SettingsScreen
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dark.assistant.ui.home.HomeScreen
import com.dark.assistant.ui.theme.DarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val prefs = DarkPreferences(this)
        setContent {
            var light by remember { mutableStateOf(prefs.lightTheme) }
            var settings by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(light) {
                val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DarkTheme(light) {
                AnimatedContent(settings, label = "screen", transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                }) { open ->
                    if (open) SettingsScreen(prefs, light, { light = it; prefs.lightTheme = it }) { settings = false }
                    else HomeScreen(prefs.apiKey.isNotEmpty()) { settings = true }
                }
            }
        }
    }
}
