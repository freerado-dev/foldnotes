package com.foldnotes.app

import com.foldnotes.app.model.*
import com.foldnotes.app.sync.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.net.URLDecoder
import java.nio.file.Files
import java.util.UUID
import kotlin.concurrent.thread

class SyncTest {
    private class Entry(val id: String, val place: Place, val name: String, var data: ByteArray, var deleted: Boolean = false, var trashed: Boolean = false, var rev: Int = 0)

    private class FakeCloud : Cloud {
        var root = "root1"; val files = ArrayList<Entry>(); var n = 0; var hidden = emptySet<String>(); var beforeStat: () -> Unit = {}
        private fun r(e: Entry) = RemoteFile(e.id, e.name, SyncEngine.md5(e.data), "%05d".format(e.rev), 1L, e.deleted)
        override fun open(state: SyncState) = root
        override fun list(place: Place) = files.filter { it.place == place && !it.trashed && it.id !in hidden }.map(::r)
        override fun stat(id: String): RemoteFile? { beforeStat(); return files.firstOrNull { it.id == id && !it.trashed }?.let(::r) }
        override fun read(id: String) = files.first { it.id == id }.data
        override fun readTo(id: String, file: File) = file.writeBytes(read(id))
        override fun create(place: Place, name: String, data: ByteArray) = Entry("f${n++}", place, name, data, rev = n).also { files += it }.let(::r)
        override fun createFrom(place: Place, name: String, file: File) = create(place, name, file.readBytes())
        override fun update(id: String, data: ByteArray, deleted: Boolean) = files.first { it.id == id }.let { it.data = data; it.deleted = deleted; it.rev = ++n; r(it) }
        override fun trash(id: String) { files.first { it.id == id }.trashed = true }
        fun note(id: String) = files.first { it.name == "$id.json" && !it.trashed }
    }

    private class Device(val cloud: Cloud) : Local {
        val dir: File = Files.createTempDirectory("sync").toFile()
        val state = SyncState(File(dir, "state.json"))
        val l = LinkedHashMap<String, Note>(); var glyphs = "{}"; var fresh = emptySet<String>()
        override fun notes() = l.values.toList()
        override fun complete() = true
        override fun put(new: Note, old: Note?): Boolean { if (l[new.id] !== old) return false; l[new.id] = new; return true }
        override fun remove(old: Note) = l.remove(old.id) != null
        override fun media(name: String) = File(dir, name)
        override fun mediaArrived() {}
        override fun font() = glyphs
        override fun setFont(json: String) { glyphs = json }
        override fun welcome() = fresh
        fun sync() = SyncEngine(cloud, this, state).run()
        fun edit(id: String, text: String, at: Long) { l[id] = l[id]!!.copy(updated = at, texts = listOf(TextBlock(1, 0f, 0f, 100f, text))) }
        fun purge(id: String) { l.remove(id); state.purge(id) }
        fun text(id: String) = l[id]?.texts?.firstOrNull()?.text
    }

    private fun note(text: String, at: Long = 10) = Note(UUID.randomUUID().toString(), at, at, Paper.LINED, -1, "caveat", TextSize.MEDIUM, 1,
        if (text.isEmpty()) emptyList() else listOf(TextBlock(1, 0f, 0f, 100f, text)), emptyList())

    private fun two(text: String = "ahoj"): Triple<FakeCloud, Pair<Device, Device>, String> {
        val c = FakeCloud(); val a = Device(c); val b = Device(c); val n = note(text)
        a.l[n.id] = n; a.sync(); b.sync()
        assertEquals(text, b.text(n.id))
        return Triple(c, a to b, n.id)
    }

    @Test fun editsTravelBothWaysAndThenItIsQuiet() {
        val (_, d, id) = two(); val (a, b) = d
        b.edit(id, "z druhého", 20); b.sync(); a.sync(); assertEquals("z druhého", a.text(id))
        for (x in listOf(a, b)) x.sync().let { assertEquals(0, it.up + it.down + it.conflicts + it.errors) }
    }

