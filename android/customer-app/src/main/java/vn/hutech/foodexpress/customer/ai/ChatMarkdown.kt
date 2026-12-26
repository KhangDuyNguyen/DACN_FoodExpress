package vn.hutech.foodexpress.customer.ai

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** Doan van ban da tach: text + kieu (dam/nghieng). */
data class MarkdownSpan(val text: String, val bold: Boolean = false, val italic: Boolean = false)

private val TOKEN = Regex("""\*\*(.+?)\*\*|\*(.+?)\*""")

/**
 * Chuyen markdown don gian ma LLM hay tra ve sang cac doan co kieu:
 * **dam**, *nghieng*, dong bat dau "- " hoac "* " thanh "• ".
 */
fun parseChatMarkdown(raw: String): List<MarkdownSpan> {
    val normalized = raw.lines().joinToString("\n") { line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ")
            trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ")
            else -> line
        }
    }
    val spans = mutableListOf<MarkdownSpan>()
    var last = 0
    for (match in TOKEN.findAll(normalized)) {
        if (match.range.first > last) spans += MarkdownSpan(normalized.substring(last, match.range.first))
        val bold = match.groupValues[1]
        spans += if (bold.isNotEmpty()) MarkdownSpan(bold, bold = true) else MarkdownSpan(match.groupValues[2], italic = true)
        last = match.range.last + 1
    }
    if (last < normalized.length) spans += MarkdownSpan(normalized.substring(last))
    return spans
}

fun chatMarkdown(raw: String): AnnotatedString = buildAnnotatedString {
    for (span in parseChatMarkdown(raw)) {
        when {
            span.bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(span.text) }
            span.italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(span.text) }
            else -> append(span.text)
        }
    }
}
