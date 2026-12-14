package com.rajiya.ai.data.gemini

import com.rajiya.ai.data.chat.ChatMessage
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Gemini REST client. The API key travels only in the x-goog-api-key header, never in the URL,
 * and is never logged. Streaming uses streamGenerateContent?alt=sse (server-sent events).
 */
class GeminiClient {

    private val streamClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS) // max silence between two chunks
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /** GET /v1beta/models?pageSize=1. Throws [GeminiException] on any failure. */
    suspend fun testConnection(apiKey: String) {
        val (code, body) = request("$BASE_URL/models?pageSize=1", apiKey)
        if (code !in 200..299) throw GeminiException(mapHttpError(code, body, apiKey))
    }

    /** GET /v1beta/models?pageSize=1000, following nextPageToken for a few pages. */
    suspend fun listModels(apiKey: String): List<ModelInfo> {
        val result = mutableListOf<ModelInfo>()
        var pageToken: String? = null
        for (page in 0 until MAX_MODEL_PAGES) {
            var url = "$BASE_URL/models?pageSize=1000"
            if (pageToken != null) url += "&pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
            val (code, body) = request(url, apiKey)
            if (code !in 200..299) throw GeminiException(mapHttpError(code, body, apiKey))
            val root = try {
                JSONObject(body)
            } catch (e: JSONException) {
                throw GeminiException(GeminiError.Unknown("invalid response"))
            }
            val models = root.optJSONArray("models")
            if (models != null) {
                for (i in 0 until models.length()) {
                    val m = models.optJSONObject(i) ?: continue
                    val ids = buildSet {
                        m.optString("name").removePrefix("models/").takeIf { it.isNotEmpty() }?.let { add(it) }
                        m.optString("baseModelId").takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                    if (ids.isEmpty()) continue
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    result += ModelInfo(ids, methods.toStringSet())
                }
            }
            pageToken = root.optString("nextPageToken").takeIf { it.isNotEmpty() }
            if (pageToken == null) break
        }
        return result
    }

    /**
     * POST /v1beta/models/{model}:streamGenerateContent?alt=sse with the full history.
     * [onDelta] receives each visible text fragment as it arrives (thought parts are skipped).
     * Throws [GeminiException]; cancelling the coroutine cancels the HTTP call.
     */
    suspend fun streamGenerate(
        apiKey: String,
        model: TextModel,
        systemPrompt: String,
        history: List<ChatMessage>,
        onDelta: suspend (String) -> Unit
    ) {
        val body = buildRequestBody(model, systemPrompt, history).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("$BASE_URL/models/${model.id}:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", apiKey)
            .header("Accept", "text/event-stream")
            .post(body)
            .build()
        val call = streamClient.newCall(request)

        withContext(Dispatchers.IO) {
            coroutineScope {
                // Blocking reads cannot be interrupted by coroutine cancellation, so cancel the call instead.
                val watcher = launch {
                    try {
                        awaitCancellation()
                    } finally {
                        call.cancel()
                    }
                }
                try {
                    readStream(call, apiKey, onDelta)
                } catch (e: SocketTimeoutException) {
                    throw GeminiException(GeminiError.Timeout)
                } catch (e: IOException) {
                    ensureActive() // a cancelled call surfaces as IOException: report cancellation, not "offline"
                    throw GeminiException(GeminiError.NoInternet)
                } finally {
                    watcher.cancel()
                }
            }
        }
    }

    private suspend fun readStream(call: Call, apiKey: String, onDelta: suspend (String) -> Unit) {
        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw GeminiException(mapHttpError(response.code, response.body?.string().orEmpty(), apiKey))
            }
            val source = response.body?.source() ?: throw GeminiException(GeminiError.EmptyResponse)
            val data = StringBuilder()
            var produced = false
            var lastFinish = ""

            suspend fun handleEvent(json: String) {
                val root = try {
                    JSONObject(json)
                } catch (e: JSONException) {
                    return
                }
                if (root.has("error")) {
                    val code = root.optJSONObject("error")?.optInt("code", 500) ?: 500
                    throw GeminiException(mapHttpError(code, json, apiKey))
                }
                val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) throw GeminiException(GeminiError.Blocked(blockReason))
                val candidate = root.optJSONArray("candidates")?.optJSONObject(0) ?: return
                candidate.optString("finishReason").takeIf { it.isNotEmpty() }?.let { lastFinish = it }
                val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: return
                val text = StringBuilder()
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    text.append(part.optString("text", ""))
                }
                if (text.isNotEmpty()) {
                    produced = true
                    onDelta(text.toString())
                }
            }

            while (true) {
                val line = source.readUtf8Line() ?: break
                if (line.isEmpty()) {
                    if (data.isNotEmpty()) {
                        handleEvent(data.toString())
                        data.setLength(0)
                    }
                } else if (line.startsWith("data:")) {
                    if (data.isNotEmpty()) data.append('\n')
                    data.append(line.substring(5).removePrefix(" "))
                }
                // Comment lines (":") and other SSE fields are ignored.
            }
            if (data.isNotEmpty()) handleEvent(data.toString())

            if (!produced) {
                if (lastFinish in BLOCKED_FINISH_REASONS) throw GeminiException(GeminiError.Blocked(lastFinish))
                throw GeminiException(GeminiError.EmptyResponse)
            }
        }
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

    private suspend fun request(url: String, apiKey: String): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "GET"
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_S.toInt() * 1000
                conn.setRequestProperty("x-goog-api-key", apiKey)
                conn.setRequestProperty("Accept", "application/json")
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

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return buildSet { for (i in 0 until length()) optString(i).takeIf { it.isNotEmpty() }?.let { add(it) } }
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_S = 120L
        const val MAX_MODEL_PAGES = 3
        val BLOCKED_FINISH_REASONS = setOf(
            "SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION", "IMAGE_SAFETY"
        )
    }
}
