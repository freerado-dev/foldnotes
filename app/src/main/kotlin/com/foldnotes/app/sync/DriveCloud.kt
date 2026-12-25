package com.foldnotes.app.sync

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

class DriveError(val code: Int, val reason: String, message: String) : IOException(message)

/**
 * Google Drive over its plain REST API. The app only asks for the "drive.file" right, so it sees nothing but files it made itself.
 * [token] returns an access token; it gets the rejected one when a new one is needed.
 */
class DriveCloud(private val token: (rejected: String?) -> String, private val host: String = "https://www.googleapis.com", private val realPatch: Boolean = true) : Cloud {
    private var ids = mapOf<Place, String>()
    private val fields = "id,name,md5Checksum,modifiedTime,createdTime,appProperties,trashed"

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun <T> call(method: String, url: String, type: String? = null, length: Long = 0, body: ((java.io.OutputStream) -> Unit)? = null, headers: Map<String, String> = emptyMap(), read: (HttpURLConnection, InputStream) -> T): T {
        var rejected: String? = null
        var tries = 0
        while (true) {
            val t = token(rejected)
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 20_000; c.readTimeout = 60_000
                if (method == "PATCH" && !realPatch) { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = method
                c.setRequestProperty("Authorization", "Bearer $t")
                headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
                if (body != null) {
                    c.doOutput = true
                    type?.let { c.setRequestProperty("Content-Type", it) }
                    c.setFixedLengthStreamingMode(length)
                    c.outputStream.use(body)
                }
                val code = c.responseCode
                if (code in 200..299) return c.inputStream.use { read(c, it) }
                val text = c.errorStream?.use { String(it.readBytes()) } ?: ""
                val e = runCatching { JSONObject(text).getJSONObject("error") }.getOrNull()
                val reason = e?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason") ?: ""
                if (code == 401 && rejected == null) { rejected = t; continue }
                if ((code == 429 || code >= 500 || reason == "rateLimitExceeded" || reason == "userRateLimitExceeded") && tries < 4) { Thread.sleep(1000L shl tries++); continue }
                throw DriveError(code, reason, e?.optString("message") ?: "HTTP $code")
            } finally { c.disconnect() }
        }
    }

    private fun json(method: String, url: String, body: JSONObject? = null): JSONObject {
        val b = body?.toString()?.toByteArray()
        return call(method, url, "application/json; charset=UTF-8", b?.size?.toLong() ?: 0, b?.let { x -> { o -> o.write(x) } }) { _, i -> JSONObject(String(i.readBytes()).ifBlank { "{}" }) }
    }

    private fun file(o: JSONObject) = RemoteFile(
        o.getString("id"), o.optString("name"), o.optString("md5Checksum"), o.optString("modifiedTime"),
        runCatching { Instant.parse(o.optString("createdTime")).toEpochMilli() }.getOrDefault(0L), o.optJSONObject("appProperties")?.optString("deleted") == "1",
    )

    private fun query(q: String): List<RemoteFile> {
        val out = ArrayList<RemoteFile>(); var page = ""
        do {
            val o = json("GET", "$host/drive/v3/files?q=${enc(q)}&spaces=drive&pageSize=1000&orderBy=createdTime&fields=${enc("nextPageToken,files($fields)")}" + if (page.isEmpty()) "" else "&pageToken=${enc(page)}")
            val a = o.getJSONArray("files")
            for (i in 0 until a.length()) out += file(a.getJSONObject(i))
            page = o.optString("nextPageToken")
        } while (page.isNotEmpty())
        return out
    }

    private fun folder(place: Place, title: String, state: SyncState, parent: String?): String {
        // The remembered folder first: a search can miss one made a moment ago, and the user may rename or move it.
        state.folders[place]?.let { id -> if (stat(id) != null) return id }
        val q = "mimeType='$FOLDER' and trashed=false and appProperties has { key='foldnotes' and value='${place.name}' }" + (parent?.let { " and '$it' in parents" } ?: "")
        query(q).firstOrNull()?.let { return it.id }
        val o = JSONObject().put("name", title).put("mimeType", FOLDER).put("appProperties", JSONObject().put("foldnotes", place.name))
        parent?.let { o.put("parents", org.json.JSONArray(listOf(it))) }
        return json("POST", "$host/drive/v3/files?fields=id", o).getString("id")
    }

