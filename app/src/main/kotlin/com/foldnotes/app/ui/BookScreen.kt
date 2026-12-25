package com.foldnotes.app.ui

import android.app.Activity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.UnfoldMore
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.content.FileProvider
import com.foldnotes.app.data.AppLock
import com.foldnotes.app.model.ItemKind
import com.foldnotes.app.model.Tool
import java.io.File
import kotlin.math.abs
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.model.Page
import kotlinx.coroutines.delay
import kotlin.math.max

/** True on the Z Fold 8 inner screen (4:3 landscape): show a two-page spread. */
fun isSpread(wDp: Float, hDp: Float) = wDp >= 600f && wDp > hDp * 1.05f

@Composable
fun BookScreen(
    vm: NotesViewModel,
    startId: String,
    onAllNotes: () -> Unit,
    onEditFont: () -> Unit,
    onStudy: (String) -> Unit,
    onSettings: () -> Unit,
    startRecording: Boolean = false,
) {
    val notes by vm.book.collectAsState()
    val mine by vm.myFont.font.collectAsState()
    val fingerWithStylus by vm.settings.fingerWithStylus.collectAsState()
    val handStatus by vm.handwriting.status.collectAsState()
    vm.historyTick.collectAsState().value

    var currentId by remember { mutableStateOf(startId) }
    var activeId by remember { mutableStateOf(startId) }
    var mode by remember { mutableStateOf(Mode.TEXT) }
    val pen = remember { PenState(vm.settings) }
    val focusBlock = remember { mutableStateOf<Long?>(null) }
    var showAa by remember { mutableStateOf(false) }
    val turner = remember { PageTurner() }
    /** Page created only because a leaf past the end was taken; removed again when it is let back. */
    var fresh by remember { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var trayShown by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val ctx = LocalContext.current
    var showMore by remember { mutableStateOf(false) }
    var showPages by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }
    /** Template gallery: true = change this page, false = make a new page. */
    var templates by remember { mutableStateOf<Boolean?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val rec by vm.audio.recording.collectAsState()
    val play by vm.audio.playback.collectAsState()
    val replayInk by vm.settings.replayInk.flow.collectAsState()
    val unlocked by vm.unlocked.collectAsState()
    val showMarks by vm.settings.showMarks.flow.collectAsState()
    val twoPages by vm.settings.twoPages.flow.collectAsState()
    val leftHanded by vm.settings.leftHanded.flow.collectAsState()
    val animateTurn by vm.settings.pageTurn.flow.collectAsState()

    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { l -> l.forEach { vm.addImage(activeId, it) } }
    val shot = remember { File(ctx.cacheDir, "camera").apply { mkdirs() }.let { File(it, "photo.jpg") } }
    val shotUri = remember { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", shot) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) vm.addImage(activeId, shotUri) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.importPdf(u) { id -> currentId = id; activeId = id } }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.record(activeId) else vm.message.value = "Bez mikrofónu sa nahrávať nedá." }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) vm.message.value = "Bez povolenia sa pripomienka nezobrazí." }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { vm.addText(activeId, it) }
    }
    fun startRec() { if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.record(activeId) else mic.launch(Manifest.permission.RECORD_AUDIO) }
    fun dictate() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, vm.settings.hwLang.value).putExtra(RecognizerIntent.EXTRA_PROMPT, "Hovor…")
        runCatching { speech.launch(i) }.onFailure { vm.message.value = "V telefóne chýba rozpoznávanie reči od Googlu." }
    }
    LaunchedEffect(Unit) { if (startRecording) startRec() }

    fun jump(id: String) {
        focusManager.clearFocus(); pen.selection = null; vm.indexInk(activeId)
        if (id != currentId) vm.dropIfEmpty(currentId)
        currentId = id; activeId = id
    }
    fun mark(id: String, edit: Boolean) {
        activeId = id
        val n = vm.note(id) ?: return
        if (edit) { focusManager.clearFocus(); dialog = "mark"; return }
        vm.meta(id) { if (it.marked) it.copy(marked = false) else it.withMark(vm.book.value) }
        hint = if (n.marked) "Záložka je preč" else "Záložka je pridaná · podrž ju pre názov a farbu"
    }

    // Zoom & pan of the whole notebook (two fingers).
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val index = notes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    LaunchedEffect(currentId) { vm.settings.lastNoteId = currentId; pen.selection = null; if (play?.noteId != currentId) vm.audio.close() }
    LaunchedEffect(mode) { if (mode == Mode.HAND) vm.handwriting.prepare() }
    LaunchedEffect(hint) { if (hint != null) { delay(2400); hint = null } }

    fun leave() { focusManager.clearFocus(); vm.audio.close(); vm.indexInk(activeId); vm.dropIfEmpty(currentId); onAllNotes() }
    // Back always goes to All notes; from there back closes the notebook (cover).
    BackHandler { zoom = 1f; panX = 0f; panY = 0f; fullscreen = false; leave() }

    // Full screen hides the status and navigation bars too.
    val activity = LocalContext.current as? Activity
    DisposableEffect(fullscreen) {
        val win = activity?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) {
            ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl?.hide(WindowInsetsCompat.Type.systemBars())
        } else ctl?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // Status bar icons follow the paper, which can be light in the dark theme and the other way round.
    val pageDark = notes.getOrNull(index)?.let { isDarkPage(it.pageColor) } ?: C.dark
    val appDark = C.dark
    DisposableEffect(pageDark, appDark) {
        val ctl = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.isAppearanceLightStatusBars = !pageDark
        onDispose { ctl?.isAppearanceLightStatusBars = !appDark }
    }

    // Lift the page above the keyboard when the caret would be hidden.
    val density = LocalDensity.current
    val view = LocalView.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    var caret by remember { mutableStateOf<Float?>(null) }
    var liftTarget by remember { mutableFloatStateOf(0f) }
    val lift by animateFloatAsState(liftTarget, tween(220), label = "lift")
    LaunchedEffect(caret, imeBottom) {
        val c = caret
        liftTarget = if (c == null || imeBottom == 0) 0f else {
            val unlifted = c + lift
            val visible = view.rootView.height - imeBottom - with(density) { 84.dp.toPx() }
            max(0f, unlifted - visible + with(density) { 8.dp.toPx() })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(C.Desk)) {
        val spread = twoPages && isSpread(maxWidth.value, maxHeight.value)
        val step = if (spread) 2 else 1
        val target = if (spread) index - index % 2 else index

        fun go(delta: Int) {
            val ni = target + delta * step
            if (ni < 0) { hint = "Toto je prvá strana"; return }
            if (ni >= notes.size) {
                if (delta > 0 && notes.lastOrNull()?.isEmpty != true) { val n = vm.newNote(); currentId = n.id; activeId = n.id }
                else hint = "Toto je posledná strana"
                return
            }
            focusManager.clearFocus()
            vm.indexInk(activeId)
            currentId = notes[ni].id; activeId = currentId
        }
        // The lasso needs no pens, so the page stays free.
        val trayVisible = !fullscreen && mode == Mode.PEN && trayShown && pen.tool != Tool.LASSO
        // The pens lie over the page instead of squeezing it, so the page doesn't move when they come and go.
        var trayPx by remember { mutableStateOf(0) }
        val trayRoom by animateDpAsState(if (trayVisible) with(density) { trayPx.toDp() } else 0.dp, tween(200), label = "tray")
        SideEffect {
            pen.onDraw = {
                if (trayShown && vm.settings.autoTray.value) {
                    trayShown = false
                    if (vm.settings.trayTip.value) { vm.settings.trayTip.set(false); hint = "Perá vrátiš ťuknutím na štetec" }
                }
            }
        }
        val goRef = rememberUpdatedState<(Int) -> Unit> { go(it) }
        val isSpreadNow = rememberUpdatedState(spread)
        val currentNow = rememberUpdatedState(notes.getOrNull(target)?.id)
        val nextIdNow = rememberUpdatedState(notes.getOrNull(target + 1)?.id)
        val activeNow = rememberUpdatedState(activeId)
        
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds()
                    .onSizeChanged { boxSize = it }
                    .pointerInput(Unit) {
                        // Two fingers: spread apart = full screen, then zoom; pinch together = zoom out, then show all pages.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var turned = false
                            var movedAt = 0L
                            var holding = false; var grabbedAt = 0f
                            var heading = 0f; var far = 0f
                            try {
                            var total = 1f
                            var zoomed = false
                            var twoFingers = false
                            var fingers = 1
                            var moved = 0f
                            var sx = 0f; var sy = 0f
                            val t0 = SystemClock.uptimeMillis()
                            do {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                if (!holding && ev.changes.count { it.pressed } >= 2) {
                                    twoFingers = true
                                    fingers = maxOf(fingers, ev.changes.count { it.pressed })
                                    val zc = ev.calculateZoom()
                                    val pan = ev.calculatePan()
                                    val c = ev.calculateCentroid()
                                    total *= zc
                                    moved += pan.getDistance(); sx += pan.x; sy += pan.y
                                    // A long page scrolls with two fingers, also while drawing.
                                    if (zoom == 1f && abs(total - 1f) < 0.1f) {
                                        val id = if (isSpreadNow.value && c.x > boxSize.width / 2) nextIdNow.value else currentNow.value
                                        id?.let { pen.scrollers[it] }?.dispatchRawDelta(-pan.y)
                                    }
                                    if ((fullscreen && total > 1.08f) || zoom > 1f) {
                                        zoomed = true
                                        val nz = (zoom * zc).coerceIn(1f, 4f)
                                        val f = nz / zoom
                                        val w = boxSize.width.toFloat(); val h = boxSize.height.toFloat()
                                        panX = (c.x - (c.x - panX) * f + pan.x).coerceIn(w * (1 - nz), 0f)
                                        panY = (c.y - (c.y - panY) * f + pan.y).coerceIn(h * (1 - nz), 0f)
                                        zoom = nz
                                    }
                                    ev.changes.forEach { it.consume() }
                                } else if (!twoFingers) {
                                    // One finger to the side turns the page. While drawing it has to start at the edge of the screen.
                                    val ch = ev.changes.firstOrNull { it.id == down.id }
                                    if (ch != null && holding) {
                                        // The side the finger moved to last decides; a trembling finger doesn't change it.
                                        val x = ch.position.x
                                        if ((x - far) * heading > 0) far = x else if (abs(x - far) > 10.dp.toPx()) { heading = -heading; far = x }
                                    }
                                    if (ch != null && holding) turner.drag(ch.position.x - down.position.x - grabbedAt)
                                    if (ch != null && !turned) {
                                        val dx = ch.position.x - down.position.x; val dy = ch.position.y - down.position.y
                                        if (movedAt == 0L && abs(dx) + abs(dy) > 12.dp.toPx()) movedAt = ch.uptimeMillis
                                        val edge = 60.dp.toPx()
                                        val corner = 80.dp.toPx()
                                        val fromEdge = if (dx > 0) down.position.x < edge else down.position.x > size.width - edge || (down.position.x > size.width - corner && down.position.y > size.height - corner)
                                        val follows = vm.settings.pageTurn.value
                                        if (abs(dx) > (if (follows) 18 else 52).dp.toPx() && abs(dx) > abs(dy) * 1.8f && movedAt - down.uptimeMillis < 390 && (mode == Mode.TEXT || fromEdge) &&
                                            zoom == 1f && !pen.grab && pen.selection == null && vm.settings.swipePages.value) {
                                            turned = true; pen.swiping = true
                                            val forward = dx < 0
                                            turner.land()
                                            val s = turner.shown(); val st = if (isSpreadNow.value) 2 else 1
                                            val all = vm.book.value
                                            if (follows && forward && s + st == all.size && !all.last().isEmpty) fresh = vm.newNote().id
                                            if (follows && (if (forward) s + st < vm.book.value.size else s >= st) && turner.begin(forward)) {
                                                holding = true; grabbedAt = dx; heading = if (forward) -1f else 1f; far = ch.position.x
                                                focusManager.clearFocus()
                                            } else goRef.value(if (forward) 1 else -1)
                                        }
                                    }
                                    if (turned) ev.changes.forEach { it.consume() }
                                }
                            } while (ev.changes.any { it.pressed })
                            if (holding) {
                                holding = false
                                turner.release(heading < 0)
                            }
                            if (!twoFingers) return@awaitEachGesture
                            // Quick tap: two fingers undo, three fingers redo.
                            if (vm.settings.tapUndo.value && moved < 26f && abs(total - 1f) < 0.06f && SystemClock.uptimeMillis() - t0 < 320) {
                                if (fingers == 2 && vm.canUndo(activeNow.value)) { vm.undo(activeNow.value); hint = "Späť" }
                                if (fingers >= 3 && vm.canRedo(activeNow.value)) { vm.redo(activeNow.value); hint = "Dopredu" }
                                return@awaitEachGesture
                            }
                            // Two fingers to the left = one step back, to the right = one step forward.
                            if (vm.settings.swipeUndo.value && zoom == 1f && abs(sx) > 48.dp.toPx() && abs(sx) > abs(sy) * 1.7f && total in 0.8f..1.25f) {
                                pen.selection = null
                                if (sx < 0) { if (vm.canUndo(activeNow.value)) { vm.undo(activeNow.value); hint = "Späť" } else hint = "Nie je čo vrátiť" }
                                else { if (vm.canRedo(activeNow.value)) { vm.redo(activeNow.value); hint = "Dopredu" } else hint = "Dopredu už nič nie je" }
                                return@awaitEachGesture
                            }
                            if (zoom < 1.04f) { zoom = 1f; panX = 0f; panY = 0f }
                            if (!zoomed) {
                                when {
                                    total > 1.15f && !fullscreen && vm.settings.pinchFull.value -> { fullscreen = true; trayShown = false; focusManager.clearFocus(); hint = "Roztiahni znova pre zoom · stiahni pre návrat" }
                                    total < 0.87f && fullscreen -> fullscreen = false
                                    total < 0.87f && !fullscreen && vm.settings.pinchMenu.value -> { focusManager.clearFocus(); pen.selection = null; showPages = true }
                                }
                            }
                            } finally { pen.swiping = false; if (holding) turner.release(heading < 0) }
                        }
                    }
            ) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = zoom; scaleY = zoom
                        translationX = panX; translationY = panY - lift
                    }
                ) {
                    CurlFlipper(
                        target = target, spread = spread, animate = animateTurn,
                        paperColor = { i -> Color(notes.getOrNull(i)?.pageColor ?: 0xFFFBF8F1.toInt()) },
                        turner = turner, onDragBack = { fresh?.let { vm.purge(it) }; fresh = null },
                        onDragTurn = { i -> fresh = null; vm.indexInk(activeId); vm.book.value.getOrNull(i)?.let { focusManager.clearFocus(); currentId = it.id; activeId = it.id } },
                    ) { i, interactive, m ->
                        val n = notes.getOrNull(i)
                        if (n == null) BlankPage(m, interactive) { val nn = vm.newNote(); currentId = nn.id; activeId = nn.id }
                        else if (n.locked && n.id !in unlocked) Box(m.fillMaxSize()) {
                            LockedPage(interactive) { (ctx as? Activity)?.let { a -> AppLock.ask(a, "Odomknúť poznámku") { vm.unlocked.value += n.id } } }
                        }
                        // Page text is sized to the ruled lines, so the phone's own font size must not stretch it.
                        else CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) { PageView(
                            note = n, media = vm.media, font = Fonts.get(n.fontId, mine), mode = mode, pen = pen,
                            fingerWithStylus = fingerWithStylus, interactive = interactive, focusBlock = focusBlock,
                            onUpdate = { key, t -> activeId = n.id; vm.update(n.id, key, t) },
                            onTouched = { activeId = n.id },
                            replay = if (replayInk) play?.takeIf { it.noteId == n.id }?.let { p ->
                                // Only changes when another stroke lights up, so the page isn't redrawn all the time.
                                val until = if (p.position >= p.clip.duration - 200) Long.MAX_VALUE else n.strokes.maxOfOrNull { if (it.t <= p.now) it.t else 0L } ?: 0L
                                remember(p.clip, until) { Replay(p.clip, until) }
                            } else null,
                            onSeek = { vm.audio.seek(it) }, onClip = { vm.clipboard = it; hint = "Skopírované, vložíš cez +" },
                            onCaret = { caret = it },
                            onMark = if (fullscreen) null else { edit -> mark(n.id, edit) },
                            modifier = m, pageLabel = "${i + 1}",
                            recognize = { strokes, pre -> activeId = n.id; val h = strokes.maxOf { it.maxY } - strokes.minOf { it.minY }; vm.handwriting.recognize(strokes, pre, Page.W, maxOf(h * 1.25f, 120f)) },
                        ) }
                    }
                }

                val marks = notes.filter { it.marked }
                if (!fullscreen && zoom == 1f && showMarks && marks.isNotEmpty()) EdgeMarks(
                    marks, notes.subList(minOf(target, notes.size), minOf(target + step, notes.size)).map { it.id }.toSet(), right = leftHanded, drawing = mode != Mode.TEXT,
                    modifier = Modifier.align(if (leftHanded) Alignment.CenterEnd else Alignment.CenterStart),
                ) { id -> jump(id); vm.note(id)?.let { hint = markLabel(it) } }
                if (!fullscreen) {
                    SideBar(
                        modifier = Modifier.align(if (leftHanded) Alignment.CenterStart else Alignment.CenterEnd).padding(bottom = trayRoom), left = leftHanded, tray = trayVisible,
                        mode = mode, lasso = mode == Mode.PEN && pen.tool == Tool.LASSO,
                        onLasso = {
                            focusManager.clearFocus()
                            if (mode == Mode.PEN && pen.tool == Tool.LASSO) { pen.backToPen(); mode = Mode.TEXT; trayShown = false }
                            else { pen.tool = Tool.LASSO; mode = Mode.PEN; trayShown = false; hint = "Zakrúžkuj prstom všetko, čo chceš presunúť" }
                        },
                        canRedo = vm.canRedo(activeId), onRedo = { vm.redo(activeId) },
                        pageText = if (spread) "${target + 1}–${minOf(target + 2, max(notes.size, target + 1))}\n/ ${notes.size}" else "${index + 1} / ${notes.size}",
                        canUndo = vm.canUndo(activeId),
                        onAll = { leave() },
                        onAa = { focusManager.clearFocus(); showAa = true },
                        onPrev = { go(-1) }, onNext = { go(1) },
                        inkDot = if (pen.tool.isInk) Color(pen.color) else null, erasing = pen.tool == Tool.ERASER,
                        onMode = {
                            focusManager.clearFocus()
                            // The brush shows the pens and, tapped again, puts them away while drawing goes on.
                            val again = it == Mode.PEN && mode == Mode.PEN && pen.tool != Tool.LASSO
                            if (pen.tool == Tool.LASSO) pen.backToPen()
                            mode = it; trayShown = it == Mode.PEN && !(again && trayShown)
                        },
                        onUndo = { vm.undo(activeId) },
                        onMore = { focusManager.clearFocus(); showMore = true },
                        onSettings = { focusManager.clearFocus(); vm.audio.close(); onSettings() },
                    )
                }
                if (zoom > 1f) Pill("${(zoom * 100).toInt()} %  ·  späť na 100 %", Modifier.align(Alignment.TopCenter).padding(top = 40.dp)) { zoom = 1f; panX = 0f; panY = 0f }
                val banner = hint ?: if (mode == Mode.HAND) handStatus else null
                if (banner != null) Pill(banner, Modifier.align(Alignment.TopCenter).padding(top = if (zoom > 1f) 84.dp else 40.dp)) {}
                rec?.let { r -> RecordingBar(r, Modifier.align(Alignment.BottomCenter).padding(bottom = trayRoom).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 14.dp)) { vm.stopRecording(); hint = "Nahrávka je v poznámke" } }
                play?.let { p ->
                    PlayerBar(
                        p, vm.note(p.noteId)?.audio ?: emptyList(), Modifier.align(Alignment.BottomCenter).padding(bottom = trayRoom).grabs(pen).windowInsetsPadding(WindowInsets.navigationBars).widthIn(max = 620.dp).padding(bottom = 12.dp),
                        onToggle = { vm.audio.toggle() }, onSeek = { vm.audio.seek(it) }, onSpeed = { vm.audio.nextSpeed() }, onClip = { vm.audio.play(p.noteId, it) },
                        onDelete = { dialog = "clip" }, onClose = { vm.audio.close() },
                    )
                }
                if (mode == Mode.TEXT && focusBlock.value != null && imeBottom > 0) TextBar(Modifier.align(Alignment.BottomCenter).imePadding().padding(bottom = 6.dp)) { pen.textCommand = it }
            }
        }
        AnimatedVisibility(
            trayVisible, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(tween(200)) { it } + fadeIn(tween(120)), exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
        ) {
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars).onSizeChanged { trayPx = it.height }) {
                    ToolTray(
                        pen = pen, wide = spread,
                        onPick = { focusManager.clearFocus(); mode = Mode.PEN; trayShown = true },
                        canUndo = vm.canUndo(activeId), canRedo = vm.canRedo(activeId),
                        onUndo = { pen.selection = null; vm.undo(activeId) }, onRedo = { pen.selection = null; vm.redo(activeId) },
                        rulerOn = pen.rulerNote != null,
                        onRuler = { pen.rulerNote = if (pen.rulerNote == null) activeId else null },
                        onClearPage = { dialog = "clear" },
                        onTapes = { open -> val t = vm.note(activeId)?.strokes?.filter { it.tool == Tool.TAPE }.orEmpty(); pen.revealed = if (open) pen.revealed + t else pen.revealed - t.toSet() },
                        onHide = { trayShown = false },
                    )
                }
        }
    }

    val active = vm.note(activeId) ?: notes.getOrNull(index)
    if (showAa && active != null) AaSheet(vm = vm, note = active, onEditFont = { showAa = false; onEditFont() }, onTemplates = { showAa = false; templates = true }, onDismiss = { showAa = false })

    templates?.let { change ->
        TemplateSheet(
            if (change) "Šablóna strany" else "Nová strana", if (change) active?.paper else null, active?.pageColor ?: vm.settings.defaultPageColor.value,
            onPick = { p ->
                templates = null
                if (change) vm.update(activeId) { it.copy(paper = p) } else { val n = vm.newNote(p); currentId = n.id; activeId = n.id }
            }, onDismiss = { templates = null },
        )
    }
    if (showPages) PagesOverview(
        vm, notes, currentId, onClose = { showPages = false },
        onPick = { id -> showPages = false; jump(id) },
        onAll = { showPages = false; leave() },
        onNew = { showPages = false; val last = notes.lastOrNull(); val n = if (last != null && last.isEmpty) last else vm.newNote(); currentId = n.id; activeId = n.id },
    )
    if (showStickers) StickerSheet(onPick = { showStickers = false; mode = Mode.TEXT; vm.addItem(activeId, ItemKind.STICKER, it, 130f, 130f) }, onDismiss = { showStickers = false })

    if (showMore && active != null) {
        val a = activity
        MoreSheet(
            listOf(
                "Nová strana" to listOf(
                    Tile("Nová strana", Icons.Default.Add) {
                        if (vm.settings.askTemplate.value) templates = false else {
                            val last = notes.lastOrNull()
                            val n = if (last != null && last.isEmpty) last else vm.newNote()
                            currentId = n.id; activeId = n.id
                        }
                    },
                    Tile("Zo šablóny", Icons.Default.NoteAdd) { templates = false },
                    Tile("Duplikovať", Icons.Default.LibraryAdd) { vm.duplicate(active.id)?.let { currentId = it.id; activeId = it.id } },
                    Tile("Otvoriť PDF", Icons.Default.PictureAsPdf) { pdf.launch(arrayOf("application/pdf")) },
                ),
                "Vložiť na stranu" to listOf(
                    Tile("Fotka", Icons.Default.Image) { mode = Mode.TEXT; photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Tile("Odfotiť", Icons.Default.PhotoCamera) { mode = Mode.TEXT; runCatching { camera.launch(shotUri) }.onFailure { vm.message.value = "Fotoaparát sa nepodarilo otvoriť." } },
                    Tile("Lístok", Icons.Default.StickyNote2) { mode = Mode.TEXT; vm.addItem(activeId, ItemKind.STICKY, "Ťukni a uprav", 330f, 260f, STICKY_COLORS[0]) },
                    Tile("Nálepka", Icons.Default.EmojiEmotions) { showStickers = true },
                    Tile("Diktovať", Icons.Default.RecordVoiceOver) { dictate() },
                    Tile(if (rec != null) "Zastaviť nahrávanie" else "Nahrať zvuk", Icons.Default.Mic, on = rec != null) { if (rec != null) vm.stopRecording() else startRec() },
                    Tile("Prehrať zvuk", Icons.Default.PlayArrow) { active.audio.lastOrNull()?.let { vm.audio.play(active.id, it) } ?: run { vm.message.value = "V tejto poznámke nie je nahrávka." } },
                ),
                "Výber" to listOfNotNull(
                    Tile("Vybrať všetko", Icons.Default.SelectAll) { if (active.isEmpty) hint = "Strana je prázdna" else pen.selection = active.selectAll().takeIf { !it.isEmpty } },
                    vm.clipboard?.let { c -> Tile("Vložiť skopírované", Icons.Default.ContentPaste) { val (after, sel) = active.paste(c); vm.update(active.id) { after }; pen.selection = sel } },
                ),
                "Táto strana" to listOf(
                    Tile("Záložka", Icons.Default.Bookmark, on = active.marked) { dialog = "mark" },
                    Tile("Názov", Icons.Default.Title) { dialog = "name" },
                    Tile("Obľúbená", Icons.Default.Star, on = active.starred) { vm.meta(active.id) { it.copy(starred = !it.starred) } },
                    Tile("Priečinok", Icons.Default.Folder, on = active.folder.isNotEmpty()) { dialog = "folder" },
                    Tile("Štítky", Icons.Default.Sell, on = active.tags.isNotEmpty()) { dialog = "tags" },
                    Tile("Pripomenúť", Icons.Default.Notifications, on = active.reminder > System.currentTimeMillis()) {
                        if (active.reminder > System.currentTimeMillis()) dialog = "reminder" else {
                            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                            pickDateTime(ctx, 0) { t -> if (t > System.currentTimeMillis()) { vm.remind(active.id, t); hint = "Pripomeniem ${formatDate(t)}" } else hint = "Tento čas už prešiel" }
                        }
                    },
                    Tile("Zamknúť", Icons.Default.Lock, on = active.locked) {
                        if (a != null && !AppLock.available(a)) vm.message.value = "Najprv si v telefóne nastav PIN alebo odtlačok."
                        else { vm.unlocked.value += active.id; vm.meta(active.id) { it.copy(locked = !it.locked) }; hint = if (active.locked) "Zámok je vypnutý" else "Pri ďalšom otvorení si vypýta odtlačok" }
                    },
                    Tile("Šablóna", Icons.Default.Dashboard) { templates = true },
                    Tile("Predĺžiť stranu", Icons.Default.UnfoldMore) { vm.update(active.id) { it.copy(minHeight = maxOf(it.minHeight, it.contentBottom, Page.H) + 700f) }; hint = "Strana je dlhšia, posúvaj ju dvoma prstami" },
                    Tile("Kartičky", Icons.Default.School) { onStudy(active.id) },
                ),
                "Poslať a vymazať" to listOf(
                    Tile("Poslať PDF", Icons.Default.PictureAsPdf) { vm.sharePdf(ctx, listOf(active), active.title) },
                    Tile("Poslať obrázok", Icons.Default.Share) { vm.sharePng(ctx, active) },
                    Tile("Poslať text", Icons.Default.Notes) { if (active.plainText.isBlank()) vm.message.value = "Na strane nie je žiadny text." else vm.exporter.shareText(ctx, active.plainText) },
                    Tile("Do koša", Icons.Default.Delete, danger = true) {
                        val i = notes.indexOfFirst { it.id == active.id }
                        val next = notes.getOrNull(i + 1) ?: notes.getOrNull(i - 1)
                        vm.audio.close(); vm.delete(active.id)
                        if (next == null) onAllNotes() else { currentId = next.id; activeId = next.id }
                        vm.message.value = "Poznámka je v koši."
                    },
                ),
            ), onDismiss = { showMore = false },
        )
    }

    if (active != null) when (dialog) {
        "name" -> InputDialog("Názov poznámky", active.name, active.title.ifBlank { "Bez názvu" }, onDismiss = { dialog = null }) { v -> dialog = null; vm.meta(active.id) { it.copy(name = v) } }
        "mark" -> MarkDialog(
            remember(active.id) { if (active.marked) active else active.withMark(notes).copy(marked = false) }, onDismiss = { dialog = null },
            onRemove = { dialog = null; vm.meta(active.id) { it.copy(marked = false) } },
        ) { c, v -> dialog = null; vm.meta(active.id) { it.copy(marked = true, markColor = c, markName = v) } }
        "tags" -> TagsDialog(vm.tagNames(), active.tags, onDismiss = { dialog = null }) { v -> dialog = null; vm.meta(active.id) { it.copy(tags = v) } }
        "folder" -> FolderDialog(vm.folderNames(), active.folder, onDismiss = { dialog = null }) { f ->
            dialog = null; vm.addFolder(f)
            if (vm.bookFolder != null && vm.bookFolder != f) vm.openBook(null)
            vm.meta(active.id) { it.copy(folder = f) }
        }
        "reminder" -> ConfirmDialog("Pripomienka", "Nastavená na ${formatDate(active.reminder)}.", "Zrušiť pripomienku", onDismiss = { dialog = null }) { dialog = null; vm.remind(active.id, 0L) }
        "clear" -> ConfirmDialog("Zmazať kresbu?", "Zmiznú všetky ťahy na tejto strane. Text a obrázky ostanú.", "Zmazať", onDismiss = { dialog = null }) { dialog = null; vm.update(active.id) { it.copy(strokes = emptyList()) } }
        "clip" -> ConfirmDialog("Vymazať nahrávku?", "Zvuk sa odstráni natrvalo. Text a kresba ostanú.", "Vymazať", onDismiss = { dialog = null }) {
            dialog = null; play?.let { p -> vm.audio.close(); vm.meta(p.noteId) { n -> n.copy(audio = n.audio.filterNot { it.id == p.clip.id }) } }
        }
    }
}

