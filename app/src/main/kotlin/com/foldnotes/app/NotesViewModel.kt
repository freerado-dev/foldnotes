package com.foldnotes.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.foldnotes.app.data.Audio
import com.foldnotes.app.data.Backup
import com.foldnotes.app.data.Exporter
import com.foldnotes.app.data.Media
import com.foldnotes.app.data.NotesRepository
import com.foldnotes.app.data.Reminders
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.sync.DriveSync
import com.foldnotes.app.sync.Local
import kotlinx.coroutines.runBlocking
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.PageItem
import com.foldnotes.app.model.PaperGroup
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.Tool
import com.foldnotes.app.model.snapToRow
import kotlinx.coroutines.withContext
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

/** Something the app should do right after it opens. */
sealed interface Request {
    data class Open(val id: String) : Request
    data class New(val text: String? = null, val images: List<Uri> = emptyList(), val record: Boolean = false) : Request
    data class Pdf(val uri: Uri) : Request
    data object All : Request
}

/** Cut or copied part of a page. */
class Clip(val strokes: List<Stroke>, val texts: List<TextBlock>, val items: List<PageItem>)

class NotesViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    val myFont = MyFontStore(app)
    val handwriting = com.foldnotes.app.data.Handwriting { settings.hwLang.value }
    val media = Media(app, viewModelScope)
    val audio = Audio(app, media, viewModelScope)
    val exporter = Exporter(app, media)
    private val backup = Backup(app, media)
    private val repo = NotesRepository(app)

    private var cleared = false

    /** Everything, including the trash. */
    private val _all = MutableStateFlow(repo.loadAll())
    val all: StateFlow<List<Note>> = _all
    private val _notes = MutableStateFlow(_all.value.filter { it.trashed == 0L })
    /** Notes outside the trash, oldest first. */
    val notes: StateFlow<List<Note>> = _notes

    /** Folder the open book is limited to; null = all notes. */
    var bookFolder: String? = null
        private set
    private val _book = MutableStateFlow(_notes.value)
    /** Pages of the open book in order. */
    val book: StateFlow<List<Note>> = _book
    fun openBook(folder: String?) { bookFolder = folder; publish(_all.value) }

    private fun publish(l: List<Note>) {
        _all.value = l
        _notes.value = l.filter { it.trashed == 0L }
        _book.value = bookFolder?.let { f -> _notes.value.filter { it.folder == f } } ?: _notes.value
    }

    /** Short message shown at the bottom of the screen. */
    val message = MutableStateFlow<String?>(null)
    /** Locked notes opened with a fingerprint since the app was started. */
    val unlocked = MutableStateFlow<Set<String>>(emptySet())
    /** What a launcher shortcut, reminder or share asked for. */
    val request = MutableStateFlow<Request?>(null)
    var clipboard by mutableStateOf<Clip?>(null)
    private val dirty = HashMap<String, Note>()

    private val saveJobs = HashMap<String, Job>()
    private val undo = HashMap<String, ArrayDeque<Note>>()
    private val redo = HashMap<String, ArrayDeque<Note>>()
    private var lastPushKey: String? = null
    private var lastPushAt = 0L

    /** Bumped on every undo/redo so screens can refresh undo button state. */
    val historyTick = MutableStateFlow(0)

    /** Lets the sync read and change notes. Its calls come from a worker thread, the notes are only touched on the main one. */
    private val syncSide = object : Local {
        override fun notes(): List<Note> = _all.value
        override fun complete() = !cleared && repo.count() == _all.value.size
        override fun put(new: Note, old: Note?): Boolean {
            val ok = runBlocking(Dispatchers.Main) {
                if (cleared || note(new.id) !== old) return@runBlocking false
                saveJobs[new.id]?.cancel(); dirty.remove(new.id); undo.remove(new.id); redo.remove(new.id)
                publish((_all.value.filterNot { it.id == new.id } + new).sortedBy { it.created })
                historyTick.value++
                Reminders.sync(getApplication(), new)
                true
            }
            // On disk before the sync notes it as done; otherwise a crash could bring the old text back.
            if (ok) repo.save(new)
            return ok
        }
        override fun remove(old: Note): Boolean = runBlocking(Dispatchers.Main) {
            if (cleared || note(old.id) !== old || audio.recording.value?.noteId == old.id) false else { forget(old); true }
        }
        override fun media(name: String) = media.file(name)
        override fun mediaArrived() = runBlocking(Dispatchers.Main) { media.arrived() }
        override fun font() = myFont.json()
        override fun setFont(json: String) = myFont.replace(json)
        override fun welcome() = settings.welcomeIds.value
    }
    val drive = DriveSync(app, settings, syncSide) { if (!cleared) flush() }

    init {
        viewModelScope.launch {
            drive.conflicts.collect { if (it > 0) { drive.conflicts.value = 0; message.value = "Poznámka sa zmenila na dvoch zariadeniach. Nechal som obe verzie." } }
        }
        cleanUp()
        if (!settings.welcomed && _all.value.isEmpty()) {
            settings.welcomed = true
            welcomeNotes().let { l -> settings.welcomeIds.set(l.map { it.id }.toSet()); l.forEach { put(it) } }
        }
    }

    fun note(id: String?): Note? = _all.value.firstOrNull { it.id == id }

    private fun put(n: Note) {
        val list = _all.value.toMutableList()
        val i = list.indexOfFirst { it.id == n.id }
        if (i >= 0) list[i] = n else { list += n; drive.state.unpurge(n.id) }
        publish(list)
        dirty[n.id] = n
        saveJobs[n.id]?.cancel()
        saveJobs[n.id] = viewModelScope.launch { delay(350); withContext(Dispatchers.IO) { repo.save(n) }; if (dirty[n.id] === n) dirty.remove(n.id) }
        drive.touch()
    }

    /** Writes everything that is still waiting; called when the app goes to the background. */
    fun flush() {
        saveJobs.values.forEach { it.cancel() }
        dirty.values.forEach { repo.save(it) }
        dirty.clear()
    }

    /**
     * Applies an edit. [coalesceKey] lets fast repeated edits (typing in one block) share one undo step.
     */
    fun update(id: String, coalesceKey: String? = null, transform: (Note) -> Note) {
        val old = note(id) ?: return
        val new = transform(old).copy(updated = System.currentTimeMillis())
        val now = System.currentTimeMillis()
        // An empty text field appearing or disappearing isn't a step worth undoing and must not lose the "redo" steps.
        if (coalesceKey == "blank") { put(new); return }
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

    fun newNote(paper: Paper? = null): Note {
        val loc = if (settings.saveLocation.value) lastLocation() else null
        val now = System.currentTimeMillis()
        val n = Note(
            id = UUID.randomUUID().toString(), created = now, updated = now,
            paper = paper ?: settings.defaultPaper.value, pageColor = settings.defaultPageColor.value,
            fontId = settings.defaultFont.value, textSize = runCatching { TextSize.valueOf(settings.newTextSize.value) }.getOrDefault(TextSize.MEDIUM), inkColor = settings.newInk.value,
            texts = emptyList(), strokes = emptyList(), lat = loc?.latitude, lon = loc?.longitude, folder = bookFolder ?: "",
            // A page made from a planner template is worth keeping even before anything is written on it.
            name = if (paper != null && paper.group != PaperGroup.BASIC) paper.label else "",
        )
        put(n)
        return n
    }

    /** Changes something about a note without an undo step or a new "updated" time. */
    fun meta(id: String, t: (Note) -> Note) { note(id)?.let { put(t(it)) } }

    /** Moves a note to the trash; a blank page simply disappears. */
    fun delete(id: String) {
        val n = note(id) ?: return
        if (n.isEmpty) { purge(id); return }
        put(n.copy(trashed = System.currentTimeMillis()))
        Reminders.sync(getApplication(), n.copy(reminder = 0L))
    }

    fun restore(id: String) { meta(id) { it.copy(trashed = 0L) }; note(id)?.let { Reminders.sync(getApplication(), it) } }

    fun purge(id: String) {
        val n = note(id) ?: return
        if (drive.on || drive.state.base(id) != null) drive.state.purge(id)
        forget(n)
        drive.touch()
    }

    /** Takes a note off this device. */
    private fun forget(n: Note) {
        val id = n.id
        publish(_all.value.filterNot { it.id == id })
        saveJobs[id]?.cancel(); dirty.remove(id); undo.remove(id); redo.remove(id)
        Reminders.sync(getApplication(), n.copy(reminder = 0L))
        val rest = _all.value.flatMapTo(HashSet()) { files(it) }
        viewModelScope.launch(Dispatchers.IO) { repo.delete(id); files(n).filterNot { it in rest }.forEach { media.file(it).delete() } }
    }

    fun emptyTrash() = _all.value.filter { it.trashed != 0L }.forEach { purge(it.id) }

    private fun files(n: Note): List<String> = n.items.filter { it.kind == ItemKind.IMAGE }.map { it.data } + n.audio.map { it.file } + listOfNotNull(n.background.ifEmpty { null })

    /** Empties old trash and removes pictures no note uses any more. */
    private fun cleanUp() {
        val complete = repo.count() == _all.value.size
        val days = settings.trashDays.value
        if (days > 0) _all.value.filter { it.trashed != 0L && it.trashed < System.currentTimeMillis() - days * 86_400_000L }.forEach { purge(it.id) }
        // Only when every note could be read; otherwise a damaged note would lose its pictures.
        if (!complete) return
        val used = _all.value.flatMapTo(HashSet()) { files(it) }
        val old = System.currentTimeMillis() - 86_400_000L
        media.dir.listFiles()?.filter { it.name !in used && it.lastModified() < old }?.forEach { it.delete() }
    }

    fun duplicate(id: String): Note? {
        val n = note(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = n.copy(id = UUID.randomUUID().toString(), created = now, updated = now, reminder = 0L, trashed = 0L, marked = false, markColor = 0, markName = "")
        put(copy)
        return copy
    }

    // ---- Folders and tags ----
    fun folderNames(): List<String> = (settings.folders.value + _notes.value.map { it.folder }).filter { it.isNotBlank() }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    fun tagNames(): List<String> = _notes.value.flatMap { it.tags }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    fun addFolder(name: String) { if (name.isNotBlank()) settings.folders.set(settings.folders.value + name.trim()) }
    fun renameFolder(old: String, new: String) {
        settings.folders.set(settings.folders.value - old + setOfNotNull(new.trim().ifBlank { null }))
        _all.value.filter { it.folder == old }.forEach { n -> meta(n.id) { it.copy(folder = new.trim()) } }
        if (bookFolder == old) openBook(null)
    }

    // ---- Things placed on the page ----
    /** Middle of the free space below what is already on the page. */
    private fun freeY(n: Note, h: Float): Float = (n.contentBottom + 20f).coerceIn(Page.TOP, if (n.contentBottom > Page.H * 0.7f) Float.MAX_VALUE else maxOf(Page.TOP, Page.H - h - 60f))

    fun addItem(noteId: String, kind: ItemKind, data: String, w: Float, h: Float, color: Int = 0) = update(noteId) { n ->
        n.copy(items = n.items + PageItem(System.nanoTime(), kind, (Page.W - w) / 2, freeY(n, h), w, h, data, color))
    }

    fun addText(noteId: String, text: String) = update(noteId) { n ->
        val y = if (n.contentBottom == 0f) Page.TOP else snapToRow(n.contentBottom + Page.LINE)
        n.copy(texts = n.texts + TextBlock(System.currentTimeMillis(), Page.MARGIN + 14f, y, Page.W - Page.MARGIN - 124f, text))
    }

    fun addImage(noteId: String, uri: Uri) = viewModelScope.launch {
        val r = media.importImage(uri)
        if (r == null) message.value = "Obrázok sa nepodarilo načítať."
        else { val w = if (r.second > 1.2f) 460f else 620f; addItem(noteId, ItemKind.IMAGE, r.first, w, w * r.second) }
    }

    /** Every PDF page becomes one note in a folder named after the file. */
    fun importPdf(uri: Uri, onFirst: (String) -> Unit) = viewModelScope.launch {
        val title = runCatching {
            getApplication<Application>().contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()?.removeSuffix(".pdf")?.removeSuffix(".PDF")?.take(50) ?: "PDF"
        message.value = "Otváram PDF…"
        val t0 = System.currentTimeMillis()
        var first: String? = null
        val n = runCatching {
            media.importPdf(uri) { file, ratio, page, count ->
                val note = Note(
                    id = UUID.randomUUID().toString(), created = t0 + page, updated = t0 + page, paper = Paper.BLANK, pageColor = 0xFFFFFFFF.toInt(),
                    fontId = settings.defaultFont.value, textSize = TextSize.MEDIUM, inkColor = settings.newInk.value, texts = emptyList(), strokes = emptyList(),
                    name = if (count == 1) title else "$title – strana $page", folder = title, background = file, backgroundRatio = ratio,
                )
                put(note)
                if (first == null) first = note.id
                message.value = "PDF: strana $page z $count"
            }
        }.getOrDefault(0)
        message.value = if (n == 0) "PDF sa nepodarilo otvoriť. Možno je chránené heslom." else "PDF je v priečinku „$title“."
        first?.let { addFolder(title); openBook(title); onFirst(it) }
    }

    // ---- Sound ----
    fun record(noteId: String) { if (!audio.start(noteId, settings.audioHigh.value)) message.value = "Nahrávanie sa nepodarilo spustiť." }
    fun stopRecording() { audio.stop()?.let { (id, clip) -> meta(id) { it.copy(audio = it.audio + clip, updated = System.currentTimeMillis()) } } }

    // ---- Search in handwriting ----
    /** Reads the drawing in the background so it can be found by search. Never downloads anything by itself. */
    fun indexInk(id: String) {
        val n = note(id) ?: return
        if (!settings.searchInk.value || n.strokes.size !in 2..900) return
        viewModelScope.launch {
            if (!handwriting.ready()) return@launch
            val text = handwriting.recognizeLines(n.strokes.filter { it.tool.isInk && it.tool != Tool.HIGHLIGHTER && it.count > 1 }, Page.W, Page.H)
            if (text != n.inkText) meta(id) { it.copy(inkText = text) }
        }
    }

    // ---- Reminder ----
    fun remind(id: String, at: Long) { meta(id) { it.copy(reminder = at) }; note(id)?.let { Reminders.sync(getApplication(), it) } }

    // ---- Sharing and backup ----
    fun sharePdf(ctx: Context, notes: List<Note>, title: String) = viewModelScope.launch {
        message.value = "Pripravujem PDF…"
        val r = withContext(Dispatchers.IO) { runCatching { exporter.pdf(notes, title) { Fonts.get(it.fontId, myFont.font.value) } } }
        message.value = null
        r.onSuccess { exporter.share(ctx, it, "application/pdf") }.onFailure { message.value = "PDF sa nepodarilo vytvoriť." }
    }

    fun sharePng(ctx: Context, n: Note) = viewModelScope.launch {
        val r = withContext(Dispatchers.IO) { runCatching { exporter.png(n, Fonts.get(n.fontId, myFont.font.value)) } }
        r.onSuccess { exporter.share(ctx, it, "image/png") }.onFailure { message.value = "Obrázok sa nepodarilo vytvoriť." }
    }

    fun backupTo(uri: Uri) = viewModelScope.launch {
        flush()
        val list = _all.value
        val ok = withContext(Dispatchers.IO) { runCatching { backup.write(uri, list) }.isSuccess }
        if (ok) settings.lastBackup.set(System.currentTimeMillis())
        message.value = if (ok) "Záloha je hotová (${list.size} poznámok)." else "Záloha sa nepodarila."
    }

    /** Adds notes from a backup; an existing note is only replaced by a newer version of itself. */
    fun restoreFrom(uri: Uri) = viewModelScope.launch {
        val list = withContext(Dispatchers.IO) { runCatching { backup.read(uri) }.getOrNull() }
        if (list == null) { message.value = "Súbor sa nepodarilo prečítať."; return@launch }
        var k = 0
        for (n in list) { val mine = note(n.id); if (mine == null || mine.updated < n.updated) { put(n); k++; Reminders.sync(getApplication(), n) } }
        publish(_all.value.sortedBy { it.created })
        settings.folders.set(settings.folders.value + list.map { it.folder }.filter { it.isNotBlank() })
        message.value = "Obnovených poznámok: $k"
    }

    override fun onCleared() { stopRecording(); audio.close(); flush(); cleared = true }

    /** Removes notes the user opened but never wrote in, so the book doesn't fill with blank pages. */
    fun dropIfEmpty(id: String?) {
        val n = note(id) ?: return
        if (n.isEmpty && _notes.value.size > 1 && audio.recording.value?.noteId != n.id) purge(n.id)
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
        openBook(null)
        val list = _notes.value
        return when (settings.openAction.value) {
            OpenAction.CONTINUE -> note(settings.lastNoteId)?.takeIf { it.trashed == 0L }?.id ?: list.maxByOrNull { it.updated }?.id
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
