package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.Prop
import id.iasryu.editor.domain.at
import id.iasryu.editor.domain.hasKeyAt
import id.iasryu.editor.domain.IMAGE_SCALE_MAX
import id.iasryu.editor.domain.IMAGE_SCALE_MIN
import id.iasryu.editor.domain.OverlayKind
import id.iasryu.editor.domain.SKEW_MAX
import id.iasryu.editor.domain.SKEW_MIN
import id.iasryu.editor.domain.VIDEO_SCALE_MAX
import id.iasryu.editor.domain.VIDEO_SCALE_MIN
import id.iasryu.editor.domain.frameHeightPx
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.video
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.domain.frameWidthPx
import id.iasryu.editor.domain.layerSizePx
import id.iasryu.editor.domain.overlayLanes
import id.iasryu.editor.domain.resizeHeight
import id.iasryu.editor.domain.resizeWidth
import id.iasryu.editor.domain.stackIndex
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Tombol Move & Transform memakai panel ini; jenis lain memakai ToolPanel. */
internal val Tool.isTransform: Boolean
    get() = this == Tool.IMAGE_PLACE || this == Tool.VIDEO_PLACE || this == Tool.TEXT_PLACE

private enum class TransformMode { MOVE, ROTATE, RESIZE, SKEW }

private val PanelHeight = MenuChipHeight * 4 + 6.dp * 3
private val FieldBackground = Color(0xFF2B2F42)
private val HintColor = Color(0xFF8A8A92)

/** Nilai transformasi satu objek, sama untuk foto, video, dan teks. */
private data class Layer(
    val kind: OverlayKind,
    val id: Long,
    val x: Float,
    val y: Float,
    val scale: Float,
    val stretch: Float,
    val rotation: Float,
    val skewX: Float,
    val skewY: Float,
    /** Lebar / tinggi berkas asli; hanya bermakna bila [freeSize] benar. */
    val mediaRatio: Float,
    val minScale: Float,
    val maxScale: Float,
    /** Foto dan video bisa dilebarkan dan dimiringkan terpisah; teks hanya berubah ukuran. */
    val freeSize: Boolean,
)

