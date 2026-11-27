package com.foldnotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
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
    vm.historyTick.collectAsState().value

    var currentId by remember { mutableStateOf(startId) }
    var activeId by remember { mutableStateOf(startId) }
    var mode by remember { mutableStateOf(Mode.TEXT) }
    val pen = remember { PenState() }
    val focusBlock = remember { mutableStateOf<Long?>(null) }
    var showAa by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val index = notes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    LaunchedEffect(currentId) { vm.settings.lastNoteId = currentId }

    BackHandler { focusManager.clearFocus(); vm.dropIfEmpty(currentId); onAllNotes() }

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

    Box(Modifier.fillMaxSize().background(C.Desk)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))) {
            val spread = isSpread(maxWidth.value, maxHeight.value)
            val step = if (spread) 2 else 1
            val target = if (spread) index - index % 2 else index
            fun go(delta: Int) {
                val ni = (target + delta * step)
                if (ni < 0) return
                if (ni >= notes.size) {
                    // Turning past the last page starts a new note.
                    if (delta > 0 && notes.lastOrNull()?.isEmpty != true) { val n = vm.newNote(); currentId = n.id; activeId = n.id }
                    return
                }
                focusManager.clearFocus()
                currentId = notes[ni].id; activeId = currentId
            }

            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(
                        Modifier.weight(1f).fillMaxWidth()
                            .graphicsLayer { translationY = -lift }
                            .padding(horizontal = if (spread) 18.dp else 10.dp, vertical = 10.dp)
                    ) {
                        val pageSlot: @Composable (Int, Boolean, Modifier) -> Unit = { i, interactive, m ->
                            val n = notes.getOrNull(i)
                            if (n == null) BlankPage(m, interactive) { val nn = vm.newNote(); currentId = nn.id; activeId = nn.id }
                            else PageView(
                                note = n, font = Fonts.get(n.fontId, mine), mode = mode, pen = pen,
                                fingerWithStylus = fingerWithStylus, interactive = interactive, focusBlock = focusBlock,
                                onUpdate = { key, t -> activeId = n.id; vm.update(n.id, key, t) },
                                onTurn = { go(it) }, onCaret = { caret = it },
                                modifier = m, pageLabel = "${i + 1}",
                            )
                        }
                        Flipper(target = target, spread = spread, page = pageSlot)
                    }
                    if (mode == Mode.PEN) {
                        ToolTray(
                            pen = pen, wide = spread,
                            canUndo = vm.canUndo(activeId), canRedo = vm.canRedo(activeId),
                            onUndo = { vm.undo(activeId) }, onRedo = { vm.redo(activeId) },
                        )
                    }
                }
                SideBar(
                    mode = mode,
                    pageText = if (spread) "${target + 1}–${minOf(target + 2, max(notes.size, target + 1))} / ${notes.size}" else "${index + 1} / ${notes.size}",
                    canUndo = vm.canUndo(activeId),
                    onAll = { focusManager.clearFocus(); vm.dropIfEmpty(currentId); onAllNotes() },
                    onAa = { focusManager.clearFocus(); showAa = true },
                    onPrev = { go(-1) }, onNext = { go(1) },
                    onPen = { focusManager.clearFocus(); mode = if (mode == Mode.PEN) Mode.TEXT else Mode.PEN },
                    onText = { mode = Mode.TEXT },
                    onUndo = { vm.undo(activeId) },
                    onNew = {
                        focusManager.clearFocus()
                        val last = notes.lastOrNull()
                        val n = if (last != null && last.isEmpty) last else vm.newNote()
                        currentId = n.id; activeId = n.id
                    },
                )
            }
        }
    }

    if (showAa) {
        val n = vm.note(activeId) ?: notes.getOrNull(index)
        if (n != null) AaSheet(vm = vm, note = n, onEditFont = { showAa = false; onEditFont() }, onDismiss = { showAa = false })
    }
}

/** Static page with a "new note" affordance, used after the last note of the book. */
@Composable
private fun BlankPage(m: Modifier, interactive: Boolean, onNew: () -> Unit) {
    BoxWithConstraints(m.fillMaxSize(), contentAlignment = Alignment.Center) {
        val s = with(LocalDensity.current) { pageScale(maxWidth.toPx(), maxHeight.toPx()) }
        val w = with(LocalDensity.current) { (Page.W * s).toDp() }
        val h = with(LocalDensity.current) { (Page.H * s).toDp() }
        Box(
            Modifier.size(w, h).clip(RoundedCornerShape(3.dp)).background(Color(0xFFF6F3EC))
                .border(1.dp, C.Line, RoundedCornerShape(3.dp))
                .then(if (interactive) Modifier.clickable(onClick = onNew) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Add, null, tint = C.Muted, modifier = Modifier.size(34.dp))
                Text("Nová poznámka", color = C.Muted, fontFamily = FontFamily.Serif, fontSize = 16.sp)
            }
        }
    }
}

