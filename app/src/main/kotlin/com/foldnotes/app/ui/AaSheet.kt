package com.foldnotes.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.font.HandFont
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import com.foldnotes.app.model.PaperGroup
import com.foldnotes.app.model.TextSize

const val SAMPLE = "Píšem si poznámky – ľahko a s radosťou."

/** "Aa": handwriting font, text size and colour, paper pattern and colour of the current note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AaSheet(vm: NotesViewModel, note: Note, onEditFont: () -> Unit, onTemplates: () -> Unit, onDismiss: () -> Unit) {
    val mine by vm.myFont.font.collectAsState()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun set(t: (Note) -> Note) = vm.update(note.id, "aa", t)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.Sheet) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            item {
                Text("Vzhľad poznámky", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink)
                Spacer(Modifier.height(14.dp))
                Label("Šablóna strany")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (listOf(note.paper) + Paper.entries.filter { it.group == PaperGroup.BASIC && it != note.paper }).forEach { p ->
                        PaperChip(p, note.pageColor, note.paper == p) { set { it.copy(paper = p) }; vm.settings.setDefaultPaper(p) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Chip("Všetky šablóny (${Paper.entries.size})", onClick = onTemplates)
                Spacer(Modifier.height(14.dp))
                Label("Farba strany")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PAGE_COLORS.forEach { (name, c) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { set { it.copy(pageColor = c) }; vm.settings.setDefaultPageColor(c) }) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(c)).border(if (note.pageColor == c) 2.5.dp else 1.dp, if (note.pageColor == c) C.Ink else C.Line, CircleShape))
                            Text(name, fontSize = 11.sp, color = C.Muted)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Label("Farba a veľkosť písma")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    INKS.forEach { ink ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Color(ink.color))
                                .border(if (note.inkColor == ink.color) 3.dp else 0.dp, if (note.inkColor == ink.color) C.Accent else Color.Transparent, CircleShape)
                                .clickable { set { it.copy(inkColor = ink.color) } }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(C.Soft).padding(3.dp)) {
                    TextSize.entries.forEach { ts ->
                        val sel = note.textSize == ts
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) C.Card else Color.Transparent)
                                .clickable { set { it.copy(textSize = ts) } }.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) { Text(ts.label, fontSize = 14.sp, color = C.Ink, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal) }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Label("Písmo")
            }
            val list: List<HandFont?> = listOf(mine) + Fonts.all
            items(list) { f ->
                if (f == null) {
                    FontRow(
                        title = "Môj rukopis", tagline = "Obkresli písmenká a píš vlastným písmom.",
                        sampleFamily = FontFamily.Serif, scale = 1f, selected = false, action = "Vytvoriť →", onClick = onEditFont,
                    )
                } else {
                    FontRow(
                        title = f.name, tagline = f.tagline, sampleFamily = f.family, scale = f.scale,
                        selected = note.fontId == f.id, action = if (f.id == Fonts.MINE) "Upraviť" else null,
                        onAction = onEditFont,
                        onClick = { set { it.copy(fontId = f.id) }; vm.settings.setDefaultFont(f.id) },
                    )
                }
                HorizontalDivider(color = C.Line.copy(alpha = 0.6f))
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
private fun Label(t: String) = Text(t.uppercase(), fontSize = 12.sp, letterSpacing = 1.2.sp, color = C.Muted, modifier = Modifier.padding(bottom = 8.dp))

@Composable
private fun FontRow(
    title: String,
    tagline: String,
    sampleFamily: FontFamily,
    scale: Float,
    selected: Boolean,
    action: String?,
    onAction: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(SAMPLE, fontFamily = sampleFamily, fontSize = (21 * scale).sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
                Text("  ·  $tagline", fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (action != null) Text(action, fontSize = 13.sp, color = C.Accent, modifier = Modifier.padding(top = 2.dp).clickable(onClick = onAction))
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (selected) C.Accent else Color.Transparent)
                .border(1.5.dp, if (selected) C.Accent else C.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun PaperChip(p: Paper, pageColor: Int, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.size(64.dp, 84.dp).clip(RoundedCornerShape(8.dp))
                .border(if (selected) 2.5.dp else 1.dp, if (selected) C.Accent else C.Line, RoundedCornerShape(8.dp))
        ) {
            Canvas(Modifier.size(64.dp, 84.dp)) {
                val s = size.width / (Page.W * 0.32f)
                scale(s, pivot = Offset.Zero) { drawPaper(p, pageColor) }
            }
        }
        Text(p.label, fontSize = 12.sp, color = if (selected) C.Accent else C.Muted)
    }
}
