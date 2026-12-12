package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.border
import id.iasryu.editor.R
import id.iasryu.editor.domain.canSplitAudio
import id.iasryu.editor.domain.canSplitImage
import id.iasryu.editor.domain.canSplitText
import id.iasryu.editor.domain.canSplitVideo

/** Panel pengaturan yang bisa dibuka dari menu bawah. */
internal enum class Tool(val label: String, val icon: Int) {
    AUDIO("Atur", R.drawable.ic_volume),
    TEXT_EDIT("Edit teks", R.drawable.ic_text),
    TEXT_COLOR("Warna", R.drawable.ic_effect),
    TEXT_SIZE("Ukuran", R.drawable.ic_fill),
    TEXT_PLACE("Posisi", R.drawable.ic_ratio),
    IMAGE_PLACE("Posisi", R.drawable.ic_ratio),
    IMAGE_SIZE("Ukuran", R.drawable.ic_fill),
    VIDEO_PLACE("Posisi", R.drawable.ic_ratio),
    VIDEO_SIZE("Ukuran", R.drawable.ic_fill),
    BACKGROUND("Latar", R.drawable.ic_background),
    EFFECT("Efek", R.drawable.ic_effect),
}

/** Tinggi semua tombol menu bar, dari baris atas sampai baris bawah. */
private val BarButtonHeight = MenuButtonHeight

/** Menu bawah mengikuti objek yang dipilih. */
@Composable
internal fun Toolbar(editor: EditorViewModel, position: () -> Long, onPickAudio: (Long, Long?) -> Unit) {
    key(editor.selection) {
        Column(
            Modifier.fillMaxWidth().background(PanelColor).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (editor.selection) {
                Selection.NONE -> BackgroundItem(editor)
                Selection.TEXT -> TextToolbar(editor, position)
                Selection.AUDIO -> AudioToolbar(editor, position, onPickAudio)
                Selection.IMAGE -> MediaToolbar(editor, position, isVideo = false)
                Selection.VIDEO -> MediaToolbar(editor, position, isVideo = true)
            }
        }
    }
}

@Composable
private fun BackgroundItem(editor: EditorViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Item("Latar", R.drawable.ic_background, active = editor.tool == Tool.BACKGROUND) {
            editor.toggleTool(Tool.BACKGROUND)
        }
    }
}

/** Tombol baris atas; tingginya sama dengan tombol baris bawah. */
@Composable
private fun BarButton(
    icon: Int,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.height(BarButtonHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceSoft)
            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp),
            tint = if (enabled) Color.White else Color(0xFF66666E))
    }
}

/** Tombol besar dengan label (baris tengah/bawah). */
@Composable
private fun RowScope.LargeButton(label: String, icon: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f)
            .height(BarButtonHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceSoft)
            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp),
            tint = if (enabled) Color.White else Color(0xFF66666E))
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = if (enabled) Color.White else Color(0xFF66666E),
            maxLines = 1, fontWeight = FontWeight.Normal, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun MediaToolbar(editor: EditorViewModel, position: () -> Long, isVideo: Boolean) {
    val locked = editor.selectionLocked
    // Baris atas: 5 bagian sama besar, memenuhi lebar kiri-kanan
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(R.drawable.ic_speed, modifier = Modifier.weight(1f)) { /* kecepatan: placeholder */ }
        Row(Modifier.weight(3.6f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BarButton(R.drawable.ic_trim_left, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimStart(editor, position())
            }
            BarButton(R.drawable.ic_split, enabled = canSplitMedia(editor, position), modifier = Modifier.weight(1f)) {
                when (editor.selection) {
                    Selection.IMAGE -> editor.splitImage(position())
                    Selection.VIDEO -> editor.splitVideo(position())
                    else -> Unit
                }
            }
            BarButton(R.drawable.ic_trim_right, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimEnd(editor, position())
            }
        }
        if (isVideo) {
            BarButton(R.drawable.ic_volume, modifier = Modifier.weight(1f)) { editor.toggleTool(Tool.AUDIO) }
        } else {
            BarButton(R.drawable.ic_volume_off, enabled = false, modifier = Modifier.weight(1f)) { }
        }
    }
    // Baris tengah: 3 tombol besar
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeButton("Color & Fill", R.drawable.ic_fill) { /* placeholder */ }
        LargeButton("Border & Bayangan", R.drawable.ic_border) { /* placeholder */ }
        LargeButton("Blending & Opacity", R.drawable.ic_blend) {
            when (editor.selection) {
                Selection.IMAGE -> editor.toggleTool(Tool.IMAGE_SIZE)
                Selection.VIDEO -> editor.toggleTool(Tool.VIDEO_SIZE)
                else -> Unit
            }
        }
    }
    // Baris bawah: 4 tombol
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeButton("Move & Transform", R.drawable.ic_move) {
            when (editor.selection) {
                Selection.IMAGE -> editor.toggleTool(Tool.IMAGE_PLACE)
                Selection.VIDEO -> editor.toggleTool(Tool.VIDEO_PLACE)
                else -> Unit
            }
        }
        LargeButton("Edit Bentuk", R.drawable.ic_shape) {
            if (editor.selection == Selection.IMAGE) editor.toggleTool(Tool.IMAGE_SIZE)
        }
        LargeButton("Presets", R.drawable.ic_preset) { /* placeholder */ }
        LargeButton("Efek", R.drawable.ic_effect) { editor.toggleTool(Tool.EFFECT) }
    }
}

