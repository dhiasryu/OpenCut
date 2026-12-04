package id.iasryu.editor

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.transformer.Transformer

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { EditorScreen() }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        onStopped?.invoke()
    }

    var onStopped: (() -> Unit)? = null
}

private val ratios = listOf("9:16" to (9 to 16), "4:5" to (4 to 5), "1:1" to (1 to 1), "16:9" to (16 to 9))

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen() {
    val activity = androidx.activity.compose.LocalActivity.current as MainActivity
    val player = remember { ExoPlayer.Builder(activity).build() }

    var source by remember { mutableStateOf<Uri?>(null) }
    var duration by remember { mutableLongStateOf(0L) }
    var range by remember { mutableStateOf(0f..1f) }
    var ratio by remember { mutableStateOf("9:16") }
    var shortSide by remember { mutableIntStateOf(1080) }
    var fps by remember { mutableIntStateOf(30) }
    var bitrate by remember { mutableIntStateOf(10) }
    var crop by remember { mutableStateOf(false) }
    var mute by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Transformer?>(null) }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) duration = player.duration.coerceAtLeast(0L)
            }
        }
        player.addListener(listener)
        activity.onStopped = { player.pause() }
        onDispose {
            activity.onStopped = null
            job?.cancel()
            player.release()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            source = uri
            duration = 0L
            range = 0f..1f
            status = ""
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
        }
    }

    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            enabled = job == null,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
        ) { Text("Pilih video") }

        val uri = source ?: return@Column

        AndroidView(
            factory = { PlayerView(it).apply { this.player = player } },
            modifier = Modifier.fillMaxWidth().height(320.dp),
        )

        val startMs = (range.start * duration).toLong()
        val endMs = (range.endInclusive * duration).toLong()

        Text("Potong: %.1f d sampai %.1f d".format(startMs / 1000f, endMs / 1000f))
        RangeSlider(
            value = range,
            onValueChange = {
                val startMoved = it.start != range.start
                range = it
                player.seekTo(((if (startMoved) it.start else it.endInclusive) * duration).toLong())
            },
        )

        Choices("Ukuran", ratios.map { it.first }, ratio) { ratio = it }
        Choices("Resolusi", listOf(720, 1080, 1440), shortSide) { shortSide = it }
        Choices("FPS maksimum", listOf(24, 30, 60), fps) { fps = it }

        Text("Bitrate: $bitrate Mbps")
        Slider(value = bitrate.toFloat(), onValueChange = { bitrate = it.toInt() }, valueRange = 2f..40f)

        Toggle("Potong tepi agar bingkai penuh", crop) { crop = it }
        Toggle("Hapus suara", mute) { mute = it }
        OutlinedTextField(text, { text = it }, label = { Text("Teks di tengah video") }, modifier = Modifier.fillMaxWidth())

        Button(
            enabled = job == null && endMs - startMs >= 500,
            onClick = {
                player.pause()
                val (w, h) = ratios.first { it.first == ratio }.second
                val unit = shortSide.toFloat() / minOf(w, h)
                val settings = ExportSettings(
                    startMs, endMs,
                    (w * unit).toInt() / 2 * 2, (h * unit).toInt() / 2 * 2,
                    crop, fps, bitrate, mute, text,
                )
                status = "Mengekspor..."
                runCatching {
                    exportVideo(activity.applicationContext, uri, settings) { status = it; job = null }
                }.onSuccess { job = it }.onFailure { status = "Ekspor gagal: ${it.message}" }
            },
        ) { Text("Ekspor") }

        if (job != null) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status)
    }
}

@Composable
private fun <T> Choices(label: String, options: List<T>, selected: T, onSelect: (T) -> Unit) {
    Column {
        Text(label)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach {
                FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text("$it") })
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}
