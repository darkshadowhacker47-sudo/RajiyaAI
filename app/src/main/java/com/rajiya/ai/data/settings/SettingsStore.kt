package com.rajiya.ai.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.rajiya.ai.data.gemini.AppSettings
import com.rajiya.ai.data.gemini.LiveModel
import com.rajiya.ai.data.gemini.LiveVoice
import com.rajiya.ai.data.gemini.ReplyLanguage
import com.rajiya.ai.data.gemini.TextModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The API key lives only in EncryptedSharedPreferences. Model and language are not secret and use
 * ordinary SharedPreferences. Nothing here logs.
 */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val securePrefs: SharedPreferences? by lazy { openSecurePrefs() }

    fun setModel(model: TextModel) {
        prefs.edit().putString(KEY_MODEL, model.name).apply()
        _settings.value = _settings.value.copy(model = model)
    }

    fun setLanguage(language: ReplyLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
        _settings.value = _settings.value.copy(language = language)
    }

    fun setLiveModel(model: LiveModel) {
        prefs.edit().putString(KEY_LIVE_MODEL, model.name).apply()
        _settings.value = _settings.value.copy(liveModel = model)
    }

    fun setVoice(voice: LiveVoice) {
        prefs.edit().putString(KEY_VOICE, voice.name).apply()
        _settings.value = _settings.value.copy(voice = voice)
    }

    /** Blocking (Keystore access): call from a background dispatcher. */
    fun readApiKey(): String? =
        try {
            securePrefs?.getString(KEY_API, null)?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }

    /** Blocking. Pass null to remove the key. Returns false if secure storage failed. */
    fun writeApiKey(key: String?): Boolean =
        try {
            val secure = securePrefs ?: return false
            val editor = secure.edit()
            if (key == null) editor.remove(KEY_API) else editor.putString(KEY_API, key)
            editor.commit()
        } catch (e: Exception) {
            false
        }

    private fun readSettings() = AppSettings(
        model = TextModel.fromName(prefs.getString(KEY_MODEL, null)),
        language = ReplyLanguage.fromName(prefs.getString(KEY_LANGUAGE, null)),
        liveModel = LiveModel.fromName(prefs.getString(KEY_LIVE_MODEL, null)),
        voice = LiveVoice.fromName(prefs.getString(KEY_VOICE, null))
    )

    private fun openSecurePrefs(): SharedPreferences? {
        fun create(): SharedPreferences {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                appContext,
                SECURE_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
        return try {
            create()
        } catch (e: Exception) {
            // The Keystore key was invalidated or the file is corrupt: the old key cannot be
            // decrypted anyway, so start clean and let the user paste the key again.
            try {
                appContext.deleteSharedPreferences(SECURE_FILE)
                create()
            } catch (e2: Exception) {
                null
            }
        }
    }

    private companion object {
        const val PREFS_FILE = "rajiya_settings"
        const val SECURE_FILE = "rajiya_secure"
        const val KEY_MODEL = "text_model"
        const val KEY_LANGUAGE = "reply_language"
        const val KEY_LIVE_MODEL = "live_model"
        const val KEY_VOICE = "live_voice"
        const val KEY_API = "gemini_api_key"
    }
}