    @Test fun bothEditedKeepsBoth() {
        val (_, d, id) = two(); val (a, b) = d
        a.edit(id, "A", 20); b.edit(id, "B", 30); a.sync()
        assertEquals(1, b.sync().conflicts); a.sync()
        for (x in listOf(a, b)) assertEquals(setOf("A", "B"), x.l.values.map { it.texts[0].text }.toSet())
        assertEquals("B", a.text(id)); assertEquals(0, a.sync().up + b.sync().up)
    }

    @Test fun deletedForGoodDisappearsButAnEditSavesIt() {
        val (c, d, id) = two(); val (a, b) = d
        a.purge(id); a.sync(); assertTrue(c.note(id).deleted); b.sync(); assertTrue(b.l.isEmpty()); a.sync(); assertTrue(a.l.isEmpty())
        val (_, e, id2) = two(); e.first.purge(id2); e.first.sync(); e.second.edit(id2, "ešte píšem", 50); e.second.sync(); e.first.sync()
        assertEquals("ešte píšem", e.first.text(id2))
    }

    @Test fun losingTheFolderNeverDeletesNotes() {
        val (c, d, id) = two(); val (a, b) = d
        c.files.forEach { it.trashed = true }; a.sync(); b.sync(); assertEquals("ahoj", a.text(id)); assertEquals("ahoj", b.text(id))
        c.files.clear(); c.root = "root2"; a.sync(); b.sync(); assertEquals("ahoj", b.text(id)); assertEquals(1, c.files.size)
    }

    @Test fun aNoteMissingLocallyComesBack() {
        val (_, d, id) = two(); d.first.l.remove(id); d.first.sync(); assertEquals("ahoj", d.first.text(id))
    }

    @Test fun slowListingMakesNoDuplicatesOrConflicts() {
        val (c, d, id) = two(); val a = d.first
        c.hidden = setOf(c.note(id).id); a.edit(id, "nové", 20); a.sync(); a.edit(id, "novšie", 30); a.sync()
        assertEquals(1, c.files.size); assertEquals(1, a.l.size); assertTrue(String(c.note(id).data).contains("novšie"))
    }

    @Test fun someoneWritesBetweenListingAndUpload() {
        val (c, d, id) = two(); val (a, b) = d
        a.edit(id, "A", 20); b.edit(id, "B", 30)
        c.beforeStat = { c.beforeStat = {}; b.sync() }
        a.sync(); b.sync()
        assertEquals(setOf("A", "B"), a.l.values.map { it.texts[0].text }.toSet()); assertEquals(2, b.l.size)
    }

