package com.foldnotes.app.sync

import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.NoteJson
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Where a file lives inside the FoldNotes folder in the cloud. */
enum class Place { ROOT, NOTES, MEDIA }

class RemoteFile(val id: String, val name: String, val md5: String, val modified: String, val created: Long, val deleted: Boolean)

/** The cloud side. Plain blocking calls, no Android classes, so a Mac app can use the same code. */
interface Cloud {
    /** Finds or creates the folders and returns the id of the main one. */
    fun open(state: SyncState): String
    fun list(place: Place): List<RemoteFile>
    /** Current state of one file, or null when it is gone or in the trash. */
    fun stat(id: String): RemoteFile?
    fun read(id: String): ByteArray
    fun readTo(id: String, file: File)
    fun create(place: Place, name: String, data: ByteArray): RemoteFile
    fun createFrom(place: Place, name: String, file: File): RemoteFile
    fun update(id: String, data: ByteArray, deleted: Boolean): RemoteFile
    fun trash(id: String)
}

/** The notes on this device. */
interface Local {
    fun notes(): List<Note>
    /** False when some stored note could not be read; then nothing in the cloud may be cleaned up. */
    fun complete(): Boolean
    /** Stores [new] unless the note is no longer exactly [old] (the user has just edited it). Must be on disk when it returns. */
    fun put(new: Note, old: Note?): Boolean
    fun remove(old: Note): Boolean
    fun media(name: String): File
    fun mediaArrived()
    fun font(): String
    fun setFont(json: String)
    /** Untouched welcome pages; pointless once the user's real notes arrive from another device. */
    fun welcome(): Set<String>
}

/** What both sides looked like after the last sync. Kept in one small file. */
class SyncState(private val file: File) {
    class Base(val local: String, val remote: String, val fileId: String)

    var root = ""; var folders = mapOf<Place, String>()
    private val base = HashMap<String, Base>()
    private val purged = HashSet<String>()

    init {
        runCatching {
            val o = JSONObject(file.readText())
            root = o.optString("root")
            o.optJSONObject("folders")?.let { f -> folders = f.keys().asSequence().associate { Place.valueOf(it) to f.getString(it) } }
            o.getJSONObject("base").let { b -> b.keys().forEach { k -> val a = b.getJSONArray(k); base[k] = Base(a.getString(0), a.getString(1), a.getString(2)) } }
            o.getJSONArray("purged").let { a -> for (i in 0 until a.length()) purged += a.getString(i) }
        }
    }

    @Synchronized fun base(id: String) = base[id]
    @Synchronized fun setBase(id: String, local: String, r: RemoteFile, md5: String = r.md5) { base[id] = Base(local, md5, r.id) }
    @Synchronized fun drop(id: String) { base.remove(id); purged.remove(id) }
    @Synchronized fun isFresh() = base.isEmpty()
    @Synchronized fun isPurged(id: String) = id in purged
    @Synchronized fun purgedIds() = purged.toSet()
    /** The user deleted this note for good on this device. */
    @Synchronized fun purge(id: String) { purged += id; save() }
    @Synchronized fun unpurge(id: String) { if (purged.remove(id)) save() }
    @Synchronized fun reset(newRoot: String) { base.clear(); purged.clear(); root = newRoot; save() }
    @Synchronized fun save() {
        val o = JSONObject().put("root", root)
            .put("folders", JSONObject().apply { folders.forEach { (k, v) -> put(k.name, v) } })
            .put("base", JSONObject().apply { base.forEach { (k, b) -> put(k, JSONArray(listOf(b.local, b.remote, b.fileId))) } })
            .put("purged", JSONArray(purged.toList()))
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(file)
    }
}

class SyncResult(val up: Int, val down: Int, val conflicts: Int, val errors: Int)

/**
 * Two-way sync. Every note is compared with what it looked like after the last sync, so it is known which side changed.
 * - Changed on one side: that version wins.
 * - Changed on both: the newer one stays and the other is kept as a separate copy. Nothing is thrown away.
 * - A note only disappears elsewhere when it was deleted for good inside the app. A file or folder missing
 *   from Drive is never taken as a wish to delete; it is uploaded again.
 */
class SyncEngine(private val cloud: Cloud, private val local: Local, private val state: SyncState) {
    private var up = 0; private var down = 0; private var conflicts = 0; private var errors = 0
    private var again = false
    private var steps = 0

