package com.foldnotes.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.Tool
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin

/** Smooth path through the points using midpoint quadratic curves. */
private fun smoothPath(xs: FloatArray, ys: FloatArray, n: Int, dx: Float = 0f, dy: Float = 0f): Path {
    val p = Path()
    if (n == 0) return p
    p.moveTo(xs[0] + dx, ys[0] + dy)
    if (n == 1) { p.lineTo(xs[0] + dx + 0.1f, ys[0] + dy); return p }
    if (n == 2) { p.lineTo(xs[1] + dx, ys[1] + dy); return p }
    for (i in 1 until n - 1) {
        val mx = (xs[i] + xs[i + 1]) / 2; val my = (ys[i] + ys[i + 1]) / 2
        p.quadraticTo(xs[i] + dx, ys[i] + dy, mx + dx, my + dy)
    }
    p.lineTo(xs[n - 1] + dx, ys[n - 1] + dy)
    return p
}

/** [page] is the page colour (ink adapts to dark pages); [a] fades the stroke, e.g. during audio replay. */
fun DrawScope.drawInk(s: Stroke, page: Int = 0xFFFFFFFF.toInt(), a: Float = 1f) = drawInk(s.tool, s.color, s.size, s.xs, s.ys, s.ps, s.count, s.style, page, a)

private fun effect(style: Int, size: Float): PathEffect? = when (style) {
    1 -> PathEffect.dashPathEffect(floatArrayOf(size * 3.2f + 6f, size * 2.4f + 6f))
    2 -> PathEffect.dashPathEffect(floatArrayOf(0.1f, size * 2.2f + 3f))
    else -> null
}

