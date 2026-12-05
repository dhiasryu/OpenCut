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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.canSplitText

/** Panel pengaturan yang bisa dibuka dari menu bawah. */
internal enum class Tool(val label: String, val icon: Int) {
    TRIM("Potong", R.drawable.ic_trim),
    MUSIC("Atur audio", R.drawable.ic_music),
    TEXT_EDIT("Ubah teks", R.drawable.ic_text),
    TEXT_COLOR("Warna", R.drawable.ic_effect),
    TEXT_SIZE("Ukuran", R.drawable.ic_fill),
    TEXT_PLACE("Posisi", R.drawable.ic_ratio),
    EFFECT("Efek", R.drawable.ic_effect),
    VOLUME("Suara", R.drawable.ic_volume),
    RATIO("Bingkai", R.drawable.ic_ratio),
    FILL("Mengisi", R.drawable.ic_fill),
}

/** Menu bawah mengikuti item yang dipilih. */
@Composable
internal fun Toolbar(editor: EditorViewModel, position: () -> Long, onAdd: () -> Unit, onPickMusic: () -> Unit) {
    // tiap jenis menu punya posisi gulir sendiri
    key(editor.selection) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            if (editor.selection != Selection.NONE) {
                Item("Selesai", R.drawable.ic_back) { editor.clearSelection() }
            }
            when (editor.selection) {
                Selection.NONE -> GeneralItems(editor, position, onAdd, onPickMusic)
                Selection.CLIP -> ClipItems(editor, position)
                Selection.TEXT -> TextItems(editor, position)
                Selection.MUSIC -> MusicItems(editor, onPickMusic)
            }
        }
    }
}

@Composable
private fun GeneralItems(editor: EditorViewModel, position: () -> Long, onAdd: () -> Unit, onPickMusic: () -> Unit) {
    Item("Tambah klip", R.drawable.ic_plus, onClick = onAdd)
    Item("Teks", R.drawable.ic_text) { editor.addText(position()) }
    Item("Audio", R.drawable.ic_music) {
        if (editor.project.music == null) onPickMusic() else editor.selectMusic()
    }
    ToolItems(editor, Tool.RATIO, Tool.FILL, Tool.EFFECT, Tool.VOLUME)
}

@Composable
private fun ClipItems(editor: EditorViewModel, position: () -> Long) {
    val project = editor.project
    val index = project.selectedIndex
    val image = project.clips.getOrNull(index)?.isImage == true
    // split hanya bila garis putar berada di dalam klip terpilih
    val canSplit by remember {
        derivedStateOf {
            val now = editor.project
            now.canSplit(position()) && now.locate(position()).first == now.selectedIndex
        }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.split(position()) }
    Item(if (image) "Durasi" else "Potong", R.drawable.ic_trim, active = editor.tool == Tool.TRIM) {
        editor.toggleTool(Tool.TRIM)
    }
    if (!image) ToolItems(editor, Tool.VOLUME)
    ToolItems(editor, Tool.FILL, Tool.EFFECT)
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateClip() }
    Item("Ke kiri", R.drawable.ic_left, index > 0) { editor.moveSelected(-1) }
    Item("Ke kanan", R.drawable.ic_right, index < project.clips.lastIndex) { editor.moveSelected(1) }
    Item("Hapus", R.drawable.ic_delete, project.clips.size > 1) { editor.removeSelected() }
}

@Composable
private fun TextItems(editor: EditorViewModel, position: () -> Long) {
    ToolItems(editor, Tool.TEXT_EDIT, Tool.TEXT_COLOR, Tool.TEXT_SIZE, Tool.TEXT_PLACE)
    val canSplit by remember {
        derivedStateOf { editor.selectedText?.let { editor.project.canSplitText(it, position()) } == true }
    }
    Item("Split", R.drawable.ic_split, canSplit) { editor.splitText(position()) }
    Item("Duplikat", R.drawable.ic_plus) { editor.duplicateText() }
    Item("Hapus", R.drawable.ic_delete) { editor.removeText() }
}

@Composable
private fun MusicItems(editor: EditorViewModel, onPickMusic: () -> Unit) {
    ToolItems(editor, Tool.MUSIC)
    Item("Ganti", R.drawable.ic_music, onClick = onPickMusic)
    Item("Hapus", R.drawable.ic_delete) { editor.updateMusic(null) }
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
        Modifier.width(68.dp).clickable(enabled = enabled, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = color, maxLines = 1)
    }
}
