package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.EffectKind
import id.iasryu.editor.domain.colorMatrix
import id.iasryu.editor.domain.hasKeyAt

private val TileSize = 64.dp
private val TileColor = Color(0xFF2B2F42)
private val MutedText = Color(0xFF8A8A92)

/** Kategori di daftar kanan menu 80%. Yang belum tersedia ditandai "Segera". */
private enum class EffectCategory(val label: String, val effects: List<EffectKind>) {
    DASAR(
        "Dasar",
        listOf(
            EffectKind.BRIGHTNESS, EffectKind.CONTRAST, EffectKind.SATURATION,
            EffectKind.GRAYSCALE, EffectKind.SEPIA, EffectKind.NEGATIVE,
        ),
    ),
    BLUR("Blur", listOf(EffectKind.BLUR)),
    FADE("Fade", listOf(EffectKind.FADE_IN, EffectKind.FADE_OUT)),
    RGB("RGB", emptyList()),
    GLITCH("Glitch", emptyList()),
    BEATS("Beats", emptyList()),
    ROTASI("Rotasi", emptyList()),
    SPLIT("Split", emptyList()),
}

/** Efek umum yang tampil di menu depan. */
private val FrontEffects = listOf(
    EffectKind.BRIGHTNESS, EffectKind.CONTRAST, EffectKind.SATURATION,
    EffectKind.GRAYSCALE, EffectKind.BLUR, EffectKind.FADE_IN, EffectKind.FADE_OUT,
)

/** Menu Efek ringkas: deretan kotak efek, penggeser untuk efek terpilih, dan tombol keyframe, kurva, perluas. */
@Composable
internal fun EffectPanel(editor: EditorViewModel, position: () -> Long, onBack: () -> Unit) {
    DisposableEffect(Unit) { onDispose { editor.effectExpanded = false; editor.effectCurve = false } }
    val selected = editor.selectedFx()
    if (selected == null) {
        Box(Modifier.fillMaxWidth().height(96.dp).background(PanelColor), contentAlignment = Alignment.Center) {
            Text("Pilih foto atau video dulu untuk memberi efek.", fontSize = 12.sp, color = MutedText)
        }
        return
    }
    val focus = editor.effectFocus
    if (editor.effectCurve && focus != null && !editor.effectExpanded) {
        EffectCurve(editor, focus, position)
        return
    }
    Row(
        Modifier.fillMaxWidth().background(PanelColor).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.width(44.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SideButton(R.drawable.ic_back, "Selesai") { onBack() }
            FxKeyButtons(editor, focus, position)
            SideButton(R.drawable.ic_arrows, "Perluas") { editor.effectExpanded = true }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FrontEffects) { kind -> EffectTile(editor, kind, selected.first, position) }
            }
            FxSlider(editor, focus, position)
        }
    }
}

/** Menu Efek 80% layar: kategori berderet ke bawah di kanan, efek kategori terpilih di sebelahnya. */
@Composable
internal fun EffectSheet(editor: EditorViewModel, position: () -> Long, modifier: Modifier) {
    val selected = editor.selectedFx() ?: return
    var category by remember { mutableStateOf(EffectCategory.DASAR) }
    val focus = editor.effectFocus
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier.background(PanelColor).padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(MenuChipHeight), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(44.dp)) { SideButton(R.drawable.ic_back, "Ciutkan") { editor.effectExpanded = false } }
            Box(Modifier.width(44.dp)) {
                SideButton(if (editor.playing) R.drawable.ic_pause else R.drawable.ic_play, "Putar atau jeda") { editor.togglePlaying() }
            }
            val total = editor.project.totalMs.coerceAtLeast(1L)
            Slider(
                value = (position().toFloat() / total).coerceIn(0f, 1f),
                onValueChange = { editor.seek((it * total).toLong()) },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0xFF12131B)),
            )
            Box(Modifier.width(44.dp)) { FxKeyButton(editor, focus, position) }
            Box(Modifier.width(44.dp)) { FxCurveButton(editor, focus, position) }
        }
        if (editor.effectCurve && focus != null) {
            Box(Modifier.weight(1f).fillMaxWidth()) { EffectCurve(editor, focus, position) }
        } else {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (category.effects.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Segera hadir", fontSize = 13.sp, color = MutedText)
                        }
                    } else {
                        LazyVerticalGrid(
                            GridCells.Adaptive(TileSize + 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(category.effects) { kind ->
                                EffectTile(editor, kind, selected.first, position)
                            }
                        }
                    }
                }
                Column(
                    Modifier.width(88.dp).fillMaxHeight().clip(RoundedCornerShape(MenuCorner)).background(TileColor),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EffectCategory.entries.forEach { c ->
                        val active = c == category
                        Box(
                            Modifier.fillMaxWidth().height(MenuChipHeight + 4.dp)
                                .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { category = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(c.label, fontSize = 13.sp, color = if (active) accent else Color.White)
                                if (c.effects.isEmpty()) Text("Segera", fontSize = 9.sp, color = MutedText)
                            }
                        }
                    }
                }
            }
        }
        FxSlider(editor, focus, position)
    }
}

