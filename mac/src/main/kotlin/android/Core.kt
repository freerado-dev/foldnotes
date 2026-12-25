// Stand-ins for the few Android classes the shared code touches. Only what is really used.
@file:Suppress("UNUSED_PARAMETER", "unused")
package android.content

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

object AppDirs {
    private val home = File(System.getProperty("user.home"))
    val mac = System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    private val test = System.getenv("FOLDNOTES_HOME")?.let { File(it) }
    val data: File = (test ?: if (mac) File(home, "Library/Application Support/FoldNotes") else File(home, ".foldnotes")).apply { mkdirs() }
    val cache: File = (if (mac && test == null) File(home, "Library/Caches/FoldNotes") else File(data, "cache")).apply { mkdirs() }
}

open class Context {
    val filesDir: File get() = AppDirs.data
    val cacheDir: File get() = AppDirs.cache
    val packageName = "com.foldnotes.mac"
    val packageManager = android.content.pm.PackageManager()
    val contentResolver = ContentResolver()
    val resources = Resources()
    fun getSharedPreferences(name: String, mode: Int = 0) = SharedPreferences.of(name)
    fun checkSelfPermission(p: String) = if (p == android.Manifest.permission.ACCESS_COARSE_LOCATION) -1 else 0
    fun <T> getSystemService(c: Class<T>): T? = null

    companion object { const val MODE_PRIVATE = 0 }
}

class Resources { fun getFont(id: Int): android.graphics.Typeface = android.graphics.Typeface.resource(com.foldnotes.app.R.file(id)) }

class ContentResolver {
    fun openInputStream(u: Uri): InputStream? = u.file.inputStream()
    fun openOutputStream(u: Uri, mode: String = "w"): OutputStream? = u.file.outputStream()
    fun query(u: Uri, a: Array<String>?, b: String?, c: Array<String>?, d: String?): Cursor? = Cursor(u.file.name)
}
class Cursor(private val name: String) : java.io.Closeable { fun moveToFirst() = true; fun getString(i: Int): String = name; override fun close() {} }

class Intent(val action: String? = null) {
    private val extras = HashMap<String, Any?>()
    fun putExtra(k: String, v: String) = also { extras[k] = v }
    fun getStringArrayListExtra(k: String): ArrayList<String>? = null
}

/** Key/value store in one JSON file per name. */
class SharedPreferences private constructor(private val file: File) {
    private val map = ConcurrentHashMap<String, Any>()

    init {
        runCatching {
            val o = JSONObject(file.readText())
            for (k in o.keys()) o.getJSONObject(k).let { v ->
                map[k] = when (v.getString("t")) {
                    "b" -> v.getBoolean("v"); "i" -> v.getInt("v"); "l" -> v.getLong("v")
                    "set" -> v.getJSONArray("v").let { a -> (0 until a.length()).mapTo(HashSet()) { a.getString(it) } }
                    else -> v.getString("v")
                }
            }
        }
    }

    fun getString(k: String, d: String?): String? = map[k] as? String ?: d
    fun getBoolean(k: String, d: Boolean) = map[k] as? Boolean ?: d
    fun getInt(k: String, d: Int) = (map[k] as? Number)?.toInt() ?: d
    fun getLong(k: String, d: Long) = (map[k] as? Number)?.toLong() ?: d
    @Suppress("UNCHECKED_CAST") fun getStringSet(k: String, d: Set<String>?): Set<String>? = map[k] as? Set<String> ?: d
    fun contains(k: String) = map.containsKey(k)

    @Synchronized private fun save() {
        val o = JSONObject()
        for ((k, v) in map) o.put(k, when (v) {
            is Boolean -> JSONObject().put("t", "b").put("v", v)
            is Int -> JSONObject().put("t", "i").put("v", v)
            is Long -> JSONObject().put("t", "l").put("v", v)
            is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }))
            else -> JSONObject().put("t", "s").put("v", v.toString())
        })
        file.parentFile.mkdirs()
        val tmp = File(file.path + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(file)
    }

    fun edit() = Editor()
    inner class Editor {
        private val c = LinkedHashMap<String, Any?>()
        fun putString(k: String, v: String?) = also { c[k] = v }
        fun putBoolean(k: String, v: Boolean) = also { c[k] = v }
        fun putInt(k: String, v: Int) = also { c[k] = v }
        fun putLong(k: String, v: Long) = also { c[k] = v }
        fun putStringSet(k: String, v: Set<String>?) = also { c[k] = v?.toHashSet() }
        fun apply() { for ((k, v) in c) if (v == null) map.remove(k) else map[k] = v; save() }
    }

    companion object {
        private val open = ConcurrentHashMap<String, SharedPreferences>()
        fun of(name: String) = open.getOrPut(name) { SharedPreferences(File(AppDirs.data, "prefs/$name.json")) }
    }
}
