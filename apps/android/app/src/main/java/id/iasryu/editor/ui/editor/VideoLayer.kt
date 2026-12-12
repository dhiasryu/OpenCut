package id.iasryu.editor.ui.editor

import android.view.LayoutInflater
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.Icon
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import id.iasryu.editor.R
import id.iasryu.editor.domain.at
import id.iasryu.editor.domain.colorMatrix
import id.iasryu.editor.domain.fadeFactor
import androidx.compose.ui.res.painterResource
import id.iasryu.editor.domain.VIDEO_SCALE_MAX
import id.iasryu.editor.domain.VIDEO_SCALE_MIN
import id.iasryu.editor.domain.VideoItem
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Video overlay pada pratinjau. Tata letaknya mengikuti hasil ekspor: titik tengah di (x, y),
 * lebar scale kali lebar bingkai, tinggi mengikuti bentuk asli video.
 */
@Composable
internal fun VideoLayer(
    editor: EditorViewModel,
    videos: List<VideoItem>,
    position: () -> Long,
    playing: Boolean,
    selected: Long?,
    sizes: MutableMap<Long, IntSize>,
) {
    val latest by rememberUpdatedState(videos)
    val visible by remember { derivedStateOf { latest.filter { it.visibleAt(position()) }.map { it.at(position() - it.startMs) } } }
    visible.forEach { item ->
        key(item.id) {
            val context = LocalContext.current
            val player = remember(item.id, item.uri, item.offsetMs, item.startMs, item.endMs) {
                ExoPlayer.Builder(context).build().apply {
                    volume = 0f
                    val media = MediaItem.Builder()
                        .setUri(android.net.Uri.parse(item.uri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(item.offsetMs)
                                .setEndPositionMs(item.offsetMs + (item.endMs - item.startMs))
                                .build()
                        )
                        .build()
                    setMediaItem(media)
                    prepare()
                }
            }
            DisposableEffect(player) { onDispose { player.release() } }

            var aspect by remember(item.id, item.uri) { mutableFloatStateOf(16f / 9f) }
            DisposableEffect(player) {
                val listener = object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            aspect = videoSize.width.toFloat() / videoSize.height
                        }
                    }
                }
                player.addListener(listener)
                val current: VideoSize = player.videoSize
                if (current.width > 0 && current.height > 0) {
                    aspect = current.width.toFloat() / current.height
                }
                onDispose { player.removeListener(listener) }
            }

            SideEffect { editor.videoAspect[item.id] = aspect }

            LaunchedEffect(position()) {
                val target = (position() - item.startMs + item.offsetMs).coerceIn(0L, item.sourceMs)
                if (abs(player.currentPosition - target) > 500L) player.seekTo(target)
            }
            LaunchedEffect(playing) {
                if (playing) player.play() else player.pause()
            }

            val selectedNow = item.id == selected
            val frameSize = remember { mutableStateOf(IntSize.Zero) }

            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val wide = constraints.maxWidth.coerceAtLeast(1)
                        val tall = constraints.maxHeight.coerceAtLeast(1)
                        val w = (wide * item.scale).roundToInt().coerceAtLeast(1)
                        val h = (w / aspect * item.stretch).roundToInt().coerceAtLeast(1)
                        val child = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                        sizes[item.id] = IntSize(w, h)
                        frameSize.value = IntSize(wide, tall)
                        layout(wide, tall) {
                            child.place(
                                (wide * item.x - w / 2f).roundToInt(),
                                (tall * item.y - h / 2f).roundToInt(),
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
                            .border(
                                1.dp,
                                if (selectedNow) SelectedColor else androidx.compose.ui.graphics.Color.Transparent,
                            ),
                    ) {
                        AndroidView(
                            factory = {
                                (LayoutInflater.from(it).inflate(R.layout.preview_player, null) as PlayerView).apply {
                                    this.player = player
                                    useController = false
                                    isClickable = false
                                    isFocusable = false
                                    isFocusableInTouchMode = false
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    setOnTouchListener { _, _ -> false }
                                }
                            },
                            update = { it.player = player },
                            onRelease = { it.player = null },
                            modifier = Modifier.fillMaxSize().fxBlur(item.fx).fxColor(item.fx.colorMatrix()),
                        )
                    }
                    if (selectedNow) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .offset(6.dp, (-6).dp)
                                .size(26.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(SelectedColor)
                                .border(1.dp, androidx.compose.ui.graphics.Color.Black, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_rotate),
                                contentDescription = "Putar",
                                tint = androidx.compose.ui.graphics.Color.Black,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
