package com.foldnotes.app.sync

import android.accounts.Account
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import com.foldnotes.app.data.Settings
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface SyncStatus {
    data object Off : SyncStatus
    data object Idle : SyncStatus
    data object Working : SyncStatus
    /** Google wants the user to allow access again. */
    data object Login : SyncStatus
    data class Failed(val why: String) : SyncStatus
}

private class NeedsLogin : IOException()

/** Decides when to sync and handles the Google account. The work itself is in [SyncEngine]. */
class DriveSync(private val app: Application, private val settings: Settings, private val local: Local, private val beforeSync: () -> Unit) {
    private val _status = MutableStateFlow<SyncStatus>(if (settings.driveAccount.value.isEmpty()) SyncStatus.Off else SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status
    /** How many notes ended up with a second version in the last run; shown to the user once. */
    val conflicts = MutableStateFlow(0)
    val state = sharedState(app)
    val on get() = settings.driveAccount.value.isNotEmpty()

    private var soon: Job? = null
    private var ticker: Job? = null
    private var queued = false

    // ---- Account ----
    private fun request(email: String) = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).setAccount(Account(email, "com.google")).build()

    /** Starts connecting; a returned screen must be shown to the user, null means it is done or [status] says what went wrong. */
    suspend fun connect(email: String): PendingIntent? = try {
        val r = Identity.getAuthorizationClient(app).authorize(request(email)).await()
        if (r.hasResolution()) r.pendingIntent else { connected(email); null }
    } catch (e: Exception) { _status.value = SyncStatus.Failed(explain(e)); null }

    fun consentResult(email: String, data: Intent?) {
        try {
            val r = Identity.getAuthorizationClient(app).getAuthorizationResultFromIntent(data)
            if (r.accessToken != null && SCOPE in r.grantedScopes.map { it.toString() }) connected(email)
            else _status.value = SyncStatus.Failed("Bez povolenia na Google Disk sa poznámky synchronizovať nedajú.")
        } catch (e: ApiException) { _status.value = SyncStatus.Failed(explain(e)) }
    }

    private fun connected(email: String) { settings.driveAccount.set(email); _status.value = SyncStatus.Idle; now() }

    /** Stops syncing on this device. Notes stay both here and in Drive. */
    fun disconnect() { soon?.cancel(); settings.driveAccount.set(""); settings.lastSync.set(0L); _status.value = SyncStatus.Off }

    /** Called on a worker thread. */
    private fun token(email: String, rejected: String?): String {
        val c = Identity.getAuthorizationClient(app)
        if (rejected != null) Tasks.await(c.clearToken(ClearTokenRequest.builder().setToken(rejected).build()))
        val r = try { Tasks.await(c.authorize(request(email))) } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
        return if (r.hasResolution()) throw NeedsLogin() else r.accessToken ?: throw NeedsLogin()
    }

    // ---- When ----
    /** Something changed; wait until the user pauses. */
    fun touch() { if (on) { soon?.cancel(); soon = scope.launch { delay(3000); now() } } }

    /** While the app is on screen, look for changes from other devices once a minute. */
    fun resume() { ticker?.cancel(); ticker = scope.launch { while (true) { now(); delay(60_000) } } }
    fun pause() { ticker?.cancel(); now() }

    fun now() {
        if (!on) return
        soon?.cancel()
        if (_status.value == SyncStatus.Working) { queued = true; return }
        _status.value = SyncStatus.Working
        val email = settings.driveAccount.value
        scope.launch {
            var end: SyncStatus = SyncStatus.Idle
            lock.withLock {
                beforeSync()
                try {
                    val r = withContext(Dispatchers.IO) { SyncEngine(DriveCloud({ token(email, it) }), local, state).run() }
                    settings.lastSync.set(System.currentTimeMillis())
                    if (r.conflicts > 0) conflicts.value = r.conflicts
                    if (r.errors > 0) end = SyncStatus.Failed("Niektoré súbory na Disku sa nedali prečítať (${r.errors}). Ostatné je zosynchronizované.")
                } catch (e: Throwable) { end = if (e is NeedsLogin) SyncStatus.Login else SyncStatus.Failed(explain(e)) }
            }
            _status.value = if (on) end else SyncStatus.Off
            if (queued) { queued = false; now() }
        }
    }

    private fun explain(e: Throwable): String = when {
        e is ApiException && e.statusCode == 16 -> "Pripojenie si zrušil."
        e is ApiException && e.statusCode == 7 -> OFFLINE
        e is ApiException && (e.statusCode == 10 || e.statusCode == 8) -> "Google túto apku ešte nepozná. Treba ju raz zaregistrovať v Google Cloud (kód ${e.statusCode})."
        e is ApiException -> "Prihlásenie do Googlu zlyhalo (kód ${e.statusCode})."
        e is DriveError && (e.reason == "accessNotConfigured" || "has not been used" in (e.message ?: "")) -> "V projekte Google Cloud treba ešte zapnúť Google Drive API."
        e is DriveError && e.reason == "storageQuotaExceeded" -> "Google Disk je plný."
        e is DriveError -> "Google Disk odpovedal chybou ${e.code}. Skúsim to znova neskôr."
        e is IOException -> OFFLINE
        else -> "Synchronizácia zlyhala: ${e.javaClass.simpleName}"
    }

    companion object {
        private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val OFFLINE = "Si offline. Zmeny sa odošlú, keď bude internet."
        // Shared by the whole process: a sync started by a closed window must finish before the next one begins.
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val lock = Mutex()
        private var shared: SyncState? = null
        private fun sharedState(app: Application) = shared ?: SyncState(File(app.filesDir, "sync/state.json")).also { shared = it }
    }
}
