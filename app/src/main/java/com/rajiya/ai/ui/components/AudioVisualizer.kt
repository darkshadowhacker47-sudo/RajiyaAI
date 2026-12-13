package com.rajiya.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.ui.theme.ElectricBlue

/**
 * Scrolling level meter: every bar is a real sample of the audio [level] (microphone while
 * listening, assistant playback while speaking), taken 25 times per second. With no audio the
 * bars stay flat; nothing is animated artificially.
 */
@Composable
fun AudioVisualizer(
    state: VoiceState,
    modifier: Modifier = Modifier,
    barCount: Int = 28,
    level: () -> Float = { 0f }
) {
    val history = remember(barCount) { FloatArray(barCount) }
    var tick by remember { mutableIntStateOf(0) }
    val currentLevel by rememberUpdatedState(level)

    LaunchedEffect(barCount) {
        var accumulated = 0f
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            accumulated += (now - last) / 1_000_000_000f
            last = now
            if (accumulated >= SAMPLE_INTERVAL_S) {
                accumulated = 0f
                System.arraycopy(history, 1, history, 0, barCount - 1)
                history[barCount - 1] = currentLevel().coerceIn(0f, 1f)
                tick++
            }
        }
    }

    val accent = state.accentColor()
    Canvas(modifier = modifier.fillMaxWidth().height(48.dp)) {
        @Suppress("UNUSED_VARIABLE")
        val invalidateOnTick = tick
        val slot = size.width / barCount
        val barWidth = slot * 0.5f
        val brush = Brush.horizontalGradient(
            colors = listOf(ElectricBlue, accent, ElectricBlue),
            startX = 0f,
            endX = size.width
        )
        for (i in 0 until barCount) {
            val h = size.height * (0.06f + 0.94f * history[i])
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * slot + (slot - barWidth) / 2f, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

private const val SAMPLE_INTERVAL_S = 0.04f
