package com.cstudio.ide.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * High-contrast C syntax highlighter aligned with C Studio's palette:
 * Purple (keywords), Blue (types & functions), Green (strings/chars),
 * Orange (numbers & preprocessor directives), Slate (comments).
 */
class CSyntaxVisualTransformation(private val isLightTheme: Boolean) : VisualTransformation {

    private val keywordColor = if (isLightTheme) Color(0xFF7E22CE) else Color(0xFFC084FC)
    private val typeColor = if (isLightTheme) Color(0xFF0369A1) else Color(0xFF38BDF8)
    private val functionColor = if (isLightTheme) Color(0xFF1D4ED8) else Color(0xFF60A5FA)
    private val stringColor = if (isLightTheme) Color(0xFF15803D) else Color(0xFF4ADE80)
    private val numberColor = if (isLightTheme) Color(0xFFC2410C) else Color(0xFFFB923C)
    private val preprocColor = if (isLightTheme) Color(0xFFB45309) else Color(0xFFF59E0B)
    private val commentColor = if (isLightTheme) Color(0xFF64748B) else Color(0xFF6B7280)

    private val keywords = setOf(
        "auto", "break", "case", "const", "continue", "default", "do", "else",
        "enum", "extern", "for", "goto", "if", "inline", "register", "restrict",
        "return", "sizeof", "static", "struct", "switch", "typedef", "union",
        "volatile", "while"
    )

    private val types = setOf(
        "void", "char", "short", "int", "long", "float", "double", "signed",
        "unsigned", "bool", "_Bool", "size_t", "FILE", "int8_t", "int16_t",
        "int32_t", "int64_t", "uint8_t", "uint16_t", "uint32_t", "uint64_t", "NULL"
    )

    private val tokenRegex = Regex(
        """(//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|^\s*#\s*[a-zA-Z_]+\b|\b0x[0-9a-fA-F]+\b|\b\d+(?:\.\d+)?[uUlLfF]*\b|\b[a-zA-Z_][a-zA-Z0-9_]*\b(?=\s*\()|\b[a-zA-Z_][a-zA-Z0-9_]*\b)""",
        setOf(RegexOption.MULTILINE)
    )

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            for (match in tokenRegex.findAll(raw)) {
                val tok = match.value
                val start = match.range.first
                val end = match.range.last + 1

                val style = when {
                    tok.startsWith("//") || tok.startsWith("/*") ->
                        SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
                    tok.startsWith("\"") || tok.startsWith("'") ->
                        SpanStyle(color = stringColor)
                    tok.trimStart().startsWith("#") ->
                        SpanStyle(color = preprocColor, fontWeight = FontWeight.Medium)
                    tok[0].isDigit() ->
                        SpanStyle(color = numberColor)
                    tok in keywords ->
                        SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                    tok in types ->
                        SpanStyle(color = typeColor, fontWeight = FontWeight.Medium)
                    end < raw.length && raw.substring(end).trimStart().startsWith("(") ->
                        SpanStyle(color = functionColor, fontWeight = FontWeight.Medium)
                    else -> null
                }

                if (style != null) {
                    addStyle(style, start, end)
                }
            }
        }

        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
