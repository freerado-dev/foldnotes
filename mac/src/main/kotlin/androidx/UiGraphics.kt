@file:JvmName("MacGraphicsShim")
package androidx.compose.ui.graphics

fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = sk.asComposeImageBitmap()