@Composable
private fun LockedPage(interactive: Boolean, onUnlock: () -> Unit) {
    Box(Modifier.fillMaxSize().background(C.Sheet), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, null, tint = C.Muted, modifier = Modifier.size(40.dp))
            Text("Zamknutá poznámka", color = C.Ink, fontFamily = FontFamily.Serif, fontSize = 18.sp, modifier = Modifier.padding(12.dp))
            if (interactive) Chip("Odomknúť", true, onClick = onUnlock)
        }
    }
}

/** Buttons above the keyboard that act on the text block with the cursor. */
@Composable
private fun TextBar(modifier: Modifier, run: ((TextFieldValue) -> TextFieldValue) -> Unit) {
    fun wrap(m: String): (TextFieldValue) -> TextFieldValue = { v ->
        val a = v.selection.min; val b = v.selection.max
        TextFieldValue(v.text.substring(0, a) + m + v.text.substring(a, b) + m + v.text.substring(b), if (a == b) TextRange(a + m.length) else TextRange(b + 2 * m.length))
    }
    fun mark(m: String): (TextFieldValue) -> TextFieldValue = { v ->
        val s = v.text.lastIndexOf('\n', v.selection.min - 1) + 1
        val has = v.text.startsWith(m, s)
        if (has) TextFieldValue(v.text.removeRange(s, s + m.length), TextRange((v.selection.end - m.length).coerceAtLeast(s)))
        else TextFieldValue(v.text.substring(0, s) + m + v.text.substring(s), TextRange(v.selection.end + m.length))
    }
    Row(
        modifier.clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable fun B(t: String, w: FontWeight = FontWeight.Normal, d: TextDecoration? = null, bg: Color = Color.Transparent, f: (TextFieldValue) -> TextFieldValue) =
            Box(Modifier.size(42.dp).clip(CircleShape).clickable { run(f) }, contentAlignment = Alignment.Center) { Text(t, fontSize = 17.sp, color = C.Ink, fontWeight = w, textDecoration = d, modifier = Modifier.background(bg)) }
        B("☐", f = mark("☐ ")); B("•", f = mark("• ")); B("1.", f = mark("1. "))
        B("B", FontWeight.Bold, f = wrap("**")); B("U", d = TextDecoration.Underline, f = wrap("__")); B("S", d = TextDecoration.LineThrough, f = wrap("~~")); B("A", bg = Color(0x99FFE14D), f = wrap("=="))
    }
}

