package id.iasryu.editor.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.overlayLanes
import id.iasryu.editor.domain.pictureHidden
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
    onAdd: (Int?, Int?) -> Unit,
    onPickAudio: (Long, Long?) -> Unit,
    onAddImage: () -> Unit,
    onAddVideo: () -> Unit,
    /** Tambahan tinggi dari pembatas yang digeser pengguna. */
    extra: Dp,
    zoom: Float,
    onZoom: (Float) -> Unit,
) {
    CompositionLocalProvider(LocalSecond provides BASE_SECOND * zoom) {
        Tracks(editor, position, onAdd, onPickAudio, onAddImage, onAddVideo, extra, onZoom)
    }
}

/** Zoom baru setelah dicubit. */
internal fun zoomed(zoom: Float, factor: Float) = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tracks(
    editor: EditorViewModel,
    position: () -> Long,
    onAdd: (Int?, Int?) -> Unit,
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
    // klip yang sedang ditarik; diterapkan saat jari dilepas agar pemutar tidak dimuat terus-menerus
    var draft by remember { mutableStateOf<Draft?>(null) }
    // banyaknya baris tidak dibatasi; area digulir tegak bila tidak muat
    val unifiedRows = project.overlayLanes().size
    // baris klip dibuat setinggi baris objek agar terlihat satu jenis
    val clipHeight = LANE
    // baris objek, baris klip, dan baris latar
    val natural = 24.dp + LANE * (minOf(unifiedRows.coerceAtLeast(1), 6) + 2) + AREA_GAP * 2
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
                    Area(total, Color.Transparent) {
                        if (unifiedSpans(project).isEmpty()) {
                            EmptyTrack(total, R.drawable.ic_plus, "Ketuk + untuk menambahkan item") { onAddImage() }
                        } else {
                            UnifiedTracks(editor, position, total, onPickAudio)
                        }
                    }
                    Box {
                        Box(Modifier.matchParentSize().background(VideoColor.copy(alpha = 0.16f)))
                // saat pegangan kiri ditarik, sisi kanan klip dibuat tetap di tempat
                val shift = draft?.takeIf { it.fromLeft }?.let {
                    widthOf(project.clips[it.index].lengthMs) - widthOf(it.clip.lengthMs)
                } ?: 0.dp
                Row(Modifier.offset(x = shift), verticalAlignment = Alignment.CenterVertically) {
                    project.clips.forEachIndexed { index, clip ->
                        val chosen = editor.selection == Selection.CLIP && index == project.selectedIndex
                        val shown = draft?.takeIf { it.index == index }?.clip ?: clip
                        val width = widthOf(shown.lengthMs)
                        val release = {
                            draft?.let { editor.trimByHandle(it.index, it.clip, it.fromLeft) }
                            draft = null
                        }
                        // yang ditempelkan ke detik adalah akhir klip setelah tarikan diterapkan
                        val clipEnd = project.offsetOf(index) + clip.lengthMs
                        Box(
                            Modifier
                                .width(width)
                                .height(clipHeight)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VideoColor)
                                .combinedClickable(
                                    onClick = { editor.selectClip(index, position()) },
                                    onLongClick = { editor.holdClip(index) },
                                ),
                        ) {
                            Thumbnails(clip, clipHeight)
                            if (project.pictureHidden(index)) Box(Modifier.fillMaxSize().background(Color(0xAA000000))) {
                                Icon(
                                    painterResource(R.drawable.ic_eye_off), "Tersembunyi",
                                    Modifier.align(Alignment.Center).size(18.dp), tint = Color.White,
                                )
                            }
                            if (clip.locked) LockBadge(Modifier.align(Alignment.TopCenter))
                            if (chosen && editor.quickMenu) QuickMenu(editor, position) { onAdd(null, index) }
                            Box(Modifier.fillMaxSize().border(2.dp, if (chosen) SelectedColor else Color.Transparent))
                            Text(
                                "%.1f".format(shown.lengthMs / 1000f),
                                Modifier.align(if (chosen) Alignment.BottomCenter else Alignment.BottomStart)
                                    .background(Color(0x99000000)).padding(horizontal = 4.dp),
                                fontSize = 9.sp,
                                color = Color.White,
                            )
                            if (chosen && !clip.locked) {
                                val handle = min(18.dp, width / 3)
                                Handle(handle, Alignment.CenterStart, Modifier.dragTime("left$index", { 0L }, release) {
                                    editor.pause()
                                    draft = Draft(index, clip.dragStart(clipEnd - magnet.snap(clipEnd - it)), fromLeft = true)
                                })
                                Handle(handle, Alignment.CenterEnd, Modifier.dragTime("right$index", { 0L }, release) {
                                    editor.pause()
                                    draft = Draft(index, clip.dragEnd(magnet.snap(clipEnd + it) - clipEnd), fromLeft = false)
                                })
                            }
                        }
                    }
                }
                        // tombol + di awal, di tiap sambungan, dan di akhir; tidak memakan lebar timeline
                        val chosenClip = project.selectedIndex.takeIf { editor.selection == Selection.CLIP }
                        (0..project.clips.size).forEach { boundary ->
                            // disembunyikan di sisi klip terpilih agar tidak menutupi pegangannya
                            if (boundary != chosenClip && boundary - 1 != chosenClip) {
                                BoundaryButton(editor, boundary, widthOf(project.offsetOf(boundary)), clipHeight, onAdd)
                            }
                        }
                    }
                    BackgroundTrack(editor, total)
                }
                Spacer(Modifier.width(half))
            }
            Gutter(editor, unifiedRows, clipHeight)
        }
        Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
    }
}

private data class Draft(val index: Int, val clip: Clip, val fromLeft: Boolean)

@Composable
private fun Area(width: Dp, color: Color, content: @Composable () -> Unit) {
    // area tidak lagi diwarnai per jenis; warna jenis dipindah ke bar pada objek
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
    val fill = if (background.alpha > 0f) Color(background.color).copy(alpha = background.alpha) else TrackColor
    Row(
        Modifier
            .width(width).height(LANE)
            .clip(RoundedCornerShape(4.dp))
            .background(fill)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(4.dp))
            .clickable {
                editor.pause()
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