@Composable
internal fun TransformPanel(tool: Tool, editor: EditorViewModel, onBack: () -> Unit) {
    val project = editor.project
    val now = editor.playhead()
    val layer: Layer? = when (tool) {
        Tool.IMAGE_PLACE -> project.image(editor.selectedImage)?.let { raw ->
            val it = raw.at(now - raw.startMs)
            val bitmap = cachedPreview(it.uri)
            val ratio = bitmap?.takeIf { b -> b.height > 0 }?.let { b -> b.width.toFloat() / b.height } ?: 1f
            Layer(OverlayKind.IMAGE, it.id, it.x, it.y, it.scale, it.stretch, it.rotation, it.skewX, it.skewY, ratio, IMAGE_SCALE_MIN, IMAGE_SCALE_MAX, true)
        }
        Tool.VIDEO_PLACE -> project.video(editor.selectedVideo)?.let { raw ->
            val it = raw.at(now - raw.startMs)
            val ratio = editor.videoAspect[it.id] ?: (16f / 9f)
            Layer(OverlayKind.VIDEO, it.id, it.x, it.y, it.scale, it.stretch, it.rotation, it.skewX, it.skewY, ratio, VIDEO_SCALE_MIN, VIDEO_SCALE_MAX, true)
        }
        else -> project.text(editor.selectedText)?.let { raw ->
            val it = raw.at(now - raw.startMs)
            Layer(OverlayKind.TEXT, it.id, it.x, it.y, it.size, 1f, it.rotation, 0f, 0f, 1f, TEXT_SIZE_RANGE.start, TEXT_SIZE_RANGE.endInclusive, false)
        }
    }
    var mode by remember { mutableStateOf(TransformMode.MOVE) }
    var lock by remember { mutableStateOf(true) }
    var more by remember { mutableStateOf(false) }
    var showCurve by remember { mutableStateOf(false) }
    val isText = tool != Tool.IMAGE_PLACE && tool != Tool.VIDEO_PLACE
    // grup keyframe tiap mode: tombol keyframe dan kurva bekerja pada grup yang sedang dibuka
    val group: List<String> = when (mode) {
        TransformMode.MOVE -> listOf(Prop.X, Prop.Y)
        TransformMode.ROTATE -> listOf(Prop.ROTATION)
        TransformMode.RESIZE -> if (isText) listOf(Prop.SIZE) else listOf(Prop.SCALE, Prop.STRETCH)
        TransformMode.SKEW -> listOf(Prop.SKEW_X, Prop.SKEW_Y)
    }
    val tracked = editor.selectedTracks()
    val rel = tracked?.let { now - it.second } ?: 0L
    val hasKey = tracked?.first?.hasKeyAt(group, rel) == true
    val groupKeys = tracked?.first?.get(group.first()) ?: emptyList()
    if (showCurve && groupKeys.size >= 2) {
        CurvePanel(
            keys = groupKeys,
            startIndex = groupKeys.indexOfLast { it.timeMs <= rel },
            onCurve = { index, curve -> editor.setTrackCurve(group, index, curve) },
            onBack = { showCurve = false },
        )
        return
    }
    showCurve = false

    fun position(x: Float, y: Float) {
        when (tool) {
            Tool.IMAGE_PLACE -> editor.updateImage { it.copy(x = x, y = y) }
            Tool.VIDEO_PLACE -> editor.updateVideo { it.copy(x = x, y = y) }
            else -> editor.updateText { it.copy(x = x, y = y) }
        }
    }
    fun rotate(deg: Float) {
        when (tool) {
            Tool.IMAGE_PLACE -> editor.updateImage { it.copy(rotation = deg) }
            Tool.VIDEO_PLACE -> editor.updateVideo { it.copy(rotation = deg) }
            else -> editor.updateText { it.copy(rotation = deg) }
        }
    }
    fun size(scale: Float, stretch: Float) {
        when (tool) {
            Tool.IMAGE_PLACE -> editor.updateImage { it.copy(scale = scale, stretch = stretch) }
            Tool.VIDEO_PLACE -> editor.updateVideo { it.copy(scale = scale, stretch = stretch) }
            else -> editor.updateText { it.copy(size = scale) }
        }
    }
    fun skew(x: Float, y: Float) {
        when (tool) {
            Tool.IMAGE_PLACE -> editor.updateImage { it.copy(skewX = x, skewY = y) }
            Tool.VIDEO_PLACE -> editor.updateVideo { it.copy(skewX = x, skewY = y) }
            else -> Unit
        }
    }
    fun stack(z: Int) {
        val l = layer ?: return
        val count = project.overlayLanes().size
        if (count > 0) editor.setOverlayLane(l.kind, l.id, count - 1 - z.coerceIn(0, count - 1))
    }

    Row(
        Modifier.fillMaxWidth().height(PanelHeight).background(PanelColor).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // kolom kiri: kembali, keyframe, kurva, lainnya
        Column(Modifier.width(MenuSideWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SideButton(R.drawable.ic_back, "Kembali") { onBack() }
            SideButton(
                if (hasKey) R.drawable.ic_keyframe_filled else R.drawable.ic_keyframe, "Keyframe",
                active = hasKey, enabled = layer != null && rel >= 0,
            ) { editor.toggleKeys(group) }
            SideButton(R.drawable.ic_curve, "Kurva", enabled = groupKeys.size >= 2) { showCurve = true }
            Box {
                SideButton(null, "Lainnya") { more = true }
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem(
                        text = { Text("Atur ulang transformasi") },
                        onClick = {
                            more = false
                            layer?.let {
                                position(0.5f, 0.5f)
                                rotate(0f)
                                size(it.scale, 1f)
                                skew(0f, 0f)
                            }
                        },
                    )
                }
            }
        }

        Box(
            Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(MenuCorner)).background(Color(0xFF23263A)),
            contentAlignment = Alignment.Center,
        ) {
            if (layer == null) {
                Text("Pilih objek dulu", fontSize = 12.sp, color = HintColor)
            } else when (mode) {
                TransformMode.MOVE -> MovePage(project.frameWidthPx(), project.frameHeightPx(), layer, project.stackIndex(layer.kind, layer.id), ::position, ::stack)
                TransformMode.ROTATE -> RotatePage(layer.rotation, ::rotate)
                TransformMode.RESIZE -> ResizePage(layer, project.frameWidthPx(), lock, { lock = !lock }, ::size)
                TransformMode.SKEW -> SkewPage(layer, ::skew)
            }
        }

        // kolom kanan: Move, Rotate, Resize, Skew
        Column(Modifier.width(MenuSideWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SideButton(R.drawable.ic_arrows, "Pindah", active = mode == TransformMode.MOVE) { mode = TransformMode.MOVE }
            SideButton(R.drawable.ic_rotate, "Putar", active = mode == TransformMode.ROTATE) { mode = TransformMode.ROTATE }
            SideButton(R.drawable.ic_expand, "Ukuran", active = mode == TransformMode.RESIZE) { mode = TransformMode.RESIZE }
            SideButton(R.drawable.ic_skew, "Miring", active = mode == TransformMode.SKEW, enabled = layer?.freeSize != false) { mode = TransformMode.SKEW }
        }
    }
}

