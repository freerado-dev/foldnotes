package com.foldnotes.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import com.foldnotes.app.data.PenPreset
import com.foldnotes.app.data.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.model.Tool

@Composable
fun ToolTray(
    pen: PenState,
    wide: Boolean,
    onPick: () -> Unit = {},
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    rulerOn: Boolean = false,
    onRuler: () -> Unit = {},
    onClearPage: () -> Unit = {},
    onTapes: (Boolean) -> Unit = {},
    onHide: () -> Unit = {},
) {
    var moreColors by remember { mutableStateOf(false) }
    val pens by pen.settings.pens.flow.collectAsState()
    val eraserMode by pen.settings.eraserMode.flow.collectAsState()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 8.dp)
            .shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(C.Card)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } } // the page lies underneath; gaps must not draw on it
            .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Handle: tap it or pull it down to put the pens away.
        val hide = rememberUpdatedState(onHide)
        Box(
            Modifier.fillMaxWidth().height(18.dp).pointerInput(Unit) { detectVerticalDragGestures { ch, dy -> ch.consume(); if (dy > 2f) hide.value() } }
                .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Schovať perá") { hide.value() }.semantics { contentDescription = "Schovať perá" },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(C.Line)) }
        val tools = @Composable {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (t in Tool.entries) if (t != Tool.LASSO) PenIcon(t, pen.color, selected = pen.tool == t) { pen.tool = t; onPick() }
            }
        }
        val history = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Filled.Undo, "Späť", canUndo, onUndo)
                RoundIcon(Icons.AutoMirrored.Filled.Redo, "Dopredu", canRedo, onRedo)
            }
        }
        val colors = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                INKS.take(5).forEach { ink -> Swatch(ink.color, pen.color == ink.color) { pen.color = ink.color; if (!pen.tool.isInk && pen.tool != Tool.TAPE && pen.tool != Tool.LASER) pen.backToPen(); onPick() } }
                // Rainbow = more inks; filled with the current colour when it is not one of the quick five.
                val custom = INKS.take(5).none { it.color == pen.color }
                Box(
                    Modifier.size(30.dp).clip(CircleShape)
                        .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                        .clickable { moreColors = true },
                    contentAlignment = Alignment.Center,
                ) {
                    if (custom) Box(Modifier.size(18.dp).clip(CircleShape).background(Color(pen.color)).border(2.dp, Color.White, CircleShape))
                }
            }
        }
        val slider = @Composable { m: Modifier ->
            val range = when (pen.tool) { Tool.HIGHLIGHTER -> 12f..60f; Tool.ERASER -> 10f..60f; Tool.MARKER, Tool.CRAYON -> 4f..26f; Tool.BRUSH -> 5f..60f; Tool.TAPE -> 24f..120f; Tool.LASER -> 4f..16f; else -> 1.5f..16f }
            Row(m, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(C.Ink))
                Slider(
                    value = pen.size.coerceIn(range), onValueChange = { pen.size = it }, valueRange = range,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent, inactiveTrackColor = C.Line),
                )
                Box(Modifier.size(18.dp).clip(CircleShape).background(C.Ink))
            }
        }
        val options = @Composable {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (pen.tool) {
                    Tool.ERASER -> {
                        listOf("Celý ťah", "Presne", "Len zvýrazňovač").forEachIndexed { i, t -> Chip(t, eraserMode == i) { pen.settings.eraserMode.set(i) } }
                        Chip("Zmazať kresbu") { onClearPage() }
                    }
                    Tool.TAPE -> { TAPE_PATTERNS.forEachIndexed { i, t -> Chip(t, pen.tapePattern == i) { pen.tapePattern = i } }; Chip("Odkryť všetky") { onTapes(true) }; Chip("Zakryť všetky") { onTapes(false) } }
                    Tool.LASER -> Text("Ukazuješ bez kreslenia, stopa sama zmizne.", fontSize = 12.sp, color = C.Muted)
                    else -> {
                        pens.forEachIndexed { i, f -> FavPen(f, f == pen.preset(), onClick = { pen.use(f); onPick() }, onLong = { pen.settings.pens.set(pens.filterIndexed { j, _ -> j != i }) }) }
                        if (pens.size < 10 && pen.preset() !in pens) Chip("+ Obľúbené") { pen.settings.pens.set(pens + pen.preset()) }
                        if (pen.tool != Tool.HIGHLIGHTER) listOf("——", "– –", "· · ·").forEachIndexed { i, t -> Chip(t, pen.lineStyle == i) { pen.lineStyle = i } }
                        Chip("Pravítko", rulerOn) { onRuler() }
                    }
                }
            }
        }
        options()
        if (wide) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                history()
                Spacer(Modifier.width(6.dp))
                tools()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { colors(); slider(Modifier.fillMaxWidth().height(34.dp)) }
            }
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                history(); Spacer(Modifier.width(4.dp)); tools()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                colors(); Spacer(Modifier.width(8.dp)); slider(Modifier.weight(1f))
            }
        }
    }
    if (moreColors) InkDialog(pen.color, pen.settings, onPick = { pen.color = it; moreColors = false; onPick() }, onDismiss = { moreColors = false })
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(2.dp).size(38.dp).clip(CircleShape).background(C.Soft).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) C.Ink else C.Line) }
}

