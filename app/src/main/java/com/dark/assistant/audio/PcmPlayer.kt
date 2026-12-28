package com.dark.assistant.audio

import android.media.*
import android.os.Process
import android.os.SystemClock
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.*

// Plays 24 kHz mono PCM. flush() drops everything when the user interrupts.
class PcmPlayer(private val onLevel: (Float) -> Unit) {
    private val queue = LinkedBlockingQueue<Pair<Int, ByteArray>>()
    private val generation = AtomicInteger()
    @Volatile private var running = true
    @Volatile private var until = 0L
    val busy get() = SystemClock.elapsedRealtime() < until
    private val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(24000)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(9600)
        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build()

    private val worker = thread {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        track.play()
        while (running) {
            val (gen, data) = queue.poll(50, TimeUnit.MILLISECONDS) ?: continue
            var at = 0
            while (running && gen == generation.get() && at < data.size) {
                val piece = data.copyOfRange(at, minOf(at + 960, data.size))
                onLevel(level(piece))
                if (track.write(piece, 0, piece.size) <= 0) break
                at += piece.size
            }
        }
        track.release()
    }

    fun play(data: ByteArray) {
        until = maxOf(until, SystemClock.elapsedRealtime()) + data.size / 48
        queue.add(generation.get() to data)
    }

    fun chime() {
        val out = ByteArray(7680)
        for (i in 0 until 3840) {
            val hz = if (i < 1920) 660 else 880
            val v = (sin(2 * PI * hz * i / 24000) * 6000 * sin(PI * (i % 1920) / 1920)).toInt()
            out[i * 2] = v.toByte(); out[i * 2 + 1] = (v shr 8).toByte()
        }
        play(out)
    }

    fun flush() {
        generation.incrementAndGet()
        queue.clear()
        until = 0
        track.pause(); track.flush(); track.play()
    }

    fun release() {
        running = false
        generation.incrementAndGet()
        worker.join(300)
    }
}
