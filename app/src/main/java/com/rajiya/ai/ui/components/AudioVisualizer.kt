package com.rajiya.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.ui.theme.ElectricBlue
import kotlin.math.PI
import kotlin.math.sin

private fun VoiceState.amplitude(): Float = when (this) {
    VoiceState.DISCONNECTED -> 0.08f
    VoiceState.CONNECTING -> 0.25f
    VoiceState.LISTENING -> 0.6f
    VoiceState.THINKING -> 0.35f
    VoiceState.SPEAKING -> 1f
}

/**
 * Small sound-wave visualizer. In Phase 1 it is an ambient animation that follows the
 * voice state; in Phase 4 it will be fed with real microphone / playback levels.
 */
@Composable
fun AudioVisualizer(
    state: VoiceState,
    modifier: Modifier = Modifier,
    barCount: Int = 28
) {
    val amp by animateFloatAsState(
        targetValue = state.amplitude(),
        animationSpec = tween(400),
        label = "vizAmplitude"
    )
    val transition = rememberInfiniteTransition(label = "viz")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "vizPhase"
    )
    val accent = state.accentColor()

    Canvas(modifier = modifier.fillMaxWidth().height(48.dp)) {
        val slot = size.width / barCount
        val barWidth = slot * 0.5f
        val brush = Brush.horizontalGradient(
            colors = listOf(ElectricBlue, accent, ElectricBlue),
            startX = 0f,
            endX = size.width
        )
        for (i in 0 until barCount) {
            val wave = 0.5f + 0.5f * sin(phase + i * 0.55f)
            val fraction = 0.1f + amp * 0.9f * wave
            val h = size.height * fraction
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * slot + (slot - barWidth) / 2f, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}
