package com.foldnotes.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.foldnotes.app.data.AppLock
import com.foldnotes.app.data.Reminders
import com.foldnotes.app.ui.C
import com.foldnotes.app.ui.FoldNotesTheme
import com.foldnotes.app.ui.LockedScreen
import com.foldnotes.app.ui.NotesApp

class MainActivity : ComponentActivity() {
    private val vm: NotesViewModel by viewModels()
    private var lockedNow by mutableStateOf(false)
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lockedNow = vm.settings.appLock.value && AppLock.available(this)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val theme by vm.settings.theme.flow.collectAsState()
            val accent by vm.settings.accent.flow.collectAsState()
            val hide by vm.settings.hideRecents.flow.collectAsState()
            val awake by vm.settings.keepAwake.flow.collectAsState()
            val rec by vm.audio.recording.collectAsState()
            val system = isSystemInDarkTheme()
            val dark = when (theme) { 1 -> false; 2 -> true; else -> system }
            SideEffect { C.dark = dark; C.accent = accent }
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            LaunchedEffect(hide) { if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
            val on = awake || rec != null
            LaunchedEffect(on) { if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            FoldNotesTheme {
                if (lockedNow) LockedScreen("FoldNotes je zamknutý") { AppLock.ask(this, "Odomknúť FoldNotes") { lockedNow = false } }
                else NotesApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handle(intent) }

    override fun onStart() {
        super.onStart()
        vm.drive.resume()
        // Short trips away (choosing a photo, sharing) don't lock the notebook.
        if (vm.settings.appLock.value && leftAt != 0L && SystemClock.elapsedRealtime() - leftAt > 60_000 && AppLock.available(this)) lockedNow = true
    }

    override fun onStop() {
        super.onStop()
        leftAt = SystemClock.elapsedRealtime()
        // Android mutes the microphone of apps in the background, so finish the recording cleanly.
        if (!isChangingConfigurations) vm.stopRecording()
        vm.flush()
        vm.drive.pause()
    }

    private fun handle(i: Intent) {
        fun uri() = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
        vm.request.value = when (i.action) {
            "com.foldnotes.app.NEW" -> Request.New()
            "com.foldnotes.app.RECORD" -> Request.New(record = true)
            "com.foldnotes.app.ALL" -> Request.All
            "com.foldnotes.app.OPEN" -> i.getStringExtra(Reminders.EXTRA_NOTE)?.let { Request.Open(it) }
            Intent.ACTION_VIEW -> i.data?.let { Request.Pdf(it) }
            Intent.ACTION_SEND -> when {
                i.type == "application/pdf" -> uri()?.let { Request.Pdf(it) }
                i.type?.startsWith("image/") == true -> uri()?.let { Request.New(images = listOf(it)) }
                else -> i.getStringExtra(Intent.EXTRA_TEXT)?.let { Request.New(text = it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { Request.New(images = it.take(20)) }
            else -> null
        }
    }
}
