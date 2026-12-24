package com.foldnotes.app.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Turns a rough hand-drawn stroke into a clean line, ellipse, triangle, rectangle or polygon. */
object Shapes {
    class Result(val name: String, val xs: FloatArray, val ys: FloatArray)

    fun recognize(xs: FloatArray, ys: FloatArray): Result? {
        val n = xs.size
        if (n < 6) return null
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val w = maxX - minX; val h = maxY - minY
        val diag = hypot(w, h)
        if (diag < 30f) return null
        var len = 0f
        for (i in 1 until n) len += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
        val gap = hypot(xs[n - 1] - xs[0], ys[n - 1] - ys[0])

        if (gap > 0.18f * len) {
            var dev = 0f
            for (i in 0 until n) dev = maxOf(dev, Stroke.segDist2(xs[i], ys[i], xs[0], ys[0], xs[n - 1], ys[n - 1]))
            if (dev < (0.09f * gap) * (0.09f * gap)) {
                val (ex, ey) = snapAngle(xs[0], ys[0], xs[n - 1], ys[n - 1])
                return poly("Čiara", listOf(xs[0] to ys[0], ex to ey))
            }
            // A bent open line (arrow, angle, zigzag) with a few clear corners.
            val keep = simplify(xs, ys, diag * 0.07f)
            return if (keep.size in 3..6) poly("Lomená čiara", keep.map { xs[it] to ys[it] }) else null
        }

        // Closed: ellipse when the points satisfy the ellipse equation of the bounding box.
        val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2
        var a = w / 2; var b = h / 2
        if (a > 8f && b > 8f) {
            var err = 0f
            for (i in 0 until n) { val u = (xs[i] - cx) / a; val v = (ys[i] - cy) / b; err += abs(u * u + v * v - 1f) }
            if (err / n < 0.2f) {
                val circle = abs(a - b) < 0.16f * maxOf(a, b)
                if (circle) { a = (a + b) / 2; b = a }
                val steps = 72
                return Result(if (circle) "Kruh" else "Elipsa",
                    FloatArray(steps + 1) { cx + a * cos(it * 2 * PI / steps).toFloat() }, FloatArray(steps + 1) { cy + b * sin(it * 2 * PI / steps).toFloat() })
            }
        }

        // Polygon: start from the point farthest from the centre, which is always a corner.
        val s = (0 until n).maxBy { Stroke.dist2(xs[it], ys[it], cx, cy) }
        val rx = FloatArray(n + 1) { xs[(s + it) % n] }; val ry = FloatArray(n + 1) { ys[(s + it) % n] }
        var c = simplify(rx, ry, diag * 0.07f).map { rx[it] to ry[it] }.dropLast(1)
        // Merge corners that are very close together (where the pen started and ended).
        val merged = ArrayList<Pair<Float, Float>>()
        for (p in c) if (merged.none { hypot(it.first - p.first, it.second - p.second) < diag * 0.14f }) merged += p
        c = merged
        return when (c.size) {
            3 -> poly("Trojuholník", c + c[0])
            4 -> {
                val axis = (0 until 4).all { i ->
                    val p = c[i]; val q = c[(i + 1) % 4]
                    val ang = abs(Math.toDegrees(atan2((q.second - p.second).toDouble(), (q.first - p.first).toDouble()))) % 90
                    minOf(ang, 90 - ang) < 14
                }
                if (axis) {
                    val x0 = c.map { it.first }.sorted().let { (it[0] + it[1]) / 2 }; val x1 = c.map { it.first }.sorted().let { (it[2] + it[3]) / 2 }
                    val y0 = c.map { it.second }.sorted().let { (it[0] + it[1]) / 2 }; val y1 = c.map { it.second }.sorted().let { (it[2] + it[3]) / 2 }
                    poly("Obdĺžnik", listOf(x0 to y0, x1 to y0, x1 to y1, x0 to y1, x0 to y0))
                } else poly("Štvoruholník", c + c[0])
            }
            5, 6 -> poly("Mnohouholník", c + c[0])
            else -> null
        }
    }

