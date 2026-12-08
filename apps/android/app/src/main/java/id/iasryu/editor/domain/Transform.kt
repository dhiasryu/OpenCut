package id.iasryu.editor.domain

import kotlin.math.roundToInt
import kotlin.math.tan

/*
 * Transformasi lapisan foto dan video: ukuran lebar/tinggi terpisah dan kemiringan (skew).
 * Pratinjau dan ekspor memakai rumus yang sama dari berkas ini.
 *
 * Urutan penerapan pada gambar: ukuran -> skew di sekitar titik tengah -> putar di sekitar
 * titik tengah -> geser ke (x, y).
 */

/** Pengali tinggi terhadap bentuk asli; 1 berarti tinggi mengikuti bentuk asli. */
const val STRETCH_MIN = 0.1f
const val STRETCH_MAX = 10f

/** Batas kemiringan dalam derajat. */
const val SKEW_MIN = -60f
const val SKEW_MAX = 60f

/** Faktor geser untuk matriks skew: tan(sudut), sudut dibatasi agar tidak mendekati 90 derajat. */
fun skewFactor(degrees: Float): Float =
    tan(Math.toRadians(degrees.coerceIn(SKEW_MIN, SKEW_MAX).toDouble())).toFloat()

/** Lebar bingkai ekspor dalam piksel; sisi terpendek bingkai sama dengan resolusi proyek. */
fun Project.frameWidthPx(): Int {
    val unit = resolution.toFloat() / minOf(ratio.width, ratio.height)
    return (ratio.width * unit).roundToInt()
}

fun Project.frameHeightPx(): Int {
    val unit = resolution.toFloat() / minOf(ratio.width, ratio.height)
    return (ratio.height * unit).roundToInt()
}

/** Ukuran gambar dalam piksel bingkai. `mediaRatio` = lebar / tinggi berkas asli. */
data class SizePx(val width: Float, val height: Float)

fun layerSizePx(scale: Float, stretch: Float, mediaRatio: Float, frameWidth: Int): SizePx {
    val w = scale * frameWidth
    val ratio = if (mediaRatio > 0f) mediaRatio else 1f
    return SizePx(w, w / ratio * stretch)
}

/** Hasil mengubah ukuran: pasangan skala dan pengali tinggi yang baru. */
data class SizeChange(val scale: Float, val stretch: Float)

private fun SizeChange.clamped(minScale: Float, maxScale: Float) =
    SizeChange(scale.coerceIn(minScale, maxScale), stretch.coerceIn(STRETCH_MIN, STRETCH_MAX))

/**
 * Mengubah lebar. Dengan [lock] bentuk tetap (tinggi ikut berubah sebanding); tanpa [lock]
 * hanya lebar yang berubah dan tinggi tetap.
 */
fun resizeWidth(
    scale: Float, stretch: Float, newWidthPx: Float, frameWidth: Int,
    lock: Boolean, minScale: Float, maxScale: Float,
): SizeChange {
    if (frameWidth <= 0 || newWidthPx <= 0f) return SizeChange(scale, stretch)
    val newScale = (newWidthPx / frameWidth).coerceIn(minScale, maxScale)
    val newStretch = if (lock) stretch else stretch * scale / newScale
    return SizeChange(newScale, newStretch).clamped(minScale, maxScale)
}

/**
 * Mengubah tinggi. Dengan [lock] lebar ikut berubah sebanding; tanpa [lock] hanya tinggi
 * yang berubah dan lebar tetap.
 */
fun resizeHeight(
    scale: Float, stretch: Float, newHeightPx: Float, mediaRatio: Float, frameWidth: Int,
    lock: Boolean, minScale: Float, maxScale: Float,
): SizeChange {
    if (frameWidth <= 0 || newHeightPx <= 0f) return SizeChange(scale, stretch)
    val now = layerSizePx(scale, stretch, mediaRatio, frameWidth)
    if (now.height <= 0f) return SizeChange(scale, stretch)
    return if (lock) {
        SizeChange(scale * newHeightPx / now.height, stretch).clamped(minScale, maxScale)
    } else {
        val natural = now.width / (if (mediaRatio > 0f) mediaRatio else 1f)
        SizeChange(scale, newHeightPx / natural).clamped(minScale, maxScale)
    }
}

/** Posisi tumpukan (Z): 0 = paling belakang, naik ke depan. Dihitung dari baris timeline bersama. */
fun Project.stackIndex(kind: OverlayKind, id: Long): Int {
    val lanes = overlayLanes()
    val row = lanes[overlayKey(kind, id)] ?: return 0
    return lanes.size - 1 - row
}

/** Memindahkan objek ke posisi tumpukan [z]; objek terkunci tidak berubah. */
fun Project.setStackIndex(kind: OverlayKind, id: Long, z: Int): Project {
    val count = overlayLanes().size
    if (count == 0) return this
    return setOverlayLane(kind, id, count - 1 - z.coerceIn(0, count - 1))
}
