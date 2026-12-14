package com.rajiya.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NavyElevated
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack

/** Renders Markdown with plain Compose: headings, lists, bold, italic, inline code and code blocks. */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = IceWhite
) {
    val blocks = remember(text) { parseMarkdown(text) }
    val body = MaterialTheme.typography.bodyLarge
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEachIndexed { index, block ->
            key(index) {
                when (block) {
                    is MdBlock.Heading -> {
                        val size = when (block.level) {
                            1 -> 22.sp
                            2 -> 19.sp
                            3 -> 17.sp
                            else -> 16.sp
                        }
                        Text(
                            text = remember(block.text) { parseInline(block.text, NavyElevated, NeonCyan) },
                            style = body.copy(fontSize = size, lineHeight = size * 1.3f, fontWeight = FontWeight.Bold),
                            color = color
                        )
                    }
                    is MdBlock.Paragraph -> Text(
                        text = remember(block.text) { parseInline(block.text, NavyElevated, NeonCyan) },
                        style = body,
                        color = color
                    )
                    is MdBlock.ListItem -> Row(modifier = Modifier.padding(start = (block.indent * 6).dp)) {
                        Text(
                            text = block.marker,
                            style = body,
                            color = NeonCyan,
                            modifier = Modifier.width(if (block.marker == "•") 18.dp else 28.dp)
                        )
                        Text(
                            text = remember(block.text) { parseInline(block.text, NavyElevated, NeonCyan) },
                            style = body,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is MdBlock.Quote -> Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(NeonCyan.copy(alpha = 0.6f))
                        )
                        Text(
                            text = remember(block.text) { parseInline(block.text, NavyElevated, NeonCyan) },
                            style = body.copy(fontStyle = FontStyle.Italic),
                            color = MutedBlue,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                    is MdBlock.Code -> CodeBlock(block)
                    MdBlock.Rule -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(ElectricBlue.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(block: MdBlock.Code) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(VoidBlack.copy(alpha = 0.6f))
            .border(1.dp, ElectricBlue.copy(alpha = 0.3f), shape)
    ) {
        if (block.language.isNotBlank()) {
            Text(
                text = block.language.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MutedBlue,
                modifier = Modifier.padding(start = 10.dp, top = 6.dp)
            )
        }
        Box(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = block.code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = IceWhite,
                softWrap = false
            )
        }
    }
}