@Composable
fun FolderDialog(names: List<String>, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var new by remember { mutableStateOf(names.isEmpty()) }
    if (new) { InputDialog("Nový priečinok", "", "Napríklad Práca", "Vytvoriť", onDismiss) { if (it.isNotBlank()) onPick(it) else onDismiss() }; return }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { new = true }) { Text("Nový priečinok") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
        title = { Text("Priečinok", fontFamily = FontFamily.Serif, color = C.Ink) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) { Chip("Bez priečinka", current.isEmpty()) { onPick("") }; names.forEach { n -> Chip(n, n == current) { onPick(n) } } } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsDialog(all: List<String>, current: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var tags by remember { mutableStateOf(current) }
    var input by remember { mutableStateOf("") }
    fun withInput() = (tags + input.split(',', ' ').map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }).distinct()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { onSave(withInput()) }) { Text("Uložiť") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
        title = { Text("Štítky", fontFamily = FontFamily.Serif, color = C.Ink) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().clip(CircleShape).background(C.Soft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    if (input.isEmpty()) Text("Nový štítok", color = C.Muted, fontSize = 15.sp)
                    BasicTextField(input, { input = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
                }
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (all + tags).distinct().forEach { t -> Chip("#$t", t in tags) { tags = if (t in tags) tags - t else tags + t } }
                }
            }
        },
    )
}

