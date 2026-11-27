package com.foldnotes.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foldnotes.app.data.NotesRepository
import com.foldnotes.app.data.OpenAction
import com.foldnotes.app.data.Settings
import com.foldnotes.app.font.MyFontStore
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import com.foldnotes.app.model.TextBlock
import com.foldnotes.app.model.TextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class NotesViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val myFont = MyFontStore(app)
    val handwriting = com.foldnotes.app.data.Handwriting()
    private val repo = NotesRepository(app)

    private val _notes = MutableStateFlow(repo.loadAll())
    /** Book order: oldest first, like pages in a notebook. */
    val notes: StateFlow<List<Note>> = _notes

    private val saveJobs = HashMap<String, Job>()
    private val undo = HashMap<String, ArrayDeque<Note>>()
    private val redo = HashMap<String, ArrayDeque<Note>>()
    private var lastPushKey: String? = null
    private var lastPushAt = 0L

    /** Bumped on every undo/redo so screens can refresh undo button state. */
    val historyTick = MutableStateFlow(0)

    init {
        if (!settings.welcomed && _notes.value.isEmpty()) {
            settings.welcomed = true
            welcomeNotes().forEach { put(it) }
        }
    }

    fun note(id: String?): Note? = _notes.value.firstOrNull { it.id == id }
    fun indexOf(id: String?): Int = _notes.value.indexOfFirst { it.id == id }

    private fun put(n: Note) {
        val list = _notes.value.toMutableList()
        val i = list.indexOfFirst { it.id == n.id }
        if (i >= 0) list[i] = n else list += n
        _notes.value = list
        saveJobs[n.id]?.cancel()
        saveJobs[n.id] = viewModelScope.launch(Dispatchers.IO) { delay(350); repo.save(n) }
    }

    /**
     * Applies an edit. [coalesceKey] lets fast repeated edits (typing in one block) share one undo step.
     */
    fun update(id: String, coalesceKey: String? = null, transform: (Note) -> Note) {
        val old = note(id) ?: return
        val new = transform(old).copy(updated = System.currentTimeMillis())
        val now = System.currentTimeMillis()
        val merge = coalesceKey != null && coalesceKey == lastPushKey && now - lastPushAt < 1500
        if (!merge) {
            undo.getOrPut(id) { ArrayDeque() }.apply { addLast(old); if (size > 80) removeFirst() }
            redo[id]?.clear()
        }
        lastPushKey = coalesceKey; lastPushAt = now
        put(new)
        historyTick.value++
    }

    fun canUndo(id: String) = undo[id]?.isNotEmpty() == true
    fun canRedo(id: String) = redo[id]?.isNotEmpty() == true

    fun undo(id: String) {
        val prev = undo[id]?.removeLastOrNull() ?: return
        note(id)?.let { redo.getOrPut(id) { ArrayDeque() }.addLast(it) }
        lastPushKey = null
        put(prev); historyTick.value++
    }

    fun redo(id: String) {
        val next = redo[id]?.removeLastOrNull() ?: return
        note(id)?.let { undo.getOrPut(id) { ArrayDeque() }.addLast(it) }
        lastPushKey = null
        put(next); historyTick.value++
    }

    fun newNote(): Note {
        val loc = lastLocation()
        val now = System.currentTimeMillis()
        val n = Note(
            id = UUID.randomUUID().toString(), created = now, updated = now,
            paper = settings.defaultPaper.value, pageColor = settings.defaultPageColor.value,
            fontId = settings.defaultFont.value, textSize = TextSize.MEDIUM, inkColor = 0xFF1F2A44.toInt(),
            texts = emptyList(), strokes = emptyList(), lat = loc?.latitude, lon = loc?.longitude,
        )
        put(n)
        return n
    }

    fun delete(id: String) {
        _notes.value = _notes.value.filterNot { it.id == id }
        saveJobs[id]?.cancel()
        viewModelScope.launch(Dispatchers.IO) { repo.delete(id) }
    }

    fun duplicate(id: String): Note? {
        val n = note(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = n.copy(id = UUID.randomUUID().toString(), created = now, updated = now)
        put(copy)
        return copy
    }

    /** Removes notes the user opened but never wrote in, so the book doesn't fill with blank pages. */
    fun dropIfEmpty(id: String?) {
        val n = note(id) ?: return
        if (n.isEmpty && _notes.value.size > 1) delete(n.id)
    }

    fun hasLocationPermission(): Boolean =
        getApplication<Application>().checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun lastLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = getApplication<Application>().getSystemService(LocationManager::class.java) ?: return null
        return runCatching {
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
    }

    fun distanceTo(n: Note, here: Location?): Float? {
        if (here == null || n.lat == null || n.lon == null) return null
        val r = FloatArray(1)
        Location.distanceBetween(here.latitude, here.longitude, n.lat, n.lon, r)
        return r[0]
    }

    /** Decides which note the book opens at, following the "When opening the book…" setting. */
    fun openTarget(): String? {
        val list = _notes.value
        return when (settings.openAction.value) {
            OpenAction.CONTINUE -> note(settings.lastNoteId)?.id ?: list.maxByOrNull { it.updated }?.id
            OpenAction.LATEST -> list.maxByOrNull { it.updated }?.id
            OpenAction.NEAREST -> {
                val here = lastLocation()
                list.mapNotNull { n -> distanceTo(n, here)?.let { n to it } }.minByOrNull { it.second }?.first?.id
                    ?: list.maxByOrNull { it.updated }?.id
            }
            OpenAction.NEW -> newNote().id
            OpenAction.ALL -> null
        }
    }

    private fun welcomeNotes(): List<Note> {
        val now = System.currentTimeMillis()
        fun block(row: Int, text: String, x: Float = Page.MARGIN + 14f) =
            TextBlock(now + row, x, Page.TOP + row * Page.LINE, Page.W - x - 40f, text)
        val a = Note(
            id = UUID.randomUUID().toString(), created = now - 2000, updated = now - 2000,
            paper = Paper.LINED, pageColor = 0xFFFBF8F1.toInt(), fontId = "playwrite", textSize = TextSize.MEDIUM,
            inkColor = 0xFF1F2A44.toInt(), strokes = emptyList(),
            texts = listOf(
                block(0, "Vitaj vo FoldNotes!"),
                block(2, "• Ťukni kamkoľvek na stranu\n   a píš klávesnicou.\n• Pero vpravo zapne kreslenie\n   prstom.\n• Aa zmení písmo – aj na tvoje\n   vlastné, obkreslené rukou.\n• Rozlož telefón a uvidíš\n   celú dvojstranu."),
                block(13, "Pekné písanie :)"),
            ),
        )
        val b = Note(
            id = UUID.randomUUID().toString(), created = now - 1000, updated = now - 1000,
            paper = Paper.DOTS, pageColor = 0xFFFBF8F1.toInt(), fontId = "caveat", textSize = TextSize.LARGE,
            inkColor = 0xFF1F3A6B.toInt(), strokes = emptyList(),
            texts = listOf(
                block(0, "Sobota doma"),
                block(2, "☐ kúpiť čerstvé kvety\n☐ nájsť novú kaviareň\n☐ zavolať babke\n☐ ísť domov tou dlhšou cestou"),
                block(8, "Popoludnie nechať voľné."),
            ),
        )
        return listOf(a, b)
    }
}
