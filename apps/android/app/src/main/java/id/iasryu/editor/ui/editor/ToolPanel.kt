package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.MIN_CLIP_MS

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolPanel(tool: String, editor: EditorViewModel, onDone: () -> Unit) {
    val project = editor.project
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tool, Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("✓") }
        }
        when (tool) {
            "Potong" -> {
                val index = project.selectedIndex
                val clip = project.clips[index]
                // nilai sementara, diterapkan saat jari dilepas
                var range by remember(clip) {
                    mutableStateOf(clip.startMs.toFloat()..clip.endMs.toFloat())
                }
                Text(
                    "Klip ${index + 1}: ${time(range.start.toLong())} sampai ${time(range.endInclusive.toLong())}",
                    fontSize = 12.sp,
                )
                RangeSlider(
                    value = range,
                    valueRange = 0f..clip.sourceMs.toFloat(),
                    onValueChange = { if (it.endInclusive - it.start >= MIN_CLIP_MS) range = it },
                    onValueChangeFinished = {
                        editor.trim(index, range.start.toLong(), range.endInclusive.toLong())
                    },
                )
            }
            "Ukuran" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectRatio.entries.forEach {
                    FilterChip(project.ratio == it, { editor.setRatio(it) }, label = { Text(it.label) })
                }
            }
            "Mengisi" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!project.crop, { editor.setCrop(false) }, label = { Text("Muat utuh") })
                FilterChip(project.crop, { editor.setCrop(true) }, label = { Text("Penuhi bingkai") })
            }
            "Teks" -> OutlinedTextField(
                project.text, { editor.setText(it) },
                label = { Text("Teks di tengah video") },
                modifier = Modifier.fillMaxWidth(),
            )
            "Suara" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!project.mute, { editor.setMute(false) }, label = { Text("Suara asli") })
                FilterChip(project.mute, { editor.setMute(true) }, label = { Text("Bisukan") })
            }
        }
    }
}
