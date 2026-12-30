package uwu.realness.gitveu.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Lightweight, dependency-free GitHub Releases Markdown parser & Compose renderer.
 * Supports headings (#/##/###), bullet & numbered lists, blockquotes (>), horizontal rules,
 * inline **bold**, *italic*, ~~strikethrough~~, `inline code`, [links](url), and bare URLs.
 */
sealed class MarkdownBlock {
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class BulletItem(val marker: String, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Quote(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Paragraph(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class CodeBlock(val code: String) : MarkdownBlock()
    data object Divider : MarkdownBlock()
}

sealed class MarkdownSpan {
    data class Plain(val text: String) : MarkdownSpan()
    data class Bold(val text: String) : MarkdownSpan()
    data class Italic(val text: String) : MarkdownSpan()
    data class Strike(val text: String) : MarkdownSpan()
    data class Code(val text: String) : MarkdownSpan()
    data class Link(val label: String, val url: String) : MarkdownSpan()
}

object MarkdownParser {

    private val headingRegex = Regex("""^(#{1,4})\s+(.+)$""")
    private val bulletRegex = Regex("""^\s*[-*•]\s+(.+)$""")
    private val orderedRegex = Regex("""^\s*(\d+\.)\s+(.+)$""")
    private val dividerRegex = Regex("""^\s*([-*_])\1{2,}\s*$""")

    // Inline token priority: markdown link -> inline code -> bold -> strike -> italic -> bare URL
    private val inlineRegex = Regex(
        """\[([^\]]+)\]\((https?://[^\s)]+)\)|`([^`]+)`|\*\*([^*]+)\*\*|__([^_]+)__|~~([^~]+)~~|\*([^*\n]+)\*|(https?://[^\s<>)\]]+)"""
    )

    fun parse(markdown: String): List<MarkdownBlock> {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').lines()
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block ```...```
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // skip closing ```
                if (codeLines.isNotEmpty()) {
                    blocks.add(MarkdownBlock.CodeBlock(codeLines.joinToString("\n")))
                }
                continue
            }

            if (dividerRegex.matches(trimmed)) {
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }

            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val content = headingMatch.groupValues[2].trim()
                blocks.add(MarkdownBlock.Heading(level, parseInline(content)))
                i++
                continue
            }

            if (trimmed.startsWith(">")) {
                val quoteText = trimmed.removePrefix(">").trim()
                if (quoteText.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Quote(parseInline(quoteText)))
                }
                i++
                continue
            }

            val bulletMatch = bulletRegex.matchEntire(raw)
            if (bulletMatch != null) {
                blocks.add(MarkdownBlock.BulletItem("•", parseInline(bulletMatch.groupValues[1].trim())))
                i++
                continue
            }

            val orderedMatch = orderedRegex.matchEntire(raw)
            if (orderedMatch != null) {
                blocks.add(MarkdownBlock.BulletItem(orderedMatch.groupValues[1], parseInline(orderedMatch.groupValues[2].trim())))
                i++
                continue
            }

            blocks.add(MarkdownBlock.Paragraph(parseInline(trimmed)))
            i++
        }

        return blocks
    }

    fun parseInline(text: String): List<MarkdownSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<MarkdownSpan>()
        var cursor = 0

        for (match in inlineRegex.findAll(text)) {
            if (match.range.first > cursor) {
                spans.add(MarkdownSpan.Plain(text.substring(cursor, match.range.first)))
            }
            val g = match.groupValues
            when {
                g[1].isNotEmpty() && g[2].isNotEmpty() -> spans.add(MarkdownSpan.Link(g[1], g[2]))
                g[3].isNotEmpty() -> spans.add(MarkdownSpan.Code(g[3]))
                g[4].isNotEmpty() -> spans.add(MarkdownSpan.Bold(g[4]))
                g[5].isNotEmpty() -> spans.add(MarkdownSpan.Bold(g[5]))
                g[6].isNotEmpty() -> spans.add(MarkdownSpan.Strike(g[6]))
                g[7].isNotEmpty() -> spans.add(MarkdownSpan.Italic(g[7]))
                g[8].isNotEmpty() -> {
                    val url = g[8].trimEnd('.', ',', ';', ':')
                    spans.add(MarkdownSpan.Link(url, url))
                    val trailing = g[8].substring(url.length)
                    if (trailing.isNotEmpty()) spans.add(MarkdownSpan.Plain(trailing))
                }
            }
            cursor = match.range.last + 1
        }

        if (cursor < text.length) {
            spans.add(MarkdownSpan.Plain(text.substring(cursor)))
        }
        return spans
    }
}

