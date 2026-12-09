package com.rajiya.ai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.ThinkingViolet
import com.rajiya.ai.ui.theme.AlertAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun VoiceState.accentColor(): Color = when (this) {
    VoiceState.DISCONNECTED -> MutedBlue
    VoiceState.CONNECTING -> AlertAmber
    VoiceState.LISTENING -> NeonCyan
    VoiceState.THINKING -> ThinkingViolet
    VoiceState.SPEAKING -> ElectricBlue
}

private fun VoiceState.pulseMillis(): Int = when (this) {
    VoiceState.DISCONNECTED -> 3600
    VoiceState.CONNECTING -> 1200
    VoiceState.LISTENING -> 2200
    VoiceState.THINKING -> 900
    VoiceState.SPEAKING -> 1400
}

/**
 * Central glowing AI orb. The motion is an ambient, state-dependent animation;
 * it does not claim to represent real audio levels (that comes with Phase 4).
 */
@Composable
fun AiOrb(
    state: VoiceState,
    modifier: Modifier = Modifier,
    diameter: Dp = 260.dp
) {
    val accent by animateColorAsState(
        targetValue = state.accentColor(),
        animationSpec = tween(500),
        label = "orbAccent"
    )
    val transition = rememberInfiniteTransition(label = "orb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "orbRotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(state.pulseMillis(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPulse"
    )

    Canvas(modifier = modifier.size(diameter)) {
        val c = center
        val r = this.size.minDimension / 2f

        // Outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.32f), Color.Transparent),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )

        // Glowing core
        val coreR = r * 0.52f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.9f),
                    accent.copy(alpha = 0.85f),
                    ElectricBlue.copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = c,
                radius = coreR * 1.25f
            ),
            radius = coreR * 1.25f,
            center = c
        )

        // Inner rotating arcs
        val ring1 = r * 0.70f
        rotate(degrees = rotation, pivot = c) {
            drawArc(
                color = accent,
                startAngle = 0f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(c.x - ring1, c.y - ring1),
                size = Size(ring1 * 2, ring1 * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent.copy(alpha = 0.6f),
                startAngle = 180f,
                sweepAngle = 50f,
                useCenter = false,
                topLeft = Offset(c.x - ring1, c.y - ring1),
                size = Size(ring1 * 2, ring1 * 2),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Dashed counter-rotating ring
        val ring2 = r * 0.82f
        rotate(degrees = -rotation * 0.7f, pivot = c) {
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = ring2,
                center = c,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 18f))
                )
            )
        }

        // Thin outer ring and tick marks
        drawCircle(
            color = accent.copy(alpha = 0.25f),
            radius = r * 0.93f,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
        rotate(degrees = rotation * 0.3f, pivot = c) {
            val tickCount = 72
            for (i in 0 until tickCount) {
                val angle = (2 * PI * i / tickCount).toFloat()
                val long = i % 6 == 0
                val inner = r * (if (long) 0.94f else 0.96f)
                val outer = r * 0.99f
                drawLine(
                    color = accent.copy(alpha = if (long) 0.8f else 0.35f),
                    start = Offset(c.x + cos(angle) * inner, c.y + sin(angle) * inner),
                    end = Offset(c.x + cos(angle) * outer, c.y + sin(angle) * outer),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}
