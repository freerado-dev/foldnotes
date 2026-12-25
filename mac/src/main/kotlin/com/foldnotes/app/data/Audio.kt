package com.foldnotes.app.data

import android.content.Context
import com.foldnotes.app.model.AudioClip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.DataOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt

data class Recording(val noteId: String, val file: String, val start: Long, val elapsed: Long = 0, val level: Float = 0f)
data class Playback(val noteId: String, val clip: AudioClip, val position: Long, val playing: Boolean, val speed: Float) {
    /** Clock time that corresponds to the playback position. */
    val now: Long get() = clip.start + position
}

/** Records and plays the same .m4a files as the phone. macOS itself (afconvert) turns them to plain sound and back. */
class Audio(ctx: Context, private val media: Media, private val scope: CoroutineScope) {
    private val _rec = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _rec
    private val _play = MutableStateFlow<Playback?>(null)
    val playback: StateFlow<Playback?> = _play

    private val tmp = File(ctx.cacheDir, "audio").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
    private val format = AudioFormat(RATE.toFloat(), 16, 1, true, false)
    private var mic: TargetDataLine? = null
    private var micThread: Thread? = null
    @Volatile private var level = 0f
    private var high = false
    private var ticker: Job? = null
    private var player: Player? = null

    fun start(noteId: String, highQuality: Boolean): Boolean {
        if (_rec.value != null) return false
        close()
        return runCatching {
            val line = AudioSystem.getTargetDataLine(format)
            line.open(format); line.start()
            mic = line; high = highQuality
            val name = "${UUID.randomUUID()}.m4a"
            val raw = File(tmp, "$name.wav")
            val t0 = System.currentTimeMillis()
            micThread = thread(name = "mic") {
                RandomAccessFile(raw, "rw").use { f ->
                    f.write(ByteArray(44))
                    val b = ByteArray(4096)
                    while (true) {
                        val n = line.read(b, 0, b.size)
                        if (n <= 0) { if (!line.isOpen || !line.isRunning) break else continue }
                        f.write(b, 0, n)
                        val s = ByteBuffer.wrap(b, 0, n).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var e = 0.0; val c = s.remaining(); while (s.hasRemaining()) s.get().toDouble().let { e += it * it }
                        level = (sqrt(e / c.coerceAtLeast(1)) / 5000).toFloat().coerceIn(0f, 1f)
                    }
                    val len = (f.length() - 44).toInt()
                    f.seek(0)
                    f.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).put("RIFF".toByteArray()).putInt(36 + len).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                        .putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(len).array())
                }
            }
            _rec.value = Recording(noteId, name, t0)
            ticker = scope.launch { while (true) { delay(120); _rec.value = _rec.value?.copy(elapsed = System.currentTimeMillis() - t0, level = level) ?: break } }
            true
        }.getOrElse { mic?.close(); mic = null; false }
    }

    fun stop(): Pair<String, AudioClip>? {
        val rec = _rec.value ?: return null
        val end = System.currentTimeMillis()
        ticker?.cancel(); _rec.value = null
        mic?.stop(); mic?.close(); mic = null
        micThread?.join(2000); micThread = null
        val raw = File(tmp, "${rec.file}.wav")
        if (raw.length() < 2000) { raw.delete(); return null }
        // Packing a long recording takes a while; the note already points to the file that is about to appear.
        val rate = if (high) "128000" else "64000"
        busy.incrementAndGet()
        thread(name = "pack") {
            try {
                val part = File(tmp, rec.file)
                if (run("afconvert", "-f", "m4af", "-d", "aac", "-b", rate, raw.path, part.path) && part.length() > 0) { part.copyTo(media.file(rec.file), overwrite = true); part.delete() ; raw.delete() }
            } finally { busy.decrementAndGet() }
        }
        return rec.noteId to AudioClip(rec.start, rec.file, rec.start, end - rec.start)
    }

    fun play(noteId: String, clip: AudioClip, from: Long = 0) {
        if (_rec.value != null) return
        val speed = _play.value?.speed ?: 1f
        close()
        _play.value = Playback(noteId, clip, from, true, speed)
        ticker = scope.launch {
            val pcm = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { load(clip.file) }.getOrNull() }
            if (pcm == null) { com.foldnotes.mac.MacBridge.say("Nahrávka sa nedá prehrať. Možno sa ešte sťahuje."); _play.value = null; return@launch }
            val p = runCatching { Player(pcm, (from * RATE / 1000).toInt(), _play.value?.speed ?: 1f) }.getOrElse { _play.value = null; return@launch }
            player = p
            if (_play.value?.playing != true) p.playing = false
            while (true) {
                delay(80)
                val s = _play.value ?: break
                if (p.ended && s.playing) _play.value = s.copy(playing = false, position = clip.duration)
                else if (s.playing) _play.value = s.copy(position = (p.pos.toLong() * 1000 / RATE).coerceAtMost(clip.duration))
            }
        }
    }

    fun toggle() {
        val s = _play.value ?: return; val p = player ?: return
        if (s.playing) p.playing = false else { if (p.ended || s.position >= s.clip.duration - 150) p.seek(0); p.playing = true }
        _play.value = s.copy(playing = !s.playing)
    }

    fun seek(ms: Long) {
        val s = _play.value ?: return
        val t = ms.coerceIn(0, s.clip.duration)
        player?.seek((t * RATE / 1000).toInt())
        _play.value = s.copy(position = t)
    }

    fun nextSpeed() {
        val s = _play.value ?: return
        val v = when (s.speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> 0.75f; else -> 1f }
        player?.speed = v
        _play.value = s.copy(speed = v)
    }

    fun close() {
        if (_rec.value == null) ticker?.cancel()
        player?.close(); player = null
        _play.value = null
    }

    private fun load(name: String): ShortArray {
        val wav = File(tmp, "play.wav"); wav.delete()
        check(run("afconvert", "-f", "WAVE", "-d", "LEI16@$RATE", "-c", "1", media.file(name).path, wav.path))
        AudioSystem.getAudioInputStream(wav).use { a -> val b = a.readAllBytes(); return ShortArray(b.size / 2).also { ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) } }
    }

    private fun run(vararg c: String) = runCatching { ProcessBuilder(*c).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0 }.getOrDefault(false)

    /** Plays from memory. Other speeds keep the pitch: short overlapping pieces are placed closer together or further apart. */
    private inner class Player(private val pcm: ShortArray, from: Int, @Volatile var speed: Float) {
        @Volatile var pos = from
        @Volatile var playing = true
        @Volatile var ended = false
        @Volatile private var open = true
        private val line = AudioSystem.getSourceDataLine(format).apply { open(format, RATE / 5 * 2); start() }

        init { thread(name = "player", isDaemon = true) { loop() } }

        fun seek(p: Int) { pos = p.coerceIn(0, pcm.size); ended = false; line.flush() }
        fun close() { open = false; line.stop(); line.flush(); line.close() }

        private fun loop() {
            val win = RATE / 25; val half = win / 2; val reach = RATE / 120
            val out = ByteArray(half * 2)
            var tail = FloatArray(half); var expected = -1
            while (open) {
                if (!playing || ended) { Thread.sleep(20); expected = -1; tail = FloatArray(half); continue }
                val p0 = pos
                if (p0 + win + reach >= pcm.size) { line.drain(); if (pos == p0) ended = true; continue }
                val sp = speed
                var at = p0
                if (sp != 1f && expected in reach until pcm.size - win - reach) {
                    // Look around for the piece that continues the last one best.
                    var best = Long.MIN_VALUE
                    for (q in (p0 - reach).coerceAtLeast(0)..(p0 + reach) step 4) {
                        var c = 0L; var i = 0
                        while (i < half) { c += pcm[q + i].toLong() * pcm[expected + i]; i += 6 }
                        if (c > best) { best = c; at = q }
                    }
                }
                for (i in 0 until half) {
                    val f = i.toFloat() / half
                    val v = if (sp == 1f && expected == p0) pcm[at + i].toFloat() else tail[i] * (1 - f) + pcm[at + i] * f
                    val s = v.toInt().coerceIn(-32768, 32767)
                    out[2 * i] = s.toByte(); out[2 * i + 1] = (s shr 8).toByte()
                    tail[i] = pcm[at + half + i].toFloat()
                }
                expected = at + half
                runCatching { line.write(out, 0, out.size) }
                if (pos == p0) pos = p0 + (half * sp).toInt() else expected = -1
            }
        }
    }

    companion object {
        private const val RATE = 44100
        /** Recordings still being packed; the app waits for them before it quits. */
        val busy = AtomicInteger()
    }
}
