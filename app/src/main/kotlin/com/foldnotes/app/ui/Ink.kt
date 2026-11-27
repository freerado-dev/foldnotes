package com.foldnotes.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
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

fun DrawScope.drawInk(s: Stroke) = drawInk(s.tool, s.color, s.size, s.xs, s.ys, s.ps, s.count)

/** Draws one stroke in page units (the caller scales the canvas). */
fun DrawScope.drawInk(tool: Tool, colorInt: Int, size: Float, xs: FloatArray, ys: FloatArray, ps: FloatArray, n: Int) {
    if (n == 0) return
    val color = Color(colorInt)
    when (tool) {
        Tool.FINELINER -> drawPath(smoothPath(xs, ys, n), color, style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Tool.MARKER -> drawPath(smoothPath(xs, ys, n), color.copy(alpha = 0.93f), style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Tool.HIGHLIGHTER -> drawPath(
            smoothPath(xs, ys, n), color.copy(alpha = 0.38f),
            style = DStroke(size, cap = StrokeCap.Square, join = StrokeJoin.Round), blendMode = BlendMode.Multiply,
        )
        Tool.PENCIL -> {
            val c = color.copy(alpha = 0.55f)
            drawPath(smoothPath(xs, ys, n), c, style = DStroke(size, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                smoothPath(xs, ys, n, 0.6f, 0.4f), color.copy(alpha = 0.35f),
                style = DStroke(size * 0.6f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.2f))),
            )
        }
        Tool.CRAYON -> {
            // Several offset, dashed passes give a waxy, grainy line.
            val offs = floatArrayOf(-0.32f, -0.1f, 0.12f, 0.33f)
            for ((k, o) in offs.withIndex()) {
                drawPath(
                    smoothPath(xs, ys, n, o * size, -o * size * 0.6f), color.copy(alpha = 0.62f),
                    style = DStroke(
                        size * 0.42f, cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f + k, 1.1f + k * 0.4f), k * 1.7f),
                    ),
                )
            }
        }
        Tool.FOUNTAIN -> {
            if (n == 1) { drawCircle(color, size * 0.5f, Offset(xs[0], ys[0])); return }
            // Width follows pressure and a 45° italic nib angle.
            for (i in 0 until n - 1) {
                val a = atan2(ys[i + 1] - ys[i], xs[i + 1] - xs[i])
                val nib = 0.55f + 0.6f * abs(sin(a + 0.785f))
                val p = (ps[i] + ps[i + 1]) / 2
                val w = size * nib * (0.45f + 0.85f * p)
                drawLine(color, Offset(xs[i], ys[i]), Offset(xs[i + 1], ys[i + 1]), strokeWidth = w, cap = StrokeCap.Round)
            }
        }
        Tool.ERASER -> Unit
    }
}

/** Draws the paper pattern in page units. */
fun DrawScope.drawPaper(paper: Paper, pageColor: Int) {
    drawRect(Color(pageColor))
    val line = Color(0xFF9DB4D6).copy(alpha = 0.55f)
    val dot = Color(0xFF8C8880).copy(alpha = 0.55f)
    when (paper) {
        Paper.LINED -> {
            var y = Page.TOP + Page.LINE
            while (y < Page.H - 40f) { drawLine(line, Offset(0f, y), Offset(Page.W, y), strokeWidth = 1.6f); y += Page.LINE }
            drawLine(C.Margin.copy(alpha = 0.75f), Offset(Page.MARGIN, 0f), Offset(Page.MARGIN, Page.H), strokeWidth = 1.8f)
        }
        Paper.GRID -> {
            val g = line.copy(alpha = 0.35f)
            var x = Page.GRID
            while (x < Page.W) { drawLine(g, Offset(x, 0f), Offset(x, Page.H), strokeWidth = 1.3f); x += Page.GRID }
            var y = Page.GRID
            while (y < Page.H) { drawLine(g, Offset(0f, y), Offset(Page.W, y), strokeWidth = 1.3f); y += Page.GRID }
        }
        Paper.DOTS -> {
            var y = Page.TOP + Page.LINE
            while (y < Page.H - 30f) {
                var x = Page.GRID
                while (x < Page.W) { drawCircle(dot, 2.4f, Offset(x, y)); x += Page.GRID }
                y += Page.LINE
            }
        }
        Paper.BLANK -> Unit
    }
}
