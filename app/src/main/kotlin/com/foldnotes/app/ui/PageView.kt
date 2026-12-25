@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.foldnotes.app.ui

import android.graphics.Typeface
import android.os.SystemClock
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import com.foldnotes.app.model.HandLayout
import com.foldnotes.app.model.Paper
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import com.foldnotes.app.Clip
import com.foldnotes.app.data.Media
import com.foldnotes.app.model.AudioClip
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.PageItem
import com.foldnotes.app.model.Shapes
import com.foldnotes.app.model.SmartText
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.unit.sp
import com.foldnotes.app.font.HandFont
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.TextBlock
import com.foldnotes.app.model.Tool
import com.foldnotes.app.model.snapToRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Growable buffer for the stroke being drawn right now. */
private class LiveInk {
    var xs = FloatArray(512); var ys = FloatArray(512); var ps = FloatArray(512)
    var n = 0
    val tick = mutableIntStateOf(0)
    var cursor: Offset? = null
    fun add(x: Float, y: Float, p: Float) {
        if (n > 0 && abs(xs[n - 1] - x) < 0.4f && abs(ys[n - 1] - y) < 0.4f) return
        if (n == xs.size) { xs = xs.copyOf(n * 2); ys = ys.copyOf(n * 2); ps = ps.copyOf(n * 2) }
        xs[n] = x; ys[n] = y; ps[n] = p; n++
    }
    fun set(x: FloatArray, y: FloatArray, p: Float) { n = 0; for (i in x.indices) { if (n == xs.size) { xs = xs.copyOf(n * 2); ys = ys.copyOf(n * 2); ps = ps.copyOf(n * 2) }; xs[n] = x[i]; ys[n] = y[i]; ps[n] = p; n++ } }
    fun bump() { tick.intValue++ }
    fun clear() { n = 0; cursor = null; bump() }
}

/** Fits a Page.W x Page.H sheet into the given box (used for small previews). */
fun pageScale(maxWpx: Float, maxHpx: Float): Float = minOf(maxWpx / Page.W, maxHpx / Page.H)

private val dateFmt = DateTimeFormatter.ofPattern("EEEE d. M., H:mm", Locale.forLanguageTag("sk"))
fun formatDate(ms: Long): String = dateFmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/** Audio replay: ink of [clip] drawn after [until] is still faint. */
class Replay(val clip: AudioClip, val until: Long)

private fun Note.selectionOf(strokes: Set<Stroke>, textIds: Set<Long>, itemIds: Set<Long>): Selection {
    var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
    fun grow(a: Float, b: Float, c: Float, d: Float) { x0 = minOf(x0, a); y0 = minOf(y0, b); x1 = maxOf(x1, c); y1 = maxOf(y1, d) }
    for (s in strokes) { val p = s.size / 2; grow(s.minX - p, s.minY - p, s.maxX + p, s.maxY + p) }
    for (t in texts) if (t.id in textIds) textBox(t).let { grow(it[0], it[1], it[2], it[3]) }
    for (i in items) if (i.id in itemIds) grow(i.x, i.y, i.x + i.w, i.y + i.h)
    return Selection(id, strokes, textIds, itemIds, x0, y0, x1, y1)
}

/** Approximate box around a text block. */
private fun Note.textBox(t: TextBlock): FloatArray {
    val lines = t.text.split('\n')
    val w = (lines.maxOf { it.length } * Page.LINE * textSize.factor * 0.5f).coerceIn(40f, t.w)
    return floatArrayOf(t.x, t.y, t.x + w, t.y + lines.size * Page.LINE)
}

private const val HOLD_MS = 420L

/** The word being written by hand: its ink is read again whenever more letters are added. */
private class HandSession(val block: Long, val start: Int, val text: String, val ink: List<Stroke>, val at: Long) { val end get() = start + text.length }

/** Lines of all text blocks as they are laid out on the page, in page units. */
fun Note.visibleLines(face: Typeface, scale: Float): List<HandLayout.Line> {
    val tp = TextPaint().apply { typeface = face; textSize = Page.LINE * textSize_ * scale }
    return texts.filter { it.text.isNotEmpty() }.flatMap { b ->
        val l = StaticLayout.Builder.obtain(b.text, 0, b.text.length, tp, b.w.toInt().coerceAtLeast(50)).setIncludePad(false).build()
        (0 until l.lineCount).map { i ->
            var e = l.getLineEnd(i); if (e > 0 && e <= b.text.length && e > l.getLineStart(i) && b.text[e - 1] == '\n') e--
            HandLayout.Line(b.id, b.y + i * Page.LINE, b.x, b.x + l.getLineWidth(i), e, i == l.lineCount - 1)
        }
    }
}
private val Note.textSize_ get() = textSize.factor

/** What lies under a finger: ink, the inside of a closed shape, a picture or text. */
fun Note.thingAt(x: Float, y: Float, texts: Boolean): Selection? {
    val ink = strokes.lastOrNull { it.hit(x, y, 18f) } ?: strokes.lastOrNull { s ->
        s.tool.isInk && s.count > 12 && hypot(s.xs[0] - s.xs[s.count - 1], s.ys[0] - s.ys[s.count - 1]) < 14f && Shapes.inside(x, y, s.xs, s.ys)
    }
    if (ink != null) return selectionOf(setOf(ink), emptySet(), emptySet())
    items.lastOrNull { x in it.x..(it.x + it.w) && y in it.y..(it.y + it.h) }?.let { return selectionOf(emptySet(), emptySet(), setOf(it.id)) }
    if (texts) this.texts.lastOrNull { t -> t.text.isNotBlank() && textBox(t).let { x in it[0]..it[2] && y in it[1]..it[3] } }?.let { return selectionOf(emptySet(), setOf(it.id), emptySet()) }
    return null
}

