@file:JvmName("MacLifecycleShim")
package androidx.lifecycle

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

open class AndroidViewModel(private val app: Application) {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Suppress("UNCHECKED_CAST") fun <T : Application> getApplication(): T = app as T
    protected open fun onCleared() {}
}
val AndroidViewModel.viewModelScope: CoroutineScope get() = scope
