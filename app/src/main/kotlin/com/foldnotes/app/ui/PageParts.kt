package com.foldnotes.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.Clip
import com.foldnotes.app.data.Media
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.PageItem
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.TextBlock
import com.foldnotes.app.model.snapToRow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
private fun MiniButton(icon: ImageVector, label: String, tint: Color = C.Ink, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun MiniBar(modifier: Modifier, content: @Composable () -> Unit) {
    Row(modifier.shadow(6.dp, CircleShape).clip(CircleShape).background(C.Card).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

/** Touch frame of a picture, sticky note or sticker: tap to pick, drag to move, corner to resize. */
@Composable
fun ItemFrame(
    item: PageItem, k: Float, picked: Boolean, moving: MutableState<PageItem?>,
    onPick: () -> Unit, onChange: (PageItem) -> Unit, onDelete: () -> Unit, onFront: () -> Unit, onEdit: (() -> Unit)?,
) {
    val density = LocalDensity.current
    val now = rememberUpdatedState(item)
    val change = rememberUpdatedState(onChange)
    val i = moving.value?.takeIf { it.id == item.id } ?: item
    fun dp(v: Float) = with(density) { (v * k).toDp() }
    val base = Modifier.offset { IntOffset((i.x * k).roundToInt(), (i.y * k).roundToInt()) }.size(dp(i.w), dp(i.h))
    if (!picked) { Box(base.pointerInput(item.id) { detectTapGestures(onTap = { onPick() }) }); return }
    Box(
        base.border(2.dp, C.Accent, RoundedCornerShape(4.dp)).pointerInput(item.id, k) {
            detectDragGestures(
                onDragStart = { moving.value = now.value },
                onDrag = { ch, d -> ch.consume(); moving.value = moving.value?.let { it.copy(x = (it.x + d.x / k).coerceIn(-it.w / 2, Page.W - it.w / 2), y = (it.y + d.y / k).coerceAtLeast(0f)) } },
                onDragEnd = { moving.value?.let { change.value(it) }; moving.value = null },
                onDragCancel = { moving.value = null },
            )
        }
    )
    Box(
        Modifier.offset { IntOffset(((i.x + i.w) * k - 15.dp.toPx()).roundToInt(), ((i.y + i.h) * k - 15.dp.toPx()).roundToInt()) }
            .size(30.dp).padding(5.dp).clip(CircleShape).background(C.Accent).border(2.dp, Color.White, CircleShape)
            .pointerInput(item.id, k) {
                detectDragGestures(
                    onDragStart = { moving.value = now.value },
                    onDrag = { ch, d ->
                        ch.consume()
                        moving.value = moving.value?.let {
                            val w = (it.w + d.x / k).coerceIn(50f, Page.W * 1.2f)
                            if (it.kind == ItemKind.STICKY) it.copy(w = w, h = (it.h + d.y / k).coerceAtLeast(70f)) else it.copy(w = w, h = w * it.h / it.w)
                        }
                    },
                    onDragEnd = { moving.value?.let { change.value(it) }; moving.value = null },
                    onDragCancel = { moving.value = null },
                )
            }
    )
    val above = i.y * k > with(density) { 60.dp.toPx() }
    MiniBar(Modifier.offset { IntOffset((i.x * k).coerceIn(4f, (Page.W * k - 180.dp.toPx()).coerceAtLeast(4f)).roundToInt(), if (above) (i.y * k - 48.dp.toPx()).roundToInt() else ((i.y + i.h) * k + 20.dp.toPx()).roundToInt()) }) {
        if (onEdit != null) MiniButton(Icons.Default.Edit, "Upraviť text", onClick = onEdit)
        MiniButton(Icons.Default.FlipToFront, "Dať navrch", onClick = onFront)
        MiniButton(Icons.Default.Delete, "Odstrániť", C.Danger, onDelete)
    }
}

@Composable
fun StickyDialog(item: PageItem, onDismiss: () -> Unit, onSave: (PageItem) -> Unit) {
    var text by remember { mutableStateOf(item.data) }
    var color by remember { mutableIntStateOf(item.color) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { onSave(item.copy(data = text, color = color)) }) { Text("Uložiť") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
        title = { Text("Lístok", fontFamily = FontFamily.Serif) },
        text = {
            Column {
                BasicTextField(
                    text, { text = it }, textStyle = TextStyle(fontSize = 17.sp, color = Color(0xFF2A2A2A)), cursorBrush = SolidColor(C.Accent),
                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp)).background(Color(color)).padding(12.dp),
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STICKY_COLORS.forEach { c -> Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (c == color) 3.dp else 1.dp, if (c == color) C.Ink else C.Line, CircleShape).clickable { color = c }) }
                }
            }
        },
    )
}

