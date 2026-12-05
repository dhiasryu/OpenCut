package id.iasryu.editor.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.*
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
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.textLanes
import id.iasryu.editor.media.loadThumbnails
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

internal val SECOND = 56.dp
internal val SelectedColor = Color(0xFFFFC928)
private val TrackColor = Color(0xFF2A2A31)

internal fun widthOf(ms: Long): Dp = SECOND * (ms / 1000f)

/** Timeline bergeser dengan garis putar tetap di tengah. */
@Composable
internal fun Timeline(
    editor: EditorViewModel,
    position: () -> Long,
    onAdd: () -> Unit,
    onPickMusic: () -> Unit,
) {
    val project = editor.project
    val scroll = rememberScrollState()
    val pxPerMs = with(LocalDensity.current) { SECOND.toPx() } / 1000f
    val dragged by scroll.interactionSource.collectIsDraggedAsState()
    var byUser by remember { mutableStateOf(false) }
    val lanes = (textLanes(project.texts).values.maxOrNull() ?: 0) + 1

    LaunchedEffect(dragged, scroll.isScrollInProgress) {
        if (dragged) {
            byUser = true
            editor.pause()
        } else if (!scroll.isScrollInProgress) {
            byUser = false
        }
    }
    LaunchedEffect(scroll, pxPerMs) {
        snapshotFlow { scroll.value }.collect { if (byUser) editor.seek((it / pxPerMs).toLong()) }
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

    BoxWithConstraints(Modifier.fillMaxWidth().height(110.dp + LANE * lanes.coerceIn(1, 3)).tapToClear(editor)) {
        val half = maxWidth / 2
        Row(Modifier.horizontalScroll(scroll)) {
            Spacer(Modifier.width(half))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val total = widthOf(project.totalMs)
                val music = project.music
                Track(
                    if (music == null) total else widthOf(music.playMs(project.totalMs)),
                    R.drawable.ic_music,
                    if (music == null) "Ketuk untuk menambahkan musik" else "Musik",
                    if (music == null) TrackColor else Color(0xFF1F5C4A),
                    if (editor.selection == Selection.MUSIC) SelectedColor else Color.Transparent,
                ) { if (music == null) onPickMusic() else editor.selectMusic() }
                if (project.texts.isEmpty()) {
                    Track(total, R.drawable.ic_text, "Ketuk untuk menambahkan teks", TrackColor, Color.Transparent) {
                        editor.addText(position())
                    }
                } else {
                    TextTracks(editor, position, total)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    project.clips.forEachIndexed { index, clip ->
                        val chosen = editor.selection == Selection.CLIP && index == project.selectedIndex
                        Box(
                            Modifier
                                .width(widthOf(clip.lengthMs))
                                .height(54.dp)
                                .background(TrackColor)
                                .clickable { editor.selectClip(index, position()) },
                        ) {
                            Thumbnails(clip)
                            Box(Modifier.fillMaxSize().border(2.dp, if (chosen) SelectedColor else Color.Transparent))
                            Text(
                                "%.1f".format(clip.lengthMs / 1000f),
                                Modifier.align(Alignment.BottomStart).background(Color(0x99000000)).padding(horizontal = 4.dp),
                                fontSize = 9.sp,
                                color = Color.White,
                            )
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

@Composable
private fun Track(width: Dp, icon: Int, label: String, color: Color, border: Color, onClick: () -> Unit) {
    Row(
        Modifier.width(width).height(32.dp).clip(RoundedCornerShape(4.dp)).background(color)
            .border(2.dp, border, RoundedCornerShape(4.dp))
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