    fun run(): SyncResult {
        try {
            val root = cloud.open(state)
            if (root != state.root) state.reset(root)
            for (i in 0 until 3) { again = false; errors = 0; pass(); if (!again) break }
            return SyncResult(up, down, conflicts, errors)
        } finally { state.save() }
    }

    /** One bad file must not block the others; problems with the connection or account end the whole run. */
    private fun guard(f: () -> Unit) { try { f() } catch (e: BadFile) { errors++ } }
    private class BadFile : Exception()

    private fun pass() {
        val remote = cloud.list(Place.NOTES).filter { it.name.endsWith(".json") && ID.matches(it.name.removeSuffix(".json")) }
            .groupBy { it.name.removeSuffix(".json") }
            .mapValues { (id, l) -> l.firstOrNull { it.id == state.base(id)?.fileId } ?: l.maxBy { it.modified } }
        if (state.isFresh() && remote.values.any { !it.deleted }) {
            val w = local.welcome()
            local.notes().filter { it.id in w && it.created == it.updated && it.id !in remote }.forEach { local.remove(it) }
        }
        val mine = local.notes().associateBy { it.id }
        val media = cloud.list(Place.MEDIA).groupBy { it.name }.mapValues { it.value.first() }.toMutableMap()

        // Pictures go first, so another device never sees a note without them.
        for (n in mine.values) for (f in files(n)) if (f !in media && local.media(f).exists()) { media[f] = cloud.createFrom(Place.MEDIA, f, local.media(f)); up++ }

        for (id in mine.keys + remote.keys + state.purgedIds()) guard {
            note(id, mine[id], remote[id])
            if (++steps % 20 == 0) state.save()
        }
        font()

        val now = local.notes()
        var arrived = false
        for (n in now) for (f in files(n)) {
            val r = media[f] ?: continue
            val to = local.media(f)
            if (to.exists()) continue
            val tmp = File(to.path + ".part")
            cloud.readTo(r.id, tmp); tmp.renameTo(to); down++; arrived = true
        }
        if (arrived) local.mediaArrived()

        // Files no note uses any more. Only after a clean run, only old ones, and only into the Drive trash.
        if (!again && errors == 0 && local.complete()) {
            val used = now.flatMapTo(HashSet()) { files(it) }
            val old = System.currentTimeMillis() - 7 * 86_400_000L
            media.values.filter { it.name !in used && it.created in 1 until old }.forEach { cloud.trash(it.id) }
        }
    }

    private fun note(id: String, mine: Note?, listed: RemoteFile?) {
        val base = state.base(id)
        // A fresh upload can be missing from the listing for a moment, so ask for the file itself.
        val r = listed ?: base?.let { cloud.stat(it.fileId) }
        if (mine == null) {
            when {
                r == null || r.deleted -> state.drop(id)
                state.isPurged(id) && (base == null || r.md5 == base.remote) -> {
                    cloud.update(r.id, JSONObject().put("v", 1).put("id", id).put("deleted", System.currentTimeMillis()).toString().toByteArray(), true)
                    state.drop(id); up++
                }
                // New here, or edited elsewhere after it was deleted here.
                else -> download(id, null, r)
            }
            return
        }
        val bytes = bytes(mine); val hash = md5(bytes)
        when {
            r == null -> if (!(mine.isEmpty && base == null)) { state.setBase(id, hash, cloud.create(Place.NOTES, "$id.json", bytes)); up++ }
            r.deleted ->
                if (base != null && base.local == hash) { if (local.remove(mine)) { state.drop(id); down++ } else again = true }
                else upload(id, bytes, hash, r)
            r.md5 == hash -> if (base == null || base.local != hash || base.remote != r.md5) state.setBase(id, hash, r)
            base != null && base.remote == r.md5 -> if (base.local != hash) upload(id, bytes, hash, r)
            base != null && base.local == hash -> download(id, mine, r)
            else -> merge(id, mine, bytes, hash, base, r)
        }
    }

    private fun upload(id: String, bytes: ByteArray, hash: String, r: RemoteFile) {
        // Another device may have written since the listing; then decide again with fresh data.
        if (cloud.stat(r.id)?.md5 != r.md5) { again = true; return }
        state.setBase(id, hash, cloud.update(r.id, bytes, false)); up++
    }