/** Draws one stroke in page units (the caller scales the canvas). */
fun DrawScope.drawInk(tool: Tool, colorInt: Int, size: Float, xs: FloatArray, ys: FloatArray, ps: FloatArray, n: Int, style: Int = 0, page: Int = 0xFFFFFFFF.toInt(), a: Float = 1f) {
    if (n == 0) return
    val dark = isDarkPage(page)
    val color = Color(if (tool == Tool.HIGHLIGHTER || tool == Tool.TAPE || tool == Tool.LASER) colorInt else inkOn(page, colorInt))
    if (style != 0 && tool != Tool.HIGHLIGHTER && tool != Tool.TAPE) {
        drawPath(smoothPath(xs, ys, n), color.copy(alpha = a), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect(style, size)))
        return
    }
    when (tool) {
        Tool.FINELINER -> drawPath(smoothPath(xs, ys, n), color.copy(alpha = a), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Tool.MARKER -> drawPath(smoothPath(xs, ys, n), color.copy(alpha = 0.93f * a), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Tool.HIGHLIGHTER -> drawPath(
            smoothPath(xs, ys, n), color.copy(alpha = 0.38f * a),
            style = DStroke(size, cap = StrokeCap.Square, join = StrokeJoin.Round), blendMode = if (dark) BlendMode.SrcOver else BlendMode.Multiply,
        )
        Tool.PENCIL -> {
            drawPath(smoothPath(xs, ys, n), color.copy(alpha = 0.55f * a), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                smoothPath(xs, ys, n, 0.6f, 0.4f), color.copy(alpha = 0.35f * a),
                style = DStroke(size * 0.6f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.2f))),
            )
        }
        Tool.CRAYON -> {
            // Several offset, dashed passes give a waxy, grainy line.
            val offs = floatArrayOf(-0.32f, -0.1f, 0.12f, 0.33f)
            for ((k, o) in offs.withIndex()) {
                drawPath(
                    smoothPath(xs, ys, n, o * size, -o * size * 0.6f), color.copy(alpha = 0.62f * a),
                    style = DStroke(
                        size * 0.42f, cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f + k, 1.1f + k * 0.4f), k * 1.7f),
                    ),
                )
            }
        }
        Tool.BRUSH -> {
            // Tapers in and out and swells with pressure, like a round paint brush.
            if (n == 1) { drawCircle(color.copy(alpha = a), size * 0.4f, Offset(xs[0], ys[0])); return }
            for (i in 0 until n - 1) {
                val edge = minOf(1f, (i + 1) / 7f, (n - 1 - i) / 7f)
                val p = (ps[i] + ps[i + 1]) / 2
                drawLine(color.copy(alpha = a), Offset(xs[i], ys[i]), Offset(xs[i + 1], ys[i + 1]), strokeWidth = size * (0.12f + 0.88f * edge) * (0.25f + 0.95f * p), cap = StrokeCap.Round)
            }
        }
        Tool.FOUNTAIN -> {
            if (n == 1) { drawCircle(color.copy(alpha = a), size * 0.5f, Offset(xs[0], ys[0])); return }
            // Even pressure means a straightened shape: one clean line without joints.
            if (n > 2 && ps[0] == ps[n - 1] && ps[0] == ps[n / 2] && ps[0] == ps[n / 3]) {
                drawPath(smoothPath(xs, ys, n), color.copy(alpha = a), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round)); return
            }
            // Width follows pressure and a 45° italic nib angle.
            for (i in 0 until n - 1) {
                val ang = atan2(ys[i + 1] - ys[i], xs[i + 1] - xs[i])
                val nib = 0.55f + 0.6f * abs(sin(ang + 0.785f))
                val p = (ps[i] + ps[i + 1]) / 2
                val w = size * nib * (0.45f + 0.85f * p)
                drawLine(color.copy(alpha = a), Offset(xs[i], ys[i]), Offset(xs[i + 1], ys[i + 1]), strokeWidth = w, cap = StrokeCap.Round)
            }
        }
        Tool.TAPE -> drawTape(color, size, xs[0], ys[0], xs[n - 1], ys[n - 1], style, a)
        Tool.LASER -> {
            val p = smoothPath(xs, ys, n)
            drawPath(p, color.copy(alpha = 0.18f * a), style = DStroke(size * 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(p, color.copy(alpha = 0.55f * a), style = DStroke(size * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(p, Color.White.copy(alpha = a), style = DStroke(size * 0.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Tool.ERASER, Tool.LASSO -> Unit
    }
}

val TAPE_PATTERNS = listOf("Hladká", "Pásiky", "Bodky", "Kocky", "Vlnky")

/** Opaque washi tape between two points. */
private fun DrawScope.drawTape(color: Color, size: Float, x0: Float, y0: Float, x1: Float, y1: Float, pattern: Int, a: Float) {
    val len = kotlin.math.hypot(x1 - x0, y1 - y0)
    if (len < 1f) return
    val deg = Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()
    val light = Color.White.copy(alpha = 0.42f * a)
    withTransform({ translate(x0, y0); rotate(deg, Offset.Zero) }) {
        clipRect(0f, -size / 2, len, size / 2) {
            drawRect(color.copy(alpha = a), Offset(0f, -size / 2), Size(len, size))
            when (pattern) {
                1 -> { var x = -size; while (x < len) { drawLine(light, Offset(x, size / 2), Offset(x + size, -size / 2), size * 0.16f); x += size * 0.45f } }
                2 -> { var x = size * 0.2f; var k = 0; while (x < len) { drawCircle(light, size * 0.1f, Offset(x, if (k % 2 == 0) -size * 0.2f else size * 0.2f)); x += size * 0.32f; k++ } }
                3 -> { val s = size / 4; var k = 0; while (k * s < len) { for (r in 0..3) if ((k + r) % 2 == 0) drawRect(light, Offset(k * s, -size / 2 + r * s), Size(s, s)); k++ } }
                4 -> for (r in -1..1) { val p = Path(); p.moveTo(0f, r * size * 0.3f); var x = 0f; var k = 0; while (x < len) { p.quadraticTo(x + size * 0.15f, r * size * 0.3f + (if (k % 2 == 0) 1 else -1) * size * 0.2f, x + size * 0.3f, r * size * 0.3f); x += size * 0.3f; k++ }; drawPath(p, light, style = DStroke(size * 0.06f)) }
            }
            drawRect(Color.Black.copy(alpha = 0.07f * a), Offset(0f, size * 0.42f), Size(len, size * 0.08f))
        }
    }
}
