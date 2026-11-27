package com.foldnotes.app.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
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
import com.foldnotes.app.data.OpenAction
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.model.Paper

@Composable
fun SettingsScreen(vm: NotesViewModel, onBack: () -> Unit, onEditFont: () -> Unit) {
    val s = vm.settings
    val open by s.openAction.collectAsState()
    val owner by s.owner.collectAsState()
    val cover by s.coverColor.collectAsState()
    val band by s.bandColor.collectAsState()
    val paper by s.defaultPaper.collectAsState()
    val pageColor by s.defaultPageColor.collectAsState()
    val showCover by s.showCover.collectAsState()
    val finger by s.fingerWithStylus.collectAsState()
    val glyphs by vm.myFont.glyphs.collectAsState()
    BackHandler(onBack = onBack)

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) s.setOpenAction(OpenAction.NEAREST) }

    Box(Modifier.fillMaxSize().background(C.Desk).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxSize().padding(10.dp)
                .shadow(6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFBF8F1))
                .verticalScroll(rememberScrollState()).padding(22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Späť", tint = C.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nastavenia", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = C.Ink)
            }
            Section("Pri otvorení knihy…")
            OpenAction.entries.forEach { a ->
                Radio(a.label, open == a) {
                    if (a == OpenAction.NEAREST && !vm.hasLocationPermission()) perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    else s.setOpenAction(a)
                }
            }
            if (open == OpenAction.NEAREST) Hint("Nové poznámky si zapamätajú približné miesto, kde vznikli. Poloha neopúšťa telefón.")
            Toggle("Zobraziť obálku pri spustení", showCover) { s.setShowCover(it) }

            Section("Obálka")
            Text("Meno na štítku", fontSize = 13.sp, color = C.Muted)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(10.dp)).padding(12.dp)) {
                if (owner.isEmpty()) Text("Tvoje meno", color = C.Line, fontFamily = Fonts.all[0].family, fontSize = 18.sp)
                BasicTextField(owner, { s.setOwner(it.take(40)) }, singleLine = true, textStyle = TextStyle(fontFamily = Fonts.all[0].family, fontSize = 18.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            Text("Farba obálky", fontSize = 13.sp, color = C.Muted)
            ColorRow(COVER_COLORS.map { it.second }, cover) { s.setCoverColor(it) }
            Text("Gumička", fontSize = 13.sp, color = C.Muted)
            ColorRow(BAND_COLORS, band) { s.setBandColor(it) }

            Section("Nové poznámky")
            Text("Papier", fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Paper.entries.forEach { p -> PaperChip(p, pageColor, paper == p) { s.setDefaultPaper(p) } }
            }
            Spacer(Modifier.height(10.dp))
            Text("Farba strany", fontSize = 13.sp, color = C.Muted)
            ColorRow(PAGE_COLORS.map { it.second }, pageColor) { s.setDefaultPageColor(it) }

            Section("Pero")
            Toggle("Kresliť prstom aj po použití stylusu", finger) { s.setFingerWithStylus(it) }
            Hint("Z Fold 8 nepodporuje S Pen, kreslíš prstom alebo kapacitným perom. Keď apka rozpozná aktívny stylus, prsty prestanú kresliť, aby dlaň nerobila čiary.")

            Section("Môj rukopis")
            val done = glyphs.keys.count { it.length == 1 && it[0].isLetterOrDigit() }
            Text(
                if (done == 0) "Obkresli abecedu a píš na klávesnici vlastným písmom." else "Obkreslených znakov: $done",
                fontSize = 14.sp, color = C.Ink,
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.clip(CircleShape).background(C.Accent).clickable(onClick = onEditFont).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(if (done == 0) "Vytvoriť písmo" else "Upraviť písmo", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            Section("O aplikácii")
            Hint("FoldNotes 0.1 · zápisník pre Galaxy Z Fold 8. Poznámky sú uložené len v telefóne. Písma: Google Fonts (SIL Open Font License).")
            Spacer(Modifier.height(30.dp))
        }
    }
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
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent))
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
