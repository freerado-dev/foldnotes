@file:JvmName("MacFontShim")
@file:Suppress("FunctionName")
package androidx.compose.ui.text.font

fun Font(resId: Int): Font = androidx.compose.ui.text.platform.Font(com.foldnotes.app.R.file(resId))
fun FontFamily(t: android.graphics.Typeface): FontFamily = FontFamily(androidx.compose.ui.text.platform.Font(t.source!!))
