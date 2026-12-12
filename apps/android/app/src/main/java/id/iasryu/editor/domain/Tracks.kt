package id.iasryu.editor.domain

/*
 * Jalur keyframe per properti untuk foto, video overlay, dan teks.
 * Kunci peta = nama properti (konstanta di bawah). Waktu keyframe relatif terhadap awal objek.
 * Properti tanpa jalur memakai nilai tetap pada objek.
 */

typealias Tracks = Map<String, List<Keyframe>>

object Prop {
    const val X = "x"
    const val Y = "y"
    const val SCALE = "scale"
    const val SIZE = "size"
    const val STRETCH = "stretch"
    const val ROTATION = "rotation"
    const val SKEW_X = "skewX"
    const val SKEW_Y = "skewY"
}

/** Nilai properti pada [relMs]; tanpa jalur kembali ke [fallback]. */
fun Tracks.valueAt(prop: String, relMs: Long, fallback: Float): Float {
    val keys = this[prop] ?: return fallback
    // dekat sebuah keyframe (dalam jendela tempel) nilainya sama dengan keyframe itu; tanpa ini
    // penyuntingan di dekat keyframe menulis ke keyframe tetapi layar tetap menampilkan nilai hasil interpolasi
    val near = keys.indexAt(relMs)
    return if (near >= 0) keys[near].value else keys.valueAt(relMs, fallback)
}

/**
 * Memindahkan keyframe pada [fromMs] di semua jalur [Tracks] ke [toMs]. Urutan keyframe tidak berubah:
 * waktu dijepit di antara tetangga (dengan jarak tempel) dan 0..[maxMs]. Mengembalikan jalur baru dan
 * waktu yang benar-benar dipakai.
 */
fun Tracks.moveKeys(fromMs: Long, toMs: Long, maxMs: Long): Pair<Tracks, Long> {
    val hit = filterValues { it.indexAt(fromMs) >= 0 }
    if (hit.isEmpty()) return this to fromMs
    var lo = 0L
    var hi = maxMs
    hit.values.forEach { keys ->
        val i = keys.indexAt(fromMs)
        keys.getOrNull(i - 1)?.let { lo = maxOf(lo, it.timeMs + KEYFRAME_SNAP_MS) }
        keys.getOrNull(i + 1)?.let { hi = minOf(hi, it.timeMs - KEYFRAME_SNAP_MS) }
    }
    if (lo > hi) return this to fromMs
    val target = toMs.coerceIn(lo, hi)
    val result = toMutableMap()
    hit.forEach { (prop, keys) ->
        val i = keys.indexAt(fromMs)
        result[prop] = keys.toMutableList().also { it[i] = it[i].copy(timeMs = target) }
    }
    return result to target
}

/** Memasang keyframe di [relMs] untuk tiap pasangan properti-nilai. */
fun Tracks.withKeys(values: Map<String, Float>, relMs: Long): Tracks {
    val result = toMutableMap()
    values.forEach { (prop, value) -> result[prop] = (this[prop] ?: emptyList()).withKey(relMs, value) }
    return result
}

/** Menghapus keyframe di [relMs] pada [props]; jalur yang kosong dibuang. */
fun Tracks.withoutKeys(props: Collection<String>, relMs: Long): Tracks {
    val result = toMutableMap()
    props.forEach { prop ->
        val left = (this[prop] ?: return@forEach).withoutKey(relMs)
        if (left.isEmpty()) result.remove(prop) else result[prop] = left
    }
    return result
}

/** Mengganti kurva keyframe ke-[index] pada semua [props] (yang punya cukup keyframe). */
fun Tracks.withCurve(props: Collection<String>, index: Int, curve: Curve): Tracks {
    val result = toMutableMap()
    props.forEach { prop ->
        val keys = this[prop] ?: return@forEach
        if (index in keys.indices) result[prop] = keys.withCurve(index, curve)
    }
    return result
}

fun Tracks.shiftedAll(deltaMs: Long): Tracks = mapValues { it.value.shifted(deltaMs) }

