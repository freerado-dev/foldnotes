@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.foldnotes.app.ui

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

/** TEXT = keyboard, HAND = handwriting turned into text, PEN = drawing. */
enum class Mode { TEXT, HAND, PEN }

/** Pen settings shared by both pages of a spread. */
class PenState {
    var tool by mutableStateOf(Tool.FOUNTAIN)
    var color by mutableIntStateOf(INKS[0].color)
    private val sizes = mutableStateOf(Tool.entries.associateWith { it.defaultSize })
    var size: Float
        get() = sizes.value[tool] ?: tool.defaultSize
        set(v) { sizes.value = sizes.value + (tool to v) }
    /** Becomes true once a stylus touched the screen; then fingers stop drawing (palm rejection). */
    var stylusSeen by mutableStateOf(false)
}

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
    fun bump() { tick.intValue++ }
    fun clear() { n = 0; cursor = null; bump() }
}

/** Fits a Page.W x Page.H sheet into the given box (used for small previews). */
fun pageScale(maxWpx: Float, maxHpx: Float): Float = minOf(maxWpx / Page.W, maxHpx / Page.H)

private val dateFmt = DateTimeFormatter.ofPattern("EEEE d. M., H:mm", Locale.forLanguageTag("sk"))
fun formatDate(ms: Long): String = dateFmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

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
    fingerWithStylus: Boolean,
    interactive: Boolean,
    focusBlock: MutableState<Long?>,
    onUpdate: (coalesceKey: String?, (Note) -> Note) -> Unit,
    onTurn: (Int) -> Unit,
    onCaret: (Float?) -> Unit,
    modifier: Modifier = Modifier,
    pageLabel: String? = null,
    recognize: (suspend (List<Stroke>, String) -> String?)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        // The sheet always fills the full width; it grows (and scrolls) downwards when the content is longer.
        val k = with(density) { maxWidth.toPx() / Page.W }
        val viewH = with(density) { maxHeight.toPx() } / k
        val contentBottom = maxOf(
            note.strokes.maxOfOrNull { it.maxY } ?: 0f,
            note.texts.maxOfOrNull { it.y + (it.text.count { c -> c == '\n' } + 1) * Page.LINE } ?: 0f,
        ) + 3 * Page.LINE
        val pageH = maxOf(viewH, contentBottom)
        val hDp = with(density) { (pageH * k).toDp() }
        val focusManager = LocalFocusManager.current
        val hidden = remember(note.id) { mutableStateOf<Set<Stroke>>(emptySet()) }
        val live = remember { LiveInk() }
        val current = rememberUpdatedState(note)
        val upd = rememberUpdatedState(onUpdate)
        val turn = rememberUpdatedState(onTurn)
        val scroll = rememberScrollState()
        val pending = remember(note.id) { mutableStateListOf<Stroke>() }
        var recognizing by remember { mutableStateOf(false) }

        // Handwriting → text: after a short pause the pending strokes are recognised and typed in the note's font.
        if (recognize != null) LaunchedEffect(pending.size) {
            if (pending.isEmpty()) return@LaunchedEffect
            delay(850)
            val batch = pending.toList()
            val minX = batch.minOf { it.minX }; val maxY = batch.maxOf { it.maxY }; val minY = batch.minOf { it.minY }
            val row = snapToRow((minY + maxY) / 2 + Page.LINE * 0.25f).coerceAtLeast(Page.TOP - Page.LINE)
            val n0 = current.value
            val target = n0.texts.filter { abs(it.y - row) < 1f && it.x <= minX + 20f }.maxByOrNull { it.x }
            recognizing = true
            val text = recognize(batch, target?.text ?: "")
            recognizing = false
            pending.removeAll(batch)
            if (text.isNullOrBlank()) {
                // Recognition unavailable: keep what was written as a drawing.
                upd.value(null) { n -> n.copy(strokes = n.strokes + batch) }
            } else if (target != null) {
                upd.value(null) { n ->
                    n.copy(texts = n.texts.map {
                        if (it.id != target.id) it else it.copy(text = it.text + (if (it.text.isEmpty() || it.text.endsWith(" ") || it.text.endsWith("\n")) "" else " ") + text)
                    })
                }
            } else {
                val x = minX.coerceIn(24f, Page.W - 160f)
                upd.value(null) { n -> n.copy(texts = n.texts + TextBlock(System.currentTimeMillis(), x, row, Page.W - x - 110f, text)) }
            }
        }

        Box(Modifier.fillMaxSize().verticalScroll(scroll, enabled = interactive && pageH > viewH + 1f)) {
        Box(Modifier.fillMaxWidth().height(hDp)) {
            // Paper + finished strokes. In text mode this layer also takes taps and page swipes.
            val tapModifier = if (interactive && mode == Mode.TEXT) Modifier.pointerInput(note.id, k, pageH) {
                val swipe = 70.dp.toPx()
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dx = 0f; var dy = 0f
                    var multi = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.size > 1) multi = true
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        dx = ch.position.x - down.position.x; dy = ch.position.y - down.position.y
                        if (!ch.pressed) break
                    }
                    if (multi) return@awaitEachGesture
                    if (abs(dx) > swipe && abs(dx) > abs(dy) * 1.6f) {
                        turn.value(if (dx < 0) 1 else -1)
                    } else if (hypot(dx, dy) < slop) {
                        if (focusBlock.value != null) { focusManager.clearFocus(); focusBlock.value = null; return@awaitEachGesture }
                        val px = down.position.x / k; val py = down.position.y / k
                        val y = snapToRow(py).coerceIn(Page.TOP - Page.LINE, pageH - 2 * Page.LINE)
                        val x = px.coerceIn(24f, Page.W - 160f)
                        val id = System.currentTimeMillis()
                        upd.value(null) { n -> n.copy(texts = n.texts + TextBlock(id, x, y, Page.W - x - 110f, "")) }
                        focusBlock.value = id
                    }
                }
            } else Modifier

            Canvas(Modifier.fillMaxSize().then(tapModifier)) {
                scale(k, pivot = Offset.Zero) {
                    drawPaper(note.paper, note.pageColor, pageH)
                    val hid = hidden.value
                    for (s in note.strokes) if (s !in hid) drawInk(s)
                }
            }

            // Footer: date in the note's handwriting, page number.
            val footerSize = with(density) { (Page.LINE * k * 0.42f * font.scale).toSp() }
            Text(
                formatDate(note.created), fontFamily = font.family, fontSize = footerSize, color = C.Muted,
                modifier = Modifier.align(Alignment.BottomEnd).offset { IntOffset((-40 * k).roundToInt(), (-34 * k).roundToInt()) },
            )
            if (pageLabel != null) Text(
                pageLabel, fontSize = with(density) { (Page.LINE * k * 0.3f).toSp() }, color = C.Muted.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, (-38 * k).roundToInt()) },
            )

            // Text blocks typed anywhere on the page.
            val fontPx = Page.LINE * k * note.textSize.factor * font.scale
            val style = with(density) {
                TextStyle(
                    fontFamily = font.family, fontSize = fontPx.toSp(), lineHeight = (Page.LINE * k).toSp(),
                    color = Color(note.inkColor),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                )
            }
            val baselineNudge = fontPx * 0.16f
            for (b in note.texts) {
                key(b.id) {
                    BlockField(
                        block = b, style = style, k = k, nudge = baselineNudge,
                        editable = interactive && mode == Mode.TEXT,
                        focusMe = focusBlock.value == b.id,
                        onText = { t -> onUpdate("text-${b.id}") { n -> n.copy(texts = n.texts.map { if (it.id == b.id) it.copy(text = t) else it }) } },
                        onFocus = { f ->
                            if (f) focusBlock.value = b.id
                            else {
                                if (focusBlock.value == b.id) focusBlock.value = null
                                onCaret(null)
                                if (b.text.isBlank()) onUpdate("drop") { n -> n.copy(texts = n.texts.filterNot { it.id == b.id && it.text.isBlank() }) }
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

            // Drawing layer.
            if (interactive && (mode == Mode.PEN || mode == Mode.HAND)) {
                val hand = mode == Mode.HAND
                Canvas(
                    Modifier.fillMaxSize().pointerInput(note.id, k, pen.tool, pen.color, pen.size, fingerWithStylus, hand) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val stylus = down.type == PointerType.Stylus || down.type == PointerType.Eraser
                            if (stylus) pen.stylusSeen = true
                            if (!stylus && pen.stylusSeen && !fingerWithStylus) return@awaitEachGesture
                            val erasing = !hand && (pen.tool == Tool.ERASER || down.type == PointerType.Eraser)
                            val tool = if (hand) Tool.FINELINER else pen.tool
                            val color = if (hand) current.value.inkColor else pen.color
                            val size = if (hand) 4.5f else pen.size
                            down.consume()
                            live.clear()
                            var lastX = down.position.x / k; var lastY = down.position.y / k
                            var lastT = down.uptimeMillis
                            var pr = if (stylus) down.pressure else 0.6f
                            val erased = HashSet<Stroke>()
                            fun handle(x: Float, y: Float, t: Long, p: Float) {
                                if (erasing) {
                                    val r = Tool.ERASER.defaultSize
                                    for (s in current.value.strokes) if (s !in erased && s.hit(x, y, r)) erased += s
                                    if (erased.size != hidden.value.size) hidden.value = erased.toSet()
                                    live.cursor = Offset(x, y)
                                } else {
                                    if (stylus) pr = p.coerceIn(0.05f, 1f) else {
                                        val dt = (t - lastT).coerceAtLeast(1)
                                        val v = hypot(x - lastX, y - lastY) / dt
                                        pr = pr * 0.75f + (1.05f - v * 0.28f).coerceIn(0.18f, 1f) * 0.25f
                                    }
                                    live.add(x, y, pr)
                                }
                                lastX = x; lastY = y; lastT = t
                            }
                            handle(lastX, lastY, lastT, down.pressure)
                            live.bump()
                            var cancelled = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } > 1) { cancelled = true; break }
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                for (h in ch.historical) handle(h.position.x / k, h.position.y / k, h.uptimeMillis, ch.pressure)
                                handle(ch.position.x / k, ch.position.y / k, ch.uptimeMillis, ch.pressure)
                                ch.consume()
                                live.bump()
                                if (!ch.pressed) break
                            }
                            if (erasing) {
                                if (!cancelled && erased.isNotEmpty()) upd.value(null) { n -> n.copy(strokes = n.strokes.filterNot { it in erased }) }
                                hidden.value = emptySet()
                            } else if (!cancelled && live.n > 0) {
                                val cnt = live.n
                                val s = Stroke(tool, color, size, live.xs.copyOf(cnt), live.ys.copyOf(cnt), live.ps.copyOf(cnt))
                                if (hand) pending += s else upd.value(null) { n -> n.copy(strokes = n.strokes + s) }
                            }
                            live.clear()
                        }
                    }
                ) {
                    live.tick.intValue // redraw on every new point
                    scale(k, pivot = Offset.Zero) {
                        for (s in pending) drawInk(s)
                        if (live.n > 0) {
                            if (hand) drawInk(Tool.FINELINER, note.inkColor, 4.5f, live.xs, live.ys, live.ps, live.n)
                            else drawInk(pen.tool, pen.color, pen.size, live.xs, live.ys, live.ps, live.n)
                        }
                        live.cursor?.let {
                            drawCircle(Color(0x55000000), Tool.ERASER.defaultSize, it, style = DStroke(2f))
                        }
                    }
                }
            }
        }
        }
        if (recognizing) Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).clip(CircleShape).background(Color(0xE6FFFFFF)).padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text("Rozpoznávam…", fontSize = 12.sp, color = C.Muted)
        }
    }
}

