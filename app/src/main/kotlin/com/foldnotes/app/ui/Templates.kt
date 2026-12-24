package com.foldnotes.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke as DStroke
import com.foldnotes.app.model.Page
import com.foldnotes.app.model.Paper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sqrt

fun isDarkPage(pageColor: Int) = Color(pageColor).luminance() < 0.25f

/** Dark ink turns light on a dark page (and the other way round), so notes stay readable when the page colour changes. */
fun inkOn(pageColor: Int, ink: Int): Int {
    val page = Color(pageColor).luminance(); val c = Color(ink); val l = c.luminance()
    return when {
        page < 0.25f && l < 0.12f -> Color(1f - (1f - c.red) * 0.35f, 1f - (1f - c.green) * 0.35f, 1f - (1f - c.blue) * 0.35f, c.alpha).toArgb()
        page > 0.6f && l > 0.85f -> Color(c.red * 0.45f, c.green * 0.45f, c.blue * 0.45f, c.alpha).toArgb()
        else -> ink
    }
}

private val sk = Locale.forLanguageTag("sk")
private val DAYS = listOf("Po", "Ut", "St", "Št", "Pi", "So", "Ne")
private val DAYS_LONG = listOf("Pondelok", "Utorok", "Streda", "Štvrtok", "Piatok", "Sobota", "Nedeľa")
private val MONTHS = listOf("Január", "Február", "Marec", "Apríl", "Máj", "Jún", "Júl", "August", "September", "Október", "November", "December")

private const val L = 60f
private const val R = 940f

/** Drawing helper for one template; all coordinates are page units. */
private class Tpl(val d: DrawScope, val h: Float, dark: Boolean, created: Long) {
    val line = (if (dark) Color(0xFF8FA3C4) else Color(0xFF9DB4D6)).copy(alpha = if (dark) 0.35f else 0.55f)
    val strong = (if (dark) Color(0xFFB9C4D8) else Color(0xFF7288AC)).copy(alpha = 0.75f)
    val dot = Color(0xFF8C8880).copy(alpha = 0.55f)
    val red = Color(0xFFE59A9A).copy(alpha = 0.75f)
    val fill = (if (dark) Color.White else Color(0xFF5C7FB8)).copy(alpha = 0.07f)
    val label = (if (dark) Color(0xFFC9CFDA) else Color(0xFF5A6A86)).toArgb()
    val date: LocalDate = Instant.ofEpochMilli(if (created == 0L) System.currentTimeMillis() else created).atZone(ZoneId.systemDefault()).toLocalDate()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun hl(y: Float, x0: Float = L, x1: Float = R, c: Color = line, w: Float = 1.6f) = d.drawLine(c, Offset(x0, y), Offset(x1, y), w)
    fun vl(x: Float, y0: Float, y1: Float, c: Color = line, w: Float = 1.6f) = d.drawLine(c, Offset(x, y0), Offset(x, y1), w)
    fun box(x: Float, y: Float, w: Float, hh: Float, c: Color = strong, filled: Boolean = false, r: Float = 10f) {
        if (filled) d.drawRoundRect(fill, Offset(x, y), Size(w, hh), CornerRadius(r, r))
        d.drawRoundRect(c, Offset(x, y), Size(w, hh), CornerRadius(r, r), style = DStroke(1.8f))
    }
    fun check(x: Float, y: Float, s: Float = 26f) = box(x, y - s, s, s, r = 5f)
    fun text(t: String, x: Float, y: Float, size: Float = 26f, bold: Boolean = false, center: Boolean = false) {
        paint.color = label; paint.textSize = size
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        d.drawContext.canvas.nativeCanvas.drawText(t, x, y, paint)
    }
    fun title(t: String, right: String? = null) {
        text(t, L, 92f, 42f, bold = true)
        if (right != null) { text(right, 610f, 92f, 24f); if (right in listOf("Dátum", "Lekcia", "Termín", "Obdobie")) hl(98f, 706f, R) }
        hl(114f, c = strong, w = 2.4f)
    }
    fun rows(y0: Float, y1: Float, step: Float = Page.LINE, x0: Float = L, x1: Float = R) { var y = y0; while (y <= y1 + 0.5f) { hl(y, x0, x1); y += step } }
    /** Bordered area with a caption and ruled lines. */
    fun field(t: String, x: Float, y: Float, w: Float, hh: Float, lines: Boolean = true) {
        box(x, y, w, hh)
        text(t, x + 16f, y + 34f, 22f, bold = true)
        if (lines) rows(y + 92f, y + hh - 16f, x0 = x + 16f, x1 = x + w - 16f)
    }
    fun table(y0: Float, y1: Float, step: Float, cols: List<Pair<String, Float>>) {
        // Header.
        d.drawRect(fill, Offset(L, y0), Size(R - L, 46f))
        var x = L
        for ((t, cw) in cols) { text(t, x + 10f, y0 + 32f, 21f, bold = true); x += cw * (R - L); if (x < R - 2f) vl(x, y0, y1) }
        rows(y0 + 46f, y1, step); box(L, y0, R - L, y1 - y0, r = 6f)
    }
}

