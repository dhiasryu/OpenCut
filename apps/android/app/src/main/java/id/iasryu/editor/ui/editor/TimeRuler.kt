package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.domain.labelStep
import id.iasryu.editor.domain.minorStep
import kotlin.math.ceil

private val Tick = Color(0xFF6E6E78)

/** Penggaris selebar layar; garis tengahnya sama dengan garis putar timeline. */
@Composable
internal fun TimeRuler(position: () -> Long, second: Dp, totalMs: Long) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxWidth().height(20.dp).clipToBounds()) {
        val pxPerMs = second.toPx() / 1000f
        val center = size.width / 2f
        val at = position()
        val minor = minorStep(pxPerMs, 6.dp.toPx())
        val label = labelStep(pxPerMs, 44.dp.toPx())
        val first = ceil(((at - center / pxPerMs).coerceAtLeast(0f)) / minor).toLong() * minor
        val last = minOf(totalMs, at + (center / pxPerMs).toLong())
        var ms = first
        while (ms <= last) {
            val x = center + (ms - at) * pxPerMs
            val whole = ms % 1000L == 0L
            drawLine(
                Tick,
                Offset(x, size.height - if (whole) 8.dp.toPx() else 4.dp.toPx()),
                Offset(x, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            if (ms % label == 0L) {
                val text = measurer.measure(time(ms), TextStyle(Color.LightGray, 9.sp))
                drawText(text, topLeft = Offset(x - text.size.width / 2f, 0f))
            }
            ms += minor
        }
        drawLine(Color.White, Offset(center, size.height - 10.dp.toPx()), Offset(center, size.height), 2.dp.toPx())
    }
}
