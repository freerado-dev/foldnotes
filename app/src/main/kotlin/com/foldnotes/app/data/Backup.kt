package com.foldnotes.app.data

import android.content.Context
import android.net.Uri
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.NoteJson
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One ZIP with all notes, pictures, recordings and the user's own font. */
class Backup(private val ctx: Context, private val media: Media) {
    fun write(uri: Uri, notes: List<Note>) {
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            ZipOutputStream(out.buffered()).use { z ->
                fun put(name: String, f: File) { z.putNextEntry(ZipEntry(name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
                for (n in notes) { z.putNextEntry(ZipEntry("notes/${n.id}.json")); z.write(NoteJson.toJson(n).toString().toByteArray()); z.closeEntry() }
                media.dir.listFiles()?.forEach { put("media/${it.name}", it) }
                File(ctx.filesDir, "myfont/glyphs.json").takeIf { it.exists() }?.let { put("myfont/glyphs.json", it) }
            }
        }
    }

    /** Copies media back and returns the notes found; the caller decides which ones to keep. */
    fun read(uri: Uri): List<Note> {
        val notes = ArrayList<Note>()
        ctx.contentResolver.openInputStream(uri)!!.use { inp ->
            ZipInputStream(inp.buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val name = File(e.name).name // never trust paths inside an archive
                    when {
                        e.isDirectory -> Unit
                        e.name.startsWith("notes/") -> runCatching { NoteJson.fromJson(JSONObject(String(z.readBytes()))) }.getOrNull()?.let {
                            if (Regex("[0-9a-fA-F-]{8,40}").matches(it.id)) notes += it
                        }
                        e.name.startsWith("media/") -> media.file(name).let { f -> if (!f.exists()) f.outputStream().use { z.copyTo(it) } }
                        e.name == "myfont/glyphs.json" -> File(ctx.filesDir, "myfont/glyphs.json").let { f -> if (!f.exists()) { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } } }
                    }
                }
            }
        }
        return notes
    }
}
