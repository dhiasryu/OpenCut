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
import id.iasryu.editor.domain.Timed
import id.iasryu.editor.domain.lanesOf
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal val LANE = 32.dp
internal val TextColor = Color(0xFF8A5CC2)
internal val AudioColor = Color(0xFF2E9B7A)
internal val ImageColor = Color(0xFFCF7A3B)
internal val VideoColor = Color(0xFF3D7BD9)

internal fun rowsOf(items: List<Timed>) = (lanesOf(items).values.maxOrNull() ?: 0) + 1

internal class Span(
    override val id: Long,
    override val startMs: Long,
    override val endMs: Long,
    override val lane: Int,
    val label: String = "",
    val locked: Boolean = false,
    val hidden: Boolean = false,
) : Timed

private class BlockActions(
    val select: (Long) -> Unit,
    val hold: (Long) -> Unit,
    val menu: @Composable (Long) -> Unit,
    val move: (Long, Long) -> Unit,
    val lane: (Long, Int) -> Unit,
    val start: (Long, Long) -> Unit,
    val end: (Long, Long) -> Unit,
)

@Composable
internal fun TextTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.texts.map {
        Span(it.id, it.startMs, it.endMs, it.lane, it.content.ifBlank { "Teks" }, it.locked, it.hidden)
    }
    Lanes(
        blocks, width, TextColor,
        chosen = editor.selectedText.takeIf { editor.selection == Selection.TEXT },
        BlockActions(
            select = { editor.selectText(it, position()) },
            hold = editor::holdText,
            menu = { if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = editor::moveText,
            lane = editor::setTextLane,
            start = editor::setTextStart,
            end = editor::setTextEnd,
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
        Span(it.id, it.startMs, it.endIn(total), it.lane, "Audio ${i + 1}", it.locked, it.hidden)
    }
    Lanes(
        blocks, width, AudioColor,
        chosen = editor.selectedAudio.takeIf { editor.selection == Selection.AUDIO },
        BlockActions(
            select = editor::selectAudio,
            hold = editor::holdAudio,
            menu = { id -> if (editor.quickMenu) QuickMenu(editor, position) { onPickAudio(position(), id) } },
            move = editor::moveAudio,
            lane = editor::setAudioLane,
            start = editor::setAudioStart,
            end = editor::setAudioEnd,
        ),
    )
}

@Composable
internal fun ImageTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.images.mapIndexed { i, it ->
        Span(it.id, it.startMs, it.endMs, it.lane, "Foto ${i + 1}", it.locked, it.hidden)
    }
    Lanes(
        blocks, width, ImageColor,
        chosen = editor.selectedImage.takeIf { editor.selection == Selection.IMAGE },
        BlockActions(
            select = { editor.selectImage(it, position()) },
            hold = editor::holdImage,
            menu = { if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = editor::moveImage,
            lane = editor::setImageLane,
            start = editor::setImageStart,
            end = editor::setImageEnd,
        ),
    )
}

@Composable
internal fun VideoTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val blocks = editor.project.videos.mapIndexed { i, it ->
        Span(it.id, it.startMs, it.endIn(editor.project.totalMs), it.lane, "Video ${i + 1}", it.locked, it.hidden)
    }
    Lanes(
        blocks, width, VideoColor,
        chosen = editor.selectedVideo.takeIf { editor.selection == Selection.VIDEO },
        BlockActions(
            select = { editor.selectVideo(it, position()) },
            hold = editor::holdVideo,
            menu = { if (editor.quickMenu) QuickMenu(editor, position) {} },
            move = editor::moveVideo,
            lane = editor::setVideoOverlayLane,
            start = editor::setVideoStart,
            end = editor::setVideoEnd,
        ),
    )
}

/** Baris-baris item. Item terpilih bisa digeser ke segala arah dan ditarik sisi kiri-kanannya. */
@Composable
private fun Lanes(blocks: List<Span>, width: Dp, color: Color, chosen: Long?, actions: BlockActions) {
    val lanes = lanesOf(blocks)
    Box(Modifier.width(width).height(LANE * rowsOf(blocks))) {
        blocks.forEach { block ->
            // satu induk untuk semua item agar geseran tidak terputus saat pindah baris
            key(block.id) {
                ItemBlock(block, lanes.getValue(block.id), color, block.id == chosen, actions)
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
            .combinedClickable(onClick = { actions.select(block.id) }, onLongClick = { actions.hold(block.id) })
            .then(
                if (movable) Modifier.dragBlock(
                    block.id,
                    from = { block.startMs },
                    onTime = { actions.move(block.id, magnet.snapMove(it, block.endMs - block.startMs)) },
                    onVertical = { lift = it },
                    onDone = {
                        val steps = (lift / laneHeight).roundToInt()
                        if (steps != 0) actions.lane(block.id, lane + steps)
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
        if (chosen) actions.menu(block.id)
        if (movable) {
            val handle = min(16.dp, width / 3)
            Handle(handle, Alignment.CenterStart, Modifier.dragTime(block.id, { block.startMs }) {
                actions.start(block.id, magnet.snap(it))
            })
            Handle(handle, Alignment.CenterEnd, Modifier.dragTime(block.id, { block.endMs }) {
                actions.end(block.id, magnet.snap(it))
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
