package com.foldnotes.app

import com.foldnotes.app.font.GlyphBuilder
import com.foldnotes.app.font.TracedStroke
import com.foldnotes.app.font.TtfWriter
import com.foldnotes.app.model.AudioClip
import com.foldnotes.app.model.HandLayout
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.PageItem
import com.foldnotes.app.model.Shapes
import com.foldnotes.app.model.SmartText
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

    @Test fun oldAndNewNotesLoad() {
        // A note written by version 0.3 has none of the new fields.
        val old = NoteJson.fromJson(JSONObject("""{"v":1,"id":"a","created":1,"updated":2,"paper":"DOTS","texts":[{"id":1,"x":1,"y":2,"w":3,"t":"Ahoj"}],"strokes":[{"tool":"PENCIL","c":1,"s":3,"x":"10 20","y":"10 20","p":"50 50"}]}"""))
        assertEquals(0L, old.trashed); assertEquals(1, old.strokes.size); assertTrue(old.items.isEmpty())
        val n = old.copy(name = "Názov", folder = "Práca", tags = listOf("x", "y"), items = listOf(PageItem(7, ItemKind.STICKY, 1f, 2f, 3f, 4f, "text", 5)),
            audio = listOf(AudioClip(1, "a.m4a", 10, 20)), background = "b.jpg", backgroundRatio = 1.4f, starred = true, locked = true, reminder = 99, minHeight = 2000f)
        val back = NoteJson.fromJson(JSONObject(NoteJson.toJson(n).toString()))
        assertEquals(n.copy(strokes = emptyList(), texts = emptyList()), back.copy(strokes = emptyList(), texts = emptyList()))
    }

    @Test fun sumsAndLists() {
        assertEquals("37,5", SmartText.result("Spolu 12,5*3"))
        assertEquals("220", SmartText.result("200+10%"))
        assertEquals(null, SmartText.result("2026"))
        assertEquals("• mlieko\n• ", SmartText.onTyped("• mlieko\n", 9, true, true)?.text)
        assertEquals("☐ chlieb\n☐ ", SmartText.onTyped("[] chlieb\n", 10, true, true)?.text)
        assertEquals(listOf("dog" to "pes"), SmartText.cards("dog – pes\nnič"))
    }

    @Test fun preciseEraserSplitsLine() {
        val s = Stroke(Tool.FINELINER, 0, 4f, floatArrayOf(0f, 100f), floatArrayOf(0f, 0f), floatArrayOf(1f, 1f))
        assertEquals(2, Shapes.cut(s, 50f, 0f, 10f)!!.size)
        assertEquals(null, Shapes.cut(s, 50f, 90f, 10f))
    }

    @Test fun handwrittenLettersStayTogether() {
        val word = HandLayout.Line(1, Page.TOP, 110f, 160f, 2, true)
        // Next letter a bit lower and right behind the word, although its middle is already on another row.
        assertEquals(HandLayout.Place.Append(word), HandLayout.place(listOf(word), 190f, Page.TOP + 40f, 230f, Page.TOP + 130f, word, 220f, true))
        // Below the start of the line: next line of the same text.
        assertEquals(HandLayout.Place.Below(word), HandLayout.place(listOf(word), 120f, Page.TOP + 100f, 180f, Page.TOP + 190f, word, 220f, true))
        // Accidental dot far away.
        assertEquals(HandLayout.Place.Ignore, HandLayout.place(listOf(word), 700f, 900f, 702f, 903f, word, 220f, true))
        // Far away: a new text on a ruled row.
        assertTrue(HandLayout.place(listOf(word), 600f, 900f, 700f, 990f, word, 220f, true) is HandLayout.Place.New)
        fun ink(x: Float) = Stroke(Tool.FINELINER, 0, 4f, floatArrayOf(x, x + 40f), floatArrayOf(0f, 60f), floatArrayOf(1f, 1f))
        // Written over the old ink, right behind the typed text: must not overlap when read again.
        val j = HandLayout.join(listOf(ink(100f), ink(200f)), listOf(ink(170f)), 160f)
        assertTrue(j.last().minX > 240f)
    }
}
