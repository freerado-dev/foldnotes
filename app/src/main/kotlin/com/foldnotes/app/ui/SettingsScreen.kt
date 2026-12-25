package com.foldnotes.app.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.foldnotes.app.data.AppLock
import com.foldnotes.app.data.Pref
import com.foldnotes.app.model.TextSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.sync.SyncStatus
import android.accounts.AccountManager
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.foldnotes.app.data.OpenAction
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.model.Paper

/** Settings groups, each on its own page (next to the menu on the unfolded screen). */
private enum class Group(val title: String, val about: String, val icon: ImageVector) {
    LOOK("Vzhľad", "Téma, farba, dvojstrana, ľavá ruka", Icons.Default.Palette),
    COVER("Obálka a otvorenie", "Meno, farba, kde sa kniha otvorí", Icons.Default.Book),
    NEW("Nové poznámky", "Šablóna, papier, písmo, atrament", Icons.Default.NoteAdd),
    PENS("Perá a guma", "Tvary, vyhladenie, prítlak, guma", Icons.Default.Brush),
    GESTURES("Gestá", "Ťuknutia, štipnutie, listovanie", Icons.Default.TouchApp),
    WRITING("Písanie a rukopis", "Zoznamy, výpočty, jazyk, tvoje písmo", Icons.Default.Keyboard),
    SOUND("Zvuk", "Kvalita nahrávok, prehrávanie s kresbou", Icons.Default.Mic),
    PRIVACY("Súkromie a zámok", "Odtlačok, skrytie, poloha", Icons.Default.Lock),
    SYNC("Google Disk", "Rovnaké poznámky na všetkých zariadeniach", Icons.Default.CloudSync),
    BACKUP("Záloha a kôš", "Uložiť všetko, obnoviť, kôš", Icons.Default.Backup),
    HELP("Pomoc a o aplikácii", "Prehľad gest a funkcií", Icons.Default.Info),
}

@Composable
fun SettingsScreen(vm: NotesViewModel, onBack: () -> Unit, onEditFont: () -> Unit) {
    var group by rememberSaveable { mutableStateOf<Group?>(null) }
    BackHandler { if (group != null) group = null else onBack() }
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Desk).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 680.dp
        val sheet = Modifier.shadow(6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(C.Sheet)
        if (wide) Row(Modifier.widthIn(max = 1040.dp).fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(0.42f).fillMaxHeight().then(sheet).verticalScroll(rememberScrollState()).padding(16.dp)) { Menu(group ?: Group.LOOK, onBack) { group = it } }
            key(group) { Column(Modifier.weight(0.58f).fillMaxHeight().then(sheet).verticalScroll(rememberScrollState()).padding(22.dp)) { Page(vm, group ?: Group.LOOK, onEditFont) } }
        } else key(group) {
            Column(Modifier.fillMaxSize().padding(10.dp).then(sheet).verticalScroll(rememberScrollState()).padding(if (group == null) 16.dp else 22.dp)) {
                val g = group
                if (g == null) Menu(null, onBack) { group = it }
                else {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Späť", tint = C.Ink, modifier = Modifier.clip(CircleShape).clickable { group = null }.padding(6.dp))
                    Page(vm, g, onEditFont)
                }
            }
        }
    }
}

@Composable
private fun Menu(selected: Group?, onBack: () -> Unit, onPick: (Group) -> Unit) {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Späť", tint = C.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp))
        Text(" Nastavenia", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = C.Ink)
    }
    Group.entries.forEach { g ->
        val on = g == selected
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) C.Accent.copy(alpha = 0.13f) else Color.Transparent).clickable { onPick(g) }.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(if (on) C.Accent else C.Soft), contentAlignment = Alignment.Center) { Icon(g.icon, null, tint = if (on) Color.White else C.Ink, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(g.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
                Text(g.about, fontSize = 12.sp, color = C.Muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Muted)
        }
    }
}

@Composable
private fun Switch(label: String, pref: Pref<Boolean>, hint: String? = null) {
    val v by pref.flow.collectAsState()
    Toggle(label, v) { pref.set(it) }
    if (hint != null) Hint(hint)
}

@Composable
private fun <T> Choice(label: String, options: List<Pair<String, T>>, pref: Pref<T>) {
    val v by pref.flow.collectAsState()
    Text(label, fontSize = 15.sp, color = C.Ink, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) { options.forEach { (t, x) -> Chip(t, v == x) { pref.set(x) } } }
}

