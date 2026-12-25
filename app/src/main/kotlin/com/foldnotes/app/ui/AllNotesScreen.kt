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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.foldnotes.app.model.Note
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import com.foldnotes.app.sync.SyncStatus
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import com.foldnotes.app.font.Fonts

private enum class Sort(val label: String) { NEWEST("Najnovšie prvé"), OLDEST("Najstaršie prvé"), NEAREST("Najbližšie prvé"), NAME("Podľa názvu") }

/** What the list shows. */
private sealed interface Shelf {
    data object All : Shelf
    data object Starred : Shelf
    data object Marks : Shelf
    data object Reminders : Shelf
    data object Trash : Shelf
    data class Folder(val name: String) : Shelf
    data class Tag(val name: String) : Shelf
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllNotesScreen(vm: NotesViewModel, onOpen: (String, String?) -> Unit, onNew: (Paper?, String?) -> Unit, onSettings: () -> Unit, onClose: () -> Unit) {
    val all by vm.all.collectAsState()
    val mine by vm.myFont.font.collectAsState()
    val unlocked by vm.unlocked.collectAsState()
    val grid by vm.settings.grid.flow.collectAsState()
    val sortIx by vm.settings.sort.flow.collectAsState()
    vm.settings.folders.flow.collectAsState().value
    val sort = Sort.entries.getOrElse(sortIx) { Sort.NEWEST }
    var shelf by remember { mutableStateOf<Shelf>(vm.bookFolder?.let { Shelf.Folder(it) } ?: Shelf.All) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var templates by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    BackHandler { when { picked.isNotEmpty() -> picked = emptySet(); searching -> { searching = false; query = "" }; shelf != Shelf.All -> shelf = Shelf.All; else -> onClose() } }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.settings.sort.set(Sort.NEAREST.ordinal) }
    val here = remember(sort) { if (sort == Sort.NEAREST) vm.lastLocation() else null }
    val folder = (shelf as? Shelf.Folder)?.name
    val now = System.currentTimeMillis()

    val shown = all.filter { n ->
        when (val f = shelf) {
            Shelf.All -> n.trashed == 0L
            Shelf.Starred -> n.trashed == 0L && n.starred
            Shelf.Marks -> n.trashed == 0L && n.marked
            Shelf.Reminders -> n.trashed == 0L && n.reminder > now
            Shelf.Trash -> n.trashed != 0L
            is Shelf.Folder -> n.trashed == 0L && n.folder == f.name
            is Shelf.Tag -> n.trashed == 0L && f.name in n.tags
        } && (if (n.locked && n.id !in unlocked) query.isBlank() || n.name.contains(query, true) else n.matches(query))
    }.let { l ->
        when (sort) {
            Sort.NEWEST -> l.sortedByDescending { it.updated }
            Sort.OLDEST -> l.sortedBy { it.created }
            Sort.NEAREST -> l.sortedBy { vm.distanceTo(it, here) ?: Float.MAX_VALUE }
            Sort.NAME -> l.sortedBy { it.title.lowercase() }
        }
    }.sortedByDescending { it.starred }

    fun open(n: Note) {
        when {
            picked.isNotEmpty() -> picked = if (n.id in picked) picked - n.id else picked + n.id
            n.trashed != 0L -> menuFor = n.id
            else -> onOpen(n.id, folder)
        }
    }

    Box(Modifier.fillMaxSize().background(C.Desk).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(10.dp)
                .shadow(6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(C.Sheet)
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp)) {
                Text(
                    when (val f = shelf) { Shelf.All -> "Všetky poznámky"; Shelf.Starred -> "Obľúbené"; Shelf.Marks -> "Záložky"; Shelf.Reminders -> "Pripomienky"; Shelf.Trash -> "Kôš"; is Shelf.Folder -> f.name; is Shelf.Tag -> "#${f.name}" },
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            val next = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
                            if (next == Sort.NEAREST && !vm.hasLocationPermission()) { perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION); vm.settings.sort.set(Sort.NAME.ordinal) }
                            else vm.settings.sort.set(next.ordinal)
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (sort == Sort.NEAREST) Icons.Default.NearMe else Icons.Default.Schedule, null, tint = C.Muted, modifier = Modifier.size(14.dp))
                        Text(" ${sort.label}  ·  ${shown.size} ${plural(shown.size)}", fontSize = 13.sp, color = C.Muted)
                    }
                    Spacer(Modifier.weight(1f))
                    val sync by vm.drive.status.collectAsState()
                    if (sync != SyncStatus.Off && vm.drive.on) {
                        val bad = sync is SyncStatus.Failed || sync == SyncStatus.Login
                        Icon(
                            when { sync == SyncStatus.Working -> Icons.Default.CloudSync; bad -> Icons.Default.CloudOff; else -> Icons.Default.CloudDone }, "Synchronizovať",
                            tint = if (bad) C.Danger else C.Muted,
                            modifier = Modifier.clip(CircleShape).clickable {
                                when (val s = sync) { is SyncStatus.Failed -> vm.message.value = s.why; SyncStatus.Login -> vm.message.value = "Povoľ prístup v Nastavenia → Google Disk."; else -> Unit }
                                vm.drive.now()
                            }.padding(7.dp).size(20.dp),
                        )
                    }
                    if (folder != null) Text("Upraviť", fontSize = 13.sp, color = C.Accent, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ask = "rename" }.padding(6.dp))
                    if (folder != null && shown.isNotEmpty()) Text("Celé PDF", fontSize = 13.sp, color = C.Accent, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ask = "folderPdf" }.padding(6.dp))
                    if (shelf == Shelf.Trash && shown.isNotEmpty()) Text("Vysypať kôš", fontSize = 13.sp, color = C.Danger, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ask = "empty" }.padding(6.dp))
                }
                if (searching) {
                    Row(
                        Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Soft).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = C.Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Hľadať v texte, kresbe, štítkoch", color = C.Muted, fontSize = 15.sp)
                            BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
                        }
                        Icon(Icons.Default.Close, "Zrušiť", tint = C.Muted, modifier = Modifier.size(18.dp).clickable { query = ""; searching = false })
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Chip("Všetky", shelf == Shelf.All) { shelf = Shelf.All }
                if (all.any { it.starred && it.trashed == 0L }) Chip("★ Obľúbené", shelf == Shelf.Starred) { shelf = Shelf.Starred }
                if (all.any { it.marked && it.trashed == 0L }) Chip("Záložky", shelf == Shelf.Marks) { shelf = Shelf.Marks }
                vm.folderNames().forEach { f -> Chip(f, folder == f) { shelf = Shelf.Folder(f) } }
                Chip("+ Priečinok") { ask = "new" }
                vm.tagNames().forEach { t -> Chip("#$t", (shelf as? Shelf.Tag)?.name == t) { shelf = Shelf.Tag(t) } }
                if (all.any { it.reminder > now && it.trashed == 0L }) Chip("Pripomienky", shelf == Shelf.Reminders) { shelf = Shelf.Reminders }
                if (all.any { it.trashed != 0L }) Chip("Kôš", shelf == Shelf.Trash) { shelf = Shelf.Trash }
            }

            @Composable fun Menu(n: Note) = DropdownMenu(expanded = menuFor == n.id, onDismissRequest = { menuFor = null }, containerColor = C.Card) {
                @Composable fun Entry(t: String, danger: Boolean = false, act: () -> Unit) = DropdownMenuItem(text = { Text(t, color = if (danger) C.Danger else C.Ink) }, onClick = { menuFor = null; act() })
                if (n.trashed != 0L) {
                    Entry("Obnoviť") { vm.restore(n.id) }
                    Entry("Vymazať natrvalo", true) { ask = "purge:${n.id}" }
                } else {
                    Entry("Vybrať viac") { picked = setOf(n.id) }
                    Entry(if (n.starred) "Zrušiť obľúbené" else "Obľúbená") { vm.meta(n.id) { it.copy(starred = !it.starred) } }
                    Entry("Presunúť do priečinka") { ask = "move:${n.id}" }
                    Entry("Duplikovať") { vm.duplicate(n.id) }
                    if (!n.locked || n.id in unlocked) Entry("Poslať PDF") { vm.sharePdf(ctx, listOf(n), n.title) }
                    Entry("Do koša", true) { vm.delete(n.id) }
                }
            }

            val empty = @Composable { Text(when { query.isNotBlank() -> "Nič sa nenašlo."; shelf == Shelf.All -> "Zatiaľ tu nič nie je."; else -> "Tu zatiaľ nič nie je." }, color = C.Muted, modifier = Modifier.padding(22.dp), fontFamily = FontFamily.Serif) }
            if (grid) LazyVerticalGrid(
                GridCells.Adaptive(150.dp), Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.id }) { n ->
                    Box {
                        Column(Modifier.clip(RoundedCornerShape(10.dp)).combinedClickable(onClick = { open(n) }, onLongClick = { menuFor = n.id })) {
                            Thumb(vm, n, n.locked && n.id !in unlocked, n.id in picked)
                            Text(noteTitle(n), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text(marks(n) + formatDate(n.updated), fontSize = 11.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Menu(n)
                    }
                }
                if (shown.isEmpty()) item { empty() }
            } else LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(shown, key = { it.id }) { n ->
                    val f = Fonts.get(n.fontId, mine)
                    val hidden = n.locked && n.id !in unlocked
                    Box {
                        Column(
                            Modifier.fillMaxWidth().background(if (n.id in picked) C.Accent.copy(alpha = 0.14f) else Color.Transparent)
                                .combinedClickable(onClick = { open(n) }, onLongClick = { menuFor = n.id })
                                .padding(horizontal = 22.dp, vertical = 10.dp)
                        ) {
                            Text(
                                noteTitle(n), fontFamily = f.family, fontSize = (24 * f.scale).sp, color = Color(inkOn(if (C.dark) 0xFF1F2126.toInt() else -1, n.inkColor)),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            val dist = if (sort == Sort.NEAREST) vm.distanceTo(n, here)?.let { " · ${formatDistance(it)}" } ?: "" else ""
                            Text(
                                marks(n) + formatDate(n.updated) + dist + (if (n.folder.isNotEmpty() && folder == null) " · ${n.folder}" else "") + if (!hidden && n.preview.isNotBlank()) "  –  ${n.preview}" else "",
                                fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Menu(n)
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 22.dp), color = C.Line.copy(alpha = 0.7f))
                }
                if (shown.isEmpty()) item { empty() }
            }

            if (picked.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vybrané: ${picked.size}", fontSize = 14.sp, color = C.Ink, fontWeight = FontWeight.SemiBold)
                Chip("Všetky") { picked = shown.map { it.id }.toSet() }
                Chip("Presunúť") { ask = "move:" + picked.joinToString(",") }
                Chip("Jedno PDF") { val l = all.filter { it.id in picked && (!it.locked || it.id in unlocked) }.sortedBy { it.created }; vm.sharePdf(ctx, l, l.firstOrNull()?.title ?: "Poznámky"); picked = emptySet() }
                Chip("Do koša") { picked.forEach { vm.delete(it) }; picked = emptySet() }
                Chip("Zrušiť") { picked = emptySet() }
            } else Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                BarButton(Icons.Default.Settings, "Nastavenia", onSettings)
                Spacer(Modifier.width(8.dp))
                BarButton(Icons.Default.Search, "Hľadať") { searching = !searching; if (!searching) query = "" }
                Spacer(Modifier.width(8.dp))
                BarButton(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView, if (grid) "Zoznam" else "Náhľady") { vm.settings.grid.set(!grid) }
                Spacer(Modifier.weight(1f))
                BarButton(Icons.Default.Dashboard, "Nová zo šablóny") { templates = true }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.clip(CircleShape).background(C.Accent).clickable { if (vm.settings.askTemplate.value) templates = true else onNew(null, folder) }.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(" Nová", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (templates) TemplateSheet("Nová strana", null, vm.settings.defaultPageColor.value, onPick = { templates = false; onNew(it, folder) }, onDismiss = { templates = false })
    val q = ask
    when {
        q == null -> Unit
        q == "new" -> InputDialog("Nový priečinok", "", "Napríklad Práca", "Vytvoriť", { ask = null }) { ask = null; if (it.isNotBlank()) { vm.addFolder(it); shelf = Shelf.Folder(it) } }
        q == "rename" && folder != null -> InputDialog("Premenovať priečinok", folder, "Prázdny názov priečinok zruší, poznámky ostanú", onDismiss = { ask = null }) { ask = null; vm.renameFolder(folder, it); shelf = if (it.isBlank()) Shelf.All else Shelf.Folder(it) }
        q == "folderPdf" && folder != null -> LaunchedEffect(q) { ask = null; vm.sharePdf(ctx, shown.filter { !it.locked || it.id in unlocked }.sortedBy { it.created }, folder) }
        q == "empty" -> ConfirmDialog("Vysypať kôš?", "Poznámky v koši sa vymažú natrvalo.", "Vysypať", { ask = null }) { ask = null; vm.emptyTrash(); shelf = Shelf.All }
        q.startsWith("purge:") -> ConfirmDialog("Vymazať natrvalo?", "Poznámka sa už nebude dať obnoviť.", "Vymazať", { ask = null }) { ask = null; vm.purge(q.removePrefix("purge:")) }
        q.startsWith("move:") -> {
            val ids = q.removePrefix("move:").split(',')
            FolderDialog(vm.folderNames(), if (ids.size == 1) vm.note(ids[0])?.folder ?: "" else "", { ask = null }) { f -> ask = null; vm.addFolder(f); ids.forEach { id -> vm.meta(id) { it.copy(folder = f) } }; picked = emptySet() }
        }
        else -> ask = null
    }
}

fun noteTitle(n: Note) = when {
    n.locked && n.name.isBlank() -> "Zamknutá poznámka"
    n.title.isNotBlank() -> n.title
    n.strokes.isNotEmpty() -> n.inkText.lineSequence().firstOrNull { it.isNotBlank() } ?: "Kresba"
    n.items.isNotEmpty() || n.background.isNotEmpty() -> "Obrázok"
    n.audio.isNotEmpty() -> "Nahrávka"
    else -> "Prázdna strana"
}

private fun marks(n: Note) = buildString {
    if (n.starred) append("★ "); if (n.locked) append("🔒 "); if (n.audio.isNotEmpty()) append("🎙 "); if (n.reminder > System.currentTimeMillis()) append("⏰ ")
}

/** Miniature of the page, drawn once in the background and kept until the note changes. */
@Composable
fun Thumb(vm: NotesViewModel, n: Note, hidden: Boolean, picked: Boolean) {
    val mine by vm.myFont.font.collectAsState()
    var img by remember(n.id) { mutableStateOf<ImageBitmap?>(null) }
    if (!hidden) LaunchedEffect(n, mine) {
        img = withContext(Dispatchers.Default) { runCatching { vm.exporter.bitmap(n.copy(strokes = n.strokes.filter { it.minY < Page.H }), Fonts.get(n.fontId, mine), 360).asImageBitmap() }.getOrNull() }
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.78f).clip(RoundedCornerShape(10.dp)).background(if (hidden) C.Soft else Color(n.pageColor))
            .border(if (picked) 3.dp else 1.dp, if (picked) C.Accent else C.Line, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (hidden) Icon(Icons.Default.Lock, null, tint = C.Muted, modifier = Modifier.size(34.dp))
        else img?.let { Image(it, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.FillWidth) }
        if (n.marked) Ribbon(n, null, Modifier.align(Alignment.TopStart).offset(x = (-7).dp))
        if (picked) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(C.Accent), contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = C.Ink) }
}

private fun plural(n: Int) = when { n == 1 -> "poznámka"; n in 2..4 -> "poznámky"; else -> "poznámok" }

private fun formatDistance(m: Float) = if (m < 1000) "${m.toInt()} m" else String.format(java.util.Locale.forLanguageTag("sk"), "%.1f km", m / 1000)
