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
    /** Terkunci: tidak bisa diubah, dipindah, atau dihapus sampai dibuka. */
    val locked: Boolean = false,
    /** Disembunyikan: tanpa gambar dan suara, tetapi tetap menempati waktunya. */
    val hidden: Boolean = false,
) {
    val lengthMs get() = endMs - startMs

    /** Bingkai latar tanpa berkas: hanya menampilkan latar kanvas dan objek di atasnya. */
    val isCanvas get() = isImage && uri.isBlank()

    /** Hasil menarik pegangan kiri sejauh deltaMs (positif = ke kanan). */
    fun dragStart(deltaMs: Long): Clip =
        if (isImage) resizeImage(lengthMs - deltaMs)
        else copy(startMs = (startMs + deltaMs).coerceIn(0L, (endMs - MIN_CLIP_MS).coerceAtLeast(0L)))

    /** Hasil menarik pegangan kanan sejauh deltaMs. */
    fun dragEnd(deltaMs: Long): Clip =
        if (isImage) resizeImage(lengthMs + deltaMs)
        else copy(endMs = (endMs + deltaMs).coerceIn(startMs + MIN_CLIP_MS, maxOf(sourceMs, startMs + MIN_CLIP_MS)))

    // foto tidak punya posisi sumber, hanya lama tampil
    private fun resizeImage(length: Long) = copy(startMs = 0L, endMs = length.coerceIn(MIN_CLIP_MS, sourceMs))
}

/** Bingkai latar sepanjang lengthMs, dipakai setelah klip terakhir agar objek tetap tampil. */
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
    val clips: List<Clip> = emptyList(),
    val selected: Int = 0,
    val ratio: AspectRatio = AspectRatio.PORTRAIT,
    val texts: List<TextItem> = emptyList(),
    val audios: List<AudioItem> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val hidden: Set<Track> = emptySet(),
    /** Latar kanvas; selalu memenuhi bingkai, di bawah semua objek, dan tidak bisa dipindah. */
    val background: Background = Background(),
) {
    /** Panjang seluruh klip dasar, tanpa bingkai latar tambahan. */
    val clipMs get() = clips.sumOf { it.lengthMs }

    /** Akhir objek teks, foto, atau video yang paling belakang. Audio tidak memanjangkan video. */
    val itemsEndMs get() = maxOf(
        texts.maxOfOrNull { it.endMs } ?: 0L,
        images.maxOfOrNull { it.endMs } ?: 0L,
        videos.maxOfOrNull { it.endMs } ?: 0L,
    )

    /**
     * Panjang video mengikuti objek yang paling belakang, bukan klip. Klip hanya mengisi
     * bagian awal timeline; sisanya bingkai latar kanvas beserta objek di atasnya.
     */
    val totalMs get() = maxOf(clipMs, itemsEndMs)

    /** Sisa waktu setelah klip terakhir; diisi latar kanvas. */
    val padMs get() = (totalMs - clipMs).coerceAtLeast(0L)

    /** Klip yang dipakai pemutar dan ekspor: klip dasar, lalu bingkai latar bila perlu. */
    fun playbackClips(): List<Clip> = if (padMs > 0L) clips + canvasClip(padMs) else clips

    /** Klip pada urutan tertentu; urutan setelah klip terakhir adalah bingkai latar. */
    fun clipAt(index: Int): Clip? {
        clips.getOrNull(index)?.let { return it }
        return if (index == clips.size && padMs > 0L) canvasClip(padMs) else null
    }

    val selectedIndex get() = selected.coerceIn(0, (clips.size - 1).coerceAtLeast(0))

    /** Waktu mulai klip pada timeline gabungan. */
    fun offsetOf(index: Int) = clips.take(index).sumOf { it.lengthMs }

    /** Mengembalikan (nomor klip, posisi di dalam klip); nomor clips.size berarti bingkai latar. */
    fun locate(ms: Long): Pair<Int, Long> {
        if (padMs > 0L && ms >= clipMs) return clips.size to (ms - clipMs)
        if (clips.isEmpty()) return 0 to 0L
        var rest = ms.coerceIn(0L, clipMs)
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
        if (clips[at].locked) return false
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
        return copy(clips = clips.mapIndexed { i, clip -> if (i == selectedIndex && !clip.locked) change(clip) else clip })
    }

    /** Pengaturan dari menu umum berlaku ke semua klip. */
    fun updateAll(change: (Clip) -> Clip) = copy(clips = clips.map { if (it.locked) it else change(it) })

    fun duplicateSelected(): Project {
        val clip = clips.getOrNull(selectedIndex) ?: return this
        val list = clips.toMutableList()
        list.add(selectedIndex + 1, clip.copy(locked = false))
        return copy(clips = list, selected = selectedIndex + 1)
    }

    fun removeSelected(): Project {
        if (clips.size <= 1 || clips[selectedIndex].locked) return this
        val list = clips.filterIndexed { i, _ -> i != selectedIndex }
        return copy(clips = list, selected = selectedIndex.coerceAtMost(list.lastIndex)).keepItemsReachable()
    }

    /** Menukar klip terpilih dengan tetangganya (step -1 atau 1). */
    fun moveSelected(step: Int): Project {
        val from = selectedIndex
        val to = from + step
        if (from !in clips.indices || to !in clips.indices) return this
        if (clips[from].locked || clips[to].locked) return this
        val list = clips.toMutableList()
        list[from] = list[to].also { list[to] = list[from] }
        return copy(clips = list, selected = to)
    }

    fun trim(index: Int, startMs: Long, endMs: Long): Project {
        val clip = clips.getOrNull(index) ?: return this
        if (clip.locked) return this
        val start = startMs.coerceAtLeast(0L)
        val end = endMs.coerceAtMost(clip.sourceMs)
        if (end - start < MIN_CLIP_MS) return this
        val list = clips.toMutableList()
        list[index] = clip.copy(startMs = start, endMs = end)
        return copy(clips = list).keepItemsReachable()
    }

    /**
     * Mengganti klip yang berkas sumbernya hilang dengan berkas yang dipilih ulang pemilik,
     * urut menurut timeline. Susunan, potongan, teks, dan audio tetap; potongan hanya
     * dipendekkan bila berkas baru lebih pendek, agar proyek lama bisa dibuka lagi.
     */
    fun relinkMissing(missing: Set<String>, replacements: List<Clip>): Project {
        if (missing.isEmpty() || replacements.isEmpty()) return this
        var next = 0
        return copy(
            clips = clips.map { clip ->
                if (clip.uri !in missing) return@map clip
                val fresh = replacements.getOrNull(next) ?: return@map clip
                next++
                val longest = maxOf(MIN_CLIP_MS, fresh.sourceMs)
                val end = clip.endMs.coerceIn(MIN_CLIP_MS, longest)
                val start = clip.startMs.coerceIn(0L, end - MIN_CLIP_MS)
                clip.copy(
                    uri = fresh.uri, sourceMs = fresh.sourceMs,
                    startMs = start, endMs = end,
                    isImage = fresh.isImage, mime = fresh.mime,
                )
            }
        )
    }
}
