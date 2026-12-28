package com.dark.assistant.live

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import com.dark.assistant.audio.*
import com.dark.assistant.data.DarkPreferences
import com.dark.assistant.data.VOICES
import com.dark.assistant.ui.orb.OrbState
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

// One voice conversation. start/stop and socket events run on the main thread.
class LiveVoiceSession(
    context: Context, private val key: String, private var voice: String,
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
    private val prefs = DarkPreferences(context)
    private var switchAt = 0L
    private var confirmed = false
    private var turnDone = false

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
            // Reconnect once the spoken confirmation has finished.
            if (switchAt > 0 && !player.busy && ((confirmed && turnDone) || now - switchAt > 5000)) {
                switchAt = 0
                socket?.close(1000, null)
                connect()
            }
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
            .put("inputAudioTranscription", JSONObject())
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations",
                JSONArray().put(voiceTool()))))).toString()
    }

    private fun voiceTool(): JSONObject {
        val name = JSONObject().put("type", "STRING").put("enum", JSONArray(VOICES))
        return JSONObject().put("name", "set_voice")
            .put("description", "Change your speaking voice when the user asks.")
            .put("parameters", JSONObject().put("type", "OBJECT")
                .put("properties", JSONObject().put("name", name))
                .put("required", JSONArray().put("name")))
    }

    private fun runTools(to: WebSocket, calls: JSONArray) {
        val replies = JSONArray()
        for (i in 0 until calls.length()) {
            val call = calls.getJSONObject(i)
            val wanted = call.optJSONObject("args")?.optString("name").orEmpty()
            val match = VOICES.firstOrNull { it.equals(wanted, ignoreCase = true) }
            val ok = call.optString("name") == "set_voice" && match != null
            if (ok) {
                voice = match!!
                prefs.voice = voice
                switchAt = SystemClock.elapsedRealtime()
                confirmed = false
                turnDone = false
            }
            replies.put(JSONObject().put("id", call.optString("id")).put("name", call.optString("name"))
                .put("response", JSONObject().put("ok", ok)))
        }
        to.send(JSONObject().put("toolResponse",
            JSONObject().put("functionResponses", replies)).toString())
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
        msg.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { runTools(from, it) }
        val content = msg.optJSONObject("serverContent") ?: return
        if (content.optBoolean("turnComplete") && confirmed) turnDone = true
        if (content.has("inputTranscription")) {
            lastActive = SystemClock.elapsedRealtime(); heardAt = lastActive
        }
        if (content.optBoolean("interrupted")) {
            player.flush()
            if (switchAt > 0) { confirmed = true; turnDone = true }
        }
        val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val data = parts.getJSONObject(i).optJSONObject("inlineData")?.optString("data") ?: continue
            player.play(Base64.decode(data, Base64.DEFAULT))
            if (switchAt > 0) confirmed = true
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
