package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
    TEXT_EDIT("Ubah teks", R.drawable.ic_text),
    TEXT_COLOR("Warna", R.drawable.ic_effect),
    TEXT_SIZE("Ukuran", R.drawable.ic_fill),
    TEXT_PLACE("Posisi", R.drawable.ic_ratio),
    IMAGE_PLACE("Posisi", R.drawable.ic_ratio),
    IMAGE_SIZE("Ukuran", R.drawable.ic_fill),
    VIDEO_PLACE("Posisi", R.drawable.ic_ratio),
    VIDEO_SIZE("Ukuran", R.drawable.ic_fill),
    BACKGROUND("Latar", R.drawable.ic_background),
}

/** Menu bawah mengikuti objek yang dipilih. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Toolbar(editor: EditorViewModel, position: () -> Long, onPickAudio: (Long, Long?) -> Unit) {
    // tiap jenis menu punya posisi gulir sendiri
    key(editor.selection) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (editor.selection != Selection.NONE) {
                Item("Selesai", R.drawable.ic_back) { editor.clearSelection() }
            }
            when (editor.selection) {
                Selection.NONE -> BackgroundItem(editor)
                Selection.TEXT -> TextItems(editor, position)
                Selection.AUDIO -> AudioItems(editor, position, onPickAudio)
                Selection.IMAGE -> ImageItems(editor, position)
                Selection.VIDEO -> VideoItems(editor, position)
            }
        }
    }
}

/** Tanpa objek terpilih, menu bawah menampilkan pengaturan latar kanvas. */
@Composable
private fun BackgroundItem(editor: EditorViewModel) {
    Item("Latar", R.drawable.ic_background, active = editor.tool == Tool.BACKGROUND) {
        editor.toggleTool(Tool.BACKGROUND)
    }
}

@Composable
private fun TextItems(editor: EditorViewModel, position: () -> Long) {
    ToolItems(editor, Tool.TEXT_EDIT, Tool.TEXT_COLOR, Tool.TEXT_SIZE, Tool.TEXT_PLACE)
    val canSplit by remember {
        derivedStateOf { editor.selectedText?.let { editor.project.canSplitText(it, position()) } == true }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.splitText(position()) }
    Item(if (editor.selectionLocked) "Buka kunci" else "Kunci", R.drawable.ic_lock) { editor.toggleLock() }
    VisibilityItem(editor)
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateText() }
    Item("Hapus", R.drawable.ic_delete) { editor.removeText() }
}

@Composable
private fun AudioItems(editor: EditorViewModel, position: () -> Long, onPickAudio: (Long, Long?) -> Unit) {
    ToolItems(editor, Tool.AUDIO)
    val canSplit by remember {
        derivedStateOf { editor.selectedAudio?.let { editor.project.canSplitAudio(it, position()) } == true }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.splitAudio(position()) }
    Item(if (editor.selectionLocked) "Buka kunci" else "Kunci", R.drawable.ic_lock) { editor.toggleLock() }
    VisibilityItem(editor)
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateAudio() }
    Item("Ganti", R.drawable.ic_music) { onPickAudio(position(), editor.selectedAudio) }
    Item("Hapus", R.drawable.ic_delete) { editor.removeAudio() }
}

@Composable
private fun ImageItems(editor: EditorViewModel, position: () -> Long) {
    ToolItems(editor, Tool.IMAGE_PLACE, Tool.IMAGE_SIZE)
    val canSplit by remember {
        derivedStateOf { editor.selectedImage?.let { editor.project.canSplitImage(it, position()) } == true }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.splitImage(position()) }
    Item(if (editor.selectionLocked) "Buka kunci" else "Kunci", R.drawable.ic_lock) { editor.toggleLock() }
    VisibilityItem(editor)
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateImage() }
    Item("Ganti", R.drawable.ic_replace) { editor.requestImage(editor.selectedImage) }
    Item("Hapus", R.drawable.ic_delete) { editor.removeImage() }
}

@Composable
private fun VideoItems(editor: EditorViewModel, position: () -> Long) {
    ToolItems(editor, Tool.VIDEO_PLACE, Tool.VIDEO_SIZE)
    val canSplit by remember {
        derivedStateOf { editor.selectedVideo?.let { editor.project.canSplitVideo(it, position()) } == true }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.splitVideo(position()) }
    Item(if (editor.selectionLocked) "Buka kunci" else "Kunci", R.drawable.ic_lock) { editor.toggleLock() }
    VisibilityItem(editor)
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateVideo() }
    Item("Ganti", R.drawable.ic_replace) { editor.requestVideo(editor.selectedVideo) }
    Item("Hapus", R.drawable.ic_delete) { editor.removeVideo() }
}

@Composable
private fun VisibilityItem(editor: EditorViewModel) {
    val hidden = editor.selectionHidden
    Item(if (hidden) "Tampilkan" else "Sembunyi", if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye) {
        editor.toggleSelectionHidden()
    }
}

@Composable
private fun ToolItems(editor: EditorViewModel, vararg tools: Tool) {
    tools.forEach { Item(it.label, it.icon, active = editor.tool == it) { editor.toggleTool(it) } }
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
