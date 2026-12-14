package com.rajiya.ai.data.gemini

/** One entry of GET /v1beta/models: all ids it answers to, and its supportedGenerationMethods. */
data class ModelInfo(val ids: Set<String>, val methods: Set<String>)

enum class Availability { UNKNOWN, CHECKING, AVAILABLE, NOT_LISTED, NO_METHOD }

data class ModelsUiState(
    val checking: Boolean = false,
    val models: List<ModelInfo>? = null,
    val error: GeminiError? = null
) {
    /** [requiredMethod]: "generateContent" for text models, "bidiGenerateContent" for Live models. */
    fun availabilityOf(id: String, requiredMethod: String): Availability {
        if (checking) return Availability.CHECKING
        val list = models ?: return Availability.UNKNOWN
        val info = list.firstOrNull { id in it.ids } ?: return Availability.NOT_LISTED
        if (info.methods.isEmpty()) return Availability.AVAILABLE // nothing advertised: cannot tell, assume usable
        return if (info.methods.any { it.equals(requiredMethod, ignoreCase = true) }) Availability.AVAILABLE
        else Availability.NO_METHOD
    }
}

object GenerationMethod {
    const val TEXT = "generateContent"
    const val LIVE = "bidiGenerateContent"
}
