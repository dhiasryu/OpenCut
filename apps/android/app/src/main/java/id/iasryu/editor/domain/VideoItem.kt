package id.iasryu.editor.domain

/*
 * Video sebagai lapisan di atas video utama (stiker bergerak / potongan video lain).
 * Waktunya mengacu pada timeline gabungan, tidak terikat pada klip mana pun.
 * Hanya gambar yang ditampilkan; suara overlay tidak diputar (untuk kinerja).
 */

const val VIDEO_LAYER_DEFAULT_MS = 3000L
const val VIDEO_SCALE_MIN = 0.1f
const val VIDEO_SCALE_MAX = 10f
const val VIDEO_ROTATION_MIN = -180f
const val VIDEO_ROTATION_MAX = 180f

data class VideoItem(
    override val id: Long,
    val uri: String,
    val sourceMs: Long,
    override val startMs: Long,
    override val endMs: Long,
    /** Titik mulai di dalam berkas video overlay. */
    val offsetMs: Long = 0L,
    /** Titik tengah video, 0..1 dari kiri dan dari atas bingkai. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** Lebar video dibanding lebar bingkai; tingginya mengikuti bentuk asli video. */
    val scale: Float = 0.5f,
    /** 0..1; 0 berarti tidak terlihat. */
    val alpha: Float = 1f,
    /** Putaran searah jarum jam di sekitar titik tengah, dalam derajat. */
    val rotation: Float = 0f,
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
    /** Akhir yang benar-benar tampil pada video sepanjang videoMs. */
    fun endIn(videoMs: Long) = minOf(endMs, videoMs).coerceAtLeast(startMs)
}

fun Project.video(id: Long?) = videos.firstOrNull { it.id == id }

private fun Project.nextVideoId() = (videos.maxOfOrNull { it.id } ?: 0L) + 1

private fun Project.latestVideoStart() = (totalMs - MIN_CLIP_MS).coerceAtLeast(0L)

fun Project.addVideo(uri: String, sourceMs: Long, positionMs: Long): Project {
    if (totalMs < MIN_CLIP_MS) return this
    val start = positionMs.coerceIn(0L, latestVideoStart())
    val newId = nextVideoId()
    val length = minOf(sourceMs.coerceAtLeast(MIN_CLIP_MS), VIDEO_LAYER_DEFAULT_MS)
    // item baru otomatis berada di baris paling atas
    return copy(videos = videos + VideoItem(newId, uri, sourceMs, start, start + length, lane = -newId.toInt()))
}

fun Project.updateVideo(id: Long, change: (VideoItem) -> VideoItem) =
    copy(videos = videos.map { if (it.id == id && !it.locked) change(it) else it })

fun Project.removeVideo(id: Long) = copy(videos = videos.filterNot { it.id == id && !it.locked })

/** Mengganti berkas video; waktu, posisi, dan pengaturan tetap (dipendekkan bila perlu). */
fun Project.replaceVideo(id: Long, uri: String, sourceMs: Long) = updateVideo(id) {
    val length = minOf(it.endIn(totalMs) - it.startMs, sourceMs).coerceAtLeast(MIN_CLIP_MS)
    it.copy(uri = uri, sourceMs = sourceMs, offsetMs = 0L, endMs = it.startMs + length)
}

/** Menggeser video tanpa mengubah lamanya. */
fun Project.moveVideo(id: Long, startMs: Long) = updateVideo(id) {
    val start = startMs.coerceIn(0L, (totalMs - it.lengthMs).coerceAtLeast(0L))
    it.copy(startMs = start, endMs = start + it.lengthMs)
}

/** Menarik pegangan kiri. */
fun Project.setVideoStart(id: Long, startMs: Long) = updateVideo(id) {
    val lowest = (it.startMs - it.offsetMs).coerceAtLeast(0L)
    val highest = (it.endIn(totalMs) - MIN_CLIP_MS).coerceAtLeast(lowest)
    val start = startMs.coerceIn(lowest, highest)
    it.copy(startMs = start, offsetMs = it.offsetMs + (start - it.startMs), tracks = it.tracks.shiftedAll(it.startMs - start))
}

/** Menarik pegangan kanan. */
fun Project.setVideoEnd(id: Long, endMs: Long) = updateVideo(id) {
    val lowest = it.startMs + MIN_CLIP_MS
    val highest = minOf(it.startMs + it.sourceMs - it.offsetMs, totalMs).coerceAtLeast(lowest)
    it.copy(endMs = endMs.coerceIn(lowest, highest))
}

/** Mengubah titik mulai di dalam berkas tanpa memindahkan video di timeline. */
fun Project.setVideoOffset(id: Long, offsetMs: Long) = updateVideo(id) {
    val offset = offsetMs.coerceIn(0L, (it.sourceMs - MIN_CLIP_MS).coerceAtLeast(0L))
    val length = it.endMs - it.startMs
    val wholeTail = length >= it.sourceMs - it.offsetMs
    val available = it.sourceMs - offset
    it.copy(offsetMs = offset, endMs = it.startMs + if (wholeTail) available else minOf(length, available))
}

fun Project.canSplitVideo(id: Long, positionMs: Long): Boolean {
    val item = video(id) ?: return false
    if (item.locked) return false
    return positionMs - item.startMs >= MIN_CLIP_MS && item.endIn(totalMs) - positionMs >= MIN_CLIP_MS
}

fun Project.splitVideo(id: Long, positionMs: Long): Project {
    if (!canSplitVideo(id, positionMs)) return this
    val item = video(id)!!
    val second = item.copy(
        id = nextVideoId(),
        startMs = positionMs,
        offsetMs = item.offsetMs + (positionMs - item.startMs),
        tracks = item.tracks.shiftedAll(item.startMs - positionMs),
    )
    return updateVideo(id) { it.copy(endMs = positionMs) }
        .let { it.copy(videos = it.videos + second) }
}

/** Salinan digeser sedikit agar terlihat. Id salinan = id terbesar. */
fun Project.duplicateVideo(id: Long): Project {
    val item = video(id) ?: return this
    return copy(
        videos = videos + item.copy(
            id = nextVideoId(),
            x = (item.x + 0.08f).coerceAtMost(1f),
            y = (item.y + 0.08f).coerceAtMost(1f),
            locked = false,
        )
    )
}