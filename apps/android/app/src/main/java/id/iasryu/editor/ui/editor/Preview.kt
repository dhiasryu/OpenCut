package id.iasryu.editor.ui.editor

import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import android.view.LayoutInflater
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview
import id.iasryu.editor.R
import id.iasryu.editor.domain.frameLook
import id.iasryu.editor.domain.pictureHidden
import id.iasryu.editor.domain.visibleImages
import id.iasryu.editor.domain.visibleTexts
import id.iasryu.editor.domain.visibleVideos

@OptIn(UnstableApi::class)
@Composable
internal fun Preview(editor: EditorViewModel, position: () -> Long, playing: Boolean, modifier: Modifier) {
    val project = editor.project
    val player = editor.player
    val textSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val imageSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val videoSizes = remember { mutableStateMapOf<Long, IntSize>() }
    val dragging = remember { mutableStateOf(false) }
    // dibaca di tahap gambar saja, tanpa menyusun ulang seluruh layar
    val index by remember(project) { derivedStateOf { project.locate(position()).first } }
    // setelah klip terakhir, bingkai latar kanvas yang tampil
    val clip = project.clipAt(index) ?: return
    val previewContext = LocalContext.current
    LaunchedEffect(project.clips) {
        project.clips.filter { it.isImage }.forEach { loadPreview(previewContext, it.uri) }
    }
    fun look() = frameLook(
        clip.intro, clip.outro, position() - project.offsetOf(index), clip.lengthMs,
    )
    val (w, h) = project.ratio.width to project.ratio.height
    Box(modifier.padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.aspectRatio(w.toFloat() / h).background(Color.Black).clipToBounds()
                .layerGestures(editor, position, textSizes, imageSizes, videoSizes, dragging),
            contentAlignment = Alignment.Center,
        ) {
            // papan catur di bawah latar agar transparansi terlihat di pratinjau
            if (project.background.alpha < 0.999f) TransparencyGrid()
            // latar kanvas: warna beserta transparansinya, lalu gambarnya
            BackgroundLayer(project.background)
            AndroidView(
                // TextureView agar efek bisa menggeser dan memperbesar gambar
                factory = {
                    (LayoutInflater.from(it).inflate(R.layout.preview_player, null) as PlayerView)
                        .apply {
                            this.player = player
                            // latar kanvas harus terlihat di bagian kosong sekitar video
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        }
                },
                update = {
                    it.resizeMode = if (clip.crop) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    // bingkai latar tidak punya gambar video; pemutar disembunyikan agar
                    // latar kanvas dan objek di atasnya terlihat utuh
                    alpha = if (clip.isCanvas) 0f else 1f
                    val look = look()
                    scaleX = look.scale
                    scaleY = look.scale
                    translationX = look.offsetX * size.width
                },
            )
            if (clip.isImage && !clip.isCanvas) {
                val context = LocalContext.current
                var picture by remember(clip.uri) { mutableStateOf(cachedPreview(clip.uri)) }
                LaunchedEffect(clip.uri) { picture = loadPreview(context, clip.uri) }
                picture?.let {
                    Image(
                        it.asImageBitmap(), null,
                        Modifier.fillMaxSize().graphicsLayer {
                            val now = look()
                            scaleX = now.scale
                            scaleY = now.scale
                            translationX = now.offsetX * size.width
                        },
                        // tanpa latar hitam, agar latar kanvas terlihat di sekitar foto
                        contentScale = if (clip.crop) ContentScale.Crop else ContentScale.Fit,
                    )
                }
            }
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = 1f - look().brightness) })
            if (project.pictureHidden(index)) Box(Modifier.fillMaxSize().background(Color.Black))
            ImageLayer(
                project.visibleImages(), position,
                selected = editor.selectedImage.takeIf { editor.selection == Selection.IMAGE },
                sizes = imageSizes,
            )
            VideoLayer(
                editor,
                project.visibleVideos(), position,
                playing = playing,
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
