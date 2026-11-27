package com.foldnotes.app.font

import java.io.ByteArrayOutputStream

/** One glyph: polygon contours (on-curve points only) in font units, y up. */
class GlyphOutline(val code: Int, val advance: Int, val contours: List<IntArray>) // contour = x0,y0,x1,y1,...

/**
 * Minimal TrueType writer: enough for Android's font stack to load a font made of filled polygons.
 * Tables: OS/2 cmap glyf head hhea hmtx loca maxp name post. Glyph 0 is .notdef, glyph 1 is space.
 */
object TtfWriter {
    const val UPM = 1000
    const val ASCENT = 950
    const val DESCENT = -300

    fun build(family: String, glyphsIn: List<GlyphOutline>, spaceAdvance: Int = 320): ByteArray {
        val glyphs = ArrayList<GlyphOutline>()
        glyphs += GlyphOutline(-1, 500, emptyList())
        glyphs += GlyphOutline(0x20, spaceAdvance, emptyList())
        glyphsIn.filter { it.code != 0x20 && it.code in 1..0xFFFE }.distinctBy { it.code }.sortedBy { it.code }.forEach { glyphs += it }
        val n = glyphs.size

        // glyf + loca
        val glyf = Buf()
        val loca = IntArray(n + 1)
        var gxMin = 0; var gyMin = 0; var gxMax = 0; var gyMax = 0; var first = true
        var maxPts = 0; var maxCont = 0
        val lsbs = IntArray(n)
        for ((gi, g) in glyphs.withIndex()) {
            loca[gi] = glyf.size
            val cs = g.contours.filter { it.size >= 6 }
            if (cs.isEmpty()) continue
            var xMin = Int.MAX_VALUE; var yMin = Int.MAX_VALUE; var xMax = Int.MIN_VALUE; var yMax = Int.MIN_VALUE
            var pts = 0
            for (c in cs) for (i in c.indices step 2) {
                xMin = minOf(xMin, c[i]); xMax = maxOf(xMax, c[i]); yMin = minOf(yMin, c[i + 1]); yMax = maxOf(yMax, c[i + 1]); pts++
            }
            lsbs[gi] = xMin
            maxPts = maxOf(maxPts, pts); maxCont = maxOf(maxCont, cs.size)
            if (first) { gxMin = xMin; gyMin = yMin; gxMax = xMax; gyMax = yMax; first = false } else {
                gxMin = minOf(gxMin, xMin); gyMin = minOf(gyMin, yMin); gxMax = maxOf(gxMax, xMax); gyMax = maxOf(gyMax, yMax)
            }
            glyf.i16(cs.size); glyf.i16(xMin); glyf.i16(yMin); glyf.i16(xMax); glyf.i16(yMax)
            var end = -1
            for (c in cs) { end += c.size / 2; glyf.u16(end) }
            glyf.u16(0) // no instructions
            repeat(pts) { glyf.u8(0x01) } // on-curve, 16-bit signed deltas
            var px = 0
            for (c in cs) for (i in c.indices step 2) { glyf.i16(c[i] - px); px = c[i] }
            var py = 0
            for (c in cs) for (i in c.indices step 2) { glyf.i16(c[i + 1] - py); py = c[i + 1] }
            glyf.pad4()
        }
        loca[n] = glyf.size
        val locaB = Buf().apply { loca.forEach { u32(it.toLong()) } }

        val advMax = glyphs.maxOf { it.advance }
        val hmtx = Buf().apply { glyphs.forEachIndexed { i, g -> u16(g.advance); i16(lsbs[i]) } }

        val head = Buf().apply {
            u32(0x00010000); u32(0x00010000); u32(0) /*checkSumAdjustment*/; u32(0x5F0F3CF5)
            u16(0x000B); u16(UPM)
            u32(0); u32(0); u32(0); u32(0) // created, modified
            i16(gxMin); i16(gyMin); i16(gxMax); i16(gyMax)
            u16(0); u16(8); i16(2); i16(1) /*long loca*/; i16(0)
        }
        val hhea = Buf().apply {
            u32(0x00010000); i16(ASCENT); i16(DESCENT); i16(0)
            u16(advMax); i16(gxMin); i16(0); i16(gxMax)
            i16(1); i16(0); i16(0); i16(0); i16(0); i16(0); i16(0); i16(0); u16(n)
        }
        val maxp = Buf().apply {
            u32(0x00010000); u16(n); u16(maxPts); u16(maxCont); u16(0); u16(0); u16(2)
            repeat(8) { u16(0) }
        }
        val codes = glyphs.drop(1).map { it.code }
        val os2 = Buf().apply {
            u16(4); i16(glyphs.map { it.advance }.average().toInt()); u16(400); u16(5); u16(0)
            i16(650); i16(600); i16(0); i16(75); i16(650); i16(600); i16(0); i16(350); i16(50); i16(260)
            i16(0); repeat(10) { u8(0) }
            u32(0x00000007); u32(0); u32(0); u32(0) // Basic Latin, Latin-1, Latin Extended-A
            u8('F'.code); u8('N'.code); u8('O'.code); u8('T'.code)
            u16(0x0040); u16(codes.min()); u16(codes.max())
            i16(ASCENT); i16(DESCENT); i16(0); u16(ASCENT); u16(-DESCENT)
            u32(0x00000003); u32(0) // Latin 1, Latin 2
            i16(500); i16(750); u16(0); u16(0x20); u16(1)
        }
        val post = Buf().apply { u32(0x00030000); u32(0); i16(-100); i16(50); repeat(5) { u32(0) } }
        val cmap = buildCmap(glyphs)
        val name = buildName(family)

        val tables = sortedMapOf(
            "OS/2" to os2.bytes(), "cmap" to cmap, "glyf" to glyf.bytes(), "head" to head.bytes(),
            "hhea" to hhea.bytes(), "hmtx" to hmtx.bytes(), "loca" to locaB.bytes(), "maxp" to maxp.bytes(),
            "name" to name, "post" to post.bytes(),
        )
        val out = Buf()
        val numTables = tables.size
        var pow = 1; var log = 0
        while (pow * 2 <= numTables) { pow *= 2; log++ }
        out.u32(0x00010000); out.u16(numTables); out.u16(pow * 16); out.u16(log); out.u16(numTables * 16 - pow * 16)
        var offset = 12 + 16 * numTables
        val headOffsetHolder = IntArray(1)
        for ((tag, data) in tables) {
            tag.forEach { out.u8(it.code) }
            out.u32(checksum(data)); out.u32(offset.toLong()); out.u32(data.size.toLong())
            if (tag == "head") headOffsetHolder[0] = offset
            offset += (data.size + 3) and 3.inv()
        }
        for ((_, data) in tables) { out.raw(data); out.pad4() }
        val font = out.bytes()
        val adj = (0xB1B0AFBAL - checksum(font)) and 0xFFFFFFFFL
        val p = headOffsetHolder[0] + 8
        font[p] = (adj ushr 24).toByte(); font[p + 1] = (adj ushr 16).toByte(); font[p + 2] = (adj ushr 8).toByte(); font[p + 3] = adj.toByte()
        return font
    }

