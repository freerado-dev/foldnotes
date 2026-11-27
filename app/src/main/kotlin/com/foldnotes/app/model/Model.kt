package com.foldnotes.app.model

/** Every page uses a fixed logical size; it is scaled to the screen so drawings survive folding/unfolding. */
object Page {
    const val W = 1000f
    const val H = 1500f   // 2:3 – fits a Z Fold 8 cover screen (10:16) and each half of the 4:3 inner screen
    const val LINE = 58f          // ruled line spacing
    const val TOP = 150f          // first ruled line
    const val MARGIN = 96f        // red margin / text start
    const val GRID = 50f
}

enum class Tool(val label: String) {
    FOUNTAIN("Plniace pero"),
    PENCIL("Ceruzka"),
    FINELINER("Linker"),
    MARKER("Fixka"),
    HIGHLIGHTER("Zvýrazňovač"),
    CRAYON("Pastelka"),
    ERASER("Guma");

    /** Default width in page units. */
    val defaultSize: Float
        get() = when (this) {
            FOUNTAIN -> 6f; PENCIL -> 3.5f; FINELINER -> 3.5f; MARKER -> 9f
            HIGHLIGHTER -> 30f; CRAYON -> 10f; ERASER -> 26f
        }
}

enum class Paper(val label: String) { LINED("Linajky"), GRID("Štvorčeky"), DOTS("Bodky"), BLANK("Čistý") }

enum class TextSize(val label: String, val factor: Float) { SMALL("Malé", 0.5f), MEDIUM("Stredné", 0.6f), LARGE("Veľké", 0.72f) }

/** A drawn stroke. Coordinates are page units, pressure 0..1. */
class Stroke(
    val tool: Tool,
    val color: Int,
    val size: Float,
    val xs: FloatArray,
    val ys: FloatArray,
    val ps: FloatArray,
) {
    val count get() = xs.size
    val minX = xs.minOrNull() ?: 0f
    val maxX = xs.maxOrNull() ?: 0f
    val minY = ys.minOrNull() ?: 0f
    val maxY = ys.maxOrNull() ?: 0f

    /** True when a circle at (x,y) with radius r touches the stroke. */
    fun hit(x: Float, y: Float, r: Float): Boolean {
        val pad = r + size / 2
        if (x < minX - pad || x > maxX + pad || y < minY - pad || y > maxY + pad) return false
        if (count == 1) return dist2(x, y, xs[0], ys[0]) <= pad * pad
        for (i in 0 until count - 1) {
            if (segDist2(x, y, xs[i], ys[i], xs[i + 1], ys[i + 1]) <= pad * pad) return true
        }
        return false
    }

    companion object {
        fun dist2(ax: Float, ay: Float, bx: Float, by: Float): Float { val dx = ax - bx; val dy = ay - by; return dx * dx + dy * dy }
        fun segDist2(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
            val vx = bx - ax; val vy = by - ay
            val len = vx * vx + vy * vy
            if (len < 1e-6f) return dist2(px, py, ax, ay)
            val t = (((px - ax) * vx + (py - ay) * vy) / len).coerceIn(0f, 1f)
            return dist2(px, py, ax + t * vx, ay + t * vy)
        }
    }
}

/** Text typed anywhere on the page. (x, y) is the top-left in page units, y snapped to a ruled line. */
data class TextBlock(val id: Long, val x: Float, val y: Float, val w: Float, val text: String)

data class Note(
    val id: String,
    val created: Long,
    val updated: Long,
    val paper: Paper,
    val pageColor: Int,
    val fontId: String,
    val textSize: TextSize,
    val inkColor: Int,
    val texts: List<TextBlock>,
    val strokes: List<Stroke>,
    val lat: Double? = null,
    val lon: Double? = null,
) {
    /** Title = first non-blank line of the top-most text block. */
    val title: String
        get() = texts.sortedWith(compareBy<TextBlock>({ it.y }, { it.x }))
            .asSequence()
            .flatMap { it.text.lineSequence() }
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() } ?: ""

    /** Second line of text for list previews. */
    val preview: String
        get() = texts.sortedWith(compareBy<TextBlock>({ it.y }, { it.x }))
            .asSequence()
            .flatMap { it.text.lineSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .drop(1).take(2).joinToString("  ·  ")

    val isEmpty get() = strokes.isEmpty() && texts.all { it.text.isBlank() }
}

/** Snaps a page y coordinate to the top of the ruled row that contains it. */
fun snapToRow(y: Float): Float {
    val row = kotlin.math.floor((y - Page.TOP) / Page.LINE).coerceAtLeast(-1f)
    return Page.TOP + row * Page.LINE
}

/** Ramer–Douglas–Peucker simplification on parallel coordinate arrays; returns kept indices. */
fun simplify(xs: FloatArray, ys: FloatArray, eps: Float): IntArray {
    val n = xs.size
    if (n < 3) return IntArray(n) { it }
    val keep = BooleanArray(n); keep[0] = true; keep[n - 1] = true
    val stack = ArrayDeque<IntArray>(); stack.addLast(intArrayOf(0, n - 1))
    val e2 = eps * eps
    while (stack.isNotEmpty()) {
        val (a, b) = stack.removeLast().let { it[0] to it[1] }
        var best = -1; var bestD = e2
        for (i in a + 1 until b) {
            val d = Stroke.segDist2(xs[i], ys[i], xs[a], ys[a], xs[b], ys[b])
            if (d > bestD) { bestD = d; best = i }
        }
        if (best >= 0) { keep[best] = true; stack.addLast(intArrayOf(a, best)); stack.addLast(intArrayOf(best, b)) }
    }
    return (0 until n).filter { keep[it] }.toIntArray()
}
