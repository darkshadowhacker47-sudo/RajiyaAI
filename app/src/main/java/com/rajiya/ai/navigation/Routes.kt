package com.rajiya.ai.navigation

object Routes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    const val VOICE_PATTERN = "voice?autostart={autostart}"
    const val VOICE_ARG = "autostart"

    /** Opens the voice screen and starts the session (after the permission explanation if needed). */
    const val VOICE_START = "voice?autostart=true"
}