/** Keyframe pada [relMs] ada di salah satu jalur [props]? */
fun Tracks.hasKeyAt(props: Collection<String>, relMs: Long): Boolean =
    props.any { (this[it] ?: emptyList()).indexAt(relMs) >= 0 }

/** Waktu semua keyframe pada [props], tanpa duplikat. */
fun Tracks.keyTimes(props: Collection<String>): List<Long> =
    props.flatMap { p -> (this[p] ?: emptyList()).map { it.timeMs } }.distinct().sorted()

/** Nilai objek pada [relMs] setelah animasi diterapkan. */
fun ImageItem.at(relMs: Long): ImageItem =
    if (tracks.isEmpty()) this else copy(
        x = tracks.valueAt(Prop.X, relMs, x), y = tracks.valueAt(Prop.Y, relMs, y),
        scale = tracks.valueAt(Prop.SCALE, relMs, scale), stretch = tracks.valueAt(Prop.STRETCH, relMs, stretch),
        rotation = tracks.valueAt(Prop.ROTATION, relMs, rotation),
        skewX = tracks.valueAt(Prop.SKEW_X, relMs, skewX), skewY = tracks.valueAt(Prop.SKEW_Y, relMs, skewY),
        fx = fx.mapValues { (k, v) -> tracks.valueAt(k, relMs, v) },
    )

fun VideoItem.at(relMs: Long): VideoItem =
    if (tracks.isEmpty()) this else copy(
        x = tracks.valueAt(Prop.X, relMs, x), y = tracks.valueAt(Prop.Y, relMs, y),
        scale = tracks.valueAt(Prop.SCALE, relMs, scale), stretch = tracks.valueAt(Prop.STRETCH, relMs, stretch),
        rotation = tracks.valueAt(Prop.ROTATION, relMs, rotation),
        skewX = tracks.valueAt(Prop.SKEW_X, relMs, skewX), skewY = tracks.valueAt(Prop.SKEW_Y, relMs, skewY),
        fx = fx.mapValues { (k, v) -> tracks.valueAt(k, relMs, v) },
    )

fun TextItem.at(relMs: Long): TextItem =
    if (tracks.isEmpty()) this else copy(
        x = tracks.valueAt(Prop.X, relMs, x), y = tracks.valueAt(Prop.Y, relMs, y),
        size = tracks.valueAt(Prop.SIZE, relMs, size), rotation = tracks.valueAt(Prop.ROTATION, relMs, rotation),
    )


/*
 * Penyuntingan sadar keyframe. Perubahan diterapkan pada nilai hasil animasi di [relMs].
 * Properti yang punya jalur dan berubah ditulis sebagai keyframe di [relMs]; nilai dasarnya
 * tidak disentuh. Properti tanpa jalur berubah seperti biasa.
 */
private fun rekey(tracks: Tracks, before: Map<String, Float>, after: Map<String, Float>, relMs: Long): Tracks {
    var result = tracks
    tracks.keys.forEach { prop ->
        val a = after[prop] ?: return@forEach
        if (a != before[prop]) result = result.withKeys(mapOf(prop to a), relMs)
    }
    return result
}

private fun ImageItem.values() = mapOf(
    Prop.X to x, Prop.Y to y, Prop.SCALE to scale, Prop.STRETCH to stretch,
    Prop.ROTATION to rotation, Prop.SKEW_X to skewX, Prop.SKEW_Y to skewY,
)

private fun VideoItem.values() = mapOf(
    Prop.X to x, Prop.Y to y, Prop.SCALE to scale, Prop.STRETCH to stretch,
    Prop.ROTATION to rotation, Prop.SKEW_X to skewX, Prop.SKEW_Y to skewY,
)

private fun TextItem.values() = mapOf(Prop.X to x, Prop.Y to y, Prop.SIZE to size, Prop.ROTATION to rotation)

