package id.iasryu.editor.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import id.iasryu.editor.domain.TextItem
import kotlin.math.roundToInt

/** Teks pada pratinjau. Tata letaknya mengikuti hasil ekspor: berpusat di (x, y), tanpa lipat baris. */
@Composable
internal fun TextLayer(texts: List<TextItem>, position: () -> Long, shortSide: Dp) {
    val latest by rememberUpdatedState(texts)
    val visible by remember { derivedStateOf { latest.filter { it.visibleAt(position()) } } }
    visible.forEach { item ->
        key(item.id) {
            val size = with(LocalDensity.current) { (shortSide / 18 * item.size).toSp() }
            Box(Modifier.fillMaxSize()) {
                Text(
                    item.content,
                    Modifier.layout { measurable, constraints ->
                        val text = measurable.measure(Constraints())
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            text.place(
                                (constraints.maxWidth * item.x - text.width / 2f).roundToInt(),
                                (constraints.maxHeight * item.y - text.height / 2f).roundToInt(),
                            )
                        }
                    },
                    color = Color(item.color),
                    fontSize = size,
                    lineHeight = size * 1.17f,
                    textAlign = TextAlign.Start,
                    softWrap = false,
                )
            }
        }
    }
}