    override fun open(state: SyncState): String {
        val root = folder(Place.ROOT, "FoldNotes", state, null)
        if (root != state.folders[Place.ROOT]) state.folders = mapOf(Place.ROOT to root)
        val notes = folder(Place.NOTES, "Poznámky", state, root)
        val media = folder(Place.MEDIA, "Obrázky a zvuk", state, root)
        ids = mapOf(Place.ROOT to root, Place.NOTES to notes, Place.MEDIA to media)
        state.folders = ids
        return root
    }

    override fun list(place: Place) = query("'${ids.getValue(place)}' in parents and trashed=false and mimeType!='$FOLDER'")

    override fun stat(id: String): RemoteFile? = try {
        json("GET", "$host/drive/v3/files/$id?fields=${enc(fields)}").let { if (it.optBoolean("trashed")) null else file(it) }
    } catch (e: DriveError) { if (e.code == 404) null else throw e }

    override fun read(id: String): ByteArray = call("GET", "$host/drive/v3/files/$id?alt=media") { _, i -> i.readBytes() }
    override fun readTo(id: String, file: File) { call("GET", "$host/drive/v3/files/$id?alt=media") { _, i -> file.outputStream().use { i.copyTo(it) } } }

    private fun multipart(method: String, url: String, meta: JSONObject, data: ByteArray): RemoteFile {
        val b = "foldnotes-7f3a9c"
        val head = "--$b\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$b\r\nContent-Type: application/json\r\n\r\n".toByteArray()
        val tail = "\r\n--$b--\r\n".toByteArray()
        return call(method, "$url?uploadType=multipart&fields=${enc(fields)}", "multipart/related; boundary=$b", (head.size + data.size + tail.size).toLong(), { o -> o.write(head); o.write(data); o.write(tail) }) { _, i -> file(JSONObject(String(i.readBytes()))) }
    }

    private fun meta(place: Place, name: String) = JSONObject().put("name", name).put("parents", org.json.JSONArray(listOf(ids.getValue(place))))

    override fun create(place: Place, name: String, data: ByteArray) = multipart("POST", "$host/upload/drive/v3/files", meta(place, name), data)

    override fun update(id: String, data: ByteArray, deleted: Boolean) =
        multipart("PATCH", "$host/upload/drive/v3/files/$id", JSONObject().put("appProperties", JSONObject().put("deleted", if (deleted) "1" else JSONObject.NULL)), data)

    /** Pictures and recordings are streamed from disk, so a long recording doesn't have to fit in memory. */
    override fun createFrom(place: Place, name: String, file: File): RemoteFile {
        val type = when (file.extension) { "jpg" -> "image/jpeg"; "png" -> "image/png"; "m4a" -> "audio/mp4"; else -> "application/octet-stream" }
        val m = meta(place, name).toString().toByteArray()
        val size = file.length()
        val session = call("POST", "$host/upload/drive/v3/files?uploadType=resumable&fields=${enc(fields)}", "application/json; charset=UTF-8", m.size.toLong(), { it.write(m) }, mapOf("X-Upload-Content-Type" to type, "X-Upload-Content-Length" to "$size")) { c, _ -> c.getHeaderField("Location") ?: throw IOException("Chýba adresa na nahratie") }
        return call("PUT", session, type, size, { o -> file.inputStream().use { it.copyTo(o) } }) { _, i -> file(JSONObject(String(i.readBytes()))) }
    }

    override fun trash(id: String) { json("PATCH", "$host/drive/v3/files/$id?fields=id", JSONObject().put("trashed", true)) }

    private companion object { const val FOLDER = "application/vnd.google-apps.folder" }
}
