package com.rajiya.ai.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Streaming playback of the model's 24 kHz mono 16-bit PCM. Chunks are queued by the network
 * thread and written to an AudioTrack by a worker thread in small slices so that [flush]
 * (barge-in / Stop speaking) cuts the audio within about 20 ms plus the device buffer.
 */
class SpeakerPlayer(
    private val onLevel: (Float) -> Unit,
    private val onDrained: () -> Unit,
    private val onError: (VoiceError) -> Unit
) {
    private val queue = LinkedBlockingQueue<ByteArray>()
    private val trackLock = Any()
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var flushGeneration = 0
    @Volatile private var writing = false
    private var writtenFrames = 0L // guarded by trackLock
    private var baseHead = 0L // guarded by trackLock
    private var hasAudio = false // worker thread only

    fun start(): VoiceError? {
        val minBuffer = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return VoiceError.SpeakerFailed
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(minBuffer, SAMPLE_RATE / 4)) // at least ~125 ms
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (e: Exception) {
            return VoiceError.SpeakerFailed
        }
        if (t.state != AudioTrack.STATE_INITIALIZED) {
            t.release()
            return VoiceError.SpeakerFailed
        }
        try {
            t.play()
        } catch (e: IllegalStateException) {
            t.release()
            return VoiceError.SpeakerFailed
        }
        track = t
        synchronized(trackLock) {
            baseHead = t.playbackHeadPosition.toLong()
            writtenFrames = 0
        }
        running = true
        thread = Thread({ loop(t) }, "rajiya-speaker").also { it.start() }
        return null
    }

    fun enqueue(pcm: ByteArray) {
        if (running) queue.offer(pcm)
    }

    /** True when nothing is queued, nothing is being written and everything written has been played. */
    fun isIdle(): Boolean {
        val t = track ?: return true
        synchronized(trackLock) {
            if (!queue.isEmpty() || writing) return false
            return playedFrames(t) >= writtenFrames
        }
    }

    /** Drops everything queued and everything buffered in the AudioTrack. */
    fun flush() {
        val t = track ?: return
        synchronized(trackLock) {
            queue.clear()
            flushGeneration++
            try {
                t.pause()
                t.flush()
                t.play()
            } catch (e: IllegalStateException) {
                // Track already released.
            }
            baseHead = try { t.playbackHeadPosition.toLong() } catch (e: IllegalStateException) { 0L }
            writtenFrames = 0
        }
        onLevel(0f)
    }

    fun release() {
        running = false
        queue.clear()
        val t = thread
        thread = null
        t?.interrupt()
        if (t != null && t !== Thread.currentThread()) {
            try { t.join(500) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
        }
        val tr = track
        track = null
        try {
            tr?.pause()
            tr?.flush()
        } catch (e: IllegalStateException) { /* ignore */ }
        tr?.release()
    }

    private fun playedFrames(t: AudioTrack): Long = t.playbackHeadPosition.toLong() - baseHead

    private fun loop(t: AudioTrack) {
        try {
            while (running) {
                val chunk = queue.poll(30, TimeUnit.MILLISECONDS)
                if (chunk == null) {
                    if (hasAudio && isIdle()) {
                        hasAudio = false
                        onLevel(0f)
                        onDrained()
                    }
                    continue
                }
                writing = true
                val generation = flushGeneration
                var offset = 0
                while (running && offset < chunk.size && generation == flushGeneration) {
                    val length = min(SLICE_BYTES, chunk.size - offset)
                    val written = t.write(chunk, offset, length)
                    if (written < 0) {
                        writing = false
                        if (running) onError(VoiceError.SpeakerFailed)
                        return
                    }
                    if (written == 0) continue
                    onLevel(PcmLevel.level(chunk.copyOfRange(offset, offset + written)))
                    synchronized(trackLock) {
                        if (generation == flushGeneration) writtenFrames += written / 2
                    }
                    offset += written
                    hasAudio = true
                }
                writing = false
            }
        } catch (e: InterruptedException) {
            // Released.
        } catch (e: Exception) {
            if (running) onError(VoiceError.SpeakerFailed)
        }
    }

    companion object {
        const val SAMPLE_RATE = 24_000
        private const val SLICE_BYTES = 960 // 20 ms
    }
}