    private fun parse(id: String, b: ByteArray): Note = try {
        val o = JSONObject(String(b))
        if (o.has("deleted")) throw BadFile()
        NoteJson.fromJson(o).also { if (it.id != id) throw BadFile() }
    } catch (e: org.json.JSONException) { throw BadFile() }

    private fun download(id: String, mine: Note?, r: RemoteFile) {
        val b = cloud.read(r.id)
        val n = parse(id, b)
        if (!local.put(n, mine)) { again = true; return }
        state.unpurge(id)
        state.setBase(id, md5(bytes(n)), r, md5(b)); down++
    }

    private fun merge(id: String, mine: Note, bytes: ByteArray, hash: String, base: SyncState.Base?, r: RemoteFile) {
        val b = cloud.read(r.id); val real = md5(b)
        // The listing was behind: nobody else has changed the file.
        if (base != null && real == base.remote) { state.setBase(id, hash, cloud.update(r.id, bytes, false)); up++; return }
        val theirs = parse(id, b)
        val mineWins = stamp(mine) > stamp(theirs)
        val loser = if (mineWins) theirs else mine
        if (loser.trashed == 0L && !loser.isEmpty && content(mine) != content(theirs)) {
            val copy = loser.copy(
                id = UUID.randomUUID().toString(), created = loser.created + 1, reminder = 0L, marked = false,
                name = loser.title.ifBlank { "Poznámka" }.take(60) + " (druhá verzia)",
            )
            if (!local.put(copy, null)) { again = true; return }
            conflicts++; again = true
        }
        if (mineWins) { state.setBase(id, hash, cloud.update(r.id, bytes, false)); up++ }
        else if (local.put(theirs, mine)) { state.setBase(id, md5(bytes(theirs)), r, real); down++ }
        else again = true
    }

    /** The traced handwriting font. If it changed on both sides the letters are put together. */
    private fun font() = guard {
        val base = state.base(FONT)
        val r = cloud.list(Place.ROOT).filter { it.name == FONT_FILE }.let { l -> l.firstOrNull { it.id == base?.fileId } ?: l.maxByOrNull { it.modified } } ?: base?.let { cloud.stat(it.fileId) }
        val mine = local.font(); val hash = md5(mine.toByteArray())
        when {
            r == null -> if (mine != "{}") { state.setBase(FONT, hash, cloud.create(Place.ROOT, FONT_FILE, mine.toByteArray())); up++ }
            r.md5 == hash -> if (base?.local != hash || base.remote != r.md5) state.setBase(FONT, hash, r)
            base != null && base.remote == r.md5 -> if (base.local != hash) { state.setBase(FONT, hash, cloud.update(r.id, mine.toByteArray(), false)); up++ }
            else -> {
                val b = cloud.read(r.id)
                val o = try { JSONObject(String(b)) } catch (e: org.json.JSONException) { throw BadFile() }
                val both = base == null || base.local != hash
                if (both) JSONObject(mine).let { m -> m.keys().forEach { o.put(it, m.get(it)) } }
                local.setFont(o.toString()); down++
                val now = local.font()
                if (both && now != "{}") { state.setBase(FONT, md5(now.toByteArray()), cloud.update(r.id, now.toByteArray(), false)); up++ }
                else state.setBase(FONT, md5(now.toByteArray()), r, md5(b))
            }
        }
    }

    companion object {
        private const val FONT = "#font"
        const val FONT_FILE = "moj-rukopis.json"
        private val ID = Regex("[0-9a-fA-F-]{8,40}")

        /** Names of files a note needs. A name that tries to leave the media folder is ignored. */
        fun files(n: Note): List<String> =
            (n.items.filter { it.kind == ItemKind.IMAGE }.map { it.data } + n.audio.map { it.file } + n.background)
                .filter { it.isNotEmpty() && !it.startsWith(".") && '/' !in it && '\\' !in it }

        fun bytes(n: Note): ByteArray = NoteJson.toJson(n).toString().toByteArray()
        fun md5(b: ByteArray): String = MessageDigest.getInstance("MD5").digest(b).joinToString("") { "%02x".format(it) }
        private fun stamp(n: Note) = maxOf(n.updated, n.trashed)
        private fun content(n: Note): String = NoteJson.toJson(n).let { o -> listOf("paper", "pageColor", "bg", "items", "audio", "texts", "strokes").joinToString("|") { o.opt(it)?.toString() ?: "" } }
    }
}
