package id.iasryu.editor.domain

/*
 * Latar kanvas: selalu memenuhi bingkai, berada di bawah semua objek, dan tidak bisa dipindah.
 */

/** Latar kanvas: satu warna dan gambar opsional yang menutupinya. */
data class Background(
    /** Warna ARGB. */
    val color: Int = 0xFF000000.toInt(),
    /** Berkas gambar; kosong berarti hanya warna. */
    val uri: String = "",
) {
    val hasImage get() = uri.isNotBlank()
}
