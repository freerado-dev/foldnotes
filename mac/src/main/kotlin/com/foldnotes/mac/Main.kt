package com.foldnotes.mac

import android.app.Activity
import android.app.Application
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.BackStack
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.Request
import com.foldnotes.app.data.AppLock
import com.foldnotes.app.data.Audio
import com.foldnotes.app.data.Reminders
import com.foldnotes.app.sync.SyncStatus
import com.foldnotes.app.ui.C
import com.foldnotes.app.ui.FoldNotesTheme
import com.foldnotes.app.ui.LockedScreen
import com.foldnotes.app.ui.Mode
import com.foldnotes.app.ui.NotesApp
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.Desktop
import java.io.File
import java.net.URI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.system.exitProcess

/** Everything the menu and the keyboard can do. */
private class Actions(private val vm: NotesViewModel) {
    private var last = ""; private var lastFrom = ""; private var at = 0L

    /** macOS may report one key press twice, from the window and from the menu; the second one is skipped. */
    fun run(name: String, from: String): Boolean {
        val now = System.currentTimeMillis()
        if (name == last && from != lastFrom && now - at < 250) return true
        last = name; lastFrom = from; at = now
        MacBridge.cover?.invoke(false)
        val b = MacBridge.book; val l = MacBridge.list
        if (b?.busy == true) return true
        when (name) {
            "new" -> if (b != null) b.newPage() else l?.new?.invoke()
            "undo" -> b?.undo?.invoke()
            "redo" -> b?.redo?.invoke()
            "all" -> b?.leave?.invoke()
            "search" -> MacBridge.search()
            "text" -> b?.mode?.invoke(Mode.TEXT)
            "draw" -> b?.mode?.invoke(Mode.PEN)
            "lasso" -> b?.lasso?.invoke()
            "pages" -> b?.pages?.invoke()
            "more" -> b?.more?.invoke()
            "next" -> b?.go?.invoke(1)
            "prev" -> b?.go?.invoke(-1)
            "in" -> b?.zoomBy?.invoke(1.25f, center.x, center.y)
            "out" -> b?.zoomBy?.invoke(0.8f, center.x, center.y)
            "fit" -> b?.resetZoom?.invoke()
            "settings" -> if (b != null) b.settings() else l?.settings?.invoke()
            "sync" -> if (vm.drive.on) vm.drive.now() else vm.message.value = "Najprv pripoj Google Disk v Nastaveniach."
            "image" -> insert(Files.open("Vyber obrázky", Files.IMAGES, true))
            "pdf" -> insert(Files.open("Otvoriť PDF", listOf("pdf"), false))
            else -> return false
        }
        return true
    }

    var center = Offset(600f, 400f)

    /** Dropped, pasted or chosen files: pictures go to the open page, a PDF becomes its own folder of notes. */
    fun insert(files: List<File>): Boolean {
        val pics = files.filter { it.extension.lowercase() in Files.IMAGES }.take(20)
        val pdf = files.firstOrNull { it.extension.lowercase() == "pdf" }
        if (pdf != null) vm.request.value = Request.Pdf(Uri(pdf))
        else if (pics.isNotEmpty()) MacBridge.book?.let { b -> pics.forEach { vm.addImage(b.active(), Uri(it)) } } ?: run { vm.request.value = Request.New(images = pics.map { Uri(it) }) }
        return pdf != null || pics.isNotEmpty()
    }

    /** Runs only when no menu, sheet or dialog wanted the key for itself. */
    fun lateKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || e.key != Key.Escape || MacBridge.cover != null) return false
        val b = MacBridge.book
        if (b != null && b.typing) { b.stopTyping(); return true }
        return BackStack.back()
    }

    fun key(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val b = MacBridge.book
        if (e.isMetaPressed || (!android.content.AppDirs.mac && e.isCtrlPressed)) {
            val n = when (e.key) {
                Key.N -> "new"; Key.Z -> if (e.isShiftPressed) "redo" else "undo"; Key.L -> "all"; Key.F -> "search"; Key.One -> "text"; Key.Two -> "draw"; Key.Three -> "lasso"
                Key.P -> "pages"; Key.K -> "more"; Key.Equals, Key.Plus, Key.NumPadAdd -> "in"; Key.Minus, Key.NumPadSubtract -> "out"; Key.Zero -> "fit"; Key.R -> "sync"
                Key.V -> {
                    val text = b?.typing != false && runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.isDataFlavorAvailable(java.awt.datatransfer.DataFlavor.stringFlavor) }.getOrDefault(true)
                    return !text && b != null && insert(Files.pasted())
                }
                else -> return false
            }
            // Outside the open book ⌘Z belongs to the text field.
            if (b == null && (n == "undo" || n == "redo")) return false
            return run(n, "key")
        }
        MacBridge.cover?.let { open -> if (e.key == Key.Enter || e.key == Key.Spacebar) { open(true); return true } else return false }
        if (b != null && !b.typing && !b.busy && !e.isAltPressed) when (e.key) {
            Key.DirectionRight, Key.PageDown -> { b.go(1); return true }
            Key.DirectionLeft, Key.PageUp -> { b.go(-1); return true }
        }
        return false
    }
}

