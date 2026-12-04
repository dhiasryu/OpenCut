package id.iasryu.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
fun EditorScreen(project: Project, player: Player, onClose: () -> Unit, onExport: () -> Unit) {
    var tool by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            playing = player.isPlaying
            if (playing && project.duration > 0 && position >= project.endMs) player.pause()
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
            Button(onClick = onExport, enabled = project.duration > 0) { Text("Ekspor") }
        }

        Preview(project, player, Modifier.weight(1f).fillMaxWidth())

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${time(position)} / ${time(project.duration)}", Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = { player.seekTo(project.startMs) }) { Text("⏮", color = Color.White) }
            TextButton(onClick = {
                if (playing) player.pause() else {
                    if (player.currentPosition < project.startMs || player.currentPosition >= project.endMs - 50) {
                        player.seekTo(project.startMs)
                    }
                    player.play()
                }
            }) { Text(if (playing) "⏸" else "▶", fontSize = 22.sp, color = Color.White) }
            TextButton(onClick = { player.seekTo((project.endMs - 100).coerceAtLeast(0L)) }) {
                Text("⏭", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
        }

        Timeline(project, player, position)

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
    val context = androidx.compose.ui.platform.LocalContext.current
    var frames by remember(project.source) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(project.source, project.duration) {
        val source = project.source
        if (source != null && project.duration > 0) {
            frames = withContext(Dispatchers.IO) { thumbnails(context, source, project.duration) }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(56.dp)
            .background(Color(0xFF26262C))
            .pointerInput(project.duration) {
                detectTapGestures { player.seekTo((it.x / size.width * project.duration).toLong()) }
            },
    ) {
        Row(Modifier.fillMaxSize()) {
            frames.forEach {
                Image(
                    it.asImageBitmap(), null,
                    Modifier.weight(1f).fillMaxHeight(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        val dim = Color(0xB0000000)
        Box(Modifier.width(maxWidth * project.trim.start).fillMaxHeight().background(dim))
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(maxWidth * (1f - project.trim.endInclusive))
                .fillMaxHeight()
                .background(dim)
        )
        val progress = if (project.duration > 0) (position.toFloat() / project.duration).coerceIn(0f, 1f) else 0f
        Box(Modifier.offset(x = maxWidth * progress).width(2.dp).fillMaxHeight().background(Color.White))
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
                Text("${time(project.startMs)} sampai ${time(project.endMs)}", fontSize = 12.sp)
                RangeSlider(
                    value = project.trim,
                    onValueChange = {
                        // jaga panjang potongan minimal 0,5 detik
                        if ((it.endInclusive - it.start) * project.duration >= 500) {
                            val startMoved = it.start != project.trim.start
                            project.trim = it
                            player.seekTo(if (startMoved) project.startMs else project.endMs)
                        }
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

private fun thumbnails(context: Context, uri: Uri, duration: Long): List<Bitmap> {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        (0 until 8).mapNotNull {
            retriever.getScaledFrameAtTime(
                duration * 1000 * it / 8,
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
