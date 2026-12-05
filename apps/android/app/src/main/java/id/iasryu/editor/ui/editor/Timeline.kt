package id.iasryu.editor.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.snapToSecond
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
private val TrackColor = Color(0xFF2A2A31)

@Composable
internal fun widthOf(ms: Long): Dp = LocalSecond.current * (ms / 1000f)

/** Timeline bergeser dengan garis putar tetap di tengah. */
@Composable
internal fun Timeline(
    editor: EditorViewModel,
    position: () -> Long,
    onAdd: () -> Unit,
    onPickAudio: (Long, Long?) -> Unit,
    /** Tambahan tinggi dari pembatas yang digeser pengguna. */
    extra: Dp,
    zoom: Float,
    onZoom: (Float) -> Unit,
) {
    CompositionLocalProvider(LocalSecond provides BASE_SECOND * zoom) {
        Tracks(editor, position, onAdd, onPickAudio, extra, onZoom)
    }
}

/** Zoom baru setelah dicubit. */
internal fun zoomed(zoom: Float, factor: Float) = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)

private const val SNAP_MAX_MS = 150L

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tracks(
    editor: EditorViewModel,
    position: () -> Long,
    onAdd: () -> Unit,
    onPickAudio: (Long, Long?) -> Unit,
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
    // ruang tambahan dipakai untuk menampilkan lebih banyak baris dan memperbesar klip
    val cap = 2 + ((extra - 40.dp).coerceAtLeast(0.dp) / LANE).toInt()
    val natural = 78.dp + LANE * (visibleRows(project.audios, 2) + visibleRows(project.texts, 2))
    val clipHeight = 54.dp + extra.coerceIn((-18).dp, 40.dp)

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
    val haptic = LocalHapticFeedback.current
    val snapPx = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(scroll, pxPerMs) {
        val threshold = minOf((snapPx / pxPerMs).toLong(), SNAP_MAX_MS)
        var held = -1L
        snapshotFlow { scroll.value }.collect {
            if (byUser && !zooming) {
                val raw = (it / pxPerMs).toLong()
                // magnet: posisi tertarik ke detik bulat; timeline ikut merapat saat jari dilepas
                val target = snapToSecond(raw, threshold).coerceAtMost(editor.project.totalMs)
                val snapped = target % 1000L == 0L
                if (snapped && target != held) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                held = if (snapped) target else -1L
                editor.seek(target)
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
    BoxWithConstraints(
        Modifier.fillMaxWidth().height((natural + extra).coerceAtLeast(96.dp)).then(pinch).tapToClear(editor)
    ) {
        val half = maxWidth / 2
        Row(Modifier.verticalScroll(rememberScrollState()).horizontalScroll(scroll)) {
            Spacer(Modifier.width(half))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val total = widthOf(project.totalMs)
                if (project.audios.isEmpty()) {
                    Track(total, R.drawable.ic_music, "Ketuk untuk menambahkan audio", TrackColor) {
                        onPickAudio(position(), null)
                    }
                } else {
                    AudioTracks(editor, position, total, cap)
                }
                if (project.texts.isEmpty()) {
                    Track(total, R.drawable.ic_text, "Ketuk untuk menambahkan teks", TrackColor) {
                        editor.addText(position())
                    }
                } else {
                    TextTracks(editor, position, total, cap)
                }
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
                        Box(
                            Modifier
                                .width(width)
                                .height(clipHeight)
                                .background(TrackColor)
                                .combinedClickable(
                                    onClick = { editor.selectClip(index, position()) },
                                    onLongClick = { editor.holdClip(index) },
                                ),
                        ) {
                            Thumbnails(clip)
                            if (chosen && editor.quickMenu) QuickMenu(editor, position)
                            Box(Modifier.fillMaxSize().border(2.dp, if (chosen) SelectedColor else Color.Transparent))
                            Text(
                                "%.1f".format(shown.lengthMs / 1000f),
                                Modifier.align(if (chosen) Alignment.BottomCenter else Alignment.BottomStart)
                                    .background(Color(0x99000000)).padding(horizontal = 4.dp),
                                fontSize = 9.sp,
                                color = Color.White,
                            )
                            if (chosen) {
                                val handle = min(18.dp, width / 3)
                                Handle(handle, Alignment.CenterStart, Modifier.dragTime("left$index", { 0L }, release) {
                                    editor.pause()
                                    draft = Draft(index, clip.dragStart(it), fromLeft = true)
                                })
                                Handle(handle, Alignment.CenterEnd, Modifier.dragTime("right$index", { 0L }, release) {
                                    editor.pause()
                                    draft = Draft(index, clip.dragEnd(it), fromLeft = false)
                                })
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onAdd,
                        shape = RoundedCornerShape(6.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White),
                    ) { Icon(painterResource(R.drawable.ic_plus), "Tambah klip", tint = Color.Black) }
                }
            }
            Spacer(Modifier.width((half - 48.dp).coerceAtLeast(0.dp)))
        }
        Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
    }
}

private data class Draft(val index: Int, val clip: Clip, val fromLeft: Boolean)

@Composable
private fun Track(width: Dp, icon: Int, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.width(width).height(32.dp).clip(RoundedCornerShape(4.dp)).background(color)
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(14.dp), tint = Color.LightGray)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, color = Color.LightGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Thumbnails(clip: Clip) {
    val context = LocalContext.current
    val key = Triple(clip.uri, clip.startMs, clip.endMs)
    var frames by remember(key) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(key) { frames = loadThumbnails(context, clip) }
    Row(Modifier.fillMaxSize()) {
        frames.forEach {
            Image(
                it.asImageBitmap(), null,
                Modifier.weight(1f).fillMaxHeight(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
