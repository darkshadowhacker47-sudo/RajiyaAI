package com.rajiya.ai.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.data.gemini.LiveModel
import com.rajiya.ai.data.gemini.LiveVoice
import com.rajiya.ai.data.gemini.ReplyLanguage
import com.rajiya.ai.data.gemini.SystemPrompt
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Owns the microphone, the speaker, the WebSocket and the session state of one Gemini Live
 * conversation. At most one session exists at a time; every resource is released in [teardown].
 *
 * Threads: OkHttp reader thread (server messages), mic thread, speaker thread, main thread (UI).
 * Session fields are guarded by [lock]; turn/playback fields by [turnLock]; microphone sending
 * and the mute flag by [sendLock]. Lock order is turnLock -> SpeakerPlayer's lock, never the reverse,
 * and [sendLock] is never held while taking another lock.
 */
class VoiceController(
    context: Context,
    private val scope: CoroutineScope
) {
    data class Config(
        val apiKey: String,
        val model: LiveModel,
        val voice: LiveVoice,
        val language: ReplyLanguage
    )

    /**
     * Shape of the setup message. [nested] puts responseModalities/speechConfig inside generationConfig;
     * [minimal] drops sessionResumption and contextWindowCompression.
     */
    private data class SetupVariant(val nested: Boolean, val minimal: Boolean)

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // the socket is long-lived
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _ui = MutableStateFlow(VoiceUiState())
    val ui: StateFlow<VoiceUiState> = _ui.asStateFlow()

    private val _level = MutableStateFlow(0f)
    /** Smoothed 0..1 level of whatever is audible right now: the user's mic, or the assistant's voice. */
    val level: StateFlow<Float> = _level.asStateFlow()

    // ---- session state (guarded by lock) ----
    private val lock = Any()
    @Volatile private var active = false
    @Volatile private var ready = false
    private var config: Config? = null
    private var connGeneration = 0
    @Volatile private var socket: WebSocket? = null
    private var variant = SetupVariant(nested = false, minimal = false)
    private var triedVariants = mutableSetOf<SetupVariant>()
    private var lastWorkingVariant: SetupVariant? = null // remembered across sessions of this controller
    private var resumeHandle: String? = null
    private var resumeAttempts = 0
    private var readySinceNanos = 0L
    @Volatile private var goAwayReceived = false
    private var micStarted = false
    private var setupTimeout: Job? = null
    private var mic: MicCapture? = null
    private var speaker: SpeakerPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    // ---- microphone send state (guarded by sendLock) ----
    private val sendLock = Any()
    private var muted = false

    // ---- turn / playback state (guarded by turnLock) ----
    private val turnLock = Any()
    @Volatile private var speakingActive = false
    @Volatile private var micPaused = false
    @Volatile private var micResumeAtNanos = 0L
    private var generationDone = false
    private var awaitingResponse = false
    private var suppressAudio = false

    private val nextLineId = AtomicLong(1)

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            teardown(VoiceError.AudioFocusLost)
        }
    }

    // ================= public API =================

    /** Starts a session. Ignored if one is already running or starting. RECORD_AUDIO must be granted. */
    fun start(cfg: Config) {
        synchronized(lock) {
            if (active) return
            active = true
            config = cfg
            variant = lastWorkingVariant ?: SetupVariant(nested = false, minimal = false)
            triedVariants = mutableSetOf(variant)
            resumeHandle = null
            resumeAttempts = 0
            goAwayReceived = false
            ready = false
            micStarted = false
        }
        synchronized(sendLock) { muted = false }
        resetTurnState()
        _level.value = 0f
        _ui.value = VoiceUiState(state = VoiceState.CONNECTING, longSessions = !variant.minimal)

        if (!requestAudioFocus()) {
            teardown(VoiceError.AudioFocusLost)
            return
        }
        val player = SpeakerPlayer(
            onLevel = { publishLevel(it) },
            onDrained = { onPlaybackDrained() },
            onError = { teardown(it) }
        )
        player.start()?.let { teardown(it); return }
        val capture = MicCapture(
            onChunk = { pcm, lvl -> onMicChunk(pcm, lvl) },
            onError = { teardown(it) }
        )
        capture.prepare()?.let { error ->
            player.release()
            teardown(error)
            return
        }
        synchronized(lock) {
            if (!active) {
                player.release()
                capture.stop()
                return
            }
            speaker = player
            mic = capture
        }
        connect()
    }

    /** Stop: ends the session by the user's choice and releases the microphone and speaker. */
    fun stop() = teardown(null)

    /**
     * Mute / unmute. Muting stops all microphone audio from being sent and tells the server the
     * audio stream ended (realtimeInput.audioStreamEnd). Unmuting simply starts sending audio again,
     * which reopens the stream.
     */
    fun setMuted(value: Boolean) {
        if (!active) return
        synchronized(sendLock) {
            if (muted == value) return
            muted = value
            if (value && ready) socket?.send("{\"realtimeInput\":{\"audioStreamEnd\":true}}")
        }
        _ui.update { it.copy(muted = value) }
    }

    /** Interrupt: flushes the speaker queue; the rest of the current answer is discarded. */
    fun interrupt() {
        synchronized(turnLock) {
            if (!speakingActive) return
            speaker?.flush()
            speakingActive = false
            suppressAudio = !generationDone
            micPaused = false
            micResumeAtNanos = 0L
            recomputeState()
        }
        _level.value = 0f
    }

    /** Reports an error without a session (for example: no API key yet). */
    fun fail(error: VoiceError) {
        if (active) return
        _ui.value = VoiceUiState(error = error)
    }

    fun release() {
        teardown(null)
        http.dispatcher.executorService.shutdown()
    }

    // ================= connection =================

    private fun connect() {
        val cfg: Config
        val generation: Int
        synchronized(lock) {
            if (!active) return
            cfg = config ?: return
            connGeneration++
            generation = connGeneration
            ready = false
        }
        socket?.cancel()
        scheduleSetupTimeout(generation)
        val url = WS_URL + "?key=" + Uri.encode(cfg.apiKey)
        socket = http.newWebSocket(Request.Builder().url(url).build(), Listener(generation))
        recomputeState()
    }

    private fun scheduleSetupTimeout(generation: Int) {
        setupTimeout?.cancel()
        setupTimeout = scope.launch {
            delay(SETUP_TIMEOUT_MS)
            val stillWaiting = synchronized(lock) { active && generation == connGeneration && !ready }
            if (stillWaiting) teardown(VoiceError.ConnectTimeout)
        }
    }

    private inner class Listener(private val generation: Int) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (!isCurrent(generation)) return
            val (cfg, current, handle) = synchronized(lock) { Triple(config, variant, resumeHandle) }
            if (cfg == null) return
            webSocket.send(buildSetup(cfg, current, handle))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (isCurrent(generation)) handleMessage(generation, text)
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            // Frames can arrive as binary containing JSON.
            if (isCurrent(generation)) handleMessage(generation, bytes.utf8())
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            onDisconnected(generation, code, reason, null, null)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            onDisconnected(generation, null, null, t, response?.code)
        }
    }

    private fun isCurrent(generation: Int): Boolean =
        synchronized(lock) { active && generation == connGeneration }

    private fun buildSetup(cfg: Config, v: SetupVariant, handle: String?): String {
        val speech = JSONObject().put(
            "voiceConfig",
            JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", cfg.voice.apiName))
        )
        val setup = JSONObject()
            .put("model", "models/${cfg.model.id}")
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", SystemPrompt.buildVoice(cfg.language)))
                )
            )
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
        if (!v.minimal) {
            // Long sessions: context compression keeps the session under the token limit,
            // resumption hands out handles so a dropped connection can continue the conversation.
            setup.put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
            setup.put("sessionResumption", JSONObject().also { if (handle != null) it.put("handle", handle) })
        }
        if (v.nested) {
            setup.put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", speech)
            )
        } else {
            setup.put("responseModalities", JSONArray().put("AUDIO"))
            setup.put("speechConfig", speech)
        }
        return JSONObject().put("setup", setup).toString()
    }

    // ================= incoming messages =================

    private fun handleMessage(generation: Int, text: String) {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            return
        }
        if (root.has("setupComplete")) {
            onSetupComplete(generation)
            return
        }
        root.optJSONObject("sessionResumptionUpdate")?.let { update ->
            val handle = update.optString("newHandle")
            if (update.optBoolean("resumable") && handle.isNotEmpty()) {
                synchronized(lock) { resumeHandle = handle }
            }
        }
        if (root.has("goAway")) {
            goAwayReceived = true
            _ui.update { it.copy(notice = VoiceNotice.GOING_AWAY) }
        }
        if (root.optJSONObject("voiceActivity")?.optString("type") == "ACTIVITY_END") onUserSpeechEnded()
        root.optJSONObject("serverContent")?.let { handleServerContent(it) }
    }

    private fun onSetupComplete(generation: Int) {
        val capture: MicCapture?
        val working: SetupVariant
        synchronized(lock) {
            if (!active || generation != connGeneration) return
            ready = true
            readySinceNanos = System.nanoTime()
            goAwayReceived = false
            working = variant
            lastWorkingVariant = working
            capture = if (micStarted) null else mic
            micStarted = true
        }
        setupTimeout?.cancel()
        _ui.update { it.copy(notice = VoiceNotice.NONE, longSessions = !working.minimal) }
        capture?.start()?.let { teardown(it); return }
        recomputeState()
    }

    private fun handleServerContent(sc: JSONObject) {
        if (sc.optBoolean("interrupted")) onInterrupted()

        sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
            for (i in 0 until parts.length()) {
                val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                val mime = inline.optString("mimeType")
                if (mime.isNotEmpty() && !mime.startsWith("audio/pcm")) continue
                val data = try {
                    Base64.decode(inline.optString("data"), Base64.DEFAULT)
                } catch (e: IllegalArgumentException) {
                    continue
                }
                if (data.isNotEmpty()) onModelAudio(data)
            }
        }

        sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }
            ?.let { appendTranscript(TranscriptRole.USER, it) }
        sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }
            ?.let { appendTranscript(TranscriptRole.ASSISTANT, it) }

        if (sc.optBoolean("generationComplete")) onGenerationDone()
        if (sc.optBoolean("turnComplete")) {
            onTurnComplete(processingContinues = sc.optString("interactionStatus") == "IN_PROGRESS")
        }
    }

    // ================= turn handling =================

    private fun onUserSpeechEnded() {
        synchronized(turnLock) {
            if (!speakingActive) awaitingResponse = true
            recomputeState()
        }
    }

    private fun onModelAudio(pcm: ByteArray) {
        synchronized(turnLock) {
            if (suppressAudio) return
            generationDone = false
            awaitingResponse = false
            if (!speakingActive) {
                speakingActive = true
                // Without headphones the speaker would be heard by the mic: pause it while speaking.
                micPaused = !headphonesConnected()
            }
            speaker?.enqueue(pcm)
            recomputeState()
        }
    }

    private fun onInterrupted() {
        synchronized(turnLock) {
            speaker?.flush()
            speakingActive = false
            generationDone = false
            awaitingResponse = false
            suppressAudio = false
            micPaused = false
            micResumeAtNanos = 0L
            recomputeState()
        }
        finishTranscriptLines()
        _level.value = 0f
    }

    private fun onGenerationDone() {
        synchronized(turnLock) {
            generationDone = true
            if (speakingActive) {
                if (speaker?.isIdle() == true) endSpeaking()
            } else {
                suppressAudio = false
            }
            recomputeState()
        }
    }

    private fun onTurnComplete(processingContinues: Boolean) {
        synchronized(turnLock) {
            generationDone = true
            if (speakingActive) {
                if (speaker?.isIdle() == true) endSpeaking()
            } else {
                suppressAudio = false
            }
            // Extended-thinking models can keep reasoning after a turn ends (interactionStatus IN_PROGRESS).
            awaitingResponse = processingContinues && !speakingActive
            recomputeState()
        }
        finishTranscriptLines()
    }

    private fun onPlaybackDrained() {
        synchronized(turnLock) {
            if (speakingActive && generationDone) {
                endSpeaking()
                recomputeState()
            }
        }
    }

    /** Caller holds [turnLock]. */
    private fun endSpeaking() {
        speakingActive = false
        micPaused = false
        micResumeAtNanos = System.nanoTime() + MIC_RESUME_TAIL_NANOS
        _level.value = 0f
    }

    private fun resetTurnState() {
        synchronized(turnLock) {
            speakingActive = false
            micPaused = false
            micResumeAtNanos = 0L
            generationDone = false
            awaitingResponse = false
            suppressAudio = false
        }
    }

    private fun recomputeState() {
        val state = when {
            !active -> VoiceState.DISCONNECTED
            !ready -> VoiceState.CONNECTING
            speakingActive -> VoiceState.SPEAKING
            awaitingResponse -> VoiceState.THINKING
            else -> VoiceState.LISTENING
        }
        val paused = micPaused && speakingActive
        _ui.update { if (it.state == state && it.micPaused == paused) it else it.copy(state = state, micPaused = paused) }
    }

    // ================= microphone =================

    private fun onMicChunk(pcm: ByteArray, level: Float) {
        val paused = micPaused || System.nanoTime() < micResumeAtNanos
        if (paused) return
        synchronized(sendLock) {
            if (muted) {
                if (!speakingActive) publishLevel(0f)
                return
            }
            if (!speakingActive) publishLevel(level)
            val ws = socket ?: return
            if (!ready) return
            if (ws.queueSize() > MAX_SEND_QUEUE_BYTES) return // network is congested: drop instead of lagging
            val data = Base64.encodeToString(pcm, Base64.NO_WRAP)
            ws.send("{\"realtimeInput\":{\"audio\":{\"data\":\"$data\",\"mimeType\":\"audio/pcm;rate=16000\"}}}")
        }
    }

    private fun publishLevel(raw: Float) {
        val previous = _level.value
        _level.value = if (raw >= previous) raw else previous * 0.8f + raw * 0.2f
    }

    private fun headphonesConnected(): Boolean {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.any { d ->
            when (d.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }
    }

    // ================= transcript =================

    private fun appendTranscript(role: TranscriptRole, text: String) {
        _ui.update { s ->
            val lines = s.transcript
            val last = lines.lastOrNull()
            val updated = if (last != null && last.role == role && !last.finished) {
                lines.dropLast(1) + last.copy(text = last.text + text)
            } else {
                val closed = lines.map { if (it.finished) it else it.copy(finished = true) }
                (closed + TranscriptLine(nextLineId.getAndIncrement(), role, text.trimStart(), false))
                    .takeLast(MAX_TRANSCRIPT_LINES)
            }
            s.copy(transcript = updated)
        }
    }

    private fun finishTranscriptLines() {
        _ui.update { s ->
            if (s.transcript.none { !it.finished }) s
            else s.copy(transcript = s.transcript.map { if (it.finished) it else it.copy(finished = true) })
        }
    }

    // ================= disconnect handling =================

    private fun onDisconnected(generation: Int, code: Int?, reason: String?, error: Throwable?, httpCode: Int?) {
        val wasReady: Boolean
        val nextVariant: SetupVariant?
        val resumeDelayMs: Long
        synchronized(lock) {
            if (!active || generation != connGeneration) return
            wasReady = ready
            ready = false

            // A connection that stayed healthy for a while earns a fresh set of resume attempts.
            if (wasReady && System.nanoTime() - readySinceNanos > HEALTHY_SESSION_NANOS) resumeAttempts = 0

            nextVariant = if (!wasReady && looksLikeSetupRejection(code, reason)) {
                pickNextVariant(reason)?.also {
                    variant = it
                    triedVariants.add(it)
                }
            } else {
                null
            }
            val canResume = wasReady && resumeHandle != null && !variant.minimal &&
                resumeAttempts < MAX_RESUME_ATTEMPTS && code != CLOSE_POLICY && code != CLOSE_INVALID_PAYLOAD
            if (canResume) resumeAttempts++
            resumeDelayMs = if (canResume) RESUME_BACKOFF_MS * resumeAttempts else -1L
        }
        val safeReason = sanitize(reason)

        if (nextVariant != null) {
            // The server refused part of the setup (for example the new long-session fields):
            // retry with the next setup shape, ending at the minimal setup.
            _ui.update { it.copy(longSessions = !nextVariant.minimal) }
            connect()
            return
        }
        if (resumeDelayMs >= 0) {
            _ui.update { it.copy(notice = VoiceNotice.RECONNECTING) }
            recomputeState()
            scope.launch {
                delay(resumeDelayMs)
                connect() // no-op if the session was stopped meanwhile
            }
            return
        }
        teardown(if (wasReady) runtimeError(code, safeReason, error) else setupError(code, safeReason, error, httpCode))
    }

    private fun looksLikeSetupRejection(code: Int?, reason: String?): Boolean {
        if (code == CLOSE_INVALID_PAYLOAD) return true
        val r = reason?.lowercase() ?: return false
        return "unknown name" in r || "invalid json payload" in r || "cannot find field" in r
    }

    /** Caller holds [lock]. Chooses the next untried setup shape, guided by the server's complaint. */
    private fun pickNextVariant(reason: String?): SetupVariant? {
        val r = reason?.lowercase().orEmpty()
        val mentionsLongSession = listOf(
            "sessionresumption", "session_resumption", "contextwindowcompression",
            "context_window_compression", "slidingwindow", "sliding_window"
        ).any { it in r }
        val current = variant
        val candidates = if (mentionsLongSession) {
            listOf(
                SetupVariant(current.nested, minimal = true),
                SetupVariant(!current.nested, minimal = true),
                SetupVariant(!current.nested, minimal = false)
            )
        } else {
            listOf(
                SetupVariant(!current.nested, current.minimal),
                SetupVariant(!current.nested, !current.minimal),
                SetupVariant(current.nested, minimal = true)
            )
        }
        return candidates.firstOrNull { it !in triedVariants }
    }

    private fun setupError(code: Int?, reason: String?, error: Throwable?, httpCode: Int?): VoiceError {
        val r = reason?.lowercase().orEmpty()
        return when {
            httpCode == 400 || httpCode == 401 || httpCode == 403 -> VoiceError.InvalidKey
            httpCode == 429 -> VoiceError.Quota
            httpCode == 404 -> VoiceError.ModelUnavailable(null)
            code == CLOSE_POLICY || code == CLOSE_INVALID_PAYLOAD -> when {
                "quota" in r || "exhausted" in r || "rate" in r -> VoiceError.Quota
                "api key" in r || "api_key" in r -> VoiceError.InvalidKey
                "not found" in r || "not supported" in r || "unavailable" in r || "model" in r ->
                    VoiceError.ModelUnavailable(reason)
                else -> VoiceError.SetupRejected(reason)
            }
            error is IOException -> VoiceError.NoInternet
            else -> VoiceError.ServerClosed(reason)
        }
    }

    private fun runtimeError(code: Int?, reason: String?, error: Throwable?): VoiceError {
        val r = reason?.lowercase().orEmpty()
        return when {
            goAwayReceived -> VoiceError.SessionLimit
            "quota" in r || "exhausted" in r -> VoiceError.Quota
            error is IOException -> VoiceError.ConnectionLost
            code == CLOSE_POLICY -> VoiceError.ServerClosed(reason)
            code == CLOSE_GOING_AWAY || code == 1000 -> VoiceError.SessionLimit
            else -> VoiceError.ServerClosed(reason)
        }
    }

    private fun sanitize(reason: String?): String? {
        if (reason.isNullOrBlank()) return null
        val key = synchronized(lock) { config?.apiKey }
        var clean: String = reason
        if (!key.isNullOrEmpty()) clean = clean.replace(key, "***")
        return clean.filter { !it.isISOControl() }.take(160)
    }

    // ================= teardown =================

    /** Releases everything. Idempotent. [error] is shown to the user; null means a normal stop. */
    private fun teardown(error: VoiceError?) {
        val ws: WebSocket?
        val capture: MicCapture?
        val player: SpeakerPlayer?
        synchronized(lock) {
            if (!active) return
            active = false
            ready = false
            connGeneration++
            ws = socket
            socket = null
            capture = mic
            mic = null
            player = speaker
            speaker = null
            micStarted = false
            config = null
            resumeHandle = null
        }
        synchronized(sendLock) { muted = false }
        setupTimeout?.cancel()
        setupTimeout = null
        ws?.close(1000, null)
        capture?.stop()
        player?.release()
        abandonAudioFocus()
        resetTurnState()
        _level.value = 0f
        _ui.update {
            it.copy(
                state = VoiceState.DISCONNECTED,
                error = error,
                micPaused = false,
                muted = false,
                notice = VoiceNotice.NONE,
                transcript = it.transcript.map { line -> if (line.finished) line else line.copy(finished = true) }
            )
        }
    }

    // ================= audio focus =================

    private fun requestAudioFocus(): Boolean {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = request
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private companion object {
        const val WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        const val SETUP_TIMEOUT_MS = 15_000L
        const val MAX_SEND_QUEUE_BYTES = 256_000L
        const val MAX_RESUME_ATTEMPTS = 3
        const val RESUME_BACKOFF_MS = 400L
        const val MAX_TRANSCRIPT_LINES = 60
        val MIC_RESUME_TAIL_NANOS = TimeUnit.MILLISECONDS.toNanos(300)
        val HEALTHY_SESSION_NANOS = TimeUnit.SECONDS.toNanos(20)
        const val CLOSE_GOING_AWAY = 1001
        const val CLOSE_INVALID_PAYLOAD = 1007
        const val CLOSE_POLICY = 1008
    }
}
