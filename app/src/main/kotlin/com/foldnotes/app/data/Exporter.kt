package com.foldnotes.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LineHeightSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.foldnotes.app.font.HandFont
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.SmartText
import com.foldnotes.app.model.Tool
import com.foldnotes.app.ui.drawBackground
import com.foldnotes.app.ui.drawInk
import com.foldnotes.app.ui.drawItem
import com.foldnotes.app.ui.drawPaper
import com.foldnotes.app.ui.inkOn
import java.io.File

/** Draws notes without the screen: PDF, pictures and plain text for sharing. */
class Exporter(private val ctx: Context, private val media: Media) {
    private val dir = File(ctx.cacheDir, "share").apply { mkdirs() }

    fun height(n: Note) = maxOf(Page.H, n.minHeight, if (n.background.isEmpty()) 0f else Page.W * n.backgroundRatio, if (n.contentBottom > Page.H - 40f) n.contentBottom + 2 * Page.LINE else 0f)

    fun draw(canvas: Canvas, n: Note, font: HandFont, scale: Float) {
        val h = height(n)
        canvas.save(); canvas.scale(scale, scale)
        val c = androidx.compose.ui.graphics.Canvas(canvas)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, c, Size(Page.W, h)) {
            drawPaper(n.paper, n.pageColor, h, n.created)
            if (n.background.isNotEmpty()) media.imageNow(n.background)?.let { drawBackground(it, n.backgroundRatio) }
            for (i in n.items) drawItem(i, media::imageNow)
            for (s in n.strokes) if (s.tool != Tool.TAPE) drawInk(s, n.pageColor)
        }
        val face = font.typeface(ctx)
        for (b in n.texts) {
            val px = Page.LINE * n.textSize.factor * font.scale
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = px; color = inkOn(n.pageColor, n.inkColor) }
            val sp = SpannableString(b.text)
            if (sp.isEmpty()) continue
            sp.setSpan(LineHeightSpan.Standard(Page.LINE.toInt()), 0, sp.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            for (r in SmartText.spans(b.text)) {
                val span: Any = when (r.look) {
                    SmartText.Look.BOLD -> StyleSpan(Typeface.BOLD)
                    SmartText.Look.UNDERLINE -> UnderlineSpan()
                    SmartText.Look.HIGHLIGHT -> BackgroundColorSpan(0x88FFE14D.toInt())
                    SmartText.Look.STRIKE, SmartText.Look.DONE -> StrikethroughSpan()
                    SmartText.Look.MARK -> ForegroundColorSpan(0x00000000)
                }
                sp.setSpan(span, r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val l = StaticLayout.Builder.obtain(sp, 0, sp.length, tp, b.w.toInt().coerceAtLeast(50))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
            canvas.save(); canvas.translate(b.x, b.y + px * 0.16f); l.draw(canvas); canvas.restore()
        }
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, c, Size(Page.W, h)) {
            for (s in n.strokes) if (s.tool == Tool.TAPE) drawInk(s, n.pageColor)
        }
        canvas.restore()
    }

    fun bitmap(n: Note, font: HandFont, width: Int): Bitmap {
        val k = width / Page.W
        val b = Bitmap.createBitmap(width, (height(n) * k).toInt().coerceIn(1, 9000), Bitmap.Config.ARGB_8888)
        draw(Canvas(b), n, font, k)
        return b
    }

    private fun safe(s: String) = s.ifBlank { "Poznámka" }.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim().take(60)

    fun pdf(notes: List<Note>, title: String, fontOf: (Note) -> HandFont): File {
        dir.listFiles()?.forEach { it.delete() }
        val doc = PdfDocument()
        val w = 595
        notes.forEachIndexed { i, n ->
            val k = w / Page.W
            val page = doc.startPage(PdfDocument.PageInfo.Builder(w, (height(n) * k).toInt(), i + 1).create())
            draw(page.canvas, n, fontOf(n), k)
            doc.finishPage(page)
        }
        val f = File(dir, "${safe(title)}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    fun png(n: Note, font: HandFont): File {
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "${safe(n.title)}.png")
        f.outputStream().use { bitmap(n, font, 1600).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }

    fun share(activity: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(null, uri)
        activity.startActivity(Intent.createChooser(i, "Zdieľať"))
    }

    fun shareText(activity: Context, text: String) {
        activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Zdieľať"))
    }
}
