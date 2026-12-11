package com.rajiya.ai.ui.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`]+)`""")

/**
 * Tiny, safe subset of Markdown for Gemini replies: **bold**, `code`, "# " headings and
 * "* " / "- " bullets. Everything else is shown as plain text.
 */
fun markdownLite(text: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    val lines = text.split("\n")
    lines.forEachIndexed { index, rawLine ->
        var line = rawLine
        var heading = false
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("# ") || trimmed.startsWith("## ") || trimmed.startsWith("### ") -> {
                line = trimmed.trimStart('#').trimStart()
                heading = true
            }
            trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                val indent = rawLine.length - trimmed.length
                line = " ".repeat(indent) + "• " + trimmed.substring(2)
            }
        }
        if (heading) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(line, codeBackground) }
        } else {
            appendInline(line, codeBackground)
        }
        if (index < lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendInline(line: String, codeBackground: Color) {
    var cursor = 0
    for (match in INLINE.findAll(line)) {
        append(line.substring(cursor, match.range.first))
        val bold = match.groups[1]?.value
        val code = match.groups[2]?.value
        if (bold != null) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
        } else if (code != null) {
            withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) { append(code) }
        }
        cursor = match.range.last + 1
    }
    append(line.substring(cursor))
}
