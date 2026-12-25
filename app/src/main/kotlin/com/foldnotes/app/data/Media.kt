package com.foldnotes.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Pictures and recordings used in notes. Files live in app storage, notes only keep the file name. */
class Media(private val ctx: Context, private val scope: CoroutineScope) {
    val dir = File(ctx.filesDir, "media").apply { mkdirs() }
    fun file(name: String) = File(dir, name)

    private val cache = object : LruCache<String, ImageBitmap>(110 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height / 256
    }
    private val loading = HashSet<String>()
    /** Read while drawing, so the page redraws once a picture has been loaded. */
    private val loaded = mutableIntStateOf(0)

    /** New files came from another device; pages that miss a picture try again. */
    fun arrived() { loaded.intValue++ }

    /** Returns the picture or null while it loads in the background. */
    fun image(name: String): ImageBitmap? {
        loaded.intValue
        cache.get(name)?.let { return it }
        if (loading.add(name)) scope.launch {
            val b = withContext(Dispatchers.IO) { imageNow(name) }
            loading.remove(name)
            if (b != null) loaded.intValue++
        }
        return null
    }

    fun imageNow(name: String): ImageBitmap? = cache.get(name)
        ?: runCatching { BitmapFactory.decodeFile(file(name).path)?.asImageBitmap() }.getOrNull()?.also { cache.put(name, it) }

    private fun store(b: Bitmap, photo: Boolean): String {
        val name = UUID.randomUUID().toString() + if (photo) ".jpg" else ".png"
        file(name).outputStream().use { b.compress(if (photo) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 90, it) }
        return name
    }

    /** Copies a picture into the app, scaled down to a sensible size. Returns name and height / width. */
    suspend fun importImage(uri: Uri): Pair<String, Float>? = withContext(Dispatchers.IO) {
        runCatching {
            val b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val m = maxOf(info.size.width, info.size.height)
                if (m > 1800) d.setTargetSize((info.size.width * 1800L / m).toInt().coerceAtLeast(1), (info.size.height * 1800L / m).toInt().coerceAtLeast(1))
            }
            store(b, !b.hasAlpha()) to b.height.toFloat() / b.width
        }.getOrNull()
    }

    /** Renders every PDF page to a picture; [onPage] gets file name, height / width, page number and page count. */
    suspend fun importPdf(uri: Uri, onPage: suspend (String, Float, Int, Int) -> Unit): Int = withContext(Dispatchers.IO) {
        var n = 0
        ctx.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
            PdfRenderer(fd).use { pdf ->
                for (i in 0 until pdf.pageCount) {
                    val (b, ratio) = pdf.openPage(i).use { p ->
                        val w = 1500; val h = (w.toLong() * p.height / p.width).toInt().coerceIn(1, 6000)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp to h.toFloat() / w
                    }
                    val name = store(b, true)
                    b.recycle()
                    withContext(Dispatchers.Main) { onPage(name, ratio, i + 1, pdf.pageCount) }
                    n++
                }
            }
        }
        n
    }
}
