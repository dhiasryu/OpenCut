package id.iasryu.editor.domain

/*
 * Foto sebagai lapisan di atas video. Waktunya mengacu pada timeline gabungan,
 * tidak terikat pada klip mana pun. Posisi, ukuran, dan transparansinya
 * dipakai bersama oleh pratinjau dan ekspor.
 */

const val IMAGE_LAYER_DEFAULT_MS = 3000L

/** Lebar gambar dibanding lebar bingkai video. */
const val IMAGE_SCALE_MIN = 0.1f
const val IMAGE_SCALE_MAX = 10f

/** Putaran foto searah jarum jam, dalam derajat. */
const val IMAGE_ROTATION_MIN = -180f
const val IMAGE_ROTATION_MAX = 180f

/**
 * Bentuk potong (masker) foto. Hanya bagian dalam bentuk yang tampil dan ikut diekspor.
 * Nama enum dipakai sebagai nilai di berkas proyek, jadi jangan diganti.
 */
enum class PhotoShape(val label: String) {
    RECT("Kotak"),
    ROUNDED("Sudut bulat"),
    CIRCLE("Lingkaran"),
}

/** Jari-jari sudut `ROUNDED`, dalam persen dari sisi terpendek foto. */
const val PHOTO_ROUND_PERCENT = 18

/** Jari-jari sudut dalam piksel bingkai; dipakai pratinjau dan ekspor agar hasilnya sama. */
fun photoCornerRadius(shortSide: Float): Float = shortSide * PHOTO_ROUND_PERCENT / 100f

data class ImageItem(
    override val id: Long,
    val uri: String,
    override val startMs: Long,
    override val endMs: Long,
    /** Titik tengah gambar, 0..1 dari kiri dan dari atas bingkai. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** Lebar gambar dibanding lebar bingkai; tingginya mengikuti bentuk asli foto. */
    val scale: Float = 0.5f,
    /** 0..1; 0 berarti tidak terlihat. */
    val alpha: Float = 1f,
    /** Putaran searah jarum jam di sekitar titik tengah foto, dalam derajat. */
    val rotation: Float = 0f,
    /** Bentuk potong; `RECT` berarti foto tampil utuh. */
    val shape: PhotoShape = PhotoShape.RECT,
    /** Pengali tinggi terhadap bentuk asli; 1 = tinggi mengikuti bentuk asli (lihat Transform.kt). */
    val stretch: Float = 1f,
    /** Kemiringan mendatar dan tegak dalam derajat; 0 = tidak miring. */
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    override val lane: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    /** Keyframe per properti (lihat Tracks.kt); kosong = nilai tetap. */
    val tracks: Tracks = emptyMap(),
    /** Efek aktif: kunci EffectKind.key ke nilai dasar (lihat Effects.kt). */
    val fx: Map<String, Float> = emptyMap(),
) : Timed {
    val lengthMs get() = endMs - startMs
    fun visibleAt(ms: Long) = ms >= startMs && ms < endMs
}

fun Project.image(id: Long?) = images.firstOrNull { it.id == id }

private fun Project.nextImageId() = (images.maxOfOrNull { it.id } ?: 0L) + 1

private fun Project.latestImageStart() = (totalMs - MIN_CLIP_MS).coerceAtLeast(0L)

fun Project.addImage(uri: String, positionMs: Long): Project {
    if (totalMs < MIN_CLIP_MS) return this
    val start = positionMs.coerceIn(0L, latestImageStart())
    val end = minOf(start + IMAGE_LAYER_DEFAULT_MS, totalMs)
    val newId = nextImageId()
    // item baru otomatis berada di baris paling atas
    return copy(images = images + ImageItem(newId, uri, start, end, lane = -newId.toInt()))
}

fun Project.updateImage(id: Long, change: (ImageItem) -> ImageItem) =
    copy(images = images.map { if (it.id == id && !it.locked) change(it) else it })

fun Project.removeImage(id: Long) = copy(images = images.filterNot { it.id == id && !it.locked })

/** Mengganti berkas foto; waktu, posisi, dan pengaturan tetap. */
fun Project.replaceImage(id: Long, uri: String) = updateImage(id) { it.copy(uri = uri) }

/** Menggeser foto tanpa mengubah lamanya. */
fun Project.moveImage(id: Long, startMs: Long) = updateImage(id) {
    val start = startMs.coerceIn(0L, (totalMs - it.lengthMs).coerceAtLeast(0L))
    it.copy(startMs = start, endMs = start + it.lengthMs)
}

/** Menarik pegangan kiri. */
fun Project.setImageStart(id: Long, startMs: Long) = updateImage(id) {
    val start = startMs.coerceIn(0L, (it.endMs - MIN_CLIP_MS).coerceAtLeast(0L))
    it.copy(startMs = start, tracks = it.tracks.shiftedAll(it.startMs - start))
}

/**
 * Menarik pegangan kanan. Tidak dibatasi akhir klip: foto yang paling belakang
 * memanjangkan video, dan sisa waktunya diisi latar kanvas.
 */
fun Project.setImageEnd(id: Long, endMs: Long) = updateImage(id) {
    it.copy(endMs = endMs.coerceAtLeast(it.startMs + MIN_CLIP_MS))
}

/** Memotong foto menjadi dua bagian di posisi tertentu; pengaturan tampilannya ikut ke kedua bagian. */
fun Project.canSplitImage(id: Long, positionMs: Long): Boolean {
    val item = image(id) ?: return false
    if (item.locked) return false
    return positionMs - item.startMs >= MIN_CLIP_MS && item.endMs - positionMs >= MIN_CLIP_MS
}

fun Project.splitImage(id: Long, positionMs: Long): Project {
    if (!canSplitImage(id, positionMs)) return this
    val item = image(id)!!
    val second = item.copy(id = nextImageId(), startMs = positionMs, tracks = item.tracks.shiftedAll(item.startMs - positionMs))
    return updateImage(id) { it.copy(endMs = positionMs) }.let { it.copy(images = it.images + second) }
}

/** Salinan digeser sedikit agar terlihat. Id salinan = id terbesar. */
fun Project.duplicateImage(id: Long): Project {
    val item = image(id) ?: return this
    return copy(
        images = images + item.copy(
            id = nextImageId(),
            x = (item.x + 0.08f).coerceAtMost(1f),
            y = (item.y + 0.08f).coerceAtMost(1f),
            locked = false,
        )
    )
}
