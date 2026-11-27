package com.foldnotes.app.font

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.foldnotes.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A handwriting font. [scale] evens out the very different x-heights of script fonts. */
class HandFont(val id: String, val name: String, val tagline: String, val family: FontFamily, val scale: Float)

object Fonts {
    const val MINE = "mine"

    val all: List<HandFont> = listOf(
        HandFont("playwrite", "Playwrite SK", "Slovenské školské písanie, ako z písanky.", FontFamily(Font(R.font.hand_playwrite)), 0.78f),
        HandFont("caveat", "Caveat", "Ako keď si niečo rýchlo poznačíš.", FontFamily(Font(R.font.hand_caveat)), 1.18f),
        HandFont("patrick", "Patrick Hand", "Úhľadné paličkové písmo.", FontFamily(Font(R.font.hand_patrick)), 1.05f),
        HandFont("indie", "Indie Flower", "Hravé a priateľské.", FontFamily(Font(R.font.hand_indie)), 0.98f),
        HandFont("kalam", "Kalam", "Istá ruka, jasné ťahy.", FontFamily(Font(R.font.hand_kalam)), 0.95f),
        HandFont("dancing", "Dancing Script", "Prichádza s eleganciou podpisu.", FontFamily(Font(R.font.hand_dancing)), 1.05f),
        HandFont("sacramento", "Sacramento", "Tenké a slávnostné.", FontFamily(Font(R.font.hand_sacramento)), 1.38f),
        HandFont("greatvibes", "Great Vibes", "Ako na svadobnom oznámení.", FontFamily(Font(R.font.hand_greatvibes)), 1.25f),
        HandFont("amatic", "Amatic SC", "Zmestí veľa textu, lebo je úzke.", FontFamily(Font(R.font.hand_amatic)), 1.22f),
        HandFont("reenie", "Reenie Beanie", "Strapaté poznámky na okraj.", FontFamily(Font(R.font.hand_reenie)), 1.35f),
        HandFont("pangolin", "Pangolin", "Okrúhle a dobre čitateľné.", FontFamily(Font(R.font.hand_pangolin)), 0.98f),
        HandFont("marck", "Marck Script", "Starosvetský krasopis znova moderný.", FontFamily(Font(R.font.hand_marck)), 1.08f),
    )

    private val fallback get() = all[1]

    /** Looks up a font; "mine" resolves to the user's own handwriting once it has been built. */
    fun get(id: String, mine: HandFont?): HandFont =
        if (id == MINE) mine ?: fallback else all.firstOrNull { it.id == id } ?: fallback
}

/** The user's traced handwriting: strokes per character plus the TTF generated from them. */
class MyFontStore(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "myfont").apply { mkdirs() }
    private val glyphFile = File(dir, "glyphs.json")

    private val _glyphs = MutableStateFlow(load())
    val glyphs: StateFlow<Map<String, List<TracedStroke>>> = _glyphs

    private val _font = MutableStateFlow<HandFont?>(null)
    val font: StateFlow<HandFont?> = _font

    init { rebuild() }

    fun set(ch: String, strokes: List<TracedStroke>) {
        val m = _glyphs.value.toMutableMap()
        if (strokes.isEmpty()) m.remove(ch) else m[ch] = strokes
        _glyphs.value = m
        save(m)
    }

    fun clearAll() { _glyphs.value = emptyMap(); save(emptyMap()); rebuild() }

    /** Writes a fresh TTF (new file name so Android doesn't serve a cached typeface) and loads it. */
    fun rebuild() {
        val g = _glyphs.value
        dir.listFiles { f -> f.name.endsWith(".ttf") }?.forEach { it.delete() }
        if (g.keys.none { it.length == 1 && it[0].isLetterOrDigit() }) { _font.value = null; return }
        runCatching {
            val bytes = TtfWriter.build("Moj rukopis", GlyphBuilder.buildGlyphs(g))
            val f = File(dir, "mine-${System.currentTimeMillis()}.ttf")
            f.writeBytes(bytes)
            val tf = android.graphics.Typeface.createFromFile(f)
            _font.value = HandFont(Fonts.MINE, "Môj rukopis", "Tvoje vlastné písmo, obkreslené prstom.", FontFamily(tf), 1.0f)
        }.onFailure { _font.value = null }
    }

    private fun load(): Map<String, List<TracedStroke>> = runCatching {
        val o = JSONObject(glyphFile.readText())
        o.keys().asSequence().associateWith { k ->
            val arr = o.getJSONArray(k)
            (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val xs = s.getString("x").split(' ').map { it.toFloat() }.toFloatArray()
                val ys = s.getString("y").split(' ').map { it.toFloat() }.toFloatArray()
                TracedStroke(xs, ys, s.getDouble("r").toFloat())
            }
        }
    }.getOrDefault(emptyMap())

    private fun save(m: Map<String, List<TracedStroke>>) {
        val o = JSONObject()
        for ((k, v) in m) o.put(k, JSONArray().apply {
            v.forEach { s ->
                put(JSONObject().put("x", s.xs.joinToString(" ") { Math.round(it).toString() })
                    .put("y", s.ys.joinToString(" ") { Math.round(it).toString() }).put("r", s.r.toDouble()))
            }
        })
        glyphFile.writeText(o.toString())
    }
}
