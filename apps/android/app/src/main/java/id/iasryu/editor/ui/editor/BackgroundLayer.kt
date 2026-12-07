package id.iasryu.editor.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import id.iasryu.editor.domain.Background
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview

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
