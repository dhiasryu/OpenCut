package id.iasryu.editor.ui.editor

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import id.iasryu.editor.R
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.TextItem
import kotlin.math.roundToInt

/** Teks pada pratinjau. Tata letaknya mengikuti hasil ekspor: berpusat di (x, y), tanpa lipat baris. */
@Composable
internal fun TextLayer(
    texts: List<TextItem>,
    position: () -> Long,
    shortSide: Dp,
    selected: Long?,
    /** Diisi ukuran tiap teks agar bisa disentuh. */
    sizes: MutableMap<Long, IntSize>,
) {
    val latest by rememberUpdatedState(texts)
    val visible by remember { derivedStateOf { latest.filter { it.visibleAt(position()) } } }
    visible.forEach { item ->
        key(item.id) {
            val size = with(LocalDensity.current) { (shortSide / 18 * item.size).toSp() }
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.layout { measurable, constraints ->
                        val child = measurable.measure(Constraints())
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            child.place(
                                (constraints.maxWidth * item.x - child.width / 2f).roundToInt(),
                                (constraints.maxHeight * item.y - child.height / 2f).roundToInt(),
                            )
                        }
                    },
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { rotationZ = item.rotation }
                            .onSizeChanged { sizes[item.id] = it },
                        contentAlignment = Alignment.Center,
                    ) {
                        StyledText(
                            item,
                            size,
                            Modifier.border(1.dp, if (item.id == selected) SelectedColor else Color.Transparent),
                        )
                        if (item.id == selected) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(6.dp, (-6).dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(SelectedColor)
                                    .border(1.dp, Color.Black, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_rotate),
                                    contentDescription = "Putar",
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Huruf, gaya, warna, garis tepi, dan bayangan teks. Dipakai pratinjau dan mengikuti ekspor. */
@Composable
private fun StyledText(item: TextItem, size: TextUnit, modifier: Modifier) {
    val density = LocalDensity.current
    val textPx = with(density) { size.toPx() }
    val family = when (item.font) {
        TextFont.SANS -> FontFamily.SansSerif
        TextFont.SERIF -> FontFamily.Serif
        TextFont.MONO -> FontFamily.Monospace
    }
    val style = TextStyle(
        color = Color(item.color),
        fontSize = size,
        fontFamily = family,
        fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (item.underline) TextDecoration.Underline else null,
        textAlign = TextAlign.Start,
        shadow = if (item.shadow > 0f) {
            Shadow(
                color = Color(item.shadowColor),
                offset = Offset(0f, textPx * 0.08f),
                blurRadius = textPx * item.shadow,
            )
        } else {
            null
        },
    )
    val outlinePx = textPx * item.outline
    Box(contentAlignment = Alignment.Center) {
        if (outlinePx > 0f) {
            // garis tepi digambar sebagai salinan teks di sekeliling huruf, di bawah isi teks
            OutlineOffsets.forEach { (dx, dy) ->
                Text(
                    item.content,
                    Modifier.offset(
                        x = with(density) { (outlinePx * dx).toDp() },
                        y = with(density) { (outlinePx * dy).toDp() },
                    ),
                    color = Color(item.outlineColor),
                    fontSize = size,
                    fontFamily = family,
                    fontWeight = style.fontWeight ?: FontWeight.Normal,
                    fontStyle = style.fontStyle,
                    textDecoration = style.textDecoration,
                    softWrap = false,
                )
            }
        }
        Text(item.content, modifier, style = style, softWrap = false)
    }
}

/** Arah salinan garis tepi: delapan penjuru dengan jarak sedikit lebih rapat di sudut. */
private val OutlineOffsets = listOf(
    -1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f,
    -0.7f to -0.7f, 0.7f to -0.7f, -0.7f to 0.7f, 0.7f to 0.7f,
)
