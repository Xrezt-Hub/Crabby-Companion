package com.crabby.companion.luau

import com.crabby.companion.data.ConsoleEntry
import com.crabby.companion.data.ConsoleLevel
import com.crabby.companion.data.DebugSnapshot
import com.crabby.companion.data.DebugVariable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class LuauSandboxEngine(
    private val maxSteps: Int = 10_000
) {
    sealed class LuauVal {
        object Nil : LuauVal()
        data class Bool(val v: Boolean) : LuauVal()
        data class Num(val v: Double) : LuauVal()
        data class Str(val v: String) : LuauVal()
        class Table(val map: LinkedHashMap<Any, LuauVal> = LinkedHashMap()) : LuauVal() {
            var typeTag: String = "table"
            var displayOverride: (() -> String)? = null
            fun get(key: LuauVal): LuauVal = map[keyToJava(key)] ?: Nil
            fun set(key: LuauVal, value: LuauVal) {
                val k = keyToJava(key)
                if (value is Nil) map.remove(k) else map[k] = value
            }
            fun arrayLength(): Int {
                var i = 1
                while (map.containsKey(i.toDouble())) i++
                return i - 1
            }
            private fun keyToJava(k: LuauVal): Any = when (k) {
                is Num -> k.v
                is Str -> k.v
                is Bool -> k.v
                else -> k
            }
        }
        data class NativeFn(val name: String, val fn: (List<LuauVal>) -> LuauVal) : LuauVal()
        data class Closure(val params: List<String>, val body: List<Stmt>, val env: Env) : LuauVal()

        fun isTruthy(): Boolean = when (this) {
            is Nil -> false
            is Bool -> v
            else -> true
        }

        fun typeName(): String = when (this) {
            is Nil -> "nil"
            is Bool -> "boolean"
            is Num -> "number"
            is Str -> "string"
            is Table -> typeTag
            is NativeFn, is Closure -> "function"
        }

        fun render(): String = when (this) {
            is Nil -> "nil"
            is Bool -> v.toString()
            is Num -> if (v == floor(v) && !v.isInfinite() && abs(v) < 1e15) v.toLong().toString() else v.toString()
            is Str -> v
            is Table -> displayOverride?.invoke() ?: "table(${map.size})"
            is NativeFn -> "function: $name"
            is Closure -> "function(${params.joinToString(", ")})"
        }
    }

    class Env(val parent: Env? = null) {
        val values = LinkedHashMap<String, LuauVal>()
        fun define(name: String, v: LuauVal) { values[name] = v }
        fun get(name: String): LuauVal = values[name] ?: parent?.get(name) ?: LuauVal.Nil
        fun assign(name: String, v: LuauVal) {
            if (values.containsKey(name)) {
                values[name] = v
            } else if (parent != null) {
                parent.assign(name, v)
            } else {
                values[name] = v
            }
        }
    }

    sealed class Stmt(val line: Int) {
        class LocalDecl(line: Int, val names: List<String>, val exprs: List<Expr>) : Stmt(line)
        class Assign(line: Int, val target: Expr, val value: Expr) : Stmt(line)
        class ExprStmt(line: Int, val expr: Expr) : Stmt(line)
        class IfStmt(line: Int, val branches: List<Pair<Expr, List<Stmt>>>, val elseBody: List<Stmt>) : Stmt(line)
        class WhileStmt(line: Int, val cond: Expr, val body: List<Stmt>) : Stmt(line)
        class RepeatStmt(line: Int, val body: List<Stmt>, val cond: Expr) : Stmt(line)
        class NumericFor(line: Int, val varName: String, val start: Expr, val end: Expr, val step: Expr?, val body: List<Stmt>) : Stmt(line)
        class GenericFor(line: Int, val varNames: List<String>, val iterExpr: Expr, val body: List<Stmt>) : Stmt(line)
        class FuncDecl(line: Int, val isLocal: Boolean, val namePath: List<String>, val params: List<String>, val body: List<Stmt>) : Stmt(line)
        class ReturnStmt(line: Int, val values: List<Expr>) : Stmt(line)
        class BreakStmt(line: Int) : Stmt(line)
    }

    sealed class Expr(val line: Int) {
        class Literal(line: Int, val value: LuauVal) : Expr(line)
        class Var(line: Int, val name: String) : Expr(line)
        class TableLit(line: Int, val entries: List<Pair<Expr?, Expr>>) : Expr(line)
        class FuncExpr(line: Int, val params: List<String>, val body: List<Stmt>) : Expr(line)
        class Unary(line: Int, val op: String, val operand: Expr) : Expr(line)
        class Binary(line: Int, val op: String, val left: Expr, val right: Expr) : Expr(line)
        class Index(line: Int, val target: Expr, val key: Expr) : Expr(line)
        class Call(line: Int, val callee: Expr, val args: List<Expr>, val selfTarget: Expr? = null) : Expr(line)
    }

    private class ReturnSignal(val value: LuauVal) : RuntimeException()
    private class BreakSignal : RuntimeException()
    private class ScriptRuntimeError(val line: Int, message: String) : RuntimeException(message)

    data class ExecutionResult(
        val logs: List<ConsoleEntry>,
        val durationMs: Long,
        val succeeded: Boolean,
        val debugSnapshot: DebugSnapshot
    )

    fun execute(
        source: String,
        breakpoints: Set<Int> = emptySet(),
        stopAtFirstBreakpoint: Boolean = false
    ): ExecutionResult {
        val started = System.currentTimeMillis()
        val logs = mutableListOf<ConsoleEntry>()
        val trace = mutableListOf<String>()
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        fun now() = timeFmt.format(Date())

        val globalEnv = createGlobalEnv(logs, ::now)
        var currentLine = 1
        var pausedAtBp = false
        var steps = 0

        fun collectVariables(env: Env): List<DebugVariable> {
            val out = mutableListOf<DebugVariable>()
            val builtins = setOf(
                "print", "warn", "error", "assert", "type", "typeof", "tostring", "tonumber",
                "pairs", "ipairs", "math", "string", "table", "task", "os", "tick",
                "game", "workspace", "Instance", "Vector3", "Color3", "UDim2", "CFrame"
            )
            env.values.forEach { (k, v) ->
                if (k !in builtins) {
                    out.add(DebugVariable(k, v.render(), v.typeName(), if (env.parent == null) "Global/Root" else "Local"))
                }
            }
            return out
        }

        val succeeded = try {
            val tokens = LuauTokenizer.tokenize(source).filter {
                it.type != LuauTokenType.WHITESPACE && it.type != LuauTokenType.COMMENT
            }
            val parser = Parser(tokens)
            val statements = parser.parseBlock(emptySet())

            fun evalExpr(e: Expr, env: Env): LuauVal {
                if (++steps > maxSteps) throw ScriptRuntimeError(e.line, "Execution step limit ($maxSteps) exceeded (possible infinite loop).")
                return when (e) {
                    is Expr.Literal -> e.value
                    is Expr.Var -> env.get(e.name)
                    is Expr.FuncExpr -> LuauVal.Closure(e.params, e.body, env)
                    is Expr.TableLit -> {
                        val tbl = LuauVal.Table()
                        var arrIdx = 1.0
                        for ((kExpr, vExpr) in e.entries) {
                            val v = evalExpr(vExpr, env)
                            if (kExpr == null) {
                                tbl.set(LuauVal.Num(arrIdx), v)
                                arrIdx += 1.0
                            } else {
                                tbl.set(evalExpr(kExpr, env), v)
                            }
                        }
                        tbl
                    }
                    is Expr.Unary -> {
                        val v = evalExpr(e.operand, env)
                        when (e.op) {
                            "-" -> LuauVal.Num(-(v as? LuauVal.Num ?: throw ScriptRuntimeError(e.line, "Attempt to negate ${v.typeName()}")).v)
                            "not" -> LuauVal.Bool(!v.isTruthy())
                            "#" -> when (v) {
                                is LuauVal.Str -> LuauVal.Num(v.v.length.toDouble())
                                is LuauVal.Table -> LuauVal.Num(v.arrayLength().toDouble())
                                else -> throw ScriptRuntimeError(e.line, "Attempt to get length of ${v.typeName()}")
                            }
                            else -> LuauVal.Nil
                        }
                    }
                    is Expr.Binary -> {
                        if (e.op == "and") {
                            val l = evalExpr(e.left, env)
                            return if (!l.isTruthy()) l else evalExpr(e.right, env)
                        }
                        if (e.op == "or") {
                            val l = evalExpr(e.left, env)
                            return if (l.isTruthy()) l else evalExpr(e.right, env)
                        }
                        val l = evalExpr(e.left, env)
                        val r = evalExpr(e.right, env)
                        when (e.op) {
                            "+" -> LuauVal.Num(num(l, e.line) + num(r, e.line))
                            "-" -> LuauVal.Num(num(l, e.line) - num(r, e.line))
                            "*" -> LuauVal.Num(num(l, e.line) * num(r, e.line))
                            "/" -> LuauVal.Num(num(l, e.line) / num(r, e.line))
                            "//" -> LuauVal.Num(floor(num(l, e.line) / num(r, e.line)))
                            "%" -> LuauVal.Num(num(l, e.line) % num(r, e.line))
                            "^" -> LuauVal.Num(num(l, e.line).pow(num(r, e.line)))
                            ".." -> LuauVal.Str(l.render() + r.render())
                            "==" -> LuauVal.Bool(luauEquals(l, r))
                            "~=" -> LuauVal.Bool(!luauEquals(l, r))
                            "<" -> LuauVal.Bool(num(l, e.line) < num(r, e.line))
                            "<=" -> LuauVal.Bool(num(l, e.line) <= num(r, e.line))
                            ">" -> LuauVal.Bool(num(l, e.line) > num(r, e.line))
                            ">=" -> LuauVal.Bool(num(l, e.line) >= num(r, e.line))
                            else -> LuauVal.Nil
                        }
                    }
                    is Expr.Index -> {
                        val t = evalExpr(e.target, env)
                        val k = evalExpr(e.key, env)
                        when (t) {
                            is LuauVal.Table -> t.get(k)
                            else -> throw ScriptRuntimeError(e.line, "Attempt to index ${t.typeName()} with '${k.render()}'")
                        }
                    }
                    is Expr.Call -> {
                        val fn = evalExpr(e.callee, env)
                        val evaluatedArgs = mutableListOf<LuauVal>()
                        if (e.selfTarget != null) {
                            evaluatedArgs.add(evalExpr(e.selfTarget, env))
                        }
                        e.args.forEach { evaluatedArgs.add(evalExpr(it, env)) }
                        invokeCallable(fn, evaluatedArgs, e.line, ::execBlock)
                    }
                }
            }

            fun execBlock(stmts: List<Stmt>, env: Env) {
                for (s in stmts) {
                    if (++steps > maxSteps) throw ScriptRuntimeError(s.line, "Execution step limit ($maxSteps) exceeded.")
                    currentLine = s.line
                    if (trace.size < 80) trace.add("Line ${s.line}: ${s.javaClass.simpleName}")
                    if (stopAtFirstBreakpoint && s.line in breakpoints) {
                        pausedAtBp = true
                        return
                    }
                    when (s) {
                        is Stmt.LocalDecl -> {
                            val vals = s.exprs.map { evalExpr(it, env) }
                            s.names.forEachIndexed { idx, name ->
                                env.define(name, vals.getOrElse(idx) { LuauVal.Nil })
                            }
                        }
                        is Stmt.Assign -> {
                            val v = evalExpr(s.value, env)
                            when (val tgt = s.target) {
                                is Expr.Var -> env.assign(tgt.name, v)
                                is Expr.Index -> {
                                    val tbl = evalExpr(tgt.target, env) as? LuauVal.Table
                                        ?: throw ScriptRuntimeError(s.line, "Attempt to assign field on non-table.")
                                    tbl.set(evalExpr(tgt.key, env), v)
                                }
                                else -> throw ScriptRuntimeError(s.line, "Invalid assignment target.")
                            }
                        }
                        is Stmt.ExprStmt -> evalExpr(s.expr, env)
                        is Stmt.IfStmt -> {
                            var matched = false
                            for ((cond, body) in s.branches) {
                                if (evalExpr(cond, env).isTruthy()) {
                                    execBlock(body, Env(env))
                                    matched = true
                                    break
                                }
                            }
                            if (!matched && s.elseBody.isNotEmpty()) {
                                execBlock(s.elseBody, Env(env))
                            }
                        }
                        is Stmt.WhileStmt -> {
                            try {
                                while (evalExpr(s.cond, env).isTruthy()) {
                                    execBlock(s.body, Env(env))
                                    if (pausedAtBp) return
                                }
                            } catch (_: BreakSignal) {}
                        }
                        is Stmt.RepeatStmt -> {
                            try {
                                do {
                                    val loopEnv = Env(env)
                                    execBlock(s.body, loopEnv)
                                    if (pausedAtBp) return
                                } while (!evalExpr(s.cond, loopEnv).isTruthy())
                            } catch (_: BreakSignal) {}
                        }
                        is Stmt.NumericFor -> {
                            val startV = num(evalExpr(s.start, env), s.line)
                            val endV = num(evalExpr(s.end, env), s.line)
                            val stepV = s.step?.let { num(evalExpr(it, env), s.line) } ?: 1.0
                            if (stepV == 0.0) throw ScriptRuntimeError(s.line, "'for' step cannot be 0.")
                            var cur = startV
                            try {
                                while (if (stepV > 0) cur <= endV else cur >= endV) {
                                    val loopEnv = Env(env)
                                    loopEnv.define(s.varName, LuauVal.Num(cur))
                                    execBlock(s.body, loopEnv)
                                    if (pausedAtBp) return
                                    cur += stepV
                                }
                            } catch (_: BreakSignal) {}
                        }
                        is Stmt.GenericFor -> {
                            val iterResult = evalExpr(s.iterExpr, env)
                            val entries: List<Pair<LuauVal, LuauVal>> = when (iterResult) {
                                is LuauVal.Table -> iterResult.map.entries.map { (k, v) ->
                                    val lk = when (k) {
                                        is Double -> LuauVal.Num(k)
                                        is String -> LuauVal.Str(k)
                                        is Boolean -> LuauVal.Bool(k)
                                        else -> LuauVal.Str(k.toString())
                                    }
                                    lk to v
                                }
                                else -> emptyList()
                            }
                            try {
                                for ((k, v) in entries) {
                                    val loopEnv = Env(env)
                                    if (s.varNames.isNotEmpty()) loopEnv.define(s.varNames[0], k)
                                    if (s.varNames.size >= 2) loopEnv.define(s.varNames[1], v)
                                    execBlock(s.body, loopEnv)
                                    if (pausedAtBp) return
                                }
                            } catch (_: BreakSignal) {}
                        }
                        is Stmt.FuncDecl -> {
                            val closure = LuauVal.Closure(s.params, s.body, env)
                            if (s.isLocal) {
                                env.define(s.namePath.first(), closure)
                            } else if (s.namePath.size == 1) {
                                env.assign(s.namePath.first(), closure)
                            } else {
                                var cur: LuauVal = env.get(s.namePath.first())
                                for (i in 1 until s.namePath.lastIndex) {
                                    cur = (cur as? LuauVal.Table)?.get(LuauVal.Str(s.namePath[i])) ?: LuauVal.Nil
                                }
                                (cur as? LuauVal.Table)?.set(LuauVal.Str(s.namePath.last()), closure)
                            }
                        }
                        is Stmt.ReturnStmt -> {
                            val ret = s.values.firstOrNull()?.let { evalExpr(it, env) } ?: LuauVal.Nil
                            throw ReturnSignal(ret)
                        }
                        is Stmt.BreakStmt -> throw BreakSignal()
                    }
                    if (pausedAtBp) return
                }
            }

            try {
                execBlock(statements, globalEnv)
            } catch (_: ReturnSignal) {}
            true
        } catch (e: ScriptRuntimeError) {
            logs.add(ConsoleEntry(level = ConsoleLevel.ERROR, message = "Line ${e.line}: ${e.message}", timestamp = now(), line = e.line))
            false
        } catch (e: Exception) {
            logs.add(ConsoleEntry(level = ConsoleLevel.ERROR, message = e.message ?: "Runtime error", timestamp = now(), line = currentLine))
            false
        }

        val duration = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        if (succeeded && !pausedAtBp) {
            logs.add(ConsoleEntry(level = ConsoleLevel.SYSTEM, message = "Finished in ${duration}ms ($steps ops)", timestamp = now()))
        } else if (pausedAtBp) {
            logs.add(ConsoleEntry(level = ConsoleLevel.SYSTEM, message = "Paused at breakpoint on line $currentLine", timestamp = now(), line = currentLine))
        }

        return ExecutionResult(
            logs = logs,
            durationMs = duration,
            succeeded = succeeded,
            debugSnapshot = DebugSnapshot(
                currentLine = currentLine,
                variables = collectVariables(globalEnv),
                trace = trace,
                isPausedAtBreakpoint = pausedAtBp,
                isFinished = !pausedAtBp
            )
        )
    }

    private fun invokeCallable(
        fn: LuauVal,
        args: List<LuauVal>,
        line: Int,
        execBlock: (List<Stmt>, Env) -> Unit
    ): LuauVal {
        return when (fn) {
            is LuauVal.NativeFn -> fn.fn(args)
            is LuauVal.Closure -> {
                val fnEnv = Env(fn.env)
                fn.params.forEachIndexed { i, p ->
                    fnEnv.define(p, args.getOrElse(i) { LuauVal.Nil })
                }
                try {
                    execBlock(fn.body, fnEnv)
                    LuauVal.Nil
                } catch (ret: ReturnSignal) {
                    ret.value
                }
            }
            else -> throw ScriptRuntimeError(line, "Attempt to call a ${fn.typeName()} value.")
        }
    }

    private fun num(v: LuauVal, line: Int): Double =
        (v as? LuauVal.Num)?.v ?: throw ScriptRuntimeError(line, "Expected number, got ${v.typeName()}.")

    private fun luauEquals(a: LuauVal, b: LuauVal): Boolean = when {
        a is LuauVal.Nil && b is LuauVal.Nil -> true
        a is LuauVal.Bool && b is LuauVal.Bool -> a.v == b.v
        a is LuauVal.Num && b is LuauVal.Num -> a.v == b.v
        a is LuauVal.Str && b is LuauVal.Str -> a.v == b.v
        else -> a === b
    }

    private fun createGlobalEnv(logs: MutableList<ConsoleEntry>, now: () -> String): Env {
        val env = Env()

        env.define("print", LuauVal.NativeFn("print") { args ->
            logs.add(ConsoleEntry(level = ConsoleLevel.PRINT, message = args.joinToString(" ") { it.render() }, timestamp = now()))
            LuauVal.Nil
        })
        env.define("warn", LuauVal.NativeFn("warn") { args ->
            logs.add(ConsoleEntry(level = ConsoleLevel.WARN, message = args.joinToString(" ") { it.render() }, timestamp = now()))
            LuauVal.Nil
        })
        env.define("error", LuauVal.NativeFn("error") { args ->
            throw ScriptRuntimeError(0, args.firstOrNull()?.render() ?: "Script error")
        })
        env.define("assert", LuauVal.NativeFn("assert") { args ->
            val cond = args.firstOrNull() ?: LuauVal.Nil
            if (!cond.isTruthy()) throw ScriptRuntimeError(0, args.getOrNull(1)?.render() ?: "Assertion failed!")
            cond
        })
        env.define("type", LuauVal.NativeFn("type") { args ->
            LuauVal.Str((args.firstOrNull() ?: LuauVal.Nil).typeName())
        })
        env.define("typeof", LuauVal.NativeFn("typeof") { args ->
            LuauVal.Str((args.firstOrNull() ?: LuauVal.Nil).typeName())
        })
        env.define("tostring", LuauVal.NativeFn("tostring") { args ->
            LuauVal.Str((args.firstOrNull() ?: LuauVal.Nil).render())
        })
        env.define("tonumber", LuauVal.NativeFn("tonumber") { args ->
            val raw = args.firstOrNull()?.render()?.toDoubleOrNull()
            if (raw != null) LuauVal.Num(raw) else LuauVal.Nil
        })
        env.define("pairs", LuauVal.NativeFn("pairs") { args -> args.firstOrNull() ?: LuauVal.Table() })
        env.define("ipairs", LuauVal.NativeFn("ipairs") { args -> args.firstOrNull() ?: LuauVal.Table() })
        env.define("tick", LuauVal.NativeFn("tick") { LuauVal.Num(System.currentTimeMillis() / 1000.0) })

        val mathTbl = LuauVal.Table().apply {
            set(LuauVal.Str("pi"), LuauVal.Num(PI))
            set(LuauVal.Str("huge"), LuauVal.Num(Double.POSITIVE_INFINITY))
            set(LuauVal.Str("abs"), LuauVal.NativeFn("math.abs") { a -> LuauVal.Num(abs((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("floor"), LuauVal.NativeFn("math.floor") { a -> LuauVal.Num(floor((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("ceil"), LuauVal.NativeFn("math.ceil") { a -> LuauVal.Num(ceil((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("sqrt"), LuauVal.NativeFn("math.sqrt") { a -> LuauVal.Num(sqrt((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("sin"), LuauVal.NativeFn("math.sin") { a -> LuauVal.Num(sin((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("cos"), LuauVal.NativeFn("math.cos") { a -> LuauVal.Num(cos((a.firstOrNull() as? LuauVal.Num)?.v ?: 0.0)) })
            set(LuauVal.Str("min"), LuauVal.NativeFn("math.min") { a -> LuauVal.Num(a.mapNotNull { (it as? LuauVal.Num)?.v }.minOrNull() ?: 0.0) })
            set(LuauVal.Str("max"), LuauVal.NativeFn("math.max") { a -> LuauVal.Num(a.mapNotNull { (it as? LuauVal.Num)?.v }.maxOrNull() ?: 0.0) })
            set(LuauVal.Str("clamp"), LuauVal.NativeFn("math.clamp") { a ->
                val x = (a.getOrNull(0) as? LuauVal.Num)?.v ?: 0.0
                val lo = (a.getOrNull(1) as? LuauVal.Num)?.v ?: 0.0
                val hi = (a.getOrNull(2) as? LuauVal.Num)?.v ?: 1.0
                LuauVal.Num(x.coerceIn(lo, hi))
            })
            set(LuauVal.Str("random"), LuauVal.NativeFn("math.random") { a ->
                when (a.size) {
                    0 -> LuauVal.Num(Math.random())
                    1 -> {
                        val hi = ((a[0] as? LuauVal.Num)?.v ?: 1.0).toInt().coerceAtLeast(1)
                        LuauVal.Num((1..hi).random().toDouble())
                    }
                    else -> {
                        val lo = ((a[0] as? LuauVal.Num)?.v ?: 1.0).toInt()
                        val hi = ((a[1] as? LuauVal.Num)?.v ?: lo.toDouble()).toInt().coerceAtLeast(lo)
                        LuauVal.Num((lo..hi).random().toDouble())
                    }
                }
            })
        }
        env.define("math", mathTbl)

        val stringTbl = LuauVal.Table().apply {
            set(LuauVal.Str("len"), LuauVal.NativeFn("string.len") { a -> LuauVal.Num((a.firstOrNull()?.render()?.length ?: 0).toDouble()) })
            set(LuauVal.Str("upper"), LuauVal.NativeFn("string.upper") { a -> LuauVal.Str(a.firstOrNull()?.render()?.uppercase() ?: "") })
            set(LuauVal.Str("lower"), LuauVal.NativeFn("string.lower") { a -> LuauVal.Str(a.firstOrNull()?.render()?.lowercase() ?: "") })
            set(LuauVal.Str("sub"), LuauVal.NativeFn("string.sub") { a ->
                val s = a.getOrNull(0)?.render() ?: ""
                val i = (((a.getOrNull(1) as? LuauVal.Num)?.v?.toInt() ?: 1) - 1).coerceIn(0, s.length)
                val j = ((a.getOrNull(2) as? LuauVal.Num)?.v?.toInt() ?: s.length).coerceIn(i, s.length)
                LuauVal.Str(s.substring(i, j))
            })
        }
        env.define("string", stringTbl)

        val tableTbl = LuauVal.Table().apply {
            set(LuauVal.Str("insert"), LuauVal.NativeFn("table.insert") { a ->
                val tbl = a.getOrNull(0) as? LuauVal.Table
                if (tbl != null && a.size >= 2) {
                    tbl.set(LuauVal.Num((tbl.arrayLength() + 1).toDouble()), a[1])
                }
                LuauVal.Nil
            })
            set(LuauVal.Str("concat"), LuauVal.NativeFn("table.concat") { a ->
                val tbl = a.getOrNull(0) as? LuauVal.Table ?: return@NativeFn LuauVal.Str("")
                val sep = a.getOrNull(1)?.render() ?: ""
                val parts = (1..tbl.arrayLength()).map { tbl.get(LuauVal.Num(it.toDouble())).render() }
                LuauVal.Str(parts.joinToString(sep))
            })
        }
        env.define("table", tableTbl)

        env.define("task", LuauVal.Table().apply {
            set(LuauVal.Str("wait"), LuauVal.NativeFn("task.wait") { a -> a.firstOrNull() ?: LuauVal.Num(0.016) })
        })
        env.define("os", LuauVal.Table().apply {
            set(LuauVal.Str("clock"), LuauVal.NativeFn("os.clock") { LuauVal.Num(System.nanoTime() / 1e9) })
        })

        env.define("Instance", LuauVal.Table().apply {
            set(LuauVal.Str("new"), LuauVal.NativeFn("Instance.new") { a ->
                val className = a.firstOrNull()?.render() ?: "Instance"
                LuauVal.Table().apply {
                    typeTag = "Instance"
                    set(LuauVal.Str("ClassName"), LuauVal.Str(className))
                    set(LuauVal.Str("Name"), LuauVal.Str(className))
                    displayOverride = { "${get(LuauVal.Str("Name")).render()} ($className)" }
                }
            })
        })

        env.define("Vector3", LuauVal.Table().apply {
            set(LuauVal.Str("new"), LuauVal.NativeFn("Vector3.new") { a ->
                val x = (a.getOrNull(0) as? LuauVal.Num)?.v ?: 0.0
                val y = (a.getOrNull(1) as? LuauVal.Num)?.v ?: 0.0
                val z = (a.getOrNull(2) as? LuauVal.Num)?.v ?: 0.0
                LuauVal.Table().apply {
                    typeTag = "Vector3"
                    set(LuauVal.Str("X"), LuauVal.Num(x))
                    set(LuauVal.Str("Y"), LuauVal.Num(y))
                    set(LuauVal.Str("Z"), LuauVal.Num(z))
                    set(LuauVal.Str("Magnitude"), LuauVal.Num(sqrt(x * x + y * y + z * z)))
                    displayOverride = { "Vector3(${LuauVal.Num(x).render()}, ${LuauVal.Num(y).render()}, ${LuauVal.Num(z).render()})" }
                }
            })
        })

        env.define("Color3", LuauVal.Table().apply {
            set(LuauVal.Str("fromRGB"), LuauVal.NativeFn("Color3.fromRGB") { a ->
                val r = ((a.getOrNull(0) as? LuauVal.Num)?.v ?: 255.0).toInt().coerceIn(0, 255)
                val g = ((a.getOrNull(1) as? LuauVal.Num)?.v ?: 255.0).toInt().coerceIn(0, 255)
                val b = ((a.getOrNull(2) as? LuauVal.Num)?.v ?: 255.0).toInt().coerceIn(0, 255)
                LuauVal.Table().apply {
                    typeTag = "Color3"
                    set(LuauVal.Str("R"), LuauVal.Num(r / 255.0))
                    set(LuauVal.Str("G"), LuauVal.Num(g / 255.0))
                    set(LuauVal.Str("B"), LuauVal.Num(b / 255.0))
                    displayOverride = { "Color3.fromRGB($r, $g, $b)" }
                }
            })
        })

        env.define("UDim2", LuauVal.Table().apply {
            set(LuauVal.Str("new"), LuauVal.NativeFn("UDim2.new") { a ->
                val xs = (a.getOrNull(0) as? LuauVal.Num)?.v ?: 0.0
                val xo = (a.getOrNull(1) as? LuauVal.Num)?.v ?: 0.0
                val ys = (a.getOrNull(2) as? LuauVal.Num)?.v ?: 0.0
                val yo = (a.getOrNull(3) as? LuauVal.Num)?.v ?: 0.0
                LuauVal.Table().apply {
                    typeTag = "UDim2"
                    displayOverride = { "UDim2(${LuauVal.Num(xs).render()}, ${LuauVal.Num(xo).render()}, ${LuauVal.Num(ys).render()}, ${LuauVal.Num(yo).render()})" }
                }
            })
        })

        env.define("game", LuauVal.Table().apply {
            typeTag = "DataModel"
            set(LuauVal.Str("GetService"), LuauVal.NativeFn("game:GetService") { a ->
                val serviceName = a.getOrNull(1)?.render() ?: a.firstOrNull()?.render() ?: "Service"
                LuauVal.Table().apply {
                    typeTag = "Service"
                    set(LuauVal.Str("Name"), LuauVal.Str(serviceName))
                    displayOverride = { "Service<$serviceName>" }
                }
            })
            displayOverride = { "DataModel (Local Sandbox)" }
        })
        env.define("workspace", LuauVal.Table().apply {
            typeTag = "Workspace"
            set(LuauVal.Str("Name"), LuauVal.Str("Workspace"))
            displayOverride = { "Workspace (Local Sandbox)" }
        })

        return env
    }

    private class Parser(private val tokens: List<LuauToken>) {
        private var pos = 0

        private fun peek(offset: Int = 0): LuauToken? = tokens.getOrNull(pos + offset)
        private fun match(text: String): Boolean {
            if (peek()?.text == text) { pos++; return true }
            return false
        }
        private fun expect(text: String): LuauToken {
            val t = peek() ?: throw ScriptRuntimeError(tokens.lastOrNull()?.line ?: 1, "Expected '$text' at end of script.")
            if (t.text != text) throw ScriptRuntimeError(t.line, "Expected '$text', found '${t.text}'.")
            pos++
            return t
        }

        fun parseBlock(stopWords: Set<String>): List<Stmt> {
            val stmts = mutableListOf<Stmt>()
            while (pos < tokens.size) {
                val t = peek() ?: break
                if (t.text in stopWords) break
                if (t.text == ";") { pos++; continue }
                stmts.add(parseStatement())
            }
            return stmts
        }

        private fun parseStatement(): Stmt {
            val t = peek() ?: throw ScriptRuntimeError(1, "Unexpected end of file.")
            return when (t.text) {
                "local" -> parseLocal()
                "if" -> parseIf()
                "while" -> parseWhile()
                "repeat" -> parseRepeat()
                "for" -> parseFor()
                "function" -> parseFuncDecl(isLocal = false)
                "return" -> {
                    pos++
                    val vals = mutableListOf<Expr>()
                    val next = peek()
                    if (next != null && next.text !in setOf("end", "else", "elseif", "until", ";")) {
                        vals.add(parseExpr())
                        while (match(",")) vals.add(parseExpr())
                    }
                    Stmt.ReturnStmt(t.line, vals)
                }
                "break" -> { pos++; Stmt.BreakStmt(t.line) }
                else -> {
                    val expr = parsePrefixExpr()
                    if (match("=")) {
                        Stmt.Assign(t.line, expr, parseExpr())
                    } else if (peek()?.text in setOf("+=", "-=", "*=", "/=")) {
                        val op = peek()!!.text.first().toString()
                        pos++
                        Stmt.Assign(t.line, expr, Expr.Binary(t.line, op, expr, parseExpr()))
                    } else {
                        Stmt.ExprStmt(t.line, expr)
                    }
                }
            }
        }

        private fun parseLocal(): Stmt {
            val line = expect("local").line
            if (peek()?.text == "function") return parseFuncDecl(isLocal = true)
            val names = mutableListOf<String>()
            names.add(parseIdentName())
            skipOptionalTypeAnnotation()
            while (match(",")) {
                names.add(parseIdentName())
                skipOptionalTypeAnnotation()
            }
            val exprs = mutableListOf<Expr>()
            if (match("=")) {
                exprs.add(parseExpr())
                while (match(",")) exprs.add(parseExpr())
            }
            return Stmt.LocalDecl(line, names, exprs)
        }

        private fun parseFuncDecl(isLocal: Boolean): Stmt {
            val line = expect("function").line
            val path = mutableListOf(parseIdentName())
            while (match(".") || match(":")) {
                path.add(parseIdentName())
            }
            val params = parseParamList()
            skipOptionalTypeAnnotation()
            val body = parseBlock(setOf("end"))
            expect("end")
            return Stmt.FuncDecl(line, isLocal, path, params, body)
        }

        private fun parseParamList(): List<String> {
            expect("(")
            val params = mutableListOf<String>()
            if (peek()?.text != ")") {
                if (match("...")) {
                    params.add("...")
                } else {
                    params.add(parseIdentName())
                    skipOptionalTypeAnnotation()
                    while (match(",")) {
                        if (match("...")) { params.add("..."); break }
                        params.add(parseIdentName())
                        skipOptionalTypeAnnotation()
                    }
                }
            }
            expect(")")
            return params
        }

        private fun skipOptionalTypeAnnotation() {
            if (peek()?.text == ":") {
                pos++
                if (pos < tokens.size) pos++
                if (peek()?.text == "?") pos++
            }
        }

        private fun parseIf(): Stmt {
            val line = expect("if").line
            val branches = mutableListOf<Pair<Expr, List<Stmt>>>()
            val cond = parseExpr()
            expect("then")
            branches.add(cond to parseBlock(setOf("elseif", "else", "end")))
            while (match("elseif")) {
                val c = parseExpr()
                expect("then")
                branches.add(c to parseBlock(setOf("elseif", "else", "end")))
            }
            val elseBody = if (match("else")) parseBlock(setOf("end")) else emptyList()
            expect("end")
            return Stmt.IfStmt(line, branches, elseBody)
        }

        private fun parseWhile(): Stmt {
            val line = expect("while").line
            val cond = parseExpr()
            expect("do")
            val body = parseBlock(setOf("end"))
            expect("end")
            return Stmt.WhileStmt(line, cond, body)
        }

        private fun parseRepeat(): Stmt {
            val line = expect("repeat").line
            val body = parseBlock(setOf("until"))
            expect("until")
            val cond = parseExpr()
            return Stmt.RepeatStmt(line, body, cond)
        }

        private fun parseFor(): Stmt {
            val line = expect("for").line
            val first = parseIdentName()
            return if (match("=")) {
                val start = parseExpr()
                expect(",")
                val end = parseExpr()
                val step = if (match(",")) parseExpr() else null
                expect("do")
                val body = parseBlock(setOf("end"))
                expect("end")
                Stmt.NumericFor(line, first, start, end, step, body)
            } else {
                val vars = mutableListOf(first)
                while (match(",")) vars.add(parseIdentName())
                expect("in")
                val iterExpr = parseExpr()
                expect("do")
                val body = parseBlock(setOf("end"))
                expect("end")
                Stmt.GenericFor(line, vars, iterExpr, body)
            }
        }

        private fun parseIdentName(): String {
            val t = peek() ?: throw ScriptRuntimeError(1, "Expected identifier.")
            pos++
            return t.text
        }

        private fun parseExpr(): Expr = parseOr()

        private fun parseOr(): Expr {
            var left = parseAnd()
            while (match("or")) left = Expr.Binary(left.line, "or", left, parseAnd())
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseComparison()
            while (match("and")) left = Expr.Binary(left.line, "and", left, parseComparison())
            return left
        }

        private fun parseComparison(): Expr {
            var left = parseConcat()
            while (peek()?.text in setOf("==", "~=", "<", "<=", ">", ">=")) {
                val op = peek()!!.text; pos++
                left = Expr.Binary(left.line, op, left, parseConcat())
            }
            return left
        }

        private fun parseConcat(): Expr {
            var left = parseAddSub()
            while (match("..")) left = Expr.Binary(left.line, "..", left, parseAddSub())
            return left
        }

        private fun parseAddSub(): Expr {
            var left = parseMulDiv()
            while (peek()?.text in setOf("+", "-")) {
                val op = peek()!!.text; pos++
                left = Expr.Binary(left.line, op, left, parseMulDiv())
            }
            return left
        }

        private fun parseMulDiv(): Expr {
            var left = parseUnary()
            while (peek()?.text in setOf("*", "/", "//", "%")) {
                val op = peek()!!.text; pos++
                left = Expr.Binary(left.line, op, left, parseUnary())
            }
            return left
        }

        private fun parseUnary(): Expr {
            val t = peek()
            if (t != null && t.text in setOf("-", "not", "#")) {
                pos++
                return Expr.Unary(t.line, t.text, parseUnary())
            }
            return parsePower()
        }

        private fun parsePower(): Expr {
            var left = parsePrefixExpr()
            if (match("^")) left = Expr.Binary(left.line, "^", left, parseUnary())
            return left
        }

        private fun parsePrefixExpr(): Expr {
            var expr = parsePrimary()
            while (pos < tokens.size) {
                val t = peek() ?: break
                when (t.text) {
                    "." -> {
                        pos++
                        val field = parseIdentName()
                        expr = Expr.Index(t.line, expr, Expr.Literal(t.line, LuauVal.Str(field)))
                    }
                    "[" -> {
                        pos++
                        val key = parseExpr()
                        expect("]")
                        expr = Expr.Index(t.line, expr, key)
                    }
                    ":" -> {
                        pos++
                        val method = parseIdentName()
                        val args = parseCallArgs()
                        val methodExpr = Expr.Index(t.line, expr, Expr.Literal(t.line, LuauVal.Str(method)))
                        expr = Expr.Call(t.line, methodExpr, args, selfTarget = expr)
                    }
                    "(" -> {
                        val args = parseCallArgs()
                        expr = Expr.Call(t.line, expr, args)
                    }
                    else -> break
                }
            }
            return expr
        }

        private fun parseCallArgs(): List<Expr> {
            expect("(")
            val args = mutableListOf<Expr>()
            if (peek()?.text != ")") {
                args.add(parseExpr())
                while (match(",")) args.add(parseExpr())
            }
            expect(")")
            return args
        }

        private fun parsePrimary(): Expr {
            val t = peek() ?: throw ScriptRuntimeError(tokens.lastOrNull()?.line ?: 1, "Unexpected end of expression.")
            return when {
                t.text == "nil" -> { pos++; Expr.Literal(t.line, LuauVal.Nil) }
                t.text == "true" -> { pos++; Expr.Literal(t.line, LuauVal.Bool(true)) }
                t.text == "false" -> { pos++; Expr.Literal(t.line, LuauVal.Bool(false)) }
                t.type == LuauTokenType.NUMBER -> {
                    pos++
                    val clean = t.text.replace("_", "")
                    val numVal = if (clean.startsWith("0x", true)) {
                        clean.substring(2).toLong(16).toDouble()
                    } else {
                        clean.toDouble()
                    }
                    Expr.Literal(t.line, LuauVal.Num(numVal))
                }
                t.type == LuauTokenType.STRING -> {
                    pos++
                    val raw = t.text
                    val unquoted = when {
                        raw.startsWith("[[") && raw.endsWith("]]") -> raw.substring(2, raw.length - 2)
                        raw.length >= 2 -> raw.substring(1, raw.length - 1)
                            .replace("\\n", "\n").replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\")
                        else -> ""
                    }
                    Expr.Literal(t.line, LuauVal.Str(unquoted))
                }
                t.text == "(" -> {
                    pos++
                    val inner = parseExpr()
                    expect(")")
                    inner
                }
                t.text == "{" -> parseTableLiteral()
                t.text == "function" -> {
                    pos++
                    val params = parseParamList()
                    skipOptionalTypeAnnotation()
                    val body = parseBlock(setOf("end"))
                    expect("end")
                    Expr.FuncExpr(t.line, params, body)
                }
                else -> {
                    pos++
                    Expr.Var(t.line, t.text)
                }
            }
        }

        private fun parseTableLiteral(): Expr {
            val line = expect("{").line
            val entries = mutableListOf<Pair<Expr?, Expr>>()
            while (peek() != null && peek()?.text != "}") {
                if (peek()?.text == "[") {
                    pos++
                    val k = parseExpr()
                    expect("]")
                    expect("=")
                    val v = parseExpr()
                    entries.add(k to v)
                } else if (peek(1)?.text == "=") {
                    val keyName = parseIdentName()
                    expect("=")
                    val v = parseExpr()
                    entries.add(Expr.Literal(line, LuauVal.Str(keyName)) to v)
                } else {
                    entries.add(null to parseExpr())
                }
                if (!match(",") && !match(";")) break
            }
            expect("}")
            return Expr.TableLit(line, entries)
        }
    }
}