@Composable
private fun Pill(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(CircleShape).background(Color(0xE61C1D21)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(text, color = Color.White, fontSize = 13.sp) }
}

/** Static page with a "new note" affordance, used after the last note of the book. */
@Composable
private fun BlankPage(m: Modifier, interactive: Boolean, onNew: () -> Unit) {
    Box(
        m.fillMaxSize().background(C.Sheet).then(if (interactive) Modifier.clickable(onClick = onNew) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Add, null, tint = C.Muted, modifier = Modifier.size(34.dp))
            Text("Nová poznámka", color = C.Muted, fontFamily = FontFamily.Serif, fontSize = 16.sp)
        }
    }
}

@Composable
private fun SideBar(
    modifier: Modifier,
    left: Boolean,
    tray: Boolean,
    mode: Mode,
    pageText: String,
    canUndo: Boolean,
    onAll: () -> Unit,
    onAa: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onMode: (Mode) -> Unit,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    lasso: Boolean,
    onLasso: () -> Unit,
    inkDot: Color?,
    erasing: Boolean,
    onSettings: () -> Unit,
    onMore: () -> Unit,
) {
    // With the pens put away the button still tells what is in the hand.
    val drawing = mode == Mode.PEN && !lasso
    val brush = @Composable {
        Box {
            SideButton(if (drawing && erasing) Icons.Default.AutoFixNormal else Icons.Default.Brush, "Kresliť", selected = drawing) { onMode(Mode.PEN) }
            if (drawing && !tray && inkDot != null) Box(Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(inkDot))
        }
    }
    Column(
        modifier.fillMaxHeight().width(58.dp)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only((if (left) WindowInsetsSides.Start else WindowInsetsSides.End) + WindowInsetsSides.Vertical))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        // The rest scrolls when the pens take up space.
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
        SideButton(Icons.Default.Settings, "Nastavenia", onClick = onSettings)
        SideButton(Icons.Default.GridView, "Všetky poznámky", onClick = onAll)
        SideTextButton("Aa", onAa)
        LassoButton(lasso, onLasso)
        Spacer(Modifier.height(4.dp))
        SideButton(Icons.Default.KeyboardArrowLeft, "Predošlá strana", onClick = onPrev)
        Text(pageText, fontSize = 10.sp, color = C.Muted, maxLines = 2, lineHeight = 12.sp)
        SideButton(Icons.Default.KeyboardArrowRight, "Ďalšia strana", onClick = onNext)
        Spacer(Modifier.height(4.dp))
        SideButton(Icons.Default.Keyboard, "Písať klávesnicou", selected = mode == Mode.TEXT) { onMode(Mode.TEXT) }
        SideButton(Icons.Default.Edit, "Písať rukou (prevedie sa na text)", selected = mode == Mode.HAND) { onMode(Mode.HAND) }
        if (!tray) brush()
        if (!tray) {
            SideButton(Icons.AutoMirrored.Filled.Undo, "Späť", enabled = canUndo, onClick = onUndo)
            SideButton(Icons.AutoMirrored.Filled.Redo, "Dopredu", enabled = canRedo, onClick = onRedo)
        }
        }
        if (tray) brush() // always in reach, it puts the pens away
        SideButton(Icons.Default.Add, "Pridať a ďalšie možnosti", onClick = onMore)
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(41.dp).clip(CircleShape)
            .background(if (selected) C.Accent else C.Card.copy(alpha = 0.86f))
            .border(1.dp, if (selected) C.Accent else C.Line.copy(alpha = 0.8f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = when { selected -> Color.White; enabled -> C.Ink; else -> C.Line }, modifier = Modifier.size(22.dp))
    }
}

/** Dashed loop: pick several things at once by circling them. */
@Composable
private fun LassoButton(selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) Color.White else C.Ink
    Canvas(
        Modifier.size(41.dp).clip(CircleShape).background(if (selected) C.Accent else C.Card.copy(alpha = 0.86f)).border(1.dp, if (selected) C.Accent else C.Line.copy(alpha = 0.8f), CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = "Vybrať zakrúžkovaním" }
    ) {
        val w = size.width; val h = size.height
        drawOval(tint, Offset(w * 0.24f, h * 0.25f), Size(w * 0.52f, h * 0.36f), style = DStroke(w * 0.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.11f, w * 0.065f))))
        drawPath(Path().apply { moveTo(w * 0.38f, h * 0.61f); quadraticTo(w * 0.28f, h * 0.7f, w * 0.44f, h * 0.79f) }, tint, style = DStroke(w * 0.05f))
    }
}

@Composable
private fun SideTextButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(41.dp).clip(CircleShape).background(C.Card.copy(alpha = 0.86f)).border(1.dp, C.Line.copy(alpha = 0.8f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink) }
}