@Composable
internal fun SideButton(
    icon: Int?,
    description: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxWidth().height(MenuChipHeight)
            .clip(RoundedCornerShape(MenuCorner))
            .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val tint = when {
            !enabled -> MenuDisabledColor
            active -> accent
            else -> Color.White
        }
        if (icon != null) {
            Icon(painterResource(icon), description, tint = tint, modifier = Modifier.size(22.dp))
        } else {
            Text("•••", color = tint, fontSize = 14.sp)
        }
    }
}

private fun format(value: Float, decimals: Int): String =
    String.format(Locale("id", "ID"), "%.${decimals}f", value)

/** Kolom angka kecil berlabel. Hanya nilai yang sah yang diteruskan; saat diketik teks dibiarkan. */
@Composable
internal fun NumberField(
    label: String,
    value: Float,
    decimals: Int,
    modifier: Modifier = Modifier,
    onValue: (Float) -> Unit,
) {
    var text by remember { mutableStateOf(format(value, decimals)) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) { if (!focused) text = format(value, decimals) }
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(MenuChipHeight - 4.dp)
                .clip(RoundedCornerShape(10.dp)).background(FieldBackground),
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = text,
                onValueChange = {
                    text = it
                    it.replace(',', '.').toFloatOrNull()?.let(onValue)
                },
                singleLine = true,
                textStyle = TextStyle(color = accent, fontSize = 14.sp, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (label.isNotEmpty()) Text(label, fontSize = 9.sp, color = HintColor)
    }
}

/** Pita penggeser bergaya penggaris; menggeser jari mengirim selisih piksel. */
@Composable
internal fun ScrubBar(modifier: Modifier = Modifier, onDelta: (Float) -> Unit) {
    var offset by remember { mutableFloatStateOf(0f) }
    val latest by rememberUpdatedState(onDelta)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(
        modifier.clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dx ->
                    change.consume()
                    offset += dx
                    latest(dx)
                }
            },
    ) {
        val gap = 6.dp.toPx()
        var x = ((offset % gap) + gap) % gap
        while (x < size.width) {
            drawLine(Color(0x66FFFFFF), Offset(x, size.height * 0.15f), Offset(x, size.height * 0.85f), 1.dp.toPx())
            x += gap
        }
        drawLine(accent, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
    }
}

@Composable
private fun MovePage(
    frameW: Int,
    frameH: Int,
    layer: Layer,
    z: Int,
    onPosition: (Float, Float) -> Unit,
    onStack: (Int) -> Unit,
) {
    val latest by rememberUpdatedState(layer)
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("X", layer.x * frameW, 2, Modifier.weight(1f)) { onPosition(it / frameW, layer.y) }
            NumberField("Y", layer.y * frameH, 2, Modifier.weight(1f)) { onPosition(layer.x, it / frameH) }
            NumberField("Z", z.toFloat(), 0, Modifier.weight(1f)) { onStack(it.roundToInt()) }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .pointerInput(frameW, frameH) {
                    // posisi dikumpulkan di sini, bukan dibaca ulang dari layer, agar tiap geseran
                    // tidak bergantung pada rekomposisi (dengan keyframe nilai tampil bisa tertinggal)
                    var px = 0f
                    var py = 0f
                    detectDragGestures(onDragStart = { px = latest.x; py = latest.y }) { change, drag ->
                        change.consume()
                        val perPixel = frameW.toFloat() / size.width / frameW
                        px = (px + drag.x * perPixel).coerceIn(0f, 1f)
                        py = (py + drag.y * perPixel * frameW / frameH).coerceIn(0f, 1f)
                        onPosition(px, py)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val len = 10.dp.toPx()
                val w = 1.5.dp.toPx()
                val c = HintColor
                drawLine(c, Offset(0f, 0f), Offset(len, 0f), w); drawLine(c, Offset(0f, 0f), Offset(0f, len), w)
                drawLine(c, Offset(size.width, 0f), Offset(size.width - len, 0f), w); drawLine(c, Offset(size.width, 0f), Offset(size.width, len), w)
                drawLine(c, Offset(0f, size.height), Offset(len, size.height), w); drawLine(c, Offset(0f, size.height), Offset(0f, size.height - len), w)
                drawLine(c, Offset(size.width, size.height), Offset(size.width - len, size.height), w); drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - len), w)
            }
            Text("Geser ke sini untuk memindahkan layer", fontSize = 12.sp, color = HintColor, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun RotatePage(degrees: Float, onRotate: (Float) -> Unit) {
    val latest by rememberUpdatedState(onRotate)
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(PanelHeight - 8.dp)
            .pointerInput(Unit) {
                fun update(p: Offset) {
                    val dx = p.x - size.width / 2f
                    val dy = size.height / 2f - p.y
                    val deg = Math.toDegrees(atan2(dx.toDouble(), dy.toDouble())).toFloat()
                    latest((deg * 10).roundToInt() / 10f)
                }
                detectDragGestures(onDragStart = { update(it) }) { change, _ ->
                    change.consume()
                    update(change.position)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val knob = 14.dp.toPx()
            val radius = min(size.width, size.height) / 2f - knob
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0xFF1A1C2A), radius, center, style = Stroke(stroke))
            drawArc(
                accent, -90f, degrees, false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            val r = Math.toRadians(degrees.toDouble())
            val at = Offset(center.x + radius * sin(r).toFloat(), center.y - radius * cos(r).toFloat())
            drawCircle(Color.White, knob, at)
        }
        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(FieldBackground).padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("${format(degrees, 0)}º", color = accent, fontSize = 22.sp)
        }
    }
}

