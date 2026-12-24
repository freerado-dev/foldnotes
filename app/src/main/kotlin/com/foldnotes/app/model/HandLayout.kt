package com.foldnotes.app.model

import kotlin.math.abs

/** Decides where recognised handwriting belongs, so letters join a word instead of scattering over the page. */
object HandLayout {
    /** One visible line of typed text. [end] is the offset in the block's text where the line stops. */
    class Line(val block: Long, val y: Float, val left: Float, val right: Float, val end: Int, val last: Boolean) {
        val middle get() = y + Page.LINE * 0.6f
    }

    sealed interface Place {
        data class Append(val line: Line) : Place
        data class Below(val line: Line) : Place
        data class New(val x: Float, val y: Float) : Place
        /** A tiny accidental touch. */
        data object Ignore : Place
    }

    /**
     * [recent] is the line written a moment ago (it attracts new ink much more than the others)
     * and [recentInk] the right edge of the ink it was made from, which is usually wider than the typed text.
     */
    fun place(lines: List<Line>, x0: Float, y0: Float, x1: Float, y1: Float, recent: Line?, recentInk: Float, marginStart: Boolean): Place {
        val c = (y0 + y1) / 2
        if (recent != null) {
            val rows = (c - recent.middle) / Page.LINE
            val right = maxOf(recent.right, recentInk)
            if (abs(rows) <= 1.3f && x0 > recent.right - 30f && x0 < right + 330f) return Place.Append(recent)
            if (recent.last && rows in 0.8f..3.4f && x0 < recent.left + 140f && x0 > recent.left - 160f) return Place.Below(recent)
        }
        lines.filter { abs(c - it.middle) < Page.LINE * 0.85f && x0 > it.right - 30f && x0 < it.right + 200f }
            .minByOrNull { abs(c - it.middle) + (x0 - it.right).coerceAtLeast(0f) * 0.2f }?.let { return Place.Append(it) }
        if (maxOf(x1 - x0, y1 - y0) < 11f) return Place.Ignore
        val start = Page.MARGIN + 14f
        // Lines up with the margin or with text above, like in a real exercise book.
        val x = (if (marginStart) listOf(start) else emptyList<Float>()).plus(lines.map { it.left }).filter { abs(it - x0) < 70f }.minByOrNull { abs(it - x0) } ?: x0
        return Place.New(x.coerceIn(24f, Page.W - 160f), snapToRow(c).coerceAtLeast(Page.TOP - Page.LINE))
    }

    /** Moves new ink behind the older ink, because people continue after the (narrower) typed text. */
    fun join(old: List<Stroke>, new: List<Stroke>, textRight: Float): List<Stroke> {
        val end = old.maxOf { it.maxX }
        val start = new.minOf { it.minX }
        if (start > end - 8f) return old + new
        val size = (old + new).maxOf { it.maxY - it.minY }.coerceAtLeast(30f)
        val gap = ((start - textRight).coerceAtLeast(0f) * (size / (Page.LINE * 0.6f)).coerceIn(1f, 3f)).coerceIn(size * 0.12f, size * 2f)
        val dy = (old.minOf { it.minY } + old.maxOf { it.maxY }) / 2 - (new.minOf { it.minY } + new.maxOf { it.maxY }) / 2
        // Keep small height differences (they tell a comma from an apostrophe), undo big ones.
        return old + new.map { it.transformed(end + gap - start, if (abs(dy) > size * 0.6f) dy else 0f) }
    }
}
