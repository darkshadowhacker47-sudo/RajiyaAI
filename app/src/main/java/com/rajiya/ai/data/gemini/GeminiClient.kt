package com.rajiya.ai.data.gemini

import com.rajiya.ai.data.chat.ChatMessage
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Minimal Gemini REST client built on HttpURLConnection + org.json (no extra dependencies).
 * The API key travels only in the x-goog-api-key header, never in the URL, and is never logged.
 */
class GeminiClient {

    /** GET /v1beta/models?pageSize=1. Throws [GeminiException] on any failure. */
    suspend fun testConnection(apiKey: String) {
        val (code, body) = request("GET", "$BASE_URL/models?pageSize=1", apiKey, null)
        if (code !in 200..299) throw GeminiException(mapHttpError(code, body, apiKey))
    }

    /** POST /v1beta/models/{model}:generateContent with the full history. Returns the visible answer text. */
    suspend fun generate(
        apiKey: String,
        model: TextModel,
        systemPrompt: String,
        history: List<ChatMessage>
    ): String {
        val body = buildRequestBody(model, systemPrompt, history).toString()
        val (code, text) = request("POST", "$BASE_URL/models/${model.id}:generateContent", apiKey, body)
        if (code !in 200..299) throw GeminiException(mapHttpError(code, text, apiKey))
        return parseAnswer(text)
    }

    private fun buildRequestBody(model: TextModel, systemPrompt: String, history: List<ChatMessage>): JSONObject {
        val contents = JSONArray()
        history.forEach { m ->
            contents.put(
                JSONObject()
                    .put("role", m.role.apiName)
                    .put("parts", JSONArray().put(JSONObject().put("text", m.text)))
            )
        }
        val root = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)
        model.thinkingLevel?.let { level ->
            root.put(
                "generationConfig",
                JSONObject().put("thinkingConfig", JSONObject().put("thinkingLevel", level))
            )
        }
        return root
    }

    private fun parseAnswer(json: String): String {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw GeminiException(GeminiError.Unknown("invalid response"))
        }

        val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
        if (blockReason.isNotBlank()) throw GeminiException(GeminiError.Blocked(blockReason))

        val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            ?: throw GeminiException(GeminiError.EmptyResponse)

        val answer = StringBuilder()
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue // never show or store thought parts
                answer.append(part.optString("text", ""))
            }
        }
        val result = answer.toString().trim()
        if (result.isNotEmpty()) return result

        val finish = candidate.optString("finishReason").orEmpty()
        if (finish in BLOCKED_FINISH_REASONS) throw GeminiException(GeminiError.Blocked(finish))
        throw GeminiException(GeminiError.EmptyResponse)
    }

    private suspend fun request(method: String, url: String, apiKey: String, body: String?): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
                conn.setRequestProperty("x-goog-api-key", apiKey)
                conn.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                code to text
            } catch (e: SocketTimeoutException) {
                throw GeminiException(GeminiError.Timeout)
            } catch (e: IOException) {
                throw GeminiException(GeminiError.NoInternet)
            } finally {
                conn.disconnect()
            }
        }

    private fun mapHttpError(code: Int, body: String, apiKey: String): GeminiError {
        val message = errorMessage(body)?.replace(apiKey, "***")
        val keyRejected = body.contains("API_KEY_INVALID") ||
            body.contains("API key not valid", ignoreCase = true) ||
            body.contains("API key expired", ignoreCase = true)
        return when {
            code == 400 && keyRejected -> GeminiError.InvalidKey
            code == 400 -> GeminiError.BadRequest(message?.take(200))
            code == 401 || code == 403 -> GeminiError.InvalidKey
            code == 404 -> GeminiError.ModelNotFound
            code == 429 -> GeminiError.Quota
            code in 500..599 -> GeminiError.Server(code)
            else -> GeminiError.Unknown("HTTP $code")
        }
    }

    private fun errorMessage(body: String): String? = try {
        JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    } catch (e: JSONException) {
        null
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 120_000
        val BLOCKED_FINISH_REASONS = setOf(
            "SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION", "IMAGE_SAFETY"
        )
    }
}
