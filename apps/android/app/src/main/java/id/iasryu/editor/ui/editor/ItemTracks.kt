package id.iasryu.editor.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Timed
import id.iasryu.editor.domain.lanesOf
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

internal fun rowsOf(items: List<Timed>) = (lanesOf(items).values.maxOrNull() ?: 0) + 1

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
) : Timed

private class BlockActions(
    val select: (Span) -> Unit,
    val hold: (Span) -> Unit,
    val menu: @Composable (Span) -> Unit,
    val move: (Span, Long) -> Unit,
    val lane: (Span, Int) -> Unit,
    val start: (Span, Long) -> Unit,
    val end: (Span, Long) -> Unit,
)

@Composable
internal fun TextTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.texts.map {
        Span(uid(TrackKind.TEXT, it.id), it.id, it.startMs, it.endMs, it.lane, it.content.ifBlank { "Teks" }, it.locked, it.hidden, TrackKind.TEXT)
    }
    Lanes(
        blocks, width,
        chosenKind = if (editor.selection == Selection.TEXT) TrackKind.TEXT else null,
        chosenId = editor.selectedText,
        BlockActions(
            select = { block -> editor.selectText(block.itemId, position()) },
            hold = { block -> editor.holdText(block.itemId) },
            menu = { block -> if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = { block, ms -> editor.moveText(block.itemId, ms) },
            lane = { block, lane -> editor.setTextLane(block.itemId, lane) },
            start = { block, ms -> editor.setTextStart(block.itemId, ms) },
            end = { block, ms -> editor.setTextEnd(block.itemId, ms) },
        ),
    )
}

@Composable
internal fun AudioTracks(
    editor: EditorViewModel,
    position: () -> Long,
    width: Dp,
    onPickAudio: (Long, Long?) -> Unit,
) {
    val total = editor.project.totalMs
    // bagian setelah akhir video tidak ditampilkan karena tidak terdengar
    val blocks = editor.project.audios.mapIndexed { i, it ->
        Span(uid(TrackKind.AUDIO, it.id), it.id, it.startMs, it.endIn(total), it.lane, "Audio ${i + 1}", it.locked, it.hidden, TrackKind.AUDIO)
    }
    Lanes(
        blocks, width,
        chosenKind = if (editor.selection == Selection.AUDIO) TrackKind.AUDIO else null,
        chosenId = editor.selectedAudio,
        BlockActions(
            select = { block -> editor.selectAudio(block.itemId, position()) },
            hold = { block -> editor.holdAudio(block.itemId) },
            menu = { block -> if (editor.quickMenu) QuickMenu(editor, position) { onPickAudio(position(), block.itemId) } },
            move = { block, ms -> editor.moveAudio(block.itemId, ms) },
            lane = { block, lane -> editor.setAudioLane(block.itemId, lane) },
            start = { block, ms -> editor.setAudioStart(block.itemId, ms) },
            end = { block, ms -> editor.setAudioEnd(block.itemId, ms) },
        ),
    )
}

@Composable
internal fun ImageTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.images.mapIndexed { i, it ->
        Span(uid(TrackKind.IMAGE, it.id), it.id, it.startMs, it.endMs, it.lane, "Foto ${i + 1}", it.locked, it.hidden, TrackKind.IMAGE)
    }
    Lanes(
        blocks, width,
        chosenKind = if (editor.selection == Selection.IMAGE) TrackKind.IMAGE else null,
        chosenId = editor.selectedImage,
        BlockActions(
            select = { block -> editor.selectImage(block.itemId, position()) },
            hold = { block -> editor.holdImage(block.itemId) },
            menu = { block -> if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = { block, ms -> editor.moveImage(block.itemId, ms) },
            lane = { block, lane -> editor.setImageLane(block.itemId, lane) },
            start = { block, ms -> editor.setImageStart(block.itemId, ms) },
            end = { block, ms -> editor.setImageEnd(block.itemId, ms) },
        ),
    )
}

