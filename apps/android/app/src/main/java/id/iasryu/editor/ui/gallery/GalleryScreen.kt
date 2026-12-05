package id.iasryu.editor.ui.gallery

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import id.iasryu.editor.media.MediaEntry
import id.iasryu.editor.media.loadPicture
import id.iasryu.editor.media.queryMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Access { FULL, PARTIAL, NONE }

private val permissions: Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 ->
        arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun access(context: Context): Access {
    fun granted(name: String) = context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
    val full = if (Build.VERSION.SDK_INT >= 33) {
        granted(Manifest.permission.READ_MEDIA_VIDEO) && granted(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        granted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    return when {
        full -> Access.FULL
        Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> Access.PARTIAL
        else -> Access.NONE
    }
}

private val tabs = listOf("Semua", "Video", "Foto")

@Composable
fun GalleryScreen(onClose: () -> Unit, onDone: (List<android.net.Uri>) -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(access(context)) }
    var refresh by remember { mutableIntStateOf(0) }
    var entries by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var tab by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }

    fun update() {
        state = access(context)
        refresh++
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { update() }
    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) {
        if (it.isNotEmpty()) onDone(it)
    }
    fun openSystemPicker() = systemPicker.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
    )

    LaunchedEffect(Unit) { if (state == Access.NONE) request.launch(permissions) }
    // izin bisa berubah lewat Pengaturan saat aplikasi di latar belakang
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { update() }
    LaunchedEffect(state, refresh) {
        entries = if (state == Access.NONE) emptyList() else withContext(Dispatchers.IO) { queryMedia(context) }
    }

    val shown = remember(entries, tab) {
        entries.filter { tab == 0 || (tab == 1) == it.isVideo }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕", fontSize = 20.sp, color = Color.White) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { openSystemPicker() }) { Text("Pemilih bawaan") }
        }
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { i, name -> Tab(tab == i, { tab = i }, text = { Text(name) }) }
        }

        if (state == Access.PARTIAL) {
            TextButton(onClick = { request.launch(permissions) }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("Hanya sebagian yang diizinkan. Ubah pilihan")
            }
        }

        if (state == Access.NONE) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Izinkan akses untuk menampilkan video dan foto di sini.", textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { request.launch(permissions) }) { Text("Izinkan") }
                TextButton(onClick = { openSystemPicker() }) { Text("Pakai pemilih bawaan saja") }
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(3),
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(shown, key = { it.uri.toString() }) { entry ->
                    val order = chosen.indexOf(entry) + 1
                    Cell(entry, order) {
                        chosen = if (order > 0) chosen - entry else chosen + entry
                    }
                }
            }
        }

        if (chosen.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dipilih: ${chosen.size}", Modifier.weight(1f))
                    Button(onClick = { onDone(chosen.map { it.uri }) }, shape = RoundedCornerShape(8.dp)) {
                        Text("Lanjut")
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chosen.forEach { entry ->
                        Box(
                            Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).clickable { chosen = chosen - entry },
                        ) {
                            Picture(entry)
                            Text("✕", Modifier.align(Alignment.TopEnd).background(Color(0x99000000)).padding(horizontal = 4.dp), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(entry: MediaEntry, order: Int, onClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).clickable(onClick = onClick)) {
        Picture(entry)
        if (order > 0) Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                .background(if (order > 0) MaterialTheme.colorScheme.primary else Color(0x88888888)),
            contentAlignment = Alignment.Center,
        ) {
            if (order > 0) Text("$order", fontSize = 12.sp, color = Color.White)
        }
        if (entry.isVideo) {
            val seconds = entry.durationMs / 1000
            Text(
                "%02d:%02d".format(seconds / 60, seconds % 60),
                Modifier.align(Alignment.BottomCenter).background(Color(0x99000000)).padding(horizontal = 6.dp),
                fontSize = 11.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun Picture(entry: MediaEntry) {
    val context = LocalContext.current
    var bitmap by remember(entry.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.uri) {
        bitmap = withContext(Dispatchers.IO) { loadPicture(context, entry.uri, 256) }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF26262C))) {
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