fun ImageItem.edit(relMs: Long, change: (ImageItem) -> ImageItem): ImageItem {
    if (tracks.isEmpty()) return change(this)
    val shown = at(relMs)
    val n = change(shown)
    val t = rekey(tracks, shown.values(), n.values(), relMs)
    fun keep(p: String, edited: Float, base: Float) = if (p in tracks) base else edited
    return n.copy(
        tracks = t,
        x = keep(Prop.X, n.x, x), y = keep(Prop.Y, n.y, y), scale = keep(Prop.SCALE, n.scale, scale),
        stretch = keep(Prop.STRETCH, n.stretch, stretch), rotation = keep(Prop.ROTATION, n.rotation, rotation),
        skewX = keep(Prop.SKEW_X, n.skewX, skewX), skewY = keep(Prop.SKEW_Y, n.skewY, skewY),
    )
}

fun VideoItem.edit(relMs: Long, change: (VideoItem) -> VideoItem): VideoItem {
    if (tracks.isEmpty()) return change(this)
    val shown = at(relMs)
    val n = change(shown)
    val t = rekey(tracks, shown.values(), n.values(), relMs)
    fun keep(p: String, edited: Float, base: Float) = if (p in tracks) base else edited
    return n.copy(
        tracks = t,
        x = keep(Prop.X, n.x, x), y = keep(Prop.Y, n.y, y), scale = keep(Prop.SCALE, n.scale, scale),
        stretch = keep(Prop.STRETCH, n.stretch, stretch), rotation = keep(Prop.ROTATION, n.rotation, rotation),
        skewX = keep(Prop.SKEW_X, n.skewX, skewX), skewY = keep(Prop.SKEW_Y, n.skewY, skewY),
    )
}

fun TextItem.edit(relMs: Long, change: (TextItem) -> TextItem): TextItem {
    if (tracks.isEmpty()) return change(this)
    val shown = at(relMs)
    val n = change(shown)
    val t = rekey(tracks, shown.values(), n.values(), relMs)
    fun keep(p: String, edited: Float, base: Float) = if (p in tracks) base else edited
    return n.copy(
        tracks = t,
        x = keep(Prop.X, n.x, x), y = keep(Prop.Y, n.y, y),
        size = keep(Prop.SIZE, n.size, size), rotation = keep(Prop.ROTATION, n.rotation, rotation),
    )
}

/** Memasang keyframe untuk [props] di [relMs] memakai nilai yang tampil saat itu. */
fun ImageItem.addKeys(props: Collection<String>, relMs: Long): ImageItem =
    copy(tracks = tracks.withKeys(at(relMs).values().filterKeys { it in props }, relMs))

fun VideoItem.addKeys(props: Collection<String>, relMs: Long): VideoItem =
    copy(tracks = tracks.withKeys(at(relMs).values().filterKeys { it in props }, relMs))

fun TextItem.addKeys(props: Collection<String>, relMs: Long): TextItem =
    copy(tracks = tracks.withKeys(at(relMs).values().filterKeys { it in props }, relMs))

/** Menghapus keyframe di [relMs]. Jalur yang jadi kosong menyisakan nilai yang tampil saat itu. */
fun ImageItem.removeKeys(props: Collection<String>, relMs: Long): ImageItem {
    val shown = at(relMs)
    val left = tracks.withoutKeys(props, relMs)
    val gone = tracks.keys - left.keys
    return shown.copy(tracks = left).let { s ->
        copy(
            tracks = left,
            x = if (Prop.X in gone) s.x else x, y = if (Prop.Y in gone) s.y else y,
            scale = if (Prop.SCALE in gone) s.scale else scale, stretch = if (Prop.STRETCH in gone) s.stretch else stretch,
            rotation = if (Prop.ROTATION in gone) s.rotation else rotation,
            skewX = if (Prop.SKEW_X in gone) s.skewX else skewX, skewY = if (Prop.SKEW_Y in gone) s.skewY else skewY,
        )
    }
}

fun VideoItem.removeKeys(props: Collection<String>, relMs: Long): VideoItem {
    val shown = at(relMs)
    val left = tracks.withoutKeys(props, relMs)
    val gone = tracks.keys - left.keys
    return copy(
        tracks = left,
        x = if (Prop.X in gone) shown.x else x, y = if (Prop.Y in gone) shown.y else y,
        scale = if (Prop.SCALE in gone) shown.scale else scale, stretch = if (Prop.STRETCH in gone) shown.stretch else stretch,
        rotation = if (Prop.ROTATION in gone) shown.rotation else rotation,
        skewX = if (Prop.SKEW_X in gone) shown.skewX else skewX, skewY = if (Prop.SKEW_Y in gone) shown.skewY else skewY,
    )
}