    @Test fun picturesTravelAndBadNamesAreIgnored() {
        val c = FakeCloud(); val a = Device(c); val b = Device(c)
        a.media("x.jpg").writeBytes(byteArrayOf(1, 2, 3))
        val n = note("s obrázkom").let { it.copy(items = listOf(PageItem(1, ItemKind.IMAGE, 0f, 0f, 9f, 9f, "x.jpg", 0), PageItem(2, ItemKind.IMAGE, 0f, 0f, 9f, 9f, "../zle.jpg", 0))) }
        a.l[n.id] = n; a.sync(); b.sync()
        assertTrue(b.media("x.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3))); assertEquals(listOf("x.jpg"), SyncEngine.files(n))
        a.l[n.id] = n.copy(items = emptyList(), updated = 99); a.sync(); assertTrue(c.files.any { it.name == "x.jpg" && it.trashed })
    }

    @Test fun welcomePagesAndBlankPagesStayHome() {
        val (c, _, _) = two(); val x = Device(c); val w = note("Vitaj"); val blank = note("")
        x.l[w.id] = w; x.l[blank.id] = blank; x.fresh = setOf(w.id); x.sync()
        assertFalse(w.id in x.l); assertTrue(blank.id in x.l); assertEquals(1, c.files.size)
    }

    @Test fun brokenRemoteFileIsLeftAloneAndOthersContinue() {
        val (c, d, id) = two(); val (a, b) = d
        c.note(id).data = "{nezmysel".toByteArray(); val m = note("druhá"); a.l[m.id] = m
        assertEquals(1, a.sync().errors); assertEquals("ahoj", a.text(id)); b.sync(); assertEquals("druhá", b.text(m.id))
    }

    @Test fun fontLettersAreMerged() {
        val c = FakeCloud(); val a = Device(c); val b = Device(c)
        a.glyphs = """{"a":[]}"""; b.glyphs = """{"b":[]}"""; a.sync(); b.sync(); a.sync()
        for (x in listOf(a, b)) assertEquals(setOf("a", "b"), JSONObject(x.glyphs).keys().asSequence().toSet())
    }

    @Test fun stateSurvivesRestart() {
        val (_, d, id) = two(); val s = SyncState(File(d.first.dir, "state.json"))
        assertEquals(d.first.state.base(id)!!.remote, s.base(id)!!.remote); assertEquals("root1", s.root)
    }

    /** A tiny imitation of the Drive REST API, to check the requests the app really sends. */
    private class Server {
        val files = LinkedHashMap<String, Pair<JSONObject, ByteArray>>(); val log = ArrayList<String>(); private val sessions = HashMap<String, JSONObject>(); private var n = 0
        val socket = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1")); val url = "http://127.0.0.1:${socket.localPort}"
        var flaky = 1
        init { thread(isDaemon = true) { while (true) { val s = runCatching { socket.accept() }.getOrNull() ?: break; s.use { runCatching { serve(it) }.onFailure { e -> log += "ERR $e" } } } } }
        private fun out(f: Pair<JSONObject, ByteArray>) = JSONObject(f.first.toString()).put("md5Checksum", SyncEngine.md5(f.second)).toString()
        private fun save(id: String, meta: JSONObject, data: ByteArray?): String {
            val old = files[id]; val m = old?.first ?: JSONObject().put("id", id).put("createdTime", "2026-12-25T10:00:00.000Z").put("trashed", false)
            meta.keys().forEach { k ->
                if (k == "appProperties") { val p = m.optJSONObject(k) ?: JSONObject(); val q = meta.getJSONObject(k); q.keys().forEach { if (q.isNull(it)) p.remove(it) else p.put(it, q.get(it)) }; m.put(k, p) } else m.put(k, meta.get(k))
            }
            m.put("modifiedTime", "2026-12-25T10:00:%02d.000Z".format(++n % 60))
            files[id] = m to (data ?: old?.second ?: ByteArray(0)); return out(files[id]!!)
        }
        private fun serve(s: java.net.Socket) {
            val i = s.getInputStream().buffered()
            fun line(): String { val b = StringBuilder(); while (true) { val c = i.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.append(c.toChar()) }; return b.toString() }
            val (m0, target) = line().split(' '); val h = HashMap<String, String>()
            while (true) { val l = line(); if (l.isEmpty()) break; h[l.substringBefore(':').lowercase()] = l.substringAfter(':').trim() }
            val body = i.readNBytes(h["content-length"]?.toInt() ?: 0); val method = h["x-http-method-override"] ?: m0
            val path = target.substringBefore('?'); val q = target.substringAfter('?', "").split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
            log += "$method $path"; var code = 200; var extra = ""; var res: ByteArray = "{}".toByteArray()
            val id = path.substringAfterLast('/')
            fun parts(): Pair<JSONObject, ByteArray> {
                val b = "--" + h["content-type"]!!.substringAfter("boundary="); val t = String(body, Charsets.ISO_8859_1).split(b)
                fun p(k: Int) = t[k].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1)
                return JSONObject(String(p(1))) to p(2)
            }
            when {
                h["authorization"] != "Bearer good" -> { code = 401; res = """{"error":{"message":"bad"}}""".toByteArray() }
                flaky-- == 1 -> code = 503
                path.startsWith("/session/") -> res = save("m${files.size}", sessions[id]!!, body).toByteArray()
                path.startsWith("/upload") && q["uploadType"] == "resumable" -> { sessions["s${sessions.size}"] = JSONObject(String(body)); extra = "Location: $url/session/s${sessions.size - 1}\r\n" }
                path.startsWith("/upload") -> parts().let { (m, d) -> res = save(if (method == "POST") "f${files.size}" else id, m, d).toByteArray() }
                method == "POST" -> res = save("d${files.size}", JSONObject(String(body)), null).toByteArray()
                method == "PATCH" -> res = save(id, JSONObject(String(body)), null).toByteArray()
                path == "/drive/v3/files" -> {
                    val w = q["q"]!!; val parent = Regex("'([^']+)' in parents").find(w)?.groupValues?.get(1); val kind = Regex("value='([^']+)'").find(w)?.groupValues?.get(1)
                    val l = files.values.filter { (m, _) -> !m.optBoolean("trashed") && (parent == null || m.optJSONArray("parents")?.optString(0) == parent) && (kind == null || m.optJSONObject("appProperties")?.optString("foldnotes") == kind) && ("mimeType!=" !in w || !m.optString("mimeType").endsWith("folder")) }
                    // Two per page, to check that paging works.
                    val from = q["pageToken"]?.toInt() ?: 0
                    res = JSONObject().put("files", JSONArray(l.drop(from).take(2).map { JSONObject(out(it)) })).apply { if (l.size > from + 2) put("nextPageToken", "${from + 2}") }.toString().toByteArray()
                }
                files[id] == null -> { code = 404; res = """{"error":{"message":"none","errors":[{"reason":"notFound"}]}}""".toByteArray() }
                q["alt"] == "media" -> res = files[id]!!.second
                else -> res = out(files[id]!!).toByteArray()
            }
            s.getOutputStream().apply { write("HTTP/1.1 $code X\r\n${extra}Content-Length: ${res.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(res); flush() }
        }
    }

    @Test fun driveRequestsWorkEndToEnd() {
        val s = Server(); val tokens = ArrayList<String?>()
        fun cloud() = DriveCloud({ rejected -> tokens += rejected; if (rejected == null && tokens.size == 1) "stale" else "good" }, s.url, realPatch = false)
        val a = Device(cloud()); val b = Device(cloud())
        a.media("x.jpg").writeBytes(ByteArray(300_000) { it.toByte() })
        repeat(5) { k -> note("Poznámka č. $k – ľščťž", 10L + k).let { a.l[it.id] = it } }
        val id = a.l.keys.first(); a.l[id] = a.l[id]!!.copy(items = listOf(PageItem(1, ItemKind.IMAGE, 0f, 0f, 9f, 9f, "x.jpg", 0)))
        a.sync(); b.sync()
        assertEquals(s.log.toString(), 5, b.l.size); assertEquals("Poznámka č. 0 – ľščťž", b.text(id)); assertEquals(300_000L, b.media("x.jpg").length())
        assertTrue("stale" in tokens.filterNotNull())
        assertEquals(listOf("FoldNotes", "Obrázky a zvuk", "Poznámky"), s.files.values.map { it.first.getString("name") }.filter { '.' !in it }.sorted())
        b.edit(id, "zmena", 40); b.sync(); a.sync(); assertEquals("zmena", a.text(id))
        a.purge(id); a.sync(); b.sync(); assertEquals(4, b.l.size)
        assertEquals(0, a.sync().let { it.up + it.down + it.errors })
        // Somebody throws the whole folder away: a new one is made and nothing is lost.
        s.files.values.forEach { it.first.put("trashed", true) }; a.sync(); b.sync(); assertEquals(4, a.l.size); assertEquals(4, b.l.size)
        s.socket.close()
    }
}
