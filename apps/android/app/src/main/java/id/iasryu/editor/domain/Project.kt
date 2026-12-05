package id.iasryu.editor.domain

/*
 * Logika timeline murni: tanpa Android dan Media3, agar bisa diuji
 * dan kelak dipindah ke Rust.
 */

const val MIN_CLIP_MS = 500L
const val IMAGE_DEFAULT_MS = 3000L
const val IMAGE_MAX_MS = 30_000L

/** Potongan dari satu video sumber, dalam milidetik. */
data class Clip(
    val uri: String,
    val sourceMs: Long,
    val startMs: Long,
    val endMs: Long,
    val volume: Float = 1f,
    val crop: Boolean = false,
    val intro: Transition = Transition.NONE,
    val outro: Transition = Transition.NONE,
    val isImage: Boolean = false,
    val mime: String = "",
) {
    val lengthMs get() = endMs - startMs
}

const val FADE_MS = 1500L

/** Musik latar. startMs adalah titik mulai di dalam berkas musik. */
data class Music(
    val uri: String,
    val sourceMs: Long,
    val startMs: Long = 0L,
    val volume: Float = 0.8f,
    val fadeIn: Boolean = false,
    val fadeOut: Boolean = false,
) {
    /** Lama musik terdengar pada video sepanjang videoMs. */
    fun playMs(videoMs: Long) = minOf(sourceMs - startMs, videoMs).coerceAtLeast(0L)

    /** Volume pada posisi video tertentu, termasuk fade. */
    fun gainAt(positionMs: Long, videoMs: Long): Float {
        val length = playMs(videoMs)
        if (positionMs < 0 || positionMs >= length) return 0f
        var gain = volume
        if (fadeIn) gain *= (positionMs.toFloat() / FADE_MS).coerceAtMost(1f)
        if (fadeOut) gain *= ((length - positionMs).toFloat() / FADE_MS).coerceAtMost(1f)
        return gain
    }
}

enum class AspectRatio(val label: String, val width: Int, val height: Int) {
    PORTRAIT("9:16", 9, 16),
    FEED("4:5", 4, 5),
    SQUARE("1:1", 1, 1),
    LANDSCAPE("16:9", 16, 9),
}

/** Semua pilihan edit. Setiap perubahan menghasilkan salinan baru. */
data class Project(
    val clips: List<Clip> = emptyList(),
    val selected: Int = 0,
    val ratio: AspectRatio = AspectRatio.PORTRAIT,
    val music: Music? = null,
    val texts: List<TextItem> = emptyList(),
) {
    val totalMs get() = clips.sumOf { it.lengthMs }
    val selectedIndex get() = selected.coerceIn(0, (clips.size - 1).coerceAtLeast(0))

    /** Waktu mulai klip pada timeline gabungan. */
    fun offsetOf(index: Int) = clips.take(index).sumOf { it.lengthMs }

    /** Mengembalikan (nomor klip, posisi di dalam klip). */
    fun locate(ms: Long): Pair<Int, Long> {
        var rest = ms.coerceIn(0L, totalMs)
        clips.forEachIndexed { i, clip ->
            if (rest < clip.lengthMs || i == clips.lastIndex) return i to rest
            rest -= clip.lengthMs
        }
        return 0 to 0L
    }

    fun append(added: List<Clip>) = copy(clips = clips + added, selected = clips.size)

    fun canSplit(positionMs: Long): Boolean {
        if (clips.isEmpty()) return false
        val (at, inside) = locate(positionMs)
        return inside >= MIN_CLIP_MS && clips[at].lengthMs - inside >= MIN_CLIP_MS
    }

    fun split(positionMs: Long): Project {
        if (!canSplit(positionMs)) return this
        val (at, inside) = locate(positionMs)
        val clip = clips[at]
        val point = clip.startMs + inside
        val list = clips.toMutableList()
        // efek masuk tetap di bagian awal, efek keluar di bagian akhir
        list[at] = clip.copy(endMs = point, outro = Transition.NONE)
        list.add(at + 1, clip.copy(startMs = point, intro = Transition.NONE))
        return copy(clips = list, selected = at + 1)
    }

    fun updateSelected(change: (Clip) -> Clip): Project {
        if (clips.isEmpty()) return this
        return copy(clips = clips.mapIndexed { i, clip -> if (i == selectedIndex) change(clip) else clip })
    }

    /** Pengaturan dari menu umum berlaku ke semua klip. */
    fun updateAll(change: (Clip) -> Clip) = copy(clips = clips.map(change))

    fun duplicateSelected(): Project {
        val clip = clips.getOrNull(selectedIndex) ?: return this
        val list = clips.toMutableList()
        list.add(selectedIndex + 1, clip)
        return copy(clips = list, selected = selectedIndex + 1)
    }

    fun removeSelected(): Project {
        if (clips.size <= 1) return this
        val list = clips.filterIndexed { i, _ -> i != selectedIndex }
        return copy(clips = list, selected = selectedIndex.coerceAtMost(list.lastIndex)).keepTextsReachable()
    }

    /** Menukar klip terpilih dengan tetangganya (step -1 atau 1). */
    fun moveSelected(step: Int): Project {
        val from = selectedIndex
        val to = from + step
        if (from !in clips.indices || to !in clips.indices) return this
        val list = clips.toMutableList()
        list[from] = list[to].also { list[to] = list[from] }
        return copy(clips = list, selected = to)
    }

    fun trim(index: Int, startMs: Long, endMs: Long): Project {
        val clip = clips.getOrNull(index) ?: return this
        val start = startMs.coerceAtLeast(0L)
        val end = endMs.coerceAtMost(clip.sourceMs)
        if (end - start < MIN_CLIP_MS) return this
        val list = clips.toMutableList()
        list[index] = clip.copy(startMs = start, endMs = end)
        return copy(clips = list).keepTextsReachable()
    }
}
