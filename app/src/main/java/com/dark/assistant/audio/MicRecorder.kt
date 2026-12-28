package com.dark.assistant.audio

import android.annotation.SuppressLint
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Process
import kotlin.concurrent.thread
import kotlin.math.sqrt

// 0..1 loudness of 16-bit little-endian PCM.
fun level(pcm: ByteArray): Float {
    var sum = 0.0
    for (i in 0 until pcm.size - 1 step 2) {
        val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 255)) / 32768.0
        sum += s * s
    }
    return (sqrt(sum / (pcm.size / 2 + 1)) * 4).toFloat().coerceAtMost(1f)
}

class MicRecorder(private val onChunk: (ByteArray) -> Unit) {
    @Volatile private var running = false
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    private fun open(source: Int): AudioRecord? {
        val rec = runCatching {
            AudioRecord(source, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, 6400)
        }.getOrNull() ?: return null
        if (rec.state == AudioRecord.STATE_INITIALIZED) {
            runCatching { rec.startRecording() }
            if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) return rec
        }
        rec.release()
        return null
    }

    fun start(): Boolean {
        val rec = open(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            ?: open(MediaRecorder.AudioSource.MIC) ?: return false
        val aec = if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId) else null
        val ns = if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId) else null
        aec?.enabled = true
        ns?.enabled = true
        running = true
        worker = thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val buf = ByteArray(640) // 20 ms
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) onChunk(buf.copyOf(n))
            }
            aec?.release(); ns?.release(); rec.stop(); rec.release()
        }
        return true
    }

    fun stop() {
        running = false
        worker?.join(300)
    }
}