fun TextItem.removeKeys(props: Collection<String>, relMs: Long): TextItem {
    val shown = at(relMs)
    val left = tracks.withoutKeys(props, relMs)
    val gone = tracks.keys - left.keys
    return copy(
        tracks = left,
        x = if (Prop.X in gone) shown.x else x, y = if (Prop.Y in gone) shown.y else y,
        size = if (Prop.SIZE in gone) shown.size else size, rotation = if (Prop.ROTATION in gone) shown.rotation else rotation,
    )
}

/*
 * Penyuntingan efek. Efek yang punya jalur keyframe diubah lewat keyframe di [relMs];
 * efek tanpa jalur mengubah nilai dasarnya.
 */
private fun fxSet(fx: Map<String, Float>, tracks: Tracks, prop: String, value: Float, relMs: Long): Pair<Map<String, Float>, Tracks> =
    if (prop in tracks) fx to tracks.withKeys(mapOf(prop to value), relMs) else (fx + (prop to value)) to tracks

private fun fxAdd(fx: Map<String, Float>, tracks: Tracks, props: Collection<String>, relMs: Long): Tracks =
    tracks.withKeys(props.filter { it in fx }.associateWith { tracks.valueAt(it, relMs, fx.getValue(it)) }, relMs)

private fun fxRemove(fx: Map<String, Float>, tracks: Tracks, props: Collection<String>, relMs: Long): Pair<Map<String, Float>, Tracks> {
    val shown = props.filter { it in fx }.associateWith { tracks.valueAt(it, relMs, fx.getValue(it)) }
    val left = tracks.withoutKeys(props, relMs)
    val gone = (tracks.keys - left.keys).filter { it in shown }
    return (fx + gone.associateWith { shown.getValue(it) }) to left
}

private fun fxToggle(fx: Map<String, Float>, tracks: Tracks, kind: EffectKind): Pair<Map<String, Float>, Tracks> =
    if (kind.key in fx) (fx - kind.key) to (tracks - kind.key) else (fx + (kind.key to kind.start)) to tracks

fun ImageItem.setFx(kind: EffectKind, value: Float, relMs: Long): ImageItem {
    val (f, t) = fxSet(fx, tracks, kind.key, value.coerceIn(kind.min, kind.max), relMs); return copy(fx = f, tracks = t)
}
fun VideoItem.setFx(kind: EffectKind, value: Float, relMs: Long): VideoItem {
    val (f, t) = fxSet(fx, tracks, kind.key, value.coerceIn(kind.min, kind.max), relMs); return copy(fx = f, tracks = t)
}
fun ImageItem.toggleFx(kind: EffectKind): ImageItem { val (f, t) = fxToggle(fx, tracks, kind); return copy(fx = f, tracks = t) }
fun VideoItem.toggleFx(kind: EffectKind): VideoItem { val (f, t) = fxToggle(fx, tracks, kind); return copy(fx = f, tracks = t) }
fun ImageItem.addFxKey(kind: EffectKind, relMs: Long) = copy(tracks = fxAdd(fx, tracks, listOf(kind.key), relMs))
fun VideoItem.addFxKey(kind: EffectKind, relMs: Long) = copy(tracks = fxAdd(fx, tracks, listOf(kind.key), relMs))
fun ImageItem.removeFxKey(kind: EffectKind, relMs: Long): ImageItem {
    val (f, t) = fxRemove(fx, tracks, listOf(kind.key), relMs); return copy(fx = f, tracks = t)
}
fun VideoItem.removeFxKey(kind: EffectKind, relMs: Long): VideoItem {
    val (f, t) = fxRemove(fx, tracks, listOf(kind.key), relMs); return copy(fx = f, tracks = t)
}
