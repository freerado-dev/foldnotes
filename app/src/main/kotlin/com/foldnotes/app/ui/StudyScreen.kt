package com.foldnotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.model.SmartText

/** Flash cards made from lines like "dog – pes". Cards answered wrong come back at the end. */
@Composable
fun StudyScreen(vm: NotesViewModel, id: String, onBack: () -> Unit) {
    val note = vm.note(id)
    val cards = remember(id) { SmartText.cards(note?.plainText ?: "").shuffled() }
    var queue by remember(id) { mutableStateOf(cards) }
    var known by remember(id) { mutableIntStateOf(0) }
    var turn by remember(id) { mutableIntStateOf(0) }
    var back by remember(id, turn) { mutableStateOf(false) }
    val angle by animateFloatAsState(if (back) 180f else 0f, tween(if (back) 380 else 0), label = "card")
    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().background(C.Desk).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Späť", tint = C.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp))
                Text("  Kartičky", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = C.Ink, modifier = Modifier.weight(1f))
                if (cards.isNotEmpty()) Text("$known z ${cards.size}", color = C.Muted, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            if (cards.isEmpty()) {
                Text("Na tejto strane zatiaľ nie sú kartičky.", fontFamily = FontFamily.Serif, fontSize = 20.sp, color = C.Ink, textAlign = TextAlign.Center)
                Text("Napíš pojem a vysvetlenie do jedného riadku, napríklad:\n\ndog – pes\nH2O = voda\nHlavné mesto Francúzska? Paríž", color = C.Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            } else if (queue.isEmpty()) {
                Text("Hotovo, vieš všetko!", fontFamily = FontFamily.Serif, fontSize = 26.sp, color = C.Ink)
                Spacer(Modifier.height(18.dp))
                Chip("Ešte raz", true) { queue = cards.shuffled(); known = 0; turn++ }
            } else {
                val (q, a) = queue.first()
                val d = LocalDensity.current.density
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 280.dp).graphicsLayer { rotationY = angle; cameraDistance = 14f * d }
                        .clip(RoundedCornerShape(24.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(24.dp)).clickable { back = !back }.padding(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val shown = angle > 90f
                    Column(Modifier.graphicsLayer { rotationY = if (shown) 180f else 0f }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (shown) a else q, fontSize = 28.sp, lineHeight = 36.sp, color = C.Ink, textAlign = TextAlign.Center, fontWeight = if (shown) FontWeight.Normal else FontWeight.SemiBold)
                        if (!shown) Text("Ťukni a otoč", fontSize = 12.sp, color = C.Muted, modifier = Modifier.padding(top = 22.dp))
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Chip("Ešte neviem") { queue = queue.drop(1) + queue.first(); turn++ }
                    Chip("Viem", true) { queue = queue.drop(1); known++; turn++ }
                }
            }
            Spacer(Modifier.weight(1.4f))
        }
    }
}
