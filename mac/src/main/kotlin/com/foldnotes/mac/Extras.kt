package com.foldnotes.mac

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.ui.C

/** Right click (or a click with two fingers). */
fun Modifier.rightClick(run: () -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; run() }
        }
    }
}

/** Puts the cursor into a field as soon as it appears. */
@Composable fun focusNow(): Modifier {
    val f = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
    return Modifier.focusRequester(f)
}

@Composable fun MacHelp() {
    Text("Klávesy a trackpad", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, color = C.Ink, modifier = Modifier.padding(top = 24.dp))
    HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 8.dp), thickness = 2.dp, color = C.Ink)
    listOf(
        "Dva prsty do strany" to "listovanie", "Šípky ← a →" to "listovanie, keď práve nepíšeš", "Roztiahnutie prstov alebo ⌘ +" to "priblíženie, ⌘ 0 vráti 100 %",
        "⌘ Z a ⇧ ⌘ Z" to "krok späť a dopredu", "⌘ N" to "nová strana", "⌘ 1 · ⌘ 2 · ⌘ 3" to "písanie · kreslenie · zakrúžkovanie", "⌘ P" to "prehľad všetkých strán", "⌘ K" to "pridať a ďalšie možnosti",
        "⌘ L" to "všetky poznámky", "⌘ F" to "hľadanie", "⌘ V" to "vloží aj obrázok zo schránky", "Pretiahni súbor z Findera" to "obrázok alebo PDF do poznámky", "Pravé tlačidlo na poznámke" to "ponuka", "Esc" to "krok von",
    ).forEach { (x, y) -> Row(Modifier.padding(vertical = 5.dp)) { Text(x, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Ink, modifier = Modifier.weight(1f)); Text(y, fontSize = 14.sp, color = C.Muted, modifier = Modifier.weight(1f)) } }
}
