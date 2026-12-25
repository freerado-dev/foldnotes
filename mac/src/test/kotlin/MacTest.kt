import android.app.Application
import android.content.SharedPreferences
import android.net.Uri
import com.foldnotes.app.data.Exporter
import com.foldnotes.app.data.Media
import com.foldnotes.app.font.Fonts
import com.foldnotes.app.model.*
import com.foldnotes.mac.GoogleLogin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class MacTest {
    private val app = Application()
    private val media = Media(app, CoroutineScope(Dispatchers.Default))

    @Test fun picturesAreShrunkAndPutOnThePage() = runBlocking {
        val f = File.createTempFile("foto", ".jpg"); ImageIO.write(BufferedImage(3000, 1500, BufferedImage.TYPE_INT_RGB).apply { createGraphics().apply { color = java.awt.Color.RED; fillRect(0, 0, 3000, 1500) } }, "jpg", f)
        val (name, ratio) = media.importImage(Uri(f))!!
        assertTrue(name.endsWith(".jpg")); assertEquals(0.5f, ratio, 0.01f); assertEquals(1800, ImageIO.read(media.file(name)).width)
        val n = Note("a", 1, 1, Paper.LINED, -1, "caveat", TextSize.MEDIUM, 0xFF000000.toInt(), listOf(TextBlock(1, 100f, 200f, 800f, "ľščťžýáíé ☐ **tučné**")), emptyList(),
            items = listOf(PageItem(1, ItemKind.IMAGE, 100f, 600f, 400f, 200f, name, 0), PageItem(2, ItemKind.STICKY, 550f, 600f, 300f, 200f, "Lístok", 0xFFFFE98A.toInt())))
        val x = Exporter(app, media)
        val b = ImageIO.read(x.png(n, Fonts.get("caveat", null)))
        assertEquals(1600, b.width); val c = java.awt.Color(b.getRGB(400, 1100)); assertTrue("$c", c.red > 200 && c.green < 60)
        assertTrue((0 until 800).any { java.awt.Color(b.getRGB(160 + it, 360)).red < 120 }) // the text is there
        // Out as PDF and back in as pages.
        val pdf = x.pdf(listOf(n, n), "Skúška") { Fonts.get(it.fontId, null) }
        val pages = ArrayList<Pair<Int, Int>>(); var file = ""
        // The page callback runs on the main (Swing) thread.
        assertEquals(2, media.importPdf(Uri(pdf)) { f2, r, i, k -> file = f2; pages += i to k; assertEquals(x.height(n) / Page.W, r, 0.01f) })
        assertEquals(listOf(1 to 2, 2 to 2), pages); assertEquals(1500, ImageIO.read(media.file(file)).width)
    }

    @Test fun preferencesSurvive() {
        val p = SharedPreferences.of("t"); p.edit().putInt("i", 5).putStringSet("s", setOf("a", "b")).putBoolean("b", true).putLong("l", 9L).apply()
        val again = SharedPreferences::class.java.getDeclaredConstructor(File::class.java).apply { isAccessible = true }.newInstance(File(app.filesDir, "prefs/t.json"))
        assertEquals(5, again.getInt("i", 0)); assertEquals(setOf("a", "b"), again.getStringSet("s", null)); assertTrue(again.getBoolean("b", false)); assertEquals(9L, again.getLong("l", 0))
    }

    /** Example from RFC 7636. */
    @Test fun signInChallenge() = assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", GoogleLogin.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
}
