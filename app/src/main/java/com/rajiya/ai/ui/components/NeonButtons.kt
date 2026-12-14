package com.rajiya.ai.ui.components

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.NavySurface
import com.rajiya.ai.ui.theme.NeonCyan

/** Round glass button with a caption. Dimmed and inert when [enabled] is false. */
@Composable
fun NeonIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = NeonCyan,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.35f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .glass(accent, CircleShape)
                .background(NavySurface.copy(alpha = 0.55f), CircleShape)
                .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent.copy(alpha = 0.85f)
        )
    }
}

/**
 * Circular gradient button with an animated halo: two rings expand and fade forever.
 * The halo is decoration; when [level] is supplied the rings also swell with that real audio level.
 */
@Composable
fun HaloButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gradient: List<Color> = listOf(NeonCyan, ElectricBlue),
    halo: Color = NeonCyan,
    size: Dp = 92.dp,
    level: () -> Float = { 0f },
    icon: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "halo")
    val first by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearOutSlowInEasing), RepeatMode.Restart),
        label = "haloFirst"
    )
    val second by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset(1300)
        ),
        label = "haloSecond"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val base = this.size.minDimension / 2f
                val swell = 1f + 0.25f * level().coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(halo.copy(alpha = 0.40f), Color.Transparent),
                        radius = base * 1.9f * swell
                    ),
                    radius = base * 1.9f * swell
                )
                for (p in listOf(first, second)) {
                    drawCircle(
                        color = halo.copy(alpha = (1f - p) * 0.5f),
                        radius = base * (1.02f + 0.75f * p) * swell,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
            .padding(6.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradient))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

/** Primary voice-activation button on the home screen. */
@Composable
fun MicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    HaloButton(onClick = onClick, modifier = modifier, icon = icon)
}
