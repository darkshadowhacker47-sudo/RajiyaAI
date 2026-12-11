package com.rajiya.ai.data.gemini

/** Every failure the UI can show. Carries no secrets. */
sealed class GeminiError {
    data object MissingKey : GeminiError()
    data object InvalidKey : GeminiError()
    data object Quota : GeminiError()
    data object ModelNotFound : GeminiError()
    data class Server(val code: Int) : GeminiError()
    data object NoInternet : GeminiError()
    data object Timeout : GeminiError()
    data class Blocked(val reason: String?) : GeminiError()
    data object EmptyResponse : GeminiError()
    data class BadRequest(val detail: String?) : GeminiError()
    data class Unknown(val detail: String?) : GeminiError()
    data object SecureStorageFailed : GeminiError()

    /** Errors where sending the user to Settings is the useful next step. */
    val isKeyProblem: Boolean get() = this is MissingKey || this is InvalidKey || this is ModelNotFound
}

class GeminiException(val error: GeminiError) : Exception()
