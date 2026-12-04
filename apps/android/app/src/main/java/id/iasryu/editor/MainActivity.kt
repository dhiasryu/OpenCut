package id.iasryu.editor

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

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

/** Semua pilihan edit untuk video yang sedang dibuka. */
class Project {
    var source by mutableStateOf<Uri?>(null)
    var duration by mutableLongStateOf(0L)
    var trim by mutableStateOf(0f..1f)
    var ratio by mutableStateOf("9:16")
    var crop by mutableStateOf(false)
    var mute by mutableStateOf(false)
    var text by mutableStateOf("")

    val startMs get() = (trim.start * duration).toLong()
    val endMs get() = (trim.endInclusive * duration).toLong()

    fun reset(uri: Uri) {
        source = uri
        duration = 0L
        trim = 0f..1f
        ratio = "9:16"
        crop = false
        mute = false
        text = ""
    }
}

val ratios = linkedMapOf("9:16" to (9 to 16), "4:5" to (4 to 5), "1:1" to (1 to 1), "16:9" to (16 to 9))

@Composable
fun App() {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val project = remember { Project() }
    var screen by remember { mutableStateOf(Screen.HOME) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) project.duration = player.duration.coerceAtLeast(0L)
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }
    PauseOnStop(player)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            project.reset(uri)
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            screen = Screen.EDITOR
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (screen) {
            Screen.HOME -> HomeScreen {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }
            Screen.EDITOR -> {
                BackHandler { player.pause(); screen = Screen.HOME }
                EditorScreen(
                    project, player,
                    onClose = { player.pause(); screen = Screen.HOME },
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
