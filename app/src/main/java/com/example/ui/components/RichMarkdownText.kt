package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class BulletItem(val text: String, val indent: Int) : MdBlock
    data class NumberedItem(val index: String, val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Divider : MdBlock
}

private val HighlightStopWords = setOf(
    "what", "which", "where", "when", "who", "whom", "whose", "why", "how",
    "is", "are", "was", "were", "the", "a", "an", "of", "for", "to", "in", "on", "at",
    "by", "from", "with", "about", "into", "that", "this", "these", "those",
    "and", "or", "but", "not", "can", "could", "should", "would", "do", "does", "did",
    "tell", "me", "explain", "define", "show", "find", "give", "using", "use",
    "apa", "yang", "dan", "di", "ke", "dari", "untuk", "ini", "itu", "adalah",
    "bagaimana", "mengapa", "kenapa", "siapa", "kapan", "dimana", "atau", "dengan"
)

fun extractHighlightKeywords(query: String): List<String> {
    return query
        .lowercase()
        .split(Regex("""[^\p{L}\p{N}]+"""))
        .map { it.trim() }
        .filter { it.length >= 2 && it !in HighlightStopWords }
        .distinct()
        .sortedByDescending { it.length }
        .take(8)
}

fun highlightKeywordsText(
    text: String,
    keywords: List<String>,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString = buildAnnotatedString {
    appendWithHighlights(text, keywords, highlightBg, highlightFg)
}

private fun AnnotatedString.Builder.appendWithHighlights(
    segment: String,
    keywords: List<String>,
    highlightBg: Color,
    highlightFg: Color
) {
    if (segment.isEmpty() || keywords.isEmpty()) {
        append(segment)
        return
    }
    val escaped = keywords.mapNotNull { kw ->
        val clean = kw.trim()
        when {
            clean.length >= 4 -> Regex.escape(clean) + """[\p{L}\p{N}]*"""
            clean.length >= 2 -> Regex.escape(clean)
            else -> null
        }
    }
    if (escaped.isEmpty()) {
        append(segment)
        return
    }
    val pattern = Regex("""(?i)\b(?:${escaped.joinToString("|")})""")
    var pos = 0
    for (m in pattern.findAll(segment)) {
        if (m.range.first > pos) {
            append(segment.substring(pos, m.range.first))
        }
        pushStyle(
            SpanStyle(
                background = highlightBg,
                color = highlightFg,
                fontWeight = FontWeight.SemiBold
            )
        )
        append(m.value)
        pop()
        pos = m.range.last + 1
    }
    if (pos < segment.length) {
        append(segment.substring(pos))
    }
}

/**
 * Lightweight, offline-safe Compose Markdown renderer for AI replies (saved & streaming).
 * Supports headings, bold, italic, inline code, fenced code blocks, bullet & numbered lists,
 * blockquotes, horizontal rules, highlighted [1] citation tags, and optional query keyword highlights.
 */
@Composable
fun RichMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    isStreaming: Boolean = false,
    highlightTerms: List<String> = emptyList()
) {
    val displayMarkdown = if (isStreaming) "$markdown ▍" else markdown
    val blocks = remember(displayMarkdown) { parseMarkdownBlocks(displayMarkdown) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val codeText = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeText, highlightTerms, highlightBg, highlightFg),
                        style = style,
                        color = textColor,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is MdBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeText, highlightTerms, highlightBg, highlightFg),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                        color = textColor
                    )
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indent * 12).dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (block.indent > 0) "◦" else "•",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryColor
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeText, highlightTerms, highlightBg, highlightFg),
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${block.index}.",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = primaryColor,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeText, highlightTerms, highlightBg, highlightFg),
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.CodeBlock -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language.uppercase(),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = block.code,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = codeText
                            )
                        }
                    }
                }

                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(22.dp)
                                .background(primaryColor.copy(alpha = 0.65f), RoundedCornerShape(99.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = formatInlineMarkdown(block.text, primaryColor, codeBg, codeText, highlightTerms, highlightBg, highlightFg),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = mutedColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                MdBlock.Divider -> {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MdBlock>()
    val paragraphLines = mutableListOf<String>()
    var inCode = false
    var codeLang = ""
    val codeLines = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphLines.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraphLines.joinToString("\n")))
            paragraphLines.clear()
        }
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.startsWith("```")) {
            if (inCode) {
                blocks.add(MdBlock.CodeBlock(codeLang, codeLines.joinToString("\n")))
                codeLines.clear()
                codeLang = ""
                inCode = false
            } else {
                flushParagraph()
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
            }
            continue
        }

        if (inCode) {
            codeLines.add(rawLine)
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
            continue
        }

        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            flushParagraph()
            blocks.add(MdBlock.Divider)
            continue
        }

        val headingMatch = Regex("^(#{1,4})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
            continue
        }

        if (trimmed.startsWith(">")) {
            flushParagraph()
            blocks.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            continue
        }

        val bulletMatch = Regex("^(\\s*)[-*•]\\s+(.*)$").find(rawLine)
        if (bulletMatch != null) {
            flushParagraph()
            val indent = (bulletMatch.groupValues[1].length / 2).coerceAtMost(2)
            blocks.add(MdBlock.BulletItem(bulletMatch.groupValues[2].trim(), indent))
            continue
        }

        val numberedMatch = Regex("^\\s*(\\d+)[.)]\\s+(.*)$").find(rawLine)
        if (numberedMatch != null) {
            flushParagraph()
            blocks.add(MdBlock.NumberedItem(numberedMatch.groupValues[1], numberedMatch.groupValues[2].trim()))
            continue
        }

        paragraphLines.add(trimmed)
    }

    if (inCode && codeLines.isNotEmpty()) {
        blocks.add(MdBlock.CodeBlock(codeLang, codeLines.joinToString("\n")))
    }
    flushParagraph()
    return blocks
}

