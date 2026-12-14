package com.openword.app.core.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

object MarkdownFormatter {
    fun toAnnotatedString(
        raw: String,
        codeColor: Color = Color(0xFF1CC5DC),
    ): AnnotatedString {
        val normalized = raw
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                val trimmed = line.trimStart()
                when {
                    trimmed.startsWith("### ") -> trimmed.removePrefix("### ").trim()
                    trimmed.startsWith("## ") -> trimmed.removePrefix("## ").trim()
                    trimmed.startsWith("# ") -> trimmed.removePrefix("# ").trim()
                    trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ").trim()
                    trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ").trim()
                    else -> line
                }
            }
            .trim()

        val tokenRegex = Regex("""\*\*(.+?)\*\*|`([^`]+?)`|\*(.+?)\*""")
        return buildAnnotatedString {
            var cursor = 0
            for (match in tokenRegex.findAll(normalized)) {
                if (match.range.first > cursor) {
                    append(normalized.substring(cursor, match.range.first))
                }
                val boldText = match.groups[1]?.value
                val codeText = match.groups[2]?.value
                val italicText = match.groups[3]?.value
                when {
                    boldText != null -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(boldText)
                        }
                    }
                    codeText != null -> {
                        withStyle(
                            SpanStyle(
                                color = codeColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            append(codeText)
                        }
                    }
                    italicText != null -> {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(italicText)
                        }
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < normalized.length) {
                append(normalized.substring(cursor))
            }
        }
    }

    fun stripToPlainText(raw: String): String = toAnnotatedString(raw).text
}
