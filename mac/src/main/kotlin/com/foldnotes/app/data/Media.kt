package com.foldnotes.app.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File
import java.util.UUID

/** Mac version of the phone's Media: same files, pictures decoded by Skia and PDF pages by PDFBox. */
class Media(private val ctx: Context, private val scope: CoroutineScope) {
    val dir = File(ctx.filesDir, "media").apply { mkdirs() }
    fun file(name: String) = File(dir, name)

    private var kept = 0L
    private val cache = LinkedHashMap<String, ImageBitmap>(16, 0.75f, true)
    @Synchronized private fun cached(n: String) = cache[n]
    @Synchronized private fun keep(n: String, b: ImageBitmap) {
        if (cache.put(n, b) == null) kept += b.width.toLong() * b.height * 4
        val i = cache.entries.iterator()
        while (kept > 400_000_000 && cache.size > 1 && i.hasNext()) { val e = i.next(); kept -= e.value.width.toLong() * e.value.height * 4; i.remove() }
    }
    private val loading = HashSet<String>()
    private val loaded = mutableIntStateOf(0)

    fun arrived() { loaded.intValue++ }

    fun image(name: String): ImageBitmap? {
        loaded.intValue
        cached(name)?.let { return it }
        if (loading.add(name)) scope.launch {
            val b = withContext(Dispatchers.IO) { imageNow(name) }
            loading.remove(name)
            if (b != null) loaded.intValue++
        }
        return null
    }

    fun imageNow(name: String): ImageBitmap? = cached(name) ?: runCatching { Image.makeFromEncoded(file(name).readBytes()).toComposeImageBitmap() }.getOrNull()?.also { keep(name, it) }

    private fun store(img: Image, photo: Boolean): String {
        val name = UUID.randomUUID().toString() + if (photo) ".jpg" else ".png"
        file(name).writeBytes(img.encodeToData(if (photo) EncodedImageFormat.JPEG else EncodedImageFormat.PNG, 90)!!.bytes)
        return name
    }

    /** Photos from an iPhone (HEIC) and other formats Skia can't read go through the converter built into macOS. */
    private fun decode(f: File): Image = runCatching { Image.makeFromEncoded(f.readBytes()) }.getOrElse {
        val out = File.createTempFile("foldnotes", ".png")
        try { ProcessBuilder("sips", "-s", "format", "png", f.path, "--out", out.path).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor(); Image.makeFromEncoded(out.readBytes()) } finally { out.delete() }
    }

    suspend fun importImage(uri: Uri): Pair<String, Float>? = withContext(Dispatchers.IO) {
        runCatching {
            val src = decode(uri.file)
            val m = maxOf(src.width, src.height)
            val img = if (m <= 1800) src else {
                val w = (src.width * 1800L / m).toInt().coerceAtLeast(1); val h = (src.height * 1800L / m).toInt().coerceAtLeast(1)
                Surface.makeRasterN32Premul(w, h).let { s ->
                    s.canvas.drawImageRect(src, Rect.makeWH(src.width.toFloat(), src.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()), SamplingMode.MITCHELL, null, true)
                    s.makeImageSnapshot()
                }
            }
            store(img, src.imageInfo.colorAlphaType == ColorAlphaType.OPAQUE) to img.height.toFloat() / img.width
        }.getOrNull()
    }

    suspend fun importPdf(uri: Uri, onPage: suspend (String, Float, Int, Int) -> Unit): Int = withContext(Dispatchers.IO) {
        var n = 0
        Loader.loadPDF(uri.file).use { pdf ->
            val r = PDFRenderer(pdf)
            for (i in 0 until pdf.numberOfPages) {
                val box = pdf.getPage(i).cropBox
                val turned = pdf.getPage(i).rotation % 180 != 0
                val b = r.renderImage(i, 1500f / if (turned) box.height else box.width, ImageType.RGB)
                val name = UUID.randomUUID().toString() + ".jpg"
                val w = javax.imageio.ImageIO.getImageWritersByFormatName("jpg").next()
                file(name).delete()
                javax.imageio.ImageIO.createImageOutputStream(file(name)).use { o ->
                    w.output = o
                    w.write(null, javax.imageio.IIOImage(b, null, null), w.defaultWriteParam.apply { compressionMode = javax.imageio.ImageWriteParam.MODE_EXPLICIT; compressionQuality = 0.9f })
                }
                w.dispose()
                withContext(Dispatchers.Main) { onPage(name, b.height.toFloat() / b.width, i + 1, pdf.numberOfPages) }
                n++
            }
        }
        n
    }
}
