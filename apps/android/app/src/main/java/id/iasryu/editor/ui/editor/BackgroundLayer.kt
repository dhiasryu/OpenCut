package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.iasryu.editor.domain.Background
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview

/**
 * Papan catur di bawah latar kanvas. Muncul hanya saat latar dibuat tembus pandang,
 * supaya transparansi terlihat jelas di pratinjau.
 */
@Composable
internal fun TransparencyGrid() {
    Canvas(Modifier.fillMaxSize()) {
        val square = 10.dp.toPx()
        drawRect(Color(0xFF55555E))
        var row = 0
        var y = 0f
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else square
            while (x < size.width) {
                drawRect(Color(0xFF3B3B42), Offset(x, y), Size(square, square))
                x += square * 2
            }
            y += square
            row++
        }
    }
}

/** Latar kanvas: warna (dengan transparansinya) dan gambar yang menutupi seluruh bingkai. */
@Composable
internal fun BackgroundLayer(background: Background) {
    val alpha = background.alpha.coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().background(Color(background.color).copy(alpha = alpha))) {
        if (background.hasImage) {
            val context = LocalContext.current
            var picture by remember(background.uri) { mutableStateOf(cachedPreview(background.uri)) }
            LaunchedEffect(background.uri) { picture = loadPreview(context, background.uri) }
            picture?.let {
                Image(
                    it.asImageBitmap(), null,
                    Modifier.fillMaxSize().alpha(alpha),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
