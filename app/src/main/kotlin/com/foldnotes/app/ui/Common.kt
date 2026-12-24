package com.foldnotes.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/** Small choice chip used in trays, lists and settings. */
@Composable
fun Chip(text: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(CircleShape).background(if (selected) C.Accent else C.Soft).clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 13.sp, color = if (selected) Color.White else C.Ink, maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
}

@Composable
fun InputDialog(title: String, initial: String, hint: String, ok: String = "Uložiť", onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var v by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card,
        confirmButton = { TextButton(onClick = { onOk(v.text.trim()) }) { Text(ok) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
        title = { Text(title, fontFamily = FontFamily.Serif, color = C.Ink) },
        text = {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Soft).border(1.dp, C.Line, RoundedCornerShape(10.dp)).padding(12.dp)) {
                if (v.text.isEmpty()) Text(hint, color = C.Muted, fontSize = 16.sp)
                BasicTextField(v, { v = it }, singleLine = true, textStyle = TextStyle(fontSize = 16.sp, color = C.Ink), cursorBrush = SolidColor(C.Accent), modifier = Modifier.fillMaxWidth().focusRequester(fr))
            }
        },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, ok: String, onDismiss: () -> Unit, onOk: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, containerColor = C.Card,
    confirmButton = { TextButton(onClick = onOk) { Text(ok, color = C.Danger) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
    title = { Text(title, fontFamily = FontFamily.Serif, color = C.Ink) }, text = { Text(text, color = C.Ink) },
)

@Composable
fun LockedScreen(text: String, onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Box(Modifier.fillMaxSize().background(C.Desk), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Lock, null, tint = C.Muted, modifier = Modifier.size(46.dp))
            Spacer(Modifier.height(14.dp))
            Text(text, color = C.Ink, fontFamily = FontFamily.Serif, fontSize = 20.sp)
            Spacer(Modifier.height(18.dp))
            Row { Chip("Odomknúť", true, onClick = onUnlock) }
        }
    }
}

/** System date and time pickers one after the other. */
fun pickDateTime(ctx: Context, initial: Long, onPicked: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = if (initial > System.currentTimeMillis()) initial else System.currentTimeMillis() + 3_600_000 }
    DatePickerDialog(ctx, { _, y, m, d ->
        TimePickerDialog(ctx, { _, h, min ->
            c.set(y, m, d, h, min, 0); c.set(Calendar.MILLISECOND, 0); onPicked(c.timeInMillis)
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

fun formatTime(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
