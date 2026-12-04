package id.iasryu.editor.ui.export

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.iasryu.editor.domain.Project
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.media.readThumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val resolutions = listOf(480, 540, 720, 1080)
private val frameRates = listOf(24, 25, 30, 50, 60)

@Composable
fun ExportScreen(project: Project, export: ExportViewModel = viewModel(), onClose: () -> Unit) {
    val running = export.running

    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) { onDispose { export.reset() } }
    BackHandler { onClose() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose) { Text(if (running) "✕ Batalkan" else "✕") }
        project.clips.firstOrNull()?.let { clip -> CoverImage(clip) }
        Text("Pengaturan ekspor", fontSize = 18.sp)
        Text("${export.resolution}p / ${export.fps}fps / ${project.ratio.label}", fontSize = 13.sp)

        Steps("Resolusi", resolutions, export.resolution, "p", !running) { export.resolution = it }
        Steps("FPS maksimum", frameRates, export.fps, "", !running) { export.fps = it }

        Text("Bitrate rata-rata: ${export.bitrate} Mbps")
        Slider(
            value = export.bitrate.toFloat(),
            onValueChange = { export.bitrate = it.roundToInt() },
            valueRange = 1f..100f,
            enabled = !running,
        )

        val seconds = project.totalMs / 1000f
        val audio = if (project.videoVolume == 0f && project.music == null) 0f else 0.128f
        Text("Perkiraan ukuran file: %.1f MB".format((export.bitrate + audio) * seconds / 8))

        Button(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(8.dp),
            enabled = !running,
            onClick = { export.start(project) },
        ) { Text("Ekspor") }

        if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(export.status, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun CoverImage(clip: Clip) {
    val context = LocalContext.current
    var cover by remember(clip) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(clip) {
        cover = withContext(Dispatchers.IO) { readThumbnails(context, clip).firstOrNull() }
    }
    Box(Modifier.fillMaxWidth().height(180.dp).background(Color.Black)) {
        cover?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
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
