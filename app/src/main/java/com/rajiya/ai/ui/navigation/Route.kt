package com.rajiya.ai.ui.navigation

sealed class Route(val path: String) {
    data object Home : Route("home")
    data object Chat : Route("chat")
    data object Voice : Route("voice")
    data object Settings : Route("settings")
    data object About : Route("about")
}
