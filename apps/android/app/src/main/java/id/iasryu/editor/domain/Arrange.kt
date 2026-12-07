package id.iasryu.editor.domain

/*
 * Susunan baris, kunci, visibilitas, serta sisip/ganti klip.
 */

/** Item yang menempati rentang waktu pada timeline. */
interface Timed {
    val id: Long
    val startMs: Long
    val endMs: Long
    /** Baris yang diinginkan; 0 paling atas. */
    val lane: Int get() = 0
}

/** Jenis area pada timeline. */
enum class Track { AUDIO, TEXT, IMAGE, VIDEO, VIDEO_OVERLAY }

/**
 * Menentukan baris tiap item: sedekat mungkin dengan baris yang diinginkan tanpa saling menutupi.
 * Item priority ditempatkan lebih dulu. Baris kosong dirapatkan.
 */
fun lanesOf(items: List<Timed>, priority: Long? = null): Map<Long, Int> {
    val placed = mutableMapOf<Int, MutableList<Timed>>()
    val result = mutableMapOf<Long, Int>()
    items.sortedWith(compareBy<Timed>({ it.id != priority }, { it.lane }, { it.startMs }, { it.id })).forEach { item ->
        var lane = item.lane
        while (placed[lane].orEmpty().any { it.startMs < item.endMs && item.startMs < it.endMs }) lane++
        placed.getOrPut(lane) { mutableListOf() }.add(item)
        result[item.id] = lane
    }
    val used = result.values.distinct().sorted()
    return result.mapValues { used.indexOf(it.value) }
}

private class Spot(
    override val id: Long,
    override val startMs: Long,
    override val endMs: Long,
    override val lane: Int,
) : Timed

/** Memindahkan item ke baris target; item yang tertimpa bertukar ke baris asalnya. */
fun placeInLane(items: List<Timed>, id: Long, target: Int): Map<Long, Int> {
    val now = lanesOf(items)
    val moving = items.firstOrNull { it.id == id } ?: return now
    val from = now.getValue(id)
    val wanted = target.coerceAtLeast(0)
    val spots = items.map {
        val lane = when {
            it.id == id -> wanted
            now.getValue(it.id) == wanted && it.startMs < moving.endMs && moving.startMs < it.endMs -> from
            else -> now.getValue(it.id)
        }
        Spot(it.id, it.startMs, it.endMs, lane)
    }
    return lanesOf(spots, id)
}

fun Project.setTextLane(id: Long, lane: Int): Project {
    if (text(id)?.locked != false) return this
    val lanes = placeInLane(texts, id, lane)
    return copy(texts = texts.map { it.copy(lane = lanes.getValue(it.id)) })
}

fun Project.setAudioLane(id: Long, lane: Int): Project {
    if (audio(id)?.locked != false) return this
    // yang dibandingkan adalah rentang yang tampil, yaitu sampai akhir video
    val lanes = placeInLane(audios.map { Spot(it.id, it.startMs, it.endIn(totalMs), it.lane) }, id, lane)
    return copy(audios = audios.map { it.copy(lane = lanes.getValue(it.id)) })
}

fun Project.setImageLane(id: Long, lane: Int): Project {
    if (image(id)?.locked != false) return this
    val lanes = placeInLane(images, id, lane)
    return copy(images = images.map { it.copy(lane = lanes.getValue(it.id)) })
}

fun Project.setVideoOverlayLane(id: Long, lane: Int): Project {
    if (video(id)?.locked != false) return this
    val lanes = placeInLane(videos, id, lane)
    return copy(videos = videos.map { it.copy(lane = lanes.getValue(it.id)) })
}

/*
 * Semua objek tampilan (teks, foto, video, audio) berbagi satu ruang baris.
 * Tidak ada area per jenis, sehingga objek boleh diletakkan di baris mana pun.
 */

/** Jenis objek pada ruang baris bersama. */
enum class OverlayKind { TEXT, IMAGE, VIDEO, AUDIO }

private const val OVERLAY_KEY_UNIT = 1_000_000_000_000L

/** Kunci unik antar jenis; id tiap jenis bisa sama. */
fun overlayKey(kind: OverlayKind, id: Long): Long = (kind.ordinal + 1) * OVERLAY_KEY_UNIT + id

