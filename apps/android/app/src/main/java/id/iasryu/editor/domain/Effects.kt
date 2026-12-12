package id.iasryu.editor.domain

import kotlin.math.min

/*
 * Efek foto dan video overlay. Nilai dasar disimpan di `fx` pada objek (kunci = EffectKind.key);
 * bila efek punya keyframe, jalurnya ada di `tracks` dengan kunci yang sama (lihat Tracks.kt).
 * Efek aktif = kuncinya ada di `fx`. Semua rumus di sini dipakai pratinjau dan ekspor agar hasilnya sama.
 */

enum class EffectKind(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    /** Nilai awal saat efek dinyalakan. */
    val start: Float,
    val decimals: Int,
    /** Bisa diberi keyframe? Durasi fade tidak. */
    val keyable: Boolean,
) {
    BRIGHTNESS("fx.brightness", "Kecerahan", -1f, 1f, 0.3f, 2, true),
    CONTRAST("fx.contrast", "Kontras", -1f, 1f, 0.3f, 2, true),
    SATURATION("fx.saturation", "Saturasi", -1f, 1f, 0.5f, 2, true),
    GRAYSCALE("fx.grayscale", "Hitam putih", 0f, 1f, 1f, 2, true),
    SEPIA("fx.sepia", "Sepia", 0f, 1f, 1f, 2, true),
    NEGATIVE("fx.negative", "Negatif", 0f, 1f, 1f, 2, true),
    BLUR("fx.blur", "Blur", 0f, 1f, 0.5f, 2, true),
    FADE_IN("fx.fadeIn", "Fade in", 0f, 3000f, 1000f, 0, false),
    FADE_OUT("fx.fadeOut", "Fade out", 0f, 3000f, 1000f, 0, false),
}

/** Jari-jari blur dalam piksel untuk lapisan berukuran [w] x [h]; sama di pratinjau dan ekspor. */
fun blurRadiusPx(amount: Float, w: Float, h: Float): Float = amount.coerceIn(0f, 1f) * 0.05f * min(w, h)

/** Pengali alpha untuk fade in dan fade out pada [relMs] dari awal objek yang panjangnya [lengthMs]. */
fun fadeFactor(fx: Map<String, Float>, relMs: Long, lengthMs: Long): Float {
    var a = 1f
    val fadeIn = fx[EffectKind.FADE_IN.key] ?: 0f
    val fadeOut = fx[EffectKind.FADE_OUT.key] ?: 0f
    if (fadeIn > 0f) a = min(a, relMs / fadeIn)
    if (fadeOut > 0f) a = min(a, (lengthMs - relMs) / fadeOut)
    return a.coerceIn(0f, 1f)
}

private val IDENTITY = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

/** Hasil [a] lalu [b] untuk matriks warna 4x5 (offset dalam skala 0..255, seperti android.graphics.ColorMatrix). */
internal fun concatColor(a: FloatArray, b: FloatArray): FloatArray {
    val r = FloatArray(20)
    for (row in 0 until 4) {
        for (col in 0 until 5) {
            var v = 0f
            for (k in 0 until 4) v += b[row * 5 + k] * a[k * 5 + col]
            if (col == 4) v += b[row * 5 + 4]
            r[row * 5 + col] = v
        }
    }
    return r
}

private fun lerpColor(target: FloatArray, t: Float): FloatArray =
    FloatArray(20) { IDENTITY[it] + (target[it] - IDENTITY[it]) * t }

private fun saturationMatrix(s: Float): FloatArray {
    val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
    return floatArrayOf(
        (1 - s) * lr + s, (1 - s) * lg, (1 - s) * lb, 0f, 0f,
        (1 - s) * lr, (1 - s) * lg + s, (1 - s) * lb, 0f, 0f,
        (1 - s) * lr, (1 - s) * lg, (1 - s) * lb + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

private val SEPIA_MATRIX = floatArrayOf(
    0.393f, 0.769f, 0.189f, 0f, 0f,
    0.349f, 0.686f, 0.168f, 0f, 0f,
    0.272f, 0.534f, 0.131f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)

/**
 * Matriks warna gabungan kecerahan, kontras, saturasi, hitam putih, sepia, dan negatif, atau null bila
 * tidak ada efek warna yang aktif. Urutan tetap: kontras, kecerahan, saturasi, hitam putih, sepia, negatif.
 */
fun Map<String, Float>.colorMatrix(): FloatArray? {
    fun v(k: EffectKind): Float = this[k.key] ?: 0f
    val c = v(EffectKind.CONTRAST)
    val b = v(EffectKind.BRIGHTNESS)
    val sat = v(EffectKind.SATURATION)
    val gray = v(EffectKind.GRAYSCALE)
    val sepia = v(EffectKind.SEPIA)
    val neg = v(EffectKind.NEGATIVE)
    if (listOf(c, b, sat, gray, sepia, neg).all { kotlin.math.abs(it) < 1e-4f }) return null
    var m = IDENTITY
    if (kotlin.math.abs(c) >= 1e-4f) {
        val s = if (c >= 0f) 1f + 2f * c else 1f + c
        val o = 128f * (1f - s)
        m = concatColor(m, floatArrayOf(
            s, 0f, 0f, 0f, o,
            0f, s, 0f, 0f, o,
            0f, 0f, s, 0f, o,
            0f, 0f, 0f, 1f, 0f,
        ))
    }
    if (kotlin.math.abs(b) >= 1e-4f) {
        val o = 255f * b
        m = concatColor(m, floatArrayOf(
            1f, 0f, 0f, 0f, o,
            0f, 1f, 0f, 0f, o,
            0f, 0f, 1f, 0f, o,
            0f, 0f, 0f, 1f, 0f,
        ))
    }
    if (kotlin.math.abs(sat) >= 1e-4f) m = concatColor(m, saturationMatrix((1f + sat).coerceAtLeast(0f)))
    if (kotlin.math.abs(gray) >= 1e-4f) m = concatColor(m, lerpColor(saturationMatrix(0f), gray.coerceIn(0f, 1f)))
    if (kotlin.math.abs(sepia) >= 1e-4f) m = concatColor(m, lerpColor(SEPIA_MATRIX, sepia.coerceIn(0f, 1f)))
    if (kotlin.math.abs(neg) >= 1e-4f) {
        val t = neg.coerceIn(0f, 1f)
        val s = 1f - 2f * t
        val o = 255f * t
        m = concatColor(m, floatArrayOf(
            s, 0f, 0f, 0f, o,
            0f, s, 0f, 0f, o,
            0f, 0f, s, 0f, o,
            0f, 0f, 0f, 1f, 0f,
        ))
    }
    return m
}
