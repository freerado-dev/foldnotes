@file:Suppress("UNUSED_PARAMETER")
package androidx.core.view

import android.view.View
import android.view.Window

class WindowInsetsControllerCompat {
    var systemBarsBehavior = 0
    var isAppearanceLightStatusBars = false
    fun show(t: Int) {}
    fun hide(t: Int) {}
    companion object { const val BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE = 2 }
}
object WindowCompat { fun getInsetsController(w: Window, v: View) = WindowInsetsControllerCompat() }
class WindowInsetsCompat { object Type { fun systemBars() = 1 } }