/** Transparent ruler: drag the middle to move it, the ends to rotate it. Double tap lays it flat. */
@Composable
fun Ruler(pen: PenState, k: Float) {
    val density = LocalDensity.current
    val len = PenState.RULER_LEN; val w = PenState.RULER_W
    fun dp(v: Float) = with(density) { (v * k).toDp() }
    Box(
        Modifier.offset { IntOffset(((pen.rulerX - len / 2) * k).roundToInt(), ((pen.rulerY - w / 2) * k).roundToInt()) }
            .size(dp(len), dp(w))
            .graphicsLayer { rotationZ = pen.rulerAngle }
            .pointerInput(k) { detectTapGestures(onDoubleTap = { pen.rulerAngle = 0f }) }
            .pointerInput(k) {
                var rotating = false; var grab = 0.0
                fun local(o: Offset) = Math.toDegrees(atan2((o.y - size.height / 2).toDouble(), (o.x - size.width / 2).toDouble()))
                detectDragGestures(
                    onDragStart = { o -> rotating = abs(o.x - size.width / 2) > size.width * 0.27f; grab = local(o) },
                    onDrag = { ch, d ->
                        ch.consume()
                        if (rotating) {
                            var a = pen.rulerAngle + (local(ch.position) - grab).toFloat()
                            while (a > 180) a -= 360; while (a < -180) a += 360
                            val near = (a / 15).roundToInt() * 15f
                            pen.rulerAngle = if (abs(a - near) < 1.2f) near else a
                        } else {
                            val r = Math.toRadians(pen.rulerAngle.toDouble()); val c = cos(r).toFloat(); val s = sin(r).toFloat()
                            pen.rulerX = (pen.rulerX + (d.x * c - d.y * s) / k).coerceIn(0f, Page.W)
                            pen.rulerY = (pen.rulerY + (d.x * s + d.y * c) / k).coerceAtLeast(0f)
                        }
                    },
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(Color(0xCCDDE6F2), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
            drawRoundRect(Color(0xFF7288AC), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f), style = DStroke(2f))
            var i = 0; val step = size.width / 86f
            while (i <= 86) { val l = size.height * if (i % 10 == 0) 0.3f else if (i % 5 == 0) 0.22f else 0.14f; val x = i * step; drawLine(Color(0xFF4A5B78), Offset(x, 0f), Offset(x, l), 1.4f); drawLine(Color(0xFF4A5B78), Offset(x, size.height), Offset(x, size.height - l), 1.4f); i++ }
        }
        val shown = ((-pen.rulerAngle.roundToInt()) % 180 + 180) % 180
        Text("$shown°", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E3D57), modifier = Modifier.align(Alignment.Center))
    }
}

