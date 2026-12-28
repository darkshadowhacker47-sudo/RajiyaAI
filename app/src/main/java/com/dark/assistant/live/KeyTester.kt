package com.dark.assistant.live

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.ByteString

const val LIVE_MODEL = "models/gemini-3.1-flash-live-preview"
const val LIVE_URL = "https://generativelanguage.googleapis.com/ws/" +
    "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

// Opens a real Live socket and waits for setupComplete. Returns "ok" or a reason.
suspend fun testKey(key: String): String {
    val result = CompletableDeferred<String>()
    val url = LIVE_URL.toHttpUrl().newBuilder().addQueryParameter("key", key).build()
    val socket = OkHttpClient().newWebSocket(
        Request.Builder().url(url).build(),
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send("""{"setup":{"model":"$LIVE_MODEL","generationConfig":{"responseModalities":["AUDIO"]}}}""")
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if ("setupComplete" in text) result.complete("ok")
            }
            // Gemini sends JSON in binary frames too.
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onMessage(webSocket, bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                result.complete("failed ($code)")
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                result.complete("failed (${response?.code ?: "network"})")
            }
        })
    val answer = withTimeoutOrNull(9000) { result.await() } ?: "failed (timeout)"
    socket.cancel()
    return answer
}
