package id.iasryu.editor.ui.editor

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** Menyentuh area kosong kembali ke menu umum. */
internal fun Modifier.tapToClear(editor: EditorViewModel) =
    pointerInput(editor) { detectTapGestures { editor.clearSelection() } }