/** Frame around the lasso selection with its own small menu. */
@Composable
fun SelectionOverlay(
    note: Note, sel: Selection, pen: PenState, k: Float, media: Media,
    onUpdate: (String?, (Note) -> Note) -> Unit,
    onClip: (Clip) -> Unit,
    recognize: (suspend (List<Stroke>, String) -> String?)?,
    reselect: (Note, Set<Stroke>, Set<Long>, Set<Long>) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var colors by remember { mutableStateOf(false) }
    val n0 = rememberUpdatedState(note)

    fun apply(dx: Float, dy: Float, scale: Float, color: Int? = null) {
        val map = sel.strokes.associateWith { it.transformed(dx, dy, scale, sel.x0, sel.y0, color ?: it.color) }
        fun change(n: Note) = n.copy(
            strokes = n.strokes.map { map[it] ?: it },
            texts = n.texts.map { t -> if (t.id !in sel.texts) t else { val x = (sel.x0 + (t.x - sel.x0) * scale + dx).coerceIn(10f, Page.W - 120f); t.copy(x = x, y = snapToRow(sel.y0 + (t.y - sel.y0) * scale + dy + Page.LINE / 2).coerceAtLeast(Page.TOP - Page.LINE), w = Page.W - x - 110f) } },
            items = n.items.map { i -> if (i.id !in sel.items) i else i.copy(x = sel.x0 + (i.x - sel.x0) * scale + dx, y = sel.y0 + (i.y - sel.y0) * scale + dy, w = i.w * scale, h = i.h * scale) },
        )
        val after = change(n0.value)
        onUpdate(null) { after.copy(name = it.name) }
        reselect(after, map.values.toSet(), sel.texts, sel.items)
    }
    fun clip() = Clip(note.strokes.filter { it in sel.strokes }, note.texts.filter { it.id in sel.texts }, note.items.filter { it.id in sel.items })
    fun remove() { onUpdate(null) { n -> n.copy(strokes = n.strokes.filterNot { it in sel.strokes }, texts = n.texts.filterNot { it.id in sel.texts }, items = n.items.filterNot { it.id in sel.items }) }; pen.selection = null }

    // The selected parts follow the finger.
    Canvas(Modifier.fillMaxSize()) {
        scale(k, pivot = Offset.Zero) {
            val s = pen.selScale
            for (i in note.items) if (i.id in sel.items) drawItem(i.copy(x = sel.x0 + (i.x - sel.x0) * s + pen.selDx, y = sel.y0 + (i.y - sel.y0) * s + pen.selDy, w = i.w * s, h = i.h * s), media::image)
            for (st in note.strokes) if (st in sel.strokes) drawInk(if (s == 1f && pen.selDx == 0f && pen.selDy == 0f) st else st.transformed(pen.selDx, pen.selDy, s, sel.x0, sel.y0), note.pageColor)
        }
    }

    val pad = 14f
    val left = sel.x0 + pen.selDx - pad; val top = sel.y0 + pen.selDy - pad
    val w = (sel.x1 - sel.x0) * pen.selScale + 2 * pad; val h = (sel.y1 - sel.y0) * pen.selScale + 2 * pad
    fun dp(v: Float) = with(density) { (v * k).toDp() }
    Box(
        Modifier.offset { IntOffset((left * k).roundToInt(), (top * k).roundToInt()) }.size(dp(w), dp(h))
            .pointerInput(sel, k) {
                detectDragGestures(
                    onDrag = { ch, d -> ch.consume(); pen.selDx += d.x / k; pen.selDy += d.y / k },
                    onDragEnd = { apply(pen.selDx, pen.selDy, 1f) },
                    onDragCancel = { pen.selDx = 0f; pen.selDy = 0f },
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(C.Accent.copy(alpha = 0.06f))
            drawRect(C.Accent, size = Size(size.width, size.height), style = DStroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
        }
    }
    Box(
        Modifier.offset { IntOffset(((left + w) * k - 16.dp.toPx()).roundToInt(), ((top + h) * k - 16.dp.toPx()).roundToInt()) }.size(32.dp).padding(6.dp)
            .clip(CircleShape).background(C.Accent).border(2.dp, Color.White, CircleShape)
            .pointerInput(sel, k) {
                val bw = (sel.x1 - sel.x0).coerceAtLeast(20f); val bh = (sel.y1 - sel.y0).coerceAtLeast(20f)
                detectDragGestures(
                    onDrag = { ch, d -> ch.consume(); pen.selScale = (pen.selScale + (d.x / k / bw + d.y / k / bh) / 2).coerceIn(0.2f, 6f) },
                    onDragEnd = { apply(0f, 0f, pen.selScale) },
                    onDragCancel = { pen.selScale = 1f },
                )
            }
    )
    val above = top * k > with(density) { 60.dp.toPx() }
    val barW = 300.dp
    Column(
        Modifier.offset {
            IntOffset(((left + w / 2) * k - barW.toPx() / 2).coerceIn(4f, (Page.W * k - barW.toPx() - 4f).coerceAtLeast(4f)).roundToInt(), if (above) (top * k - (if (colors) 104 else 52).dp.toPx()).roundToInt() else ((top + h) * k + 22.dp.toPx()).roundToInt())
        }
    ) {
        if (colors) MiniBar(Modifier.padding(bottom = 6.dp)) {
            Row(Modifier.size(barW - 12.dp, 44.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (INKS.map { it.color } + pen.settings.myColors.value).forEach { c -> Box(Modifier.size(28.dp).clip(CircleShape).background(Color(c)).border(1.dp, C.Line, CircleShape).clickable { colors = false; apply(0f, 0f, 1f, c) }) }
            }
        }
        MiniBar(Modifier) {
            if (sel.strokes.isNotEmpty()) {
                MiniButton(Icons.Default.Palette, "Zmeniť farbu") { colors = !colors }
                if (recognize != null) MiniButton(Icons.Default.TextFields, "Previesť na text") {
                    scope.launch {
                        val ink = note.strokes.filter { it in sel.strokes && it.tool.isInk && it.count > 1 }
                        val t = if (ink.isEmpty()) null else recognize(ink, "")
                        if (!t.isNullOrBlank()) {
                            val x = sel.x0.coerceIn(24f, Page.W - 160f)
                            onUpdate(null) { n -> n.copy(strokes = n.strokes.filterNot { it in sel.strokes }, texts = n.texts + TextBlock(System.currentTimeMillis(), x, snapToRow(sel.y0 + Page.LINE / 2).coerceAtLeast(Page.TOP - Page.LINE), Page.W - x - 110f, t)) }
                            pen.selection = null
                        }
                    }
                }
            }
            MiniButton(Icons.Default.ContentCopy, "Kopírovať") { onClip(clip()); pen.selection = null }
            MiniButton(Icons.Default.ContentCut, "Vystrihnúť") { onClip(clip()); remove() }
            MiniButton(Icons.Default.LibraryAdd, "Duplikovať") { val (after, s) = n0.value.paste(clip()); onUpdate(null) { after }; pen.selection = s }
            MiniButton(Icons.Default.Delete, "Vymazať", C.Danger) { remove() }
        }
    }
}
