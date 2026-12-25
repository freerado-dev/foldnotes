@file:Suppress("UNUSED_PARAMETER")
package android.graphics

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.paragraph.FontCollection
import org.jetbrains.skia.paragraph.Paragraph
import org.jetbrains.skia.paragraph.ParagraphBuilder
import org.jetbrains.skia.paragraph.ParagraphStyle
import org.jetbrains.skia.paragraph.TextStyle
import java.io.File

/** A Skia typeface under the Android name. [source] lets Compose load the same font. */
class Typeface(val sk: org.jetbrains.skia.Typeface?, val source: File? = null) {
    companion object {
        const val NORMAL = 0
        const val BOLD = 1
        private fun system(style: FontStyle, vararg names: String): Typeface {
            val n: Array<String?> = arrayOf(*names)
            return Typeface(FontMgr.default.matchFamiliesStyle(n, style))
        }
        private val sansBold by lazy { system(FontStyle.BOLD, "Helvetica Neue", "Arial", "DejaVu Sans") }
        val SANS_SERIF by lazy { system(FontStyle.NORMAL, "Helvetica Neue", "Arial", "DejaVu Sans") }
        val SERIF by lazy { system(FontStyle.NORMAL, "Times New Roman", "Times", "DejaVu Serif") }
        val MONOSPACE by lazy { system(FontStyle.NORMAL, "Menlo", "Courier New", "DejaVu Sans Mono") }
        val DEFAULT get() = SANS_SERIF
        fun create(face: Typeface, style: Int) = if (style == BOLD) sansBold else face
        fun createFromFile(f: File) = Typeface(FontMgr.default.makeFromFile(f.path, 0), f)
        private val res = HashMap<String, Typeface>()
        @Synchronized fun resource(path: String) = res.getOrPut(path) { Typeface(FontMgr.default.makeFromData(Data.makeFromBytes(Typeface::class.java.getResourceAsStream("/$path")!!.readBytes()), 0)) }
    }
}

open class Paint(flags: Int = 0) {
    enum class Align { LEFT, CENTER, RIGHT }
    class FontMetrics(val ascent: Float, val descent: Float)

    var isAntiAlias = true
    var color = 0xFF000000.toInt()
    var textSize = 12f
    var typeface: Typeface? = null
    var textAlign = Align.LEFT
    val fontMetrics get() = org.jetbrains.skia.Font((typeface ?: Typeface.DEFAULT).sk, textSize).metrics.let { FontMetrics(it.ascent, it.descent) }

    companion object { const val ANTI_ALIAS_FLAG = 1 }
}

/** Lays out and draws text with Skia; missing characters and emoji come from the system fonts. */
object SkText {
    private val fonts = FontCollection().setDefaultFontManager(FontMgr.default)
    private data class Key(val text: String, val size: Float, val color: Int, val face: Typeface?, val width: Float)
    private val cache = object : LinkedHashMap<Key, Paragraph>(64, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Key, Paragraph>) = size > 400 }

    fun <T> layout(text: String, p: Paint, width: Float, use: (Paragraph) -> T): T = synchronized(this) {
        use(cache.getOrPut(Key(text, p.textSize, p.color, p.typeface, width)) {
            val st = TextStyle().apply { color = p.color; fontSize = p.textSize; typeface = (p.typeface ?: Typeface.DEFAULT).sk }
            ParagraphBuilder(ParagraphStyle().apply { textStyle = st }, fonts).pushStyle(st).addText(text).build().layout(width)
        })
    }

    /** [y] is the baseline, as in Android's drawText. */
    fun draw(c: Canvas, text: String, x: Float, y: Float, p: Paint) = layout(text, p, 100_000f) { l ->
        val w = l.maxIntrinsicWidth
        l.paint(c, when (p.textAlign) { Paint.Align.LEFT -> x; Paint.Align.CENTER -> x - w / 2; Paint.Align.RIGHT -> x - w }, y - l.alphabeticBaseline)
        Unit
    }
}

class Bitmap(val sk: org.jetbrains.skia.Bitmap)

object Color {
    fun HSVToColor(hsv: FloatArray): Int = java.awt.Color.HSBtoRGB(hsv[0] / 360f, hsv[1], hsv[2])
    fun colorToHSV(c: Int, out: FloatArray) { val a = java.awt.Color.RGBtoHSB(c shr 16 and 255, c shr 8 and 255, c and 255, null); out[0] = a[0] * 360f; out[1] = a[1]; out[2] = a[2] }
}