@Composable
private fun EffectCurve(editor: EditorViewModel, kind: EffectKind, position: () -> Long) {
    val (_, tracks, start) = editor.selectedFx() ?: return
    val keys = tracks[kind.key] ?: emptyList()
    val rel = position() - start
    if (keys.size < 2) {
        editor.effectCurve = false
        return
    }
    CurvePanel(
        keys = keys,
        startIndex = keys.indexOfLast { it.timeMs <= rel },
        onCurve = { index, curve -> editor.setTrackCurve(listOf(kind.key), index, curve) },
        onBack = { editor.effectCurve = false },
    )
}

@Composable
private fun FxKeyButtons(editor: EditorViewModel, focus: EffectKind?, position: () -> Long) {
    FxKeyButton(editor, focus, position)
    FxCurveButton(editor, focus, position)
}

@Composable
private fun FxKeyButton(editor: EditorViewModel, focus: EffectKind?, position: () -> Long) {
    val (fx, tracks, start) = editor.selectedFx() ?: return
    val on = focus != null && focus.keyable && focus.key in fx
    val rel = position() - start
    val has = on && tracks.hasKeyAt(listOf(focus!!.key), rel)
    SideButton(
        if (has) R.drawable.ic_keyframe_filled else R.drawable.ic_keyframe, "Keyframe",
        active = has, enabled = on && rel >= 0,
    ) { focus?.let { editor.toggleEffectKey(it) } }
}

@Composable
private fun FxCurveButton(editor: EditorViewModel, focus: EffectKind?, position: () -> Long) {
    val tracks = editor.selectedFx()?.second ?: return
    val keys = focus?.let { tracks[it.key] } ?: emptyList()
    SideButton(R.drawable.ic_curve, "Kurva", enabled = keys.size >= 2) { editor.effectCurve = true }
}

/** Penggeser efek terpilih: kolom angka dan pita penggaris yang sama dengan Move & Transform. */
@Composable
private fun FxSlider(editor: EditorViewModel, focus: EffectKind?, position: () -> Long) {
    position() // ikut berubah saat playhead bergerak (nilai keyframe)
    val value = focus?.let { editor.effectValue(it) }
    if (focus == null || value == null) {
        Box(Modifier.fillMaxWidth().height(MenuChipHeight), contentAlignment = Alignment.Center) {
            Text("Ketuk kotak efek untuk menyalakan dan mengatur", fontSize = 12.sp, color = MutedText)
        }
        return
    }
    Row(Modifier.fillMaxWidth().height(MenuChipHeight), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(focus.label, fontSize = 12.sp, color = Color.White, modifier = Modifier.width(76.dp), maxLines = 1)
        NumberField("", value, focus.decimals, Modifier.width(84.dp)) { editor.setEffect(focus, it) }
        ScrubBar(Modifier.weight(1f).fillMaxHeight()) { dx ->
            editor.adjustEffect(focus, dx * (focus.max - focus.min) / 360f)
        }
    }
}

/** Kotak efek persegi dengan nama di bawah. Ketuk: nyalakan; ketuk lagi saat terpilih: matikan. */
@Composable
private fun EffectTile(editor: EditorViewModel, kind: EffectKind, active: Map<String, Float>, position: () -> Long) {
    val on = kind.key in active
    val focused = editor.effectFocus == kind && on
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.width(TileSize).clickable {
            if (on && !focused) editor.effectFocus = kind else editor.toggleEffect(kind)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(TileSize).clip(RoundedCornerShape(MenuCorner)).background(TileColor)
                .border(if (on) 2.dp else 0.dp, if (focused) accent else if (on) accent.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(MenuCorner)),
        ) { EffectSwatch(kind, Modifier.fillMaxSize().padding(8.dp)) }
        Text(
            kind.label, Modifier.padding(top = 3.dp), fontSize = 11.sp, maxLines = 1,
            color = if (on) accent else Color.White, textAlign = TextAlign.Center,
        )
    }
}

/** Gambar kecil contoh efek: pelangi dengan efek warna diterapkan, atau simbol blur dan fade. */
@Composable
private fun EffectSwatch(kind: EffectKind, modifier: Modifier) {
    val rainbow = listOf(Color(0xFFE5484D), Color(0xFFF5A524), Color(0xFF3FB950), Color(0xFF3B82F6), Color(0xFF8B5CF6))
    Canvas(modifier.clip(RoundedCornerShape(8.dp))) {
        when (kind) {
            EffectKind.BLUR -> {
                // simbol blur: tiga lingkaran bertepi lembut
                val r = size.minDimension / 3f
                listOf(0.3f, 0.5f, 0.7f).forEachIndexed { i, fx ->
                    drawCircle(
                        Brush.radialGradient(listOf(rainbow[i * 2 % 5], Color.Transparent), Offset(size.width * fx, size.height / 2f), r),
                        r, Offset(size.width * fx, size.height / 2f),
                    )
                }
            }
            EffectKind.FADE_IN, EffectKind.FADE_OUT -> {
                val colors = if (kind == EffectKind.FADE_IN) listOf(Color.Transparent, Color(0xFF3B82F6)) else listOf(Color(0xFF3B82F6), Color.Transparent)
                drawRect(Brush.horizontalGradient(colors))
            }
            else -> {
                val matrix = mapOf(kind.key to kind.start).colorMatrix()
                val paint = Paint().apply { if (matrix != null) colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix)) }
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, Size(size.width, size.height)), paint)
                    drawRect(Brush.horizontalGradient(rainbow))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000))))
                    canvas.restore()
                }
            }
        }
    }
}
