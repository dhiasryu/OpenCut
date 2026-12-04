package id.iasryu.editor.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ClipActions(editor: EditorViewModel, position: Long, onAdd: () -> Unit) {
    val project = editor.project
    val index = project.selectedIndex
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        TextButton(enabled = project.canSplit(position), onClick = { editor.split(position) }) { Text("Split") }
        TextButton(onClick = onAdd) { Text("+ Klip") }
        TextButton(enabled = project.clips.size > 1, onClick = { editor.removeSelected() }) { Text("Hapus") }
        TextButton(enabled = index > 0, onClick = { editor.moveSelected(-1) }) { Text("◀ Geser") }
        TextButton(enabled = index < project.clips.lastIndex, onClick = { editor.moveSelected(1) }) {
            Text("Geser ▶")
        }
    }
}
