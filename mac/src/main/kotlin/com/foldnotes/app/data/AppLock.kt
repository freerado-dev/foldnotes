@file:Suppress("UNUSED_PARAMETER")
package com.foldnotes.app.data

import android.app.Activity
import com.foldnotes.mac.MacBridge
import java.io.File
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

/** Touch ID or the Mac password through a tiny helper (native/unlock.swift). */
object AppLock {
    private val helper get() = System.getProperty("compose.application.resources.dir")?.let { File(it, "unlock") }?.takeIf { it.canExecute() }
    private var asking = false

    fun available(a: Activity) = helper != null

    fun ask(a: Activity, title: String, onOk: () -> Unit) {
        val h = helper
        if (h == null) { onOk(); return }
        if (asking) return
        asking = true
        thread {
            // 0 = confirmed, 2 = this Mac has nothing to confirm with; never lock the user out then.
            val code = runCatching { ProcessBuilder(h.path, title.replaceFirstChar { it.lowercase() }).start().waitFor() }.getOrDefault(3)
            SwingUtilities.invokeLater {
                asking = false
                if (code == 0 || code == 2) onOk() else if (code == 3) MacBridge.say("Overenie sa nepodarilo spustiť.")
            }
        }
    }
}
