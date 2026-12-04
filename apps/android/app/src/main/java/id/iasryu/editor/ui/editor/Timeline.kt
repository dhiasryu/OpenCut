package id.iasryu.editor.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.Project
import id.iasryu.editor.media.readThumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun Timeline(project: Project, position: Long, onSelect: (Int, Long) -> Unit) {
    val total = project.totalMs.coerceAtLeast(1L)
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp),
    ) {
        Row(Modifier.fillMaxSize()) {
            project.clips.forEachIndexed { index, clip ->
                val border = if (index == project.selectedIndex) Color(0xFFFFC928) else Color(0xFF55555E)
                Box(
                    Modifier
                        .weight(clip.lengthMs.toFloat())
                        .fillMaxHeight()
                        .background(Color(0xFF26262C))
                        .border(2.dp, border)
                        .pointerInput(project.clips, index) {
                            detectTapGestures {
                                onSelect(index, (it.x / size.width * clip.lengthMs).toLong())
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
    val context = LocalContext.current
    var frames by remember(clip) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(clip) { frames = withContext(Dispatchers.IO) { readThumbnails(context, clip) } }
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