@Composable
private fun Page(vm: NotesViewModel, g: Group, onEditFont: () -> Unit) {
    val s = vm.settings
    val ctx = LocalContext.current
    Text(g.title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = C.Ink)
    when (g) {
        Group.LOOK -> {
            Section("Farby")
            Choice("Téma", listOf("Podľa telefónu" to 0, "Svetlá" to 1, "Tmavá" to 2), s.theme)
            Text("Hlavná farba", fontSize = 15.sp, color = C.Ink)
            val accent by s.accent.flow.collectAsState(); ColorRow(ACCENTS, accent) { s.accent.set(it) }
            Section("Strana")
            Switch("Dvojstrana na rozloženom displeji", s.twoPages)
            Switch("Animácia otáčania strany", s.pageTurn)
            Switch("Dátum hore na strane", s.showDate)
            Switch("Záložky na strane", s.showMarks, "Stužka v rohu a farebné prúžky na okraji. Bez nich ostanú záložky v prehľade strán.")
            Switch("Číslo strany", s.showNumbers)
            Section("Ovládanie")
            Switch("Bočná lišta vľavo", s.leftHanded, "Pre ľavákov, alebo keď ti lišta vpravo prekáža.")
            Switch("Nezhasínať displej", s.keepAwake)
        }
        Group.COVER -> {
            val open by s.openAction.collectAsState(); val owner by s.owner.collectAsState(); val cover by s.coverColor.collectAsState(); val band by s.bandColor.collectAsState(); val show by s.showCover.collectAsState()
            val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) s.setOpenAction(OpenAction.NEAREST) }
            Section("Pri otvorení knihy…")
            OpenAction.entries.forEach { a ->
                Radio(a.label, open == a) { if (a == OpenAction.NEAREST && !vm.hasLocationPermission()) perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else s.setOpenAction(a) }
            }
            Toggle("Zobraziť obálku pri spustení", show) { s.setShowCover(it) }
            Section("Obálka")
            Text("Meno na štítku", fontSize = 13.sp, color = C.Muted)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(10.dp)).padding(12.dp)) {
                if (owner.isEmpty()) Text("Tvoje meno", color = C.Muted, fontFamily = Fonts.all[0].family, fontSize = 18.sp)
                BasicTextField(owner, { s.setOwner(it.take(40)) }, singleLine = true, textStyle = TextStyle(fontFamily = Fonts.all[0].family, fontSize = 18.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            Text("Farba obálky", fontSize = 13.sp, color = C.Muted); ColorRow(COVER_COLORS.map { it.second }, cover) { s.setCoverColor(it) }
            Text("Gumička", fontSize = 13.sp, color = C.Muted); ColorRow(BAND_COLORS, band) { s.setBandColor(it) }
        }
        Group.NEW -> {
            val paper by s.defaultPaper.collectAsState(); val pageColor by s.defaultPageColor.collectAsState(); val font by s.defaultFont.collectAsState(); val mine by vm.myFont.font.collectAsState(); val ink by s.newInk.flow.collectAsState()
            var all by remember { mutableStateOf(false) }
            Section("Strana")
            Row(verticalAlignment = Alignment.CenterVertically) {
                PaperTile(paper, pageColor, true, Modifier.width(96.dp)) { all = true }
                Column(Modifier.padding(start = 16.dp)) { Text("Bežná šablóna", fontSize = 15.sp, color = C.Ink); Spacer(Modifier.height(8.dp)); Chip("Vybrať zo všetkých ${Paper.entries.size}") { all = true } }
            }
            Switch("Vždy sa opýtať na šablónu", s.askTemplate)
            Text("Farba strany", fontSize = 15.sp, color = C.Ink); ColorRow(PAGE_COLORS.map { it.second }, pageColor) { s.setDefaultPageColor(it) }
            Section("Písmo")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOfNotNull(mine) + Fonts.all).forEach { f ->
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (font == f.id) C.Accent else C.Soft).clickable { s.setDefaultFont(f.id) }.padding(horizontal = 14.dp, vertical = 10.dp)) { Text(f.name, fontFamily = f.family, fontSize = (17 * f.scale).sp, color = if (font == f.id) Color.White else C.Ink) }
                }
            }
            Choice("Veľkosť", TextSize.entries.map { it.label to it.name }, s.newTextSize)
            Text("Atrament", fontSize = 15.sp, color = C.Ink); ColorRow(listOf(0xFF1F2A44.toInt()) + INKS.map { it.color }, ink) { s.newInk.set(it) }
            if (all) TemplateSheet("Bežná šablóna", paper, pageColor, onPick = { all = false; s.setDefaultPaper(it) }, onDismiss = { all = false })
        }
        Group.PENS -> {
            val finger by s.fingerWithStylus.collectAsState()
            Section("Kreslenie")
            Switch("Podrž a vyrovnaj tvar", s.shapeHold, "Nakresli čiaru, kruh, trojuholník alebo obdĺžnik a na konci chvíľu drž. Tvar sa sám vyrovná.")
            Switch("Schovať perá pri kreslení", s.autoTray, "Ponuka zmizne, keď začneš kresliť. Vrátiš ju ťuknutím na štetec.")
            Choice("Ako dlho držať", listOf("Krátko" to 350, "Stredne" to 550, "Dlho" to 850), s.holdMs)
            Choice("Vyhladenie ťahu", listOf("Vypnuté" to 0, "Mierne" to 1, "Silné" to 2), s.smoothing)
            Switch("Hrúbka podľa rýchlosti", s.pressure, "Rýchly ťah je tenší, pomalý hrubší, ako pri skutočnom pere.")
            Section("Mazanie")
            Choice("Guma maže", listOf("Celý ťah" to 0, "Presne" to 1, "Len zvýrazňovač" to 2), s.eraserMode)
            Switch("Po zmazaní vrátiť pero", s.eraserReturns)
            Switch("Prečiarkaním zmazať", s.scribbleErase, "Husto prečiarkaj slovo perom, linkerom alebo fixkou a zmizne.")
            Section("Stylus")
            Toggle("Kresliť prstom aj po použití stylusu", finger) { s.setFingerWithStylus(it) }
            Hint("Keď apka rozpozná aktívny stylus, prsty prestanú kresliť, aby dlaň nerobila čiary.")
        }
        Group.GESTURES -> {
            Section("Dva prsty")
            Switch("Potiahnutie dvoma prstami: doľava Späť, doprava Dopredu", s.swipeUndo)
            Switch("Ťuknutie dvoma prstami = Späť, troma = Dopredu", s.tapUndo)
            Switch("Roztiahnutie = celá obrazovka a zoom", s.pinchFull)
            Switch("Stiahnutie = prehľad všetkých strán", s.pinchMenu)
            Section("Jeden prst")
            Switch("Listovať potiahnutím do strany", s.swipePages, "Pri písaní kdekoľvek na strane. Pri kreslení začni od okraja displeja, inak by sa kreslila čiara.")
        }
        Group.WRITING -> {
            val glyphs by vm.myFont.glyphs.collectAsState(); val done = glyphs.keys.count { it.length == 1 && it[0].isLetterOrDigit() }
            Section("Klávesnica")
            Switch("Inteligentné zoznamy", s.smartLists, "„- “ spraví odrážku, „[] “ políčko na odškrtnutie. Enter pokračuje v zozname.")
            Switch("Počítanie po znaku =", s.smartSums, "Napíš 12,5*3= a výsledok sa doplní. Funguje aj pri písaní rukou.")
            Switch("Štýly textu", s.textStyles, "**tučné**, __podčiarknuté__, ~~prečiarknuté~~, ==zvýraznené==")
            Section("Písanie rukou")
            Choice("Jazyk", listOf("Slovenčina" to "sk", "Čeština" to "cs", "Angličtina" to "en-US", "Nemčina" to "de", "Maďarčina" to "hu", "Poľština" to "pl"), s.hwLang)
            Choice("Previesť na text", listOf("Rýchlo" to 700, "Stredne" to 1200, "Pomaly" to 2000), s.hwDelay)
            Switch("Hľadať aj v kresbe", s.searchInk, "Rukou písané slová sa na pozadí prečítajú v telefóne. Začne fungovať, keď raz použiješ písanie rukou a stiahne sa jazyk.")
            Section("Môj rukopis")
            Text(if (done == 0) "Obkresli abecedu a píš na klávesnici vlastným písmom." else "Obkreslených znakov: $done", fontSize = 14.sp, color = C.Ink)
            Spacer(Modifier.height(8.dp)); Chip(if (done == 0) "Vytvoriť písmo" else "Upraviť písmo", true, onClick = onEditFont)
        }
        Group.SOUND -> {
            Section("Nahrávanie")
            Switch("Vysoká kvalita", s.audioHigh, "Zaberie približne dvakrát viac miesta.")
            Hint("Nahráva sa, kým je apka otvorená. Displej pri tom sám nezhasne. Keď ho vypneš alebo odídeš z apky, nahrávka sa uloží.")
            Section("Prehrávanie")
            Switch("Kresba sa objavuje podľa zvuku", s.replayInk, "Ťuknutím na čiaru preskočíš na chvíľu, keď si ju kreslil.")
        }
        Group.PRIVACY -> {
            val lock by s.appLock.flow.collectAsState()
            Section("Zámok")
            Toggle("Zamknúť celú apku", lock) { on ->
                val a = ctx as? Activity
                if (a != null && !AppLock.available(a)) vm.message.value = "Najprv si v telefóne nastav PIN alebo odtlačok."
                else if (a != null) AppLock.ask(a, if (on) "Zapnúť zámok" else "Vypnúť zámok") { s.appLock.set(on) }
            }
            Hint("Odomkneš ju odtlačkom, tvárou alebo PIN-om telefónu. Zamkne sa po minúte mimo apky. Jednu poznámku zamkneš cez + → Zamknúť.")
            Hint("Zámok poznámky skryje, ale nešifruje. V zálohe a v PDF sú čitateľné.")
            Switch("Skryť obsah v prehľade aplikácií", s.hideRecents, "Vypne aj snímky obrazovky.")
            Section("Poloha")
            Switch("Pamätať si miesto poznámky", s.saveLocation, "Len ak si povolil polohu. S poznámkou sa uloží aj na tvoj Google Disk, ak ho máš pripojený.")
        }
        Group.SYNC -> SyncPage(vm)
        Group.BACKUP -> {
            val last by s.lastBackup.flow.collectAsState()
            val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u -> if (u != null) vm.backupTo(u) }
            val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.restoreFrom(u) }
            Section("Záloha")
            Text(if (last == 0L) "Zatiaľ si nezálohoval." else "Posledná záloha: ${formatDate(last)}", fontSize = 15.sp, color = C.Ink)
            Hint("Jeden súbor ZIP so všetkými poznámkami, obrázkami, zvukom a tvojím písmom. Môžeš ho uložiť aj na Google Disk.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Zálohovať", true) { save.launch("FoldNotes-${java.time.LocalDate.now()}.zip") }
                Chip("Obnoviť zo zálohy") { load.launch(arrayOf("application/zip", "application/octet-stream")) }
            }
            Hint("Obnovenie nič nevymaže. Pridá chýbajúce poznámky a novšie verzie.")
            Section("Kôš")
            Choice("Vysypať automaticky", listOf("Po 7 dňoch" to 7, "Po 30 dňoch" to 30, "Po 90 dňoch" to 90, "Nikdy" to 0), s.trashDays)
        }
        Group.HELP -> {
            Section("Gestá na strane")
            listOf(
                "Roztiahni dva prsty" to "celá obrazovka, znova zoom", "Stiahni dva prsty k sebe" to "prehľad všetkých strán", "Dva prsty hore a dole" to "posun dlhej strany",
                "Dva prsty sprava doľava" to "krok späť", "Dva prsty zľava doprava" to "krok dopredu", "Slučka na bočnej lište" to "zakrúžkuj viac vecí a presuň ich naraz",
                "Ťukni dvoma prstami" to "krok späť", "Ťukni troma prstami" to "krok dopredu", "Potiahni prstom do strany" to "prevráti list (pri kreslení začni od okraja)", "Potiahni za pravý dolný roh" to "otočenie strany rukou",
                "Ťukni na stužku v rohu strany" to "pridá alebo zruší záložku, podržaním ju pomenuješ", "Ťukni na farebný prúžok na okraji" to "skočí na záložku, podržaním ukáže názvy všetkých",
                "Ťukni znova na štetec" to "schová alebo ukáže ponuku pier", "Podrž prst na kresbe alebo obrázku" to "chytíš ho a presunieš", "Podrž pero na konci ťahu" to "vyrovnaný tvar", "Prečiarkaj slovo" to "zmazanie", "Ťukni na pásku" to "odkryje, čo je pod ňou", "Podrž obľúbené pero" to "odstráni ho z lišty",
                "Podrž poznámku v zozname" to "ponuka a výber viacerých", "Podrž ikonu apky" to "nová poznámka alebo nahrávka",
            ).forEach { (x, y) -> Row(Modifier.padding(vertical = 5.dp)) { Text(x, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Ink, modifier = Modifier.weight(1f)); Text(y, fontSize = 14.sp, color = C.Muted, modifier = Modifier.weight(1f)) } }
            Section("O aplikácii")
            val v = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
            Hint("FoldNotes $v · zápisník pre Galaxy Z Fold 8. Poznámky sú uložené v telefóne a na tvojom Google Disku, ak si ho pripojil. Písma: Google Fonts (SIL Open Font License).")
        }
    }
    Spacer(Modifier.height(30.dp))
}

