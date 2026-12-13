package com.rajiya.ai.voice

import kotlin.math.log10
import kotlin.math.sqrt

internal object PcmLevel {
    /** RMS of 16-bit little-endian PCM mapped from about -55 dBFS..0 dBFS onto 0..1. */
    fun level(buf: ByteArray, length: Int = buf.size): Float {
        val samples = length / 2
        if (samples == 0) return 0f
        var sum = 0.0
        var i = 0
        while (i + 1 < length) {
            val s = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toInt()
            sum += s.toDouble() * s
            i += 2
        }
        val rms = sqrt(sum / samples) / 32768.0
        if (rms <= 0.0) return 0f
        val db = 20.0 * log10(rms)
        return ((db + 55.0) / 55.0).coerceIn(0.0, 1.0).toFloat()
    }

    fun isAllZero(buf: ByteArray): Boolean {
        for (b in buf) if (b.toInt() != 0) return false
        return true
    }
}
