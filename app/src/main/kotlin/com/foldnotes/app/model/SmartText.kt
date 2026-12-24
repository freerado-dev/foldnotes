package com.foldnotes.app.model

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Small helpers that act while typing: lists that continue, checkboxes, and sums that finish themselves. */
object SmartText {
    class Edit(val text: String, val cursor: Int)

    /** Called after a single character was typed at [cursor] - 1. Returns a corrected text or null. */
    fun onTyped(text: String, cursor: Int, lists: Boolean, sums: Boolean): Edit? {
        if (cursor < 1 || cursor > text.length) return null
        val ch = text[cursor - 1]
        if (sums && ch == '=') {
            val from = text.lastIndexOf('\n', cursor - 2) + 1
            val r = result(text.substring(from, cursor - 1)) ?: return null
            val ins = " $r"
            return Edit(text.substring(0, cursor) + ins + text.substring(cursor), cursor + ins.length)
        }
        if (!lists) return null
        val lineStart = text.lastIndexOf('\n', cursor - 2) + 1
        if (ch == ' ') {
            val head = text.substring(lineStart, cursor)
            val rep = when (head) { "- ", "* " -> "• "; "[] ", "[ ] " -> "☐ "; "[x] " -> "☑ "; else -> return null }
            return Edit(text.substring(0, lineStart) + rep + text.substring(cursor), lineStart + rep.length)
        }
        if (ch == '\n') {
            val typed = text.substring(lineStart, cursor - 1)
            // Fast typing can deliver "[] mlieko" at once, so the mark is also fixed at the end of the line.
            val prev = listOf("[] " to "☐ ", "[ ] " to "☐ ", "[x] " to "☑ ", "- " to "• ").firstOrNull { typed.startsWith(it.first) }?.let { it.second + typed.removePrefix(it.first) } ?: typed
            val num = Regex("^(\\d{1,3})\\. (.*)$").find(prev)
            val mark = when {
                prev.startsWith("• ") -> "• "
                prev.startsWith("☐ ") || prev.startsWith("☑ ") -> "☐ "
                num != null -> "${num.groupValues[1].toInt() + 1}. "
                else -> return null
            }
            val body = if (num != null) num.groupValues[2] else prev.drop(2)
            // Enter on an empty item ends the list.
            if (body.isBlank()) return Edit(text.substring(0, lineStart) + text.substring(cursor), lineStart)
            return Edit(text.substring(0, lineStart) + prev + "\n" + mark + text.substring(cursor), lineStart + prev.length + 1 + mark.length)
        }
        return null
    }

    fun toggleCheck(text: String, index: Int): String {
        val c = when (text.getOrNull(index)) { '☐' -> '☑'; '☑' -> '☐'; else -> return text }
        return text.substring(0, index) + c + text.substring(index + 1)
    }

    enum class Look { BOLD, UNDERLINE, HIGHLIGHT, STRIKE, DONE, MARK }
    class Span(val start: Int, val end: Int, val look: Look)

    private val rules = listOf(
        Regex("\\*\\*(.+?)\\*\\*") to Look.BOLD, Regex("__(.+?)__") to Look.UNDERLINE,
        Regex("==(.+?)==") to Look.HIGHLIGHT, Regex("~~(.+?)~~") to Look.STRIKE,
    )

    /** **bold**, __underline__, ==highlight==, ~~strike~~ and finished ☑ items. */
    fun spans(text: String): List<Span> {
        val out = ArrayList<Span>()
        for ((re, look) in rules) for (m in re.findAll(text)) {
            val s = m.range.first; val e = m.range.last + 1
            out += Span(s + 2, e - 2, look); out += Span(s, s + 2, Look.MARK); out += Span(e - 2, e, Look.MARK)
        }
        var i = 0
        for (line in text.split('\n')) {
            if (line.startsWith("☑ ") && line.length > 2) out += Span(i + 2, i + line.length, Look.DONE)
            i += line.length + 1
        }
        return out
    }

    /** Result of the arithmetic expression at the end of the line, e.g. "Spolu 12,5*3" → "37,5". */
    fun result(line: String): String? {
        val expr = Regex("[0-9(][0-9 .,+\\-*/×÷:%^()−–]*$").find(line.trimEnd())?.value ?: return null
        val e = expr.replace(" ", "").replace(',', '.').replace('×', '*').replace('÷', '/').replace(':', '/').replace('−', '-').replace('–', '-')
        if (e.drop(1).none { it in "+-*/^%" }) return null
        val v = runCatching { Parser(e).parse() }.getOrNull() ?: return null
        val rounded = v.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return rounded.toPlainString().replace('.', ',')
    }

    private class Parser(val s: String) {
        var i = 0
        fun parse(): BigDecimal { val v = sum(); require(i == s.length); return v }
        private fun sum(): BigDecimal {
            var v = product()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]; var r = product()
                // "200+10%" means ten percent of the 200.
                if (lastPercent) r = v.multiply(r)
                v = if (op == '+') v + r else v - r
            }
            lastPercent = false
            return v
        }
        private var lastPercent = false
        private fun product(): BigDecimal {
            var v = power(); var factors = 1
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]; val r = power(); factors++
                v = if (op == '*') v.multiply(r) else v.divide(r, MathContext.DECIMAL64)
            }
            if (factors > 1) lastPercent = false
            return v
        }
        private fun power(): BigDecimal {
            val b = unary()
            if (i < s.length && s[i] == '^') { i++; val e = power().intValueExact(); require(e in 0..99); return b.pow(e) }
            return b
        }
        private fun unary(): BigDecimal {
            if (i < s.length && s[i] == '-') { i++; return unary().negate() }
            lastPercent = false
            var v = if (s[i] == '(') { i++; val x = sum(); require(s[i] == ')'); i++; x } else {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                BigDecimal(s.substring(st, i))
            }
            if (i < s.length && s[i] == '%') { i++; v = v.divide(BigDecimal(100)); lastPercent = true }
            return v
        }
    }

    /** Study cards from lines such as "dog – pes", "H2O = voda" or "Otázka? Odpoveď". */
    fun cards(text: String): List<Pair<String, String>> = text.lineSequence().mapNotNull { raw ->
        val l = raw.trim().removePrefix("• ").removePrefix("☐ ").removePrefix("☑ ").trim()
        for (sep in listOf(" – ", " — ", " - ", " = ", ": ")) {
            val k = l.indexOf(sep)
            if (k > 0 && k + sep.length < l.length) return@mapNotNull l.substring(0, k).trim() to l.substring(k + sep.length).trim()
        }
        val q = l.indexOf("? ")
        if (q > 0 && q + 2 < l.length) l.substring(0, q + 1) to l.substring(q + 2).trim() else null
    }.toList()
}
