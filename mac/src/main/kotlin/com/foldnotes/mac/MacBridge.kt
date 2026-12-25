package com.foldnotes.mac

/** What the menu, the keyboard and the trackpad can do with the open book. BookScreen fills it in (see changes.txt). */
class BookKeys(
    val owner: Any,
    val typing: Boolean,
    /** A sheet or a dialog is open over the page. */
    val busy: Boolean,
    val stopTyping: () -> Unit,
    val zoom: Float,
    val undo: () -> Unit,
    val redo: () -> Unit,
    val go: (Int) -> Unit,
    val mode: (com.foldnotes.app.ui.Mode) -> Unit,
    val lasso: () -> Unit,
    val pages: () -> Unit,
    val more: () -> Unit,
    val newPage: () -> Unit,
    val active: () -> String,
    val open: (String) -> Unit,
    val zoomBy: (Float, Float, Float) -> Unit,
    val pan: (Float, Float) -> Unit,
    val resetZoom: () -> Unit,
    val leave: () -> Unit,
    val settings: () -> Unit,
)

object MacBridge {
    var book: BookKeys? = null
    /** The list of notes, while it is on screen. */
    class ListKeys(val new: () -> Unit, val search: () -> Unit, val settings: () -> Unit)
    var list: ListKeys? = null
    /** Opens the closed notebook: true = at the last note, false = at the list. */
    var cover: ((Boolean) -> Unit)? = null
    var say: (String) -> Unit = {}

    private var wantSearch = false
    fun takeSearch() = wantSearch.also { wantSearch = false }
    fun search() { val l = list; if (l != null) l.search() else book?.let { wantSearch = true; it.leave() } }
}
