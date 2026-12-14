package com.rajiya.ai.voice

/** Everything that can end or block a voice session. Never carries the API key. */
sealed class VoiceError {
    data object MissingKey : VoiceError()
    data object InvalidKey : VoiceError()
    data object Quota : VoiceError()
    data class ModelUnavailable(val reason: String?) : VoiceError()
    data class SetupRejected(val reason: String?) : VoiceError()
    data object NoInternet : VoiceError()
    data object ConnectTimeout : VoiceError()
    data object ConnectionLost : VoiceError()
    data object SessionLimit : VoiceError()
    data class ServerClosed(val reason: String?) : VoiceError()
    data object MicUnavailable : VoiceError()
    data object MicBlocked : VoiceError()
    data object SpeakerFailed : VoiceError()
    data object AudioFocusLost : VoiceError()

    /** Errors where changing the key or model in Settings is the useful next step. */
    val suggestsSettings: Boolean
        get() = this is MissingKey || this is InvalidKey || this is ModelUnavailable || this is SetupRejected
}

enum class VoiceNotice { NONE, GOING_AWAY, RECONNECTING }

enum class TranscriptRole { USER, ASSISTANT }

data class TranscriptLine(
    val id: Long,
    val role: TranscriptRole,
    val text: String,
    val finished: Boolean
)

data class VoiceUiState(
    val state: com.rajiya.ai.core.model.VoiceState = com.rajiya.ai.core.model.VoiceState.DISCONNECTED,
    val error: VoiceError? = null,
    val transcript: List<TranscriptLine> = emptyList(),
    val micPaused: Boolean = false,
    /** The user muted the microphone: no audio is being sent. */
    val muted: Boolean = false,
    /** False when the server refused session resumption / compression, so sessions end at the time limit. */
    val longSessions: Boolean = true,
    val notice: VoiceNotice = VoiceNotice.NONE
)