/** Two fingers to the side turn pages; inside a zoomed page they move it. */
private class Trackpad {
    private var sum = 0f; private var up = 0f; private var last = 0L; private var done = false
    fun scroll(dx: Float, dy: Float, density: Float): Boolean {
        val b = MacBridge.book?.takeIf { !it.busy && MacBridge.cover == null } ?: return false
        if (b.zoom > 1f) { b.pan(-dx * 10 * density, -dy * 10 * density); return true }
        val now = System.currentTimeMillis()
        if (now - last > 180) { sum = 0f; up = 0f; done = false }
        last = now
        sum += dx; up += abs(dy)
        if (abs(dx) <= abs(dy)) return false
        if (!done && abs(sum) > 4f && abs(sum) > up * 1.8f) { done = true; b.go(if (sum > 0) 1 else -1) }
        return true
    }
}

/** Pinching is only offered by a class inside the macOS part of Java, so it is reached carefully and may be missing. */
private fun listenToPinch(root: javax.swing.JComponent, onScale: (Float) -> Unit) = runCatching {
    val l = Class.forName("com.apple.eawt.event.MagnificationListener")
    val value = Class.forName("com.apple.eawt.event.MagnificationEvent").getMethod("getMagnification")
    val proxy = java.lang.reflect.Proxy.newProxyInstance(l.classLoader, arrayOf(l)) { self, m, a ->
        when (m.name) { "magnify" -> { onScale(exp((value.invoke(a[0]) as Double)).toFloat()); null }; "hashCode" -> System.identityHashCode(self); "equals" -> self === a[0]; else -> "pinch" }
    }
    Class.forName("com.apple.eawt.event.GestureUtilities").getMethod("addGestureListenerTo", javax.swing.JComponent::class.java, Class.forName("com.apple.eawt.event.GestureListener")).invoke(null, root, proxy)
}

