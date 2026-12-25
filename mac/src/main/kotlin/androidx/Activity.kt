@file:JvmName("MacActivityShim")
@file:Suppress("UNUSED_PARAMETER")
package androidx.activity.compose

import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Esc does what the back gesture does on the phone; the last enabled handler wins. */
object BackStack {
    private class H(var run: () -> Unit)
    private val list = ArrayList<H>()
    fun back(): Boolean { val h = list.lastOrNull() ?: return false; h.run(); return true }

    @Composable fun Handler(enabled: Boolean, onBack: () -> Unit) {
        val now = rememberUpdatedState(onBack)
        DisposableEffect(enabled) { val h = H { now.value() }; if (enabled) list += h; onDispose { list -= h } }
    }
}

@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) = BackStack.Handler(enabled, onBack)

class Launcher<I>(private val run: (I) -> Unit) { fun launch(i: I) = run(i) }

@Composable fun <I, O> rememberLauncherForActivityResult(contract: ActivityResultContract<I, O>, onResult: (O) -> Unit): Launcher<I> {
    val now = rememberUpdatedState(onResult)
    return remember { Launcher { i -> now.value(contract.ask(i)) } }
}
