package com.foldnotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldnotes.app.NotesViewModel
import com.foldnotes.app.Request
import kotlinx.coroutines.delay

private sealed interface Screen {
    data object All : Screen
    data class Book(val id: String, val record: Boolean = false) : Screen
    data class Settings(val back: Screen) : Screen
    data class FontEditor(val back: Screen) : Screen
    data class Study(val id: String) : Screen
}

@Composable
fun NotesApp(vm: NotesViewModel) {
    val showCoverSetting by vm.settings.showCover.collectAsState()
    val owner by vm.settings.owner.collectAsState()
    val coverColor by vm.settings.coverColor.collectAsState()
    val band by vm.settings.bandColor.collectAsState()
    val request by vm.request.collectAsState()
    val message by vm.message.collectAsState()

    // The cover is shown once per app launch (survives folding/unfolding, which doesn't recreate the activity).
    var coverOpen by rememberSaveable { mutableStateOf(!showCoverSetting) }
    var closing by remember { mutableStateOf(false) }
    var screen by remember {
        mutableStateOf<Screen>(if (showCoverSetting || vm.request.value != null) Screen.All else vm.openTarget()?.let { Screen.Book(it) } ?: Screen.All)
    }
    val activity = LocalContext.current as? android.app.Activity

    // Launcher shortcuts, reminders and things shared from other apps skip the cover.
    LaunchedEffect(request) {
        val r = request ?: return@LaunchedEffect
        vm.request.value = null
        coverOpen = true; closing = false
        vm.openBook(null)
        when (r) {
            is Request.All -> screen = Screen.All
            is Request.Open -> { val n = vm.note(r.id); if (n != null && n.trashed == 0L) screen = Screen.Book(n.id) }
            is Request.Pdf -> { screen = Screen.All; vm.importPdf(r.uri) { screen = Screen.Book(it) } }
            is Request.New -> {
                val n = vm.newNote()
                r.text?.let { vm.addText(n.id, it.take(20_000)) }
                r.images.forEach { vm.addImage(n.id, it) }
                screen = Screen.Book(n.id, r.record)
            }
        }
    }
    LaunchedEffect(message) { if (message != null) { delay(3500); vm.message.value = null } }

    Box(Modifier.fillMaxSize().background(C.Desk)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen",
        ) { s ->
            when (s) {
                is Screen.All -> AllNotesScreen(
                    vm,
                    onOpen = { id, folder -> vm.openBook(folder); screen = Screen.Book(id) },
                    onNew = { paper, folder -> vm.openBook(folder); screen = Screen.Book(vm.newNote(paper).id) },
                    onSettings = { screen = Screen.Settings(Screen.All) },
                    onClose = { if (showCoverSetting) { closing = true; coverOpen = false } else activity?.finish() },
                )
                is Screen.Book -> BookScreen(
                    vm, startId = s.id,
                    onAllNotes = { screen = Screen.All },
                    onEditFont = { screen = Screen.FontEditor(Screen.Book(vm.settings.lastNoteId ?: s.id)) },
                    onSettings = { screen = Screen.Settings(Screen.Book(vm.settings.lastNoteId ?: s.id)) },
                    onStudy = { screen = Screen.Study(it) },
                    startRecording = s.record,
                )
                is Screen.Settings -> SettingsScreen(vm, onBack = { screen = s.back }, onEditFont = { screen = Screen.FontEditor(s) })
                is Screen.FontEditor -> FontEditorScreen(vm, onDone = { screen = s.back })
                is Screen.Study -> StudyScreen(vm, s.id, onBack = { screen = Screen.Book(s.id) })
            }
        }
        if (!coverOpen) {
            BackHandler { activity?.finish() }
            CoverScreen(owner, coverColor, band, closing) {
                closing = false
                coverOpen = true
                screen = vm.openTarget()?.let { Screen.Book(it) } ?: Screen.All
            }
        }
        message?.let {
            Box(
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 78.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Color(0xF21C1D21)).padding(horizontal = 18.dp, vertical = 12.dp)
            ) { Text(it, color = Color.White, fontSize = 14.sp) }
        }
    }
}
