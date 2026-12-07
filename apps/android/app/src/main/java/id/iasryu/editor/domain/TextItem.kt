package id.iasryu.editor.domain

/*
 * Teks bebas di timeline. Waktunya mengacu pada timeline gabungan,
 * tidak terikat pada klip mana pun.
 */

const val TEXT_DEFAULT_MS = 3000L
const val TEXT_WHITE = 0xFFFFFFFF.toInt()

/** Putaran teks searah jarum jam, dalam derajat. */
const val TEXT_ROTATION_MIN = -180f
const val TEXT_ROTATION_MAX = 180f

data class TextItem(
    override val id: Long,
    val content: String,
    override val startMs: Long,
    override val endMs: Long,
    val color: Int = TEXT_WHITE,
    /** Pengali ukuran dasar (sisi terpendek bingkai / 18). */
    val size: Float = 1f,
    /** Titik tengah teks, 0..1 dari kiri dan dari atas. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    override val lane: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    /** Putaran searah jarum jam di sekitar titik tengah teks, dalam derajat. */
    val rotation: Float = 0f,
) : Timed {
    val lengthMs get() = endMs - startMs
    fun visibleAt(ms: Long) = ms >= startMs && ms < endMs
}

fun Project.text(id: Long?) = texts.firstOrNull { it.id == id }

private fun Project.nextTextId() = (texts.maxOfOrNull { it.id } ?: 0L) + 1

fun Project.addText(positionMs: Long, content: String): Project {
    if (totalMs < MIN_CLIP_MS) return this
    val start = positionMs.coerceIn(0L, totalMs - MIN_CLIP_MS)
    val end = minOf(start + TEXT_DEFAULT_MS, totalMs)
    return copy(texts = texts + TextItem(nextTextId(), content, start, end))
}

fun Project.updateText(id: Long, change: (TextItem) -> TextItem) =
    copy(texts = texts.map { if (it.id == id && !it.locked) change(it) else it })

fun Project.removeText(id: Long) = copy(texts = texts.filterNot { it.id == id && !it.locked })

/** Menggeser teks tanpa mengubah lamanya. */
fun Project.moveText(id: Long, startMs: Long) = updateText(id) {
    val start = startMs.coerceIn(0L, (totalMs - it.lengthMs).coerceAtLeast(0L))
    it.copy(startMs = start, endMs = start + it.lengthMs)
}

/** Menarik pegangan kiri. */
fun Project.setTextStart(id: Long, startMs: Long) = updateText(id) {
    it.copy(startMs = startMs.coerceIn(0L, (it.endMs - MIN_CLIP_MS).coerceAtLeast(0L)))
}

/**
 * Menarik pegangan kanan. Tidak dibatasi akhir klip: teks yang paling belakang
 * memanjangkan video, dan sisa waktunya diisi latar kanvas.
 */
fun Project.setTextEnd(id: Long, endMs: Long) = updateText(id) {
    it.copy(endMs = endMs.coerceAtLeast(it.startMs + MIN_CLIP_MS))
}

fun Project.canSplitText(id: Long, positionMs: Long): Boolean {
    val item = text(id) ?: return false
    if (item.locked) return false
    return positionMs - item.startMs >= MIN_CLIP_MS && item.endMs - positionMs >= MIN_CLIP_MS
}

fun Project.splitText(id: Long, positionMs: Long): Project {
    if (!canSplitText(id, positionMs)) return this
    val item = text(id)!!
    val second = item.copy(id = nextTextId(), startMs = positionMs)
    return updateText(id) { it.copy(endMs = positionMs) }.let { it.copy(texts = it.texts + second) }
}

/** Salinan diletakkan sedikit di bawah aslinya agar terlihat. Id salinan = id terbesar. */
fun Project.duplicateText(id: Long): Project {
    val item = text(id) ?: return this
    return copy(texts = texts + item.copy(id = nextTextId(), y = (item.y + 0.1f).coerceAtMost(1f), locked = false))
}

/** Teks, audio, dan foto yang tertinggal di luar video setelah klip diperpendek ditarik kembali agar terjangkau. */
fun Project.keepItemsReachable(): Project {
    val latest = (totalMs - MIN_CLIP_MS).coerceAtLeast(0L)
    return copy(
        texts = texts.map {
            if (it.startMs <= latest) it
            else it.copy(startMs = latest, endMs = latest + minOf(it.lengthMs, MIN_CLIP_MS))
        },
        images = images.map {
            if (it.startMs <= latest) it
            else it.copy(startMs = latest, endMs = latest + minOf(it.lengthMs, MIN_CLIP_MS))
        },
        videos = videos.map {
            if (it.startMs <= latest) it
            else it.copy(startMs = latest, endMs = latest + minOf(it.lengthMs, MIN_CLIP_MS))
        },
        audios = audios.map {
            if (it.startMs <= latest) it
            else it.copy(startMs = latest, endMs = latest + (it.endMs - it.startMs))
        },
    )
}
