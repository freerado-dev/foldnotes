package com.foldnotes.app.data

import android.content.Context
import com.foldnotes.app.model.Paper
import com.foldnotes.app.model.TextSize
import com.foldnotes.app.model.Tool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class OpenAction(val label: String) {
    CONTINUE("…pokračuje tam, kde si skončil"),
    LATEST("…otvorí poslednú poznámku"),
    NEAREST("…otvorí najbližšiu poznámku"),
    ALL("…otvorí Všetky poznámky"),
    NEW("…vytvorí novú poznámku"),
}

/** One stored preference. */
class Pref<T>(initial: T, private val store: (T) -> Unit) {
    private val f = MutableStateFlow(initial)
    val flow: StateFlow<T> = f
    val value: T get() = f.value
    fun set(v: T) { f.value = v; store(v) }
}

/** A favourite pen: everything needed to pick it up again with one tap. */
data class PenPreset(val tool: Tool, val color: Int, val size: Float, val style: Int)

/** Small persisted preferences, each exposed as a StateFlow. */
class Settings(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun str(key: String, def: String) = MutableStateFlow(p.getString(key, def) ?: def)
    private fun int(key: String, def: Int) = MutableStateFlow(p.getInt(key, def))
    private fun bool(key: String, def: Boolean) = MutableStateFlow(p.getBoolean(key, def))

    private val _open = MutableStateFlow(runCatching { OpenAction.valueOf(p.getString("open", "CONTINUE")!!) }.getOrDefault(OpenAction.CONTINUE))
    val openAction: StateFlow<OpenAction> = _open
    fun setOpenAction(v: OpenAction) { _open.value = v; p.edit().putString("open", v.name).apply() }

    private val _owner = str("owner", "")
    val owner: StateFlow<String> = _owner
    fun setOwner(v: String) { _owner.value = v; p.edit().putString("owner", v).apply() }

    private val _cover = int("cover", 0xFF1B1C1F.toInt())
    val coverColor: StateFlow<Int> = _cover
    fun setCoverColor(v: Int) { _cover.value = v; p.edit().putInt("cover", v).apply() }

    private val _band = int("band", 0xFF2F5BEA.toInt())
    val bandColor: StateFlow<Int> = _band
    fun setBandColor(v: Int) { _band.value = v; p.edit().putInt("band", v).apply() }

    private val _paper = MutableStateFlow(runCatching { Paper.valueOf(p.getString("paper", "LINED")!!) }.getOrDefault(Paper.LINED))
    val defaultPaper: StateFlow<Paper> = _paper
    fun setDefaultPaper(v: Paper) { _paper.value = v; p.edit().putString("paper", v.name).apply() }

    private val _pageColor = int("pageColor", 0xFFFBF8F1.toInt())
    val defaultPageColor: StateFlow<Int> = _pageColor
    fun setDefaultPageColor(v: Int) { _pageColor.value = v; p.edit().putInt("pageColor", v).apply() }

    private val _font = str("font", "playwrite")
    val defaultFont: StateFlow<String> = _font
    fun setDefaultFont(v: String) { _font.value = v; p.edit().putString("font", v).apply() }

    private val _showCover = bool("showCover", true)
    val showCover: StateFlow<Boolean> = _showCover
    fun setShowCover(v: Boolean) { _showCover.value = v; p.edit().putBoolean("showCover", v).apply() }

    /** When a stylus has been used, fingers stop drawing (palm rejection) unless this is on. */
    private val _fingerWithStylus = bool("fingerWithStylus", false)
    val fingerWithStylus: StateFlow<Boolean> = _fingerWithStylus
    fun setFingerWithStylus(v: Boolean) { _fingerWithStylus.value = v; p.edit().putBoolean("fingerWithStylus", v).apply() }

    private fun bp(k: String, d: Boolean) = Pref(p.getBoolean(k, d)) { p.edit().putBoolean(k, it).apply() }
    private fun ip(k: String, d: Int) = Pref(p.getInt(k, d)) { p.edit().putInt(k, it).apply() }
    private fun sp(k: String, d: String) = Pref(p.getString(k, d) ?: d) { p.edit().putString(k, it).apply() }

    // Appearance
    val theme = ip("theme", 0)                 // 0 system, 1 light, 2 dark
    val accent = ip("accent", 0xFF2F5BEA.toInt())
    val twoPages = bp("twoPages", true)
    val leftHanded = bp("leftHanded", false)
    val showDate = bp("showDate", true)
    val showMarks = bp("showMarks", true)
    val showNumbers = bp("showNumbers", true)
    val pageTurn = bp("pageTurn", true)

    // New notes
    val newTextSize = sp("newTextSize", TextSize.MEDIUM.name)
    val newInk = ip("newInk", 0xFF1F2A44.toInt())
    val askTemplate = bp("askTemplate", false)
    val saveLocation = bp("saveLocation", true)

    // Pens
    val shapeHold = bp("shapeHold", true)
    val holdMs = ip("holdMs", 550)
    /** Pens slide away as soon as something is drawn. */
    val autoTray = bp("autoTray", true)
    val trayTip = bp("trayTip", true)
    val scribbleErase = bp("scribbleErase", true)
    val smoothing = ip("smoothing", 1)         // 0 off, 1 light, 2 strong
    val pressure = bp("pressure", true)
    val eraserMode = ip("eraserMode", 0)       // 0 whole stroke, 1 precise, 2 highlighter only
    val eraserReturns = bp("eraserReturns", false)

    // Gestures
    val tapUndo = bp("tapUndo", true)
    val swipeUndo = bp("swipeUndo", true)
    val pinchMenu = bp("pinchMenu", true)
    val pinchFull = bp("pinchFull", true)
    val swipePages = bp("swipePages", true)

    // Writing
    val smartLists = bp("smartLists", true)
    val smartSums = bp("smartSums", true)
    val textStyles = bp("textStyles", true)
    val hwLang = sp("hwLang", "sk")
    val hwDelay = ip("hwDelay", 1200)
    val searchInk = bp("searchInk", true)

    // Sound
    val audioHigh = bp("audioHigh", false)
    val replayInk = bp("replayInk", true)

    // Privacy and housekeeping
    val appLock = bp("appLock", false)
    val hideRecents = bp("hideRecents", false)
    val keepAwake = bp("keepAwake", false)
    val trashDays = ip("trashDays", 30)
    val lastBackup = Pref(p.getLong("lastBackup", 0L)) { p.edit().putLong("lastBackup", it).apply() }

    // Google Drive; an empty account means sync is off
    val driveAccount = sp("driveAccount", "")
    val lastSync = Pref(p.getLong("lastSync", 0L)) { p.edit().putLong("lastSync", it).apply() }
    val welcomeIds = Pref(p.getStringSet("welcomeIds", emptySet())!!.toSet()) { p.edit().putStringSet("welcomeIds", it).apply() }

    // List of notes
    val grid = bp("grid", true)
    val sort = ip("sort", 0)
    /** Folders that exist even when empty. */
    val folders = Pref(p.getStringSet("folders", emptySet())!!.toSet()) { p.edit().putStringSet("folders", it).apply() }

    val pens: Pref<List<PenPreset>> = Pref(
        (p.getString("pens", null) ?: "FOUNTAIN,-14934751,6,0;HIGHLIGHTER,-869840,30,0;FINELINER,-2078658,3.5,0").split(';').mapNotNull { row ->
            val a = row.split(',')
            runCatching { PenPreset(Tool.valueOf(a[0]), a[1].toInt(), a[2].toFloat(), a[3].toInt()) }.getOrNull()
        },
    ) { l -> p.edit().putString("pens", l.joinToString(";") { "${it.tool.name},${it.color},${it.size},${it.style}" }).apply() }

    val myColors: Pref<List<Int>> = Pref((p.getString("myColors", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }) { l -> p.edit().putString("myColors", l.joinToString(",")).apply() }

    var lastNoteId: String?
        get() = p.getString("lastNote", null)
        set(v) { p.edit().putString("lastNote", v).apply() }

    var welcomed: Boolean
        get() = p.getBoolean("welcomed", false)
        set(v) { p.edit().putBoolean("welcomed", v).apply() }
}
