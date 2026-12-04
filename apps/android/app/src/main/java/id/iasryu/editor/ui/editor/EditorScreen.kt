package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import id.iasryu.editor.R
import id.iasryu.editor.domain.AspectRatio
import kotlinx.coroutines.delay

internal val PanelColor = Color(0xFF1C1C21)

@Composable
fun EditorScreen(editor: EditorViewModel, onAdd: () -> Unit, onPickMusic: () -> Unit) {
    val project = editor.project
    val player = editor.player
    var tool by remember { mutableStateOf<Tool?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(player) {
        while (true) {
            position = editor.project.offsetOf(player.currentMediaItemIndex) + player.currentPosition
            playing = player.isPlaying
            editor.syncMusic(position)
            delay(33)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(editor)
        Preview(project, player, position, Modifier.weight(1f).fillMaxWidth())

        Column(Modifier.fillMaxWidth().background(PanelColor)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Text(
                    "${time(position)} / ${time(project.totalMs)}",
                    Modifier.align(Alignment.CenterStart),
                    fontSize = 12.sp,
                )
                Row(Modifier.align(Alignment.Center)) {
                    ControlButton(R.drawable.ic_start, "Ke awal") { editor.seek(0L) }
                    ControlButton(if (playing) R.drawable.ic_pause else R.drawable.ic_play, "Putar atau jeda") {
                        if (playing) editor.pause() else {
                            if (player.playbackState == Player.STATE_ENDED) editor.seek(0L)
                            player.play()
                        }
                    }
                    ControlButton(R.drawable.ic_end, "Ke akhir") { editor.seek(project.totalMs - 100) }
                }
            }

            Timeline(editor, position, onAdd, onPickMusic) { tool = Tool.TEXT }

            val current = tool
            if (current != null) {
                ToolPanel(current, editor, onPickMusic) { tool = null }
            }
            Toolbar(editor, position, tool, onAdd) { tool = if (tool == it) null else it }
        }
    }
}

@Composable
private fun TopBar(editor: EditorViewModel) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        IconButton(onClick = { editor.open(Screen.HOME) }, Modifier.align(Alignment.CenterStart)) {
            Icon(painterResource(R.drawable.ic_back), "Kembali")
        }
        Box(Modifier.align(Alignment.Center)) {
            TextButton(onClick = { menu = true }) {
                Icon(painterResource(R.drawable.ic_ratio), null, Modifier.size(18.dp), tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("${editor.project.ratio.label} ▾", color = Color.White)
            }
            DropdownMenu(menu, { menu = false }) {
                AspectRatio.entries.forEach {
                    DropdownMenuItem({ Text(it.label) }, { editor.setRatio(it); menu = false })
                }
            }
        }
        FilledIconButton(
            onClick = { editor.open(Screen.EXPORT) },
            modifier = Modifier.align(Alignment.CenterEnd),
            shape = RoundedCornerShape(8.dp),
        ) { Icon(painterResource(R.drawable.ic_export), "Ekspor") }
    }
}

@Composable
private fun ControlButton(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick) { Icon(painterResource(icon), label, tint = Color.White) }
}
