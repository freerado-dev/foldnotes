@file:Suppress("UNUSED_PARAMETER")
package com.foldnotes.app.data

import com.foldnotes.app.model.Stroke
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Google's Slovak handwriting reader exists only for phones and Apple's doesn't know Slovak, so the Mac keeps drawings as drawings. */
class Handwriting(lang: () -> String) {
    val status: StateFlow<String?> = MutableStateFlow(null)
    suspend fun prepare() {}
    suspend fun ready() = false
    suspend fun recognizeLines(s: List<Stroke>, w: Float, h: Float) = ""
    suspend fun recognize(s: List<Stroke>, before: String, w: Float, h: Float): String? = null
}