/** The note after moving, scaling or recolouring a selection, and the selection on its new place. */
fun Note.moved(sel: Selection, dx: Float, dy: Float, scale: Float = 1f, color: Int? = null): Pair<Note, Selection> {
    val map = sel.strokes.associateWith { it.transformed(dx, dy, scale, sel.x0, sel.y0, color ?: it.color) }
    val n = copy(
        strokes = strokes.map { map[it] ?: it },
        texts = texts.map { t -> if (t.id !in sel.texts) t else { val x = (sel.x0 + (t.x - sel.x0) * scale + dx).coerceIn(10f, Page.W - 120f); t.copy(x = x, y = snapToRow(sel.y0 + (t.y - sel.y0) * scale + dy + Page.LINE / 2).coerceAtLeast(Page.TOP - Page.LINE), w = Page.W - x - 110f) } },
        items = items.map { i -> if (i.id !in sel.items) i else i.copy(x = sel.x0 + (i.x - sel.x0) * scale + dx, y = sel.y0 + (i.y - sel.y0) * scale + dy, w = i.w * scale, h = i.h * scale) },
    )
    return n to n.selectionOf(map.values.toSet(), sel.texts, sel.items)
}

/** After a long press the same finger keeps dragging the picked thing until it is lifted. */
private suspend fun AwaitPointerEventScope.dragPicked(t: Selection, id: PointerId, pen: PenState, k: Float, done: (Float, Float) -> Unit) {
    pen.selDx = 0f; pen.selDy = 0f; pen.selScale = 1f
    pen.selection = t
    try {
        while (true) {
            val ch = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
            val d = ch.positionChange()
            ch.consume()
            pen.selDx += d.x / k; pen.selDy += d.y / k
            if (!ch.pressed) break
        }
        if (hypot(pen.selDx, pen.selDy) > 3f) done(pen.selDx, pen.selDy)
    } finally { pen.selDx = 0f; pen.selDy = 0f }
}

fun Note.selectAll() = selectionOf(strokes.toSet(), texts.map { it.id }.toSet(), items.map { it.id }.toSet())

/** Puts a copy of [clip] on the page, a little lower than the original, and returns the new note with its selection. */
fun Note.paste(clip: Clip, shift: Float = 40f): Pair<Note, Selection> {
    val now = System.nanoTime()
    val st = clip.strokes.map { it.transformed(shift, shift) }
    val tx = clip.texts.mapIndexed { i, t -> t.copy(id = now + i, x = t.x + shift, y = snapToRow(t.y + Page.LINE)) }
    val it2 = clip.items.mapIndexed { i, t -> t.copy(id = now + 5000 + i, x = t.x + shift, y = t.y + shift) }
    val n = copy(strokes = strokes + st, texts = texts + tx, items = items + it2)
    return n to n.selectionOf(st.toSet(), tx.map { it.id }.toSet(), it2.map { it.id }.toSet())
}

/** Colours the smart text styles; the characters themselves stay in the text, only dimmed. */
fun styled(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    for (r in SmartText.spans(text)) addStyle(
        when (r.look) {
            SmartText.Look.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
            SmartText.Look.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
            SmartText.Look.HIGHLIGHT -> SpanStyle(background = Color(0x88FFE14D))
            SmartText.Look.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            SmartText.Look.DONE -> SpanStyle(textDecoration = TextDecoration.LineThrough, color = Color(0xFF8C8880))
            SmartText.Look.MARK -> SpanStyle(color = Color(0x408C8880))
        }, r.start, r.end,
    )
}

/**
 * One notebook page. [interactive] = false renders a static copy (used while a page is turning).
 * [onCaret] reports the caret bottom in root pixels so the book can lift itself above the keyboard.
 */
