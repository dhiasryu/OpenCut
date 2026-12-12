package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape as CircleMask
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import id.iasryu.editor.R
import id.iasryu.editor.domain.at
import id.iasryu.editor.domain.colorMatrix
import id.iasryu.editor.domain.fadeFactor
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.PHOTO_ROUND_PERCENT
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview
import kotlin.math.roundToInt

/** Bentuk masker pratinjau; `PHOTO_ROUND_PERCENT` sama dengan jari-jari yang dipakai ekspor. */
private fun PhotoShape.shape(): Shape = when (this) {
    PhotoShape.RECT -> RectangleShape
    PhotoShape.ROUNDED -> RoundedCornerShape(percent = PHOTO_ROUND_PERCENT)
    PhotoShape.CIRCLE -> CircleMask
}

/**
 * Foto pada pratinjau. Tata letaknya mengikuti hasil ekspor: titik tengah di (x, y),
 * lebar scale kali lebar bingkai, tinggi mengikuti bentuk asli foto.
 */
@Composable
internal fun ImageLayer(
    images: List<ImageItem>,
    position: () -> Long,
    selected: Long?,
    /** Diisi ukuran tiap foto agar bisa disentuh. */
    sizes: MutableMap<Long, IntSize>,
) {
    val latest by rememberUpdatedState(images)
    val visible by remember { derivedStateOf { latest.filter { it.visibleAt(position()) }.map { it.at(position() - it.startMs) } } }
    visible.forEach { item ->
        key(item.id) {
            val context = LocalContext.current
            var picture by remember(item.uri) { mutableStateOf(cachedPreview(item.uri)) }
            LaunchedEffect(item.uri) { picture = loadPreview(context, item.uri) }
            val ratio = picture?.takeIf { it.height > 0 }?.let { it.width.toFloat() / it.height } ?: 1f
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val wide = constraints.maxWidth.coerceAtLeast(1)
                        val w = (wide * item.scale).roundToInt().coerceAtLeast(1)
                        val h = (w / ratio * item.stretch).roundToInt().coerceAtLeast(1)
                        val child = measurable.measure(Constraints.fixed(w, h))
                        sizes[item.id] = IntSize(w, h)
                        layout(wide, constraints.maxHeight) {
                            child.place(
                                (wide * item.x - w / 2f).roundToInt(),
                                (constraints.maxHeight * item.y - h / 2f).roundToInt(),
                            )
                        }
                    }
                    .alpha((item.alpha * fadeFactor(item.fx, position() - item.startMs, item.endMs - item.startMs)).coerceIn(0f, 1f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = item.rotation }.skewed(item.skewX, item.skewY)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(item.shape.shape())
                            .border(
                                1.dp,
                                if (item.id == selected) SelectedColor else Color.Transparent,
                                item.shape.shape(),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        picture?.let {
                            Image(
                                it.asImageBitmap(), null, Modifier.fillMaxSize().fxBlur(item.fx), contentScale = ContentScale.Fit,
                                colorFilter = item.fx.colorMatrix()?.let { m -> androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(m)) },
                            )
                        }
                    }
                    if (item.id == selected) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .offset(6.dp, (-6).dp)
                                .size(26.dp)
                                .clip(CircleMask)
                                .background(SelectedColor)
                                .border(1.dp, Color.Black, CircleMask),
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
