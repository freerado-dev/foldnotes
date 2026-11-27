package com.foldnotes.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Accent = Color(0xFF2F5BEA)
    val Desk = Color(0xFFE9E6DF)
    val Ink = Color(0xFF1C1D21)
    val Muted = Color(0xFF6E6A63)
    val Line = Color(0xFFD9D3C7)
    val Card = Color(0xFFFFFFFF)
    val Margin = Color(0xFFE59A9A)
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
)

val COVER_COLORS = listOf(
    "Čierna" to 0xFF1B1C1F.toInt(),
    "Námornícka" to 0xFF1E2B45.toInt(),
    "Bordová" to 0xFF5A1E28.toInt(),
    "Lesná" to 0xFF22392E.toInt(),
    "Koňak" to 0xFF7A4A2B.toInt(),
    "Piesková" to 0xFFCDBB9C.toInt(),
)

val BAND_COLORS = listOf(0xFF2F5BEA.toInt(), 0xFFE0483E.toInt(), 0xFFF2C230.toInt(), 0xFF2E9B5F.toInt(), 0xFFF4F1EA.toInt(), 0xFF1C1D21.toInt())

@Composable
fun FoldNotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Accent, onPrimary = Color.White, background = C.Desk, surface = C.Card,
            onSurface = C.Ink, onBackground = C.Ink, surfaceVariant = Color(0xFFF1EEE8), outline = C.Line,
        ),
        content = content,
    )
}