private class OverlayTimed(
    override val id: Long,
    override val startMs: Long,
    override val endMs: Long,
    override val lane: Int,
) : Timed

private fun Project.overlayTimed(): List<OverlayTimed> {
    val total = totalMs
    return texts.map { OverlayTimed(overlayKey(OverlayKind.TEXT, it.id), it.startMs, it.endMs, it.lane) } +
        images.map { OverlayTimed(overlayKey(OverlayKind.IMAGE, it.id), it.startMs, it.endMs, it.lane) } +
        videos.map { OverlayTimed(overlayKey(OverlayKind.VIDEO, it.id), it.startMs, it.endIn(total), it.lane) } +
        audios.map { OverlayTimed(overlayKey(OverlayKind.AUDIO, it.id), it.startMs, it.endIn(total), it.lane) }
}

/** Urutan objek pada ruang baris bersama; satu objek menempati satu baris. */
private fun Project.overlayOrder(): List<OverlayTimed> =
    overlayTimed().sortedWith(compareBy({ it.lane }, { it.startMs }, { it.id }))

/**
 * Baris tiap objek pada ruang baris bersama. Tidak ada dua objek dalam satu baris,
 * walau rentang waktunya tidak bertumpuk.
 */
fun Project.overlayLanes(): Map<Long, Int> =
    overlayOrder().mapIndexed { row, item -> item.id to row }.toMap()

fun Project.overlayLocked(kind: OverlayKind, id: Long): Boolean = when (kind) {
    OverlayKind.TEXT -> text(id)?.locked == true
    OverlayKind.IMAGE -> image(id)?.locked == true
    OverlayKind.VIDEO -> video(id)?.locked == true
    OverlayKind.AUDIO -> audio(id)?.locked == true
}

/**
 * Memindahkan satu objek ke baris mana pun pada ruang baris bersama.
 * Objek lain bergeser mengikuti urutannya karena satu baris hanya memuat satu objek.
 */
fun Project.setOverlayLane(kind: OverlayKind, id: Long, lane: Int): Project {
    if (overlayLocked(kind, id)) return this
    val key = overlayKey(kind, id)
    val ordered = overlayOrder().toMutableList()
    val from = ordered.indexOfFirst { it.id == key }
    if (from < 0) return this
    val moving = ordered.removeAt(from)
    ordered.add(lane.coerceIn(0, ordered.size), moving)
    val lanes = ordered.mapIndexed { row, item -> item.id to row }.toMap()
    fun row(kind: OverlayKind, id: Long, now: Int) = lanes[overlayKey(kind, id)] ?: now
    return copy(
        texts = texts.map { it.copy(lane = row(OverlayKind.TEXT, it.id, it.lane)) },
        images = images.map { it.copy(lane = row(OverlayKind.IMAGE, it.id, it.lane)) },
        videos = videos.map { it.copy(lane = row(OverlayKind.VIDEO, it.id, it.lane)) },
        audios = audios.map { it.copy(lane = row(OverlayKind.AUDIO, it.id, it.lane)) },
    )
}

fun Project.toggleOverlayHidden(kind: OverlayKind, id: Long): Project = when (kind) {
    OverlayKind.TEXT -> toggleTextHidden(id)
    OverlayKind.IMAGE -> toggleImageHidden(id)
    OverlayKind.VIDEO -> toggleVideoOverlayHidden(id)
    OverlayKind.AUDIO -> toggleAudioHidden(id)
}

/** Urutan menggambar teks: baris paling atas di timeline tampil paling depan. */
fun Project.textsInDrawOrder(): List<TextItem> {
    val lanes = lanesOf(texts)
    return texts.sortedByDescending { lanes.getValue(it.id) }
}

/** Urutan menggambar foto: baris paling atas di timeline tampil paling depan. */
fun Project.imagesInDrawOrder(): List<ImageItem> {
    val lanes = lanesOf(images)
    return images.sortedByDescending { lanes.getValue(it.id) }
}

/** Urutan menggambar video overlay: baris paling atas di timeline tampil paling depan. */
fun Project.videosInDrawOrder(): List<VideoItem> {
    val lanes = lanesOf(videos)
    return videos.sortedByDescending { lanes.getValue(it.id) }
}

