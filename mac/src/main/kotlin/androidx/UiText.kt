@file:JvmName("MacTextShim")
@file:Suppress("FunctionName", "UNUSED_PARAMETER")
package androidx.compose.ui.text

/** Extra font padding exists only on Android. */
fun PlatformTextStyle(includeFontPadding: Boolean): PlatformTextStyle? = null
