package id.iasryu.editor.domain

/*
 * Logika timeline murni: tanpa Android dan Media3, agar bisa diuji
 * dan kelak dipindah ke Rust.
 *
 * Tidak ada lagi klip video utama. Proyek adalah kanvas: latar, teks, foto, video, dan audio.
 * Panjang video mengikuti objek yang paling belakang.
 */

const val MIN_CLIP_MS = 500L
const val IMAGE_DEFAULT_MS = 3000L
const val IMAGE_MAX_MS = 30_000L

/** Panjang kanvas awal untuk proyek baru; objek bebas melebihinya. */
const val CANVAS_MIN_MS = 3000L

/** Berkas media pada timeline. Tidak disimpan sebagai klip; dibuat dari objek untuk pemutar. */
data class Clip(
    val uri: String,
    val sourceMs: Long,
    val startMs: Long,
    val endMs: Long,
    val isImage: Boolean = false,
    val mime: String = "",
) {
    val lengthMs get() = endMs - startMs

    /** Bingkai latar tanpa berkas: hanya latar kanvas dan objek di atasnya. */
    val isCanvas get() = isImage && uri.isBlank()
}

/** Bingkai latar sepanjang lengthMs; Media3 membutuhkannya sebagai acuan pratinjau dan ekspor. */
fun canvasClip(lengthMs: Long) = Clip(
    uri = "",
    sourceMs = lengthMs.coerceAtLeast(0L),
    startMs = 0L,
    endMs = lengthMs.coerceAtLeast(0L),
    isImage = true,
)

enum class AspectRatio(val label: String, val width: Int, val height: Int) {
    PORTRAIT("9:16", 9, 16),
    FEED("4:5", 4, 5),
    SQUARE("1:1", 1, 1),
    LANDSCAPE("16:9", 16, 9),
    CLASSIC("4:3", 4, 3),
}

/** Semua pilihan edit. Setiap perubahan menghasilkan salinan baru. */
data class Project(
    val ratio: AspectRatio = AspectRatio.PORTRAIT,
    val texts: List<TextItem> = emptyList(),
    val audios: List<AudioItem> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val hidden: Set<Track> = emptySet(),
    /** Latar kanvas; selalu memenuhi bingkai dan berada di bawah semua objek. */
    val background: Background = Background(),
    /** Resolusi ekspor (sisi pendek), disimpan dari dialog proyek baru. */
    val resolution: Int = 1080,
    /** Frame rate ekspor, disimpan dari dialog proyek baru. */
    val fps: Int = 30,
    /** Panjang kanvas yang diinginkan pengguna; objek boleh melebihinya. */
    val lengthMs: Long = 0L,
) {
    val isEmpty get() = texts.isEmpty() && images.isEmpty() && videos.isEmpty() && audios.isEmpty()

    /** Akhir objek teks, foto, atau video yang paling belakang. Audio tidak memanjangkan video. */
    val itemsEndMs get() = maxOf(
        texts.maxOfOrNull { it.endMs } ?: 0L,
        images.maxOfOrNull { it.endMs } ?: 0L,
        videos.maxOfOrNull { it.endMs } ?: 0L,
    )

    /** Panjang video: objek paling belakang, atau panjang kanvas, dengan batas minimum. */
    val totalMs get() = maxOf(itemsEndMs, lengthMs, CANVAS_MIN_MS)

    /**
     * Satu-satunya media acuan pemutar dan ekspor: bingkai latar sepanjang video.
     * Tidak bisa dipilih, dipotong, atau dipindah karena bukan objek.
     */
    val clips: List<Clip> get() = listOf(canvasClip(totalMs))

    fun clipAt(index: Int): Clip? = clips.getOrNull(index)

    fun offsetOf(index: Int) = if (index <= 0) 0L else totalMs

    /** Posisi pemutar selalu di bingkai latar; hanya satu media acuan. */
    fun locate(ms: Long): Pair<Int, Long> = 0 to ms.coerceIn(0L, totalMs)
}
