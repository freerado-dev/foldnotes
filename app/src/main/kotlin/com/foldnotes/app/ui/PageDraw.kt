package com.foldnotes.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.PageItem
import kotlin.math.roundToInt

val STICKY_COLORS = listOf(0xFFFFE98A.toInt(), 0xFFFFC9D6.toInt(), 0xFFBFE8C5.toInt(), 0xFFBFDDF8.toInt(), 0xFFFFD3A6.toInt(), 0xFFDCCBF5.toInt())

val STICKERS = listOf(
    "⭐", "❤️", "✅", "❌", "❗", "❓", "💡", "📌", "🔥", "🎯", "⏰", "📅", "📎", "✏️", "📖", "🎓", "🏆", "💰", "📈", "📉",
    "🏠", "🚗", "✈️", "🗺️", "🛒", "🍎", "🥦", "🍕", "☕", "🍰", "🏃", "🚴", "🏋️", "💧", "💊", "😀", "😍", "🤔", "😴", "😢",
    "😡", "🎉", "🎁", "🎂", "🎵", "📷", "🌞", "🌧️", "❄️", "🌙", "🌸", "🍀", "🌲", "🐶", "🐱", "🦋", "➡️", "⬅️", "⬆️", "⬇️",
)

fun DrawScope.drawBackground(img: ImageBitmap, ratio: Float) =
    drawImage(img, dstOffset = IntOffset.Zero, dstSize = IntSize(Page.W.toInt(), (Page.W * ratio).roundToInt()), filterQuality = FilterQuality.Medium)

fun DrawScope.drawItem(i: PageItem, image: (String) -> ImageBitmap?) {
    when (i.kind) {
        ItemKind.IMAGE -> {
            val img = image(i.data)
            if (img == null) drawRect(Color(0x22000000), Offset(i.x, i.y), Size(i.w, i.h))
            else drawImage(img, dstOffset = IntOffset(i.x.roundToInt(), i.y.roundToInt()), dstSize = IntSize(i.w.roundToInt().coerceAtLeast(1), i.h.roundToInt().coerceAtLeast(1)), filterQuality = FilterQuality.Medium)
        }
        ItemKind.STICKY -> {
            for (k in 3 downTo 1) drawRoundRect(Color.Black.copy(alpha = 0.05f), Offset(i.x + k * 1.5f, i.y + k * 3f), Size(i.w, i.h), CornerRadius(8f, 8f))
            drawRoundRect(Color(i.color), Offset(i.x, i.y), Size(i.w, i.h), CornerRadius(6f, 6f))
            drawRect(Color.Black.copy(alpha = 0.045f), Offset(i.x, i.y), Size(i.w, 30f))
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2A2A.toInt(); textSize = 30f; typeface = Typeface.SANS_SERIF }
            val l = StaticLayout.Builder.obtain(i.data, 0, i.data.length, tp, (i.w - 32f).toInt().coerceAtLeast(20)).setIncludePad(false).build()
            val c = drawContext.canvas.nativeCanvas
            c.save(); c.clipRect(i.x, i.y, i.x + i.w, i.y + i.h); c.translate(i.x + 16f, i.y + 44f); l.draw(c); c.restore()
        }
        ItemKind.STICKER -> {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = minOf(i.w, i.h) * 0.82f; textAlign = Paint.Align.CENTER }
            val fm = p.fontMetrics
            drawContext.canvas.nativeCanvas.drawText(i.data, i.x + i.w / 2, i.y + i.h / 2 - (fm.ascent + fm.descent) / 2, p)
        }
    }
}
