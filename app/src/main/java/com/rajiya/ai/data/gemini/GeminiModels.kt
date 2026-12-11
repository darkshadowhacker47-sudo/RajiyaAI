package com.rajiya.ai.data.gemini

import androidx.annotation.StringRes
import com.rajiya.ai.R

/**
 * Text models offered in Settings. IDs were checked against ai.google.dev/gemini-api/docs/models
 * on 2026-12-11. [thinkingLevel] is sent as generationConfig.thinkingConfig.thinkingLevel when non-null.
 */
enum class TextModel(
    val id: String,
    val displayName: String,
    @StringRes val descriptionRes: Int,
    val thinkingLevel: String?
) {
    GEMINI_3_8_FLASH("gemini-3.8-flash", "Gemini 3.8 Flash", R.string.model_flash_desc, "high"),
    GEMINI_3_1_FLASH_LITE("gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite", R.string.model_lite_desc, null);

    companion object {
        val DEFAULT = GEMINI_3_8_FLASH
        fun fromName(name: String?): TextModel = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class ReplyLanguage(@StringRes val labelRes: Int, val speechTag: String?) {
    SAME_AS_USER(R.string.lang_same, null),
    BANGLA(R.string.lang_bangla, "bn-BD"),
    ENGLISH(R.string.lang_english, "en-US");

    companion object {
        val DEFAULT = SAME_AS_USER
        fun fromName(name: String?): ReplyLanguage = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

data class AppSettings(
    val model: TextModel = TextModel.DEFAULT,
    val language: ReplyLanguage = ReplyLanguage.DEFAULT
)

object SystemPrompt {
    private const val BASE =
        "You are RAJIYA, an intelligent personal AI assistant. You communicate naturally, understand " +
            "Bangla, English, and Banglish, and respond in the user's preferred language. You are helpful, " +
            "polite, intelligent, and conversational. Your goal is to make the user's experience feel like " +
            "talking to a real personal AI assistant."

    fun build(language: ReplyLanguage): String = BASE + " " + when (language) {
        ReplyLanguage.SAME_AS_USER ->
            "Reply in the same language the user writes in (Bangla, English, or Banglish)."
        ReplyLanguage.BANGLA ->
            "Always reply in Bangla using Bengali script, unless the user explicitly asks for another language."
        ReplyLanguage.ENGLISH ->
            "Always reply in English, unless the user explicitly asks for another language."
    }
}