@Composable
private fun ResizePage(layer: Layer, frameW: Int, lock: Boolean, onLock: () -> Unit, onSize: (Float, Float) -> Unit) {
    val latest by rememberUpdatedState(layer)
    val accent = MaterialTheme.colorScheme.primary
    val px = layerSizePx(layer.scale, layer.stretch, layer.mediaRatio, frameW)
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (layer.freeSize) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumberField("Lebar", px.width, 1, Modifier.weight(1f)) {
                    val r = resizeWidth(layer.scale, layer.stretch, it, frameW, lock, layer.minScale, layer.maxScale)
                    onSize(r.scale, r.stretch)
                }
                Box(
                    Modifier.size(MenuChipHeight - 4.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (lock) accent.copy(alpha = 0.3f) else FieldBackground)
                        .clickable(onClick = onLock),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_link), "Kunci bentuk", tint = Color.White, modifier = Modifier.size(18.dp)) }
                NumberField("Tinggi", px.height, 1, Modifier.weight(1f)) {
                    val r = resizeHeight(layer.scale, layer.stretch, it, layer.mediaRatio, frameW, lock, layer.minScale, layer.maxScale)
                    onSize(r.scale, r.stretch)
                }
            }
        } else {
            NumberField("Ukuran (%)", layer.scale * 100f, 0, Modifier.width(120.dp).align(Alignment.CenterHorizontally)) {
                onSize((it / 100f).coerceIn(layer.minScale, layer.maxScale), 1f)
            }
        }
        ScrubBar(Modifier.weight(1f).fillMaxWidth()) { dx ->
            val now = latest
            val factor = exp(dx / 300f)
            if (now.freeSize) {
                val w = layerSizePx(now.scale, now.stretch, now.mediaRatio, frameW).width * factor
                val r = resizeWidth(now.scale, now.stretch, w, frameW, true, now.minScale, now.maxScale)
                onSize(r.scale, r.stretch)
            } else {
                onSize((now.scale * factor).coerceIn(now.minScale, now.maxScale), 1f)
            }
        }
    }
}

@Composable
private fun SkewPage(layer: Layer, onSkew: (Float, Float) -> Unit) {
    val latest by rememberUpdatedState(layer)
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            NumberField("X SKEW", layer.skewX, 1, Modifier.width(90.dp)) { onSkew(it.coerceIn(SKEW_MIN, SKEW_MAX), layer.skewY) }
            NumberField("Y SKEW", layer.skewY, 1, Modifier.width(90.dp)) { onSkew(layer.skewX, it.coerceIn(SKEW_MIN, SKEW_MAX)) }
        }
        ScrubBar(Modifier.weight(1f).fillMaxWidth()) { dx ->
            val now = latest
            onSkew((now.skewX + dx * 0.1f).coerceIn(SKEW_MIN, SKEW_MAX), now.skewY)
        }
        ScrubBar(Modifier.weight(1f).fillMaxWidth()) { dx ->
            val now = latest
            onSkew(now.skewX, (now.skewY + dx * 0.1f).coerceIn(SKEW_MIN, SKEW_MAX))
        }
    }
}
