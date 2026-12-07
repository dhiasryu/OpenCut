package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import id.iasryu.editor.domain.Background
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview

/** Latar kanvas: warna dan gambar yang menutupi seluruh bingkai. */
@Composable
internal fun BackgroundLayer(background: Background) {
    val color = Color(background.color)
    Box(Modifier.fillMaxSize()) {
        // latar transparan ditandai papan catur agar terlihat di pratinjau
        if (color.alpha == 0f) TransparencyGrid()
        else Box(Modifier.fillMaxSize().background(color))
        if (background.hasImage) {
            val context = LocalContext.current
            var picture by remember(background.uri) { mutableStateOf(cachedPreview(background.uri)) }
            LaunchedEffect(background.uri) { picture = loadPreview(context, background.uri) }
            picture?.let {
                Image(
                    it.asImageBitmap(), null,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
private fun TransparencyGrid() {
    Canvas(Modifier.fillMaxSize()) {
        val cell = 16.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) for (c in 0 until cols) {
            val light = (r + c) % 2 == 0
            drawRect(if (light) Color(0xFFCCCCCC) else Color(0xFF999999), Offset(c * cell, r * cell), Size(cell, cell))
        }
    }
}
