package id.iasryu.editor.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import id.iasryu.editor.R
import id.iasryu.editor.domain.keyTimes
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.OverlayKind
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Timed
import id.iasryu.editor.domain.overlayKey
import id.iasryu.editor.domain.overlayLanes
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal val LANE = 32.dp
internal val TextColor = Color(0xFF8A5CC2)
internal val AudioColor = Color(0xFF2E9B7A)
internal val ImageColor = Color(0xFFCF7A3B)
internal val VideoColor = Color(0xFF3D7BD9)

internal enum class TrackKind { AUDIO, TEXT, IMAGE, VIDEO_OVERLAY }

internal val TrackKind.color: Color
    get() = when (this) {
        TrackKind.AUDIO -> AudioColor
        TrackKind.TEXT -> TextColor
        TrackKind.IMAGE -> ImageColor
        TrackKind.VIDEO_OVERLAY -> VideoColor
    }

internal class Span(
    override val id: Long,
    val itemId: Long,
    override val startMs: Long,
    override val endMs: Long,
    override val lane: Int,
    val label: String = "",
    val locked: Boolean = false,
    val hidden: Boolean = false,
    val kind: TrackKind = TrackKind.TEXT,
    /** Berkas sumber untuk potongan gambar di dalam bar (foto/video). */
    val uri: String = "",
    val isImage: Boolean = false,
    /** Titik awal di berkas sumber, untuk mengambil potongan gambar video. */
    val sourceStartMs: Long = 0L,
    /** Waktu keyframe (relatif terhadap awal bar) yang digambar sebagai berlian di dalam bar. */
    val markers: List<Long> = emptyList(),
) : Timed

private class BlockActions(
    val select: (Span) -> Unit,
    val hold: (Span) -> Unit,
    val menu: @Composable (Span) -> Unit,
    val move: (Span, Long) -> Unit,
    val lane: (Span, Int) -> Unit,
    val start: (Span, Long) -> Unit,
    val end: (Span, Long) -> Unit,
    /** Posisi pemutar; dipakai tanda keyframe untuk menyala saat disentuh pemutar. */
    val position: () -> Long,
    /** Memindahkan keyframe dari waktu relatif ke waktu relatif lain; mengembalikan waktu yang dipakai. */
    val moveKey: (Span, Long, Long) -> Long,
)

internal val TrackKind.icon: Int
    get() = when (this) {
        TrackKind.AUDIO -> R.drawable.ic_music
        TrackKind.TEXT -> R.drawable.ic_text
        TrackKind.IMAGE -> R.drawable.ic_photo
        TrackKind.VIDEO_OVERLAY -> R.drawable.ic_video
    }

/** Nama jenis untuk pembaca layar. */
internal val TrackKind.kindLabel: String
    get() = when (this) {
        TrackKind.AUDIO -> "audio"
        TrackKind.TEXT -> "teks"
        TrackKind.IMAGE -> "foto"
        TrackKind.VIDEO_OVERLAY -> "video"
    }

/** Jenis pada ruang baris bersama di domain. */
internal val TrackKind.overlay: OverlayKind
    get() = when (this) {
        TrackKind.AUDIO -> OverlayKind.AUDIO
        TrackKind.TEXT -> OverlayKind.TEXT
        TrackKind.IMAGE -> OverlayKind.IMAGE
        TrackKind.VIDEO_OVERLAY -> OverlayKind.VIDEO
    }

