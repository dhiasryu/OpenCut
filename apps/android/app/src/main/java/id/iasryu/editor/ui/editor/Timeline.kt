package id.iasryu.editor.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.overlayLanes
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.ceil
import id.iasryu.editor.media.cachedPreview
import id.iasryu.editor.media.loadPreview
import id.iasryu.editor.media.loadThumbnails
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/** Lebar satu detik pada timeline; berubah saat diperbesar atau diperkecil. */
internal val LocalSecond = compositionLocalOf { 56.dp }
internal val BASE_SECOND = 56.dp
private const val MIN_ZOOM = 0.15f
private const val MAX_ZOOM = 4f
internal val SelectedColor = Color(0xFFFFC928)
internal val TrackColor = Color(0xFF2A2A31)
internal val AREA_GAP = 4.dp

@Composable
internal fun widthOf(ms: Long): Dp = LocalSecond.current * (ms / 1000f)

/** Timeline bergeser dengan garis putar tetap di tengah. */
@Composable
internal fun Timeline(
    editor: EditorViewModel,
    position: () -> Long,
    onPickAudio: (Long, Long?) -> Unit,
    onAddImage: () -> Unit,
    onAddVideo: () -> Unit,
    /** Tambahan tinggi dari pembatas yang digeser pengguna. */
    extra: Dp,
    zoom: Float,
    onZoom: (Float) -> Unit,
) {
    CompositionLocalProvider(LocalSecond provides BASE_SECOND * zoom) {
        Tracks(editor, position, onPickAudio, onAddImage, onAddVideo, extra, onZoom)
    }
}

/** Zoom baru setelah dicubit. */
internal fun zoomed(zoom: Float, factor: Float) = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)

@Composable
private fun Tracks(
    editor: EditorViewModel,
    position: () -> Long,
    onPickAudio: (Long, Long?) -> Unit,
    onAddImage: () -> Unit,
    onAddVideo: () -> Unit,
    extra: Dp,
    onZoom: (Float) -> Unit,
) {
    val project = editor.project
    val scroll = rememberScrollState()
    val pxPerMs = with(LocalDensity.current) { LocalSecond.current.toPx() } / 1000f
    val dragged by scroll.interactionSource.collectIsDraggedAsState()
    var byUser by remember { mutableStateOf(false) }
    // selama dicubit, gulir tidak boleh memindahkan garis putar
    var zooming by remember { mutableStateOf(false) }
    val zoomBy by rememberUpdatedState(onZoom)
    // banyaknya baris tidak dibatasi; area digulir tegak bila tidak muat
    val unifiedRows = project.overlayLanes().size
    // baris objek dan baris latar
    val natural = 24.dp + LANE * minOf(unifiedRows.coerceAtLeast(1), 6) + AREA_GAP * 2
    val vertical = remember { ScrollState(editor.trackScroll) }
    DisposableEffect(vertical) { onDispose { editor.trackScroll = vertical.value } }

    LaunchedEffect(dragged, scroll.isScrollInProgress) {
        if (zooming) {
            byUser = false
        } else if (dragged) {
            byUser = true
            editor.pause()
        } else if (!scroll.isScrollInProgress) {
            byUser = false
        }
    }
    val magnet = rememberMagnet()
    LaunchedEffect(scroll, pxPerMs) {
        snapshotFlow { scroll.value }.collect {
            // magnet: posisi tertarik ke detik bulat; timeline ikut merapat saat jari dilepas
            if (byUser && !zooming) {
                editor.seek(magnet.snap((it / pxPerMs).toLong()).coerceAtMost(editor.project.totalMs))
            }
        }
    }
    LaunchedEffect(scroll.maxValue, pxPerMs) {
        snapshotFlow { position() to byUser }.collect { (at, user) ->
            if (!user) {
                try {
                    scroll.scrollTo((at * pxPerMs).roundToInt())
                } catch (e: CancellationException) {
                    // Sentuhan pengguna membatalkan geseran otomatis. Jangan sampai
                    // ikut menghentikan pengamat, kecuali efeknya memang dibatalkan.
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }

    val pinch = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            // tahap awal agar dua jari tidak ditangkap gulir atau pegangan
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } >= 2) {
                        if (!zooming) editor.pause()
                        zooming = true
                        byUser = false
                        val factor = event.calculateZoom()
                        if (factor != 1f) zoomBy(factor)
                    }
                    if (zooming) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            } finally {
                zooming = false
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().height((natural + extra).coerceAtLeast(96.dp)).then(pinch).tapToClear(editor)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(vertical)) {
            val half = maxWidth / 2
            Row(Modifier.horizontalScroll(scroll)) {
                Spacer(Modifier.width(half))
                Column(verticalArrangement = Arrangement.spacedBy(AREA_GAP)) {
                    val total = widthOf(project.totalMs)
                    Area(total) {
                        if (unifiedSpans(project).isEmpty()) {
                            EmptyTrack(total, R.drawable.ic_plus, "Ketuk + untuk menambahkan item") { onAddImage() }
                        } else {
                            UnifiedTracks(editor, position, total, onPickAudio)
                        }
                    }
                    BackgroundTrack(editor, total)
                }
                Spacer(Modifier.width(half))
            }
            Gutter(editor, unifiedRows)
        }
        Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
    }
}