@Composable
internal fun VideoTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.videos.mapIndexed { i, it ->
        Span(uid(TrackKind.VIDEO_OVERLAY, it.id), it.id, it.startMs, it.endIn(editor.project.totalMs), it.lane, "Video ${i + 1}", it.locked, it.hidden, TrackKind.VIDEO_OVERLAY)
    }
    Lanes(
        blocks, width,
        chosenKind = if (editor.selection == Selection.VIDEO) TrackKind.VIDEO_OVERLAY else null,
        chosenId = editor.selectedVideo,
        BlockActions(
            select = { block -> editor.selectVideo(block.itemId, position()) },
            hold = { block -> editor.holdVideo(block.itemId) },
            menu = { block -> if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = { block, ms -> editor.moveVideo(block.itemId, ms) },
            lane = { block, lane -> editor.setVideoOverlayLane(block.itemId, lane) },
            start = { block, ms -> editor.setVideoStart(block.itemId, ms) },
            end = { block, ms -> editor.setVideoEnd(block.itemId, ms) },
        ),
    )
}

/** Baris-baris item. Item terpilih bisa digeser ke segala arah dan ditarik sisi kiri-kanannya. */
@Composable
private fun Lanes(blocks: List<Span>, width: Dp, chosenKind: TrackKind?, chosenId: Long?, actions: BlockActions) {
    val lanes = lanesOf(blocks)
    Box(Modifier.width(width).height(LANE * rowsOf(blocks))) {
        blocks.forEach { block ->
            // satu induk untuk semua item agar geseran tidak terputus saat pindah baris
            key(block.id) {
                ItemBlock(block, lanes.getValue(block.id), block.kind.color, block.kind == chosenKind && block.itemId == chosenId, actions)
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
                TrackColor.copy(alpha = if (block.hidden) 0.3f else if (block.locked) 0.6f else 1f)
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
        // warna jenis ditampilkan sebagai bar di sisi kiri objek, bukan mewarnai seluruh area
        Box(
            Modifier.align(Alignment.CenterStart).width(4.dp).fillMaxHeight()
                .background(color.copy(alpha = if (block.hidden) 0.3f else 1f)),
        )
        Text(
            if (block.hidden) "${block.label} (tersembunyi)" else block.label,
            Modifier.padding(horizontal = if (movable) 18.dp else 6.dp),
            fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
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

private fun uid(kind: TrackKind, id: Long): Long = (kind.ordinal + 1) * 1_000_000_000_000L + id

internal fun unifiedSpans(project: Project): List<Span> {
    val total = project.totalMs
    val audio = project.audios.mapIndexed { i, it ->
        Span(uid(TrackKind.AUDIO, it.id), it.id, it.startMs, it.endIn(total), it.lane, "Audio ${i + 1}", it.locked, it.hidden, TrackKind.AUDIO)
    }
    val text = project.texts.map { it ->
        Span(uid(TrackKind.TEXT, it.id), it.id, it.startMs, it.endMs, it.lane, it.content.ifBlank { "Teks" }, it.locked, it.hidden, TrackKind.TEXT)
    }
    val image = project.images.mapIndexed { i, it ->
        Span(uid(TrackKind.IMAGE, it.id), it.id, it.startMs, it.endMs, it.lane, "Foto ${i + 1}", it.locked, it.hidden, TrackKind.IMAGE)
    }
    val video = project.videos.mapIndexed { i, it ->
        Span(uid(TrackKind.VIDEO_OVERLAY, it.id), it.id, it.startMs, it.endIn(total), it.lane, "Video ${i + 1}", it.locked, it.hidden, TrackKind.VIDEO_OVERLAY)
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
    val blocks = unifiedSpans(project)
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
                TrackKind.AUDIO -> editor.selectAudio(block.itemId, position())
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
        lane = { block, lane ->
            when (block.kind) {
                TrackKind.AUDIO -> editor.setAudioLane(block.itemId, lane)
                TrackKind.TEXT -> editor.setTextLane(block.itemId, lane)
                TrackKind.IMAGE -> editor.setImageLane(block.itemId, lane)
                TrackKind.VIDEO_OVERLAY -> editor.setVideoOverlayLane(block.itemId, lane)
            }
        },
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
    )
    Lanes(blocks, width, chosenKind, chosenId, actions)
}
