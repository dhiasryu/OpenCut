package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import id.iasryu.editor.domain.Timed
import id.iasryu.editor.domain.lanesOf
import kotlin.math.roundToLong

internal val LANE = 32.dp
private val TextColor = Color(0xFF5A3F7A)
private val AudioColor = Color(0xFF1F5C4A)

/** Jumlah baris yang ditampilkan; selebihnya digulir tegak. */
internal fun visibleRows(items: List<Timed>, cap: Int) = ((lanesOf(items).values.maxOrNull() ?: 0) + 1).coerceAtMost(cap)

private class Block(
    override val id: Long,
    override val startMs: Long,
    override val endMs: Long,
    val label: String,
) : Timed

private class BlockActions(
    val select: (Long) -> Unit,
    val hold: (Long) -> Unit,
    val menu: @Composable () -> Unit,
    val move: (Long, Long) -> Unit,
    val start: (Long, Long) -> Unit,
    val end: (Long, Long) -> Unit,
)

@Composable
internal fun TextTracks(editor: EditorViewModel, position: () -> Long, width: Dp, cap: Int) {
    val blocks = editor.project.texts.map { Block(it.id, it.startMs, it.endMs, it.content.ifBlank { "Teks" }) }
    Lanes(
        blocks, width, cap, TextColor,
        chosen = editor.selectedText.takeIf { editor.selection == Selection.TEXT },
        BlockActions(
            { editor.selectText(it, position()) }, editor::holdText,
            { if (editor.quickMenu) QuickMenu(editor, position) },
            editor::moveText, editor::setTextStart, editor::setTextEnd,
        ),
    )
}

@Composable
internal fun AudioTracks(editor: EditorViewModel, position: () -> Long, width: Dp, cap: Int) {
    val total = editor.project.totalMs
    // bagian setelah akhir video tidak ditampilkan karena tidak terdengar
    val blocks = editor.project.audios.mapIndexed { i, it ->
        Block(it.id, it.startMs, it.endIn(total), "Audio ${i + 1}")
    }
    Lanes(
        blocks, width, cap, AudioColor,
        chosen = editor.selectedAudio.takeIf { editor.selection == Selection.AUDIO },
        BlockActions(
            editor::selectAudio, editor::holdAudio,
            { if (editor.quickMenu) QuickMenu(editor, position) },
            editor::moveAudio, editor::setAudioStart, editor::setAudioEnd,
        ),
    )
}

/** Baris-baris item. Item terpilih bisa digeser dan ditarik sisi kiri-kanannya. */
@Composable
private fun Lanes(blocks: List<Block>, width: Dp, cap: Int, color: Color, chosen: Long?, actions: BlockActions) {
    val lanes = lanesOf(blocks)
    val count = (lanes.values.maxOrNull() ?: 0) + 1
    Box(Modifier.width(width).height(LANE * visibleRows(blocks, cap)).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(LANE * count)) {
            blocks.forEach { block ->
                // satu induk untuk semua item agar geseran tidak terputus saat pindah baris
                key(block.id) {
                    ItemBlock(block, lanes.getValue(block.id), color, block.id == chosen, actions)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemBlock(block: Block, lane: Int, color: Color, chosen: Boolean, actions: BlockActions) {
    val width = widthOf(block.endMs - block.startMs)
    val shape = RoundedCornerShape(4.dp)
    val magnet = rememberMagnet()
    Box(
        Modifier
            .offset(x = widthOf(block.startMs), y = LANE * lane)
            .width(width).height(LANE - 2.dp)
            .clip(shape).background(color)
            .border(2.dp, if (chosen) SelectedColor else Color.Transparent, shape)
            .combinedClickable(onClick = { actions.select(block.id) }, onLongClick = { actions.hold(block.id) })
            .then(
                if (chosen) Modifier.dragTime(block.id, { block.startMs }) { actions.move(block.id, magnet.snapMove(it, block.endMs - block.startMs)) }
                else Modifier
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            block.label,
            Modifier.padding(horizontal = if (chosen) 18.dp else 6.dp),
            fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (chosen) {
            actions.menu()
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
