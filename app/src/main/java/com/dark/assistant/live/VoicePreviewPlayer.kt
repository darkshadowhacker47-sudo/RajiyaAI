package com.dark.assistant.live

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import com.dark.assistant.audio.AudioSessionRouter
import com.dark.assistant.audio.PcmPlayer
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject

// Says one short line in the chosen voice. Call start/stop on the main thread.
class VoicePreviewPlayer(context: Context, private val onStatus: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient()
    private val router = AudioSessionRouter(context)
    private var socket: WebSocket? = null
    private var player: PcmPlayer? = null
    private var finished = false
    private val timeout = Runnable { stop("preview timed out") }
    private val drain = object : Runnable {
        override fun run() {
            if (finished && player?.busy == false) stop() else main.postDelayed(this, 200)
        }
    }

    fun start(key: String, voice: String) {
        stop()
        finished = false
        router.start()
        player = PcmPlayer {}
        onStatus("loading")
        val url = LIVE_URL.toHttpUrl().newBuilder().addQueryParameter("key", key).build()
        socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val speech = JSONObject().put("voiceConfig", JSONObject()
                    .put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))
                val config = JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", speech)
                webSocket.send(JSONObject().put("setup",
                    JSONObject().put("model", LIVE_MODEL).put("generationConfig", config)).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) { main.post { handle(webSocket, text) } }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onMessage(webSocket, bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                main.post { if (webSocket === socket && !finished) stop("preview failed ($code)") }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                main.post { if (webSocket === socket && !finished) stop("preview failed") }
            }
        })
        main.postDelayed(timeout, 15_000)
    }

    private fun handle(from: WebSocket, text: String) {
        if (from !== socket) return
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        if (msg.has("setupComplete")) from.send(JSONObject().put("realtimeInput",
            JSONObject().put("text", "Say only: Hi, this is my new voice.")).toString())
        val content = msg.optJSONObject("serverContent") ?: return
        val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts")
        for (i in 0 until (parts?.length() ?: 0)) {
            val data = parts!!.getJSONObject(i).optJSONObject("inlineData")?.optString("data") ?: continue
            player?.play(Base64.decode(data, Base64.DEFAULT))
        }
        if (content.optBoolean("turnComplete")) {
            finished = true
            from.close(1000, null)
            main.post(drain)
        }
    }

    fun stop(status: String = "") {
        if (player == null) return
        main.removeCallbacks(timeout); main.removeCallbacks(drain)
        socket?.cancel(); socket = null
        player?.release(); player = null
        router.stop()
        onStatus(status)
    }
}
