package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.SettingGroup
import id.iasryu.editor.domain.Transition
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import id.iasryu.editor.domain.MIN_CLIP_MS
import id.iasryu.editor.domain.IMAGE_MAX_MS

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolPanel(tool: Tool, editor: EditorViewModel, onPickMusic: () -> Unit, onDone: () -> Unit) {
    val project = editor.project
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val group = when (tool) {
            Tool.FILL -> SettingGroup.FILL
            Tool.TEXT -> SettingGroup.TEXT
            Tool.VOLUME -> SettingGroup.VOLUME
            Tool.EFFECT -> SettingGroup.EFFECT
            else -> null
        }
        val clip0 = project.clips.getOrNull(project.selectedIndex) ?: return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (group != null) "${tool.label}: klip ${project.selectedIndex + 1}" else tool.label,
                Modifier.weight(1f),
            )
            if (group != null && project.clips.size > 1) {
                TextButton(onClick = { editor.applyToAll(group) }) { Text("Samakan ${tool.label.lowercase()}") }
            }
            TextButton(onClick = onDone) { Text("✓") }
        }
        when (tool) {
            Tool.TRIM -> {
                val index = project.selectedIndex
                val clip = project.clips[index]
                if (clip.isImage) {
                    var length by remember(clip) { mutableStateOf(clip.lengthMs.toFloat()) }
                    Text("Durasi foto: %.1f detik".format(length / 1000f), fontSize = 12.sp)
                    Slider(
                        value = length,
                        valueRange = MIN_CLIP_MS.toFloat()..IMAGE_MAX_MS.toFloat(),
                        onValueChange = { length = it },
                        onValueChangeFinished = { editor.trim(index, 0L, length.toLong()) },
                    )
                    return@Column
                }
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
            Tool.RATIO -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectRatio.entries.forEach {
                    FilterChip(project.ratio == it, { editor.setRatio(it) }, label = { Text(it.label) })
                }
            }
            Tool.FILL -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!clip0.crop, { editor.setCrop(false) }, label = { Text("Muat utuh") })
                FilterChip(clip0.crop, { editor.setCrop(true) }, label = { Text("Penuhi bingkai") })
            }
            Tool.TEXT -> OutlinedTextField(
                clip0.text, { editor.setText(it) },
                label = { Text("Teks di tengah video") },
                modifier = Modifier.fillMaxWidth(),
            )
            Tool.VOLUME -> {
                Text("Volume video: ${(clip0.volume * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(clip0.volume, { editor.setVideoVolume(it) })
            }
            Tool.MUSIC -> MusicPanel(editor, onPickMusic)
            Tool.EFFECT -> {
                TransitionRow("Masuk", clip0.intro) { editor.setIntro(it) }
                TransitionRow("Keluar", clip0.outro) { editor.setOutro(it) }
            }
        }
    }
}

@Composable
private fun TransitionRow(label: String, selected: Transition, onSelect: (Transition) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(52.dp), fontSize = 12.sp)
        Transition.entries.forEach {
            FilterChip(it == selected, { onSelect(it) }, label = { Text(it.label) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicPanel(editor: EditorViewModel, onPickMusic: () -> Unit) {
    val music = editor.project.music
    Row {
        TextButton(onClick = onPickMusic) { Text(if (music == null) "Pilih musik" else "Ganti musik") }
        if (music != null) TextButton(onClick = { editor.updateMusic(null) }) { Text("Hapus musik") }
    }
    if (music == null) return

    Text("Volume musik: ${(music.volume * 100).roundToInt()}%", fontSize = 12.sp)
    Slider(music.volume, { editor.updateMusic(music.copy(volume = it)) })
    Text("Musik mulai dari ${time(music.startMs)}", fontSize = 12.sp)
    Slider(
        value = music.startMs.toFloat(),
        onValueChange = { editor.updateMusic(music.copy(startMs = it.toLong())) },
        valueRange = 0f..(music.sourceMs - MIN_CLIP_MS).coerceAtLeast(1L).toFloat(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(music.fadeIn, { editor.updateMusic(music.copy(fadeIn = !music.fadeIn)) }, label = { Text("Fade in") })
        FilterChip(music.fadeOut, { editor.updateMusic(music.copy(fadeOut = !music.fadeOut)) }, label = { Text("Fade out") })
    }
}
