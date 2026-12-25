package com.foldnotes.app.sync

import android.app.Application
import com.foldnotes.app.data.Settings
import com.foldnotes.mac.GoogleLogin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface SyncStatus {
    data object Off : SyncStatus
    data object Idle : SyncStatus
    data object Working : SyncStatus
    data object Login : SyncStatus
    data class Failed(val why: String) : SyncStatus
}

/** Mac counterpart of the phone's DriveSync: the same engine and files, but signing in through the browser. */
class DriveSync(app: Application, private val settings: Settings, private val local: Local, private val beforeSync: () -> Unit) {
    private val _status = MutableStateFlow<SyncStatus>(if (settings.driveAccount.value.isEmpty()) SyncStatus.Off else SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status
    val conflicts = MutableStateFlow(0)
    val state = SyncState(File(app.filesDir, "sync/state.json"))
    val on get() = settings.driveAccount.value.isNotEmpty()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var soon: Job? = null
    private var ticker: Job? = null
    private var queued = false

    /** Opens the browser; the rest happens when Google sends the user back to the app. */
    fun signIn() {
        _status.value = SyncStatus.Failed("Dokonči prihlásenie v prehliadači.")
        GoogleLogin.start(settings.driveAccount.value) { r ->
            scope.launch {
                r.onSuccess { settings.driveAccount.set(it); _status.value = SyncStatus.Idle; now() }.onFailure { _status.value = SyncStatus.Failed(explain(it)) }
            }
        }
    }

    fun disconnect() {
        soon?.cancel(); GoogleLogin.forget(settings.driveAccount.value)
        settings.driveAccount.set(""); settings.lastSync.set(0L); _status.value = SyncStatus.Off
    }

    fun touch() { if (on) { soon?.cancel(); soon = scope.launch { delay(3000); now() } } }
    fun resume() { ticker?.cancel(); ticker = scope.launch { while (true) { now(); delay(60_000) } } }

    fun now() {
        if (!on) return
        soon?.cancel()
        if (_status.value == SyncStatus.Working) { queued = true; return }
        _status.value = SyncStatus.Working
        val email = settings.driveAccount.value
        scope.launch {
            beforeSync()
            val end = try {
                val r = withContext(Dispatchers.IO) { SyncEngine(DriveCloud({ GoogleLogin.token(email, it) }, realPatch = false), local, state).run() }
                settings.lastSync.set(System.currentTimeMillis())
                if (r.conflicts > 0) conflicts.value = r.conflicts
                if (r.errors > 0) SyncStatus.Failed("Niektoré súbory na Disku sa nedali prečítať (${r.errors}). Ostatné je zosynchronizované.") else SyncStatus.Idle
            } catch (e: Throwable) { if (e is GoogleLogin.Expired) SyncStatus.Login else SyncStatus.Failed(explain(e)) }
            _status.value = if (on) end else SyncStatus.Off
            if (queued) { queued = false; now() }
        }
    }

    private fun explain(e: Throwable): String = when {
        e is GoogleLogin.Refused -> e.message!!
        e is DriveError && (e.reason == "accessNotConfigured" || "has not been used" in (e.message ?: "")) -> "V projekte Google Cloud treba ešte zapnúť Google Drive API."
        e is DriveError && e.reason == "storageQuotaExceeded" -> "Google Disk je plný."
        e is DriveError -> "Google Disk odpovedal chybou ${e.code}. Skúsim to znova neskôr."
        e is IOException -> "Si offline. Zmeny sa odošlú, keď bude internet."
        else -> "Synchronizácia zlyhala: ${e.javaClass.simpleName}"
    }
}
