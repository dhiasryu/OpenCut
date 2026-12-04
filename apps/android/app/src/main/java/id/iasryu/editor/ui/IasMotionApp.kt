package id.iasryu.editor.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import id.iasryu.editor.ui.editor.EditorScreen
import id.iasryu.editor.ui.editor.EditorViewModel
import id.iasryu.editor.ui.editor.Screen
import id.iasryu.editor.ui.export.ExportScreen
import id.iasryu.editor.ui.home.HomeScreen

@Composable
fun IasMotionApp(editor: EditorViewModel = viewModel()) {
    PauseOnStop(editor)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        editor.addVideos(it, newProject = true)
    }
    val appender = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        editor.addVideos(it, newProject = false)
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) editor.addMusic(uri)
    }
    val videoOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (editor.screen) {
            Screen.HOME -> Box {
                HomeScreen { picker.launch(videoOnly) }
                Text(editor.message, Modifier.align(Alignment.BottomCenter).padding(24.dp))
            }
            Screen.EDITOR -> {
                BackHandler { editor.open(Screen.HOME) }
                EditorScreen(
                    editor,
                    onAdd = {
                        editor.pause()
                        appender.launch(videoOnly)
                    },
                    onPickMusic = {
                        editor.pause()
                        musicPicker.launch(arrayOf("audio/*"))
                    },
                )
            }
            Screen.EXPORT -> ExportScreen(editor.project) { editor.open(Screen.EDITOR) }
        }
    }
}

@Composable
private fun PauseOnStop(editor: EditorViewModel) {
    val owner = LocalActivity.current as ComponentActivity
    DisposableEffect(owner, editor) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) editor.pause()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
