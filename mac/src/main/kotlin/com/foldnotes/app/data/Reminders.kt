package com.foldnotes.app.data

import android.content.Context
import com.foldnotes.app.model.Note
import com.foldnotes.mac.Files
import java.util.Timer
import java.util.TimerTask

/** Reminders ring while FoldNotes is running, also with its window closed. */
object Reminders {
    const val EXTRA_NOTE = "note"
    private val timer = Timer("reminders", true)
    private val set = HashMap<String, TimerTask>()

    @Synchronized fun sync(@Suppress("UNUSED_PARAMETER") ctx: Context, n: Note) {
        set.remove(n.id)?.cancel()
        if (n.reminder <= System.currentTimeMillis() || n.trashed != 0L) return
        val t = object : TimerTask() { override fun run() = Files.notify(if (n.locked) "Pripomienka" else n.title.ifBlank { "Poznámka" }, if (n.locked) "Zamknutá poznámka" else n.preview.ifBlank { "Otvor FoldNotes" }) }
        set[n.id] = t
        timer.schedule(t, java.util.Date(n.reminder))
    }
}
