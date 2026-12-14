package com.rajiya.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.NeonCyan

private val GlassShape = RoundedCornerShape(20.dp)

/** Frosted-glass look: translucent white gradient fill, light gradient rim, soft [tint] highlight. */
fun Modifier.glass(tint: Color = NeonCyan, shape: androidx.compose.ui.graphics.Shape = GlassShape): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.09f), tint.copy(alpha = 0.035f), Color.White.copy(alpha = 0.02f))
            )
        )
        .border(
            1.dp,
            Brush.linearGradient(listOf(tint.copy(alpha = 0.5f), ElectricBlue.copy(alpha = 0.08f), tint.copy(alpha = 0.22f))),
            shape
        )

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    tint: Color = NeonCyan,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .glass(tint)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}
