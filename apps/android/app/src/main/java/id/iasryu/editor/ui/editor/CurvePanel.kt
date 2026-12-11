package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import id.iasryu.editor.R
import id.iasryu.editor.domain.Curve
import id.iasryu.editor.domain.Keyframe

private val CurvePanelHeight = 264.dp
/** Kolom samping dibuat sempit seperti referensi supaya area kurva selebar mungkin. */
private val CurveSideWidth = 44.dp
private val PlotBackground = Color(0xFF3A3F63)
private val CurveMuted = Color(0xFFB4B8D0)

/** Rentang y yang bisa digeser pegangan (kurva boleh melompati 0..1 sedikit). */
private const val Y_MIN = -0.6f
private const val Y_MAX = 1.6f

private val Presets = listOf(Curve.LINEAR, Curve.EASE_IN, Curve.EASE_OUT, Curve.EASE_IN_OUT)

/**
 * Menu kurva untuk keyframe volume: editor cubic bezier dengan dua pegangan, pilihan preset di
 * kanan, dan pemilih bagian (keyframe ke keyframe berikutnya) di bawah.
 * Kurva "COBA" (pantul dan tangga) ditunda; lihat rencana di PANDUAN.md.
 */
@Composable
internal fun CurvePanel(
    keys: List<Keyframe>,
    startIndex: Int,
    onCurve: (index: Int, curve: Curve) -> Unit,
    onBack: () -> Unit,
) {
    val segments = (keys.size - 1).coerceAtLeast(0)
    var seg by remember { mutableIntStateOf(startIndex.coerceIn(0, (segments - 1).coerceAtLeast(0))) }
    seg = seg.coerceIn(0, (segments - 1).coerceAtLeast(0))
    var more by remember { mutableStateOf(false) }
    val curve = keys.getOrNull(seg)?.curve ?: Curve.LINEAR
    val accent = MaterialTheme.colorScheme.primary

    Row(
        Modifier.fillMaxWidth().height(CurvePanelHeight).background(PanelColor).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.width(CurveSideWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CurveSideButton(R.drawable.ic_back, "Kembali", true) { onBack() }
            CurveSideButton(R.drawable.ic_swap, "Tukar", false) {}
            Box {
                Box(
                    Modifier.fillMaxWidth().height(MenuChipHeight).clip(RoundedCornerShape(MenuCorner)).clickable { more = true },
                    contentAlignment = Alignment.Center,
                ) { Text("•••", color = Color.White, fontSize = 14.sp) }
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem(
                        text = { Text("Kembalikan ke linear") },
                        onClick = { more = false; if (segments > 0) onCurve(seg, Curve.LINEAR) },
                    )
                }
            }
            Box(Modifier.height(MenuChipHeight))
        }

        Column(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(MenuCorner)).background(PlotBackground)) {
            if (segments == 0) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Tambah minimal 2 keyframe untuk mengatur kurva", fontSize = 12.sp, color = CurveMuted)
                }
            } else {
                CurveEditor(curve, Modifier.weight(1f).fillMaxWidth()) { onCurve(seg, it) }
            }
            Row(
                Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton("‹", enabled = seg > 0) { seg-- }
                val from = keys.getOrNull(seg)
                val to = keys.getOrNull(seg + 1)
                val summary = if (from == null || to == null) "" else {
                    val a = (from.value * 100).roundToInt()
                    val b = (to.value * 100).roundToInt()
                    "\n$a% → $b%" + if (a == b) " (sama: kurva tidak terdengar)" else ""
                }
                Text(
                    (if (segments == 0) "CUBIC BEZIER EASING" else "CUBIC BEZIER EASING  ${seg + 1}/$segments") + summary,
                    Modifier.weight(1f), fontSize = 10.sp, color = CurveMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                StepButton("›", enabled = seg < segments - 1) { seg++ }
            }
        }

        Column(Modifier.width(CurveSideWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Presets.forEach { preset ->
                val active = segments > 0 && curve == preset
                Box(
                    Modifier.fillMaxWidth().height(MenuChipHeight).clip(RoundedCornerShape(MenuCorner))
                        .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable(enabled = segments > 0) { onCurve(seg, preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val path = Path().apply {
                            moveTo(0f, size.height)
                            cubicTo(
                                preset.x1 * size.width, size.height * (1f - preset.y1),
                                preset.x2 * size.width, size.height * (1f - preset.y2),
                                size.width, 0f,
                            )
                        }
                        drawPath(path, if (active) accent else Color.White, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
private fun CurveSideButton(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(MenuChipHeight).clip(RoundedCornerShape(MenuCorner)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = if (enabled) Color.White else MenuDisabledColor, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A2E4A)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (enabled) Color.White else Color(0xFF5A5F80), fontSize = 18.sp) }
}

/** Editor kurva: kotak satuan putus-putus, kurva hijau, dua pegangan putih yang bisa digeser. */
@Composable
private fun CurveEditor(curve: Curve, modifier: Modifier, onChange: (Curve) -> Unit) {
    val latest by rememberUpdatedState(curve)
    val emit by rememberUpdatedState(onChange)
    val accent = MaterialTheme.colorScheme.primary
    var dragging by remember { mutableIntStateOf(0) }
    Canvas(
        modifier.padding(horizontal = 4.dp, vertical = 2.dp).pointerInput(Unit) {
            // kotak satuan: lebar penuh dikurangi tepi, tinggi dibagi antara Y_MIN dan Y_MAX
            fun area(): Pair<Offset, Offset> {
                val inset = 16.dp.toPx()
                val topLeft = Offset(inset, inset)
                val size = Offset(this.size.width - 2 * inset, this.size.height - 2 * inset)
                return topLeft to size
            }
            fun toPoint(x: Float, y: Float): Offset {
                val (o, s) = area()
                val ySpan = Y_MAX - Y_MIN
                return Offset(o.x + x * s.x, o.y + (Y_MAX - y) / ySpan * s.y)
            }
            fun fromPoint(p: Offset): Pair<Float, Float> {
                val (o, s) = area()
                val ySpan = Y_MAX - Y_MIN
                return ((p.x - o.x) / s.x).coerceIn(0f, 1f) to (Y_MAX - (p.y - o.y) / s.y * ySpan).coerceIn(Y_MIN, Y_MAX)
            }
            detectDragGestures(
                onDragStart = { start ->
                    val c = latest
                    val d1 = (toPoint(c.x1, c.y1) - start).getDistance()
                    val d2 = (toPoint(c.x2, c.y2) - start).getDistance()
                    dragging = if (d1 <= d2) 1 else 2
                },
                onDragEnd = { dragging = 0 },
                onDragCancel = { dragging = 0 },
            ) { change, _ ->
                change.consume()
                val (x, y) = fromPoint(change.position)
                val c = latest
                emit(if (dragging == 1) c.copy(x1 = x, y1 = y) else c.copy(x2 = x, y2 = y))
            }
        },
    ) {
        val inset = 16.dp.toPx()
        val w = size.width - 2 * inset
        val h = size.height - 2 * inset
        val ySpan = Y_MAX - Y_MIN
        fun px(x: Float) = inset + x * w
        fun py(y: Float) = inset + (Y_MAX - y) / ySpan * h
        // bingkai putih: batas seluruh rentang y; pegangan dan kurva tidak bisa keluar darinya
        drawRect(Color(0xCCFFFFFF), Offset(inset, inset), androidx.compose.ui.geometry.Size(w, h), style = Stroke(1.5.dp.toPx()))
        // kotak satuan (0..1)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        val box = Stroke(1.dp.toPx(), pathEffect = dash)
        drawRect(Color(0x55FFFFFF), Offset(px(0f), py(1f)), androidx.compose.ui.geometry.Size(w, py(0f) - py(1f)), style = box)
        drawLine(Color(0x55FFFFFF), Offset(px(0.5f), 0f), Offset(px(0.5f), size.height), 1.dp.toPx(), pathEffect = dash)
        val c = curve.normalized()
        val p1 = Offset(px(c.x1), py(c.y1))
        val p2 = Offset(px(c.x2), py(c.y2))
        val start = Offset(px(0f), py(0f))
        val end = Offset(px(1f), py(1f))
        drawLine(Color.White, start, p1, 3.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, end, p2, 3.dp.toPx(), StrokeCap.Round)
        val path = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(p1.x, p1.y, p2.x, p2.y, end.x, end.y)
        }
        clipRect(inset, inset, inset + w, inset + h) {
            drawPath(path, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        drawCircle(accent, 5.dp.toPx(), start)
        drawCircle(accent, 5.dp.toPx(), end)
        drawCircle(Color.White, 11.dp.toPx(), p1)
        drawCircle(Color.White, 11.dp.toPx(), p2)
    }
}
