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
import id.iasryu.editor.domain.IMAGE_ROTATION_MAX
import id.iasryu.editor.domain.IMAGE_ROTATION_MIN
import id.iasryu.editor.domain.TEXT_ROTATION_MAX
import id.iasryu.editor.domain.TEXT_ROTATION_MIN
import id.iasryu.editor.domain.IMAGE_SCALE_MAX
import id.iasryu.editor.domain.IMAGE_SCALE_MIN
import id.iasryu.editor.domain.VIDEO_ROTATION_MAX
import id.iasryu.editor.domain.VIDEO_ROTATION_MIN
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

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
    draggingState: androidx.compose.runtime.MutableState<Boolean> = androidx.compose.runtime.mutableStateOf(false),
) = pointerInput(editor) {
    val minTouch = 48.dp.toPx()

    fun wrap180(v: Float): Float {
        var r = v
        while (r > 180f) r -= 360f
        while (r < -180f) r += 360f
        return r
    }
    fun deltaAngle(cur: Float, base: Float): Float {
        var d = cur - base
        while (d > 180f) d -= 360f
        while (d < -180f) d += 360f
        return d
    }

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
        draggingState.value = false
        // tahap awal agar tampilan video di bawahnya tidak mengambil sentuhan
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        // teks digambar di atas foto, jadi teks diperiksa lebih dulu
        val textHit = hitText(down.position)
        val videoHit = if (textHit == null) hitVideo(down.position) else null
        val imageHit = if (textHit == null && videoHit == null) hitImage(down.position) else null

        val selectedTextItem = if (editor.selection == Selection.TEXT) editor.project.text(editor.selectedText) else null
        val selectedImageItem = if (editor.selection == Selection.IMAGE) editor.project.image(editor.selectedImage) else null
        val selectedVideoItem = if (editor.selection == Selection.VIDEO) editor.project.video(editor.selectedVideo) else null
        val handleRadius = 28.dp.toPx()
        val handleGap = 12.dp.toPx()
        fun rotateOffset(o: Offset, deg: Float): Offset {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat()
            val s = sin(r).toFloat()
            return Offset(o.x * c - o.y * s, o.x * s + o.y * c)
        }
        fun imageHandleCenter(item: ImageItem, sz: IntSize): Offset {
            val cx = size.width * item.x
            val cy = size.height * item.y
            val off = Offset(sz.width / 2f + handleGap, -sz.height / 2f - handleGap)
            return Offset(cx, cy) + rotateOffset(off, item.rotation)
        }
        fun videoHandleCenter(item: VideoItem, sz: IntSize): Offset {
            val cx = size.width * item.x
            val cy = size.height * item.y
            val off = Offset(sz.width / 2f + handleGap, -sz.height / 2f - handleGap)
            return Offset(cx, cy) + rotateOffset(off, item.rotation)
        }
        fun textHandleCenter(item: TextItem, sz: IntSize): Offset {
            val cx = size.width * item.x
            val cy = size.height * item.y
            val off = Offset(sz.width / 2f + handleGap, -sz.height / 2f - handleGap)
            return Offset(cx, cy) + rotateOffset(off, item.rotation)
        }
        var handleHit = false
        var handleVideo = false
        var handleText = false
        if (selectedTextItem != null && textHit == null && videoHit == null && imageHit == null) {
            val sz = textSizes[selectedTextItem.id]
            if (sz != null && selectedTextItem.visibleAt(position())) {
                if ((down.position - textHandleCenter(selectedTextItem, sz)).getDistance() <= handleRadius) {
                    handleHit = true
                    handleText = true
                }
            }
        }
        if (!handleHit && selectedImageItem != null && textHit == null && videoHit == null && imageHit == null) {
            val sz = imageSizes[selectedImageItem.id]
            if (sz != null && selectedImageItem.visibleAt(position())) {
                if ((down.position - imageHandleCenter(selectedImageItem, sz)).getDistance() <= handleRadius) {
                    handleHit = true
                    handleVideo = false
                }
            }
        }
        if (!handleHit && selectedVideoItem != null && textHit == null && videoHit == null && imageHit == null) {
            val sz = videoSizes[selectedVideoItem.id]
            if (sz != null && selectedVideoItem.visibleAt(position())) {
                if ((down.position - videoHandleCenter(selectedVideoItem, sz)).getDistance() <= handleRadius) {
                    handleHit = true
                    handleVideo = true
                }
            }
        }
        var baseRotation = 0f
        var baseAngle = 0f
        if (handleHit) {
            if (handleText) {
                val item = selectedTextItem!!
                val cx = size.width * item.x
                val cy = size.height * item.y
                val v = down.position - Offset(cx, cy)
                baseRotation = item.rotation
                baseAngle = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
            } else if (handleVideo) {
                val item = selectedVideoItem!!
                val cx = size.width * item.x
                val cy = size.height * item.y
                val v = down.position - Offset(cx, cy)
                baseRotation = item.rotation
                baseAngle = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
            } else {
                val item = selectedImageItem!!
                val cx = size.width * item.x
                val cy = size.height * item.y
                val v = down.position - Offset(cx, cy)
                baseRotation = item.rotation
                baseAngle = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
            }
        }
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
            if (handleHit) {
                if (fingers == 1) {
                    if (handleText) {
                        val item = editor.project.text(editor.selectedText)
                        if (item != null) {
                            val cx = size.width * item.x
                            val cy = size.height * item.y
                            val pressed = event.changes.firstOrNull { it.pressed }
                            val pos = pressed?.position ?: down.position
                            val v = pos - Offset(cx, cy)
                            val cur = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
                            val newRot = baseRotation + deltaAngle(cur, baseAngle)
                            val wrapped = wrap180(newRot)
                            editor.updateText { it.copy(rotation = wrapped) }
                        }
                    } else if (handleVideo) {
                        val item = editor.project.video(editor.selectedVideo)
                        if (item != null) {
                            val cx = size.width * item.x
                            val cy = size.height * item.y
                            val pressed = event.changes.firstOrNull { it.pressed }
                            val pos = pressed?.position ?: down.position
                            val v = pos - Offset(cx, cy)
                            val cur = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
                            val newRot = baseRotation + deltaAngle(cur, baseAngle)
                            val wrapped = wrap180(newRot)
                            editor.updateVideo { it.copy(rotation = wrapped) }
                        }
                    } else {
                        val item = editor.project.image(editor.selectedImage)
                        if (item != null) {
                            val cx = size.width * item.x
                            val cy = size.height * item.y
                            val pressed = event.changes.firstOrNull { it.pressed }
                            val pos = pressed?.position ?: down.position
                            val v = pos - Offset(cx, cy)
                            val cur = (atan2(v.x.toDouble(), (-v.y).toDouble()) * 180.0 / Math.PI).toFloat()
                            val newRot = baseRotation + deltaAngle(cur, baseAngle)
                            val wrapped = wrap180(newRot)
                            editor.updateImage { it.copy(rotation = wrapped) }
                        }
                    }
                }
            } else if (fingers >= 2) {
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
                    draggingState.value = true
                }
                if (dragging) {
                    val dx = pan.x / size.width
                    val dy = pan.y / size.height
                    val snap = 0.03f
                    if (textHit != null) {
                        editor.updateText {
                            val nx = it.x + dx
                            val ny = it.y + dy
                            it.copy(
                                x = if (abs(nx - 0.5f) < snap) 0.5f else nx.coerceIn(0f, 1f),
                                y = if (abs(ny - 0.5f) < snap) 0.5f else ny.coerceIn(0f, 1f),
                            )
                        }
                    } else if (videoHit != null) {
                        editor.updateVideo {
                            val nx = it.x + dx
                            val ny = it.y + dy
                            it.copy(
                                x = if (abs(nx - 0.5f) < snap) 0.5f else nx.coerceIn(0f, 1f),
                                y = if (abs(ny - 0.5f) < snap) 0.5f else ny.coerceIn(0f, 1f),
                            )
                        }
                    } else {
                        editor.updateImage {
                            val nx = it.x + dx
                            val ny = it.y + dy
                            it.copy(
                                x = if (abs(nx - 0.5f) < snap) 0.5f else nx.coerceIn(0f, 1f),
                                y = if (abs(ny - 0.5f) < snap) 0.5f else ny.coerceIn(0f, 1f),
                            )
                        }
                    }
                }
            } else {
                travelled += pan
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })

        if (!dragging && !pinched && !handleHit && travelled.getDistance() <= viewConfiguration.touchSlop) {
            when {
                textHit != null || videoHit != null || imageHit != null -> pick()
                else -> editor.clearSelection()
            }
        }
        draggingState.value = false
    }
}
