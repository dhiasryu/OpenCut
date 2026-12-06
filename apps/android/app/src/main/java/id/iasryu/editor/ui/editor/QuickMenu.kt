package id.iasryu.editor.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import id.iasryu.editor.R
import id.iasryu.editor.domain.canSplitAudio
import id.iasryu.editor.domain.canSplitImage
import id.iasryu.editor.domain.canSplitVideo
import id.iasryu.editor.domain.canSplitText

/** Menempatkan menu di atas item, tetap di dalam layar walau itemnya sangat lebar. */
private object AboveAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // bagian item yang terlihat di layar
        val left = anchorBounds.left.coerceIn(0, windowSize.width)
        val right = anchorBounds.right.coerceIn(0, windowSize.width)
        val x = ((left + right) / 2 - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        return IntOffset(x, (anchorBounds.top - popupContentSize.height - 8).coerceAtLeast(0))
    }
}

/** Menu alternatif saat item ditahan: hanya aksi yang paling sering dipakai. */
@Composable
internal fun QuickMenu(editor: EditorViewModel, position: () -> Long, onReplace: () -> Unit) {
    Popup(AboveAnchor, onDismissRequest = { editor.closeQuickMenu() }, properties = PopupProperties(focusable = true)) {
        Surface(color = Color(0xFF3A3A42), shape = RoundedCornerShape(10.dp), shadowElevation = 6.dp) {
            Row(Modifier.padding(horizontal = 4.dp)) {
                val project = editor.project
                val canSplit = when (editor.selection) {
                    Selection.CLIP -> project.canSplit(position()) &&
                        project.locate(position()).first == project.selectedIndex
                    Selection.TEXT -> editor.selectedText?.let { project.canSplitText(it, position()) } == true
                    Selection.AUDIO -> editor.selectedAudio?.let { project.canSplitAudio(it, position()) } == true
                    Selection.IMAGE -> editor.selectedImage?.let { project.canSplitImage(it, position()) } == true
                    Selection.VIDEO -> editor.selectedVideo?.let { project.canSplitVideo(it, position()) } == true
                    Selection.NONE -> false
                }
                val locked = editor.selectionLocked
                val canDelete = !locked && (editor.selection != Selection.CLIP || project.clips.size > 1)
                Action("Split", R.drawable.ic_split, canSplit) {
                    when (editor.selection) {
                        Selection.CLIP -> editor.split(position())
                        Selection.TEXT -> editor.splitText(position())
                        Selection.AUDIO -> editor.splitAudio(position())
                        Selection.IMAGE -> editor.splitImage(position())
                        Selection.VIDEO -> editor.splitVideo(position())
                        Selection.NONE -> Unit
                    }
                    editor.closeQuickMenu()
                }
                val isText = editor.selection == Selection.TEXT
                Action(if (isText) "Edit" else "Ganti", if (isText) R.drawable.ic_text else R.drawable.ic_replace, !locked) {
                    when (editor.selection) {
                        Selection.TEXT -> editor.editText()
                        Selection.IMAGE -> {
                            editor.closeQuickMenu()
                            editor.requestImage(editor.selectedImage)
                        }
                        Selection.VIDEO -> {
                            editor.closeQuickMenu()
                            editor.requestVideo(editor.selectedVideo)
                        }
                        else -> {
                            editor.closeQuickMenu()
                            onReplace()
                        }
                    }
                }
                Action(if (locked) "Buka" else "Kunci", R.drawable.ic_lock, true) {
                    editor.toggleLock()
                    editor.closeQuickMenu()
                }
                Action("Duplikat", R.drawable.ic_plus, true) {
                    when (editor.selection) {
                        Selection.CLIP -> editor.duplicateClip()
                        Selection.TEXT -> editor.duplicateText()
                        Selection.AUDIO -> editor.duplicateAudio()
                        Selection.IMAGE -> editor.duplicateImage()
                        Selection.VIDEO -> editor.duplicateVideo()
                        Selection.NONE -> Unit
                    }
                    editor.closeQuickMenu()
                }
                Action("Hapus", R.drawable.ic_delete, canDelete) {
                    editor.closeQuickMenu()
                    when (editor.selection) {
                        Selection.CLIP -> editor.removeSelected()
                        Selection.TEXT -> editor.removeText()
                        Selection.AUDIO -> editor.removeAudio()
                        Selection.IMAGE -> editor.removeImage()
                        Selection.VIDEO -> editor.removeVideo()
                        Selection.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun Action(label: String, icon: Int, enabled: Boolean, onClick: () -> Unit) {
    val color = if (enabled) Color.White else Color(0xFF7A7A82)
    Column(
        Modifier.clickable(enabled = enabled, onClick = onClick).width(56.dp).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
        Text(label, fontSize = 10.sp, color = color)
    }
}
