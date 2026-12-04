package id.iasryu.editor.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R

internal enum class Tool(val label: String, val icon: Int) {
    TRIM("Potong", R.drawable.ic_trim),
    MUSIC("Musik", R.drawable.ic_music),
    TEXT("Teks", R.drawable.ic_text),
    EFFECT("Efek", R.drawable.ic_effect),
    VOLUME("Suara", R.drawable.ic_volume),
    RATIO("Ukuran", R.drawable.ic_ratio),
    FILL("Mengisi", R.drawable.ic_fill),
}

@Composable
internal fun Toolbar(
    editor: EditorViewModel,
    position: () -> Long,
    selected: Tool?,
    onAdd: () -> Unit,
    onTool: (Tool) -> Unit,
) {
    val project = editor.project
    val index = project.selectedIndex
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        val canSplit by remember { derivedStateOf { editor.project.canSplit(position()) } }
        Item("Split", R.drawable.ic_split, canSplit) { editor.split(position()) }
        Tool.entries.forEach { Item(it.label, it.icon, true, it == selected) { onTool(it) } }
        Item("Tambah", R.drawable.ic_plus, true, onClick = onAdd)
        Item("Hapus", R.drawable.ic_delete, project.clips.size > 1) { editor.removeSelected() }
        Item("Ke kiri", R.drawable.ic_left, index > 0) { editor.moveSelected(-1) }
        Item("Ke kanan", R.drawable.ic_right, index < project.clips.lastIndex) { editor.moveSelected(1) }
    }
}

@Composable
private fun Item(label: String, icon: Int, enabled: Boolean, active: Boolean = false, onClick: () -> Unit) {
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
        Text(label, fontSize = 11.sp, color = color)
    }
}
