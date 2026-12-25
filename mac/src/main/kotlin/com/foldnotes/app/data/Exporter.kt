package com.foldnotes.app.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.foldnotes.app.font.HandFont
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Tool
import com.foldnotes.app.ui.drawBackground
import com.foldnotes.app.ui.drawInk
import com.foldnotes.app.ui.drawItem
import com.foldnotes.app.ui.drawPaper
import com.foldnotes.app.ui.inkOn
import com.foldnotes.app.ui.styled
import com.foldnotes.mac.Files
import com.foldnotes.mac.MacBridge
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import java.io.File

/** Draws notes without the screen: thumbnails, PDF and pictures. */
class Exporter(ctx: Context, private val media: Media) {
    private val dir = File(ctx.cacheDir, "share").apply { mkdirs() }

    fun height(n: Note) = maxOf(Page.H, n.minHeight, if (n.background.isEmpty()) 0f else Page.W * n.backgroundRatio, if (n.contentBottom > Page.H - 40f) n.contentBottom + 2 * Page.LINE else 0f)

    private fun image(n: Note, font: HandFont, width: Int): Image = synchronized(lock) {
        val k = width / Page.W; val h = height(n)
        val s = Surface.makeRasterN32Premul(width, (h * k).toInt().coerceIn(1, 16000))
        s.canvas.scale(k, k)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, s.canvas.asComposeCanvas(), Size(Page.W, h)) {
            drawPaper(n.paper, n.pageColor, h, n.created)
            if (n.background.isNotEmpty()) media.imageNow(n.background)?.let { drawBackground(it, n.backgroundRatio) }
            for (i in n.items) drawItem(i, media::imageNow)
            for (st in n.strokes) if (st.tool != Tool.TAPE) drawInk(st, n.pageColor)
            val px = Page.LINE * n.textSize.factor * font.scale
            val style = TextStyle(
                fontFamily = font.family, fontSize = px.sp, lineHeight = Page.LINE.sp, color = Color(inkOn(n.pageColor, n.inkColor)),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
            )
            for (b in n.texts) if (b.text.isNotEmpty())
                drawText(measurer.measure(styled(b.text), style, constraints = Constraints(maxWidth = b.w.toInt().coerceAtLeast(50))), topLeft = Offset(b.x, b.y + px * 0.16f))
            for (st in n.strokes) if (st.tool == Tool.TAPE) drawInk(st, n.pageColor)
        }
        s.makeImageSnapshot()
    }

    fun bitmap(n: Note, font: HandFont, width: Int) = Bitmap(org.jetbrains.skia.Bitmap.makeFromImage(image(n, font, width)))

    private fun safe(s: String) = s.ifBlank { "Poznámka" }.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim().take(60)

    fun pdf(notes: List<Note>, title: String, fontOf: (Note) -> HandFont): File {
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "${safe(title)}.pdf")
        PDDocument().use { doc ->
            for (n in notes) {
                val w = 595f; val h = height(n) * w / Page.W
                val page = PDPage(PDRectangle(w, h)); doc.addPage(page)
                val img = PDImageXObject.createFromByteArray(doc, image(n, fontOf(n), 1800).encodeToData(EncodedImageFormat.JPEG, 93)!!.bytes, "strana")
                PDPageContentStream(doc, page).use { it.drawImage(img, 0f, 0f, w, h) }
            }
            doc.save(f)
        }
        return f
    }

    fun png(n: Note, font: HandFont): File {
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, "${safe(n.title)}.png").apply { writeBytes(image(n, font, 1600).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
    }

    /** On the Mac a finished file is saved where the user wants it and shown in the Finder. */
    fun share(@Suppress("UNUSED_PARAMETER") c: Context, f: File, @Suppress("UNUSED_PARAMETER") mime: String) {
        val to = Files.save("Uložiť ako", f.name) ?: return
        f.copyTo(to, overwrite = true)
        Files.reveal(to)
    }

    fun shareText(@Suppress("UNUSED_PARAMETER") c: Context, text: String) { Files.copy(text); MacBridge.say("Text je skopírovaný, vlož ho cez ⌘V.") }

    companion object {
        private val lock = Any()
        private val measurer by lazy { TextMeasurer(createFontFamilyResolver(), Density(1f), LayoutDirection.Ltr, 0) }
    }
}
