package com.crabby.companion.luau

import com.crabby.companion.data.DiagnosticItem
import com.crabby.companion.data.DiagnosticSeverity

object LuauSyntaxChecker {

    private data class OpenBlock(val keyword: String, val line: Int, val col: Int)
    private data class OpenDelim(val char: Char, val line: Int, val col: Int)

    fun analyze(source: String): List<DiagnosticItem> {
        val diagnostics = mutableListOf<DiagnosticItem>()
        val rawTokens = LuauTokenizer.tokenize(source)
        val tokens = rawTokens.filter {
            it.type != LuauTokenType.WHITESPACE && it.type != LuauTokenType.COMMENT
        }

        for (tok in rawTokens) {
            if (tok.type == LuauTokenType.STRING) {
                val t = tok.text
                if (t.startsWith("[[")) {
                    if (!t.endsWith("]]") || t.length < 4) {
                        diagnostics.add(
                            DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Unterminated long string literal '[['.", "LUAU001")
                        )
                    }
                } else {
                    val q = t.first()
                    if (t.length < 2 || !t.endsWith(q) || t.endsWith("\n")) {
                        diagnostics.add(
                            DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Unterminated string literal.", "LUAU002")
                        )
                    }
                }
            }
            if (tok.type == LuauTokenType.COMMENT && tok.text.startsWith("--[[") && !tok.text.endsWith("]]")) {
                diagnostics.add(
                    DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Unterminated block comment '--[['.", "LUAU003")
                )
            }
        }

        val blockStack = ArrayDeque<OpenBlock>()
        val delimStack = ArrayDeque<OpenDelim>()
        val declaredLocals = mutableMapOf<String, Pair<Int, Int>>()
        val usedIdentifiers = mutableSetOf<String>()

        var idx = 0
        while (idx < tokens.size) {
            val tok = tokens[idx]
            val prev = if (idx > 0) tokens[idx - 1] else null
            val next = if (idx + 1 < tokens.size) tokens[idx + 1] else null

            if (tok.type == LuauTokenType.KEYWORD && tok.text == "local") {
                if (next != null && next.type == LuauTokenType.IDENTIFIER) {
                    if (!next.text.startsWith("_")) {
                        declaredLocals[next.text] = next.line to next.column
                    }
                } else if (next != null && next.text == "function") {
                    val fnName = tokens.getOrNull(idx + 2)
                    if (fnName != null && fnName.type == LuauTokenType.IDENTIFIER && !fnName.text.startsWith("_")) {
                        declaredLocals[fnName.text] = fnName.line to fnName.column
                    }
                }
            } else if (tok.type == LuauTokenType.IDENTIFIER) {
                val isDeclName = prev?.text == "local" || (prev?.text == "function" && tokens.getOrNull(idx - 2)?.text == "local")
                if (!isDeclName) {
                    usedIdentifiers.add(tok.text)
                }
            }

            if (tok.text in setOf("(", "[", "{")) {
                delimStack.addLast(OpenDelim(tok.text[0], tok.line, tok.column))
            } else if (tok.text in setOf(")", "]", "}")) {
                val expected = when (tok.text[0]) {
                    ')' -> '('
                    ']' -> '['
                    else -> '{'
                }
                if (delimStack.isEmpty()) {
                    diagnostics.add(
                        DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Unexpected closing '${tok.text}'.", "LUAU010")
                    )
                } else {
                    val top = delimStack.removeLast()
                    if (top.char != expected) {
                        diagnostics.add(
                            DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Mismatched delimiter: expected matching for '${top.char}' (line ${top.line}), found '${tok.text}'.", "LUAU011")
                        )
                    }
                }
            }

            if (tok.type == LuauTokenType.KEYWORD) {
                when (tok.text) {
                    "if" -> blockStack.addLast(OpenBlock("if", tok.line, tok.column))
                    "function" -> blockStack.addLast(OpenBlock("function", tok.line, tok.column))
                    "for", "while" -> blockStack.addLast(OpenBlock(tok.text, tok.line, tok.column))
                    "do" -> {
                        val top = blockStack.lastOrNull()
                        if (top == null || (top.keyword != "for" && top.keyword != "while")) {
                            blockStack.addLast(OpenBlock("do", tok.line, tok.column))
                        }
                    }
                    "repeat" -> blockStack.addLast(OpenBlock("repeat", tok.line, tok.column))
                    "until" -> {
                        if (blockStack.isEmpty() || blockStack.last().keyword != "repeat") {
                            diagnostics.add(
                                DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "'until' without matching 'repeat'.", "LUAU020")
                            )
                        } else {
                            blockStack.removeLast()
                        }
                    }
                    "elseif", "else" -> {
                        if (blockStack.isEmpty() || blockStack.last().keyword != "if") {
                            diagnostics.add(
                                DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "'${tok.text}' outside of an 'if' block.", "LUAU021")
                            )
                        }
                    }
                    "end" -> {
                        if (blockStack.isEmpty()) {
                            diagnostics.add(
                                DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Unexpected 'end' with no matching block.", "LUAU022")
                            )
                        } else {
                            val popped = blockStack.removeLast()
                            if (popped.keyword == "repeat") {
                                diagnostics.add(
                                    DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "'repeat' block (line ${popped.line}) must close with 'until', not 'end'.", "LUAU023")
                                )
                            }
                        }
                    }
                }
            }

            if (tok.type == LuauTokenType.OPERATOR && tok.text == "=" && prev?.type == LuauTokenType.IDENTIFIER) {
                val inIfHeader = blockStack.lastOrNull()?.keyword == "if" &&
                    tokens.subList(maxOf(0, idx - 6), idx).any { it.text == "if" || it.text == "elseif" } &&
                    tokens.subList(idx, minOf(tokens.size, idx + 6)).any { it.text == "then" }
                if (inIfHeader) {
                    diagnostics.add(
                        DiagnosticItem(tok.line, tok.column, DiagnosticSeverity.ERROR, "Assignment '=' inside condition; did you mean '=='?", "LUAU030")
                    )
                }
            }

            idx++
        }

        for (d in delimStack) {
            diagnostics.add(
                DiagnosticItem(d.line, d.col, DiagnosticSeverity.ERROR, "Unclosed '${d.char}'.", "LUAU012")
            )
        }

        for (b in blockStack) {
            val expectedClose = if (b.keyword == "repeat") "until" else "end"
            diagnostics.add(
                DiagnosticItem(b.line, b.col, DiagnosticSeverity.ERROR, "Unclosed '${b.keyword}' block — missing '$expectedClose'.", "LUAU024")
            )
        }

        if (diagnostics.none { it.severity == DiagnosticSeverity.ERROR }) {
            for ((name, pos) in declaredLocals) {
                if (name !in usedIdentifiers) {
                    diagnostics.add(
                        DiagnosticItem(pos.first, pos.second, DiagnosticSeverity.WARNING, "Local variable '$name' is declared but never referenced.", "LUAU101")
                    )
                }
            }
        }

        return diagnostics.sortedWith(compareBy({ it.severity.ordinal }, { it.line }, { it.column }))
    }
}
