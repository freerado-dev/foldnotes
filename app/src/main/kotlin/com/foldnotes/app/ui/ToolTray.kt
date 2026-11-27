package com.foldnotes.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
) {
    var moreColors by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 8.dp)
            .shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.padding(bottom = 4.dp).size(36.dp, 4.dp).clip(CircleShape).background(C.Line))
        val tools = @Composable {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (t in Tool.entries) PenIcon(t, pen.color, selected = pen.tool == t) { pen.tool = t; onPick() }
            }
        }
        val history = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Filled.Undo, "Späť", canUndo, onUndo)
                RoundIcon(Icons.AutoMirrored.Filled.Redo, "Znova", canRedo, onRedo)
            }
        }
        val colors = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                INKS.take(5).forEach { ink -> Swatch(ink.color, pen.color == ink.color) { pen.color = ink.color; onPick() } }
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
            val range = when (pen.tool) { Tool.HIGHLIGHTER -> 12f..60f; Tool.ERASER -> 10f..60f; Tool.MARKER, Tool.CRAYON -> 4f..26f; else -> 1.5f..16f }
            Row(m, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(C.Ink))
                Slider(
                    value = pen.size.coerceIn(range), onValueChange = { pen.size = it }, valueRange = range,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent),
                )
                Box(Modifier.size(18.dp).clip(CircleShape).background(C.Ink))
            }
        }
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                history()
                Spacer(Modifier.width(8.dp))
                tools()
                Spacer(Modifier.width(14.dp))
                colors()
                Spacer(Modifier.width(10.dp))
                slider(Modifier.weight(1f))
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
    if (moreColors) InkDialog(pen.color, onPick = { pen.color = it; moreColors = false; onPick() }, onDismiss = { moreColors = false })
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(2.dp).size(38.dp).clip(CircleShape).background(Color(0xFFF1EEE8)).clickable(enabled = enabled, onClick = onClick),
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
            val tip = Color(ink)
            val body = when (tool) { Tool.FOUNTAIN -> Color(0xFF2A2B30); Tool.PENCIL -> Color(0xFFF2F0EA); Tool.FINELINER -> Color(0xFFF7F7F7); Tool.MARKER -> Color(0xFFF7F7F7); Tool.HIGHLIGHTER -> tip.copy(alpha = 0.9f); Tool.CRAYON -> tip; Tool.ERASER -> Color(0xFFF7F7F7) }
            val top = h * 0.34f
            // body
            drawRoundRect(body, Offset(cx - bodyW / 2, top), Size(bodyW, h - top), CornerRadius(3f, 3f))
            drawRoundRect(Color(0x22000000), Offset(cx - bodyW / 2, top), Size(bodyW, h - top), CornerRadius(3f, 3f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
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
                Tool.ERASER -> {
                    drawRoundRect(Color(0xFFF3A6B4), Offset(cx - bodyW / 2, h * 0.12f), Size(bodyW, top - h * 0.12f + 2f), CornerRadius(5f, 5f))
                }
            }
        }
    }
}

@Composable
private fun InkDialog(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zavrieť") } },
        title = { Text("Atramenty", fontFamily = FontFamily.Serif) },
        text = {
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(INKS) { ink ->
                    Column(Modifier.clickable { onPick(ink.color) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(ink.color))
                                .border(if (ink.color == current) 3.dp else 1.dp, if (ink.color == current) C.Ink else C.Line, CircleShape)
                        )
                        Text(ink.name, fontSize = 10.sp, color = C.Muted, maxLines = 2, lineHeight = 12.sp)
                    }
                }
            }
        },
    )
}
