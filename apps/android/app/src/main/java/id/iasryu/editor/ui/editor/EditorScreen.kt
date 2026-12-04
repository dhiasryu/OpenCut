package id.iasryu.editor.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.delay

private val tools = listOf("✂" to "Potong", "▣" to "Ukuran", "⛶" to "Mengisi", "T" to "Teks", "🔊" to "Suara", "♪" to "Musik")

@Composable
fun EditorScreen(editor: EditorViewModel, onAdd: () -> Unit, onPickMusic: () -> Unit) {
    val project = editor.project
    val player = editor.player
    var tool by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(player) {
        while (true) {
            position = editor.project.offsetOf(player.currentMediaItemIndex) + player.currentPosition
            playing = player.isPlaying
            editor.syncMusic(position)
            delay(50)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { editor.open(Screen.HOME) }) { Text("‹", fontSize = 28.sp, color = Color.White) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TextButton(onClick = { tool = "Ukuran" }) { Text("${project.ratio.label} ▾", color = Color.White) }
            }
            Button(onClick = { editor.open(Screen.EXPORT) }, enabled = project.clips.isNotEmpty()) { Text("Ekspor") }
        }

        Preview(project, player, Modifier.weight(1f).fillMaxWidth())

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${time(position)} / ${time(project.totalMs)}", Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = { editor.seek(0L) }) { Text("⏮", color = Color.White) }
            TextButton(onClick = {
                if (playing) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) editor.seek(0L)
                    player.play()
                }
            }) { Text(if (playing) "⏸" else "▶", fontSize = 22.sp, color = Color.White) }
            TextButton(onClick = { editor.seek(project.totalMs - 100) }) {
                Text("⏭", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
        }

        Timeline(project, position, editor::select)

        ClipActions(editor, position, onAdd)

        tool?.let { current ->
            ToolPanel(current, editor, onPickMusic) { tool = null }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            tools.forEach { (icon, name) ->
                Column(
                    Modifier.width(72.dp).clickable { tool = if (tool == name) null else name }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val color = if (tool == name) MaterialTheme.colorScheme.primary else Color.White
                    Text(icon, fontSize = 22.sp, color = color)
                    Text(name, fontSize = 11.sp, color = color)
                }
            }
        }
    }
}
