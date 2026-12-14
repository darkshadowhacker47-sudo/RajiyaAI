package com.rajiya.ai.ui.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** Block-level Markdown elements understood by the chat renderer. */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    /** [marker] is "•" for bullets or "1." for ordered items; [indent] counts leading spaces. */
    data class ListItem(val indent: Int, val marker: String, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    /** [closed] is false while a fence is still open (for example mid-stream). */
    data class Code(val language: String, val code: String, val closed: Boolean) : MdBlock
    data object Rule : MdBlock
}

private val FENCE = Regex("^\\s*```\\s*([\\w+#.-]*)\\s*$")
private val HEADING = Regex("^\\s{0,3}(#{1,6})\\s+(.*?)\\s*#*\\s*$")
private val BULLET = Regex("^(\\s*)[*+-]\\s+(.*)$")
private val ORDERED = Regex("^(\\s*)(\\d{1,3})[.)]\\s+(.*)$")
private val QUOTE = Regex("^\\s*>\\s?(.*)$")
private val RULE = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")

/** Parses Markdown without any library. Tolerates incomplete input, so it is safe while streaming. */
fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()
    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MdBlock.Paragraph(paragraph.toString())
            paragraph.setLength(0)
        }
    }

    var inCode = false
    var language = ""
    val code = StringBuilder()

    for (rawLine in source.split("\n")) {
        val line = rawLine.trimEnd('\r')

        if (inCode) {
            val fence = FENCE.matchEntire(line)
            if (fence != null && fence.groupValues[1].isEmpty()) {
                blocks += MdBlock.Code(language, code.toString().trimEnd('\n'), closed = true)
                inCode = false
                code.setLength(0)
            } else {
                code.append(line).append('\n')
            }
            continue
        }

        val fence = FENCE.matchEntire(line)
        if (fence != null) {
            flushParagraph()
            inCode = true
            language = fence.groupValues[1]
            continue
        }
        if (line.isBlank()) {
            flushParagraph()
            continue
        }
        val heading = HEADING.matchEntire(line)
        if (heading != null) {
            flushParagraph()
            blocks += MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
            continue
        }
        if (RULE.matches(line)) {
            flushParagraph()
            blocks += MdBlock.Rule
            continue
        }
        val quote = QUOTE.matchEntire(line)
        if (quote != null) {
            flushParagraph()
            blocks += MdBlock.Quote(quote.groupValues[1])
            continue
        }
        val bullet = BULLET.matchEntire(line)
        if (bullet != null) {
            flushParagraph()
            blocks += MdBlock.ListItem(bullet.groupValues[1].length, "•", bullet.groupValues[2])
            continue
        }
        val ordered = ORDERED.matchEntire(line)
        if (ordered != null) {
            flushParagraph()
            blocks += MdBlock.ListItem(ordered.groupValues[1].length, ordered.groupValues[2] + ".", ordered.groupValues[3])
            continue
        }
        if (paragraph.isNotEmpty()) paragraph.append('\n')
        paragraph.append(line)
    }
    if (inCode) blocks += MdBlock.Code(language, code.toString().trimEnd('\n'), closed = false)
    flushParagraph()
    return blocks
}

/** Inline Markdown: `code`, **bold**, __bold__, *italic*, _italic_ and \* escapes. Unmatched markers stay literal. */
fun parseInline(text: String, codeBackground: Color, codeColor: Color): AnnotatedString =
    buildAnnotatedString { appendInline(text, codeBackground, codeColor) }

private const val ESCAPABLE = "\\`*_{}[]()#+-.!>~|"

private fun AnnotatedString.Builder.appendInline(s: String, codeBackground: Color, codeColor: Color) {
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            append(plain.toString())
            plain.setLength(0)
        }
    }

    var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            c == '\\' && i + 1 < s.length && s[i + 1] in ESCAPABLE -> {
                plain.append(s[i + 1])
                i += 2
            }
            c == '`' -> {
                val end = s.indexOf('`', i + 1)
                if (end > i + 1) {
                    flush()
                    withStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground, color = codeColor)
                    ) { append(s.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    plain.append(c)
                    i++
                }
            }
            (c == '*' || c == '_') && s.startsWith("$c$c", i) -> {
                val marker = "$c$c"
                val end = s.indexOf(marker, i + 2)
                val boundaryOk = c == '*' || i == 0 || !s[i - 1].isLetterOrDigit()
                if (boundaryOk && end > i + 2) {
                    flush()
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendInline(s.substring(i + 2, end), codeBackground, codeColor)
                    }
                    i = end + 2
                } else {
                    plain.append(marker)
                    i += 2
                }
            }
            c == '*' || c == '_' -> {
                val end = if (canOpenItalic(s, i, c)) findItalicEnd(s, i + 1, c) else -1
                if (end > i + 1) {
                    flush()
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInline(s.substring(i + 1, end), codeBackground, codeColor)
                    }
                    i = end + 1
                } else {
                    plain.append(c)
                    i++
                }
            }
            else -> {
                plain.append(c)
                i++
            }
        }
    }
    flush()
}

private fun canOpenItalic(s: String, i: Int, c: Char): Boolean {
    if (i + 1 >= s.length || s[i + 1].isWhitespace()) return false
    // snake_case_words must not turn into italics
    if (c == '_' && i > 0 && s[i - 1].isLetterOrDigit()) return false
    return true
}

private fun findItalicEnd(s: String, from: Int, c: Char): Int {
    var j = from
    while (j < s.length) {
        if (s[j] == c && !s[j - 1].isWhitespace()) {
            val next = if (j + 1 < s.length) s[j + 1] else ' '
            val closes = if (c == '*') next != '*' else !next.isLetterOrDigit()
            if (closes) return j
        }
        j++
    }
    return -1
}
