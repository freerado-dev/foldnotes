package com.foldnotes.app.font

import com.foldnotes.app.model.simplify
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A stroke traced in the font editor. Editor box is 1000 x 1250 units, y down,
 * baseline at [GlyphBuilder.BASELINE]; r = pen radius in the same units.
 */
class TracedStroke(val xs: FloatArray, val ys: FloatArray, val r: Float)

object GlyphBuilder {
    const val BOX_W = 1000f
    const val BOX_H = 1250f
    const val BASELINE = 950f      // editor y of the baseline (font y = 0)
    const val X_HEIGHT = 500f      // font units
    const val CAP_HEIGHT = 750f
    const val DESCENDER = -250f
    private const val SIDE = 45    // side bearing

    /** Characters offered in the editor, grouped into tabs. */
    val LOWER = ('a'..'z').map { it.toString() }
    val UPPER = ('A'..'Z').map { it.toString() }
    val DIGITS = ("0123456789" + ".,!?-'\"():;/&@+=%*").map { it.toString() }
    const val ACUTE = "´"; const val CARON = "ˇ"; const val DIAERESIS = "¨"; const val CIRCUMFLEX = "^"; const val RING = "˚"
    val MARKS = listOf(ACUTE, CARON, DIAERESIS, CIRCUMFLEX, RING)

    /** Accented letter -> (base, mark). "'" as mark means the apostrophe-style caron used by ď ť ľ Ľ. */
    val COMPOSED: Map<Char, Pair<Char, String>> = buildMap {
        fun p(c: Char, b: Char, m: String) = put(c, b to m)
        p('á', 'a', ACUTE); p('ä', 'a', DIAERESIS); p('č', 'c', CARON); p('ď', 'd', "'"); p('é', 'e', ACUTE)
        p('ě', 'e', CARON); p('í', 'i', ACUTE); p('ĺ', 'l', ACUTE); p('ľ', 'l', "'"); p('ň', 'n', CARON)
        p('ó', 'o', ACUTE); p('ô', 'o', CIRCUMFLEX); p('ö', 'o', DIAERESIS); p('ŕ', 'r', ACUTE); p('ř', 'r', CARON)
        p('š', 's', CARON); p('ť', 't', "'"); p('ú', 'u', ACUTE); p('ů', 'u', RING); p('ü', 'u', DIAERESIS)
        p('ý', 'y', ACUTE); p('ž', 'z', CARON)
        p('Á', 'A', ACUTE); p('Ä', 'A', DIAERESIS); p('Č', 'C', CARON); p('Ď', 'D', CARON); p('É', 'E', ACUTE)
        p('Ě', 'E', CARON); p('Í', 'I', ACUTE); p('Ĺ', 'L', ACUTE); p('Ľ', 'L', "'"); p('Ň', 'N', CARON)
        p('Ó', 'O', ACUTE); p('Ô', 'O', CIRCUMFLEX); p('Ö', 'O', DIAERESIS); p('Ŕ', 'R', ACUTE); p('Ř', 'R', CARON)
        p('Š', 'S', CARON); p('Ť', 'T', CARON); p('Ú', 'U', ACUTE); p('Ů', 'U', RING); p('Ü', 'U', DIAERESIS)
        p('Ý', 'Y', ACUTE); p('Ž', 'Z', CARON)
    }

    /** Polygon outline of one traced stroke, in font units (y up). */
    private fun strokeContours(s: TracedStroke, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f): List<IntArray> {
        val keep = simplify(s.xs, s.ys, 3f)
        val xs = FloatArray(keep.size) { s.xs[keep[it]] * scale + dx }
        val ys = FloatArray(keep.size) { (BASELINE - s.ys[keep[it]]) * scale + dy }
        val r = (s.r * scale).coerceAtLeast(4f)
        val out = ArrayList<IntArray>()
        for (i in xs.indices) out += circle(xs[i], ys[i], r)
        for (i in 0 until xs.size - 1) {
            val vx = xs[i + 1] - xs[i]; val vy = ys[i + 1] - ys[i]
            val len = hypot(vx, vy)
            if (len < 1f) continue
            val nx = -vy / len * r; val ny = vx / len * r
            out += clockwise(floatArrayOf(
                xs[i] + nx, ys[i] + ny, xs[i + 1] + nx, ys[i + 1] + ny,
                xs[i + 1] - nx, ys[i + 1] - ny, xs[i] - nx, ys[i] - ny,
            ))
        }
        return out
    }

