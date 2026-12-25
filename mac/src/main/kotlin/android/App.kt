@file:Suppress("unused")
package android.app

import android.content.Context

open class Application : Context()

/** The Mac window as far as the shared screens care. */
class Activity : Context() {
    val window = android.view.Window()
    fun finish() {}
}
