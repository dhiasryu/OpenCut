package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.audio
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.video
import id.iasryu.editor.domain.IMAGE_ROTATION_MAX
import id.iasryu.editor.domain.IMAGE_ROTATION_MIN
import id.iasryu.editor.domain.TEXT_ROTATION_MAX
import id.iasryu.editor.domain.TEXT_ROTATION_MIN
import id.iasryu.editor.domain.VIDEO_ROTATION_MAX
import id.iasryu.editor.domain.VIDEO_ROTATION_MIN
import id.iasryu.editor.domain.VIDEO_SCALE_MAX
import id.iasryu.editor.domain.VIDEO_SCALE_MIN
import id.iasryu.editor.domain.IMAGE_SCALE_MAX
import id.iasryu.editor.domain.IMAGE_SCALE_MIN
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import id.iasryu.editor.domain.Transition
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import id.iasryu.editor.domain.MIN_CLIP_MS
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.IMAGE_MAX_MS

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolPanel(tool: Tool, editor: EditorViewModel, onDone: () -> Unit) {
    val project = editor.project
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val clip0 = project.clips.getOrNull(project.selectedIndex) ?: return@Column
        val item = project.text(editor.selectedText)
        val picture = project.image(editor.selectedImage)
        val video = project.video(editor.selectedVideo)
        val single = editor.selection == Selection.CLIP
        // di menu umum, nilai hanya ditandai bila semua klip sama
        val crop = if (single) clip0.crop else project.clips.map { it.crop }.distinct().singleOrNull()
        val intro = if (single) clip0.intro else project.clips.map { it.intro }.distinct().singleOrNull()
        val outro = if (single) clip0.outro else project.clips.map { it.outro }.distinct().singleOrNull()
        val clipSetting = tool == Tool.FILL || tool == Tool.EFFECT || tool == Tool.VOLUME
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    !clipSetting -> tool.label
                    single -> "${tool.label}: klip ${project.selectedIndex + 1}"
                    else -> "${tool.label}: semua klip"
                },
                Modifier.weight(1f),
            )
            if (editor.selectionLocked) Text("Terkunci", fontSize = 12.sp, color = Color.Gray)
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
                FilterChip(crop == false, { editor.setCrop(false) }, label = { Text("Muat utuh") })
                FilterChip(crop == true, { editor.setCrop(true) }, label = { Text("Penuhi bingkai") })
            }
            Tool.VOLUME -> {
                val mixed = !single && project.clips.map { it.volume }.distinct().size > 1
                Text(
                    if (mixed) "Volume video: berbeda-beda" else "Volume video: ${(clip0.volume * 100).roundToInt()}%",
                    fontSize = 12.sp,
                )
                Slider(clip0.volume, { editor.setVideoVolume(it) })
            }
            Tool.AUDIO -> AudioPanel(editor)
            Tool.EFFECT -> {
                TransitionRow("Masuk", intro) { editor.setIntro(it) }
                TransitionRow("Keluar", outro) { editor.setOutro(it) }
            }
            Tool.TEXT_EDIT -> item?.let {
                OutlinedTextField(
                    it.content, { value -> editor.updateText { old -> old.copy(content = value) } },
                    label = { Text("Isi teks") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Tool.TEXT_COLOR -> item?.let {
                ColorRow(it.color) { value -> editor.updateText { old -> old.copy(color = value) } }
            }
            Tool.TEXT_SIZE -> item?.let {
                Text("Ukuran: ${(it.size * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.size, { value -> editor.updateText { old -> old.copy(size = value) } }, valueRange = TEXT_SIZE_RANGE)
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(
                    it.rotation, { value -> editor.updateText { old -> old.copy(rotation = value) } },
                    valueRange = TEXT_ROTATION_MIN..TEXT_ROTATION_MAX,
                )
            }
            Tool.TEXT_PLACE -> item?.let {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = "%.2f".format(it.x),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateText { old -> old.copy(x = value) } } },
                        label = { Text("X") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = "%.2f".format(it.y),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateText { old -> old.copy(y = value) } } },
                        label = { Text("Y") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(96.dp)
                        .background(Color(0xFF2A2A32), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("Geser di sini untuk memindah lapisan", color = Color.Gray, fontSize = 12.sp) }
                Text("Mendatar", fontSize = 12.sp)
                Slider(it.x, { value -> editor.updateText { old -> old.copy(x = value) } })
                Text("Tegak", fontSize = 12.sp)
                Slider(it.y, { value -> editor.updateText { old -> old.copy(y = value) } })
                Text("Ukuran: ${(it.size * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.size, { value -> editor.updateText { old -> old.copy(size = value) } }, valueRange = TEXT_SIZE_RANGE)
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(it.rotation, { value -> editor.updateText { old -> old.copy(rotation = value) } }, valueRange = TEXT_ROTATION_MIN..TEXT_ROTATION_MAX)
            }
            Tool.IMAGE_PLACE -> picture?.let {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = "%.2f".format(it.x),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateImage { old -> old.copy(x = value) } } },
                        label = { Text("X") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = "%.2f".format(it.y),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateImage { old -> old.copy(y = value) } } },
                        label = { Text("Y") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(96.dp)
                        .background(Color(0xFF2A2A32), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("Geser di sini untuk memindah lapisan", color = Color.Gray, fontSize = 12.sp) }
                Text("Mendatar", fontSize = 12.sp)
                Slider(it.x, { value -> editor.updateImage { old -> old.copy(x = value) } })
                Text("Tegak", fontSize = 12.sp)
                Slider(it.y, { value -> editor.updateImage { old -> old.copy(y = value) } })
                Text("Ukuran: ${(it.scale * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.scale, { value -> editor.updateImage { old -> old.copy(scale = value) } }, valueRange = IMAGE_SCALE_MIN..IMAGE_SCALE_MAX)
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(it.rotation, { value -> editor.updateImage { old -> old.copy(rotation = value) } }, valueRange = IMAGE_ROTATION_MIN..IMAGE_ROTATION_MAX)
            }
            Tool.IMAGE_SIZE -> picture?.let {
                Text("Ukuran: ${(it.scale * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(
                    it.scale, { value -> editor.updateImage { old -> old.copy(scale = value) } },
                    valueRange = IMAGE_SCALE_MIN..IMAGE_SCALE_MAX,
                )
                Text("Transparansi: ${(it.alpha * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.alpha, { value -> editor.updateImage { old -> old.copy(alpha = value) } })
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(
                    it.rotation, { value -> editor.updateImage { old -> old.copy(rotation = value) } },
                    valueRange = IMAGE_ROTATION_MIN..IMAGE_ROTATION_MAX,
                )
                Text("Bentuk foto", fontSize = 12.sp)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoShape.entries.forEach { shape ->
                        FilterChip(
                            it.shape == shape,
                            { editor.updateImage { old -> old.copy(shape = shape) } },
                            label = { Text(shape.label) },
                        )
                    }
                }
            }
            Tool.VIDEO_PLACE -> video?.let {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = "%.2f".format(it.x),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateVideo { old -> old.copy(x = value) } } },
                        label = { Text("X") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = "%.2f".format(it.y),
                        onValueChange = { v -> v.toFloatOrNull()?.let { value -> editor.updateVideo { old -> old.copy(y = value) } } },
                        label = { Text("Y") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(96.dp)
                        .background(Color(0xFF2A2A32), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("Geser di sini untuk memindah lapisan", color = Color.Gray, fontSize = 12.sp) }
                Text("Mendatar", fontSize = 12.sp)
                Slider(it.x, { value -> editor.updateVideo { old -> old.copy(x = value) } })
                Text("Tegak", fontSize = 12.sp)
                Slider(it.y, { value -> editor.updateVideo { old -> old.copy(y = value) } })
                Text("Mulai di berkas: ${time(it.offsetMs)}", fontSize = 12.sp)
                Slider(
                    it.offsetMs.toFloat(),
                    { value -> editor.setVideoOffsetMs(it.id, value.toLong()) },
                    valueRange = 0f..(it.sourceMs - MIN_CLIP_MS).coerceAtLeast(1L).toFloat(),
                )
                Text("Ukuran: ${(it.scale * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.scale, { value -> editor.updateVideo { old -> old.copy(scale = value) } }, valueRange = VIDEO_SCALE_MIN..VIDEO_SCALE_MAX)
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(it.rotation, { value -> editor.updateVideo { old -> old.copy(rotation = value) } }, valueRange = VIDEO_ROTATION_MIN..VIDEO_ROTATION_MAX)
            }
            Tool.BACKGROUND -> {
                val background = project.background
                Text("Warna latar", fontSize = 12.sp)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BackgroundColors.forEach { value ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(value))
                                .border(
                                    if (value == background.color) 3.dp else 1.dp,
                                    if (value == background.color) MaterialTheme.colorScheme.primary else Color.Gray,
                                    CircleShape,
                                )
                                .clickable { editor.updateBackground { it.copy(color = value) } },
                        )
                    }
                }
                // penggeser mengikuti arah opasitas: 0% = tembus pandang, 100% = penuh berwarna
                Text("Opasitas latar: ${(background.alpha * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(background.alpha, { value -> editor.updateBackground { it.copy(alpha = value) } })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { editor.requestBackgroundImage() }) {
                        Text(if (background.hasImage) "Ganti gambar" else "Pilih gambar")
                    }
                    if (background.hasImage) {
                        TextButton(onClick = { editor.clearBackgroundImage() }) { Text("Hapus gambar") }
                    }
                }
                Text(
                    "Opasitas 0% membuat latar tembus pandang (pratinjau menampilkan papan catur). " +
                        "Warna dan gambar ikut ke hasil ekspor, tetapi video MP4 tidak menyimpan transparansi, " +
                        "jadi bagian transparan tampil hitam di hasil ekspor.",
                    fontSize = 11.sp, color = Color.Gray,
                )
            }
            Tool.VIDEO_SIZE -> video?.let {
                Text("Ukuran: ${(it.scale * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(
                    it.scale, { value -> editor.updateVideo { old -> old.copy(scale = value) } },
                    valueRange = VIDEO_SCALE_MIN..VIDEO_SCALE_MAX,
                )
                Text("Transparansi: ${(it.alpha * 100).roundToInt()}%", fontSize = 12.sp)
                Slider(it.alpha, { value -> editor.updateVideo { old -> old.copy(alpha = value) } })
                Text("Putaran: ${it.rotation.roundToInt()}°", fontSize = 12.sp)
                Slider(
                    it.rotation, { value -> editor.updateVideo { old -> old.copy(rotation = value) } },
                    valueRange = VIDEO_ROTATION_MIN..VIDEO_ROTATION_MAX,
                )
            }
        }
    }
}