@Composable
private fun Swatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).border(if (selected) 2.5.dp else 0.dp, if (selected) C.Ink else Color.Transparent, CircleShape)
            .padding(if (selected) 4.dp else 0.dp).clip(CircleShape).background(Color(color)).clickable(onClick = onClick)
    )
}

/** A little drawing of each instrument; the selected one rises out of the tray like in a pen case. */
@Composable
private fun PenIcon(tool: Tool, ink: Int, selected: Boolean, onClick: () -> Unit) {
    val lift by animateDpAsState(if (selected) 0.dp else 12.dp, label = "pen")
    Box(Modifier.size(34.dp, 62.dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).clickable(onClick = onClick)) {
        Canvas(Modifier.size(34.dp, 62.dp).offset(y = lift)) {
            val w = size.width; val h = size.height
            val cx = w / 2
            val bodyW = w * 0.46f
            val tip = Color(if (C.dark) inkOn(0xFF2A2C33.toInt(), ink) else ink)
            val body = when (tool) { Tool.FOUNTAIN -> if (C.dark) Color(0xFF6A6E7A) else Color(0xFF2A2B30); Tool.PENCIL -> Color(0xFFF2F0EA); Tool.FINELINER -> Color(0xFFF7F7F7); Tool.MARKER -> Color(0xFFF7F7F7); Tool.HIGHLIGHTER -> tip.copy(alpha = 0.9f); Tool.CRAYON -> tip; Tool.ERASER -> Color(0xFFF7F7F7); Tool.BRUSH -> Color(0xFFB98A5A); Tool.LASSO, Tool.TAPE -> Color.Transparent; Tool.LASER -> if (C.dark) Color(0xFF6A6E7A) else Color(0xFF3A3D45) }
            val top = h * 0.34f
            // body
            val hasBody = tool != Tool.LASSO && tool != Tool.TAPE
            if (hasBody) drawRoundRect(body, Offset(cx - bodyW / 2, top), Size(bodyW, h - top), CornerRadius(3f, 3f))
            if (hasBody) drawRoundRect(Color(0x22000000), Offset(cx - bodyW / 2, top), Size(bodyW, h - top), CornerRadius(3f, 3f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
            when (tool) {
                Tool.FOUNTAIN -> {
                    val p = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx, h * 0.04f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(p, Color(0xFFD9DBDF))
                    drawLine(Color(0xFF555960), Offset(cx, h * 0.1f), Offset(cx, top), 1.4f)
                    drawRect(tip, Offset(cx - bodyW / 2, top + h * 0.12f), Size(bodyW, h * 0.06f))
                }
                Tool.PENCIL -> {
                    val p = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx, h * 0.06f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(p, Color(0xFFE8C9A0))
                    val t = Path().apply { moveTo(cx - bodyW * 0.17f, h * 0.17f); lineTo(cx, h * 0.06f); lineTo(cx + bodyW * 0.17f, h * 0.17f); close() }
                    drawPath(t, tip)
                }
                Tool.FINELINER -> {
                    val p = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx - bodyW * 0.15f, h * 0.16f); lineTo(cx + bodyW * 0.15f, h * 0.16f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(p, Color(0xFFE4E4E4))
                    drawRect(tip, Offset(cx - 1.5f, h * 0.05f), Size(3f, h * 0.11f))
                    drawRect(tip, Offset(cx - bodyW / 2, h * 0.72f), Size(bodyW, h * 0.05f))
                }
                Tool.MARKER -> {
                    val p = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx - bodyW * 0.3f, h * 0.18f); lineTo(cx + bodyW * 0.3f, h * 0.18f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(p, Color(0xFFE4E4E4))
                    drawRoundRect(tip, Offset(cx - bodyW * 0.22f, h * 0.06f), Size(bodyW * 0.44f, h * 0.13f), CornerRadius(4f, 4f))
                    drawRect(tip, Offset(cx - bodyW / 2, h * 0.72f), Size(bodyW, h * 0.05f))
                }
                Tool.HIGHLIGHTER -> {
                    val p = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx - bodyW * 0.35f, h * 0.16f); lineTo(cx + bodyW * 0.35f, h * 0.16f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(p, Color(0xFFE9E9E9))
                    val t = Path().apply { moveTo(cx - bodyW * 0.3f, h * 0.17f); lineTo(cx - bodyW * 0.3f, h * 0.08f); lineTo(cx + bodyW * 0.3f, h * 0.04f); lineTo(cx + bodyW * 0.3f, h * 0.17f); close() }
                    drawPath(t, tip)
                }
                Tool.CRAYON -> {
                    val t = Path().apply { moveTo(cx - bodyW / 2, top); lineTo(cx - bodyW * 0.2f, h * 0.08f); lineTo(cx + bodyW * 0.2f, h * 0.08f); lineTo(cx + bodyW / 2, top); close() }
                    drawPath(t, tip)
                    drawRect(Color(0x33000000), Offset(cx - bodyW / 2, h * 0.5f), Size(bodyW, h * 0.04f))
                    drawRect(Color(0x33000000), Offset(cx - bodyW / 2, h * 0.8f), Size(bodyW, h * 0.04f))
                }
                Tool.BRUSH -> {
                    drawRect(Color(0xFFC9CDD4), Offset(cx - bodyW * 0.42f, top - h * 0.07f), Size(bodyW * 0.84f, h * 0.1f))
                    val t = Path().apply { moveTo(cx - bodyW * 0.42f, top - h * 0.07f); quadraticTo(cx - bodyW * 0.55f, h * 0.15f, cx, h * 0.03f); quadraticTo(cx + bodyW * 0.55f, h * 0.15f, cx + bodyW * 0.42f, top - h * 0.07f); close() }
                    drawPath(t, tip)
                }
                Tool.LASSO -> {
                    drawOval(C.Ink, Offset(w * 0.1f, h * 0.2f), Size(w * 0.8f, h * 0.3f), style = androidx.compose.ui.graphics.drawscope.Stroke(4f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(9f, 6f))))
                    val t = Path().apply { moveTo(w * 0.35f, h * 0.49f); quadraticTo(w * 0.2f, h * 0.62f, w * 0.45f, h * 0.74f) }
                    drawPath(t, C.Ink, style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                }
                Tool.TAPE -> {
                    drawCircle(tip, w * 0.38f, Offset(cx, h * 0.36f)); drawCircle(C.Card, w * 0.17f, Offset(cx, h * 0.36f))
                    drawRect(tip, Offset(cx, h * 0.36f + w * 0.24f), Size(w * 0.5f, w * 0.14f))
                }
                Tool.LASER -> {
                    drawCircle(tip.copy(alpha = 0.3f), w * 0.26f, Offset(cx, h * 0.17f)); drawCircle(tip, w * 0.13f, Offset(cx, h * 0.17f))
                    drawRect(tip, Offset(cx - bodyW / 2, h * 0.55f), Size(bodyW, h * 0.06f))
                }
                Tool.ERASER -> {
                    drawRoundRect(Color(0xFFF3A6B4), Offset(cx - bodyW / 2, h * 0.12f), Size(bodyW, top - h * 0.12f + 2f), CornerRadius(5f, 5f))
                }
            }
        }
    }
}

/** Favourite pen; long press removes it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavPen(p: PenPreset, selected: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    Box(
        Modifier.size(48.dp, 34.dp).clip(RoundedCornerShape(17.dp)).background(C.Soft).border(if (selected) 2.dp else 0.dp, if (selected) C.Accent else Color.Transparent, RoundedCornerShape(17.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        Canvas(Modifier.size(48.dp, 34.dp)) {
            val u = size.width / 48f
            val xs = FloatArray(13) { (10 + it * 2.3f) * u }; val ys = FloatArray(13) { (17 + 5 * kotlin.math.sin(it * 0.52f)) * u }
            drawInk(p.tool, p.color, (p.size * 0.55f).coerceIn(1.6f, 13f) * u, xs, ys, FloatArray(13) { 0.6f }, 13, p.style, if (C.dark) 0xFF363942.toInt() else -1)
        }
    }
}

/** Ready-made inks, the user's own colours and a mixer. */
@Composable
fun InkDialog(current: Int, settings: Settings, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val mine by settings.myColors.flow.collectAsState()
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(current, it) } }
    var h by remember { mutableStateOf(hsv[0]) }
    var s by remember { mutableStateOf(hsv[1]) }
    var v by remember { mutableStateOf(hsv[2]) }
    val mixed = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { if (mixed !in mine) settings.myColors.set((listOf(mixed) + mine).take(16)); onPick(mixed) }) { Text("Použiť namiešanú") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zavrieť") } },
        title = { Text("Farby", fontFamily = FontFamily.Serif, color = C.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (row in (INKS.map { it.color } + mine).chunked(8)) Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c -> Box(Modifier.size(30.dp).clip(CircleShape).background(Color(c)).border(if (c == current) 3.dp else 1.dp, if (c == current) C.Accent else C.Line, CircleShape).clickable { onPick(c) }) }
                }
                Text("Namiešaj si vlastnú", fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(mixed)).border(1.dp, C.Line, RoundedCornerShape(12.dp)))
                Mixer("Odtieň", h, 360f) { h = it }; Mixer("Sýtosť", s, 1f) { s = it }; Mixer("Jas", v, 1f) { v = it }
            }
        },
    )
}

@Composable
private fun Mixer(label: String, value: Float, max: Float, onChange: (Float) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, fontSize = 13.sp, color = C.Ink, modifier = Modifier.width(62.dp))
    Slider(value, onChange, valueRange = 0f..max, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent, inactiveTrackColor = C.Line))
}
