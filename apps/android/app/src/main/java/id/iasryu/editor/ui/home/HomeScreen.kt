package id.iasryu.editor.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.data.SavedProject
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.media.loadPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    projects: List<SavedProject>,
    message: String,
    onNew: (AspectRatio) -> Unit,
    onOpen: (SavedProject) -> Unit,
    onDuplicate: (SavedProject) -> Unit,
    onDelete: (SavedProject) -> Unit,
) {
    var deleting by remember { mutableStateOf<SavedProject?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var selectedRatio by remember { mutableStateOf(AspectRatio.PORTRAIT) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Ias Motion", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Column(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF55BDF7), Color(0xFF2457CC))))
                .clickable { showNew = true },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("✂", fontSize = 34.sp, color = Color.White)
            Text("Video Baru", color = Color.White)
        }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
        Text("Proyek saya (${projects.size})", fontWeight = FontWeight.Bold)
        if (projects.isEmpty()) Text("Belum ada proyek tersimpan.", color = Color.Gray)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(projects, key = { it.id }) { item ->
                ProjectRow(item, { onOpen(item) }, { onDuplicate(item) }, { deleting = item })
            }
        }
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus proyek?") },
            text = { Text("\"${item.name}\" akan dihapus. Video dan foto asli tidak ikut terhapus.") },
            confirmButton = { TextButton({ onDelete(item); deleting = null }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } },
        )
    }
    if (showNew) {
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("Proyek baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih rasio", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatio.entries.forEach { r ->
                            FilterChip(selectedRatio == r, { selectedRatio = r }, label = { Text(r.label) })
                        }
                    }
                    val r = selectedRatio
                    Text("Resolusi: ${r.width * 270} x ${r.height * 270}", fontSize = 12.sp, color = Color.Gray)
                    Text(
                        "Kanvas dibuat kosong. Video, foto, teks, dan audio ditambahkan di dalam editor.",
                        fontSize = 12.sp, color = Color.Gray,
                    )
                }
            },
            confirmButton = { TextButton({ showNew = false; onNew(selectedRatio) }) { Text("Mulai") } },
            dismissButton = { TextButton({ showNew = false }) { Text("Batal") } },
        )
    }
}

private fun countObjects(project: id.iasryu.editor.domain.Project) =
    project.texts.size + project.images.size + project.videos.size + project.audios.size

@Composable
private fun ProjectRow(item: SavedProject, onOpen: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val first = item.project.videos.firstOrNull()?.uri ?: item.project.images.firstOrNull()?.uri
    var cover by remember(first) { mutableStateOf<Bitmap?>(null) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(first) {
        cover = first?.let { withContext(Dispatchers.IO) { loadPicture(context, Uri.parse(it), 192) } }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF222228))
            .clickable(onClick = onOpen).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
            cover?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val seconds = item.project.totalMs / 1000
            Text(
                "%02d:%02d, %d objek".format(seconds / 60, seconds % 60, countObjects(item.project)),
                fontSize = 12.sp,
                color = Color.Gray,
            )
        }
        Box {
            TextButton({ menu = true }) { Text("⋮", fontSize = 20.sp, color = Color.White) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Duplikat") }, { menu = false; onDuplicate() })
                DropdownMenuItem({ Text("Hapus") }, { menu = false; onDelete() })
            }
        }
    }
}
