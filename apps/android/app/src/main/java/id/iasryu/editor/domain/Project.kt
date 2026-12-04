package id.iasryu.editor.domain

/*
 * Logika timeline murni: tanpa Android dan Media3, agar bisa diuji
 * dan kelak dipindah ke Rust.
 */

const val MIN_CLIP_MS = 500L

/** Potongan dari satu video sumber, dalam milidetik. */
data class Clip(val uri: String, val sourceMs: Long, val startMs: Long, val endMs: Long) {
    val lengthMs get() = endMs - startMs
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
    val crop: Boolean = false,
    val mute: Boolean = false,
    val text: String = "",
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
        list[at] = clip.copy(endMs = point)
        list.add(at + 1, clip.copy(startMs = point))
        return copy(clips = list, selected = at + 1)
    }

    fun removeSelected(): Project {
        if (clips.size <= 1) return this
        val list = clips.filterIndexed { i, _ -> i != selectedIndex }
        return copy(clips = list, selected = selectedIndex.coerceAtMost(list.lastIndex))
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
        return copy(clips = list)
    }
}
