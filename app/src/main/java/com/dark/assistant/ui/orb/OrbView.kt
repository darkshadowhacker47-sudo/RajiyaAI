package com.dark.assistant.ui.orb

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import kotlin.math.*

enum class OrbState { STANDBY, LISTENING, THINKING, SPEAKING }

// Values that ease toward their targets every frame.
private class Motion {
    var time = 0f
    var angle = 0f
    var speed = 0.15f
    var alpha = 0.42f
    var size = 1f
    var level = 0f
}

@Composable
fun OrbView(state: OrbState, audioLevel: Float, modifier: Modifier = Modifier) {
    val points = remember { fibonacciSphere() }
    val m = remember { Motion() }
    var frame by remember { mutableLongStateOf(0L) }
    val currentState by rememberUpdatedState(state)
    val currentLevel by rememberUpdatedState(audioLevel)

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            val s = currentState
            val ease = 1f - exp(-8f * dt)
            val speed = when (s) {
                OrbState.STANDBY -> 0.15f
                OrbState.THINKING -> 1.65f
                else -> 0.5f
            }
            m.speed += (speed - m.speed) * ease
            m.alpha += ((if (s == OrbState.STANDBY) 0.42f else 1f) - m.alpha) * ease
            m.size += ((if (s == OrbState.THINKING) 0.72f else 1f) - m.size) * ease
            val live = s == OrbState.LISTENING || s == OrbState.SPEAKING
            m.level += ((if (live) currentLevel else 0f) - m.level) * ease
            m.time += dt
            m.angle += m.speed * dt
            frame = now
        }
    }

    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
    Canvas(modifier) {
        frame // reading this redraws the canvas each frame
        val s = currentState
        val breathe = if (s == OrbState.STANDBY) 0.025f * sin(m.time * 1.6f) else 0f
        val pulse = if (s == OrbState.SPEAKING) m.level * 0.25f else 0f
        val radius = size.minDimension * 0.32f * (1f + breathe + pulse)
        val cy = cos(m.angle); val sy = sin(m.angle)
        val cx = cos(0.35f); val sx = sin(0.35f)
        points.forEachIndexed { i, p ->
            val x = p.x * cy + p.z * sy
            val z1 = p.z * cy - p.x * sy
            val y = p.y * cx - z1 * sx
            val z = p.y * sx + z1 * cx
            val spread = if (s == OrbState.LISTENING) 1f + m.level * 0.35f * (i % 7) / 6f else 1f
            val view = 2.8f / (2.8f - z * 0.6f)
            val depth = (z + 1f) / 2f
            val grow = if (s == OrbState.SPEAKING) 1f + m.level * 0.8f else 1f
            drawCircle(
                color = ink.copy(alpha = m.alpha * (0.3f + 0.7f * depth)),
                radius = (0.7f + 1.1f * depth) * density * m.size * grow,
                center = center + Offset(x, y) * (radius * view * spread)
            )
        }
    }
}