    private fun circle(cx: Float, cy: Float, r: Float): IntArray {
        val n = 12
        val f = FloatArray(n * 2)
        for (k in 0 until n) {
            val a = -2 * PI * k / n // negative angle -> clockwise
            f[2 * k] = cx + (r * cos(a)).toFloat(); f[2 * k + 1] = cy + (r * sin(a)).toFloat()
        }
        return f.toIntContour()
    }

    /** TrueType outer contours are clockwise (y up); all contours share one direction so they union. */
    private fun clockwise(f: FloatArray): IntArray {
        var area = 0f
        val n = f.size / 2
        for (i in 0 until n) { val j = (i + 1) % n; area += f[2 * i] * f[2 * j + 1] - f[2 * j] * f[2 * i + 1] }
        if (area > 0) { // counter-clockwise -> reverse
            val r = FloatArray(f.size)
            for (i in 0 until n) { r[2 * i] = f[2 * (n - 1 - i)]; r[2 * i + 1] = f[2 * (n - 1 - i) + 1] }
            return r.toIntContour()
        }
        return f.toIntContour()
    }

    private fun FloatArray.toIntContour(): IntArray = IntArray(size) { this[it].roundToInt() }

    private class Bounds(var x0: Int = Int.MAX_VALUE, var y0: Int = Int.MAX_VALUE, var x1: Int = Int.MIN_VALUE, var y1: Int = Int.MIN_VALUE) {
        val empty get() = x0 > x1
        val cx get() = (x0 + x1) / 2
    }

    private fun bounds(cs: List<IntArray>): Bounds {
        val b = Bounds()
        for (c in cs) for (i in c.indices step 2) {
            b.x0 = minOf(b.x0, c[i]); b.x1 = maxOf(b.x1, c[i]); b.y0 = minOf(b.y0, c[i + 1]); b.y1 = maxOf(b.y1, c[i + 1])
        }
        return b
    }

    private fun shift(cs: List<IntArray>, dx: Int, dy: Int): List<IntArray> =
        cs.map { c -> IntArray(c.size) { i -> if (i % 2 == 0) c[i] + dx else c[i] + dy } }

    /** Raw contours of a traced glyph in font units, before side bearings. */
    private fun raw(strokes: List<TracedStroke>?): List<IntArray> = strokes.orEmpty().flatMap { strokeContours(it) }

    /** Normalises contours: left side bearing = SIDE, advance = ink width + 2 * SIDE. */
    private fun place(code: Int, cs: List<IntArray>): GlyphOutline? {
        if (cs.isEmpty()) return null
        val b = bounds(cs)
        val moved = shift(cs, SIDE - b.x0, 0)
        return GlyphOutline(code, (b.x1 - b.x0) + 2 * SIDE, moved)
    }

    /** Builds every glyph: traced characters plus composed Slovak/Czech accented letters. */
    fun buildGlyphs(traced: Map<String, List<TracedStroke>>): List<GlyphOutline> {
        val out = ArrayList<GlyphOutline>()
        for ((key, strokes) in traced) {
            if (key.length != 1 || key in MARKS || strokes.isEmpty()) continue
            place(key[0].code, raw(strokes))?.let { out += it }
        }
        for ((ch, pair) in COMPOSED) {
            val (baseCh, mark) = pair
            val baseStrokes = traced[baseCh.toString()] ?: continue
            var base = baseStrokes
            if (baseCh == 'i') {
                // Drop the dot: strokes lying entirely above the x-height.
                base = baseStrokes.filterNot { s -> s.ys.all { BASELINE - it > X_HEIGHT + 20 } }.ifEmpty { baseStrokes }
            }
            val baseCs = raw(base)
            val bb = bounds(baseCs)
            if (bb.empty) continue
            val markCs: List<IntArray> = if (mark == "'") {
                val ap = traced["'"]?.let { raw(it) } ?: traced[ACUTE]?.let { raw(it) } ?: continue
                val ab = bounds(ap)
                if (ab.empty) continue
                // Scale the apostrophe a little and park it right of the stem's top.
                val sc = 0.75f
                val scaled = ap.map { c -> IntArray(c.size) { i -> (c[i] * sc).roundToInt() } }
                val sb = bounds(scaled)
                shift(scaled, bb.x1 + 25 - sb.x0, bb.y1 - sb.y1)
            } else {
                val m = traced[mark]?.let { raw(it) } ?: continue
                val mb = bounds(m)
                if (mb.empty) continue
                // Marks are traced above an imaginary x-height letter; lift them for taller bases.
                val lift = maxOf(0, bb.y1 - (X_HEIGHT.toInt() + 10))
                shift(m, bb.cx - mb.cx, lift)
            }
            place(ch.code, baseCs + markCs)?.let { out += it }
        }
        return out
    }
}
