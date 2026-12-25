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
    BRUSH("Štetec"),
    MARKER("Fixka"),
    HIGHLIGHTER("Zvýrazňovač"),
    CRAYON("Pastelka"),
    ERASER("Guma"),
    LASSO("Laso"),
    TAPE("Páska"),
    LASER("Laser");

    /** Default width in page units. */
    val defaultSize: Float
        get() = when (this) {
            FOUNTAIN -> 6f; PENCIL -> 3.5f; FINELINER -> 3.5f; BRUSH -> 14f; MARKER -> 9f
            HIGHLIGHTER -> 30f; CRAYON -> 10f; ERASER -> 26f; LASSO -> 3f; TAPE -> 50f; LASER -> 7f
        }

    /** Tools whose strokes stay on the page as ordinary ink. */
    val isInk get() = this != ERASER && this != LASSO && this != TAPE && this != LASER
}

enum class PaperGroup(val label: String) {
    BASIC("Základné"), SCHOOL("Škola a štúdium"), PLAN("Plánovanie"), WORK("Práca a peniaze"), LIFE("Život a domov"), CREATIVE("Tvorba")
}

/** Page templates. Names are stored in notes, so existing ones must never be renamed. */
enum class Paper(val label: String, val group: PaperGroup) {
    LINED("Linajky", PaperGroup.BASIC),
    GRID("Štvorčeky", PaperGroup.BASIC),
    DOTS("Bodky", PaperGroup.BASIC),
    BLANK("Čistý", PaperGroup.BASIC),
    LINED_NARROW("Husté linajky", PaperGroup.BASIC),
    LINED_PLAIN("Linajky bez okraja", PaperGroup.BASIC),
    GRID_SMALL("Malé štvorčeky", PaperGroup.BASIC),
    DOTS_DENSE("Husté bodky", PaperGroup.BASIC),
    LEGAL("Žltý blok", PaperGroup.BASIC),
    TWO_COLUMNS("Dva stĺpce", PaperGroup.BASIC),

    CORNELL("Cornell", PaperGroup.SCHOOL),
    SCHOOL("Písanka", PaperGroup.SCHOOL),
    MATH("Matematika", PaperGroup.SCHOOL),
    LECTURE("Prednáška", PaperGroup.SCHOOL),
    VOCABULARY("Slovíčka", PaperGroup.SCHOOL),
    TIMETABLE("Rozvrh hodín", PaperGroup.SCHOOL),
    LAB("Protokol", PaperGroup.SCHOOL),

    DAILY("Denný plán", PaperGroup.PLAN),
    WEEKLY("Týždenný plán", PaperGroup.PLAN),
    MONTHLY("Mesačný kalendár", PaperGroup.PLAN),
    YEARLY("Ročný prehľad", PaperGroup.PLAN),
    TODO("Zoznam úloh", PaperGroup.PLAN),
    HABITS("Návyky", PaperGroup.PLAN),
    EISENHOWER("Eisenhowerova matica", PaperGroup.PLAN),
    GOALS("Ciele", PaperGroup.PLAN),

    MEETING("Porada", PaperGroup.WORK),
    PROJECT("Projekt", PaperGroup.WORK),
    KANBAN("Kanban", PaperGroup.WORK),
    SWOT("SWOT analýza", PaperGroup.WORK),
    BUDGET("Rozpočet", PaperGroup.WORK),
    TRADES("Obchodný denník", PaperGroup.WORK),
    INVOICE("Tabuľka položiek", PaperGroup.WORK),

    JOURNAL("Denník", PaperGroup.LIFE),
    RECIPE("Recept", PaperGroup.LIFE),
    MEALS("Jedálniček", PaperGroup.LIFE),
    SHOPPING("Nákupný zoznam", PaperGroup.LIFE),
    WORKOUT("Tréning", PaperGroup.LIFE),
    TRAVEL("Cesta", PaperGroup.LIFE),
    READING("Prečítané knihy", PaperGroup.LIFE),
    CONTACTS("Kontakty", PaperGroup.LIFE),

    MUSIC("Noty", PaperGroup.CREATIVE),
    GUITAR("Gitarové taby", PaperGroup.CREATIVE),
    STORYBOARD("Storyboard", PaperGroup.CREATIVE),
    ISOMETRIC("Izometrický", PaperGroup.CREATIVE),
    HEX("Šesťuholníky", PaperGroup.CREATIVE),
    MINDMAP("Myšlienková mapa", PaperGroup.CREATIVE),
    WIREFRAME("Návrh aplikácie", PaperGroup.CREATIVE),
    COMIC("Komiks", PaperGroup.CREATIVE);

