package id.iasryu.editor.ui.editor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.iasryu.editor.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private enum class AddCategory(val label: String, val icon: Int) {
    BENTUK("Bentuk", R.drawable.ic_effect),
    MEDIA("Media", R.drawable.ic_photo),
    AUDIO("Audio", R.drawable.ic_music),
    KOSONG("Kosong", R.drawable.ic_plus),
}

private data class MediaEntry(val uri: Uri, val isVideo: Boolean, val durationMs: Long)
private data class AudioEntry(val uri: Uri, val name: String, val durationMs: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenuSheet(
    editor: EditorViewModel,
    position0: () -> Long,
    onPickAudio: (Long, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState()
    var category by remember { mutableStateOf(AddCategory.MEDIA) }

    val mediaPerms = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val audioPerms = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    var mediaGranted by remember { mutableStateOf(hasPermissions(context, mediaPerms)) }
    var audioGranted by remember { mutableStateOf(hasPermissions(context, audioPerms)) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        mediaGranted = mediaPerms.all { result[it] == true } || hasPermissions(context, mediaPerms)
        audioGranted = audioPerms.all { result[it] == true } || hasPermissions(context, audioPerms)
    }

    var mediaItems by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var audioItems by remember { mutableStateOf<List<AudioEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(category, mediaGranted, audioGranted) {
        when (category) {
            AddCategory.MEDIA -> if (mediaGranted) {
                loading = true
                mediaItems = withContext(Dispatchers.IO) { queryMedia(context) }
                loading = false
            }
            AddCategory.AUDIO -> if (audioGranted) {
                loading = true
                audioItems = withContext(Dispatchers.IO) { queryAudio(context) }
                loading = false
            }
            else -> {}
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = PanelColor,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tambah", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.weight(1f))
                // tombol tambah teks di pojok kanan
                FilledTonalButton(
                    onClick = { onDismiss(); editor.addText(position0()) },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = SurfaceSoft),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_text), null, Modifier.size(18.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Teks", color = Color.White, fontSize = 13.sp)
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Text("×", fontSize = 20.sp, color = Color.White)
                }
            }

            // baris kategori
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AddCategory.values().forEach { cat ->
                    val selected = cat == category
                    FilterChip(
                        selected = selected,
                        onClick = { category = cat },
                        label = { Text(cat.label, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(painterResource(cat.icon), null, Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SurfaceSoft,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            labelColor = Color.White,
                            selectedLabelColor = Color.White,
                            iconColor = Color.White,
                            selectedLeadingIconColor = Color.White,
                        ),
                    )
                }
            }

            // area galeri
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(SurfaceSoft, RoundedCornerShape(16.dp))
                    .padding(8.dp),
            ) {
                when (category) {
                    AddCategory.MEDIA -> {
                        if (!mediaGranted) {
                            PermissionPrompt("Izinkan akses foto dan video untuk menampilkan galeri.") {
                                permLauncher.launch(mediaPerms)
                            }
                        } else if (loading) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                        } else if (mediaItems.isEmpty()) {
                            Text("Tidak ada media", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyVerticalGrid(columns = GridCells.Fixed(4), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(mediaItems) { entry ->
                                    Box(
                                        Modifier
                                            .aspectRatio(1f)
                                            .background(Color(0xFF1C1C21), RoundedCornerShape(10.dp))
                                            .clickable {
                                                onDismiss()
                                                if (entry.isVideo) editor.onVideoPicked(entry.uri, position0())
                                                else editor.onImagePicked(entry.uri, position0())
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MediaThumbnail(entry.uri)
                                        if (entry.isVideo) {
                                            Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.BottomEnd) {
                                                Text(formatDuration(entry.durationMs), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Icon(painterResource(R.drawable.ic_play), null, Modifier.size(20.dp), tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    AddCategory.AUDIO -> {
                        if (!audioGranted) {
                            PermissionPrompt("Izinkan akses audio untuk menampilkan daftar lagu.") {
                                permLauncher.launch(audioPerms)
                            }
                        } else if (loading) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                        } else if (audioItems.isEmpty()) {
                            Text("Tidak ada audio", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(audioItems) { entry ->
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF1C1C21), RoundedCornerShape(10.dp))
                                            .clickable {
                                                onDismiss()
                                                editor.prepareAudioPick(position0(), null)
                                                editor.onAudioPicked(entry.uri)
                                            }
                                            .padding(8.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(painterResource(R.drawable.ic_music), null, Modifier.size(24.dp), tint = Color.White)
                                            Spacer(Modifier.width(8.dp))
                                            Text(entry.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(formatDuration(entry.durationMs), color = Color(0xFF8A8A92), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    AddCategory.BENTUK -> {
                        Text("Daftar bangun ruang (belum tersedia)", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                    }
                    AddCategory.KOSONG -> {
                        Text("Belum ada ide", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PermissionPrompt(text: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Color(0xFF8A8A92), fontSize = 13.sp, modifier = Modifier.padding(12.dp))
        Button(onClick = onClick) { Text("Izinkan") }
    }
}

@Composable
private fun MediaThumbnail(uri: Uri) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, android.util.Size(200, 200), null) }.getOrNull()
        }
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        CircularProgressIndicator(Modifier.size(18.dp))
    }
}

private fun hasPermissions(context: Context, perms: Array<String>): Boolean =
    perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

private fun queryMedia(context: Context): List<MediaEntry> {
    val result = mutableListOf<MediaEntry>()
    val resolver = context.contentResolver
    // gambar
    val imgUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    resolver.query(
        imgUri,
        arrayOf(MediaStore.Images.Media._ID),
        null, null,
        "${MediaStore.Images.Media.DATE_ADDED} DESC",
    )?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        while (c.moveToNext() && result.size < 60) {
            val id = c.getLong(idCol)
            result += MediaEntry(android.content.ContentUris.withAppendedId(imgUri, id), false, 0L)
        }
    }
    // video
    val vidUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    resolver.query(
        vidUri,
        arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DURATION),
        null, null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
    )?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val durCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
        while (c.moveToNext() && result.size < 120) {
            val id = c.getLong(idCol)
            val dur = if (durCol >= 0) c.getLong(durCol) else 0L
            result += MediaEntry(android.content.ContentUris.withAppendedId(vidUri, id), true, dur)
        }
    }
    return result
}

private fun queryAudio(context: Context): List<AudioEntry> {
    val result = mutableListOf<AudioEntry>()
    val resolver = context.contentResolver
    val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    resolver.query(
        uri,
        arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.DURATION),
        "${MediaStore.Audio.Media.IS_MUSIC} != 0",
        null,
        "${MediaStore.Audio.Media.DISPLAY_NAME} ASC",
    )?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        while (c.moveToNext() && result.size < 100) {
            val id = c.getLong(idCol)
            val name = c.getString(nameCol) ?: "Audio"
            val dur = c.getLong(durCol)
            if (dur <= 0) continue
            result += AudioEntry(android.content.ContentUris.withAppendedId(uri, id), name, dur)
        }
    }
    return result
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return ""
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return String.format("%02d:%02d", m, s)
}