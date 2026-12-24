package com.foldnotes.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** App colours; they follow the light or dark theme and the accent chosen in settings. */
object C {
    var dark by mutableStateOf(false)
    var accent by mutableIntStateOf(0xFF2F5BEA.toInt())
    val Accent get() = Color(accent)
    val Desk get() = if (dark) Color(0xFF141519) else Color(0xFFE9E6DF)
    val Sheet get() = if (dark) Color(0xFF1F2126) else Color(0xFFFBF8F1)
    val Ink get() = if (dark) Color(0xFFECEAE4) else Color(0xFF1C1D21)
    val Muted get() = if (dark) Color(0xFFA5A29B) else Color(0xFF6E6A63)
    val Line get() = if (dark) Color(0xFF3C3F47) else Color(0xFFD9D3C7)
    val Card get() = if (dark) Color(0xFF2A2C33) else Color(0xFFFFFFFF)
    val Soft get() = if (dark) Color(0xFF363942) else Color(0xFFF1EEE8)
    val Danger = Color(0xFFD9483B)
    /** Used on the paper itself, which keeps its own colour in both themes. */
    val PaperMuted = Color(0xFF807C75)
}

/** Ink colours offered in the tool tray; the first five are the quick swatches. */
data class Ink(val name: String, val color: Int)

val INKS = listOf(
    Ink("Čierny atrament", 0xFF1C1D21.toInt()),
    Ink("Kráľovská modrá", 0xFF2F5BEA.toInt()),
    Ink("Smaragd", 0xFF2E9B5F.toInt()),
    Ink("Slnečná", 0xFFF2C230.toInt()),
    Ink("Červená", 0xFFE0483E.toInt()),
    Ink("Námornícka", 0xFF1F3A6B.toInt()),
    Ink("Slivková", 0xFF6B2A5E.toInt()),
    Ink("Bordová", 0xFF8C1C2C.toInt()),
    Ink("Hrdzavá", 0xFFB8632E.toInt()),
    Ink("Sépia", 0xFF6B4E35.toInt()),
    Ink("Grafit", 0xFF5A5D63.toInt()),
    Ink("Ružová", 0xFFE88AA7.toInt()),
    Ink("Oranžová", 0xFFF28C28.toInt()),
    Ink("Mentolová", 0xFF6CC8B0.toInt()),
    Ink("Levanduľová", 0xFF9A86D6.toInt()),
    Ink("Nebeská", 0xFF5DB3E8.toInt()),
)

val PAGE_COLORS = listOf(
    "Krémový" to 0xFFFBF8F1.toInt(),
    "Biely" to 0xFFFFFFFF.toInt(),
    "Pieskový" to 0xFFF1E8D8.toInt(),
    "Ružový" to 0xFFF8EAEA.toInt(),
    "Modrý" to 0xFFE9EEF8.toInt(),
    "Šalviový" to 0xFFE8EFE5.toInt(),
    "Žltý" to 0xFFFFF6CC.toInt(),
    "Šedý" to 0xFFE9E9EB.toInt(),
    "Nočný" to 0xFF1B1D23.toInt(),
    "Tabuľa" to 0xFF1F3A33.toInt(),
    "Polnoc" to 0xFF16203A.toInt(),
)

val COVER_COLORS = listOf(
    "Čierna" to 0xFF1B1C1F.toInt(),
    "Námornícka" to 0xFF1E2B45.toInt(),
    "Bordová" to 0xFF5A1E28.toInt(),
    "Lesná" to 0xFF22392E.toInt(),
    "Koňak" to 0xFF7A4A2B.toInt(),
    "Piesková" to 0xFFCDBB9C.toInt(),
    "Tyrkysová" to 0xFF1F5C63.toInt(),
    "Slivková" to 0xFF43284F.toInt(),
    "Ružová" to 0xFFD9A0A8.toInt(),
    "Biela" to 0xFFEDEBE6.toInt(),
)

val BAND_COLORS = listOf(0xFF2F5BEA.toInt(), 0xFFE0483E.toInt(), 0xFFF2C230.toInt(), 0xFF2E9B5F.toInt(), 0xFFF4F1EA.toInt(), 0xFF1C1D21.toInt())

val ACCENTS = listOf(0xFF2F5BEA.toInt(), 0xFF6A4BD8.toInt(), 0xFFD9487D.toInt(), 0xFFE0483E.toInt(), 0xFFE07B1F.toInt(), 0xFF2E9B5F.toInt(), 0xFF168C98.toInt(), 0xFF5A5D63.toInt())

@Composable
fun FoldNotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (C.dark) darkColorScheme(
            primary = C.Accent, onPrimary = Color.White, background = C.Desk, surface = C.Card, surfaceContainer = C.Card, surfaceContainerHigh = C.Card, surfaceContainerLow = C.Sheet,
            onSurface = C.Ink, onBackground = C.Ink, surfaceVariant = C.Soft, onSurfaceVariant = C.Muted, outline = C.Line,
        ) else lightColorScheme(
            primary = C.Accent, onPrimary = Color.White, background = C.Desk, surface = C.Card, surfaceContainer = C.Card, surfaceContainerHigh = C.Card, surfaceContainerLow = C.Sheet,
            onSurface = C.Ink, onBackground = C.Ink, surfaceVariant = C.Soft, onSurfaceVariant = C.Muted, outline = C.Line,
        ),
        content = content,
    )
}