fun DrawScope.drawPaper(paper: Paper, pageColor: Int, h: Float = Page.H, created: Long = 0L) {
    drawRect(Color(pageColor), size = Size(Page.W, h))
    Tpl(this, h, isDarkPage(pageColor), created).run { draw(paper) }
}

private fun Tpl.ruled(step: Float = Page.LINE, from: Float = Page.TOP + Page.LINE, margin: Boolean = true) {
    rows(from, h - 10f, step, 0f, Page.W)
    if (margin) vl(Page.MARGIN, 0f, h, red, 1.8f)
}

private fun Tpl.squares(g: Float) {
    val c = line.copy(alpha = line.alpha * 0.65f)
    var x = g; while (x < Page.W) { vl(x, 0f, h, c, 1.3f); x += g }
    var y = g; while (y < h) { hl(y, 0f, Page.W, c, 1.3f); y += g }
}

private fun Tpl.dots(gx: Float, gy: Float, from: Float, r: Float) {
    var y = from
    while (y < h - 10f) { var x = gx; while (x < Page.W) { d.drawCircle(dot, r, Offset(x, y)); x += gx }; y += gy }
}

private fun Tpl.draw(paper: Paper) {
    val b = Page.H - 60f   // bottom of the form; fixed, so ink always stays in the same boxes
    when (paper) {
        Paper.LINED -> ruled()
        Paper.GRID -> squares(Page.GRID)
        Paper.DOTS -> dots(Page.GRID, Page.LINE, Page.TOP + Page.LINE, 2.4f)
        Paper.BLANK -> Unit
        Paper.LINED_NARROW -> ruled(Page.LINE * 0.75f)
        Paper.LINED_PLAIN -> ruled(margin = false)
        Paper.GRID_SMALL -> squares(25f)
        Paper.DOTS_DENSE -> dots(29f, 29f, 29f, 1.9f)
        Paper.LEGAL -> {
            d.drawRect(Color(0xFFFFE680).copy(alpha = 0.42f), size = Size(Page.W, h))
            d.drawRect(Color(0xFF8C5A3C).copy(alpha = 0.55f), size = Size(Page.W, 46f))
            ruled(margin = false); vl(Page.MARGIN, 46f, h, red); vl(Page.MARGIN + 8f, 46f, h, red)
        }
        Paper.TWO_COLUMNS -> { ruled(margin = false); vl(500f, 60f, h - 40f, strong) }

        Paper.CORNELL -> {
            title("", "Dátum"); text("Téma", L, 92f, 24f); hl(98f, 130f, 580f)
            val sum = b - 300f
            vl(300f, 114f, sum, red, 2.4f); hl(sum, c = strong, w = 2.4f)
            text("Otázky a pojmy", L, 150f, 22f, true); text("Poznámky", 320f, 150f, 22f, true); text("Zhrnutie", L, sum + 36f, 22f, true)
            rows(Page.TOP + Page.LINE, sum - 10f, x0 = 316f); rows(sum + 94f, b)
        }
        Paper.SCHOOL -> {
            // Slovak school exercise book: a pair of lines for the small letters, slanted guides.
            var y = 170f
            while (y < h - 40f) { hl(y, 0f, Page.W, line.copy(alpha = line.alpha * 0.5f)); hl(y + 34f, 0f, Page.W); hl(y + 68f, 0f, Page.W, strong); hl(y + 102f, 0f, Page.W, line.copy(alpha = line.alpha * 0.5f)); y += 142f }
            var x = 0f
            while (x < Page.W + h * 0.27f) { d.drawLine(line.copy(alpha = 0.13f), Offset(x, 0f), Offset(x - h * 0.27f, h), 1.2f); x += 90f }
        }
        Paper.MATH -> { squares(Page.GRID); d.drawRect(fill, Offset(750f, 0f), Size(250f, h)); vl(750f, 0f, h, red, 2f); text("Pomocné výpočty", 768f, 40f, 24f, true) }
        Paper.LECTURE -> {
            title("Prednáška", "Dátum"); text("Predmet", L, 158f, 22f); hl(164f, 170f, 560f); text("Prednášajúci", 590f, 158f, 22f); hl(164f, 740f, R)
            rows(240f, b - 350f); field("Dôležité", L, b - 320f, 430f, 320f); field("Naučiť sa / úlohy", 510f, b - 320f, 430f, 320f, false)
            for (i in 0..3) { check(530f, b - 210f + i * 54f); hl(b - 208f + i * 54f, 572f, 920f) }
        }
        Paper.VOCABULARY -> { title("Slovíčka", "Lekcia"); table(150f, b, Page.LINE, listOf("Slovo" to .32f, "Výslovnosť" to .23f, "Preklad" to .33f, "Viem" to .12f)) }
        Paper.TIMETABLE -> {
            title("Rozvrh hodín"); val cw = (R - 130f) / 5; val rh = (b - 200f) / 9
            for (i in 0..4) text(DAYS_LONG[i], 130f + cw * i + cw / 2, 184f, 23f, true, true)
            for (r in 0..8) { text("${r}.", 84f, 200f + rh * r + rh / 2 + 10f, 28f, true); for (c in 0..4) box(130f + cw * c + 4f, 200f + rh * r + 4f, cw - 8f, rh - 8f, line, r % 2 == 0) }
        }
        Paper.LAB -> {
            title("Protokol", "Dátum"); field("Cieľ", L, 140f, 880f, 170f); field("Pomôcky a postup", L, 330f, 430f, 420f); field("Náčrt", 510f, 330f, 430f, 420f, false)
            text("Merania", L, 800f, 24f, true); table(820f, 1110f, 48f, listOf("Č." to .1f, "Veličina" to .3f, "Hodnota" to .3f, "Poznámka" to .3f)); field("Záver", L, 1140f, 880f, b - 1140f)
        }

        Paper.DAILY -> {
            title(DAYS_LONG[date.dayOfWeek.value - 1], date.format(DateTimeFormatter.ofPattern("d. M. yyyy", sk)))
            text("Rozvrh", L, 156f, 24f, true); val rh = (b - 180f) / 17
            for (i in 0..16) { val y = 180f + rh * (i + 1); text("${6 + i}:00", L, y - rh * 0.28f, 22f); hl(y, 140f, 500f); }
            field("Tri najdôležitejšie", 530f, 136f, 410f, 250f, false); for (i in 0..2) { text("${i + 1}", 552f, 226f + i * 58f, 26f, true); hl(232f + i * 58f, 584f, 920f) }
            field("Úlohy", 530f, 406f, 410f, 480f, false); for (i in 0..6) { check(550f, 498f + i * 56f); hl(500f + i * 56f, 590f, 920f) }
            field("Poznámky", 530f, 906f, 410f, b - 906f - 110f); text("Voda", 552f, b - 40f, 22f, true)
            for (i in 0..7) d.drawCircle(strong, 15f, Offset(630f + i * 38f, b - 48f), style = DStroke(2f))
        }
        Paper.WEEKLY -> {
            val mon = date.minusDays(date.dayOfWeek.value - 1L); val f = DateTimeFormatter.ofPattern("d. M.", sk)
            title("Týždeň", "${mon.format(f)} – ${mon.plusDays(6).format(f)}"); val bh = (b - 140f - 60f) / 4
            for (i in 0..7) {
                val x = if (i % 2 == 0) L else 510f; val y = 140f + (i / 2) * (bh + 20f)
                field(if (i < 7) "${DAYS_LONG[i]}  ${mon.plusDays(i.toLong()).format(f)}" else "Poznámky", x, y, 430f, bh)
            }
        }
        Paper.MONTHLY -> {
            title("${MONTHS[date.monthValue - 1]} ${date.year}"); val first = date.withDayOfMonth(1); val off = first.dayOfWeek.value - 1
            val n = date.lengthOfMonth(); val rowsN = (off + n + 6) / 7; val cw = (R - L) / 7; val rh = (b - 260f - 180f) / rowsN
            for (i in 0..6) text(DAYS[i], L + cw * i + cw / 2, 158f, 24f, true, true)
            for (i in 0 until rowsN * 7) {
                val x = L + cw * (i % 7); val y = 180f + rh * (i / 7); val day = i - off + 1
                box(x + 2f, y + 2f, cw - 4f, rh - 4f, line, i % 7 >= 5, 6f); if (day in 1..n) text("$day", x + 12f, y + 34f, 24f, true)
            }
            field("Poznámky", L, b - 230f, 880f, 230f)
        }
        Paper.YEARLY -> {
            title("Rok ${date.year}"); val cw = 880f / 3; val rh = (b - 140f) / 4
            for (m in 0..11) {
                val x = L + cw * (m % 3); val y = 140f + rh * (m / 3); val first = LocalDate.of(date.year, m + 1, 1); val off = first.dayOfWeek.value - 1
                text(MONTHS[m], x + 6f, y + 32f, 26f, true); val s = (cw - 24f) / 7
                for (k in 0..6) text(DAYS[k], x + 6f + s * k + s / 2, y + 64f, 15f, center = true)
                for (dd in 1..first.lengthOfMonth()) { val i = off + dd - 1; text("$dd", x + 6f + s * (i % 7) + s / 2, y + 98f + (i / 7) * 34f, 19f, i % 7 >= 5, true) }
            }
        }
        Paper.TODO -> { title("Zoznam úloh", "Dátum"); var y = Page.TOP + Page.LINE; while (y < b) { check(L, y - 6f, 30f); hl(y, 112f); y += Page.LINE } }
        Paper.HABITS -> {
            title("Návyky", MONTHS[date.monthValue - 1]); val n = date.lengthOfMonth(); val cw = 640f / n; val rh = 62f; val k = ((b - 200f) / rh).toInt()
            for (i in 0 until n) text("${i + 1}", 300f + cw * i + cw / 2, 172f, 13f, center = true)
            for (r in 0 until k) { val y = 190f + r * rh; hl(y + rh, L, 290f); for (i in 0 until n) d.drawCircle(strong, cw * 0.38f, Offset(300f + cw * i + cw / 2, y + rh * 0.62f), style = DStroke(1.4f)) }
        }
        Paper.EISENHOWER, Paper.SWOT -> {
            val e = paper == Paper.EISENHOWER
            title(if (e) "Priority" else "SWOT analýza", "Dátum"); val bh = (b - 160f) / 2
            val t = if (e) listOf("Dôležité a súrne: urob hneď", "Dôležité, nesúrne: naplánuj", "Súrne, nedôležité: deleguj", "Ani jedno: vynechaj") else listOf("Silné stránky", "Slabé stránky", "Príležitosti", "Hrozby")
            val cs = listOf(0xFF2E9B5F, 0xFFE0483E, 0xFF2F5BEA, 0xFFF28C28)
            for (i in 0..3) { val x = if (i % 2 == 0) L else 510f; val y = 140f + (i / 2) * (bh + 20f); d.drawRoundRect(Color(cs[i]).copy(alpha = 0.09f), Offset(x, y), Size(430f, bh), CornerRadius(10f, 10f)); field(t[i], x, y, 430f, bh) }
        }
        Paper.GOALS -> {
            title("Ciele", "Obdobie"); val bh = (b - 140f - 40f) / 3
            for (i in 0..2) { val y = 140f + i * (bh + 20f); box(L, y, 880f, bh, filled = i % 2 == 0); text("Cieľ ${i + 1}", 80f, y + 40f, 26f, true); hl(y + 46f, 180f, 920f); text("Prečo", 80f, y + 104f, 21f); hl(y + 110f, 150f, 920f); text("Kroky", 80f, y + 160f, 21f)
                var k = 0; while (y + 204f + k * 52f < y + bh - 20f) { check(90f, y + 200f + k * 52f); hl(y + 202f + k * 52f, 132f, 680f); hl(y + 202f + k * 52f, 720f, 920f); k++ } ; text("Termín", 720f, y + 160f, 21f) }
        }

        Paper.MEETING -> {
            title("Porada", date.format(DateTimeFormatter.ofPattern("d. M. yyyy", sk))); text("Téma", L, 162f, 22f); hl(168f, 130f); text("Účastníci", L, 220f, 22f); hl(226f, 170f)
            field("Poznámky", L, 256f, 880f, b - 256f - 460f); field("Rozhodnutia", L, b - 440f, 880f, 180f)
            text("Kto, čo, dokedy", L, b - 222f, 22f, true); for (i in 0..3) { val y = b - 160f + i * 50f; check(L, y); hl(y + 2f, 104f, 250f); hl(y + 2f, 270f, 760f); hl(y + 2f, 780f) }
        }
        Paper.PROJECT -> {
            title("Projekt", "Termín"); field("Cieľ projektu", L, 140f, 880f, 210f); field("Kto na ňom robí", L, 370f, 430f, 300f); field("Riziká", 510f, 370f, 430f, 300f)
            text("Míľniky", L, 720f, 24f, true); vl(84f, 750f, 1050f, strong, 3f); for (i in 0..4) { d.drawCircle(strong, 10f, Offset(84f, 770f + i * 66f)); hl(782f + i * 66f, 120f, 700f); hl(782f + i * 66f, 730f) }
            field("Ďalšie kroky", L, 1090f, 880f, b - 1090f)
        }
        Paper.KANBAN -> { title("Kanban"); val t = listOf("Urobiť", "Robí sa", "Hotovo"); val cs = listOf(0xFFE0483E, 0xFFF2C230, 0xFF2E9B5F); for (i in 0..2) { val x = L + i * 300f; d.drawRoundRect(Color(cs[i]).copy(alpha = 0.16f), Offset(x, 140f), Size(280f, 60f), CornerRadius(10f, 10f)); text(t[i], x + 140f, 180f, 26f, true, true); box(x, 140f, 280f, b - 140f) } }
        Paper.BUDGET -> {
            title("Rozpočet", MONTHS[date.monthValue - 1]); text("Príjmy", L, 156f, 24f, true); table(170f, 420f, 50f, listOf("Zdroj" to .5f, "Plán" to .25f, "Skutočnosť" to .25f))
            text("Výdavky", L, 470f, 24f, true); table(484f, b - 130f, 50f, listOf("Kategória" to .5f, "Plán" to .25f, "Skutočnosť" to .25f))
            for (i in 0..2) { val x = L + i * 300f; box(x, b - 100f, 280f, 100f, filled = true); text(listOf("Príjmy spolu", "Výdavky spolu", "Zostatok")[i], x + 16f, b - 66f, 21f, true) }
        }
        Paper.TRADES -> {
            title("Obchodný denník", date.format(DateTimeFormatter.ofPattern("d. M. yyyy", sk))); table(140f, 760f, 56f, listOf("Čas" to .1f, "Trh" to .13f, "Smer" to .11f, "Vstup" to .15f, "SL" to .13f, "TP" to .13f, "Výstup" to .13f, "+/−" to .12f))
            field("Náčrt grafu", L, 790f, 880f, 330f, false); field("Prečo som vstúpil", L, 1140f, 430f, b - 1140f); field("Čo si z toho beriem", 510f, 1140f, 430f, b - 1140f)
        }
        Paper.INVOICE -> { title("Položky", "Dátum"); table(140f, b - 90f, 54f, listOf("Položka" to .46f, "Ks" to .12f, "Cena" to .2f, "Spolu" to .22f)); box(620f, b - 70f, 320f, 70f, filled = true); text("Spolu", 640f, b - 26f, 26f, true) }

        Paper.JOURNAL -> {
            title(date.format(DateTimeFormatter.ofPattern("EEEE d. MMMM", sk))); text("Nálada", L, 164f, 22f); for (i in 0..4) d.drawCircle(strong, 20f, Offset(180f + i * 56f, 156f), style = DStroke(2f)); text("Počasie", 560f, 164f, 22f); hl(170f, 660f)
            field("Za čo som vďačný", L, 200f, 880f, 230f); text("Môj deň", L, 480f, 24f, true); rows(540f, b)
        }
        Paper.RECIPE -> {
            title("Recept"); text("Názov", L, 164f, 22f); hl(170f, 140f); listOf("Porcie", "Čas", "Teplota").forEachIndexed { i, t -> val x = L + i * 300f; box(x, 196f, 280f, 66f, filled = true); text(t, x + 14f, 238f, 21f) }
            field("Suroviny", L, 286f, 320f, b - 286f); field("Postup", 400f, 286f, 540f, b - 286f - 240f); field("Fotka alebo náčrt", 400f, b - 220f, 540f, 220f, false)
        }
        Paper.MEALS -> {
            title("Jedálniček"); val cw = (R - 190f) / 4; val rh = (b - 190f) / 7; listOf("Raňajky", "Obed", "Večera", "Iné").forEachIndexed { i, t -> text(t, 190f + cw * i + cw / 2, 172f, 22f, true, true) }
            for (r in 0..6) { text(DAYS_LONG[r], L, 190f + rh * r + rh / 2, 22f, true); for (c in 0..3) box(190f + cw * c + 4f, 190f + rh * r + 4f, cw - 8f, rh - 8f, line, r % 2 == 0) }
        }
        Paper.SHOPPING -> {
            title("Nákup"); val t = listOf("Ovocie a zelenina", "Pečivo", "Mliečne", "Mäso", "Trvanlivé", "Drogéria"); val bh = (b - 140f - 40f) / 3
            for (i in 0..5) { val x = if (i % 2 == 0) L else 510f; val y = 140f + (i / 2) * (bh + 20f); field(t[i], x, y, 430f, bh, false); var yy = y + 90f; while (yy < y + bh - 10f) { check(x + 18f, yy); hl(yy + 2f, x + 56f, x + 412f); yy += 52f } }
        }
        Paper.WORKOUT -> { title("Tréning", date.format(DateTimeFormatter.ofPattern("d. M. yyyy", sk))); table(140f, b - 260f, 60f, listOf("Cvik" to .34f, "1. séria" to .165f, "2. séria" to .165f, "3. séria" to .165f, "4. séria" to .165f)); field("Kardio", L, b - 230f, 430f, 230f); field("Ako som sa cítil", 510f, b - 230f, 430f, 230f) }
        Paper.TRAVEL -> {
            title("Cesta", "Termín"); text("Kam", L, 164f, 22f); hl(170f, 130f); field("Doprava", L, 200f, 430f, 270f); field("Ubytovanie", 510f, 200f, 430f, 270f)
            field("Čo chcem vidieť", L, 490f, 430f, b - 490f); field("Zbaliť", 510f, 490f, 430f, b - 490f - 260f, false); var y = 584f; while (y < b - 280f) { check(530f, y); hl(y + 2f, 570f, 920f); y += 52f }; field("Rozpočet", 510f, b - 240f, 430f, 240f)
        }
        Paper.READING -> { title("Prečítané knihy"); table(140f, b, 76f, listOf("Kniha" to .42f, "Autor" to .28f, "Dočítané" to .15f, "★" to .15f)) }
        Paper.CONTACTS -> { title("Kontakty"); val k = ((b - 140f) / 180f).toInt(); for (i in 0 until k * 2) { val x = if (i % 2 == 0) L else 510f; val y = 140f + (i / 2) * 180f; box(x, y, 430f, 164f, filled = (i / 2) % 2 == 0); listOf("Meno", "Telefón", "E-mail").forEachIndexed { q, t -> text(t, x + 14f, y + 42f + q * 46f, 19f); hl(y + 48f + q * 46f, x + 96f, x + 414f) } } }

        Paper.MUSIC -> { var y = 130f; while (y + 80f < h - 30f) { for (i in 0..4) hl(y + i * 18f, 50f, 950f, strong, 1.6f); vl(50f, y, y + 72f, strong); vl(950f, y, y + 72f, strong); y += 150f } }
        Paper.GUITAR -> { var y = 130f; while (y + 100f < h - 30f) { for (i in 0..5) { hl(y + i * 20f, 80f, 950f, strong, 1.5f); text("eHGDAE"[i].toString(), 54f, y + i * 20f + 6f, 18f) }; for (k in 0..4) vl(80f + k * 217.5f, y, y + 100f, strong); y += 170f } }
        Paper.STORYBOARD -> { title("Storyboard"); val rh = (b - 140f) / 3; for (i in 0..5) { val x = if (i % 2 == 0) L else 510f; val y = 140f + (i / 2) * rh; box(x, y, 430f, 242f); text("${i + 1}", x + 12f, y + 32f, 22f, true); rows(y + 290f, y + rh - 24f, 46f, x, x + 430f) } }
        Paper.ISOMETRIC -> {
            val s = 50f; val c = line.copy(alpha = line.alpha * 0.7f); var x = 0f; while (x <= Page.W) { vl(x, 0f, h, c, 1.2f); x += s * sqrt(3f) / 2 }
            val k = 1f / sqrt(3f); var y = -Page.W * k; while (y < h + Page.W * k) { d.drawLine(c, Offset(0f, y), Offset(Page.W, y + Page.W * k), 1.2f); d.drawLine(c, Offset(0f, y), Offset(Page.W, y - Page.W * k), 1.2f); y += s }
        }
        Paper.HEX -> {
            val s = 34f; val dx = s * sqrt(3f); var r = 0; var y = 0f
            while (y < h + s) { var x = if (r % 2 == 0) 0f else dx / 2; while (x < Page.W + dx) { d.drawLine(line, Offset(x, y - s), Offset(x + dx / 2, y - s / 2)); d.drawLine(line, Offset(x, y - s), Offset(x - dx / 2, y - s / 2)); d.drawLine(line, Offset(x + dx / 2, y - s / 2), Offset(x + dx / 2, y + s / 2)); x += dx }; y += s * 1.5f; r++ }
        }
        Paper.MINDMAP -> {
            dots(Page.GRID, Page.GRID, Page.GRID, 1.8f); val cy = Page.H / 2; val pts = listOf(200f to -430f, 800f to -430f, 190f to 0f, 810f to 0f, 200f to 430f, 800f to 430f)
            for ((x, dy) in pts) d.drawLine(strong, Offset(500f, cy), Offset(x, cy + dy), 3f)
            fun bubble(x: Float, y: Float, w: Float, hh: Float) { d.drawOval(Color(0xFFF6F3EC).copy(alpha = if (isDarkText()) 0.12f else 1f), Offset(x - w / 2, y - hh / 2), Size(w, hh)); d.drawOval(strong, Offset(x - w / 2, y - hh / 2), Size(w, hh), style = DStroke(3f)) }
            bubble(500f, cy, 320f, 190f); for ((x, dy) in pts) bubble(x, cy + dy, 260f, 140f)
        }
        Paper.WIREFRAME -> { dots(25f, 25f, 25f, 1.3f); for (i in 0..1) { val x = 70f + i * 450f; box(x, 90f, 410f, 850f, r = 46f); hl(150f, x + 20f, x + 390f); d.drawCircle(strong, 7f, Offset(x + 205f, 118f)); hl(916f, x + 140f, x + 270f, strong, 5f) }; field("Poznámky", 70f, 980f, 860f, b - 980f) }
        Paper.COMIC -> { val rh = (b - 60f) / 3; box(40f, 60f, 560f, rh - 20f, r = 4f); box(620f, 60f, 340f, rh - 20f, r = 4f); box(40f, 60f + rh, 920f, rh - 20f, r = 4f); box(40f, 60f + 2 * rh, 340f, rh - 20f, r = 4f); box(400f, 60f + 2 * rh, 560f, rh - 20f, r = 4f) }
    }
}

private fun Tpl.isDarkText() = Color(label).luminance() > 0.5f
