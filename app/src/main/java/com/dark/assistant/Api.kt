package com.dark.assistant

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Change to your own panel address (HTTPS)
const val BASE = "https://darkai.kesug.com/index.php"

class ApiError(val code: Int, message: String) : Exception(message)

object Token {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("dark", null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder("dark", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return g.generateKey()
    }
    private fun prefs(c: Context) = c.getSharedPreferences("auth", Context.MODE_PRIVATE)
    fun save(c: Context, token: String) {
        val x = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = x.iv + x.doFinal(token.toByteArray())
        prefs(c).edit().putString("t", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
    }
    fun load(c: Context): String? = runCatching {
        val data = Base64.decode(prefs(c).getString("t", null)!!, Base64.NO_WRAP)
        val x = Cipher.getInstance("AES/GCM/NoPadding")
        x.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        String(x.doFinal(data, 12, data.size - 12))
    }.getOrNull()
    fun clear(c: Context) = prefs(c).edit().clear().apply()
}

fun deviceInfo(c: Context) = JSONObject()
    .put("device_id", Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID))
    .put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
    .put("android", Build.VERSION.RELEASE)
    .put("app_version", "1.0.0")

suspend fun api(c: Context, name: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
    val h = URL("$BASE?api=$name").openConnection() as HttpURLConnection
    try {
        h.connectTimeout = 15000; h.readTimeout = 15000
        Token.load(c)?.let { h.setRequestProperty("Authorization", "Bearer $it") }
        if (body != null) {
            h.requestMethod = "POST"; h.doOutput = true
            h.setRequestProperty("Content-Type", "application/json")
            h.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = h.responseCode
        val text = (if (code < 400) h.inputStream else h.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        val json = runCatching { JSONObject(text) }.getOrElse { throw ApiError(code, "Bad server response ($code)") }
        if (code >= 400) throw ApiError(code, json.optString("error", "Error $code"))
        json
    } finally { h.disconnect() }
}