fun Project.toggleTextLock(id: Long) =
    copy(texts = texts.map { if (it.id == id) it.copy(locked = !it.locked) else it })

fun Project.toggleAudioLock(id: Long) =
    copy(audios = audios.map { if (it.id == id) it.copy(locked = !it.locked) else it })

fun Project.toggleImageLock(id: Long) =
    copy(images = images.map { if (it.id == id) it.copy(locked = !it.locked) else it })

fun Project.toggleVideoOverlayLock(id: Long) =
    copy(videos = videos.map { if (it.id == id) it.copy(locked = !it.locked) else it })

fun Project.toggleClipLock() = copy(
    clips = clips.mapIndexed { i, clip -> if (i == selectedIndex) clip.copy(locked = !clip.locked) else clip }
)

// tampil/sembunyi tetap bisa diubah walau objek terkunci
fun Project.toggleTextHidden(id: Long) =
    copy(texts = texts.map { if (it.id == id) it.copy(hidden = !it.hidden) else it })

fun Project.toggleAudioHidden(id: Long) =
    copy(audios = audios.map { if (it.id == id) it.copy(hidden = !it.hidden) else it })

fun Project.toggleImageHidden(id: Long) =
    copy(images = images.map { if (it.id == id) it.copy(hidden = !it.hidden) else it })

fun Project.toggleVideoOverlayHidden(id: Long) =
    copy(videos = videos.map { if (it.id == id) it.copy(hidden = !it.hidden) else it })

fun Project.toggleClipHidden() = copy(
    clips = clips.mapIndexed { i, clip -> if (i == selectedIndex) clip.copy(hidden = !clip.hidden) else clip }
)

/* Apa yang benar-benar tampil dan terdengar, dipakai bersama oleh pratinjau dan ekspor. */

fun Project.pictureHidden(index: Int) = Track.VIDEO in hidden || clips.getOrNull(index)?.hidden == true

fun Project.clipVolume(index: Int) =
    if (pictureHidden(index)) 0f else clips.getOrNull(index)?.volume ?: 1f

fun Project.audibleAudios() = if (Track.AUDIO in hidden) emptyList() else audios.filterNot { it.hidden }

fun Project.visibleTexts() =
    if (Track.TEXT in hidden) emptyList() else textsInDrawOrder().filterNot { it.hidden }

/** Foto yang tampil, paling belakang lebih dulu agar yang di depan menimpa. */
fun Project.visibleImages() =
    if (Track.IMAGE in hidden) emptyList() else imagesInDrawOrder().filterNot { it.hidden }

/** Video overlay yang tampil, paling belakang lebih dulu agar yang di depan menimpa. */
fun Project.visibleVideos() =
    if (Track.VIDEO_OVERLAY in hidden) emptyList() else videosInDrawOrder().filterNot { it.hidden }

fun Project.toggleHidden(track: Track) =
    copy(hidden = if (track in hidden) hidden - track else hidden + track)

/** Menyisipkan klip sebelum posisi index. */
fun Project.insert(index: Int, added: List<Clip>): Project {
    val at = index.coerceIn(0, clips.size)
    return copy(clips = clips.take(at) + added + clips.drop(at), selected = at)
}

/** Mengganti sumber klip; pengaturan dan sebisanya lama klip dipertahankan. */
fun Project.replaceClip(index: Int, source: Clip): Project {
    val old = clips.getOrNull(index) ?: return this
    if (old.locked) return this
    val length = minOf(old.lengthMs, source.sourceMs)
    val next = source.copy(
        startMs = 0L, endMs = length,
        volume = old.volume, hidden = old.hidden, crop = old.crop, intro = old.intro, outro = old.outro,
    )
    return copy(clips = clips.mapIndexed { i, clip -> if (i == index) next else clip }).keepItemsReachable()
}

/**
 * Efek pada sambungan sebelum klip boundary (0 = awal video, clips.size = akhir).
 * Di tengah, efek diterapkan sebagai keluar klip kiri dan masuk klip kanan.
 */
fun Project.setBoundary(boundary: Int, value: Transition) = copy(
    clips = clips.mapIndexed { i, clip ->
        when {
            clip.locked -> clip
            i == boundary - 1 -> clip.copy(outro = value)
            i == boundary -> clip.copy(intro = value)
            else -> clip
        }
    }
)