private val InlineTokenRegex = Regex(
    """(\*\*\*[^*\n]+\*\*\*|\*\*[^*\n]+\*\*|__[^_\n]+__|`[^`\n]+`|\*[^*\n]+\*|\[\d+\]|▍)"""
)

private fun formatInlineMarkdown(
    text: String,
    primaryColor: Color,
    codeBg: Color,
    codeText: Color,
    highlightTerms: List<String>,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in InlineTokenRegex.findAll(text)) {
        if (match.range.first > cursor) {
            appendWithHighlights(text.substring(cursor, match.range.first), highlightTerms, highlightBg, highlightFg)
        }
        val token = match.value
        when {
            token == "▍" -> {
                pushStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold))
                append(token)
                pop()
            }
            token.startsWith("***") && token.endsWith("***") && token.length > 6 -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                appendWithHighlights(token.substring(3, token.length - 3), highlightTerms, highlightBg, highlightFg)
                pop()
            }
            (token.startsWith("**") && token.endsWith("**")) ||
                (token.startsWith("__") && token.endsWith("__")) -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendWithHighlights(token.substring(2, token.length - 2), highlightTerms, highlightBg, highlightFg)
                pop()
            }
            token.startsWith("`") && token.endsWith("`") -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = MonoFontFamily,
                        background = codeBg,
                        color = codeText,
                        fontSize = 13.sp
                    )
                )
                append(" ${token.substring(1, token.length - 1)} ")
                pop()
            }
            token.startsWith("*") && token.endsWith("*") -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendWithHighlights(token.substring(1, token.length - 1), highlightTerms, highlightBg, highlightFg)
                pop()
            }
            token.startsWith("[") && token.endsWith("]") -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = primaryColor, fontFamily = MonoFontFamily, fontSize = 12.sp))
                append(token)
                pop()
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        appendWithHighlights(text.substring(cursor), highlightTerms, highlightBg, highlightFg)
    }
}
