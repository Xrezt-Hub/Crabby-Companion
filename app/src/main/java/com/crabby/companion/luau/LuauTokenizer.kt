package com.crabby.companion.luau

enum class LuauTokenType {
    KEYWORD,
    BUILTIN,
    TYPE_NAME,
    STRING,
    NUMBER,
    COMMENT,
    IDENTIFIER,
    OPERATOR,
    PUNCTUATION,
    WHITESPACE
}

data class LuauToken(
    val type: LuauTokenType,
    val text: String,
    val start: Int,
    val end: Int,
    val line: Int,
    val column: Int
)

object LuauTokenizer {

    val KEYWORDS = setOf(
        "and", "break", "continue", "do", "else", "elseif", "end", "export",
        "false", "for", "function", "if", "in", "local", "nil", "not", "or",
        "repeat", "return", "then", "true", "type", "until", "while"
    )

    val BUILTINS = setOf(
        "print", "warn", "error", "assert", "type", "typeof", "tostring",
        "tonumber", "pairs", "ipairs", "next", "select", "pcall", "xpcall",
        "require", "game", "workspace", "script", "math", "string", "table",
        "task", "os", "tick", "Instance", "Vector3", "Vector2", "CFrame",
        "Color3", "UDim2", "UDim", "Enum", "BrickColor"
    )

    val TYPE_NAMES = setOf(
        "number", "string", "boolean", "any", "unknown", "never", "thread", "buffer"
    )

    fun tokenize(source: String): List<LuauToken> {
        val tokens = ArrayList<LuauToken>(source.length / 4 + 8)
        var i = 0
        var line = 1
        var col = 1
        val n = source.length

        fun advance(): Char {
            val ch = source[i++]
            if (ch == '\n') {
                line++
                col = 1
            } else {
                col++
            }
            return ch
        }

        while (i < n) {
            val start = i
            val startLine = line
            val startCol = col
            val c = source[i]

            if (c.isWhitespace()) {
                while (i < n && source[i].isWhitespace()) advance()
                tokens.add(LuauToken(LuauTokenType.WHITESPACE, source.substring(start, i), start, i, startLine, startCol))
                continue
            }

            if (c == '-' && i + 1 < n && source[i + 1] == '-') {
                advance(); advance()
                if (i + 1 < n && source[i] == '[' && source[i + 1] == '[') {
                    advance(); advance()
                    while (i < n) {
                        if (source[i] == ']' && i + 1 < n && source[i + 1] == ']') {
                            advance(); advance()
                            break
                        }
                        advance()
                    }
                } else {
                    while (i < n && source[i] != '\n') advance()
                }
                tokens.add(LuauToken(LuauTokenType.COMMENT, source.substring(start, i), start, i, startLine, startCol))
                continue
            }

            if (c == '"' || c == '\'') {
                val quote = advance()
                while (i < n) {
                    val ch = advance()
                    if (ch == '\\' && i < n) {
                        advance()
                    } else if (ch == quote || ch == '\n') {
                        break
                    }
                }
                tokens.add(LuauToken(LuauTokenType.STRING, source.substring(start, i), start, i, startLine, startCol))
                continue
            }

            if (c == '[' && i + 1 < n && source[i + 1] == '[') {
                advance(); advance()
                while (i < n) {
                    if (source[i] == ']' && i + 1 < n && source[i + 1] == ']') {
                        advance(); advance()
                        break
                    }
                    advance()
                }
                tokens.add(LuauToken(LuauTokenType.STRING, source.substring(start, i), start, i, startLine, startCol))
                continue
            }

            if (c.isDigit() || (c == '.' && i + 1 < n && source[i + 1].isDigit())) {
                if (c == '0' && i + 1 < n && (source[i + 1] == 'x' || source[i + 1] == 'X')) {
                    advance(); advance()
                    while (i < n && (source[i].isDigit() || source[i] in 'a'..'f' || source[i] in 'A'..'F' || source[i] == '_')) {
                        advance()
                    }
                } else {
                    while (i < n && (source[i].isDigit() || source[i] == '_')) advance()
                    if (i < n && source[i] == '.' && (i + 1 >= n || source[i + 1] != '.')) {
                        advance()
                        while (i < n && (source[i].isDigit() || source[i] == '_')) advance()
                    }
                    if (i < n && (source[i] == 'e' || source[i] == 'E')) {
                        advance()
                        if (i < n && (source[i] == '+' || source[i] == '-')) advance()
                        while (i < n && source[i].isDigit()) advance()
                    }
                }
                tokens.add(LuauToken(LuauTokenType.NUMBER, source.substring(start, i), start, i, startLine, startCol))
                continue
            }

            if (c.isLetter() || c == '_') {
                while (i < n && (source[i].isLetterOrDigit() || source[i] == '_')) advance()
                val word = source.substring(start, i)
                val type = when {
                    word in KEYWORDS -> LuauTokenType.KEYWORD
                    word in BUILTINS -> LuauTokenType.BUILTIN
                    word in TYPE_NAMES -> LuauTokenType.TYPE_NAME
                    else -> LuauTokenType.IDENTIFIER
                }
                tokens.add(LuauToken(type, word, start, i, startLine, startCol))
                continue
            }

            val two = if (i + 1 < n) source.substring(i, i + 2) else ""
            val three = if (i + 2 < n) source.substring(i, i + 3) else ""
            if (three == "...") {
                advance(); advance(); advance()
                tokens.add(LuauToken(LuauTokenType.OPERATOR, "...", start, i, startLine, startCol))
                continue
            }
            if (two in setOf("==", "~=", "<=", ">=", "..", "::", "->", "+=", "-=", "*=", "/=", "%=", "//")) {
                advance(); advance()
                tokens.add(LuauToken(LuauTokenType.OPERATOR, two, start, i, startLine, startCol))
                continue
            }

            advance()
            val single = source.substring(start, i)
            val tokenType = if (c in "+-*/%^#<>=~:") LuauTokenType.OPERATOR else LuauTokenType.PUNCTUATION
            tokens.add(LuauToken(tokenType, single, start, i, startLine, startCol))
        }
        return tokens
    }
}
