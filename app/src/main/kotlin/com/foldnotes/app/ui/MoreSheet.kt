package com.foldnotes.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.data.Playback
import com.foldnotes.app.data.Recording
import com.foldnotes.app.model.AudioClip
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import com.foldnotes.app.model.PaperGroup

/** One action in the "Viac" sheet. */
class Tile(val label: String, val icon: ImageVector, val on: Boolean = false, val danger: Boolean = false, val action: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreSheet(groups: List<Pair<String, List<Tile>>>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = C.Sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            for ((title, tiles) in groups) {
                Text(title.uppercase(), fontSize = 12.sp, letterSpacing = 1.2.sp, color = C.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in tiles) Column(
                        Modifier.width(80.dp).heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).background(if (t.on) C.Accent else C.Card)
                            .border(1.dp, if (t.on) C.Accent else C.Line, RoundedCornerShape(16.dp)).clickable { onDismiss(); t.action() }.padding(horizontal = 4.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        val tint = when { t.on -> Color.White; t.danger -> C.Danger; else -> C.Ink }
                        Icon(t.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                        Text(t.label, fontSize = 11.sp, lineHeight = 13.sp, color = tint, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 5.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** All page templates by category. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateSheet(title: String, selected: Paper?, pageColor: Int, onPick: (Paper) -> Unit, onDismiss: () -> Unit) {
    var group by remember { mutableStateOf<PaperGroup?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = C.Sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink)
            Row(Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Všetky", group == null) { group = null }
                PaperGroup.entries.forEach { g -> Chip(g.label, group == g) { group = g } }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(104.dp), Modifier.fillMaxWidth().heightIn(max = 620.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(Paper.entries.filter { group == null || it.group == group }) { p -> PaperTile(p, pageColor, p == selected) { onPick(p) } }
                item { Spacer(Modifier.height(40.dp)) }
            }
        }
    }
}

/** Whole page in miniature. */
@Composable
fun PaperTile(p: Paper, pageColor: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(Page.W / Page.H).clip(RoundedCornerShape(8.dp))
                .border(if (selected) 3.dp else 1.dp, if (selected) C.Accent else C.Line, RoundedCornerShape(8.dp))
        ) { scale(size.width / Page.W, pivot = Offset.Zero) { drawPaper(p, pageColor) } }
        Text(p.label, fontSize = 12.sp, color = if (selected) C.Accent else C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.Sheet) {
        Text("Nálepky", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink, modifier = Modifier.padding(horizontal = 18.dp))
        LazyVerticalGrid(GridCells.Adaptive(56.dp), Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(12.dp)) {
            items(STICKERS) { e -> Box(Modifier.size(56.dp).clip(CircleShape).clickable { onPick(e) }, contentAlignment = Alignment.Center) { Text(e, fontSize = 32.sp) } }
        }
    }
}

/** Red pill while recording. */
@Composable
fun RecordingBar(r: Recording, modifier: Modifier, onStop: () -> Unit) {
    Row(modifier.shadow(8.dp, CircleShape).clip(CircleShape).background(C.Danger).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Nahrávam  ${formatTime(r.elapsed)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(horizontal = 12.dp).height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0..4) Box(Modifier.width(3.dp).height((4 + 18 * (r.level * listOf(.6f, .9f, 1f, .8f, .5f)[i])).dp).clip(CircleShape).background(Color.White))
        }
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White).clickable(onClick = onStop), contentAlignment = Alignment.Center) { Icon(Icons.Default.Stop, "Zastaviť nahrávanie", tint = C.Danger) }
    }
}

@Composable
fun PlayerBar(p: Playback, clips: List<AudioClip>, modifier: Modifier, onToggle: () -> Unit, onSeek: (Long) -> Unit, onSpeed: () -> Unit, onClip: (AudioClip) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    Column(modifier.padding(horizontal = 12.dp).shadow(8.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(C.Card).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.Accent).clickable(onClick = onToggle), contentAlignment = Alignment.Center) {
                Icon(if (p.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (p.playing) "Pozastaviť" else "Prehrať", tint = Color.White)
            }
            Slider(
                value = (p.position.toFloat() / p.clip.duration.coerceAtLeast(1)).coerceIn(0f, 1f), onValueChange = { onSeek((it * p.clip.duration).toLong()) },
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp), colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent, inactiveTrackColor = C.Line),
            )
            Text("${formatTime(p.position)} / ${formatTime(p.clip.duration)}", fontSize = 12.sp, color = C.Muted)
            Box(Modifier.padding(4.dp).clip(CircleShape).clickable(onClick = onSpeed).padding(8.dp)) { Text("${p.speed.toString().removeSuffix(".0").replace('.', ',')}×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.Ink) }
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Icon(Icons.Default.Close, "Zavrieť prehrávač", tint = C.Muted, modifier = Modifier.size(18.dp)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (clips.size > 1) clips.forEachIndexed { i, c -> Chip("Nahrávka ${i + 1}", c.id == p.clip.id) { onClip(c) } }
            Chip("Vymazať nahrávku", onClick = onDelete)
        }
    }
}
