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
import id.iasryu.editor.domain.IMAGE_SCALE_MAX
import id.iasryu.editor.domain.IMAGE_SCALE_MIN
import id.iasryu.editor.domain.VIDEO_SCALE_MAX
import id.iasryu.editor.domain.VIDEO_SCALE_MIN
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.video
import id.iasryu.editor.domain.visibleImages
import id.iasryu.editor.domain.visibleTexts
import id.iasryu.editor.domain.visibleVideos
import kotlin.math.max

/** Batas ukuran teks, sama untuk penggeser dan cubitan. */
internal val TEXT_SIZE_RANGE = 0.5f..4f

/** Area sentuh di sekitar titik tengah item; item kecil tetap mudah disentuh. */
private fun area(center: Offset, measured: IntSize, minTouch: Float): Rect {
    val width = max(measured.width.toFloat(), minTouch)
    val height = max(measured.height.toFloat(), minTouch)
    return Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2)
}

/**
 * Sentuh untuk memilih, geser untuk memindahkan, cubit dengan dua jari untuk mengubah
 * ukuran teks atau foto terpilih. sizes berisi ukuran tiap item dalam piksel pratinjau.
 */
internal fun Modifier.layerGestures(
    editor: EditorViewModel,
    position: () -> Long,
    textSizes: Map<Long, IntSize>,
    imageSizes: Map<Long, IntSize>,
    videoSizes: Map<Long, IntSize>,
) = pointerInput(editor) {
    val minTouch = 48.dp.toPx()

    fun hitText(point: Offset): TextItem? = editor.project.visibleTexts().lastOrNull { item ->
        val measured = textSizes[item.id] ?: return@lastOrNull false
        if (!item.visibleAt(position())) return@lastOrNull false
        area(Offset(size.width * item.x, size.height * item.y), measured, minTouch).contains(point)
    }

    fun hitImage(point: Offset): ImageItem? = editor.project.visibleImages().lastOrNull { item ->
        val measured = imageSizes[item.id] ?: return@lastOrNull false
        if (!item.visibleAt(position())) return@lastOrNull false
        area(Offset(size.width * item.x, size.height * item.y), measured, minTouch).contains(point)
    }

    fun hitVideo(point: Offset): VideoItem? = editor.project.visibleVideos().lastOrNull { item ->
        val measured = videoSizes[item.id] ?: return@lastOrNull false
        if (!item.visibleAt(position())) return@lastOrNull false
        area(Offset(size.width * item.x, size.height * item.y), measured, minTouch).contains(point)
    }

    awaitEachGesture {
        // tahap awal agar tampilan video di bawahnya tidak mengambil sentuhan
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        // teks digambar di atas foto, jadi teks diperiksa lebih dulu
        val textHit = hitText(down.position)
        val videoHit = if (textHit == null) hitVideo(down.position) else null
        val imageHit = if (textHit == null && videoHit == null) hitImage(down.position) else null
        var travelled = Offset.Zero
        var dragging = false
        var pinched = false

        fun selectedText() = editor.project.text(editor.selectedText)
            ?.takeIf { editor.selection == Selection.TEXT && it.visibleAt(position()) }

        fun selectedImage() = editor.project.image(editor.selectedImage)
            ?.takeIf { editor.selection == Selection.IMAGE && it.visibleAt(position()) }

        fun selectedVideo() = editor.project.video(editor.selectedVideo)
            ?.takeIf { editor.selection == Selection.VIDEO && it.visibleAt(position()) }

        fun pick() {
            if (textHit != null) editor.selectText(textHit.id, position())
            else if (videoHit != null) editor.selectVideo(videoHit.id, position())
            else if (imageHit != null) editor.selectImage(imageHit.id, position())
        }

        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val fingers = event.changes.count { it.pressed }
            val pan = event.calculatePan()
            if (fingers >= 2) {
                if (!pinched && selectedText() == null && selectedImage() == null) pick()
                pinched = true
                val zoom = event.calculateZoom()
                if (selectedText() != null) {
                    editor.updateText {
                        it.copy(size = (it.size * zoom).coerceIn(TEXT_SIZE_RANGE.start, TEXT_SIZE_RANGE.endInclusive))
                    }
                } else if (selectedVideo() != null) {
                    editor.updateVideo {
                        it.copy(scale = (it.scale * zoom).coerceIn(VIDEO_SCALE_MIN, VIDEO_SCALE_MAX))
                    }
                } else if (selectedImage() != null) {
                    editor.updateImage {
                        it.copy(scale = (it.scale * zoom).coerceIn(IMAGE_SCALE_MIN, IMAGE_SCALE_MAX))
                    }
                }
            } else if (fingers == 1 && !pinched && (textHit != null || videoHit != null || imageHit != null)) {
                travelled += pan
                if (!dragging && travelled.getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                    pick()
                }
                if (dragging) {
                    val dx = pan.x / size.width
                    val dy = pan.y / size.height
                    if (textHit != null) {
                        editor.updateText {
                            it.copy(x = (it.x + dx).coerceIn(0f, 1f), y = (it.y + dy).coerceIn(0f, 1f))
                        }
                    } else if (videoHit != null) {
                        editor.updateVideo {
                            it.copy(x = (it.x + dx).coerceIn(0f, 1f), y = (it.y + dy).coerceIn(0f, 1f))
                        }
                    } else {
                        editor.updateImage {
                            it.copy(x = (it.x + dx).coerceIn(0f, 1f), y = (it.y + dy).coerceIn(0f, 1f))
                        }
                    }
                }
            } else {
                travelled += pan
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })

        if (!dragging && !pinched && travelled.getDistance() <= viewConfiguration.touchSlop) {
            when {
                textHit != null || videoHit != null || imageHit != null -> pick()
                else -> editor.clearSelection()
            }
        }
    }
}
