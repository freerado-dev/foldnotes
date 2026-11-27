package com.foldnotes.app.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.font.Fonts

private enum class Sort(val label: String) { NEWEST("Najnovšie prvé"), OLDEST("Najstaršie prvé"), NEAREST("Najbližšie prvé") }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllNotesScreen(vm: NotesViewModel, onOpen: (String) -> Unit, onNew: () -> Unit, onSettings: () -> Unit, onClose: () -> Unit) {
    val notes by vm.notes.collectAsState()
    val mine by vm.myFont.font.collectAsState()
    var sort by remember { mutableStateOf(Sort.NEWEST) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onClose)

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) sort = Sort.NEAREST }
    val here = remember(sort) { if (sort == Sort.NEAREST) vm.lastLocation() else null }

    val shown = notes.filter {
        query.isBlank() || it.texts.any { t -> t.text.contains(query, ignoreCase = true) }
    }.let { l ->
        when (sort) {
            Sort.NEWEST -> l.sortedByDescending { it.updated }
            Sort.OLDEST -> l.sortedBy { it.created }
            Sort.NEAREST -> l.sortedBy { vm.distanceTo(it, here) ?: Float.MAX_VALUE }
        }
    }

    Box(Modifier.fillMaxSize().background(C.Desk).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxSize().padding(10.dp)
                .shadow(6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFBF8F1))
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp)) {
                Text("Všetky poznámky", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = C.Ink)
                Row(
                    Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).clickable {
                        val next = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
                        if (next == Sort.NEAREST && !vm.hasLocationPermission()) perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        else sort = next
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (sort == Sort.NEAREST) Icons.Default.NearMe else Icons.Default.Schedule, null, tint = C.Muted, modifier = Modifier.size(14.dp))
                    Text(" ${sort.label}  ·  ${notes.size} ${plural(notes.size)}", fontSize = 13.sp, color = C.Muted)
                }
                if (searching) {
                    Row(
                        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFEFEBE3)).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = C.Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Hľadať v poznámkach", color = C.Muted, fontSize = 15.sp)
                            BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
                        }
                        Icon(Icons.Default.Close, "Zrušiť", tint = C.Muted, modifier = Modifier.size(18.dp).clickable { query = ""; searching = false })
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(shown, key = { it.id }) { n ->
                    val f = Fonts.get(n.fontId, mine)
                    Box {
                        Column(
                            Modifier.fillMaxWidth()
                                .combinedClickable(onClick = { onOpen(n.id) }, onLongClick = { menuFor = n.id })
                                .padding(horizontal = 22.dp, vertical = 10.dp)
                        ) {
                            Text(
                                n.title.ifBlank { if (n.strokes.isNotEmpty()) "Kresba" else "Prázdna strana" },
                                fontFamily = f.family, fontSize = (24 * f.scale).sp, color = Color(n.inkColor),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            val dist = if (sort == Sort.NEAREST) vm.distanceTo(n, here)?.let { " · ${formatDistance(it)}" } ?: "" else ""
                            Text(
                                formatDate(n.updated) + dist + if (n.preview.isNotBlank()) "  —  ${n.preview}" else "",
                                fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DropdownMenu(expanded = menuFor == n.id, onDismissRequest = { menuFor = null }) {
                            DropdownMenuItem(text = { Text("Duplikovať") }, onClick = { menuFor = null; vm.duplicate(n.id) })
                            DropdownMenuItem(text = { Text("Vymazať", color = Color(0xFFC0392B)) }, onClick = { menuFor = null; vm.delete(n.id) })
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 22.dp), color = Color(0xFF9DB4D6).copy(alpha = 0.45f))
                }
                if (shown.isEmpty()) item {
                    Text(if (query.isBlank()) "Zatiaľ tu nič nie je." else "Nič sa nenašlo.", color = C.Muted, modifier = Modifier.padding(22.dp), fontFamily = FontFamily.Serif)
                }
            }
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                BarButton(Icons.Default.Settings, "Nastavenia", onSettings)
                Spacer(Modifier.width(8.dp))
                BarButton(Icons.Default.Search, "Hľadať") { searching = !searching }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(CircleShape).background(C.Accent).clickable(onClick = onNew).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(" Nová poznámka", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.White).border(1.dp, C.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = C.Ink) }
}

private fun plural(n: Int) = when { n == 1 -> "poznámka"; n in 2..4 -> "poznámky"; else -> "poznámok" }

private fun formatDistance(m: Float) = if (m < 1000) "${m.toInt()} m" else String.format(java.util.Locale.forLanguageTag("sk"), "%.1f km", m / 1000)
