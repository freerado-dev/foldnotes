package com.foldnotes.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.model.Note

/** Bookmark colours, all dark enough for white text. */
val MARK_COLORS = listOf(0xFFE0483E, 0xFF2F5BEA, 0xFF2E9B5F, 0xFFD9731A, 0xFF7B52D3, 0xFF1D8F9C, 0xFFD44A86).map { it.toInt() }

fun markLabel(n: Note) = n.markName.ifBlank { noteTitle(n) }

/** A new bookmark gets a colour that no other page in the book has yet. */
fun Note.withMark(book: List<Note>): Note {
    val used = book.filter { it.marked }.map { it.markColor }
    return copy(marked = true, markColor = if (markColor != 0) markColor else MARK_COLORS.minByOrNull { c -> used.count { it == c } }!!)
}

/** Narrow ribbon hanging in the empty margin of the page; only a faint outline when the page has no bookmark. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Ribbon(note: Note, onMark: ((edit: Boolean) -> Unit)?, modifier: Modifier) {
    val tap = if (onMark == null) Modifier else Modifier.combinedClickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null, onLongClick = { onMark(true) },
    ) { onMark(false) }.semantics { contentDescription = if (note.marked) "Záložka strany" else "Pridať záložku" }
    Canvas(modifier.size(30.dp, 40.dp).then(tap)) {
        val w = 12.dp.toPx(); val x = (size.width - w) / 2; val h = (if (note.marked) 32.dp else 19.dp).toPx()
        val shape = Path().apply { moveTo(x, 0f); lineTo(x + w, 0f); lineTo(x + w, h); lineTo(x + w / 2, h - w * 0.45f); lineTo(x, h); close() }
        if (note.marked) drawPath(shape, Color(note.markColor)) else drawPath(shape, C.PaperMuted.copy(alpha = 0.4f), style = Stroke(1.dp.toPx()))
    }
}

/** Coloured strips at the edge of the notebook. A tap jumps to the page, holding one shows all names. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EdgeMarks(marks: List<Note>, here: Set<String>, right: Boolean, drawing: Boolean, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // A finger needs more room than the thin strip shows; while drawing the page has priority.
    val touch = if (drawing) 16.dp else 28.dp
    val side = if (right) Alignment.CenterEnd else Alignment.CenterStart
    val shape = if (right) RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp) else RoundedCornerShape(topEnd = 5.dp, bottomEnd = 5.dp)
    if (open) Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.12f)).clickable(remember { MutableInteractionSource() }, null) { open = false }) {
        Column(
            Modifier.align(side).padding(vertical = 60.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = if (right) Alignment.End else Alignment.Start,
        ) {
            marks.forEach { n ->
                Text(
                    markLabel(n), color = Color.White, fontSize = 15.sp, fontWeight = if (n.id in here) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(min = 90.dp, max = 240.dp).clip(shape).background(Color(n.markColor)).clickable { open = false; onPick(n.id) }.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }
    } else BoxWithConstraints(modifier.fillMaxHeight().width(touch).padding(top = 84.dp, bottom = 40.dp)) {
        // Many bookmarks make the strips shorter, never the page smaller.
        val h = (maxHeight / marks.size.coerceAtLeast(1) - 5.dp).coerceIn(5.dp, 34.dp)
        Column(Modifier.align(side), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            marks.forEach { n ->
                Box(
                    Modifier.width(touch).height(h).combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null, onLongClick = { open = true },
                    ) { onPick(n.id) }.semantics { contentDescription = "Záložka ${markLabel(n)}" },
                    contentAlignment = side,
                ) { Box(Modifier.width(if (n.id in here) 11.dp else 7.dp).fillMaxHeight().clip(shape).background(Color(n.markColor))) }
            }
        }
    }
}

/** Bookmarks above the list of pages. */
@Composable
fun MarkStrip(pages: List<Note>, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pages.forEachIndexed { i, n ->
            if (n.marked) Row(
                Modifier.clip(CircleShape).background(Color(n.markColor)).clickable { onPick(n.id) }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(markLabel(n), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
                Text("   ${i + 1}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun MarkDialog(note: Note, onDismiss: () -> Unit, onRemove: () -> Unit, onSave: (Int, String) -> Unit) {
    var color by remember { mutableIntStateOf(note.markColor) }
    var name by remember { mutableStateOf(note.markName) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { onSave(color, name.trim()) }) { Text("Uložiť") } },
        dismissButton = { TextButton(onClick = if (note.marked) onRemove else onDismiss) { Text(if (note.marked) "Odstrániť" else "Zrušiť") } },
        title = { Text("Záložka", fontFamily = FontFamily.Serif, color = C.Ink) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().clip(CircleShape).background(C.Soft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    if (name.isEmpty()) Text("Názov, napríklad Práca", color = C.Muted, fontSize = 15.sp)
                    BasicTextField(name, { name = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MARK_COLORS.forEach { c ->
                        Box(Modifier.size(30.dp).clip(CircleShape).background(Color(c)).border(if (c == color) 2.dp else 0.dp, if (c == color) C.Ink else Color.Transparent, CircleShape).clickable { color = c }, contentAlignment = Alignment.Center) {
                            if (c == color) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
    )
}