@Composable
private fun TextToolbar(editor: EditorViewModel, position: () -> Long) {
    val locked = editor.selectionLocked
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(R.drawable.ic_speed, modifier = Modifier.weight(1f)) { /* placeholder */ }
        Row(Modifier.weight(3.6f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BarButton(R.drawable.ic_trim_left, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimStart(editor, position())
            }
            BarButton(R.drawable.ic_split, enabled = canSplitText(editor, position), modifier = Modifier.weight(1f)) {
                editor.splitText(position())
            }
            BarButton(R.drawable.ic_trim_right, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimEnd(editor, position())
            }
        }
        BarButton(R.drawable.ic_volume_off, enabled = false, modifier = Modifier.weight(1f)) { }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeButton("Color & Fill", R.drawable.ic_fill) { editor.toggleTool(Tool.TEXT_COLOR) }
        LargeButton("Border & Bayangan", R.drawable.ic_border) { editor.toggleTool(Tool.TEXT_EDIT) }
        LargeButton("Blending & Opacity", R.drawable.ic_blend) { editor.toggleTool(Tool.TEXT_SIZE) }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeButton("Move & Transform", R.drawable.ic_move) { editor.toggleTool(Tool.TEXT_PLACE) }
        LargeButton("Edit Teks", R.drawable.ic_text) { editor.toggleTool(Tool.TEXT_EDIT) }
        LargeButton("Presets", R.drawable.ic_preset) { /* placeholder */ }
        LargeButton("Efek", R.drawable.ic_effect) { /* placeholder */ }
    }
}

@Composable
private fun AudioToolbar(editor: EditorViewModel, position: () -> Long, onPickAudio: (Long, Long?) -> Unit) {
    val locked = editor.selectionLocked
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(R.drawable.ic_speed, modifier = Modifier.weight(1f)) { /* placeholder */ }
        Row(Modifier.weight(3.6f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BarButton(R.drawable.ic_trim_left, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimStart(editor, position())
            }
            BarButton(R.drawable.ic_split, enabled = canSplitAudio(editor, position), modifier = Modifier.weight(1f)) {
                editor.splitAudio(position())
            }
            BarButton(R.drawable.ic_trim_right, enabled = !locked, modifier = Modifier.weight(1f)) {
                trimEnd(editor, position())
            }
        }
        BarButton(R.drawable.ic_volume, modifier = Modifier.weight(1f)) { editor.toggleTool(Tool.AUDIO) }
    }
    // area kosong diisi menu preset
    Text("Presets", Modifier.padding(top = 4.dp), fontSize = 12.sp, color = Color.Gray)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LargeButton("Preset 1", R.drawable.ic_preset) { /* placeholder */ }
        LargeButton("Preset 2", R.drawable.ic_preset) { /* placeholder */ }
        LargeButton("Preset 3", R.drawable.ic_preset) { /* placeholder */ }
        LargeButton("Preset 4", R.drawable.ic_preset) { /* placeholder */ }
    }
}

private fun canSplitMedia(editor: EditorViewModel, position: () -> Long): Boolean {
    return when (editor.selection) {
        Selection.IMAGE -> editor.selectedImage?.let { editor.project.canSplitImage(it, position()) } == true
        Selection.VIDEO -> editor.selectedVideo?.let { editor.project.canSplitVideo(it, position()) } == true
        else -> false
    }
}

private fun canSplitText(editor: EditorViewModel, position: () -> Long): Boolean {
    return editor.selectedText?.let { editor.project.canSplitText(it, position()) } == true
}

private fun canSplitAudio(editor: EditorViewModel, position: () -> Long): Boolean {
    return editor.selectedAudio?.let { editor.project.canSplitAudio(it, position()) } == true
}

private fun trimStart(editor: EditorViewModel, positionMs: Long) {
    when (editor.selection) {
        Selection.TEXT -> editor.selectedText?.let { editor.setTextStart(it, positionMs) }
        Selection.IMAGE -> editor.selectedImage?.let { editor.setImageStart(it, positionMs) }
        Selection.VIDEO -> editor.selectedVideo?.let { editor.setVideoStart(it, positionMs) }
        Selection.AUDIO -> editor.selectedAudio?.let { editor.setAudioStart(it, positionMs) }
        else -> Unit
    }
}

private fun trimEnd(editor: EditorViewModel, positionMs: Long) {
    when (editor.selection) {
        Selection.TEXT -> editor.selectedText?.let { editor.setTextEnd(it, positionMs) }
        Selection.IMAGE -> editor.selectedImage?.let { editor.setImageEnd(it, positionMs) }
        Selection.VIDEO -> editor.selectedVideo?.let { editor.setVideoEnd(it, positionMs) }
        Selection.AUDIO -> editor.selectedAudio?.let { editor.setAudioEnd(it, positionMs) }
        else -> Unit
    }
}

@Composable
private fun Item(label: String, icon: Int, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    val color = when {
        !enabled -> Color(0xFF66666E)
        active -> MaterialTheme.colorScheme.primary
        else -> Color.White
    }
    Column(
        Modifier.width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else SurfaceSoft)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else Color(0xFF3A3A42), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp), tint = color)
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, color = color, maxLines = 1, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal)
    }
}
