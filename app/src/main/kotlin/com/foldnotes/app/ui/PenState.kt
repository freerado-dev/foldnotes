package com.foldnotes.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import com.foldnotes.app.data.PenPreset
import com.foldnotes.app.data.Settings
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.Tool

/** TEXT = keyboard, HAND = handwriting turned into text, PEN = drawing. */
enum class Mode { TEXT, HAND, PEN }

/** Parts of one page picked with the lasso. Bounds are page units. */
class Selection(val noteId: String, val strokes: Set<Stroke>, val texts: Set<Long>, val items: Set<Long>, val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    val isEmpty get() = strokes.isEmpty() && texts.isEmpty() && items.isEmpty()
}

/** Marks an element whose dragging must not be taken for a page swipe. */
fun Modifier.grabs(pen: PenState): Modifier = pointerInput(pen) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        pen.grab = true
        try { do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }) } finally { pen.grab = false }
    }
}

/** Pen settings and tools shared by both pages of a spread. */
class PenState(val settings: Settings) {
    private var current by mutableStateOf(Tool.FOUNTAIN)
    private var previous = Tool.FOUNTAIN
    var tool: Tool
        get() = current
        set(v) { if (v != current) { if (current.isInk) previous = current; current = v }; if (v != Tool.LASSO) selection = null }
    fun backToPen() { tool = previous }

    var color by mutableIntStateOf(INKS[0].color)
    private val sizes = mutableStateOf(Tool.entries.associateWith { it.defaultSize })
    var size: Float
        get() = sizes.value[tool] ?: tool.defaultSize
        set(v) { sizes.value = sizes.value + (tool to v) }
    var lineStyle by mutableIntStateOf(0)
    var tapePattern by mutableIntStateOf(1)
    val style: Int get() = when { tool == Tool.TAPE -> tapePattern; tool.isInk && tool != Tool.HIGHLIGHTER -> lineStyle; else -> 0 }

    fun use(p: PenPreset) { tool = p.tool; color = p.color; size = p.size; if (p.tool == Tool.TAPE) tapePattern = p.style else lineStyle = p.style }
    fun preset() = PenPreset(tool, color, size, style)

    /** Becomes true once a stylus touched the screen; then fingers stop drawing (palm rejection). */
    var stylusSeen by mutableStateOf(false)

    // Lasso selection and how far it is being dragged right now.
    var selection by mutableStateOf<Selection?>(null)
    var selDx by mutableFloatStateOf(0f)
    var selDy by mutableFloatStateOf(0f)
    var selScale by mutableFloatStateOf(1f)

    /** Page with the text cursor. Text ids repeat on duplicated pages, so the id alone is not enough. */
    var focusNote by mutableStateOf<String?>(null)

    /** A finger holds something movable (picture, selection, ruler, slider), so it must not turn the page. */
    var grab = false
    /** Called while something is being drawn (not by the lasso or by handwriting). */
    var onDraw: () -> Unit = {}
    /** The current touch turned the page; an unfinished stroke is dropped. */
    var swiping = false

    /** Tapes that were peeled off to look underneath. */
    var revealed by mutableStateOf<Set<Stroke>>(emptySet())
    fun toggleTape(s: Stroke) { revealed = if (s in revealed) revealed - s else revealed + s }

    // Ruler: page it lies on (null = put away), centre in page units and angle in degrees.
    var rulerNote by mutableStateOf<String?>(null)
    var rulerX by mutableFloatStateOf(500f)
    var rulerY by mutableFloatStateOf(700f)
    var rulerAngle by mutableFloatStateOf(0f)

    /** Command from the text bar for the text block that has the cursor. */
    var textCommand by mutableStateOf<((TextFieldValue) -> TextFieldValue)?>(null)

    /** Scroll positions of the visible pages, so two fingers can move a long page while drawing. */
    val scrollers = HashMap<String, ScrollState>()

    companion object {
        const val RULER_LEN = 860f
        const val RULER_W = 120f
    }
}
