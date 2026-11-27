package com.foldnotes.app.data

import com.foldnotes.app.model.Stroke
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * On-device handwriting recognition (Google ML Kit Digital Ink, Slovak model).
 * The model (~20 MB) is downloaded once on first use; afterwards everything runs offline.
 */
class Handwriting {
    private val _status = MutableStateFlow<String?>(null)
    /** Human readable status while the model downloads or when recognition is unavailable. */
    val status: StateFlow<String?> = _status

    private val lock = Mutex()
    private var recognizer: DigitalInkRecognizer? = null

    private suspend fun ensure(): DigitalInkRecognizer? = lock.withLock {
        recognizer?.let { return it }
        return runCatching {
            val id = DigitalInkRecognitionModelIdentifier.fromLanguageTag("sk")
                ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("cs")
                ?: return null
            val model = DigitalInkRecognitionModel.builder(id).build()
            val mgr = RemoteModelManager.getInstance()
            if (mgr.isModelDownloaded(model).await() != true) {
                _status.value = "Sťahujem rozpoznávanie slovenského rukopisu…"
                mgr.download(model, DownloadConditions.Builder().build()).await()
            }
            _status.value = null
            DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build()).also { recognizer = it }
        }.getOrElse {
            _status.value = "Rozpoznávanie rukopisu sa nepodarilo pripraviť – skontroluj internet."
            null
        }
    }

    /** Starts the model download early, e.g. when the handwriting mode is switched on. */
    suspend fun prepare() { ensure() }

    /** Returns the most likely text for the strokes, or null when recognition is unavailable. */
    suspend fun recognize(strokes: List<Stroke>, preContext: String, areaW: Float, areaH: Float): String? {
        val r = ensure() ?: return null
        val ink = Ink.builder()
        for (s in strokes) {
            val b = Ink.Stroke.builder()
            for (i in 0 until s.count) b.addPoint(Ink.Point.create(s.xs[i], s.ys[i]))
            ink.addStroke(b.build())
        }
        val ctx = RecognitionContext.builder()
            .setPreContext(preContext.takeLast(20))
            .setWritingArea(WritingArea(areaW, areaH))
            .build()
        return runCatching { r.recognize(ink.build(), ctx).await().candidates.firstOrNull()?.text }.getOrNull()
    }
}
