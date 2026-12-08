package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import id.iasryu.editor.domain.audio
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.video
import id.iasryu.editor.domain.IMAGE_ROTATION_MAX
import id.iasryu.editor.domain.IMAGE_ROTATION_MIN
import id.iasryu.editor.domain.TEXT_OUTLINE_MAX
import id.iasryu.editor.domain.TEXT_ROTATION_MAX
import id.iasryu.editor.domain.TEXT_ROTATION_MIN
import id.iasryu.editor.domain.TEXT_SHADOW_MAX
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import id.iasryu.editor.domain.MIN_CLIP_MS
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.TextItem

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolPanel(tool: Tool, editor: EditorViewModel, onDone: () -> Unit) {
    val project = editor.project
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val item = project.text(editor.selectedText)
        val picture = project.image(editor.selectedImage)
        val video = project.video(editor.selectedVideo)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tool.label, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (editor.selectionLocked) Text("Terkunci", fontSize = 12.sp, color = Color.Gray)
            FilledTonalButton(
                onClick = onDone,
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(26.dp),
            ) { Text("Selesai", fontSize = 11.sp) }
        }
        // panel pengaturan bisa lebih tinggi dari sisa layar; isinya digulir, judulnya tetap
        Column(Modifier.fillMaxWidth().heightIn(max = 336.dp).verticalScroll(rememberScrollState())) {
            when (tool) {
                Tool.AUDIO -> AudioPanel(editor)
                Tool.TEXT_EDIT -> item?.let { TextEditPanel(editor, it) }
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
                    Text("Mendatar", fontSize = 12.sp)
                    Slider(it.x, { value -> editor.updateText { old -> old.copy(x = value) } })
                    Text("Tegak", fontSize = 12.sp)
                    Slider(it.y, { value -> editor.updateText { old -> old.copy(y = value) } })
                    Text("Ukuran: ${(it.size * 100).roundToInt()}%", fontSize = 12.sp)
                    Slider(it.size, { value -> editor.updateText { old -> old.copy(size = value) } }, valueRange = TEXT_SIZE_RANGE)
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
                    Text("Opasitas: ${(it.alpha * 100).roundToInt()}%", fontSize = 12.sp)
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
                                Modifier.size(36.dp).clip(CircleShape).background(Color(value))
                                    .border(
                                        if (value == background.color) 3.dp else 1.dp,
                                        if (value == background.color) MaterialTheme.colorScheme.primary else Color.Gray,
                                        CircleShape,
                                    )
                                    .clickable { editor.updateBackground { it.copy(color = value) } },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { editor.requestBackgroundImage() }) {
                            Text(if (background.hasImage) "Ganti gambar" else "Pilih gambar")
                        }
                        if (background.hasImage) {
                            TextButton(onClick = { editor.clearBackgroundImage() }) { Text("Hapus gambar") }
                        }
                    }
                    Text(
                        "Latar memenuhi layar, tidak bisa dipindah, dan ikut ke hasil ekspor. " +
                            "Video MP4 tidak menyimpan transparansi.",
                        fontSize = 11.sp, color = Color.Gray,
                    )
                }
                Tool.VIDEO_SIZE -> video?.let {
                    Text("Ukuran: ${(it.scale * 100).roundToInt()}%", fontSize = 12.sp)
                    Slider(
                        it.scale, { value -> editor.updateVideo { old -> old.copy(scale = value) } },
                        valueRange = VIDEO_SCALE_MIN..VIDEO_SCALE_MAX,
                    )
                    Text("Opasitas: ${(it.alpha * 100).roundToInt()}%", fontSize = 12.sp)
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
}

/**
 * Panel Edit Teks. Kolom isi teks memenuhi lebar kiri-kanan, lalu di bawahnya pengaturan
 * pendukung: huruf, gaya, warna, garis tepi, dan bayangan. Semua nilai ikut ke pratinjau
 * dan hasil ekspor.
 */
@Composable
private fun TextEditPanel(editor: EditorViewModel, item: TextItem) {
    val family = when (item.font) {
        TextFont.SANS -> FontFamily.SansSerif
        TextFont.SERIF -> FontFamily.Serif
        TextFont.MONO -> FontFamily.Monospace
    }
    OutlinedTextField(
        value = item.content,
        onValueChange = { value -> editor.updateText { old -> old.copy(content = value) } },
        modifier = Modifier.fillMaxWidth(),
        textStyle = TextStyle(
            fontSize = 16.sp,
            fontFamily = family,
            fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (item.underline) TextDecoration.Underline else null,
        ),
        placeholder = { Text("Tulis teks di sini", fontSize = 14.sp) },
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(MenuCorner),
    )

    Spacer(Modifier.height(10.dp))
    MenuSectionTitle("Huruf")
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextFont.entries.forEach { font ->
            MenuChip(font.label, active = item.font == font, modifier = Modifier.weight(1f)) {
                editor.updateText { old -> old.copy(font = font) }
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    MenuSectionTitle("Gaya")
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MenuChip("Tebal", active = item.bold, modifier = Modifier.weight(1f)) {
            editor.updateText { old -> old.copy(bold = !old.bold) }
        }
        MenuChip("Miring", active = item.italic, modifier = Modifier.weight(1f)) {
            editor.updateText { old -> old.copy(italic = !old.italic) }
        }
        MenuChip("Garis", active = item.underline, modifier = Modifier.weight(1f)) {
            editor.updateText { old -> old.copy(underline = !old.underline) }
        }
    }

    Spacer(Modifier.height(10.dp))
    MenuSectionTitle("Warna teks")
    ColorRow(item.color) { value -> editor.updateText { old -> old.copy(color = value) } }

    Spacer(Modifier.height(6.dp))
    MenuSectionTitle("Garis tepi")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MenuChip(
            if (item.outline > 0f) "Aktif" else "Mati",
            active = item.outline > 0f,
            modifier = Modifier.width(92.dp),
        ) {
            editor.updateText { old -> old.copy(outline = if (old.outline > 0f) 0f else 0.04f) }
        }
        Slider(
            value = item.outline,
            onValueChange = { value -> editor.updateText { old -> old.copy(outline = value) } },
            modifier = Modifier.weight(1f).padding(start = 8.dp),
            enabled = item.outline > 0f,
            valueRange = 0f..TEXT_OUTLINE_MAX,
        )
    }
    if (item.outline > 0f) {
        ColorRow(item.outlineColor) { value -> editor.updateText { old -> old.copy(outlineColor = value) } }
    }

    Spacer(Modifier.height(6.dp))
    MenuSectionTitle("Bayangan")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MenuChip(
            if (item.shadow > 0f) "Aktif" else "Mati",
            active = item.shadow > 0f,
            modifier = Modifier.width(92.dp),
        ) {
            editor.updateText { old -> old.copy(shadow = if (old.shadow > 0f) 0f else 0.12f) }
        }
        Slider(
            value = item.shadow,
            onValueChange = { value -> editor.updateText { old -> old.copy(shadow = value) } },
            modifier = Modifier.weight(1f).padding(start = 8.dp),
            enabled = item.shadow > 0f,
            valueRange = 0f..TEXT_SHADOW_MAX,
        )
    }
    if (item.shadow > 0f) {
        ColorRow(item.shadowColor) { value -> editor.updateText { old -> old.copy(shadowColor = value) } }
    }
    Spacer(Modifier.height(6.dp))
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
                Modifier.size(36.dp).clip(CircleShape).background(Color(it))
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
