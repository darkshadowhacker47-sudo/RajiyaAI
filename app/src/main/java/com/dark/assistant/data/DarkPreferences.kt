package com.dark.assistant.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

val VOICES = listOf("Aoede", "Charon", "Kore", "Fenrir", "Puck", "Leda", "Orus", "Zephyr")

// Settings storage. The API key is only ever kept in the encrypted file.
class DarkPreferences(context: Context) {
    private val plain = context.getSharedPreferences("dark", Context.MODE_PRIVATE)
    private val secure = EncryptedSharedPreferences.create(
        context, "dark_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    var apiKey: String
        get() = secure.getString("key", "") ?: ""
        set(v) = secure.edit().putString("key", v.trim()).apply()
    var voice: String
        get() = plain.getString("voice", "Kore") ?: "Kore"
        set(v) = plain.edit().putString("voice", v).apply()
    var wakeWord: Boolean
        get() = plain.getBoolean("wake", true)
        set(v) = plain.edit().putBoolean("wake", v).apply()
    var lightTheme: Boolean
        get() = plain.getBoolean("light", false)
        set(v) = plain.edit().putBoolean("light", v).apply()
}
