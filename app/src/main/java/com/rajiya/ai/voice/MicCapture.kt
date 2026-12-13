package com.rajiya.ai.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlin.math.max

/**
 * Real microphone capture: AudioRecord, 16 kHz mono 16-bit PCM, source VOICE_COMMUNICATION,
 * delivered in 40 ms chunks (1280 bytes) from a dedicated thread. Uses the platform echo
 * canceller and noise suppressor when the device offers them.
 */
class MicCapture(
    private val onChunk: (pcm: ByteArray, level: Float) -> Unit,
    private val onError: (VoiceError) -> Unit
) {
    private var record: AudioRecord? = null
    private var echo: AcousticEchoCanceler? = null
    private var noise: NoiseSuppressor? = null
    private var thread: Thread? = null
    @Volatile private var running = false

    /** Creates the recorder (RECORD_AUDIO must already be granted). Returns an error or null. */
    @SuppressLint("MissingPermission")
    fun prepare(): VoiceError? {
        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (minBuffer <= 0) return VoiceError.MicUnavailable
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                CHANNEL,
                ENCODING,
                max(minBuffer, CHUNK_BYTES * 4)
            )
        } catch (e: SecurityException) {
            return VoiceError.MicUnavailable
        } catch (e: IllegalArgumentException) {
            return VoiceError.MicUnavailable
        } catch (e: UnsupportedOperationException) {
            return VoiceError.MicUnavailable
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            return VoiceError.MicUnavailable
        }
        record = rec
        if (AcousticEchoCanceler.isAvailable()) {
            echo = AcousticEchoCanceler.create(rec.audioSessionId)?.also { it.enabled = true }
        }
        if (NoiseSuppressor.isAvailable()) {
            noise = NoiseSuppressor.create(rec.audioSessionId)?.also { it.enabled = true }
        }
        return null
    }

    fun start(): VoiceError? {
        val rec = record ?: return VoiceError.MicUnavailable
        try {
            rec.startRecording()
        } catch (e: IllegalStateException) {
            return VoiceError.MicUnavailable
        }
        if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) return VoiceError.MicUnavailable
        running = true
        thread = Thread({ loop(rec) }, "rajiya-mic").also { it.start() }
        return null
    }

    private fun loop(rec: AudioRecord) {
        val buffer = ByteArray(CHUNK_BYTES)
        var filled = 0
        var zeroChunks = 0
        try {
            while (running) {
                val n = rec.read(buffer, filled, CHUNK_BYTES - filled)
                if (!running) break
                if (n < 0) {
                    running = false
                    onError(VoiceError.MicUnavailable)
                    break
                }
                filled += n
                if (filled < CHUNK_BYTES) continue
                filled = 0

                // Another app holding the mic makes Android deliver pure silence instead of an error.
                zeroChunks = if (PcmLevel.isAllZero(buffer)) zeroChunks + 1 else 0
                if (zeroChunks >= BLOCKED_AFTER_CHUNKS) {
                    running = false
                    onError(VoiceError.MicBlocked)
                    break
                }
                onChunk(buffer.copyOf(), PcmLevel.level(buffer))
            }
        } catch (e: Exception) {
            if (running) {
                running = false
                onError(VoiceError.MicUnavailable)
            }
        }
    }

    /** Stops the thread and releases the recorder and effects. Safe to call more than once. */
    fun stop() {
        running = false
        val rec = record
        record = null
        try { rec?.stop() } catch (e: IllegalStateException) { /* not started */ }
        val t = thread
        thread = null
        if (t != null && t !== Thread.currentThread()) {
            try { t.join(500) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        try { echo?.release() } catch (e: Exception) { /* ignore */ }
        try { noise?.release() } catch (e: Exception) { /* ignore */ }
        echo = null
        noise = null
        rec?.release()
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_MS = 40
        const val CHUNK_BYTES = SAMPLE_RATE * 2 * CHUNK_MS / 1000 // 1280
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val BLOCKED_AFTER_CHUNKS = 75 // 3 seconds of exact digital silence
    }
}
