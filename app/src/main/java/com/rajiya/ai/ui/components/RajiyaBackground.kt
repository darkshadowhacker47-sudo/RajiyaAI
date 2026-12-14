package com.rajiya.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.rajiya.ai.ui.theme.DeepNavy
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack

/**
 * Dark HUD backdrop: deep navy gradient, a faint cyan grid that fades out toward the edges,
 * a soft central glow and thin corner brackets. Drawn once; nothing animates.
 */
@Composable
fun RajiyaBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VoidBlack, DeepNavy, VoidBlack)))
            .drawBehind {
                val w = size.width
                val h = size.height
                val glowCenter = Offset(w / 2f, h * 0.38f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricBlue.copy(alpha = 0.18f), Color.Transparent),
                        center = glowCenter,
                        radius = w * 0.9f
                    ),
                    radius = w * 0.9f,
                    center = glowCenter
                )

                // HUD grid
                val step = 36.dp.toPx()
                val line = NeonCyan.copy(alpha = 0.055f)
                var x = 0f
                while (x <= w) {
                    drawLine(line, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y <= h) {
                    drawLine(line, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    y += step
                }

                // Fade the grid (and everything under it) toward the screen edges
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, VoidBlack.copy(alpha = 0.85f)),
                        center = Offset(w / 2f, h / 2f),
                        radius = maxOf(w, h) * 0.75f
                    )
                )

                // Corner brackets
                val inset = 14.dp.toPx()
                val arm = 22.dp.toPx()
                val bracket = NeonCyan.copy(alpha = 0.35f)
                val sw = 1.5.dp.toPx()
                fun corner(cx: Float, cy: Float, dx: Float, dy: Float) {
                    drawLine(bracket, Offset(cx, cy), Offset(cx + dx * arm, cy), sw, StrokeCap.Round)
                    drawLine(bracket, Offset(cx, cy), Offset(cx, cy + dy * arm), sw, StrokeCap.Round)
                }
                corner(inset, inset, 1f, 1f)
                corner(w - inset, inset, -1f, 1f)
                corner(inset, h - inset, 1f, -1f)
                corner(w - inset, h - inset, -1f, -1f)
            }
    ) {
        content()
    }
}
