package id.iasryu.editor.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.textsInDrawOrder
import kotlin.math.max

/** Batas ukuran teks, sama untuk penggeser dan cubitan. */
internal val TEXT_SIZE_RANGE = 0.5f..4f

/**
 * Sentuh untuk memilih teks, geser untuk memindahkan, cubit dengan dua jari untuk
 * mengubah ukuran teks terpilih. sizes berisi ukuran tiap teks dalam piksel pratinjau.
 */
internal fun Modifier.textGestures(
    editor: EditorViewModel,
    position: () -> Long,
    sizes: Map<Long, IntSize>,
) = pointerInput(editor) {
    val minTouch = 48.dp.toPx()

    fun hit(point: Offset): TextItem? = editor.project.takeUnless { Track.TEXT in it.hidden }
        ?.textsInDrawOrder().orEmpty().lastOrNull { item ->
        val measured = sizes[item.id] ?: return@lastOrNull false
        if (!item.visibleAt(position())) return@lastOrNull false
        // teks kecil tetap punya area sentuh yang cukup
        val width = max(measured.width.toFloat(), minTouch)
        val height = max(measured.height.toFloat(), minTouch)
        val center = Offset(size.width * item.x, size.height * item.y)
        Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2)
            .contains(point)
    }

    awaitEachGesture {
        // tahap awal agar tampilan video di bawahnya tidak mengambil sentuhan
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        val target = hit(down.position)
        var travelled = Offset.Zero
        var dragging = false
        var pinched = false

        fun selectedVisible() = editor.project.text(editor.selectedText)
            ?.takeIf { editor.selection == Selection.TEXT && it.visibleAt(position()) }

        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val fingers = event.changes.count { it.pressed }
            val pan = event.calculatePan()
            if (fingers >= 2) {
                if (!pinched && selectedVisible() == null) target?.let { editor.selectText(it.id, position()) }
                pinched = true
                if (selectedVisible() != null) {
                    val zoom = event.calculateZoom()
                    editor.updateText {
                        it.copy(size = (it.size * zoom).coerceIn(TEXT_SIZE_RANGE.start, TEXT_SIZE_RANGE.endInclusive))
                    }
                }
            } else if (fingers == 1 && !pinched && target != null) {
                travelled += pan
                if (!dragging && travelled.getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                    editor.selectText(target.id, position())
                }
                if (dragging) {
                    editor.updateText {
                        it.copy(
                            x = (it.x + pan.x / size.width).coerceIn(0f, 1f),
                            y = (it.y + pan.y / size.height).coerceIn(0f, 1f),
                        )
                    }
                }
            } else {
                travelled += pan
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })

        if (!dragging && !pinched && travelled.getDistance() <= viewConfiguration.touchSlop) {
            if (target != null) editor.selectText(target.id, position()) else editor.clearSelection()
        }
    }
}
