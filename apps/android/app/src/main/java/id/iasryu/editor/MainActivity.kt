package id.iasryu.editor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val colors = darkColorScheme(
            primary = Color(0xFF2F7CF6),
            onPrimary = Color.White,
            background = Color(0xFF17171B),
            surface = Color(0xFF17171B),
        )
        setContent {
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    var loading by rememberSaveable { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        if (loading) {
                            delay(1800)
                            loading = false
                        }
                    }
                    if (loading) SplashScreen() else App()
                }
            }
        }
    }
}

enum class Screen { HOME, EDITOR, EXPORT }

/** Potongan dari satu video sumber, dalam milidetik. */
data class Clip(val uri: Uri, val sourceMs: Long, val startMs: Long, val endMs: Long) {
    val lengthMs get() = endMs - startMs
}

const val MIN_CLIP_MS = 500L

/** Semua pilihan edit untuk proyek yang sedang dibuka. */
class Project {
    var clips by mutableStateOf<List<Clip>>(emptyList())
    var selected by mutableIntStateOf(0)
    var ratio by mutableStateOf("9:16")
    var crop by mutableStateOf(false)
    var mute by mutableStateOf(false)
    var text by mutableStateOf("")

    val totalMs get() = clips.sumOf { it.lengthMs }

    /** Waktu mulai klip pada timeline gabungan. */
    fun offsetOf(index: Int) = clips.take(index).sumOf { it.lengthMs }

    /** Mengembalikan (nomor klip, posisi di dalam klip). */
    fun locate(ms: Long): Pair<Int, Long> {
        var rest = ms.coerceIn(0L, totalMs)
        clips.forEachIndexed { i, clip ->
            if (rest < clip.lengthMs || i == clips.lastIndex) return i to rest
            rest -= clip.lengthMs
        }
        return 0 to 0L
    }

    fun reset() {
        clips = emptyList()
        selected = 0
        ratio = "9:16"
        crop = false
        mute = false
        text = ""
    }
}

fun Clip.toMediaItem(): MediaItem = MediaItem.Builder()
    .setUri(uri)
    .setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
    )
    .build()

/** Memuat ulang daftar klip ke pemutar lalu pindah ke posisi tertentu. */
fun Player.load(project: Project, positionMs: Long) {
    pause()
    setMediaItems(project.clips.map { it.toMediaItem() })
    prepare()
    seekToTimeline(project, positionMs)
}

fun Player.seekToTimeline(project: Project, positionMs: Long) {
    if (project.clips.isEmpty()) return
    val (index, inside) = project.locate(positionMs)
    seekTo(index, inside)
}

private fun readClips(context: Context, uris: List<Uri>): List<Clip> = uris.mapNotNull { uri ->
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        if (ms != null && ms >= MIN_CLIP_MS) Clip(uri, ms, 0L, ms) else null
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

val ratios = linkedMapOf("9:16" to (9 to 16), "4:5" to (4 to 5), "1:1" to (1 to 1), "16:9" to (16 to 9))

@Composable
fun App() {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val project = remember { Project() }
    var screen by remember { mutableStateOf(Screen.HOME) }

    DisposableEffect(player) { onDispose { player.release() } }
    PauseOnStop(player)

    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }

    fun add(uris: List<Uri>, newProject: Boolean) {
        if (uris.isEmpty()) return
        scope.launch {
            val added = withContext(Dispatchers.IO) { readClips(context, uris) }
            if (added.isEmpty()) {
                message = "Video tidak bisa dibaca"
                return@launch
            }
            message = ""
            if (newProject) project.reset()
            val first = project.clips.size
            project.clips = project.clips + added
            project.selected = first
            player.load(project, project.offsetOf(first))
            screen = Screen.EDITOR
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        add(it, newProject = true)
    }
    val appender = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        add(it, newProject = false)
    }
    val videoOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (screen) {
            Screen.HOME -> Box {
                HomeScreen { picker.launch(videoOnly) }
                Text(message, Modifier.align(Alignment.BottomCenter).padding(24.dp))
            }
            Screen.EDITOR -> {
                BackHandler { player.pause(); screen = Screen.HOME }
                EditorScreen(
                    project, player,
                    onClose = { player.pause(); screen = Screen.HOME },
                    onAdd = { player.pause(); appender.launch(videoOnly) },
                    onExport = { player.pause(); screen = Screen.EXPORT },
                )
            }
            Screen.EXPORT -> ExportScreen(project) { screen = Screen.EDITOR }
        }
    }
}

@Composable
private fun PauseOnStop(player: Player) {
    val owner = androidx.activity.compose.LocalActivity.current as ComponentActivity
    DisposableEffect(owner, player) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) player.pause()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