    /** Repeating patterns fill any page; forms need the whole standard page. */
    val isForm get() = group != PaperGroup.BASIC && this !in setOf(SCHOOL, MATH, MUSIC, GUITAR, ISOMETRIC, HEX)
}

enum class TextSize(val label: String, val factor: Float) { SMALL("Malé", 0.5f), MEDIUM("Stredné", 0.6f), LARGE("Veľké", 0.72f) }

/** A drawn stroke. Coordinates are page units, pressure 0..1. */
class Stroke(
    val tool: Tool,
    val color: Int,
    val size: Float,
    val xs: FloatArray,
    val ys: FloatArray,
    val ps: FloatArray,
    /** When it was drawn (epoch ms); links ink to audio recordings. 0 = unknown. */
    val t: Long = 0L,
    /** Ink: 0 solid, 1 dashed, 2 dotted. Tape: pattern number. */
    val style: Int = 0,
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

    /** Copy scaled around (ox, oy) and then moved. */
    fun transformed(dx: Float, dy: Float, scale: Float = 1f, ox: Float = 0f, oy: Float = 0f, newColor: Int = color): Stroke = Stroke(
        tool, newColor, size * scale,
        FloatArray(count) { ox + (xs[it] - ox) * scale + dx }, FloatArray(count) { oy + (ys[it] - oy) * scale + dy }, ps, t, style,
    )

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

enum class ItemKind { IMAGE, STICKY, STICKER }

/** Something placed on the page: a picture ([data] = file name), a sticky note (text) or a sticker (emoji). */
data class PageItem(val id: Long, val kind: ItemKind, val x: Float, val y: Float, val w: Float, val h: Float, val data: String, val color: Int = 0)

/** A sound recording that belongs to a note. */
data class AudioClip(val id: Long, val file: String, val start: Long, val duration: Long)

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
    val name: String = "",
    val folder: String = "",
    val tags: List<String> = emptyList(),
    val starred: Boolean = false,
    val locked: Boolean = false,
    /** 0 = not in the trash. */
    val trashed: Long = 0L,
    val items: List<PageItem> = emptyList(),
    val audio: List<AudioClip> = emptyList(),
    /** Page picture from an imported PDF (file name) and its height / width. */
    val background: String = "",
    val backgroundRatio: Float = 1.5f,
    val reminder: Long = 0L,
    /** Page made longer by the user; 0 = as tall as needed. */
    val minHeight: Float = 0f,
    /** Text recognised in the drawings, only used for searching. */
    val inkText: String = "",
    /** Bookmark; colour and name stay when it is taken off, so putting it back restores them. */
    val marked: Boolean = false,
    val markColor: Int = 0,
    val markName: String = "",
) {
    private val lines: Sequence<String>
        get() = texts.sortedWith(compareBy<TextBlock>({ it.y }, { it.x }))
            .asSequence().flatMap { it.text.lineSequence() }.map { it.trim() }.filter { it.isNotEmpty() }

    /** The user's own title, otherwise the first line of the top-most text block. */
    val title: String get() = name.ifBlank { lines.firstOrNull()?.trimStart('☐', '☑', '•', ' ')?.replace("**", "")?.replace("==", "")?.replace("__", "")?.replace("~~", "") ?: "" }

    /** More text for list previews. */
    val preview: String get() = lines.drop(if (name.isBlank()) 1 else 0).take(2).joinToString("  ·  ")

    /** All typed text in reading order. */
    val plainText: String
        get() = texts.sortedWith(compareBy<TextBlock>({ it.y }, { it.x })).joinToString("\n") { it.text }
            .let { t -> (listOf(t) + items.filter { it.kind == ItemKind.STICKY }.map { it.data }).filter { it.isNotBlank() }.joinToString("\n") }

    val isEmpty get() = strokes.isEmpty() && items.isEmpty() && audio.isEmpty() && background.isEmpty() && name.isBlank() && !marked && texts.all { it.text.isBlank() }

    fun matches(q: String): Boolean = q.isBlank() || listOf(name, folder, inkText, plainText, if (marked) markName else "").any { it.contains(q, true) } || tags.any { it.contains(q.removePrefix("#"), true) }

    /** Lowest used point of the page in page units. */
    val contentBottom: Float
        get() = maxOf(
            strokes.maxOfOrNull { it.maxY } ?: 0f,
            texts.maxOfOrNull { it.y + (it.text.count { c -> c == '\n' } + 1) * Page.LINE } ?: 0f,
            items.maxOfOrNull { it.y + it.h } ?: 0f,
            if (background.isEmpty()) 0f else Page.W * backgroundRatio - 3 * Page.LINE,
        )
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
