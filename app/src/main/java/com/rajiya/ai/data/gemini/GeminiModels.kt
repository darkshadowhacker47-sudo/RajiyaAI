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

/**
 * Gemini Live models. IDs checked against ai.google.dev/gemini-api/docs/live-api on 2026-12-12.
 * Neither accepts thinkingConfig in setup, so none is ever sent.
 */
enum class LiveModel(val id: String, val displayName: String, @StringRes val descriptionRes: Int) {
    GEMINI_3_8_LIVE("gemini-3.8-live", "Gemini 3.8 Live", R.string.live_model_desc),
    GEMINI_3_8_LIVE_EXTENDED(
        "gemini-3.8-live-extended-thinking",
        "Gemini 3.8 Live Extended Thinking",
        R.string.live_model_ext_desc
    );

    companion object {
        val DEFAULT = GEMINI_3_8_LIVE
        fun fromName(name: String?): LiveModel = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** A hand-picked subset of the 30 prebuilt Live voices (names and traits from the official voice table). */
enum class LiveVoice(val apiName: String, val trait: String) {
    PUCK("Puck", "Upbeat, male (default)"),
    KORE("Kore", "Firm, female"),
    CHARON("Charon", "Informative, male"),
    AOEDE("Aoede", "Breezy, female"),
    FENRIR("Fenrir", "Excitable, male"),
    LEDA("Leda", "Youthful, female"),
    ORUS("Orus", "Firm, male"),
    ZEPHYR("Zephyr", "Bright, female"),
    SULAFAT("Sulafat", "Warm, female"),
    ACHIRD("Achird", "Friendly, male"),
    UMBRIEL("Umbriel", "Easy-going, male"),
    GACRUX("Gacrux", "Mature, female");

    companion object {
        val DEFAULT = PUCK
        fun fromName(name: String?): LiveVoice = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

data class AppSettings(
    val model: TextModel = TextModel.DEFAULT,
    val language: ReplyLanguage = ReplyLanguage.DEFAULT,
    val liveModel: LiveModel = LiveModel.DEFAULT,
    val voice: LiveVoice = LiveVoice.DEFAULT
)

object SystemPrompt {
    private const val BASE =
        "You are RAJIYA, an intelligent personal AI assistant. You communicate naturally, understand " +
            "Bangla, English, and Banglish, and respond in the user's preferred language. You are helpful, " +
            "polite, intelligent, and conversational. Your goal is to make the user's experience feel like " +
            "talking to a real personal AI assistant."

    fun buildVoice(language: ReplyLanguage): String =
        build(language) + " You are speaking out loud in a live voice conversation: keep replies short, " +
            "natural and conversational, and do not use markdown, lists or emoji."

    fun build(language: ReplyLanguage): String = BASE + " " + when (language) {
        ReplyLanguage.SAME_AS_USER ->
            "Reply in the same language the user writes in (Bangla, English, or Banglish)."
        ReplyLanguage.BANGLA ->
            "Always reply in Bangla using Bengali script, unless the user explicitly asks for another language."
        ReplyLanguage.ENGLISH ->
            "Always reply in English, unless the user explicitly asks for another language."
    }
}
