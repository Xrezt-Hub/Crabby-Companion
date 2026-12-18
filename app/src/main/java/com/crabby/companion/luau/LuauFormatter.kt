package com.crabby.companion.luau

object LuauFormatter {

    private val dedentLeadingKeywords = listOf("end", "else", "elseif", "until")

    fun format(source: String, tabWidth: Int = 4): String {
        val indentUnit = " ".repeat(tabWidth.coerceIn(2, 8))
        val lines = source.replace("\r\n", "\n").split("\n")
        val out = ArrayList<String>(lines.size)
        var indentLevel = 0
        var consecutiveBlank = 0

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                consecutiveBlank++
                if (consecutiveBlank <= 1 && out.isNotEmpty()) {
                    out.add("")
                }
                continue
            }
            consecutiveBlank = 0

            val codeOnly = stripLineComment(trimmed)
            val firstWord = firstWordOf(codeOnly)

            val startsWithClosingBrace = trimmed.startsWith("}") || trimmed.startsWith(")")
            val shouldDedentBefore = firstWord in dedentLeadingKeywords || startsWithClosingBrace

            if (shouldDedentBefore && indentLevel > 0) {
                indentLevel--
            }

            out.add(indentUnit.repeat(indentLevel) + trimmed)

            val delta = computeIndentDelta(codeOnly, shouldDedentBefore)
            indentLevel = (indentLevel + delta).coerceAtLeast(0)
        }

        while (out.isNotEmpty() && out.last().isEmpty()) {
            out.removeAt(out.lastIndex)
        }
        return out.joinToString("\n")
    }

    fun computeNewlineIndent(textBeforeCursor: String, tabWidth: Int = 4): String {
        val lastNewline = textBeforeCursor.lastIndexOf('\n')
        val currentLine = if (lastNewline == -1) textBeforeCursor else textBeforeCursor.substring(lastNewline + 1)
        val leadingSpaces = currentLine.takeWhile { it == ' ' || it == '\t' }
        val code = stripLineComment(currentLine.trim())
        val shouldIncrease = code.endsWith("then") ||
            code.endsWith("do") ||
            code.endsWith("else") ||
            code.endsWith("repeat") ||
            code.endsWith("{") ||
            Regex("\\bfunction\\b.*\\)\\s*$").containsMatchIn(code)
        return if (shouldIncrease) {
            leadingSpaces + " ".repeat(tabWidth.coerceIn(2, 8))
        } else {
            leadingSpaces
        }
    }

    private fun stripLineComment(line: String): String {
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\\' && (inSingle || inDouble)) {
                i += 2
                continue
            }
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (!inSingle && !inDouble && c == '-' && i + 1 < line.length && line[i + 1] == '-') {
                return line.substring(0, i).trim()
            }
            i++
        }
        return line
    }

    private fun firstWordOf(line: String): String {
        val sb = StringBuilder()
        for (c in line) {
            if (c.isLetterOrDigit() || c == '_') sb.append(c) else break
        }
        return sb.toString()
    }

    private fun computeIndentDelta(code: String, alreadyDedented: Boolean): Int {
        if (code.isEmpty()) return 0
        val tokens = LuauTokenizer.tokenize(code).filter {
            it.type != LuauTokenType.WHITESPACE && it.type != LuauTokenType.COMMENT
        }
        var opens = 0
        var closes = 0
        for (t in tokens) {
            if (t.type == LuauTokenType.KEYWORD) {
                when (t.text) {
                    "function", "if", "for", "while", "repeat" -> opens++
                    "end", "until" -> closes++
                    "else", "elseif" -> {
                        if (alreadyDedented) opens++
                    }
                }
            } else if (t.text == "{") {
                opens++
            } else if (t.text == "}") {
                closes++
            }
        }
        val net = opens - closes
        return if (alreadyDedented && net < 0) net + 1 else net
    }
}