private const val URL_ANNOTATION_TAG = "URL"

@Composable
fun MarkdownReleaseNotes(
    markdown: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val headingColor = MaterialTheme.colorScheme.onSurface
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val codeFg = MaterialTheme.colorScheme.onSurface
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = headingColor
                        )
                        2 -> MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = headingColor
                        )
                        else -> MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = headingColor
                        )
                    }
                    MarkdownInlineText(
                        spans = block.spans,
                        style = style,
                        linkColor = primaryColor,
                        codeBg = codeBg,
                        codeFg = codeFg,
                        onOpenUrl = onOpenUrl,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = primaryColor
                            )
                        )
                        MarkdownInlineText(
                            spans = block.spans,
                            style = MaterialTheme.typography.bodySmall.copy(color = textColor),
                            linkColor = primaryColor,
                            codeBg = codeBg,
                            codeFg = codeFg,
                            onOpenUrl = onOpenUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(primaryColor.copy(alpha = 0.65f))
                        )
                        MarkdownInlineText(
                            spans = block.spans,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = textColor.copy(alpha = 0.9f),
                                fontStyle = FontStyle.Italic
                            ),
                            linkColor = primaryColor,
                            codeBg = codeBg,
                            codeFg = codeFg,
                            onOpenUrl = onOpenUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(codeBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = codeFg
                            )
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    MarkdownInlineText(
                        spans = block.spans,
                        style = MaterialTheme.typography.bodySmall.copy(color = textColor),
                        linkColor = primaryColor,
                        codeBg = codeBg,
                        codeFg = codeFg,
                        onOpenUrl = onOpenUrl
                    )
                }
                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = dividerColor,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun MarkdownInlineText(
    spans: List<MarkdownSpan>,
    style: TextStyle,
    linkColor: Color,
    codeBg: Color,
    codeFg: Color,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val annotated: AnnotatedString = remember(spans, linkColor, codeBg, codeFg) {
        buildAnnotatedString {
            spans.forEach { span ->
                when (span) {
                    is MarkdownSpan.Plain -> append(span.text)
                    is MarkdownSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(span.text)
                    }
                    is MarkdownSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(span.text)
                    }
                    is MarkdownSpan.Strike -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(span.text)
                    }
                    is MarkdownSpan.Code -> withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            color = codeFg
                        )
                    ) {
                        append(" ${span.text} ")
                    }
                    is MarkdownSpan.Link -> {
                        pushStringAnnotation(tag = URL_ANNOTATION_TAG, annotation = span.url)
                        withStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(span.label)
                        }
                        pop()
                    }
                }
            }
        }
    }

    val hasLinks = remember(spans) { spans.any { it is MarkdownSpan.Link } }
    if (hasLinks) {
        ClickableText(
            text = annotated,
            style = style,
            modifier = modifier,
            onClick = { offset ->
                annotated.getStringAnnotations(tag = URL_ANNOTATION_TAG, start = offset, end = offset)
                    .firstOrNull()
                    ?.let { onOpenUrl(it.item) }
            }
        )
    } else {
        Text(
            text = annotated,
            style = style,
            modifier = modifier
        )
    }
}
