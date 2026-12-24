package com.foldnotes.app.data

import android.content.Context
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.NoteJson
import org.json.JSONObject
import java.io.File

/** One JSON file per note in app storage. Writes go through a temp file so a crash never leaves half a note. */
class NotesRepository(ctx: Context) {
    private val dir = File(ctx.filesDir, "notes").apply { mkdirs() }

    fun loadAll(): List<Note> = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
        runCatching { NoteJson.fromJson(JSONObject(f.readText())) }.getOrNull()
    }.sortedBy { it.created }

    /** Number of stored note files, including any that could not be read. */
    fun count(): Int = dir.listFiles { f -> f.name.endsWith(".json") }?.size ?: 0

    @Synchronized fun save(n: Note) {
        val tmp = File(dir, "${n.id}.tmp")
        tmp.writeText(NoteJson.toJson(n).toString())
        tmp.renameTo(File(dir, "${n.id}.json"))
    }

    @Synchronized fun delete(id: String) { File(dir, "$id.json").delete() }
}
