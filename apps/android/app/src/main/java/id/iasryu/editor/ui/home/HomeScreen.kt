package id.iasryu.editor.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.data.SavedProject
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Background
import id.iasryu.editor.media.loadPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    projects: List<SavedProject>,
    message: String,
    onNew: (AspectRatio, Int, Int, id.iasryu.editor.domain.Background) -> Unit,
    onOpen: (SavedProject) -> Unit,
    onDuplicate: (SavedProject) -> Unit,
    onDelete: (SavedProject) -> Unit,
) {
    var deleting by remember { mutableStateOf<SavedProject?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var selectedRatio by remember { mutableStateOf(AspectRatio.PORTRAIT) }
    var widthText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var lockRatio by remember { mutableStateOf(true) }
    var fps by remember { mutableStateOf(30) }
    var transparentBg by remember { mutableStateOf(true) }
    var selectedColor by remember { mutableStateOf(0xFF3D7BD9.toInt()) }
    var brightness by remember { mutableStateOf(1f) }

    LaunchedEffect(showNew) {
        if (showNew) {
            val unit = 1080f / minOf(selectedRatio.width, selectedRatio.height)
            widthText = (selectedRatio.width * unit).toInt().toString()
            heightText = (selectedRatio.height * unit).toInt().toString()
            fps = 30
            transparentBg = true
            brightness = 1f
        }
    }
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
        val finalColor = if (transparentBg) 0 else {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(selectedColor, hsv)
            hsv[2] = brightness.coerceIn(0f, 1f)
            android.graphics.Color.HSVToColor(hsv)
        }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("Proyek baru") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Rasio", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatio.entries.forEach { r ->
                            FilterChip(selectedRatio == r, {
                                selectedRatio = r
                                if (lockRatio) {
                                    val w = widthText.toIntOrNull() ?: 0
                                    if (w > 0) {
                                        val h = (w.toFloat() * r.height / r.width).toInt()
                                        heightText = h.toString()
                                    }
                                }
                            }, label = { Text(r.label) })
                        }
                    }

                    Text("Resolusi", fontSize = 12.sp, color = Color.Gray)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { v ->
                                widthText = v.filter { it.isDigit() }
                                if (lockRatio) {
                                    val w = widthText.toIntOrNull()
                                    if (w != null && w > 0) {
                                        heightText = (w.toFloat() * selectedRatio.height / selectedRatio.width).toInt().toString()
                                    }
                                }
                            },
                            label = { Text("Lebar") },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { lockRatio = !lockRatio }) {
                            Icon(
                                painterResource(if (lockRatio) R.drawable.ic_lock else R.drawable.ic_replace),
                                if (lockRatio) "Rasio terkunci" else "Rasio bebas",
                            )
                        }
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { v ->
                                heightText = v.filter { it.isDigit() }
                                if (lockRatio) {
                                    val h = heightText.toIntOrNull()
                                    if (h != null && h > 0) {
                                        widthText = (h.toFloat() * selectedRatio.width / selectedRatio.height).toInt().toString()
                                    }
                                }
                            },
                            label = { Text("Tinggi") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text("Frame rate", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 25, 30, 50, 60).forEach { f ->
                            FilterChip(fps == f, { fps = f }, label = { Text("$f fps") })
                        }
                    }

                    Text("Latar", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(transparentBg, { transparentBg = true }, label = { Text("Transparan") })
                        FilterChip(!transparentBg, { transparentBg = false }, label = { Text("Warna") })
                    }
                    if (!transparentBg) {
                        // palet banyak warna
                        val swatches = listOf(
                            0xFFFFFFFF, 0xFF000000, 0xFF1C1C21, 0xFFFFC928, 0xFF3D7BD9, 0xFF2E9B7A,
                            0xFFCF7A3B, 0xFF8A5CC2, 0xFFFF7AB6, 0xFF55BDF7, 0xFF2457CC, 0xFF4ADE80,
                            0xFF22D3EE, 0xFFC084FC, 0xFFFF5252, 0xFFF97316, 0xFFEAB308, 0xFF10B981,
                            0xFF0EA5E9, 0xFF6366F1, 0xFFD946EF, 0xFFF43F5E, 0xFF84CC16, 0xFF14B8A6,
                        ).map { it.toInt() }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            modifier = Modifier.height(120.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(swatches.size) { i ->
                                val c = swatches[i]
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                        .border(
                                            if (c == selectedColor) 3.dp else 1.dp,
                                            if (c == selectedColor) MaterialTheme.colorScheme.primary else Color.Gray,
                                            CircleShape,
                                        )
                                        .clickable { selectedColor = c; brightness = 1f },
                                )
                            }
                        }
                        Text("Kecerahan", fontSize = 12.sp, color = Color.Gray)
                        Slider(brightness, { brightness = it }, valueRange = 0.2f..1f)
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(finalColor))
                                .border(1.dp, Color.Gray, CircleShape),
                        )
                    }

                    Text("Precompose", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(true, {}, label = { Text("Fixed Resolution") })
                    }
                    Text("Re-timing", fontSize = 12.sp, color = Color.Gray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(true, {}, label = { Text("Loop & Stretch") })
                    }
                    Text(
                        "Total edit time: 00:00",
                        fontSize = 12.sp, color = Color.Gray,
                    )
                    Text(
                        "Kanvas dibuat kosong. Video, foto, teks, dan audio ditambahkan di dalam editor.",
                        fontSize = 12.sp, color = Color.Gray,
                    )
                }
            },
            confirmButton = {
                TextButton({
                    showNew = false
                    val w = widthText.toIntOrNull() ?: 1080
                    val h = heightText.toIntOrNull() ?: 1080
                    val res = minOf(w, h).coerceAtLeast(1)
                    onNew(selectedRatio, res, fps, Background(color = finalColor))
                }) { Text("Mulai") }
            },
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF222228))
            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(68.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black)) {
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
