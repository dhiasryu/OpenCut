package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.textLanes
import kotlin.math.roundToLong

internal val LANE = 32.dp
private val TextColor = Color(0xFF5A3F7A)

/** Baris-baris teks. Teks terpilih bisa digeser dan ditarik sisi kiri-kanannya. */
@Composable
internal fun TextTracks(editor: EditorViewModel, position: () -> Long, width: Dp) {
    val texts = editor.project.texts
    val lanes = textLanes(texts)
    val count = (lanes.values.maxOrNull() ?: 0) + 1
    Box(Modifier.width(width).height(LANE * minOf(count, 3)).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(LANE * count)) {
            texts.forEach { item ->
                // satu induk untuk semua teks agar geseran tidak terputus saat pindah baris
                key(item.id) {
                    TextBlock(editor, item, lanes.getValue(item.id), position)
                }
            }
        }
    }
}

@Composable
private fun TextBlock(editor: EditorViewModel, item: TextItem, lane: Int, position: () -> Long) {
    val chosen = editor.selection == Selection.TEXT && editor.selectedText == item.id
    val width = widthOf(item.lengthMs)
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier
            .offset(x = widthOf(item.startMs), y = LANE * lane)
            .width(width).height(LANE - 2.dp)
            .clip(shape).background(TextColor)
            .border(2.dp, if (chosen) SelectedColor else Color.Transparent, shape)
            .clickable { editor.selectText(item.id, position()) }
            .then(
                if (chosen) Modifier.dragTime(item.id, { item.startMs }) { editor.moveText(item.id, it) }
                else Modifier
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            item.content.ifBlank { "Teks" },
            Modifier.padding(horizontal = if (chosen) 18.dp else 6.dp),
            fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (chosen) {
            val handle = min(16.dp, width / 3)
            Handle(handle, Alignment.CenterStart, Modifier.dragTime(item.id, { item.startMs }) {
                editor.setTextStart(item.id, it)
            })
            Handle(handle, Alignment.CenterEnd, Modifier.dragTime(item.id, { item.endMs }) {
                editor.setTextEnd(item.id, it)
            })
        }
    }
}

@Composable
private fun BoxScope.Handle(width: Dp, side: Alignment, drag: Modifier) {
    Box(
        Modifier.align(side).width(width).fillMaxHeight().then(drag).background(SelectedColor),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(2.dp).height(12.dp).background(Color.Black))
    }
}

/** Geseran mendatar yang diubah menjadi waktu, dihitung dari nilai saat jari mulai menyentuh. */
@Composable
private fun Modifier.dragTime(key: Any, from: () -> Long, onTime: (Long) -> Unit): Modifier {
    val pxPerMs = with(LocalDensity.current) { SECOND.toPx() } / 1000f
    val start by rememberUpdatedState(from)
    val apply by rememberUpdatedState(onTime)
    return pointerInput(key, pxPerMs) {
        var origin = 0L
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                origin = start()
                moved = 0f
            },
        ) { change, amount ->
            change.consume()
            moved += amount
            apply(origin + (moved / pxPerMs).roundToLong())
        }
    }
}
