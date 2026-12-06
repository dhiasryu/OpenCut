package id.iasryu.editor.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import id.iasryu.editor.ui.editor.EditorScreen
import id.iasryu.editor.ui.editor.EditorViewModel
import id.iasryu.editor.ui.editor.Screen
import id.iasryu.editor.ui.export.ExportScreen
import id.iasryu.editor.ui.gallery.GalleryScreen
import id.iasryu.editor.ui.home.HomeScreen

@Composable
fun IasMotionApp(editor: EditorViewModel = viewModel()) {
    PauseOnStop(editor)

    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) editor.onAudioPicked(uri)
    }
    // pemilihan ulang berkas untuk proyek yang berkas sumbernya tidak terbaca lagi
    val relinkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        editor.relink(uris)
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (editor.screen) {
            Screen.HOME -> {
                HomeScreen(
                    projects = editor.saved,
                    message = editor.message,
                    onNew = { ratio -> editor.pendingNewRatio = ratio; editor.openGallery(newProject = true) },
                    onOpen = { editor.openProject(it) },
                    onDuplicate = { editor.duplicate(it) },
                    onDelete = { editor.delete(it) },
                )
                editor.broken?.let { item ->
                    AlertDialog(
                        onDismissRequest = { editor.dismissBroken() },
                        title = { Text("Berkas sumber tidak terbaca") },
                        text = {
                            Text(
                                "\"${item.name}\" tidak bisa dibuka karena berkas videonya tidak lagi bisa diakses. " +
                                    "Pilih berkas yang sama; susunan klip, potongan, teks, dan audio tetap."
                            )
                        },
                        confirmButton = {
                            TextButton({ relinkPicker.launch(arrayOf("video/*", "image/*")) }) { Text("Pilih berkas") }
                        },
                        dismissButton = { TextButton({ editor.dismissBroken() }) { Text("Batal") } },
                    )
                }
                editor.incomplete?.let { (_, count) ->
                    AlertDialog(
                        onDismissRequest = { editor.dismissIncomplete() },
                        title = { Text("Ada berkas yang hilang") },
                        text = { Text("$count berkas tidak bisa dibaca. Buka salinan proyek tanpa berkas itu?") },
                        confirmButton = { TextButton({ editor.openIncomplete() }) { Text("Buka salinan") } },
                        dismissButton = { TextButton({ editor.dismissIncomplete() }) { Text("Batal") } },
                    )
                }
            }
            Screen.EDITOR -> {
                BackHandler { editor.open(Screen.HOME) }
                EditorScreen(
                    editor,
                    onAdd = { insert, replace ->
                        editor.openGallery(newProject = false, insert = insert, replace = replace)
                    },
                    onPickAudio = { positionMs, replaces ->
                        editor.prepareAudioPick(positionMs, replaces)
                        musicPicker.launch(arrayOf("audio/*"))
                    },
                )
            }
            Screen.GALLERY -> {
                BackHandler { editor.closeGallery() }
                GalleryScreen(onClose = { editor.closeGallery() }) {
                    editor.addVideos(it, editor.picksNewProject)
                }
                Text(editor.message, Modifier.align(Alignment.Center))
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
            if (event == Lifecycle.Event.ON_STOP) {
                editor.pause()
                editor.save()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
