package com.sona.assistant

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** The result of one sum. */
sealed class MathAnswer {
    data class Ok(val value: String) : MathAnswer()
    object DivideByZero : MathAnswer()
    object Bad : MathAnswer()
}

/** A small safe calculator. Pure Kotlin, so it has unit tests and needs no network. */
object MathEval {

    private class DivideByZero : Exception()
    private class BadSum : Exception()

    /** True when the sentence looks like a sum we can solve. */
    fun isMath(raw: String): Boolean {
        val t = raw.lowercase(Locale.US)
        if (t.none { it.isDigit() }) return false
        val word = Regex(
            """\b(plus|minus|times|multiplied|divided|divide|into|percent|square root|sqrt|squared|cubed|power|raised|subtract)\b"""
        ).containsMatchIn(t)
        val sign = t.any { it == '+' || it == '-' || it == '*' || it == '/' || it == '^' || it == '%' || it == '×' || it == '÷' } ||
            Regex("""\d\s*x\s*\d""").containsMatchIn(t)
        if (!word && !sign) return false
        return when (solve(raw)) {
            is MathAnswer.Ok, MathAnswer.DivideByZero -> true
            MathAnswer.Bad -> false
        }
    }

    fun solve(raw: String): MathAnswer {
        val expr = clean(raw)
        if (expr.isEmpty()) return MathAnswer.Bad
        return try {
            val value = Parser(expr).parse()
            if (value.isNaN() || value.isInfinite()) return MathAnswer.Bad
            val bd = BigDecimal(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
            val text = if (bd.scale() <= 0) bd.toBigInteger().toString() else bd.toPlainString()
            MathAnswer.Ok(text)
        } catch (e: DivideByZero) {
            MathAnswer.DivideByZero
        } catch (e: Exception) {
            MathAnswer.Bad
        }
    }

    private fun clean(raw: String): String {
        var t = raw.lowercase(Locale.US).trim().trimEnd('?', '!', '.', ',')
        t = t.replace(Regex("""^(?:hey sona|ok sona|okay sona|sona|please)\s+"""), "")
        t = t.replace(
            Regex("""^(?:calculate|compute|solve|what is|what's|whats|how much is|how much|tell me|answer)\s+"""),
            ""
        )
        t = t.replace(Regex("""(?:square root of|sqrt of|sqrt|root of)\s+(\d+(?:\.\d+)?|\([^)]*\))"""), "sqrt($1)")
        t = t.replace("to the power of", "^")
        t = t.replace("raised to the power of", "^")
        t = t.replace("raised to", "^")
        t = t.replace("power of", "^")
        t = t.replace("multiplied by", "*")
        t = t.replace("multiplied", "*")
        t = Regex("""\btimes\b""").replace(t, "*")
        t = Regex("""\binto\b""").replace(t, "*")
        t = t.replace("divided by", "/")
        t = t.replace("divide by", "/")
        t = t.replace("divided", "/")
        t = Regex("""\bplus\b""").replace(t, "+")
        t = Regex("""\badd\b""").replace(t, "+")
        t = Regex("""\bminus\b""").replace(t, "-")
        t = Regex("""\bsubtract\b""").replace(t, "-")
        t = Regex("""\bsquared\b""").replace(t, "^2")
        t = Regex("""\bcubed\b""").replace(t, "^3")
        t = t.replace(Regex("""(\d+(?:\.\d+)?)\s*(?:%|percent)\s+of\s+"""), "($1/100)*")
        t = t.replace(Regex("""(\d+(?:\.\d+)?)\s*(?:%|percent)"""), "($1/100)")
        t = t.replace(" of ", " * ")
        t = Regex("""(\d)\s*x\s*(\d)""").replace(t, "$1*$2")
        t = t.replace("×", "*").replace("÷", "/")
        t = t.replace(Regex("""\s+"""), "")
        t = t.trimEnd('=')
        return t
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun parse(): Double {
            val v = expr()
            skip()
            if (i < s.length) throw BadSum()
            return v
        }

        private fun skip() {
            while (i < s.length && s[i] == ' ') i++
        }

        private fun expr(): Double {
            var v = term()
            while (true) {
                skip()
                if (i >= s.length) return v
                when (s[i]) {
                    '+' -> { i++; v += term() }
                    '-' -> { i++; v -= term() }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = power()
            while (true) {
                skip()
                if (i >= s.length) return v
                when (s[i]) {
                    '*' -> { i++; v *= power() }
                    '/' -> {
                        i++
                        val d = power()
                        if (d == 0.0) throw DivideByZero()
                        v /= d
                    }
                    else -> return v
                }
            }
        }

        private fun power(): Double {
            val base = unary()
            skip()
            if (i < s.length && s[i] == '^') {
                i++
                val exp = power()
                return Math.pow(base, exp)
            }
            return base
        }

        private fun unary(): Double {
            skip()
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            return primary()
        }

        private fun primary(): Double {
            skip()
            if (i >= s.length) throw BadSum()
            if (s.startsWith("sqrt", i)) {
                i += 4
                skip()
                if (i >= s.length || s[i] != '(') throw BadSum()
                i++
                val v = expr()
                skip()
                if (i >= s.length || s[i] != ')') throw BadSum()
                i++
                if (v < 0) throw BadSum()
                return Math.sqrt(v)
            }
            if (s[i] == '(') {
                i++
                val v = expr()
                skip()
                if (i >= s.length || s[i] != ')') throw BadSum()
                i++
                return v
            }
            val start = i
            var dots = 0
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                if (s[i] == '.') dots++
                i++
            }
            if (start == i || dots > 1) throw BadSum()
            return s.substring(start, i).toDoubleOrNull() ?: throw BadSum()
        }
    }
}
