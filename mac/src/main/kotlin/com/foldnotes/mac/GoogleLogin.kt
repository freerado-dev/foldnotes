package com.foldnotes.mac

import android.content.AppDirs
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.concurrent.thread

/**
 * Signs in through the browser (OAuth with PKCE). Google returns the user to the app through the address scheme
 * registered in Info.plist. The long-lived key is kept in the macOS keychain, never in a file.
 */
object GoogleLogin {
    class Expired : IOException()
    class Refused(why: String) : IOException(why)

    private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    private val client = System.getProperty("foldnotes.client") ?: ""
    private val redirect = "com.googleusercontent.apps.$client:/oauth2redirect"
    private class Attempt(val state: String, val verifier: String, val done: (Result<String>) -> Unit)
    private var attempt: Attempt? = null
    private var token = ""; private var until = 0L; private var tokenFor = ""

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun random() = ByteArray(32).also { SecureRandom().nextBytes(it) }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
    fun challenge(verifier: String): String = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))

    fun start(hint: String, done: (Result<String>) -> Unit) {
        val a = Attempt(random(), random(), done); attempt = a
        val url = "https://accounts.google.com/o/oauth2/v2/auth?client_id=${enc("$client.apps.googleusercontent.com")}&redirect_uri=${enc(redirect)}&response_type=code" +
            "&scope=${enc(SCOPE)}&state=${a.state}&code_challenge=${challenge(a.verifier)}&code_challenge_method=S256&prompt=${enc("select_account consent")}" + if (hint.isEmpty()) "" else "&login_hint=${enc(hint)}"
        runCatching { java.awt.Desktop.getDesktop().browse(URI(url)) }.onFailure { attempt = null; done(Result.failure(Refused("Prehliadač sa nepodarilo otvoriť."))) }
    }

    /** The browser came back. Anything that doesn't belong to the running attempt is ignored. */
    fun returned(uri: URI): Boolean {
        val a = attempt ?: return false
        val q = (uri.rawQuery ?: uri.toString().substringAfter('?', "")).split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }
        if (q["state"] != a.state) return false
        attempt = null
        val code = q["code"]
        if (code == null) { a.done(Result.failure(Refused("Pripojenie si zrušil."))); return true }
        thread {
            a.done(runCatching {
                val o = post(mapOf("client_id" to "$client.apps.googleusercontent.com", "code" to code, "code_verifier" to a.verifier, "grant_type" to "authorization_code", "redirect_uri" to redirect))
                if (SCOPE !in o.optString("scope").split(' ')) throw Refused("Bez povolenia na Google Disk sa poznámky synchronizovať nedajú.")
                val access = o.getString("access_token")
                val email = get("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)", access).getJSONObject("user").getString("emailAddress")
                Vault.put(email, o.getString("refresh_token"))
                synchronized(this) { token = access; tokenFor = email; until = System.currentTimeMillis() + (o.optLong("expires_in", 3600) - 120) * 1000 }
                email
            })
        }
        return true
    }

    /** Called on a worker thread. */
    @Synchronized fun token(email: String, rejected: String?): String {
        if (rejected == null && email == tokenFor && token.isNotEmpty() && System.currentTimeMillis() < until) return token
        val key = Vault.get(email) ?: throw Expired()
        val o = post(mapOf("client_id" to "$client.apps.googleusercontent.com", "refresh_token" to key, "grant_type" to "refresh_token"))
        token = o.getString("access_token"); tokenFor = email; until = System.currentTimeMillis() + (o.optLong("expires_in", 3600) - 120) * 1000
        return token
    }

    @Synchronized fun forget(email: String) { token = ""; tokenFor = ""; if (email.isNotEmpty()) Vault.remove(email) }

    private fun read(c: HttpURLConnection): JSONObject {
        val code = c.responseCode
        val t = (if (code in 200..299) c.inputStream else c.errorStream)?.use { String(it.readBytes()) } ?: ""
        if (code in 200..299) return JSONObject(t)
        val e = runCatching { JSONObject(t).optString("error") }.getOrDefault("")
        if (e == "invalid_grant") throw Expired()
        throw Refused("Prihlásenie do Googlu zlyhalo ($code${if (e.isEmpty() || e.startsWith("{")) "" else ", $e"}).")
    }

    private fun post(f: Map<String, String>): JSONObject {
        val c = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        c.connectTimeout = 20_000; c.readTimeout = 30_000; c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(f.entries.joinToString("&") { (k, v) -> "$k=${enc(v)}" }.toByteArray()) }
        return read(c)
    }

    private fun get(url: String, access: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000; c.readTimeout = 30_000; c.setRequestProperty("Authorization", "Bearer $access")
        return read(c)
    }
}

/** Passwords in the macOS keychain. Elsewhere (tests) they live only in memory. */
object Vault {
    private const val SERVICE = "FoldNotes Google"
    private val memory = HashMap<String, String>()
    private fun security(input: String?, vararg a: String): String? {
        val p = ProcessBuilder("/usr/bin/security", *a).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        p.outputStream.use { o -> input?.let { o.write(it.toByteArray()) } }
        val out = String(p.inputStream.readBytes()).trim()
        return if (p.waitFor() == 0) out else null
    }
    // The secret goes through standard input, so it never shows in the list of running programs.
    fun put(k: String, v: String) {
        require(k.none { it == '"' || it == '\n' || it == '\\' } && v.none { it == '"' || it == '\n' || it == '\\' })
        if (!AppDirs.mac) memory[k] = v
        else { security("add-generic-password -U -s \"$SERVICE\" -a \"$k\" -w \"$v\"\n", "-i"); if (get(k) != v) throw GoogleLogin.Refused("Kľúčenka Macu nedovolila uložiť prihlásenie.") }
    }
    fun get(k: String): String? = if (!AppDirs.mac) memory[k] else security(null, "find-generic-password", "-s", SERVICE, "-a", k, "-w")?.ifEmpty { null }
    fun remove(k: String) { if (!AppDirs.mac) memory.remove(k) else security(null, "delete-generic-password", "-s", SERVICE, "-a", k) }
}
