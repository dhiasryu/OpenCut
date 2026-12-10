package id.iasryu.editor.domain

import kotlin.math.abs

/*
 * Keyframe dan kurva easing (cubic bezier) untuk nilai yang berubah menurut waktu.
 * Pertama dipakai untuk volume audio; dirancang agar bisa dipakai properti lain.
 * Waktu keyframe relatif terhadap awal objek, jadi memindahkan objek tidak menggeser keyframe.
 */

/** Kurva easing: titik kendali (x1, y1) dan (x2, y2); titik ujung tetap (0,0) dan (1,1). */
data class Curve(val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    /** x dibatasi 0..1 agar kurva tetap fungsi waktu; y boleh keluar 0..1 (melompati nilai). */
    fun normalized() = Curve(x1.coerceIn(0f, 1f), y1, x2.coerceIn(0f, 1f), y2)

    companion object {
        val LINEAR = Curve(0f, 0f, 1f, 1f)
        val EASE_IN = Curve(0.42f, 0f, 1f, 1f)
        val EASE_OUT = Curve(0f, 0f, 0.58f, 1f)
        val EASE_IN_OUT = Curve(0.42f, 0f, 0.58f, 1f)
    }
}

/** Keyframe: pada [timeMs] nilainya [value]; [curve] berlaku untuk bagian menuju keyframe berikutnya. */
data class Keyframe(val timeMs: Long, val value: Float, val curve: Curve = Curve.LINEAR)

private fun bezier(a: Float, b: Float, t: Float): Float {
    val u = 1f - t
    return 3f * u * u * t * a + 3f * u * t * t * b + t * t * t
}

/** Mengubah kemajuan waktu [t] (0..1) menjadi kemajuan nilai menurut kurva. */
fun Curve.ease(t: Float): Float {
    val c = normalized()
    val x = t.coerceIn(0f, 1f)
    if (c == Curve.LINEAR) return x
    var low = 0f
    var high = 1f
    repeat(24) {
        val mid = (low + high) / 2f
        if (bezier(c.x1, c.x2, mid) < x) low = mid else high = mid
    }
    return bezier(c.y1, c.y2, (low + high) / 2f)
}

/** Nilai pada [timeMs]. Tanpa keyframe kembali ke [fallback]; di luar jangkauan nilainya ditahan. */
fun List<Keyframe>.valueAt(timeMs: Long, fallback: Float): Float {
    if (isEmpty()) return fallback
    if (timeMs <= first().timeMs) return first().value
    if (timeMs >= last().timeMs) return last().value
    val i = indexOfLast { it.timeMs <= timeMs }
    val a = this[i]
    val b = this[i + 1]
    val span = (b.timeMs - a.timeMs).coerceAtLeast(1L)
    val progress = a.curve.ease((timeMs - a.timeMs).toFloat() / span)
    return a.value + (b.value - a.value) * progress
}

/** Dua keyframe dianggap sama bila selisih waktunya kurang dari ini. */
const val KEYFRAME_SNAP_MS = 80L

/** Indeks keyframe pada [timeMs] (dalam [KEYFRAME_SNAP_MS]) atau -1. */
fun List<Keyframe>.indexAt(timeMs: Long): Int =
    indexOfFirst { abs(it.timeMs - timeMs) < KEYFRAME_SNAP_MS }

/** Menambah keyframe, atau mengganti nilainya (kurva lama dipertahankan) bila sudah ada di waktu itu. */
fun List<Keyframe>.withKey(timeMs: Long, value: Float): List<Keyframe> {
    val i = indexAt(timeMs)
    val result = if (i >= 0) {
        toMutableList().also { it[i] = it[i].copy(value = value) }
    } else {
        this + Keyframe(timeMs, value)
    }
    return result.sortedBy { it.timeMs }
}

fun List<Keyframe>.withoutKey(timeMs: Long): List<Keyframe> {
    val i = indexAt(timeMs)
    return if (i < 0) this else filterIndexed { index, _ -> index != i }
}

/** Mengganti kurva keyframe ke-[index] (bagian menuju keyframe berikutnya). */
fun List<Keyframe>.withCurve(index: Int, curve: Curve): List<Keyframe> =
    mapIndexed { i, key -> if (i == index) key.copy(curve = curve.normalized()) else key }

/** Menggeser semua waktu keyframe, mis. saat awal objek dipotong. */
fun List<Keyframe>.shifted(deltaMs: Long): List<Keyframe> = map { it.copy(timeMs = it.timeMs + deltaMs) }
