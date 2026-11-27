package com.foldnotes.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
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
) {
    val notes by vm.notes.collectAsState()
    val mine by vm.myFont.font.collectAsState()
    val fingerWithStylus by vm.settings.fingerWithStylus.collectAsState()
    val handStatus by vm.handwriting.status.collectAsState()
    vm.historyTick.collectAsState().value

    var currentId by remember { mutableStateOf(startId) }
    var activeId by remember { mutableStateOf(startId) }
    var mode by remember { mutableStateOf(Mode.TEXT) }
    val pen = remember { PenState() }
    val focusBlock = remember { mutableStateOf<Long?>(null) }
    var showAa by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    // Zoom & pan of the whole notebook (two fingers).
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val index = notes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    LaunchedEffect(currentId) { vm.settings.lastNoteId = currentId }
    LaunchedEffect(mode) { if (mode == Mode.HAND) vm.handwriting.prepare() }
    LaunchedEffect(hint) { if (hint != null) { delay(2400); hint = null } }

    fun leave() { focusManager.clearFocus(); vm.dropIfEmpty(currentId); onAllNotes() }
    BackHandler {
        when {
            zoom > 1f -> { zoom = 1f; panX = 0f; panY = 0f }
            fullscreen -> fullscreen = false
            else -> leave()
        }
    }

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
            val visible = view.rootView.height - imeBottom - with(density) { 28.dp.toPx() }
            max(0f, unlifted - visible + with(density) { 8.dp.toPx() })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFF2EFE8))) {
        val spread = isSpread(maxWidth.value, maxHeight.value)
        val step = if (spread) 2 else 1
        val target = if (spread) index - index % 2 else index

        fun go(delta: Int) {
            val ni = target + delta * step
            if (ni < 0) return
            if (ni >= notes.size) {
                if (delta > 0 && notes.lastOrNull()?.isEmpty != true) { val n = vm.newNote(); currentId = n.id; activeId = n.id }
                return
            }
            focusManager.clearFocus()
            currentId = notes[ni].id; activeId = currentId
        }
        val goRef = rememberUpdatedState<(Int) -> Unit> { go(it) }
        val leaveRef = rememberUpdatedState<() -> Unit> { leave() }

        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().clipToBounds()
                    .onSizeChanged { boxSize = it }
                    .pointerInput(Unit) {
                        // Two fingers: spread apart = full screen, then zoom; pinch together = zoom out, then show the menu.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var total = 1f
                            var zoomed = false
                            var twoFingers = false
                            do {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                if (ev.changes.count { it.pressed } >= 2) {
                                    twoFingers = true
                                    val zc = ev.calculateZoom()
                                    val pan = ev.calculatePan()
                                    val c = ev.calculateCentroid()
                                    total *= zc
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
                                }
                            } while (ev.changes.any { it.pressed })
                            if (!twoFingers) return@awaitEachGesture
                            if (zoom < 1.04f) { zoom = 1f; panX = 0f; panY = 0f }
                            if (!zoomed) {
                                when {
                                    total > 1.15f && !fullscreen -> { fullscreen = true; focusManager.clearFocus(); hint = "Roztiahni znova pre zoom · stiahni pre ponuku" }
                                    total < 0.87f && fullscreen -> fullscreen = false
                                    total < 0.87f && !fullscreen -> leaveRef.value()
                                }
                            }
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
                        target = target, spread = spread,
                        canForward = target + step < notes.size,
                        paperColor = { i -> Color(notes.getOrNull(i)?.pageColor ?: 0xFFFBF8F1.toInt()) },
                        onDragTurn = { i -> notes.getOrNull(i)?.let { focusManager.clearFocus(); currentId = it.id; activeId = it.id } },
                    ) { i, interactive, m ->
                        val n = notes.getOrNull(i)
                        if (n == null) BlankPage(m, interactive) { val nn = vm.newNote(); currentId = nn.id; activeId = nn.id }
                        else PageView(
                            note = n, font = Fonts.get(n.fontId, mine), mode = mode, pen = pen,
                            fingerWithStylus = fingerWithStylus, interactive = interactive, focusBlock = focusBlock,
                            onUpdate = { key, t -> activeId = n.id; vm.update(n.id, key, t) },
                            onTurn = { goRef.value(it) }, onCaret = { caret = it },
                            modifier = m, pageLabel = "${i + 1}",
                            recognize = { strokes, pre -> activeId = n.id; vm.handwriting.recognize(strokes, pre, Page.W, Page.H) },
                        )
                    }
                }

                if (!fullscreen) {
                    SideBar(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        mode = mode,
                        pageText = if (spread) "${target + 1}–${minOf(target + 2, max(notes.size, target + 1))}\n/ ${notes.size}" else "${index + 1} / ${notes.size}",
                        canUndo = vm.canUndo(activeId),
                        onAll = { leave() },
                        onAa = { focusManager.clearFocus(); showAa = true },
                        onPrev = { go(-1) }, onNext = { go(1) },
                        onMode = { focusManager.clearFocus(); mode = it },
                        onUndo = { vm.undo(activeId) },
                        onNew = {
                            focusManager.clearFocus()
                            val last = notes.lastOrNull()
                            val n = if (last != null && last.isEmpty) last else vm.newNote()
                            currentId = n.id; activeId = n.id
                        },
                    )
                }
                if (zoom > 1f) Pill("${(zoom * 100).toInt()} %  ·  späť na 100 %", Modifier.align(Alignment.TopCenter).padding(top = 40.dp)) { zoom = 1f; panX = 0f; panY = 0f }
                val banner = hint ?: if (mode == Mode.HAND) handStatus else null
                AnimatedVisibility(banner != null, Modifier.align(Alignment.TopCenter).padding(top = 40.dp), enter = fadeIn(), exit = fadeOut()) {
                    Pill(banner ?: "", Modifier) {}
                }
            }
            if (mode == Mode.PEN) {
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                    ToolTray(
                        pen = pen, wide = spread,
                        canUndo = vm.canUndo(activeId), canRedo = vm.canRedo(activeId),
                        onUndo = { vm.undo(activeId) }, onRedo = { vm.redo(activeId) },
                    )
                }
            }
        }
    }

    if (showAa) {
        val n = vm.note(activeId) ?: notes.getOrNull(index)
        if (n != null) AaSheet(vm = vm, note = n, onEditFont = { showAa = false; onEditFont() }, onDismiss = { showAa = false })
    }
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
        m.fillMaxSize().background(Color(0xFFF6F3EC)).then(if (interactive) Modifier.clickable(onClick = onNew) else Modifier),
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
    mode: Mode,
    pageText: String,
    canUndo: Boolean,
    onAll: () -> Unit,
    onAa: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onMode: (Mode) -> Unit,
    onUndo: () -> Unit,
    onNew: () -> Unit,
) {
    Column(
        modifier.fillMaxHeight().width(58.dp)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.End + WindowInsetsSides.Vertical))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        SideButton(Icons.Default.Bookmark, "Všetky poznámky", onClick = onAll)
        SideTextButton("Aa", onAa)
        Spacer(Modifier.height(4.dp))
        SideButton(Icons.Default.KeyboardArrowLeft, "Predošlá strana", onClick = onPrev)
        Text(pageText, fontSize = 10.sp, color = C.Muted, maxLines = 2, lineHeight = 12.sp)
        SideButton(Icons.Default.KeyboardArrowRight, "Ďalšia strana", onClick = onNext)
        Spacer(Modifier.height(4.dp))
        SideButton(Icons.Default.Keyboard, "Písať klávesnicou", selected = mode == Mode.TEXT) { onMode(Mode.TEXT) }
        SideButton(Icons.Default.Edit, "Písať rukou (prevedie sa na text)", selected = mode == Mode.HAND) { onMode(Mode.HAND) }
        SideButton(Icons.Default.Brush, "Kresliť", selected = mode == Mode.PEN) { onMode(Mode.PEN) }
        SideButton(Icons.AutoMirrored.Filled.Undo, "Späť", enabled = canUndo, onClick = onUndo)
        Spacer(Modifier.height(4.dp))
        SideButton(Icons.Default.Add, "Nová poznámka", onClick = onNew)
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(if (selected) C.Accent else Color.White.copy(alpha = 0.82f))
            .border(1.dp, if (selected) C.Accent else C.Line.copy(alpha = 0.8f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = when { selected -> Color.White; enabled -> C.Ink; else -> C.Line }, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SideTextButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.82f)).border(1.dp, C.Line.copy(alpha = 0.8f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink) }
}
