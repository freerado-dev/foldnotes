package com.foldnotes.app

import com.foldnotes.app.font.GlyphBuilder
import com.foldnotes.app.font.TracedStroke
import com.foldnotes.app.font.TtfWriter
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.NoteJson
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import com.foldnotes.app.model.Stroke
import com.foldnotes.app.model.TextBlock
import com.foldnotes.app.model.TextSize
import com.foldnotes.app.model.Tool
import com.foldnotes.app.model.snapToRow
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun line(vararg p: Float) = TracedStroke(FloatArray(p.size / 2) { p[2 * it] }, FloatArray(p.size / 2) { p[2 * it + 1] }, 28f)

    @Test fun fontHasComposedSlovakLetters() {
        val g = GlyphBuilder.buildGlyphs(mapOf(
            "l" to listOf(line(500f, 150f, 500f, 950f)),
            "c" to listOf(line(650f, 500f, 400f, 520f, 380f, 900f, 650f, 940f)),
            "´" to listOf(line(450f, 420f, 560f, 300f)),
            "ˇ" to listOf(line(380f, 300f, 480f, 400f, 580f, 300f)),
            "'" to listOf(line(500f, 200f, 480f, 330f)),
        ))
        val codes = g.map { it.code.toChar() }.toSet()
        assertTrue(codes.containsAll(listOf('l', 'c', 'ĺ', 'ľ', 'č')))
        val ttf = TtfWriter.build("Test", g)
        assertEquals(0x00010000, (ttf[0].toInt() shl 24) or (ttf[1].toInt() shl 16) or (ttf[2].toInt() shl 8) or ttf[3].toInt())
    }

    @Test fun noteRoundTrip() {
        val n = Note("x", 1, 2, Paper.GRID, 0xFFFFFFFF.toInt(), "caveat", TextSize.LARGE, 0xFF000000.toInt(),
            listOf(TextBlock(5, 100f, Page.TOP, 800f, "Ahoj ľudia")),
            listOf(Stroke(Tool.FOUNTAIN, 0xFF112233.toInt(), 6f, floatArrayOf(1f, 2.5f), floatArrayOf(3f, 4f), floatArrayOf(0.5f, 0.75f))), 48.1, 17.1)
        val back = NoteJson.fromJson(JSONObject(NoteJson.toJson(n).toString()))
        assertEquals("Ahoj ľudia", back.title)
        assertEquals(Paper.GRID, back.paper)
        assertEquals(2.5f, back.strokes[0].xs[1], 0.01f)
        assertEquals(48.1, back.lat!!, 1e-9)
    }

    @Test fun rowsSnap() {
        assertEquals(Page.TOP, snapToRow(Page.TOP + 10f), 0.01f)
        assertEquals(Page.TOP + Page.LINE, snapToRow(Page.TOP + Page.LINE + 1f), 0.01f)
    }

    @Test fun eraserHit() {
        val s = Stroke(Tool.FINELINER, 0, 4f, floatArrayOf(0f, 100f), floatArrayOf(0f, 0f), floatArrayOf(1f, 1f))
        assertTrue(s.hit(50f, 5f, 4f))
        assertTrue(!s.hit(50f, 40f, 4f))
    }
}
