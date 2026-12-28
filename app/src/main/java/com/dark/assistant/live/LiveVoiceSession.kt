package com.dark.assistant.live

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import com.dark.assistant.audio.*
import com.dark.assistant.ui.orb.OrbState
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

// One voice conversation. start/stop and socket events run on the main thread.
class LiveVoiceSession(
    context: Context, private val key: String, private val voice: String,
    private val onState: (OrbState) -> Unit, private val onLevel: (Float) -> Unit,
    private val onEnd: (String?) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient()
    private val router = AudioSessionRouter(context)
    private val player = PcmPlayer { onLevel(it) }
    @Volatile private var socket: WebSocket? = null
    @Volatile private var ready = false
    @Volatile private var lastActive = 0L
    @Volatile private var heardAt = 0L
    private var started = 0L
    private var retries = 0
    private var ended = false

    private val mic = MicRecorder { chunk ->
        if (ready && SystemClock.elapsedRealtime() - started > 180) {
            if (!player.busy) onLevel(level(chunk))
            val audio = JSONObject().put("mimeType", "audio/pcm;rate=16000")
                .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
            socket?.send(JSONObject().put("realtimeInput", JSONObject().put("audio", audio)).toString())
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (player.busy) { lastActive = now; heardAt = 0; onState(OrbState.SPEAKING) }
            else if (heardAt > 0 && now - heardAt > 700) onState(OrbState.THINKING)
            else onState(OrbState.LISTENING)
            if (now - lastActive > 10_000) stop() else main.postDelayed(this, 100)
        }
    }

    fun start() {
        started = SystemClock.elapsedRealtime()
        lastActive = started
        router.start()
        player.chime()
        if (!mic.start()) return stop("mic failed")
        connect()
        main.post(tick)
    }

    private fun setup(): String {
        val prompt = "You are DARK, a warm, sharp, confident female voice assistant on a live voice call. " +
            "Answer in one or two short natural sentences, in the user's language. Now: ${Date()}."
        val speech = JSONObject().put("voiceConfig", JSONObject()
            .put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))
        val config = JSONObject().put("responseModalities", JSONArray().put("AUDIO")).put("speechConfig", speech)
        val vad = JSONObject().put("disabled", false).put("silenceDurationMs", 600)
        return JSONObject().put("setup", JSONObject()
            .put("model", LIVE_MODEL)
            .put("generationConfig", config)
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
            .put("realtimeInputConfig", JSONObject().put("automaticActivityDetection", vad))
            .put("inputAudioTranscription", JSONObject())).toString()
    }

    private fun connect() {
        ready = false
        val url = LIVE_URL.toHttpUrl().newBuilder().addQueryParameter("key", key).build()
        socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { webSocket.send(setup()) }
            override fun onMessage(webSocket: WebSocket, text: String) { main.post { handle(webSocket, text) } }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onMessage(webSocket, bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                main.post { dropped(webSocket, "closed $code", code == 1007 || code == 1008) }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code
                main.post { dropped(webSocket, "failed ${code ?: "network"}", code == 401 || code == 403) }
            }
        })
    }

    private fun handle(from: WebSocket, text: String) {
        if (ended || from !== socket) return
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        if (msg.has("setupComplete")) { ready = true; retries = 0 }
        if (msg.has("goAway")) return dropped(from, "server restart", false)
        val content = msg.optJSONObject("serverContent") ?: return
        if (content.has("inputTranscription")) {
            lastActive = SystemClock.elapsedRealtime(); heardAt = lastActive
        }
        if (content.optBoolean("interrupted")) player.flush()
        val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val data = parts.getJSONObject(i).optJSONObject("inlineData")?.optString("data") ?: continue
            player.play(Base64.decode(data, Base64.DEFAULT))
        }
    }

    private fun dropped(from: WebSocket, why: String, fatal: Boolean) {
        if (ended || from !== socket) return
        from.cancel()
        if (fatal || retries >= 2) stop(why) else { retries++; connect() }
    }

    fun stop(error: String? = null) {
        if (ended) return
        ended = true
        main.removeCallbacks(tick)
        socket?.close(1000, null)
        mic.stop(); player.release(); router.stop()
        onState(OrbState.STANDBY); onLevel(0f)
        onEnd(error)
    }
}
