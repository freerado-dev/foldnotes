@file:Suppress("UNUSED_PARAMETER")
package android.text

import android.graphics.Paint
import android.graphics.SkText

class TextPaint(flags: Int = 0) : Paint(flags)

class StaticLayout private constructor(private val text: String, private val p: Paint, private val w: Float) {
    private class L(val start: Int, val end: Int, val width: Float)
    private val lines = SkText.layout(text, p, w) { l -> l.lineMetrics.map { L(it.startIndex.toInt(), it.endIndex.toInt(), it.width.toFloat()) } }
    val lineCount get() = lines.size
    fun getLineStart(i: Int) = lines[i].start
    fun getLineEnd(i: Int) = lines.getOrNull(i + 1)?.start ?: text.length
    fun getLineWidth(i: Int) = lines[i].width
    fun draw(c: org.jetbrains.skia.Canvas) = SkText.layout(text, p, w) { it.paint(c, 0f, 0f); Unit }

    class Builder(private val t: String, private val p: Paint, private val w: Int) {
        fun setIncludePad(b: Boolean) = this
        fun build() = StaticLayout(t, p, w.toFloat())
        companion object { fun obtain(t: String, from: Int, to: Int, p: TextPaint, w: Int) = Builder(t.substring(from, to), p, w) }
    }
}