@Composable
fun PageView(
    note: Note,
    font: HandFont,
    mode: Mode,
    pen: PenState,
    media: Media,
    fingerWithStylus: Boolean,
    interactive: Boolean,
    focusBlock: MutableState<Long?>,
    onUpdate: (coalesceKey: String?, (Note) -> Note) -> Unit,
    onCaret: (Float?) -> Unit,
    modifier: Modifier = Modifier,
    pageLabel: String? = null,
    recognize: (suspend (List<Stroke>, String) -> String?)? = null,
    replay: Replay? = null,
    onSeek: (Long) -> Unit = {},
    onClip: (Clip) -> Unit = {},
    onTouched: () -> Unit = {},
    /** Tap (false) or long press (true) on the ribbon; null = it can't be touched now. */
    onMark: ((Boolean) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        val set = pen.settings
        val showDate by set.showDate.flow.collectAsState()
        val showNumbers by set.showNumbers.flow.collectAsState()
        val styles by set.textStyles.flow.collectAsState()
        // The sheet always fills the full width; it grows (and scrolls) downwards when the content is longer.
        val k = with(density) { maxWidth.toPx() / Page.W }
        val viewH = with(density) { maxHeight.toPx() } / k
        val pageH = maxOf(viewH, note.contentBottom + 3 * Page.LINE, note.minHeight, if (note.paper.isForm) Page.H else 0f)
        val hDp = with(density) { (pageH * k).toDp() }
        val focusManager = LocalFocusManager.current
        val haptic = LocalHapticFeedback.current
        /** Strokes shown instead of the note's own while the eraser is moving. */
        val erasing = remember(note.id) { mutableStateOf<List<Stroke>?>(null) }
        val live = remember { LiveInk() }
        val laser = remember { mutableStateListOf<Pair<Stroke, Long>>() }
        val frame = remember { mutableLongStateOf(0L) }
        val current = rememberUpdatedState(note)
        val upd = rememberUpdatedState(onUpdate)
        val touched = rememberUpdatedState(onTouched)
        val scroll = rememberScrollState()
        val pending = remember(note.id) { mutableStateListOf<Stroke>() }
        var penDown by remember(note.id) { mutableStateOf(false) }
        val session = remember(note.id) { mutableStateOf<HandSession?>(null) }
        val ctx = LocalContext.current
        val face = remember(font) { font.typeface(ctx) }
        var recognizing by remember { mutableStateOf(false) }
        val pickedItem = remember(note.id) { mutableStateOf<Long?>(null) }
        /** The placed picture or note as it is being dragged. */
        val movingItem = remember(note.id) { mutableStateOf<PageItem?>(null) }
        var editSticky by remember(note.id) { mutableStateOf<PageItem?>(null) }
        val sel = pen.selection?.takeIf { it.noteId == note.id && interactive }

        if (interactive) DisposableEffect(note.id) { pen.scrollers[note.id] = scroll; onDispose { if (pen.scrollers[note.id] === scroll) pen.scrollers.remove(note.id) } }
        LaunchedEffect(mode) { pickedItem.value = null; pen.selection = null; session.value = null }
        LaunchedEffect(laser.size) {
            while (laser.isNotEmpty()) { withFrameMillis { }; frame.longValue = SystemClock.uptimeMillis(); laser.removeAll { frame.longValue - it.second > 1400 } }
        }

        // Handwriting → text. Nothing happens while the finger is down; after a pause the new ink is joined
        // with the word written just before it, read again as a whole and typed in the note's font.
        if (recognize != null) LaunchedEffect(pending.size, penDown) {
            if (pending.isEmpty() || penDown) return@LaunchedEffect
            delay(set.hwDelay.value.toLong())
            val batch = pending.toList()
            val n0 = current.value
            val lines = n0.visibleLines(face, font.scale)
            val s = session.value?.takeIf { s -> SystemClock.uptimeMillis() - s.at < 60_000 && n0.texts.any { it.id == s.block && it.text.length >= s.end && it.text.substring(s.start, s.end) == s.text } }
            val recent = s?.let { x -> lines.firstOrNull { it.block == x.block && it.end >= x.end } }
            val x0 = batch.minOf { it.minX }
            val place = HandLayout.place(lines, x0, batch.minOf { it.minY }, batch.maxOf { it.maxX }, batch.maxOf { it.maxY }, recent, s?.ink?.maxOf { it.maxX } ?: 0f, note.paper == Paper.LINED || note.paper == Paper.LINED_NARROW || note.paper == Paper.LEGAL)
            if (place is HandLayout.Place.Ignore) { pending.removeAll(batch); return@LaunchedEffect }
            val joins = place is HandLayout.Place.Append && s != null && place.line === recent && place.line.end == s.end && s.ink.size + batch.size <= 90
            val ink = if (joins) HandLayout.join(s!!.ink, batch, recent!!.right) else batch
            val line = when (place) { is HandLayout.Place.Append -> place.line; is HandLayout.Place.Below -> place.line; else -> null }
            val old = line?.let { l -> n0.texts.first { it.id == l.block }.text } ?: ""
            val from = when { joins -> s!!.start; place is HandLayout.Place.Append -> place.line.end; else -> old.length }
            val to = if (joins) s!!.end else from
            recognizing = true
            var read = try { recognize(ink, if (place is HandLayout.Place.Append) old.substring(0, from) else "") } finally { recognizing = false }
            pending.removeAll(batch)
            if (read.isNullOrBlank()) {
                // Recognition unavailable: keep what was written as a drawing.
                upd.value(null) { n -> n.copy(strokes = n.strokes + batch) }
                return@LaunchedEffect
            }
            read = read.trim()
            // A sum written by hand gets its result too.
            if (set.smartSums.value && read.endsWith("=")) SmartText.result(old.substring(0, from).substringAfterLast('\n') + " " + read.dropLast(1))?.let { r -> read = "$read $r" }
            val word = read!!
            when (place) {
                is HandLayout.Place.New -> {
                    val id = System.currentTimeMillis()
                    upd.value(null) { n -> n.copy(texts = n.texts + TextBlock(id, place.x, place.y, Page.W - place.x - 110f, word)) }
                    session.value = HandSession(id, 0, word, ink, SystemClock.uptimeMillis())
                }
                else -> {
                    val id = line!!.block
                    val sep = when {
                        place is HandLayout.Place.Below -> "\n"
                        joins || old.isEmpty() || old.getOrNull(from - 1)?.isWhitespace() == true || x0 - line.right < Page.LINE * 0.2f -> ""
                        else -> " "
                    }
                    upd.value(null) { n -> n.copy(texts = n.texts.map { if (it.id != id || it.text != old) it else it.copy(text = old.substring(0, from) + sep + word + old.substring(to)) }) }
                    session.value = HandSession(id, from + sep.length, word, ink, SystemClock.uptimeMillis())
                }
            }
        }

        Box(Modifier.fillMaxSize().verticalScroll(scroll, enabled = interactive && pageH > viewH + 1f)) {
        Box(Modifier.fillMaxWidth().height(hDp)) {
            // Paper + finished strokes. In text mode this layer also takes taps and page swipes.
            val tapModifier = if (interactive && mode == Mode.TEXT) Modifier.pointerInput(note.id, k, pageH) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dx = 0f; var dy = 0f
                    var multi = false
                    val hadSelection = pen.selection != null
                    pen.selection = null
                    while (true) {
                        val ev = withTimeoutOrNull(60) { awaitPointerEvent() }
                        if (ev == null) {
                            // Holding a finger on a drawing picks it up.
                            if (!multi && !hadSelection && hypot(dx, dy) < slop && SystemClock.uptimeMillis() - down.uptimeMillis > HOLD_MS) {
                                val t = current.value.thingAt(down.position.x / k, down.position.y / k, texts = false) ?: continue
                                focusManager.clearFocus(); haptic.performHapticFeedback(HapticFeedbackType.LongPress); touched.value()
                                dragPicked(t, down.id, pen, k) { dx1, dy1 -> val (n, s2) = current.value.moved(t, dx1, dy1); upd.value(null) { n }; pen.selection = s2 }
                                return@awaitEachGesture
                            }
                            continue
                        }
                        if (ev.changes.size > 1) multi = true
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        dx = ch.position.x - down.position.x; dy = ch.position.y - down.position.y
                        if (!ch.pressed) break
                    }
                    if (multi) return@awaitEachGesture
                    touched.value()
                    if (hadSelection && hypot(dx, dy) < slop) return@awaitEachGesture
                    if (hypot(dx, dy) < slop) {
                        if (pickedItem.value != null) { pickedItem.value = null; return@awaitEachGesture }
                        if (focusBlock.value != null) { focusManager.clearFocus(); focusBlock.value = null; return@awaitEachGesture }
                        val px = down.position.x / k; val py = down.position.y / k
                        val y = snapToRow(py).coerceIn(Page.TOP - Page.LINE, pageH - 2 * Page.LINE)
                        val x = px.coerceIn(24f, Page.W - 160f)
                        val id = System.currentTimeMillis()
                        upd.value("blank") { n -> n.copy(texts = n.texts + TextBlock(id, x, y, Page.W - x - 110f, "")) }
                        pen.focusNote = note.id; focusBlock.value = id
                    }
                }
            } else Modifier

            Canvas(Modifier.fillMaxSize().then(tapModifier)) {
                scale(k, pivot = Offset.Zero) {
                    drawPaper(note.paper, note.pageColor, pageH, note.created)
                    if (note.background.isNotEmpty()) media.image(note.background)?.let { drawBackground(it, note.backgroundRatio) }
                    val mv = movingItem.value
                    for (i in note.items) if (sel == null || i.id !in sel.items) drawItem(if (mv?.id == i.id) mv else i, media::image)
                    for (s in erasing.value ?: note.strokes) if (s.tool != Tool.TAPE && (sel == null || s !in sel.strokes)) {
                        val future = replay != null && s.t > replay.until && s.t <= replay.clip.start + replay.clip.duration
                        drawInk(s, note.pageColor, if (future) 0.16f else 1f)
                    }
                }
            }

            val top = WindowInsets.statusBars.getTop(density)
            // Date at the top in the note's handwriting (planners have their own title there), page number at the bottom.
            val footerSize = with(density) { (Page.LINE * k * 0.42f * font.scale).toSp() }
            if (showDate && note.background.isEmpty() && !note.paper.isForm) Text(
                formatDate(note.created), fontFamily = font.family, fontSize = footerSize, color = C.PaperMuted,
                modifier = Modifier.align(Alignment.TopStart).offset { IntOffset(((Page.MARGIN + 14f) * k).roundToInt(), (62 * k).roundToInt()) },
            )
            // Bookmark in the empty margin. While drawing it is only a picture, so it never swallows a stroke.
            val showMarks by set.showMarks.flow.collectAsState()
            val leftHanded by set.leftHanded.flow.collectAsState()
            val canMark = onMark != null && mode == Mode.TEXT && showMarks
            if (note.marked || canMark) Ribbon(
                note, if (canMark && interactive) onMark else null,
                Modifier.align(if (leftHanded) Alignment.TopEnd else Alignment.TopStart).zIndex(1f).offset { IntOffset(0, top) },
            )
            if (pageLabel != null && showNumbers) Text(
                pageLabel, fontSize = with(density) { (Page.LINE * k * 0.3f).toSp() }, color = C.PaperMuted.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, (-38 * k).roundToInt()) },
            )

            // Pictures, sticky notes and stickers can be picked up while typing.
            if (interactive && mode == Mode.TEXT) for (i in note.items) key(i.id) {
                ItemFrame(
                    item = i, k = k, pen = pen, picked = pickedItem.value == i.id, moving = movingItem,
                    onPick = { focusManager.clearFocus(); touched.value(); pickedItem.value = i.id },
                    onChange = { c -> onUpdate(null) { n -> n.copy(items = n.items.map { if (it.id == c.id) c else it }) } },
                    onDelete = { pickedItem.value = null; onUpdate(null) { n -> n.copy(items = n.items.filterNot { it.id == i.id }) } },
                    onFront = { onUpdate(null) { n -> n.copy(items = n.items.filterNot { it.id == i.id } + i) } },
                    onEdit = if (i.kind == ItemKind.STICKY) ({ editSticky = i }) else null,
                )
            }

            // Text blocks typed anywhere on the page.
            val fontPx = Page.LINE * k * note.textSize.factor * font.scale
            val style = with(density) {
                TextStyle(
                    fontFamily = font.family, fontSize = fontPx.toSp(), lineHeight = (Page.LINE * k).toSp(),
                    color = Color(inkOn(note.pageColor, note.inkColor)),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                )
            }
            val baselineNudge = fontPx * 0.16f
            for (b in note.texts) {
                key(b.id) {
                    val shift = if (sel != null && b.id in sel.texts) Offset(pen.selDx * k, pen.selDy * k) else Offset.Zero
                    BlockField(
                        block = b, style = style, k = k, nudge = baselineNudge, shift = shift, pen = pen, rich = styles,
                        editable = interactive && mode == Mode.TEXT,
                        focusMe = focusBlock.value == b.id && pen.focusNote == note.id,
                        onText = { t -> onUpdate("text-${b.id}") { n -> n.copy(texts = n.texts.map { if (it.id == b.id) it.copy(text = t) else it }) } },
                        onFocus = { f ->
                            if (f) { pen.focusNote = note.id; focusBlock.value = b.id; pickedItem.value = null; onTouched() }
                            else {
                                if (focusBlock.value == b.id && pen.focusNote == note.id) { focusBlock.value = null; onCaret(null) }
                                if (b.text.isBlank()) onUpdate("blank") { n -> n.copy(texts = n.texts.filterNot { it.id == b.id && it.text.isBlank() }) }
                            }
                        },
                        onMoved = { nx, ny ->
                            onUpdate(null) { n ->
                                n.copy(texts = n.texts.map {
                                    if (it.id != b.id) it else {
                                        val x = nx.coerceIn(10f, Page.W - 120f)
                                        it.copy(x = x, y = snapToRow(ny + Page.LINE / 2).coerceIn(Page.TOP - Page.LINE, pageH - 2 * Page.LINE), w = Page.W - x - 110f)
                                    }
                                })
                            }
                        },
                        onCaret = onCaret,
                    )
                }
            }

            // Tape covers typed text as well, so it is drawn last.
            val tapes = (erasing.value ?: note.strokes).filter { it.tool == Tool.TAPE }
            if (tapes.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize()) {
                    scale(k, pivot = Offset.Zero) { for (s in tapes) if (sel == null || s !in sel.strokes) drawInk(s, note.pageColor, if (s in pen.revealed) 0.16f else 1f) }
                }
                if (interactive && mode != Mode.PEN) for (s in tapes) {
                    val p = s.size / 2
                    Box(
                        Modifier.offset { IntOffset(((s.minX) * k).roundToInt(), ((s.minY - p) * k).roundToInt()) }
                            .size(with(density) { ((s.maxX - s.minX) * k).toDp() }.coerceAtLeast(20.dp), with(density) { ((s.maxY - s.minY + s.size) * k).toDp() })
                            .pointerInput(s) { detectTapGestures { pen.toggleTape(s) } }
                    )
                }
            }

            // Tapping ink while listening jumps to the moment it was written.
            if (interactive && replay != null && mode == Mode.TEXT) Box(Modifier.fillMaxSize().pointerInput(note.id, k, replay.clip.id) {
                detectTapGestures { o ->
                    val x = o.x / k; val y = o.y / k; val c = replay.clip
                    current.value.strokes.lastOrNull { it.t in c.start..(c.start + c.duration) && it.hit(x, y, 22f) }?.let { onSeek((it.t - c.start - 700).coerceAtLeast(0)) }
                }
            })

            // Drawing layer.
            if (interactive && (mode == Mode.PEN || mode == Mode.HAND)) {
                val hand = mode == Mode.HAND
                Canvas(
                    Modifier.fillMaxSize().pointerInput(note.id, k, pen.tool, fingerWithStylus, hand) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val stylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                            if (stylus) pen.stylusSeen = true
                            if (!stylus && pen.stylusSeen && !fingerWithStylus) return@awaitEachGesture
                            val tool = when { hand -> Tool.FINELINER; down.type == PointerType.Eraser -> Tool.ERASER; else -> pen.tool }
                            val color = if (hand) current.value.inkColor else pen.color
                            val size = if (hand) 4.5f else if (tool == pen.tool) pen.size else tool.defaultSize
                            val style = if (hand) 0 else pen.style
                            val started = System.currentTimeMillis()
                            down.consume()
                            touched.value()
                            live.clear()
                            // Touching next to a selection only puts it down.
                            if (pen.selection != null) { pen.selection = null; if (tool != Tool.LASSO) { do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }); return@awaitEachGesture } }
                            penDown = true
                            val x0 = down.position.x / k; val y0 = down.position.y / k

                            // Ink that starts next to the ruler follows its edge.
                            var edge: FloatArray? = null // point on the edge and its direction
                            if (tool.isInk && pen.rulerNote == note.id) {
                                val a = Math.toRadians(pen.rulerAngle.toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
                                val side = -(x0 - pen.rulerX) * uy + (y0 - pen.rulerY) * ux
                                val along = (x0 - pen.rulerX) * ux + (y0 - pen.rulerY) * uy
                                val half = PenState.RULER_W / 2 + size / 2
                                if (abs(abs(side) - half) < 48f && abs(along) < PenState.RULER_LEN / 2 + 30f) {
                                    val sg = if (side < 0) -1f else 1f
                                    edge = floatArrayOf(pen.rulerX - uy * half * sg, pen.rulerY + ux * half * sg, ux, uy)
                                }
                            }

                            val simulate = set.pressure.value
                            val follow = when (set.smoothing.value) { 0 -> 1f; 1 -> 0.62f; else -> 0.34f }
                            var sx = x0; var sy = y0
                            var lastX = x0; var lastY = y0; var lastT = down.uptimeMillis
                            var pr = if (stylus) down.pressure else 0.6f
                            var holdX = x0; var holdY = y0; var holdT = down.uptimeMillis
                            var snapped = false
                            var work = current.value.strokes
                            val canSnap = !hand && edge == null && set.shapeHold.value && tool.isInk

                            fun erase(x: Float, y: Float) {
                                val r = size / 2 + 4f
                                val m = set.eraserMode.value
                                if (work.none { it.hit(x, y, r) }) return
                                work = work.flatMap { s ->
                                    when {
                                        m == 2 && s.tool != Tool.HIGHLIGHTER -> listOf(s)
                                        m == 1 && s.tool != Tool.TAPE -> Shapes.cut(s, x, y, r) ?: listOf(s)
                                        else -> if (s.hit(x, y, r)) emptyList() else listOf(s)
                                    }
                                }
                                erasing.value = work
                            }

                            fun handle(rawX: Float, rawY: Float, t: Long, p: Float) {
                                var x = rawX; var y = rawY
                                if (hypot(x - holdX, y - holdY) > 7f) { holdX = x; holdY = y; holdT = t }
                                if (snapped) return
                                edge?.let { e -> val d = (x - e[0]) * e[2] + (y - e[1]) * e[3]; x = e[0] + e[2] * d; y = e[1] + e[3] * d }
                                when {
                                    tool == Tool.ERASER -> {
                                        // Fast moves leave gaps between events; fill them in.
                                        val steps = (hypot(x - lastX, y - lastY) / (size / 2 + 4f)).toInt()
                                        for (q in 1..steps) erase(lastX + (x - lastX) * q / (steps + 1), lastY + (y - lastY) * q / (steps + 1))
                                        erase(x, y); live.cursor = Offset(x, y)
                                    }
                                    tool == Tool.TAPE -> { val (ex, ey) = Shapes.snapAngle(x0, y0, x, y, 8.0); live.set(floatArrayOf(x0, ex), floatArrayOf(y0, ey), 1f) }
                                    else -> {
                                        if (stylus) pr = p.coerceIn(0.05f, 1f) else if (!simulate) pr = 0.6f else {
                                            val dt = (t - lastT).coerceAtLeast(1)
                                            val v = hypot(x - lastX, y - lastY) / dt
                                            pr = pr * 0.75f + (1.05f - v * 0.28f).coerceIn(0.18f, 1f) * 0.25f
                                        }
                                        val f = if (tool == Tool.LASSO || edge != null) 1f else follow
                                        sx += (x - sx) * f; sy += (y - sy) * f
                                        if (live.n == 0) { sx = x; sy = y }
                                        live.add(sx, sy, pr)
                                    }
                                }
                                lastX = x; lastY = y; lastT = t
                            }
                            handle(x0, y0, lastT, down.pressure)
                            live.bump()
                            var cancelled = false
                            try { while (true) {
                                // Holding a finger still on something picks it up, whatever pen is active.
                                if (tool.isInk && !snapped && hypot(lastX - x0, lastY - y0) < 9f && live.n < 12 && SystemClock.uptimeMillis() - down.uptimeMillis > HOLD_MS) {
                                    val t = current.value.thingAt(x0, y0, texts = true)
                                    if (t != null) {
                                        live.clear(); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragPicked(t, down.id, pen, k) { dx1, dy1 -> val (n, s2) = current.value.moved(t, dx1, dy1); upd.value(null) { n }; pen.selection = s2 }
                                        return@awaitEachGesture
                                    }
                                }
                                val ev = withTimeoutOrNull(70) { awaitPointerEvent() }
                                if (ev != null) {
                                    if (pen.swiping) { cancelled = true; break } // this touch turned the page
                                    if (ev.changes.count { it.pressed } > 1) { cancelled = true; break }
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    for (h in ch.historical) handle(h.position.x / k, h.position.y / k, h.uptimeMillis, ch.pressure)
                                    handle(ch.position.x / k, ch.position.y / k, ch.uptimeMillis, ch.pressure)
                                    ch.consume()
                                    // Later than a page swipe is recognised, so turning a leaf leaves the pens alone.
                                    if (!hand && tool != Tool.LASSO && hypot(lastX - x0, lastY - y0) * k > 28.dp.toPx()) pen.onDraw()
                                    if (!ch.pressed) break
                                }
                                else if (tool.isInk && !snapped && live.n > 0) live.add(lastX, lastY, pr) // the smoothed line catches up with the finger
                                // Holding still at the end of a stroke straightens it into a shape.
                                if (canSnap && !snapped && live.n > 5 && SystemClock.uptimeMillis() - holdT > set.holdMs.value) {
                                    val r = Shapes.recognize(live.xs.copyOf(live.n), live.ys.copyOf(live.n))
                                    if (r != null) { live.set(r.xs, r.ys, 0.6f); snapped = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                                    else holdT = Long.MAX_VALUE / 2
                                }
                                live.bump()
                            } } finally { penDown = false }

                            if (tool.isInk && !snapped && live.n > 1) live.add(lastX, lastY, pr)
                            val cnt = live.n
                            when {
                                tool == Tool.ERASER -> {
                                    if (!cancelled && work !== current.value.strokes) { val w = work; upd.value(null) { n -> n.copy(strokes = w) }; if (set.eraserReturns.value && pen.tool == Tool.ERASER) pen.backToPen() }
                                    erasing.value = null
                                }
                                cancelled || cnt == 0 -> Unit
                                tool == Tool.LASSO -> {
                                    val n = current.value
                                    if (cnt < 8) {
                                        // A tap picks the single thing under the finger.
                                        val st = n.strokes.lastOrNull { it.hit(x0, y0, 14f) }
                                        val im = n.items.lastOrNull { x0 in it.x..(it.x + it.w) && y0 in it.y..(it.y + it.h) }
                                        if (st != null) pen.selection = n.selectionOf(setOf(st), emptySet(), emptySet())
                                        else if (im != null) pen.selection = n.selectionOf(emptySet(), emptySet(), setOf(im.id))
                                    } else {
                                        val lx = live.xs; val ly = live.ys
                                        fun inside(x: Float, y: Float) = Shapes.inside(x, y, lx, ly, cnt)
                                        val st = n.strokes.filterTo(HashSet()) { s -> var c = 0; for (i in 0 until s.count) if (inside(s.xs[i], s.ys[i])) c++; c >= s.count * 0.5f }
                                        val tx = n.texts.filter { t -> val b = n.textBox(t); // Enough when the loop catches roughly half of the text.
                                            var c = 0; for (i in 0..6) for (j in 0..2) if (inside(b[0] + (b[2] - b[0]) * (i + 0.5f) / 7, b[1] + (b[3] - b[1]) * (j + 0.5f) / 3)) c++; c >= 9 }.map { it.id }.toSet()
                                        val im = n.items.filter { inside(it.x + it.w / 2, it.y + it.h / 2) }.map { it.id }.toSet()
                                        pen.selDx = 0f; pen.selDy = 0f; pen.selScale = 1f
                                        n.selectionOf(st, tx, im).let { pen.selection = if (it.isEmpty) null else it }
                                    }
                                }
                                tool == Tool.LASER -> laser += Stroke(tool, color, size, live.xs.copyOf(cnt), live.ys.copyOf(cnt), live.ps.copyOf(cnt)) to SystemClock.uptimeMillis()
                                tool == Tool.TAPE && hypot(live.xs[cnt - 1] - x0, live.ys[cnt - 1] - y0) < 14f ->
                                    current.value.strokes.lastOrNull { it.tool == Tool.TAPE && it.hit(x0, y0, 4f) }?.let { pen.toggleTape(it) }
                                else -> {
                                    if (!hand) pen.onDraw()
                                    val s = Stroke(tool, color, size, live.xs.copyOf(cnt), live.ys.copyOf(cnt), live.ps.copyOf(cnt), started, style)
                                    val victims = if (!hand && !snapped && set.scribbleErase.value && (tool == Tool.FOUNTAIN || tool == Tool.FINELINER || tool == Tool.MARKER) && Shapes.isScribble(s.xs, s.ys))
                                        current.value.strokes.filterTo(HashSet()) { o -> var c = 0; for (i in 0 until o.count) if (o.xs[i] in s.minX..s.maxX && o.ys[i] in s.minY..s.maxY) c++; c >= o.count * 0.6f }
                                    else emptySet<Stroke>()
                                    when {
                                        hand -> pending += s
                                        victims.isNotEmpty() -> { upd.value(null) { n -> n.copy(strokes = n.strokes.filterNot { it in victims }) }; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                                        else -> upd.value(null) { n -> n.copy(strokes = n.strokes + s) }
                                    }
                                }
                            }
                            live.clear()
                        }
                    }
                ) {
                    live.tick.intValue // redraw on every new point
                    scale(k, pivot = Offset.Zero) {
                        for (s in pending) drawInk(s, note.pageColor)
                        // Small cursor where the next written letters will join.
                        if (hand) session.value?.let { ss -> note.visibleLines(face, font.scale).firstOrNull { it.block == ss.block && it.end >= ss.start + ss.text.length } }?.let {
                            drawLine(C.Accent.copy(alpha = 0.7f), Offset(it.right + 8f, it.y + 10f), Offset(it.right + 8f, it.y + Page.LINE - 2f), 3f)
                        }
                        for ((s, t) in laser) drawInk(s, note.pageColor, (1f - (frame.longValue - t - 500) / 900f).coerceIn(0f, 1f))
                        if (live.n > 0) {
                            if (hand) drawInk(Tool.FINELINER, note.inkColor, 4.5f, live.xs, live.ys, live.ps, live.n, page = note.pageColor)
                            else if (pen.tool == Tool.LASSO) {
                                val p = Path().apply { moveTo(live.xs[0], live.ys[0]); for (i in 1 until live.n) lineTo(live.xs[i], live.ys[i]) }
                                drawPath(p, C.Accent, style = DStroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f))))
                            } else drawInk(pen.tool, pen.color, pen.size, live.xs, live.ys, live.ps, live.n, pen.style, note.pageColor)
                        }
                        live.cursor?.let { drawCircle(Color(0x88777777), pen.size / 2 + 4f, it, style = DStroke(2f)) }
                    }
                }
                if (pen.rulerNote == note.id && !hand) Ruler(pen, k)
            }
            if (sel != null) SelectionOverlay(
                note = note, sel = sel, pen = pen, k = k, media = media,
                onUpdate = onUpdate, onClip = onClip, recognize = recognize,
                reselect = { n, s, t, i -> pen.selDx = 0f; pen.selDy = 0f; pen.selScale = 1f; pen.selection = n.selectionOf(s, t, i) },
            )
        }
        }
        if (recognizing) Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).clip(CircleShape).background(Color(0xE6FFFFFF)).padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text("Rozpoznávam…", fontSize = 12.sp, color = Color(0xFF6E6A63))
        }
        editSticky?.let { st ->
            StickyDialog(st, onDismiss = { editSticky = null }) { c -> editSticky = null; onUpdate(null) { n -> n.copy(items = n.items.map { if (it.id == c.id) c else it }) } }
        }
    }
}

