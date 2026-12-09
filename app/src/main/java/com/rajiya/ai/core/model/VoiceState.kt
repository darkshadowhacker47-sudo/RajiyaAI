package com.rajiya.ai.core.model

import androidx.annotation.StringRes
import com.rajiya.ai.R

/** Lifecycle state of the voice conversation. Driven by real audio sessions from Phase 4. */
enum class VoiceState(@StringRes val labelRes: Int) {
    DISCONNECTED(R.string.voice_disconnected),
    CONNECTING(R.string.voice_connecting),
    LISTENING(R.string.voice_listening),
    THINKING(R.string.voice_thinking),
    SPEAKING(R.string.voice_speaking)
}
