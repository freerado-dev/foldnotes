package com.foldnotes.app.data

import android.content.Context
import com.foldnotes.app.model.Paper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class OpenAction(val label: String) {
    CONTINUE("…pokračuje tam, kde si skončil"),
    LATEST("…otvorí poslednú poznámku"),
    NEAREST("…otvorí najbližšiu poznámku"),
    ALL("…otvorí Všetky poznámky"),
    NEW("…vytvorí novú poznámku"),
}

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

    var lastNoteId: String?
        get() = p.getString("lastNote", null)
        set(v) { p.edit().putString("lastNote", v).apply() }

    var welcomed: Boolean
        get() = p.getBoolean("welcomed", false)
        set(v) { p.edit().putBoolean("welcomed", v).apply() }
}