@Composable
private fun BlockField(
    block: TextBlock,
    style: TextStyle,
    k: Float,
    nudge: Float,
    shift: Offset,
    pen: PenState,
    rich: Boolean,
    editable: Boolean,
    focusMe: Boolean,
    onText: (String) -> Unit,
    onFocus: (Boolean) -> Unit,
    onMoved: (Float, Float) -> Unit,
    onCaret: (Float?) -> Unit,
) {
    val density = LocalDensity.current
    val wDp = with(density) { (block.w * k).toDp() }
    var drag by remember { mutableStateOf(Offset.Zero) }
    val pos = IntOffset(((block.x * k) + drag.x + shift.x).roundToInt(), ((block.y * k) + nudge + drag.y + shift.y).roundToInt())

    if (!editable) {
        Text(if (rich) styled(block.text) else AnnotatedString(block.text), style = style, modifier = Modifier.offset { pos }.width(wDp))
        return
    }

    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length))) }
    LaunchedEffect(block.text) {
        if (block.text != tfv.text) tfv = TextFieldValue(block.text, TextRange(block.text.length))
    }
    val fr = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var rootTop by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(focusMe) { if (focusMe) runCatching { fr.requestFocus() } }

    // Buttons of the text bar act on the block with the cursor.
    LaunchedEffect(pen.textCommand, focused) {
        val c = pen.textCommand
        if (c != null && focused) { pen.textCommand = null; val v = c(tfv); if (v.text != tfv.text) onText(v.text); tfv = v }
    }

    fun reportCaret() {
        val l = layout ?: return
        if (!focused) return
        val off = tfv.selection.end.coerceIn(0, l.layoutInput.text.length)
        onCaret(rootTop + l.getCursorRect(off).bottom)
    }

    Box(Modifier.offset { pos }) {
        BasicTextField(
            value = tfv,
            onValueChange = { v ->
                val changed = v.text != tfv.text
                var next = v
                // One typed character may continue a list, make a checkbox or finish a sum.
                if (changed && v.selection.collapsed && v.text.length > tfv.text.length && v.text.getOrNull(v.selection.end - 1).let { it == ' ' || it == '\n' || it == '=' }) {
                    SmartText.onTyped(v.text, v.selection.end, pen.settings.smartLists.value, pen.settings.smartSums.value)?.let { e -> next = TextFieldValue(e.text, TextRange(e.cursor)) }
                }
                tfv = next
                if (changed) onText(next.text)
                reportCaret()
            },
            visualTransformation = if (rich) StyledText else VisualTransformation.None,
            textStyle = style,
            cursorBrush = SolidColor(Color(0xFF2F5BEA)),
            onTextLayout = { layout = it; reportCaret() },
            modifier = Modifier.width(wDp)
                .focusRequester(fr)
                .onFocusChanged { st -> if (st.isFocused != focused) { focused = st.isFocused; onFocus(st.isFocused); if (focused) reportCaret() } }
                .onGloballyPositioned { rootTop = it.positionInRoot().y },
        )
        // Checkboxes can be ticked directly.
        layout?.let { l ->
            if (l.layoutInput.text.length == tfv.text.length) for ((i, c) in tfv.text.withIndex()) if (c == '☐' || c == '☑') {
                val r = l.getBoundingBox(i)
                val pad = with(density) { 5.dp.toPx() }
                Box(
                    Modifier.offset { IntOffset((r.left - pad).roundToInt(), r.top.roundToInt()) }
                        .size(with(density) { (r.width + 2 * pad).toDp() }.coerceAtLeast(26.dp), with(density) { r.height.toDp() })
                        .pointerInput(i, tfv.text) { detectTapGestures { val t = SmartText.toggleCheck(tfv.text, i); tfv = tfv.copy(text = t); onText(t) } }
                )
            }
        }
        if (focused) {
            // Drag handle to move the block around the page.
            Box(
                Modifier.offset(x = (-22).dp, y = 6.dp).size(16.dp).clip(CircleShape).background(Color(0xFF2F5BEA).copy(alpha = 0.85f)).grabs(pen)
                    .pointerInput(block.id, block.x, block.y, k) {
                        detectDragGestures(
                            onDrag = { ch, d -> ch.consume(); drag += d },
                            onDragEnd = { onMoved(block.x + drag.x / k, block.y + drag.y / k); drag = Offset.Zero },
                            onDragCancel = { drag = Offset.Zero },
                        )
                    }
            )
        }
    }
}

private object StyledText : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(styled(text.text), OffsetMapping.Identity)
}
