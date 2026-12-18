package com.crabby.companion.luau

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

data class LuauSyntaxColors(
    val keyword: Color = Color(0xFFB392F0),
    val builtin: Color = Color(0xFF79C0FF),
    val typeName: Color = Color(0xFF7EE787),
    val string: Color = Color(0xFFA5D6FF),
    val number: Color = Color(0xFFFFAB70),
    val comment: Color = Color(0xFF6E7681),
    val operator: Color = Color(0xFFD2A8FF),
    val identifier: Color = Color(0xFFE6EDF3),
    val punctuation: Color = Color(0xFF9DA7B3)
)

object LuauSyntaxHighlighter {

    fun highlight(source: String, colors: LuauSyntaxColors = LuauSyntaxColors()): AnnotatedString {
        if (source.isEmpty()) return AnnotatedString("")
        val tokens = LuauTokenizer.tokenize(source)
        return buildAnnotatedString {
            append(source)
            for (tok in tokens) {
                val style = when (tok.type) {
                    LuauTokenType.KEYWORD -> SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold)
                    LuauTokenType.BUILTIN -> SpanStyle(color = colors.builtin)
                    LuauTokenType.TYPE_NAME -> SpanStyle(color = colors.typeName)
                    LuauTokenType.STRING -> SpanStyle(color = colors.string)
                    LuauTokenType.NUMBER -> SpanStyle(color = colors.number)
                    LuauTokenType.COMMENT -> SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic)
                    LuauTokenType.OPERATOR -> SpanStyle(color = colors.operator)
                    LuauTokenType.IDENTIFIER -> SpanStyle(color = colors.identifier)
                    LuauTokenType.PUNCTUATION -> SpanStyle(color = colors.punctuation)
                    LuauTokenType.WHITESPACE -> null
                }
                if (style != null) {
                    addStyle(style, tok.start, tok.end)
                }
            }
        }
    }
}

class LuauVisualTransformation(
    private val enabled: Boolean,
    private val colors: LuauSyntaxColors
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val transformed = if (enabled) {
            LuauSyntaxHighlighter.highlight(text.text, colors)
        } else {
            text
        }
        return TransformedText(transformed, OffsetMapping.Identity)
    }
}
