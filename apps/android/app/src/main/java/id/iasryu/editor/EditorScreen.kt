package id.iasryu.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val tools = listOf("✂" to "Potong", "▣" to "Ukuran", "⛶" to "Mengisi", "T" to "Teks", "♪" to "Suara")

@Composable
fun EditorScreen(
    project: Project,
    player: Player,
    onClose: () -> Unit,
    onAdd: () -> Unit,
    onExport: () -> Unit,
) {
    var tool by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(player) {
        while (true) {
            position = project.offsetOf(player.currentMediaItemIndex) + player.currentPosition
            playing = player.isPlaying
            delay(50)
        }
    }

    LaunchedEffect(project.mute) { player.volume = if (project.mute) 0f else 1f }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("‹", fontSize = 28.sp, color = Color.White) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TextButton(onClick = { tool = "Ukuran" }) { Text("${project.ratio} ▾", color = Color.White) }
            }
            Button(onClick = onExport, enabled = project.clips.isNotEmpty()) { Text("Ekspor") }
        }

        Preview(project, player, Modifier.weight(1f).fillMaxWidth())

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${time(position)} / ${time(project.totalMs)}", Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = { player.seekToTimeline(project, 0L) }) { Text("⏮", color = Color.White) }
            TextButton(onClick = {
                if (playing) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekToTimeline(project, 0L)
                    player.play()
                }
            }) { Text(if (playing) "⏸" else "▶", fontSize = 22.sp, color = Color.White) }
            TextButton(onClick = { player.seekToTimeline(project, project.totalMs - 100) }) {
                Text("⏭", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
        }

        Timeline(project, player, position)

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        ) {
            val index = project.selected.coerceIn(0, project.clips.lastIndex)

            fun apply(clips: List<Clip>, select: Int) {
                project.clips = clips
                project.selected = select
                player.load(project, project.offsetOf(select))
            }
            fun swap(other: Int) {
                val list = project.clips.toMutableList()
                list[index] = list[other].also { list[other] = list[index] }
                apply(list, other)
            }

            val (at, inside) = project.locate(position)
            val clip = project.clips[at]
            TextButton(
                enabled = inside >= MIN_CLIP_MS && clip.lengthMs - inside >= MIN_CLIP_MS,
                onClick = {
                    val cut = clip.startMs + inside
                    val list = project.clips.toMutableList()
                    list[at] = clip.copy(endMs = cut)
                    list.add(at + 1, clip.copy(startMs = cut))
                    apply(list, at + 1)
                },
            ) { Text("Split") }
            TextButton(onClick = onAdd) { Text("+ Klip") }
            TextButton(
                enabled = project.clips.size > 1,
                onClick = {
                    apply(
                        project.clips.filterIndexed { i, _ -> i != index },
                        index.coerceAtMost(project.clips.size - 2),
                    )
                },
            ) { Text("Hapus") }
            TextButton(enabled = index > 0, onClick = { swap(index - 1) }) { Text("◀ Geser") }
            TextButton(enabled = index < project.clips.lastIndex, onClick = { swap(index + 1) }) {
                Text("Geser ▶")
            }
        }

        tool?.let { current ->
            ToolPanel(current, project, player) { tool = null }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp)) {
            tools.forEach { (icon, name) ->
                Column(
                    Modifier.width(72.dp).clickable { tool = if (tool == name) null else name }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val color = if (tool == name) MaterialTheme.colorScheme.primary else Color.White
                    Text(icon, fontSize = 22.sp, color = color)
                    Text(name, fontSize = 11.sp, color = color)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Preview(project: Project, player: Player, modifier: Modifier) {
    val (w, h) = ratios.getValue(project.ratio)
    Box(modifier.padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.aspectRatio(w.toFloat() / h).background(Color.Black).clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        useController = false
                        this.player = player
                    }
                },
                update = {
                    it.resizeMode = if (project.crop) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            if (project.text.isNotBlank()) {
                val size = with(LocalDensity.current) { (minOf(maxWidth, maxHeight) / 18).toSp() }
                Text(project.text, fontSize = size, color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Timeline(project: Project, player: Player, position: Long) {
    val total = project.totalMs.coerceAtLeast(1L)
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp),
    ) {
        Row(Modifier.fillMaxSize()) {
            project.clips.forEachIndexed { index, clip ->
                val border = if (index == project.selected) Color(0xFFFFC928) else Color(0xFF55555E)
                Box(
                    Modifier
                        .weight(clip.lengthMs.toFloat())
                        .fillMaxHeight()
                        .background(Color(0xFF26262C))
                        .border(2.dp, border)
                        .pointerInput(project.clips, index) {
                            detectTapGestures {
                                project.selected = index
                                val inside = (it.x / size.width * clip.lengthMs).toLong()
                                player.seekToTimeline(project, project.offsetOf(index) + inside)
                            }
                        },
                ) { Thumbnails(clip) }
            }
        }
        val progress = (position.toFloat() / total).coerceIn(0f, 1f)
        Box(Modifier.offset(x = maxWidth * progress).width(2.dp).fillMaxHeight().background(Color.White))
    }
}

@Composable
private fun Thumbnails(clip: Clip) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var frames by remember(clip) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(clip) { frames = withContext(Dispatchers.IO) { thumbnails(context, clip) } }
    Row(Modifier.fillMaxSize().padding(2.dp)) {
        frames.forEach {
            Image(
                it.asImageBitmap(), null,
                Modifier.weight(1f).fillMaxHeight(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolPanel(tool: String, project: Project, player: Player, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tool, Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("✓") }
        }
        when (tool) {
            "Potong" -> {
                val index = project.selected.coerceIn(0, project.clips.lastIndex)
                val clip = project.clips[index]
                // nilai sementara, diterapkan saat jari dilepas
                var range by remember(clip) {
                    mutableStateOf(clip.startMs.toFloat()..clip.endMs.toFloat())
                }
                Text(
                    "Klip ${index + 1}: ${time(range.start.toLong())} sampai ${time(range.endInclusive.toLong())}",
                    fontSize = 12.sp,
                )
                RangeSlider(
                    value = range,
                    valueRange = 0f..clip.sourceMs.toFloat(),
                    onValueChange = { if (it.endInclusive - it.start >= MIN_CLIP_MS) range = it },
                    onValueChangeFinished = {
                        val list = project.clips.toMutableList()
                        list[index] = clip.copy(
                            startMs = range.start.toLong(),
                            endMs = range.endInclusive.toLong().coerceAtMost(clip.sourceMs),
                        )
                        project.clips = list
                        player.load(project, project.offsetOf(index))
                    },
                )
            }
            "Ukuran" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ratios.keys.forEach {
                    FilterChip(selected = project.ratio == it, onClick = { project.ratio = it }, label = { Text(it) })
                }
            }
            "Mengisi" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!project.crop, { project.crop = false }, label = { Text("Muat utuh") })
                FilterChip(project.crop, { project.crop = true }, label = { Text("Penuhi bingkai") })
            }
            "Teks" -> OutlinedTextField(
                project.text, { project.text = it },
                label = { Text("Teks di tengah video") },
                modifier = Modifier.fillMaxWidth(),
            )
            "Suara" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!project.mute, { project.mute = false }, label = { Text("Suara asli") })
                FilterChip(project.mute, { project.mute = true }, label = { Text("Bisukan") })
            }
        }
    }
}

fun time(ms: Long): String = "%02d:%04.1f".format(ms / 60000, (ms % 60000) / 1000f)

private fun thumbnails(context: Context, clip: Clip): List<Bitmap> {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, clip.uri)
        (0 until 4).mapNotNull {
            retriever.getScaledFrameAtTime(
                (clip.startMs + clip.lengthMs * it / 4) * 1000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                160, 160,
            )
        }
    } catch (e: RuntimeException) {
        emptyList()
    } finally {
        retriever.release()
    }
}
