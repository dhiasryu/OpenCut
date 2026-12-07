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