private val BackgroundColors = listOf(
    0xFF000000, 0xFFFFFFFF, 0xFF1C1C21, 0xFFFFC928, 0xFF3D7BD9, 0xFF2E9B7A, 0xFFCF7A3B, 0xFF8A5CC2, 0xFFFF7AB6,
).map { it.toInt() }

private val TextColors = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFFF5252, 0xFFFFC928, 0xFF4ADE80, 0xFF22D3EE, 0xFF2F7CF6, 0xFFC084FC, 0xFFFF7AB6,
).map { it.toInt() }

@Composable
private fun ColorRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextColors.forEach {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(it))
                    .border(
                        if (it == selected) 3.dp else 1.dp,
                        if (it == selected) MaterialTheme.colorScheme.primary else Color.Gray,
                        CircleShape,
                    )
                    .clickable { onSelect(it) },
            )
        }
    }
}

@Composable
private fun TransitionRow(label: String, selected: Transition?, onSelect: (Transition) -> Unit) {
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

@Composable
private fun AudioPanel(editor: EditorViewModel) {
    val audio = editor.project.audio(editor.selectedAudio) ?: return
    Text("Volume: ${(audio.volume * 100).roundToInt()}%", fontSize = 12.sp)
    Slider(audio.volume, { value -> editor.updateAudio { it.copy(volume = value) } })
    Text("Mulai dari ${time(audio.offsetMs)} pada berkas", fontSize = 12.sp)
    Slider(
        value = audio.offsetMs.toFloat(),
        onValueChange = { editor.setAudioOffset(it.toLong()) },
        valueRange = 0f..(audio.sourceMs - MIN_CLIP_MS).coerceAtLeast(1L).toFloat(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(audio.fadeIn, { editor.updateAudio { it.copy(fadeIn = !it.fadeIn) } }, label = { Text("Fade in") })
        FilterChip(audio.fadeOut, { editor.updateAudio { it.copy(fadeOut = !it.fadeOut) } }, label = { Text("Fade out") })
    }
}