@OptIn(FlowPreview::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
fun main() {
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.name", "FoldNotes")
    application(exitProcessOnExit = true) {
        val activity = remember { Activity() }
        val vm = remember { NotesViewModel(Application()) }
        val act = remember { Actions(vm) }
        val pad = remember { Trackpad() }
        val scope = rememberCoroutineScope()
        val p = remember { SharedPreferences.of("window") }
        val state = rememberWindowState(
            width = p.getInt("w", 1240).dp, height = p.getInt("h", 860).dp,
            position = if (p.contains("x")) WindowPosition(p.getInt("x", 0).dp, p.getInt("y", 0).dp) else WindowPosition.PlatformDefault,
        )
        var visible by remember { mutableStateOf(true) }
        var raise by remember { mutableIntStateOf(0) }
        var locked by remember { mutableStateOf(vm.settings.appLock.value && AppLock.available(activity)) }
        var leftAt by remember { mutableStateOf(0L) }

        fun show() { visible = true; raise++ }
        fun quit(done: () -> Unit = { exitProcess(0) }) {
            vm.stopRecording(); vm.flush()
            scope.launch {
                visible = false
                withTimeoutOrNull(6000) {
                    if (vm.drive.on) { vm.drive.now(); vm.drive.status.first { it != SyncStatus.Working } }
                    while (Audio.busy.get() > 0) delay(100)
                }
                // A long recording may need more time to be packed; losing it would be worse than waiting.
                withTimeoutOrNull(60_000) { while (Audio.busy.get() > 0) delay(200) }
                done()
            }
        }

        LaunchedEffect(Unit) {
            MacBridge.say = { vm.message.value = it }
            vm.all.value.forEach { if (it.reminder != 0L) Reminders.sync(activity, it) }
            vm.drive.resume()
            runCatching {
                val d = Desktop.getDesktop()
                d.addAppEventListener(java.awt.desktop.AppReopenedListener { show() })
                if (d.isSupported(Desktop.Action.APP_PREFERENCES)) d.setPreferencesHandler { show(); act.run("settings", "menu") }
                if (d.isSupported(Desktop.Action.APP_QUIT_HANDLER)) d.setQuitHandler { _, r -> quit { r.performQuit() } }
                if (d.isSupported(Desktop.Action.APP_OPEN_URI)) d.setOpenURIHandler { e -> println("back from the browser"); if (GoogleLogin.returned(e.uri)) show() }
            }
        }
        LaunchedEffect(Unit) {
            snapshotFlow { Triple(state.size, state.position, state.placement) }.debounce(800).collect { (size, pos, placement) ->
                if (placement != WindowPlacement.Floating) return@collect
                val e = p.edit().putInt("w", size.width.value.toInt()).putInt("h", size.height.value.toInt())
                if (pos is WindowPosition.Absolute) e.putInt("x", pos.x.value.toInt()).putInt("y", pos.y.value.toInt())
                e.apply()
            }
        }

        // The red button only closes the window, so reminders still ring; ⌘Q quits.
        Window(
            onCloseRequest = { vm.flush(); if (android.content.AppDirs.mac) visible = false else quit() }, visible = visible, state = state, title = "FoldNotes",
            onPreviewKeyEvent = { !locked && act.key(it) }, onKeyEvent = { !locked && act.lateKey(it) },
        ) {
            LaunchedEffect(Unit) {
                Files.frame = window
                window.minimumSize = java.awt.Dimension(420, 520)
                // Keys work right away, not only after the first click.
                scope.launch { delay(400); window.requestFocus(); (window.mostRecentFocusOwner ?: window.contentPane).requestFocusInWindow() }
                listenToPinch(window.rootPane) { f -> MacBridge.book?.let { b -> if (!locked) b.zoomBy(f, act.center.x, act.center.y) } }
                window.addWindowFocusListener(object : java.awt.event.WindowFocusListener {
                    override fun windowGainedFocus(e: java.awt.event.WindowEvent) {
                        if (vm.settings.appLock.value && leftAt != 0L && System.currentTimeMillis() - leftAt > 300_000 && AppLock.available(activity)) locked = true
                        leftAt = 0L; vm.drive.now()
                    }
                    override fun windowLostFocus(e: java.awt.event.WindowEvent) { leftAt = System.currentTimeMillis(); vm.flush() }
                })
            }
            LaunchedEffect(raise) { if (raise > 0) { runCatching { Desktop.getDesktop().requestForeground(true) }; window.isMinimized = false; window.toFront() } }
            MenuBar {
                Menu("Súbor") {
                    Item("Nová strana", shortcut = KeyShortcut(Key.N, meta = true)) { act.run("new", "menu") }
                    Item("Otvoriť PDF…") { act.run("pdf", "menu") }
                    Item("Vložiť obrázok…") { act.run("image", "menu") }
                    Separator()
                    Item("Synchronizovať", shortcut = KeyShortcut(Key.R, meta = true)) { act.run("sync", "menu") }
                    Item("Zavrieť okno", shortcut = KeyShortcut(Key.W, meta = true)) { vm.flush(); visible = false }
                }
                Menu("Úpravy") {
                    Item("Späť", shortcut = KeyShortcut(Key.Z, meta = true)) { act.run("undo", "menu") }
                    Item("Dopredu", shortcut = KeyShortcut(Key.Z, meta = true, shift = true)) { act.run("redo", "menu") }
                    Separator()
                    Item("Hľadať", shortcut = KeyShortcut(Key.F, meta = true)) { act.run("search", "menu") }
                    Item("Pridať a ďalšie možnosti", shortcut = KeyShortcut(Key.K, meta = true)) { act.run("more", "menu") }
                }
                Menu("Zobraziť") {
                    Item("Všetky poznámky", shortcut = KeyShortcut(Key.L, meta = true)) { act.run("all", "menu") }
                    Item("Prehľad strán", shortcut = KeyShortcut(Key.P, meta = true)) { act.run("pages", "menu") }
                    Separator()
                    Item("Písať", shortcut = KeyShortcut(Key.One, meta = true)) { act.run("text", "menu") }
                    Item("Kresliť", shortcut = KeyShortcut(Key.Two, meta = true)) { act.run("draw", "menu") }
                    Item("Vybrať zakrúžkovaním", shortcut = KeyShortcut(Key.Three, meta = true)) { act.run("lasso", "menu") }
                    Separator()
                    Item("Predošlá strana") { act.run("prev", "menu") }
                    Item("Ďalšia strana") { act.run("next", "menu") }
                    Item("Priblížiť", shortcut = KeyShortcut(Key.Equals, meta = true)) { act.run("in", "menu") }
                    Item("Oddialiť", shortcut = KeyShortcut(Key.Minus, meta = true)) { act.run("out", "menu") }
                    Item("Skutočná veľkosť", shortcut = KeyShortcut(Key.Zero, meta = true)) { act.run("fit", "menu") }
                }
            }

            val theme by vm.settings.theme.flow.collectAsState()
            val accent by vm.settings.accent.flow.collectAsState()
            val system = isSystemInDarkTheme()
            val dark = when (theme) { 1 -> false; 2 -> true; else -> system }
            SideEffect { C.dark = dark; C.accent = accent }
            val density = LocalDensity.current.density
            val drop = remember {
                object : DragAndDropTarget {
                    override fun onDrop(event: DragAndDropEvent): Boolean {
                        val d = event.dragData() as? DragData.FilesList ?: return false
                        return !locked && act.insert(d.readFiles().mapNotNull { runCatching { File(URI(it)) }.getOrNull() })
                    }
                }
            }
            CompositionLocalProvider(LocalContext provides activity) {
                FoldNotesTheme {
                    Box(
                        Modifier.fillMaxSize().dragAndDropTarget({ it.dragData() is DragData.FilesList }, drop)
                            .onPointerEvent(PointerEventType.Move, PointerEventPass.Initial) { e -> act.center = e.changes.first().position }
                            .onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { e ->
                                val c = e.changes.first()
                                if (!locked && pad.scroll(c.scrollDelta.x, c.scrollDelta.y, density)) c.consume()
                            }
                    ) {
                        if (locked) LockedScreen("FoldNotes je zamknutý") { AppLock.ask(activity, "Odomknúť FoldNotes") { locked = false } } else NotesApp(vm)
                    }
                }
            }
        }
    }
}
