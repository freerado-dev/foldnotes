package com.foldnotes.mac

import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File

/** Finder dialogs, clipboard and notifications. */
object Files {
    val IMAGES = listOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "tif", "tiff")
    var frame: Frame? = null

    fun open(title: String, types: List<String>, many: Boolean): List<File> {
        val d = FileDialog(frame, title, FileDialog.LOAD)
        d.isMultipleMode = many
        d.setFilenameFilter { _, n -> n.substringAfterLast('.').lowercase() in types }
        d.isVisible = true
        return d.files.toList()
    }

    fun save(title: String, name: String): File? {
        val d = FileDialog(frame, title, FileDialog.SAVE)
        d.directory = File(System.getProperty("user.home"), "Downloads").path; d.file = name
        d.isVisible = true
        val f = d.file ?: return null
        val ext = name.substringAfterLast('.', "")
        return File(d.directory, if (ext.isEmpty() || f.endsWith(".$ext", true)) f else "$f.$ext")
    }

    private fun run(vararg c: String) { runCatching { ProcessBuilder(*c).start() } }
    fun reveal(f: File) = run("open", "-R", f.path)
    fun copy(t: String) = Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(t), null)
    /** Text goes in as arguments, so nothing in a note can act as a script. */
    fun notify(title: String, text: String) = run("osascript", "-e", "on run argv", "-e", "display notification (item 2 of argv) with title (item 1 of argv) sound name \"Glass\"", "-e", "end run", "--", title, text)

    /** Picture or picture files from the clipboard. */
    fun pasted(): List<File> = runCatching {
        val c = Toolkit.getDefaultToolkit().systemClipboard
        when {
            c.isDataFlavorAvailable(DataFlavor.javaFileListFlavor) -> (c.getData(DataFlavor.javaFileListFlavor) as List<*>).filterIsInstance<File>().filter { it.extension.lowercase() in IMAGES || it.extension.lowercase() == "pdf" }
            c.isDataFlavorAvailable(DataFlavor.imageFlavor) -> {
                val i = c.getData(DataFlavor.imageFlavor) as java.awt.Image
                val b = java.awt.image.BufferedImage(i.getWidth(null), i.getHeight(null), java.awt.image.BufferedImage.TYPE_INT_ARGB)
                b.createGraphics().apply { drawImage(i, 0, 0, null); dispose() }
                listOf(File.createTempFile("vlozene", ".png").apply { deleteOnExit(); javax.imageio.ImageIO.write(b, "png", this) })
            }
            else -> emptyList()
        }
    }.getOrDefault(emptyList())
}