@Composable
private fun Area(width: Dp, content: @Composable () -> Unit) {
    // area tidak diwarnai per jenis; warna jenis ada pada bar objek
    Box(Modifier.width(width).background(Color.Transparent, RoundedCornerShape(4.dp))) { content() }
}

@Composable
private fun EmptyTrack(width: Dp, icon: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.width(width).height(LANE).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(14.dp), tint = Color.LightGray)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, color = Color.LightGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Bar latar di bawah area edit: berisi warna dan gambar latar.
 * Latar tidak bisa dipindah, selalu memenuhi bingkai, dan selalu di bawah semua objek.
 */
@Composable
private fun BackgroundTrack(editor: EditorViewModel, width: Dp) {
    val background = editor.project.background
    Row(
        Modifier
            .width(width).height(LANE)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(background.color))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(4.dp))
            .clickable {
                editor.pause()
                editor.clearSelection()
                editor.toggleTool(Tool.BACKGROUND)
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackgroundPreview(background)
        Spacer(Modifier.width(6.dp))
        Text(
            if (background.hasImage) "Latar: gambar" else "Latar: warna",
            Modifier.background(Color(0x66000000), RoundedCornerShape(3.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BackgroundPreview(background: Background) {
    if (!background.hasImage) return
    val context = LocalContext.current
    var picture by remember(background.uri) { mutableStateOf(cachedPreview(background.uri)) }
    LaunchedEffect(background.uri) { picture = loadPreview(context, background.uri) }
    picture?.let {
        Image(
            it.asImageBitmap(), null,
            Modifier.size(24.dp).clip(RoundedCornerShape(3.dp)),
            contentScale = ContentScale.Crop,
        )
    }
}

/** Potongan gambar berukuran tetap, sehingga tidak gepeng atau melar saat timeline diperbesar. */
@Composable
internal fun Thumbnails(clip: Clip, height: Dp) {
    val context = LocalContext.current
    val key = Triple(clip.uri, clip.startMs, clip.endMs)
    var frames by remember(key) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(key) { frames = loadThumbnails(context, clip) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        if (frames.isEmpty()) return@BoxWithConstraints
        val count = ceil(maxWidth / height).toInt().coerceIn(1, 300)
        Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
            repeat(count) { i ->
                val frame = frames[(i * frames.size / count).coerceIn(0, frames.lastIndex)]
                Image(
                    remember(frame) { frame.asImageBitmap() }, null,
                    Modifier.size(height),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
