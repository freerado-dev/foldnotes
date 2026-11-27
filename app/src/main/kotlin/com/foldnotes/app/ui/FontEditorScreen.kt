@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.foldnotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.font.GlyphBuilder
import com.foldnotes.app.font.TracedStroke
import kotlin.math.abs

private val TABS = listOf(
    "Malé písmená" to GlyphBuilder.LOWER,
    "Veľké písmená" to GlyphBuilder.UPPER,
    "Čísla a znaky" to GlyphBuilder.DIGITS,
    "Diakritika" to GlyphBuilder.MARKS,
)

@Composable
fun FontEditorScreen(vm: NotesViewModel, onDone: () -> Unit) {
    val store = vm.myFont
    val glyphs by store.glyphs.collectAsState()
    val mine by store.font.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var radius by remember { mutableFloatStateOf(26f) }
    val chars = TABS[tab].second
    val ch = chars[idx.coerceIn(0, chars.lastIndex)]
    val strokes = remember(ch) { mutableStateListOf<TracedStroke>().apply { addAll(glyphs[ch].orEmpty()) } }

    fun finish() { store.rebuild(); onDone() }
    BackHandler { finish() }

    fun move(d: Int) {
        store.rebuild()
        val ni = idx + d
        when {
            ni in chars.indices -> idx = ni
            ni >= chars.size && tab < TABS.lastIndex -> { tab++; idx = 0 }
            ni < 0 && tab > 0 -> { tab--; idx = TABS[tab].second.lastIndex }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F6F2)).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Close, "Zavrieť", tint = C.Ink, modifier = Modifier.clip(CircleShape).clickable { finish() }.padding(8.dp))
            Text("Môj rukopis", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = C.Ink, modifier = Modifier.weight(1f).padding(start = 4.dp))
            Box(Modifier.clip(CircleShape).background(C.Accent).clickable { finish() }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Hotovo", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
        // Tabs
        LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(TABS) { i, t ->
                val sel = i == tab
                Box(
                    Modifier.clip(CircleShape).background(if (sel) C.Ink else Color.White).border(1.dp, if (sel) C.Ink else C.Line, CircleShape)
                        .clickable { tab = i; idx = 0 }.padding(horizontal = 14.dp, vertical = 7.dp)
                ) { Text(t.first, color = if (sel) Color.White else C.Ink, fontSize = 13.sp) }
            }
        }
        // Alphabet strip
        val strip = rememberLazyListState()
        LaunchedEffect(tab, idx) { strip.animateScrollToItem((idx - 3).coerceAtLeast(0)) }
        LazyRow(state = strip, modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(chars) { i, c ->
                val sel = i == idx
                val has = glyphs[c]?.isNotEmpty() == true
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(if (sel) C.Accent else Color.Transparent).clickable { store.rebuild(); idx = i },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(c, fontSize = 17.sp, color = when { sel -> Color.White; has -> C.Ink; else -> C.Muted.copy(alpha = 0.6f) }, fontWeight = if (has) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        // Tracing canvas
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val s = with(density) { minOf(maxWidth.toPx() / GlyphBuilder.BOX_W, maxHeight.toPx() / GlyphBuilder.BOX_H) }
            val w = with(density) { (GlyphBuilder.BOX_W * s).toDp() }
            val h = with(density) { (GlyphBuilder.BOX_H * s).toDp() }
            var live by remember { mutableStateOf<List<Offset>>(emptyList()) }
            Box(Modifier.size(w, h).shadow(4.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                Canvas(
                    Modifier.fillMaxSize().pointerInput(ch, s, radius) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val pts = ArrayList<Offset>()
                            pts += down.position / s
                            live = pts.toList()
                            while (true) {
                                val ev = awaitPointerEvent()
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                for (hh in c.historical) pts += hh.position / s
                                pts += c.position / s
                                c.consume()
                                live = pts.toList()
                                if (!c.pressed) break
                            }
                            val clean = pts.filterIndexed { i, p -> i == 0 || abs(p.x - pts[i - 1].x) + abs(p.y - pts[i - 1].y) > 1.5f }
                            strokes += TracedStroke(FloatArray(clean.size) { clean[it].x }, FloatArray(clean.size) { clean[it].y }, radius)
                            store.set(ch, strokes.toList())
                            live = emptyList()
                        }
                    }
                ) {
                    scale(s, pivot = Offset.Zero) {
                        val bw = GlyphBuilder.BOX_W
                        val guide = Color(0xFF9DB4D6)
                        val cap = GlyphBuilder.BASELINE - GlyphBuilder.CAP_HEIGHT
                        val xh = GlyphBuilder.BASELINE - GlyphBuilder.X_HEIGHT
                        val desc = GlyphBuilder.BASELINE - GlyphBuilder.DESCENDER
                        drawLine(guide.copy(alpha = 0.5f), Offset(0f, cap), Offset(bw, cap), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f)))
                        drawLine(guide.copy(alpha = 0.6f), Offset(0f, xh), Offset(bw, xh), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 10f)))
                        drawLine(guide, Offset(0f, GlyphBuilder.BASELINE), Offset(bw, GlyphBuilder.BASELINE), 5f)
                        drawLine(guide.copy(alpha = 0.35f), Offset(0f, desc), Offset(bw, desc), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f)))
                        // Ghost letter to trace over.
                        val paint = android.graphics.Paint().apply {
                            isAntiAlias = true; textSize = 960f; color = 0x1F000000; textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.DEFAULT
                        }
                        drawContext.canvas.nativeCanvas.drawText(ch, bw / 2, GlyphBuilder.BASELINE, paint)
                        val ink = Color(0xFF1F3A6B)
                        for (st in strokes) drawTraced(st.xs.indices.map { Offset(st.xs[it], st.ys[it]) }, st.r, ink)
                        if (live.isNotEmpty()) drawTraced(live, radius, ink)
                    }
                }
                Text(
                    if (strokes.isEmpty()) "Obkresli „$ch“ prstom" else "", fontSize = 13.sp, color = C.Muted,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                )
            }
        }
        // Controls
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorButton(Icons.Default.KeyboardArrowLeft, "Predošlé") { move(-1) }
            Spacer(Modifier.width(6.dp))
            EditorButton(Icons.AutoMirrored.Filled.Undo, "Späť") { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.lastIndex); store.set(ch, strokes.toList()) } }
            Spacer(Modifier.width(6.dp))
            EditorButton(Icons.Default.DeleteOutline, "Vymazať") { strokes.clear(); store.set(ch, emptyList()) }
            Slider(
                radius, { radius = it }, valueRange = 12f..48f, modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent),
            )
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(C.Accent).clickable { move(1) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.KeyboardArrowRight, "Ďalšie", tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
        // Live preview of the generated font.
        val f = mine
        Text(
            if (f == null) "Ukážka sa objaví po prvom písmene." else "Príliš žltučký kôň úpel ďábelské ódy.",
            fontFamily = f?.family ?: FontFamily.Serif, fontSize = 22.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTraced(pts: List<Offset>, r: Float, color: Color) {
    if (pts.isEmpty()) return
    if (pts.size == 1) { drawCircle(color, r, pts[0]); return }
    val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
    drawPath(p, color, style = DStroke(width = r * 2, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun EditorButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.White).border(1.dp, C.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = C.Ink) }
}
