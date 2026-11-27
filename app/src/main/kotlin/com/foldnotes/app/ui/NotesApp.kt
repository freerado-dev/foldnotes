package com.foldnotes.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.foldnotes.app.NotesViewModel

private sealed interface Screen {
    data object All : Screen
    data class Book(val id: String) : Screen
    data object Settings : Screen
    data class FontEditor(val back: Screen) : Screen
}

@Composable
fun NotesApp(vm: NotesViewModel) {
    val showCoverSetting by vm.settings.showCover.collectAsState()
    val owner by vm.settings.owner.collectAsState()
    val coverColor by vm.settings.coverColor.collectAsState()
    val band by vm.settings.bandColor.collectAsState()

    // The cover is shown once per app launch (survives folding/unfolding, which doesn't recreate the activity).
    var coverOpen by rememberSaveable { mutableStateOf(!showCoverSetting) }
    var closing by remember { mutableStateOf(false) }
    var screen by remember {
        mutableStateOf<Screen>(if (showCoverSetting) Screen.All else vm.openTarget()?.let { Screen.Book(it) } ?: Screen.All)
    }
    val activity = LocalContext.current as? android.app.Activity

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen",
        ) { s ->
            when (s) {
                is Screen.All -> AllNotesScreen(
                    vm,
                    onOpen = { screen = Screen.Book(it) },
                    onNew = { screen = Screen.Book(vm.newNote().id) },
                    onSettings = { screen = Screen.Settings },
                    onClose = { if (showCoverSetting) { closing = true; coverOpen = false } else activity?.finish() },
                )
                is Screen.Book -> BookScreen(
                    vm, startId = s.id,
                    onAllNotes = { screen = Screen.All },
                    onEditFont = { screen = Screen.FontEditor(Screen.Book(vm.settings.lastNoteId ?: s.id)) },
                )
                is Screen.Settings -> SettingsScreen(vm, onBack = { screen = Screen.All }, onEditFont = { screen = Screen.FontEditor(Screen.Settings) })
                is Screen.FontEditor -> FontEditorScreen(vm, onDone = { screen = s.back })
            }
        }
        if (!coverOpen) {
            androidx.activity.compose.BackHandler { activity?.finish() }
            CoverScreen(owner, coverColor, band, closing) {
                closing = false
                coverOpen = true
                screen = vm.openTarget()?.let { Screen.Book(it) } ?: Screen.All
            }
        }
    }
}
