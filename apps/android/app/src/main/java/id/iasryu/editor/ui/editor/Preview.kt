package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import id.iasryu.editor.domain.visibleImages
import id.iasryu.editor.domain.visibleTexts
import id.iasryu.editor.domain.visibleVideos

/**
 * Pratinjau kanvas: latar, lalu foto, video, dan teks. Tidak ada lagi pemutar video utama,
 * sehingga latar kanvas selalu terlihat.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun Preview(editor: EditorViewModel, position: () -> Long, modifier: Modifier) {
    val project = editor.project
    val textSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val imageSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val videoSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val dragging = remember { mutableStateOf(false) }
    val (w, h) = project.ratio.width to project.ratio.height
    Box(modifier.padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.aspectRatio(w.toFloat() / h).background(Color.Black).clipToBounds()
                .layerGestures(editor, position, textSizes, imageSizes, videoSizes, dragging),
            contentAlignment = Alignment.Center,
        ) {
            // latar kanvas: warna dan gambar yang menutupi seluruh bingkai
            BackgroundLayer(project.background)
            ImageLayer(
                project.visibleImages(), position,
                selected = editor.selectedImage.takeIf { editor.selection == Selection.IMAGE },
                sizes = imageSizes,
            )
            VideoLayer(
                editor,
                project.visibleVideos(), position,
                playing = editor.playing,
                selected = editor.selectedVideo.takeIf { editor.selection == Selection.VIDEO },
                sizes = videoSizes,
            )
            TextLayer(
                project.visibleTexts(), position, minOf(maxWidth, maxHeight),
                selected = editor.selectedText.takeIf { editor.selection == Selection.TEXT },
                sizes = textSizes,
            )
            if (dragging.value && editor.showAlignGuides) {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val color = Color(0xFFFFC928)
                    val stroke = 1.dp.toPx()
                    drawLine(color, Offset(cx, 0f), Offset(cx, size.height), stroke)
                    drawLine(color, Offset(0f, cy), Offset(size.width, cy), stroke)
                    editor.alignSnapLinesX.forEach { x ->
                        val px = size.width * x
                        drawLine(color, Offset(px, 0f), Offset(px, size.height), stroke)
                    }
                    editor.alignSnapLinesY.forEach { y ->
                        val py = size.height * y
                        drawLine(color, Offset(0f, py), Offset(size.width, py), stroke)
                    }
                }
            }
        }
    }
}
