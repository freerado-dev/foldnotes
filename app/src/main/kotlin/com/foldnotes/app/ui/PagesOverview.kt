package com.foldnotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.model.Note

/** All pages of the open book in order; opened by pinching two fingers together. */
@Composable
fun PagesOverview(vm: NotesViewModel, pages: List<Note>, current: String, onClose: () -> Unit, onPick: (String) -> Unit, onAll: () -> Unit, onNew: () -> Unit) {
    val unlocked by vm.unlocked.collectAsState()
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = pages.indexOfFirst { it.id == current }.coerceAtLeast(0))
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(C.Desk).clickable(enabled = false) {}.windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Strany", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = C.Ink)
            Text("  ${pages.size}", fontSize = 15.sp, color = C.Muted)
            Spacer(Modifier.weight(1f))
            Chip("Priečinky", onClick = onAll)
            Spacer(Modifier.width(8.dp))
            Chip("+ Strana", true, onClick = onNew)
            Icon(Icons.Default.Close, "Zavrieť prehľad", tint = C.Ink, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClose).padding(8.dp))
        }
        if (pages.any { it.marked }) MarkStrip(pages, onPick)
        LazyVerticalGrid(
            GridCells.Adaptive(136.dp), Modifier.fillMaxSize(), state = grid, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(pages, key = { _, n -> n.id }) { i, n ->
                val here = n.id == current
                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPick(n.id) }) {
                    Box(Modifier.border(if (here) 3.dp else 0.dp, if (here) C.Accent else Color.Transparent, RoundedCornerShape(10.dp))) { Thumb(vm, n, n.locked && n.id !in unlocked, false) }
                    Text("${i + 1}.  ${noteTitle(n)}", fontSize = 13.sp, color = if (here) C.Accent else C.Ink, fontWeight = if (here) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp, vertical = 5.dp))
                }
            }
        }
    }
}
