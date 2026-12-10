package id.iasryu.editor.domain

/*
 * Audio bebas di timeline. Bisa lebih dari satu dan boleh bertumpuk (suaranya dicampur).
 * Bagian yang melewati akhir video tidak diputar.
 */

const val FADE_MS = 1500L

data class AudioItem(
    override val id: Long,
    val uri: String,
    val sourceMs: Long,
    override val startMs: Long,
    override val endMs: Long,
    /** Titik mulai di dalam berkas audio. */
    val offsetMs: Long = 0L,
    val volume: Float = 0.8f,
    val fadeIn: Boolean = false,
    val fadeOut: Boolean = false,
    override val lane: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    /** Keyframe volume (waktu relatif terhadap [startMs]); kosong berarti volume tetap [volume]. */
    val volumeKeys: List<Keyframe> = emptyList(),
) : Timed {
    /** Akhir yang benar-benar terdengar pada video sepanjang videoMs. */
    fun endIn(videoMs: Long) = minOf(endMs, videoMs).coerceAtLeast(startMs)

    /** Volume pada posisi timeline tertentu, termasuk fade. */
    fun gainAt(positionMs: Long, videoMs: Long): Float {
        val end = endIn(videoMs)
        if (positionMs < startMs || positionMs >= end) return 0f
        var gain = if (volumeKeys.isEmpty()) volume else volumeKeys.valueAt(positionMs - startMs, volume).coerceIn(0f, 1f)
        if (fadeIn) gain *= ((positionMs - startMs).toFloat() / FADE_MS).coerceAtMost(1f)
        if (fadeOut) gain *= ((end - positionMs).toFloat() / FADE_MS).coerceAtMost(1f)
        return gain
    }
}

fun Project.audio(id: Long?) = audios.firstOrNull { it.id == id }

private fun Project.nextAudioId() = (audios.maxOfOrNull { it.id } ?: 0L) + 1

private fun Project.latestStart() = (totalMs - MIN_CLIP_MS).coerceAtLeast(0L)

fun Project.addAudio(uri: String, sourceMs: Long, positionMs: Long): Project {
    val newId = nextAudioId()
    val start = positionMs.coerceIn(0L, latestStart())
    // item baru otomatis berada di baris paling atas
    return copy(audios = audios + AudioItem(newId, uri, sourceMs, start, start + sourceMs, lane = -newId.toInt()))
}

fun Project.updateAudio(id: Long, change: (AudioItem) -> AudioItem) =
    copy(audios = audios.map { if (it.id == id && !it.locked) change(it) else it })

fun Project.removeAudio(id: Long) = copy(audios = audios.filterNot { it.id == id && !it.locked })

/** Mengganti berkas; posisi dan pengaturan tetap. */
fun Project.replaceAudio(id: Long, uri: String, sourceMs: Long) = updateAudio(id) {
    val length = minOf(it.endIn(totalMs) - it.startMs, sourceMs).coerceAtLeast(MIN_CLIP_MS)
    it.copy(uri = uri, sourceMs = sourceMs, offsetMs = 0L, endMs = it.startMs + length)
}

fun Project.moveAudio(id: Long, startMs: Long) = updateAudio(id) {
    val start = startMs.coerceIn(0L, latestStart())
    it.copy(startMs = start, endMs = start + (it.endMs - it.startMs))
}

/** Pegangan kiri: memotong awal audio, bagian sisanya tetap pada waktunya. */
fun Project.setAudioStart(id: Long, startMs: Long) = updateAudio(id) {
    val lowest = (it.startMs - it.offsetMs).coerceAtLeast(0L)
    val highest = (it.endIn(totalMs) - MIN_CLIP_MS).coerceAtLeast(lowest)
    val start = startMs.coerceIn(lowest, highest)
    it.copy(startMs = start, offsetMs = it.offsetMs + (start - it.startMs), volumeKeys = it.volumeKeys.shifted(it.startMs - start))
}

/** Pegangan kanan: dibatasi panjang berkas dan akhir video. */
fun Project.setAudioEnd(id: Long, endMs: Long) = updateAudio(id) {
    val lowest = it.startMs + MIN_CLIP_MS
    val highest = minOf(it.startMs + it.sourceMs - it.offsetMs, totalMs).coerceAtLeast(lowest)
    it.copy(endMs = endMs.coerceIn(lowest, highest))
}

/** Mengubah titik mulai di dalam berkas tanpa memindahkan audio di timeline. */
fun Project.setAudioOffset(id: Long, offsetMs: Long) = updateAudio(id) {
    val offset = offsetMs.coerceIn(0L, (it.sourceMs - MIN_CLIP_MS).coerceAtLeast(0L))
    val length = it.endMs - it.startMs
    val wholeTail = length >= it.sourceMs - it.offsetMs
    val available = it.sourceMs - offset
    it.copy(offsetMs = offset, endMs = it.startMs + if (wholeTail) available else minOf(length, available))
}

fun Project.canSplitAudio(id: Long, positionMs: Long): Boolean {
    val item = audio(id) ?: return false
    if (item.locked) return false
    return positionMs - item.startMs >= MIN_CLIP_MS && item.endIn(totalMs) - positionMs >= MIN_CLIP_MS
}

fun Project.splitAudio(id: Long, positionMs: Long): Project {
    if (!canSplitAudio(id, positionMs)) return this
    val item = audio(id)!!
    // fade masuk tetap di bagian awal, fade keluar di bagian akhir
    val second = item.copy(
        id = nextAudioId(),
        startMs = positionMs,
        offsetMs = item.offsetMs + (positionMs - item.startMs),
        fadeIn = false,
        volumeKeys = item.volumeKeys.shifted(item.startMs - positionMs),
    )
    return updateAudio(id) { it.copy(endMs = positionMs, fadeOut = false) }
        .let { it.copy(audios = it.audios + second) }
}

/** Salinan diletakkan setelah aslinya bila masih ada ruang. Id salinan = id terbesar. */
fun Project.duplicateAudio(id: Long): Project {
    val item = audio(id) ?: return this
    val length = item.endMs - item.startMs
    val after = item.endIn(totalMs)
    val start = if (after <= latestStart()) after else item.startMs
    return copy(audios = audios + item.copy(id = nextAudioId(), startMs = start, endMs = start + length, locked = false))
}
