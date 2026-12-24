package com.foldnotes.app.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.foldnotes.app.model.AudioClip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class Recording(val noteId: String, val file: String, val start: Long, val elapsed: Long = 0, val level: Float = 0f)
data class Playback(val noteId: String, val clip: AudioClip, val position: Long, val playing: Boolean, val speed: Float) {
    /** Wall-clock moment being heard; ink drawn later than this is still "in the future". */
    val now: Long get() = clip.start + position
}

/** Records sound and plays it back; the playback position drives the ink replay on the page. */
class Audio(private val ctx: Context, private val media: Media, private val scope: CoroutineScope) {
    private val _rec = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _rec
    private val _play = MutableStateFlow<Playback?>(null)
    val playback: StateFlow<Playback?> = _play

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var ticker: Job? = null

    fun start(noteId: String, highQuality: Boolean): Boolean {
        if (_rec.value != null) return false
        close()
        val name = "${UUID.randomUUID()}.m4a"
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(if (highQuality) 128_000 else 64_000)
            r.setOutputFile(File(media.dir, name).path)
            r.prepare(); r.start()
            recorder = r
            val t0 = System.currentTimeMillis()
            _rec.value = Recording(noteId, name, t0)
            ticker = scope.launch {
                while (true) {
                    delay(120)
                    val lvl = runCatching { r.maxAmplitude / 16000f }.getOrDefault(0f).coerceIn(0f, 1f)
                    _rec.value = _rec.value?.copy(elapsed = System.currentTimeMillis() - t0, level = lvl) ?: break
                }
            }
            true
        }.getOrElse { r.release(); media.file(name).delete(); false }
    }

    /** Ends the recording; returns the note it belongs to and the clip. */
    fun stop(): Pair<String, AudioClip>? {
        val rec = _rec.value ?: return null
        ticker?.cancel(); _rec.value = null
        val ok = runCatching { recorder?.stop() }.isSuccess
        recorder?.release(); recorder = null
        if (!ok) { media.file(rec.file).delete(); return null }
        return rec.noteId to AudioClip(rec.start, rec.file, rec.start, System.currentTimeMillis() - rec.start)
    }

    fun play(noteId: String, clip: AudioClip, from: Long = 0) {
        if (_rec.value != null) return
        val speed = _play.value?.speed ?: 1f
        close()
        runCatching {
            val p = MediaPlayer()
            player = p
            p.setDataSource(media.file(clip.file).path); p.prepare()
            p.seekTo(from, MediaPlayer.SEEK_CLOSEST)
            p.playbackParams = p.playbackParams.setSpeed(speed)
            p.start()
            p.setOnCompletionListener { _play.value = _play.value?.copy(playing = false, position = clip.duration) }
            _play.value = Playback(noteId, clip, from, true, speed)
            ticker = scope.launch {
                while (true) {
                    delay(100)
                    val s = _play.value ?: break
                    if (s.playing) _play.value = s.copy(position = runCatching { p.currentPosition.toLong() }.getOrDefault(s.position))
                }
            }
        }.onFailure { close() }
    }

    fun toggle() {
        val s = _play.value ?: return; val p = player ?: return
        runCatching {
            if (s.playing) p.pause() else {
                if (s.position >= s.clip.duration - 150) p.seekTo(0)
                p.start(); p.playbackParams = p.playbackParams.setSpeed(s.speed)
            }
            _play.value = s.copy(playing = !s.playing)
        }
    }

    fun seek(ms: Long) {
        val s = _play.value ?: return
        val t = ms.coerceIn(0, s.clip.duration)
        runCatching { player?.seekTo(t, MediaPlayer.SEEK_CLOSEST) }
        _play.value = s.copy(position = t)
    }

    fun nextSpeed() {
        val s = _play.value ?: return
        val v = when (s.speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> 0.75f; else -> 1f }
        if (s.playing) runCatching { player?.let { it.playbackParams = it.playbackParams.setSpeed(v) } }
        _play.value = s.copy(speed = v)
    }

    fun close() {
        if (_rec.value == null) ticker?.cancel()
        player?.release(); player = null
        _play.value = null
    }
}
