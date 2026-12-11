package id.iasryu.editor.domain

/*
 * Teks bebas di timeline. Waktunya mengacu pada timeline gabungan,
 * tidak terikat pada klip mana pun.
 */

const val TEXT_DEFAULT_MS = 3000L
const val TEXT_WHITE = 0xFFFFFFFF.toInt()
const val TEXT_OUTLINE_DEFAULT = 0xFF000000.toInt()
const val TEXT_SHADOW_DEFAULT = 0xFF000000.toInt()

/** Putaran teks searah jarum jam, dalam derajat. */
const val TEXT_ROTATION_MIN = -180f
const val TEXT_ROTATION_MAX = 180f

/** Lebar garis tepi terhadap tinggi huruf; 0 berarti tanpa garis tepi. */
const val TEXT_OUTLINE_MIN = 0f
const val TEXT_OUTLINE_MAX = 0.14f

/** Radius bayangan terhadap tinggi huruf; 0 berarti tanpa bayangan. */
const val TEXT_SHADOW_MIN = 0f
const val TEXT_SHADOW_MAX = 0.25f

/** Rupa huruf yang tersedia tanpa memuat berkas huruf tambahan. */
enum class TextFont(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono"),
    CURSIVE("Cursive"),
}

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
    val font: TextFont = TextFont.SANS,
    /** Berkas huruf dari penyimpanan ponsel; bila diisi, [font] tidak dipakai. */
    val fontPath: String? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    /** Lebar garis tepi terhadap tinggi huruf; 0 = tanpa garis tepi. */
    val outline: Float = 0f,
    val outlineColor: Int = TEXT_OUTLINE_DEFAULT,
    /** Radius bayangan terhadap tinggi huruf; 0 = tanpa bayangan. */
    val shadow: Float = 0f,
    val shadowColor: Int = TEXT_SHADOW_DEFAULT,
    /** Keyframe per properti (lihat Tracks.kt); kosong = nilai tetap. */
    val tracks: Tracks = emptyMap(),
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
    val newId = nextTextId()
    // item baru otomatis berada di baris paling atas
    return copy(texts = texts + TextItem(newId, content, start, end, lane = -newId.toInt()))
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
    val start = startMs.coerceIn(0L, (it.endMs - MIN_CLIP_MS).coerceAtLeast(0L))
    it.copy(startMs = start, tracks = it.tracks.shiftedAll(it.startMs - start))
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
    val second = item.copy(id = nextTextId(), startMs = positionMs, tracks = item.tracks.shiftedAll(item.startMs - positionMs))
    return updateText(id) { it.copy(endMs = positionMs) }.let { it.copy(texts = it.texts + second) }
}

/** Salinan diletakkan sedikit di bawah aslinya agar terlihat. Id salinan = id terbesar. */
fun Project.duplicateText(id: Long): Project {
    val item = text(id) ?: return this
    return copy(texts = texts + item.copy(id = nextTextId(), y = (item.y + 0.1f).coerceAtMost(1f), locked = false))
}
