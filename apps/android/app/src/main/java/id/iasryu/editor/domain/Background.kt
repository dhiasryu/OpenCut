package id.iasryu.editor.domain

/*
 * Latar kanvas: selalu memenuhi bingkai, berada di bawah semua objek, dan tidak bisa dipindah.
 */

/** Latar kanvas: satu warna, transparansinya, dan gambar opsional yang menutupinya. */
data class Background(
    /** Warna ARGB. */
    val color: Int = 0xFF000000.toInt(),
    /** 1 = penuh, 0 = tembus pandang. */
    val alpha: Float = 1f,
    /** Berkas gambar; kosong berarti hanya warna. */
    val uri: String = "",
) {
    val hasImage get() = uri.isNotBlank()
}

/** Bagian bingkai yang ditempati gambar klip; sisanya diisi latar kanvas. */
data class FitRect(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Bagian bingkai yang ditempati gambar klip berukuran sourceWidth x sourceHeight saat
 * dipaskan utuh (bukan dipenuhi), sama dengan perhitungan pemutar dan ekspor.
 * Null bila gambar memenuhi seluruh bingkai, sehingga latar tidak akan terlihat.
 */
fun backgroundFitRect(frameWidth: Int, frameHeight: Int, sourceWidth: Int, sourceHeight: Int): FitRect? {
    if (frameWidth <= 0 || frameHeight <= 0 || sourceWidth <= 0 || sourceHeight <= 0) return null
    val scale = minOf(frameWidth.toFloat() / sourceWidth, frameHeight.toFloat() / sourceHeight)
    val w = (sourceWidth * scale).toInt().coerceIn(1, frameWidth)
    val h = (sourceHeight * scale).toInt().coerceIn(1, frameHeight)
    if (w >= frameWidth && h >= frameHeight) return null
    return FitRect((frameWidth - w) / 2, (frameHeight - h) / 2, w, h)
}