/** Baris-baris item. Item terpilih bisa digeser ke segala arah dan ditarik sisi kiri-kanannya. */
@Composable
private fun Lanes(
    blocks: List<Span>,
    lanes: Map<Long, Int>,
    width: Dp,
    chosenKind: TrackKind?,
    chosenId: Long?,
    actions: BlockActions,
) {
    // satu objek satu baris, jadi tingginya mengikuti jumlah baris
    val rows = (lanes.values.maxOrNull() ?: 0) + 1
    Box(Modifier.width(width).height(LANE * rows)) {
        blocks.forEach { block ->
            // satu induk untuk semua item agar geseran tidak terputus saat pindah baris
            key(block.id) {
                ItemBlock(block, lanes[block.id] ?: 0, block.kind.color, block.kind == chosenKind && block.itemId == chosenId, actions)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemBlock(block: Span, lane: Int, color: Color, chosen: Boolean, actions: BlockActions) {
    val width = widthOf(block.endMs - block.startMs)
    val shape = RoundedCornerShape(4.dp)
    val magnet = rememberMagnet()
    // geseran tegak ditampilkan dulu, baris baru diterapkan saat jari dilepas
    var lift by remember { mutableFloatStateOf(0f) }
    val laneHeight = with(LocalDensity.current) { LANE.toPx() }
    val movable = chosen && !block.locked
    Box(
        Modifier
            .zIndex(if (chosen) 1f else 0f)
            .offset(x = widthOf(block.startMs), y = LANE * lane + with(LocalDensity.current) { lift.toDp() })
            .width(width).height(LANE - 2.dp)
            .clip(shape).background(
                color.copy(alpha = if (block.hidden) 0.35f else if (block.locked) 0.65f else 1f)
            )
            .border(2.dp, if (chosen) SelectedColor else Color.Transparent, shape)
            .combinedClickable(onClick = { actions.select(block) }, onLongClick = { actions.hold(block) })
            .then(
                if (movable) Modifier.dragBlock(
                    block.id,
                    from = { block.startMs },
                    onTime = { actions.move(block, magnet.snapMove(it, block.endMs - block.startMs)) },
                    onVertical = { lift = it },
                    onDone = {
                        val steps = (lift / laneHeight).roundToInt()
                        if (steps != 0) actions.lane(block, lane + steps)
                        lift = 0f
                    },
                ) else Modifier
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // potongan foto/video ditampilkan di dalam bar agar isinya bisa dikenali
        val stills = remember(block.uri, block.isImage, block.sourceStartMs, block.startMs, block.endMs) {
            thumbnailsOf(block)
        }
        stills?.let { Thumbnails(it, LANE - 2.dp) }
        // isi objek ditulis di dalam bar berwarna jenisnya
        Text(
            if (block.hidden) "${block.label} (tersembunyi)" else block.label,
            Modifier.padding(horizontal = if (movable) 18.dp else 8.dp)
                .background(Color(0x66000000), RoundedCornerShape(3.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // tanda keyframe: berlian putih di posisi tiap keyframe
        block.markers.forEachIndexed { index, t ->
            if (t in 0..(block.endMs - block.startMs)) {
                KeyframeMark(
                    Modifier.align(Alignment.CenterStart), index, widthOf(t), t, block.startMs + t, actions.position,
                ) { from, to -> actions.moveKey(block, from, to) }
            }
        }
        if (block.locked) LockBadge(Modifier.align(Alignment.CenterEnd))
        if (chosen) actions.menu(block)
        if (movable) {
            val handle = min(16.dp, width / 3)
            Handle(handle, Alignment.CenterStart, Modifier.dragTime(block.itemId, { block.startMs }) {
                actions.start(block, magnet.snap(it))
            })
            Handle(handle, Alignment.CenterEnd, Modifier.dragTime(block.itemId, { block.endMs }) {
                actions.end(block, magnet.snap(it))
            })
        }
    }
}

/** Berlian keyframe; bergaris tepi hijau dan membesar saat pemutar menyentuh keyframe ini. */
/**
 * Tanda keyframe. Tahan lalu geser untuk memindahkannya: tanda terangkat dan membesar selama digeser.
 * Sentuhan di tanda tidak diteruskan ke bar, jadi menu yang terbuka tidak tertutup.
 */
@Composable
private fun KeyframeMark(
    modifier: Modifier,
    index: Int,
    x: Dp,
    relMs: Long,
    timelineMs: Long,
    position: () -> Long,
    onMove: (from: Long, to: Long) -> Long,
) {
    // derivedStateOf: hanya berubah saat status sentuh berganti, bukan tiap bingkai pemutaran
    val touched by remember(timelineMs) {
        derivedStateOf { kotlin.math.abs(position() - timelineMs) < id.iasryu.editor.domain.KEYFRAME_SNAP_MS }
    }
    var lifted by remember { mutableStateOf(false) }
    val pxPerMs = with(LocalDensity.current) { LocalSecond.current.toPx() } / 1000f
    val move by rememberUpdatedState(onMove)
    val current by rememberUpdatedState(relMs)
    val headRel by rememberUpdatedState({ position() - (timelineMs - relMs) })
    val snapPx = with(LocalDensity.current) { 10.dp.toPx() }
    val size = if (lifted) 17.dp else if (touched) 15.dp else 11.dp
    val touch = 28.dp
    Box(
        modifier.offset(x = x - touch / 2, y = if (lifted) (-4).dp else 0.dp)
            .size(touch)
            .pointerInput(index, pxPerMs) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val pressed = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis / 2) {
                        waitForUpOrCancellation()
                    }
                    if (pressed != null) return@awaitEachGesture
                    // ditahan: tanda terangkat, lalu geser mendatar
                    lifted = true
                    var moved = 0f
                    var at = current
                    val origin = current
                    drag(down.id) { change ->
                        // delta dibaca sebelum consume(): setelah consume, positionChange() bernilai nol
                        moved += change.positionChange().x
                        change.consume()
                        val raw = origin + (moved / pxPerMs).roundToLong()
                        // magnet ringan ke playhead
                        val head = headRel()
                        val target = if (kotlin.math.abs(raw - head) * pxPerMs < snapPx) head else raw
                        at = move(at, target)
                    }
                    lifted = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).rotate(45f)
                .background(if (touched || lifted) SelectedColor else Color.White)
                .border(if (touched || lifted) 2.dp else 1.dp, if (touched || lifted) Color.White else Color.Black),
        )
    }
}

@Composable
internal fun BoxScope.Handle(width: Dp, side: Alignment, drag: Modifier) {
    Box(
        Modifier.align(side).width(width).fillMaxHeight().then(drag).background(SelectedColor),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(2.dp).height(12.dp).background(Color.Black))
    }
}

/** Geser item utuh: mendatar mengubah waktu, tegak mengubah baris. */
@Composable
private fun Modifier.dragBlock(
    key: Any,
    from: () -> Long,
    onTime: (Long) -> Unit,
    onVertical: (Float) -> Unit,
    onDone: () -> Unit,
): Modifier {
    val pxPerMs = with(LocalDensity.current) { LocalSecond.current.toPx() } / 1000f
    val start by rememberUpdatedState(from)
    val time by rememberUpdatedState(onTime)
    val vertical by rememberUpdatedState(onVertical)
    val finish by rememberUpdatedState(onDone)
    return pointerInput(key, pxPerMs) {
        var origin = 0L
        var movedX = 0f
        var movedY = 0f
        detectDragGestures(
            onDragStart = {
                origin = start()
                movedX = 0f
                movedY = 0f
            },
            onDragEnd = { finish() },
            onDragCancel = { finish() },
        ) { change, amount ->
            change.consume()
            // posisi lokal ikut bergeser bersama item, sehingga dihitung dari selisih tiap langkah
            movedX += amount.x
            movedY += amount.y
            time(origin + (movedX / pxPerMs).roundToLong())
            vertical(movedY)
        }
    }
}

/** Geseran mendatar yang diubah menjadi waktu, dihitung dari nilai saat jari mulai menyentuh. */
@Composable
internal fun Modifier.dragTime(
    key: Any,
    from: () -> Long,
    onDone: () -> Unit = {},
    onTime: (Long) -> Unit,
): Modifier {
    val pxPerMs = with(LocalDensity.current) { LocalSecond.current.toPx() } / 1000f
    val start by rememberUpdatedState(from)
    val apply by rememberUpdatedState(onTime)
    val finish by rememberUpdatedState(onDone)
    return pointerInput(key, pxPerMs) {
        var origin = 0L
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                origin = start()
                moved = 0f
            },
            onDragEnd = { finish() },
            onDragCancel = { finish() },
        ) { change, amount ->
            change.consume()
            moved += amount
            apply(origin + (moved / pxPerMs).roundToLong())
        }
    }
}

/** Klip sementara untuk mengambil potongan gambar foto/video di dalam bar. */
private fun thumbnailsOf(block: Span): Clip? {
    if (block.kind != TrackKind.IMAGE && block.kind != TrackKind.VIDEO_OVERLAY) return null
    if (block.uri.isEmpty()) return null
    val length = (block.endMs - block.startMs).coerceAtLeast(1L)
    return Clip(
        uri = block.uri,
        sourceMs = block.sourceStartMs + length,
        startMs = block.sourceStartMs,
        endMs = block.sourceStartMs + length,
        isImage = block.isImage,
    )
}

/**
 * Daftar bar timeline. Tanda keyframe hanya dibuat untuk audio [keyframeAudioId], yaitu saat menu
 * pengaturan suara terbuka; tiap jenis pengaturan punya keyframe sendiri yang muncul di menunya.
 */
internal fun unifiedSpans(project: Project, keyframeAudioId: Long? = null, transformKey: Long? = null, fxMarkers: Boolean = false): List<Span> {
    val total = project.totalMs
    val audio = project.audios.mapIndexed { i, it ->
        Span(overlayKey(OverlayKind.AUDIO, it.id), it.id, it.startMs, it.endIn(total), it.lane, "Audio ${i + 1}", it.locked, it.hidden, TrackKind.AUDIO,
            markers = if (it.id == keyframeAudioId) it.volumeKeys.map { key -> key.timeMs } else emptyList())
    }
    val text = project.texts.map { it ->
        Span(overlayKey(OverlayKind.TEXT, it.id), it.id, it.startMs, it.endMs, it.lane, it.content.ifBlank { "Teks" }, it.locked, it.hidden, TrackKind.TEXT,
            markers = if (overlayKey(OverlayKind.TEXT, it.id) == transformKey) it.tracks.keyTimes(it.tracks.keys.filter { k -> k.startsWith("fx.") == fxMarkers }) else emptyList())
    }
    val image = project.images.mapIndexed { i, it ->
        Span(overlayKey(OverlayKind.IMAGE, it.id), it.id, it.startMs, it.endMs, it.lane, "Foto ${i + 1}", it.locked, it.hidden, TrackKind.IMAGE, it.uri, isImage = true,
            markers = if (overlayKey(OverlayKind.IMAGE, it.id) == transformKey) it.tracks.keyTimes(it.tracks.keys.filter { k -> k.startsWith("fx.") == fxMarkers }) else emptyList())
    }
    val video = project.videos.mapIndexed { i, it ->
        Span(overlayKey(OverlayKind.VIDEO, it.id), it.id, it.startMs, it.endIn(total), it.lane, "Video ${i + 1}", it.locked, it.hidden, TrackKind.VIDEO_OVERLAY, it.uri, sourceStartMs = it.offsetMs,
            markers = if (overlayKey(OverlayKind.VIDEO, it.id) == transformKey) it.tracks.keyTimes(it.tracks.keys.filter { k -> k.startsWith("fx.") == fxMarkers }) else emptyList())
    }
    return audio + text + image + video
}

@Composable
internal fun UnifiedTracks(
    editor: EditorViewModel,
    position: () -> Long,
    width: Dp,
    onPickAudio: (Long, Long?) -> Unit,
) {
    val project = editor.project
    val transformKey = if (editor.tool?.isTransform == true || editor.tool == Tool.EFFECT) when (editor.selection) {
        Selection.TEXT -> editor.selectedText?.let { overlayKey(OverlayKind.TEXT, it) }
        Selection.IMAGE -> editor.selectedImage?.let { overlayKey(OverlayKind.IMAGE, it) }
        Selection.VIDEO -> editor.selectedVideo?.let { overlayKey(OverlayKind.VIDEO, it) }
        else -> null
    } else null
    val blocks = unifiedSpans(project, if (editor.tool == Tool.AUDIO) editor.selectedAudio else null, transformKey, editor.tool == Tool.EFFECT)
    val chosenKind = when (editor.selection) {
        Selection.AUDIO -> TrackKind.AUDIO
        Selection.TEXT -> TrackKind.TEXT
        Selection.IMAGE -> TrackKind.IMAGE
        Selection.VIDEO -> TrackKind.VIDEO_OVERLAY
        else -> null
    }
    val chosenId = when (editor.selection) {
        Selection.AUDIO -> editor.selectedAudio
        Selection.TEXT -> editor.selectedText
        Selection.IMAGE -> editor.selectedImage
        Selection.VIDEO -> editor.selectedVideo
        else -> null
    }
    val actions = BlockActions(
        select = { block ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.selectAudio(block.itemId)
                TrackKind.TEXT -> editor.selectText(block.itemId, position())
                TrackKind.IMAGE -> editor.selectImage(block.itemId, position())
                TrackKind.VIDEO_OVERLAY -> editor.selectVideo(block.itemId, position())
            }
        },
        hold = { block ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.holdAudio(block.itemId)
                TrackKind.TEXT -> editor.holdText(block.itemId)
                TrackKind.IMAGE -> editor.holdImage(block.itemId)
                TrackKind.VIDEO_OVERLAY -> editor.holdVideo(block.itemId)
            }
        },
        menu = { block ->
            if (block.kind == TrackKind.AUDIO && editor.quickMenu) {
                QuickMenu(editor, position) { onPickAudio(position(), block.itemId) }
            } else if (editor.quickMenu) {
                QuickMenu(editor, position) {}
            }
        },
        move = { block, ms ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.moveAudio(block.itemId, ms)
                TrackKind.TEXT -> editor.moveText(block.itemId, ms)
                TrackKind.IMAGE -> editor.moveImage(block.itemId, ms)
                TrackKind.VIDEO_OVERLAY -> editor.moveVideo(block.itemId, ms)
            }
        },
        // satu ruang baris untuk semua jenis, jadi objek bebas pindah ke baris mana pun
        lane = { block, lane -> editor.setOverlayLane(block.kind.overlay, block.itemId, lane) },
        start = { block, ms ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.setAudioStart(block.itemId, ms)
                TrackKind.TEXT -> editor.setTextStart(block.itemId, ms)
                TrackKind.IMAGE -> editor.setImageStart(block.itemId, ms)
                TrackKind.VIDEO_OVERLAY -> editor.setVideoStart(block.itemId, ms)
            }
        },
        end = { block, ms ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.setAudioEnd(block.itemId, ms)
                TrackKind.TEXT -> editor.setTextEnd(block.itemId, ms)
                TrackKind.IMAGE -> editor.setImageEnd(block.itemId, ms)
                TrackKind.VIDEO_OVERLAY -> editor.setVideoEnd(block.itemId, ms)
            }
        },
        position = position,
        moveKey = { block, from, to -> editor.moveKey(block.kind, block.itemId, from, to, block.endMs - block.startMs) },
    )
    Lanes(blocks, project.overlayLanes(), width, chosenKind, chosenId, actions)
}