/**
 * Turns pages. Folded: the page swings around its left edge. Spread: the right-hand leaf turns over the spine.
 */
@Composable
private fun Flipper(target: Int, spread: Boolean, page: @Composable (Int, Boolean, Modifier) -> Unit) {
    var shown by remember { mutableIntStateOf(target) }
    var from by remember { mutableIntStateOf(target) }
    var lastSpread by remember { mutableStateOf(spread) }
    val prog = remember { Animatable(1f) }
    LaunchedEffect(target, spread) {
        if (spread != lastSpread) { lastSpread = spread; shown = target; from = target; prog.snapTo(1f); return@LaunchedEffect }
        if (target != shown) {
            from = shown; shown = target
            prog.snapTo(0f)
            prog.animateTo(1f, tween(if (spread) 650 else 480, easing = FastOutSlowInEasing))
            from = shown
        }
    }
    val p = prog.value
    val animating = p < 1f && from != shown
    val forward = shown > from
    val density = LocalDensity.current.density

    if (!spread) {
        Box(Modifier.fillMaxSize()) {
            if (!animating) page(shown, true, Modifier)
            else if (forward) {
                page(shown, false, Modifier)
                Leaf(angle = -100f * p, originX = 0f, density = density, shade = p) { page(from, false, Modifier) }
            } else {
                page(from, false, Modifier)
                Leaf(angle = -100f * (1 - p), originX = 0f, density = density, shade = 1 - p) { page(shown, false, Modifier) }
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            val left = if (!animating) shown else if (forward) from else shown
            val right = if (!animating) shown + 1 else if (forward) shown + 1 else from + 1
            Box(Modifier.weight(1f).fillMaxHeight()) { page(left, !animating, Modifier) }
            Box(Modifier.weight(1f).fillMaxHeight()) { page(right, !animating, Modifier) }
        }
        if (animating) {
            val angle = 180f * p
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (forward && angle > 90f) {
                        // Second half of the turn: the leaf's back lands on the left side.
                        Leaf(angle = 180f - angle, originX = 1f, density = density, shade = (180f - angle) / 90f) { page(shown, false, Modifier) }
                    } else if (!forward && angle <= 90f) {
                        Leaf(angle = angle, originX = 1f, density = density, shade = angle / 90f) { page(from, false, Modifier) }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (angle <= 90f && forward) {
                        Leaf(angle = -angle, originX = 0f, density = density, shade = angle / 90f) { page(from + 1, false, Modifier) }
                    } else if (angle > 90f && !forward) {
                        Leaf(angle = -(180f - angle), originX = 0f, density = density, shade = (180f - angle) / 90f) { page(shown + 1, false, Modifier) }
                    }
                }
            }
        }
        // Spine shadow between the two pages.
        Box(
            Modifier.align(Alignment.Center).width(26.dp).fillMaxHeight().background(
                Brush.horizontalGradient(listOf(Color.Transparent, Color(0x22000000), Color(0x33000000), Color(0x22000000), Color.Transparent))
            )
        )
    }
}

@Composable
private fun Leaf(angle: Float, originX: Float, density: Float, shade: Float, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin(originX, 0.5f)
            rotationY = angle
            cameraDistance = 18f * density
        }
    ) {
        content()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (0.22f * shade.coerceIn(0f, 1f)))))
    }
}

@Composable
private fun SideBar(
    mode: Mode,
    pageText: String,
    canUndo: Boolean,
    onAll: () -> Unit,
    onAa: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPen: () -> Unit,
    onText: () -> Unit,
    onUndo: () -> Unit,
    onNew: () -> Unit,
) {
    Column(
        Modifier.width(54.dp).fillMaxHeight().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.End)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        SideButton(Icons.Default.Bookmark, "Všetky poznámky", onClick = onAll)
        SideTextButton("Aa", onAa)
        Spacer(Modifier.height(6.dp))
        SideButton(Icons.Default.KeyboardArrowLeft, "Predošlá strana", onClick = onPrev)
        Text(pageText, fontSize = 10.sp, color = C.Muted, maxLines = 2)
        SideButton(Icons.Default.KeyboardArrowRight, "Ďalšia strana", onClick = onNext)
        Spacer(Modifier.height(6.dp))
        SideButton(Icons.Default.Keyboard, "Písať klávesnicou", selected = mode == Mode.TEXT, onClick = onText)
        SideButton(Icons.Default.Edit, "Písať perom", selected = mode == Mode.PEN, onClick = onPen)
        SideButton(Icons.AutoMirrored.Filled.Undo, "Späť", enabled = canUndo, onClick = onUndo)
        Spacer(Modifier.height(6.dp))
        SideButton(Icons.Default.Add, "Nová poznámka", onClick = onNew)
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .background(if (selected) C.Accent else Color.White.copy(alpha = 0.9f))
            .border(1.dp, if (selected) C.Accent else C.Line, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = when { selected -> Color.White; enabled -> C.Ink; else -> C.Line }, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SideTextButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)).border(1.dp, C.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = C.Ink) }
}