@Composable
private fun BlockField(
    block: TextBlock,
    style: TextStyle,
    k: Float,
    nudge: Float,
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
    val pos = IntOffset(((block.x * k) + drag.x).roundToInt(), ((block.y * k) + nudge + drag.y).roundToInt())

    if (!editable) {
        Text(block.text, style = style, modifier = Modifier.offset { pos }.width(wDp))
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

    fun reportCaret() {
        val l = layout ?: return
        if (!focused) return
        val off = tfv.selection.end.coerceIn(0, l.layoutInput.text.length)
        onCaret(rootTop + l.getCursorRect(off).bottom)
    }

    Box(Modifier.offset { pos }) {
        BasicTextField(
            value = tfv,
            onValueChange = {
                val changed = it.text != tfv.text
                tfv = it
                if (changed) onText(it.text)
                reportCaret()
            },
            textStyle = style,
            cursorBrush = SolidColor(Color(0xFF2F5BEA)),
            onTextLayout = { layout = it; reportCaret() },
            modifier = Modifier.width(wDp)
                .focusRequester(fr)
                .onFocusChanged { st -> if (st.isFocused != focused) { focused = st.isFocused; onFocus(st.isFocused); if (focused) reportCaret() } }
                .onGloballyPositioned { rootTop = it.positionInRoot().y },
        )
        if (focused) {
            // Drag handle to move the block around the page.
            Box(
                Modifier.offset(x = (-22).dp, y = 6.dp).size(16.dp).clip(CircleShape).background(Color(0xFF2F5BEA).copy(alpha = 0.85f))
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