    /** End point moved so that nearly horizontal, vertical and 45° lines become exact. */
    fun snapAngle(x0: Float, y0: Float, x1: Float, y1: Float, tolerance: Double = 6.0): Pair<Float, Float> {
        val len = hypot(x1 - x0, y1 - y0)
        val deg = Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble()))
        val near = (deg / 45).roundToInt() * 45.0
        if (abs(deg - near) > tolerance) return x1 to y1
        val r = Math.toRadians(near)
        return (x0 + len * cos(r).toFloat()) to (y0 + len * sin(r).toFloat())
    }

    /** Points every ~8 units; corners are tripled so curve smoothing keeps them sharp. */
    fun poly(name: String, pts: List<Pair<Float, Float>>): Result {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        fun add(x: Float, y: Float) { xs += x; ys += y }
        for (i in 0 until pts.size - 1) {
            val (ax, ay) = pts[i]; val (bx, by) = pts[i + 1]
            repeat(3) { add(ax, ay) }
            val steps = (hypot(bx - ax, by - ay) / 8f).toInt().coerceAtLeast(1)
            for (k in 1 until steps) add(ax + (bx - ax) * k / steps, ay + (by - ay) * k / steps)
        }
        repeat(3) { add(pts.last().first, pts.last().second) }
        return Result(name, xs.toFloatArray(), ys.toFloatArray())
    }

    /** True for a dense back-and-forth scribble (used as an erase gesture). */
    fun isScribble(xs: FloatArray, ys: FloatArray): Boolean {
        if (xs.size < 12) return false
        val keep = simplify(xs, ys, 6f)
        if (keep.size < 7) return false
        var len = 0f; var turns = 0
        for (k in 1 until keep.size) {
            len += hypot(xs[keep[k]] - xs[keep[k - 1]], ys[keep[k]] - ys[keep[k - 1]])
            if (k >= 2) {
                val ax = xs[keep[k - 1]] - xs[keep[k - 2]]; val ay = ys[keep[k - 1]] - ys[keep[k - 2]]
                val bx = xs[keep[k]] - xs[keep[k - 1]]; val by = ys[keep[k]] - ys[keep[k - 1]]
                val c = (ax * bx + ay * by) / (hypot(ax, ay) * hypot(bx, by) + 1e-3f)
                if (c < -0.6f) turns++
            }
        }
        val diag = hypot(xs.max() - xs.min(), ys.max() - ys.min())
        return turns >= 5 && len > 3.2f * diag
    }

    /** Ray casting. */
    fun inside(px: Float, py: Float, xs: FloatArray, ys: FloatArray, n: Int = xs.size): Boolean {
        var r = false; var j = n - 1
        for (i in 0 until n) {
            if ((ys[i] > py) != (ys[j] > py) && px < (xs[j] - xs[i]) * (py - ys[i]) / (ys[j] - ys[i]) + xs[i]) r = !r
            j = i
        }
        return r
    }

    /** Cuts the part under a round eraser out of a stroke. Null = untouched. */
    fun cut(s: Stroke, x: Float, y: Float, r: Float): List<Stroke>? {
        if (!s.hit(x, y, r)) return null
        // Sparse strokes get extra points so only the touched piece disappears.
        val xs = ArrayList<Float>(s.count); val ys = ArrayList<Float>(s.count); val ps = ArrayList<Float>(s.count)
        for (i in 0 until s.count) {
            if (i > 0) {
                val d = hypot(s.xs[i] - s.xs[i - 1], s.ys[i] - s.ys[i - 1])
                val k = (d / 6f).toInt()
                for (q in 1..k) { val t = q / (k + 1f); xs += s.xs[i - 1] + (s.xs[i] - s.xs[i - 1]) * t; ys += s.ys[i - 1] + (s.ys[i] - s.ys[i - 1]) * t; ps += s.ps[i - 1] + (s.ps[i] - s.ps[i - 1]) * t }
            }
            xs += s.xs[i]; ys += s.ys[i]; ps += s.ps[i]
        }
        val rr = (r + s.size / 2) * (r + s.size / 2)
        val out = ArrayList<Stroke>()
        var from = -1
        for (i in 0..xs.size) {
            val keep = i < xs.size && Stroke.dist2(xs[i], ys[i], x, y) > rr
            if (keep && from < 0) from = i
            if (!keep && from >= 0) {
                if (i - from >= 2) out += Stroke(s.tool, s.color, s.size, xs.subList(from, i).toFloatArray(), ys.subList(from, i).toFloatArray(), ps.subList(from, i).toFloatArray(), s.t, s.style)
                from = -1
            }
        }
        return out
    }
}
