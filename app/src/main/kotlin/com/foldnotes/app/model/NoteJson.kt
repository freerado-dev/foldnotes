package com.foldnotes.app.model

import org.json.JSONArray
import org.json.JSONObject

object NoteJson {
    fun toJson(n: Note): JSONObject = JSONObject().apply {
        put("v", 1)
        put("id", n.id)
        put("created", n.created)
        put("updated", n.updated)
        put("paper", n.paper.name)
        put("pageColor", n.pageColor)
        put("font", n.fontId)
        put("textSize", n.textSize.name)
        put("ink", n.inkColor)
        n.lat?.let { put("lat", it) }
        n.lon?.let { put("lon", it) }
        if (n.name.isNotEmpty()) put("name", n.name)
        if (n.folder.isNotEmpty()) put("folder", n.folder)
        if (n.tags.isNotEmpty()) put("tags", JSONArray(n.tags))
        if (n.starred) put("star", true)
        if (n.locked) put("lock", true)
        if (n.marked) put("mark", true)
        if (n.markColor != 0) put("markColor", n.markColor)
        if (n.markName.isNotEmpty()) put("markName", n.markName)
        if (n.trashed != 0L) put("trash", n.trashed)
        if (n.background.isNotEmpty()) put("bg", n.background).put("bgRatio", n.backgroundRatio.toDouble())
        if (n.reminder != 0L) put("remind", n.reminder)
        if (n.minHeight != 0f) put("minH", n.minHeight.toDouble())
        if (n.inkText.isNotEmpty()) put("inkText", n.inkText)
        if (n.items.isNotEmpty()) put("items", JSONArray().apply {
            n.items.forEach { i ->
                put(JSONObject().put("id", i.id).put("k", i.kind.name).put("x", i.x.toDouble()).put("y", i.y.toDouble())
                    .put("w", i.w.toDouble()).put("h", i.h.toDouble()).put("d", i.data).put("c", i.color))
            }
        })
        if (n.audio.isNotEmpty()) put("audio", JSONArray().apply {
            n.audio.forEach { a -> put(JSONObject().put("id", a.id).put("f", a.file).put("s", a.start).put("d", a.duration)) }
        })
        put("texts", JSONArray().apply {
            n.texts.forEach { t ->
                put(JSONObject().put("id", t.id).put("x", t.x.toDouble()).put("y", t.y.toDouble()).put("w", t.w.toDouble()).put("t", t.text))
            }
        })
        put("strokes", JSONArray().apply { n.strokes.forEach { put(strokeToJson(it)) } })
    }

    fun strokeToJson(s: Stroke): JSONObject = JSONObject().apply {
        put("tool", s.tool.name)
        put("c", s.color)
        put("s", s.size.toDouble())
        put("x", floats(s.xs, 10f))
        put("y", floats(s.ys, 10f))
        put("p", floats(s.ps, 100f))
        if (s.t != 0L) put("t", s.t)
        if (s.style != 0) put("st", s.style)
    }

    /** Compact: numbers as a space separated string with fixed precision. */
    private fun floats(a: FloatArray, mul: Float): String {
        val sb = StringBuilder(a.size * 5)
        for (i in a.indices) { if (i > 0) sb.append(' '); sb.append(Math.round(a[i] * mul)) }
        return sb.toString()
    }

    private fun parseFloats(s: String, mul: Float): FloatArray {
        if (s.isBlank()) return FloatArray(0)
        val parts = s.split(' ')
        return FloatArray(parts.size) { (parts[it].toIntOrNull() ?: 0) / mul }
    }

    fun strokeFromJson(o: JSONObject): Stroke? {
        val tool = runCatching { Tool.valueOf(o.getString("tool")) }.getOrNull() ?: return null
        val xs = parseFloats(o.optString("x"), 10f)
        val ys = parseFloats(o.optString("y"), 10f)
        var ps = parseFloats(o.optString("p"), 100f)
        if (xs.isEmpty() || xs.size != ys.size) return null
        if (ps.size != xs.size) ps = FloatArray(xs.size) { 0.6f }
        return Stroke(tool, o.optInt("c"), o.optDouble("s", 4.0).toFloat(), xs, ys, ps, o.optLong("t"), o.optInt("st"))
    }

    fun fromJson(o: JSONObject): Note {
        val texts = o.optJSONArray("texts") ?: JSONArray()
        val strokes = o.optJSONArray("strokes") ?: JSONArray()
        return Note(
            id = o.getString("id"),
            created = o.optLong("created"),
            updated = o.optLong("updated"),
            paper = runCatching { Paper.valueOf(o.optString("paper")) }.getOrDefault(Paper.LINED),
            pageColor = o.optInt("pageColor", 0xFFFBF8F1.toInt()),
            fontId = o.optString("font", "caveat"),
            textSize = runCatching { TextSize.valueOf(o.optString("textSize")) }.getOrDefault(TextSize.MEDIUM),
            inkColor = o.optInt("ink", 0xFF1F2A44.toInt()),
            texts = (0 until texts.length()).map { i ->
                val t = texts.getJSONObject(i)
                TextBlock(t.optLong("id"), t.optDouble("x").toFloat(), t.optDouble("y").toFloat(), t.optDouble("w", 800.0).toFloat(), t.optString("t"))
            },
            strokes = (0 until strokes.length()).mapNotNull { strokeFromJson(strokes.getJSONObject(it)) },
            lat = if (o.has("lat")) o.optDouble("lat") else null,
            lon = if (o.has("lon")) o.optDouble("lon") else null,
            name = o.optString("name"),
            folder = o.optString("folder"),
            tags = o.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
            starred = o.optBoolean("star"),
            locked = o.optBoolean("lock"),
            trashed = o.optLong("trash"),
            items = o.optJSONArray("items")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val t = a.getJSONObject(i)
                    val kind = runCatching { ItemKind.valueOf(t.optString("k")) }.getOrNull() ?: return@mapNotNull null
                    PageItem(t.optLong("id"), kind, t.optDouble("x").toFloat(), t.optDouble("y").toFloat(), t.optDouble("w", 100.0).toFloat(), t.optDouble("h", 100.0).toFloat(), t.optString("d"), t.optInt("c"))
                }
            } ?: emptyList(),
            audio = o.optJSONArray("audio")?.let { a ->
                (0 until a.length()).map { i -> a.getJSONObject(i).let { AudioClip(it.optLong("id"), it.optString("f"), it.optLong("s"), it.optLong("d")) } }
            } ?: emptyList(),
            background = o.optString("bg"),
            backgroundRatio = o.optDouble("bgRatio", 1.5).toFloat(),
            reminder = o.optLong("remind"),
            minHeight = o.optDouble("minH", 0.0).toFloat(),
            inkText = o.optString("inkText"),
            marked = o.optBoolean("mark"),
            markColor = o.optInt("markColor"),
            markName = o.optString("markName"),
        )
    }
}