    private fun buildCmap(glyphs: List<GlyphOutline>): ByteArray {
        // Format 4, one segment per code point (plus the 0xFFFF terminator).
        val pairs = glyphs.withIndex().filter { it.value.code in 0..0xFFFE }.map { it.value.code to it.index }.sortedBy { it.first }
        val seg = pairs.size + 1
        var pow = 1; var log = 0
        while (pow * 2 <= seg) { pow *= 2; log++ }
        val sub = Buf()
        val len = 16 + seg * 8
        sub.u16(4); sub.u16(len); sub.u16(0); sub.u16(seg * 2); sub.u16(pow * 2); sub.u16(log); sub.u16(seg * 2 - pow * 2)
        pairs.forEach { sub.u16(it.first) }; sub.u16(0xFFFF)
        sub.u16(0)
        pairs.forEach { sub.u16(it.first) }; sub.u16(0xFFFF)
        pairs.forEach { sub.u16((it.second - it.first) and 0xFFFF) }; sub.u16(1)
        repeat(seg) { sub.u16(0) }
        val b = Buf()
        b.u16(0); b.u16(2)
        b.u16(0); b.u16(3); b.u32(20)
        b.u16(3); b.u16(1); b.u32(20)
        b.raw(sub.bytes())
        return b.bytes()
    }

    private fun buildName(family: String): ByteArray {
        val ps = family.filter { it.isLetterOrDigit() }.ifEmpty { "MyHand" } + "-Regular"
        val recs = listOf(1 to family, 2 to "Regular", 3 to "$family Regular", 4 to "$family Regular", 6 to ps)
        val strings = recs.map { it.second.toByteArray(Charsets.UTF_16BE) }
        val b = Buf()
        b.u16(0); b.u16(recs.size); b.u16(6 + 12 * recs.size)
        var off = 0
        recs.forEachIndexed { i, r ->
            b.u16(3); b.u16(1); b.u16(0x409); b.u16(r.first); b.u16(strings[i].size); b.u16(off); off += strings[i].size
        }
        strings.forEach { b.raw(it) }
        return b.bytes()
    }

    private fun checksum(d: ByteArray): Long {
        var sum = 0L
        var i = 0
        while (i < d.size) {
            var v = 0L
            for (k in 0 until 4) v = (v shl 8) or ((if (i + k < d.size) d[i + k].toInt() and 0xFF else 0).toLong())
            sum = (sum + v) and 0xFFFFFFFFL
            i += 4
        }
        return sum
    }

    private class Buf {
        private val o = ByteArrayOutputStream()
        val size get() = o.size()
        fun u8(v: Int) = o.write(v and 0xFF)
        fun u16(v: Int) { o.write((v ushr 8) and 0xFF); o.write(v and 0xFF) }
        fun i16(v: Int) = u16(v.coerceIn(-32768, 32767) and 0xFFFF)
        fun u32(v: Long) { o.write(((v ushr 24) and 0xFF).toInt()); o.write(((v ushr 16) and 0xFF).toInt()); o.write(((v ushr 8) and 0xFF).toInt()); o.write((v and 0xFF).toInt()) }
        fun u32(v: Int) = u32(v.toLong() and 0xFFFFFFFFL)
        fun raw(b: ByteArray) = o.write(b, 0, b.size)
        fun pad4() { while (o.size() % 4 != 0) o.write(0) }
        fun bytes(): ByteArray = o.toByteArray()
    }
}
