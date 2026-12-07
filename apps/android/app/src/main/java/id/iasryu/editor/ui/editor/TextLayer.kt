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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
            val fontFamily = when (item.font) {
                TextFont.SANS -> FontFamily.SansSerif
                TextFont.SERIF -> FontFamily.Serif
                TextFont.MONO -> FontFamily.Monospace
                TextFont.CURSIVE -> FontFamily.Cursive
            }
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
                        Text(
                            item.content,
                            Modifier.border(1.dp, if (item.id == selected) SelectedColor else Color.Transparent),
                            color = Color(item.color),
                            fontSize = size,
                            fontFamily = fontFamily,
                            fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (item.underline) TextDecoration.Underline else TextDecoration.None,
                            textAlign = TextAlign.Start,
                            softWrap = false,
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
