package id.iasryu.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.transformer.Transformer
import kotlin.math.roundToInt

private val resolutions = listOf(480, 540, 720, 1080)
private val frameRates = listOf(24, 25, 30, 50, 60)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun ExportScreen(project: Project, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var resolution by remember { mutableIntStateOf(1080) }
    var fps by remember { mutableIntStateOf(30) }
    var bitrate by remember { mutableIntStateOf(13) }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Transformer?>(null) }

    val view = LocalView.current
    DisposableEffect(job != null) {
        view.keepScreenOn = job != null
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun close() {
        job?.cancel()
        job = null
        onClose()
    }
    BackHandler { close() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = { close() }) { Text(if (job == null) "✕" else "✕ Batalkan") }
        Text("Pengaturan ekspor", fontSize = 18.sp)
        Text("${resolution}p / ${fps}fps / ${project.ratio}", fontSize = 13.sp)

        Steps("Resolusi", resolutions, resolution, "p", job == null) { resolution = it }
        Steps("FPS maksimum", frameRates, fps, "", job == null) { fps = it }

        Text("Bitrate rata-rata: $bitrate Mbps")
        Slider(
            value = bitrate.toFloat(),
            onValueChange = { bitrate = it.roundToInt() },
            valueRange = 1f..100f,
            enabled = job == null,
        )

        val seconds = (project.endMs - project.startMs) / 1000f
        val audio = if (project.mute) 0f else 0.128f
        Text("Perkiraan ukuran file: %.1f MB".format((bitrate + audio) * seconds / 8))

        Button(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = job == null,
            onClick = {
                val source = project.source ?: return@Button
                val (w, h) = ratios.getValue(project.ratio)
                val unit = resolution.toFloat() / minOf(w, h)
                val settings = ExportSettings(
                    project.startMs, project.endMs,
                    (w * unit).roundToInt() / 2 * 2, (h * unit).roundToInt() / 2 * 2,
                    project.crop, fps, bitrate, project.mute, project.text,
                )
                status = "Mengekspor..."
                runCatching { exportVideo(context, source, settings) { status = it; job = null } }
                    .onSuccess { job = it }
                    .onFailure { status = "Ekspor gagal: ${it.message}" }
            },
        ) { Text("Ekspor") }

        if (job != null) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun Steps(
    label: String,
    options: List<Int>,
    selected: Int,
    suffix: String,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column {
        Text(label)
        Slider(
            value = options.indexOf(selected).toFloat(),
            onValueChange = { onSelect(options[it.roundToInt()]) },
            valueRange = 0f..(options.size - 1).toFloat(),
            steps = options.size - 2,
            enabled = enabled,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            options.forEach { Text("$it$suffix", fontSize = 12.sp) }
        }
    }
}