@Composable
private fun SyncPage(vm: NotesViewModel) {
    val status by vm.drive.status.collectAsState()
    val account by vm.settings.driveAccount.flow.collectAsState()
    val last by vm.settings.lastSync.flow.collectAsState()
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r -> vm.drive.consentResult(email, r.data) }
    fun connect(e: String) { email = e; scope.launch { vm.drive.connect(e)?.let { consent.launch(IntentSenderRequest.Builder(it.intentSender).build()) } } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> r.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.let { connect(it) } }

    Section("Synchronizácia")
    val s = status
    if (account.isEmpty()) {
        Text("Poznámky sa budú ukladať do priečinka FoldNotes na tvojom Google Disku. Na každom zariadení pripoj ten istý účet.", fontSize = 15.sp, color = C.Ink)
        Spacer(Modifier.height(12.dp))
        Chip("Pripojiť Google Disk", true) { pick.launch(AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)) }
        if (s is SyncStatus.Failed) Text(s.why, fontSize = 14.sp, color = C.Danger, modifier = Modifier.padding(top = 10.dp))
    } else {
        Text(account, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink)
        Text(
            when (s) {
                SyncStatus.Working -> "Synchronizujem…"
                SyncStatus.Login -> "Google chce, aby si prístup znova povolil."
                is SyncStatus.Failed -> s.why
                else -> if (last == 0L) "Pripojené" else "Naposledy: ${formatDate(last)} ${java.time.Instant.ofEpochMilli(last).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("H:mm"))}"
            },
            fontSize = 14.sp, color = if (s is SyncStatus.Failed || s == SyncStatus.Login) C.Danger else C.Muted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s == SyncStatus.Login) Chip("Povoliť prístup", true) { connect(account) } else Chip("Synchronizovať teraz", true) { vm.drive.now() }
            Chip("Odpojiť") { vm.drive.disconnect() }
        }
        Hint("Odpojenie nič nevymaže, poznámky ostanú tu aj na Disku.")
    }
    Section("Ako to funguje")
    Hint("Zmeny sa odošlú pár sekúnd po tom, čo prestaneš písať. Kým je apka otvorená, raz za minútu si stiahne novinky z iných zariadení.")
    Hint("Ak zmeníš tú istú poznámku na dvoch zariadeniach naraz, ostanú obe verzie.")
    Hint("Prenášajú sa poznámky, obrázky, nahrávky, kôš a tvoje písmo. Nastavenia apky má každé zariadenie svoje.")
    Hint("Apka na Disku vidí len súbory, ktoré sama vytvorila. Súbory v priečinku neupravuj ručne. Zamknuté poznámky tam nie sú šifrované.")
}

@Composable
private fun Section(t: String) {
    Spacer(Modifier.height(24.dp))
    Text(t, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, color = C.Ink)
    HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 8.dp), thickness = 2.dp, color = C.Ink)
}

@Composable
private fun Hint(t: String) = Text(t, fontSize = 12.sp, color = C.Muted, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 6.dp))

@Composable
private fun Radio(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (selected) C.Accent else Color.Transparent).border(1.5.dp, if (selected) C.Accent else C.Muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 16.sp, color = C.Ink, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, color = C.Ink, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent, uncheckedTrackColor = C.Soft, uncheckedThumbColor = C.Muted))
    }
}

@Composable
private fun ColorRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { c ->
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                    .border(if (c == selected) 3.dp else 1.dp, if (c == selected) C.Accent else C.Line, CircleShape)
                    .clickable { onPick(c) }
            )
        }
    }
}
