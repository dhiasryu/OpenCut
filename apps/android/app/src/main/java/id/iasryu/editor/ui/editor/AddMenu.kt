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
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

/** Saringan isi galeri media: semua, foto saja, atau video saja. */
private enum class MediaFilter(val label: String) {
    SEMUA("Semua"),
    FOTO("Foto"),
    VIDEO("Video"),
}

private data class MediaEntry(val uri: Uri, val isVideo: Boolean, val durationMs: Long)
private data class AudioEntry(val uri: Uri, val name: String, val durationMs: Long)

/** Tinggi tombol di menu tambah, sama dengan tinggi tombol menu bar. */
private val AddButtonHeight = MenuButtonHeight

/** Lebar kolom tombol di samping kanan. */
private val SideColumnWidth = MenuSideWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenuSheet(
    editor: EditorViewModel,
    position0: () -> Long,
    onPickAudio: (Long, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(AddCategory.MEDIA) }
    var mediaFilter by remember { mutableStateOf(MediaFilter.SEMUA) }
    var expanded by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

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

    val shownMedia = remember(mediaItems, mediaFilter) {
        when (mediaFilter) {
            MediaFilter.SEMUA -> mediaItems
            MediaFilter.FOTO -> mediaItems.filter { !it.isVideo }
            MediaFilter.VIDEO -> mediaItems.filter { it.isVideo }
        }
    }

    fun pickMedia(entry: MediaEntry) {
        expanded = false
        onDismiss()
        if (entry.isVideo) editor.onVideoPicked(entry.uri, position0())
        else editor.onImagePicked(entry.uri, position0())
    }

    fun pickAudio(entry: AudioEntry) {
        expanded = false
        onDismiss()
        editor.prepareAudioPick(position0(), null)
        editor.onAudioPicked(entry.uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = PanelColor,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    // Baris atas: tombol kategori selebar dan setinggi tombol menu bar.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AddCategory.values().forEach { cat ->
                            CategoryButton(
                                label = cat.label,
                                icon = cat.icon,
                                selected = cat == category,
                                modifier = Modifier.weight(1f),
                            ) {
                                category = cat
                                notice = null
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Area isi, menyesuaikan jenis yang dipilih.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(SurfaceSoft, RoundedCornerShape(16.dp))
                            .padding(8.dp),
                    ) {
                        val note = notice
                        if (note != null) {
                            Text(note, color = Color(0xFF8A8A92), fontSize = 13.sp, modifier = Modifier.align(Alignment.Center))
                        } else {
                            when (category) {
                                AddCategory.MEDIA -> Column(Modifier.fillMaxSize()) {
                                    MediaFilterRow(mediaFilter) { mediaFilter = it }
                                    Spacer(Modifier.height(6.dp))
                                    Box(Modifier.fillMaxWidth().weight(1f)) {
                                        if (!mediaGranted) {
                                            PermissionPrompt("Izinkan akses foto dan video untuk menampilkan galeri.") {
                                                permLauncher.launch(mediaPerms)
                                            }
                                        } else if (loading) {
                                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                                        } else if (shownMedia.isEmpty()) {
                                            Text("Tidak ada media", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                                        } else {
                                            MediaGrid(
                                                entries = shownMedia,
                                                columns = 4,
                                                showExpand = true,
                                                onExpand = { expanded = true },
                                                onPick = { pickMedia(it) },
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                                AddCategory.AUDIO -> Box(Modifier.fillMaxSize()) {
                                    if (!audioGranted) {
                                        PermissionPrompt("Izinkan akses audio untuk menampilkan daftar lagu.") {
                                            permLauncher.launch(audioPerms)
                                        }
                                    } else if (loading) {
                                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                                    } else if (audioItems.isEmpty()) {
                                        Text("Tidak ada audio", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                                    } else {
                                        AudioList(
                                            entries = audioItems,
                                            columns = 2,
                                            showExpand = true,
                                            onExpand = { expanded = true },
                                            onPick = { pickAudio(it) },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                AddCategory.BENTUK -> {
                                    Text(
                                        "Daftar bangun ruang (belum tersedia)",
                                        color = Color(0xFF8A8A92),
                                        modifier = Modifier.align(Alignment.Center),
                                    )
                                }
                                AddCategory.KOSONG -> {
                                    Text("Belum ada ide", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center))
                                }
                            }
                        }
                    }
                }
                // Kolom samping kanan: teks, gambar freehand, gambar vektor, tutup.
                Column(
                    Modifier.width(SideColumnWidth),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SideButton("Teks", R.drawable.ic_text) {
                        onDismiss()
                        editor.addText(position0())
                    }
                    SideButton("Freehand", R.drawable.ic_pencil) {
                        notice = "Gambar freehand belum tersedia."
                    }
                    SideButton("Vektor", R.drawable.ic_vector) {
                        notice = "Gambar vektor belum tersedia."
                    }
                    SideButton("×", null) { onDismiss() }
                }
            }
        }
    }

    if (expanded) {
        ExpandedPicker(
            category = category,
            mediaFilter = mediaFilter,
            onMediaFilter = { mediaFilter = it },
            mediaGranted = mediaGranted,
            audioGranted = audioGranted,
            loading = loading,
            mediaItems = shownMedia,
            audioItems = audioItems,
            onRequestMediaPermission = { permLauncher.launch(mediaPerms) },
            onRequestAudioPermission = { permLauncher.launch(audioPerms) },
            onMedia = { pickMedia(it) },
            onAudio = { pickAudio(it) },
            onClose = { expanded = false },
        )
    }
}

/** Area isi yang lebih luas untuk menampilkan lebih banyak gambar, video, atau audio. */
@Composable
private fun ExpandedPicker(
    category: AddCategory,
    mediaFilter: MediaFilter,
    onMediaFilter: (MediaFilter) -> Unit,
    mediaGranted: Boolean,
    audioGranted: Boolean,
    loading: Boolean,
    mediaItems: List<MediaEntry>,
    audioItems: List<AudioEntry>,
    onRequestMediaPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onMedia: (MediaEntry) -> Unit,
    onAudio: (AudioEntry) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = PanelColor) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (category == AddCategory.AUDIO) "Audio" else "Media",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceSoft)
                            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(10.dp))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", color = Color.White, fontSize = 20.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (category == AddCategory.MEDIA) {
                    MediaFilterRow(mediaFilter, onMediaFilter)
                    Spacer(Modifier.height(8.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        category == AddCategory.AUDIO && !audioGranted -> PermissionPrompt(
                            "Izinkan akses audio untuk menampilkan daftar lagu.",
                            onRequestAudioPermission,
                        )
                        category == AddCategory.MEDIA && !mediaGranted -> PermissionPrompt(
                            "Izinkan akses foto dan video untuk menampilkan galeri.",
                            onRequestMediaPermission,
                        )
                        loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        category == AddCategory.AUDIO && audioItems.isEmpty() -> Text(
                            "Tidak ada audio", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center),
                        )
                        category == AddCategory.MEDIA && mediaItems.isEmpty() -> Text(
                            "Tidak ada media", color = Color(0xFF8A8A92), modifier = Modifier.align(Alignment.Center),
                        )
                        category == AddCategory.AUDIO -> AudioList(
                            entries = audioItems,
                            columns = 3,
                            showExpand = false,
                            onExpand = {},
                            onPick = onAudio,
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> MediaGrid(
                            entries = mediaItems,
                            columns = 5,
                            showExpand = false,
                            onExpand = {},
                            onPick = onMedia,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

/** Tombol baris atas; bentuk dan tingginya sama dengan tombol menu bar. */
@Composable
private fun CategoryButton(
    label: String,
    icon: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = if (selected) MaterialTheme.colorScheme.primary else Color(0xFF3A3A42)
    Column(
        modifier
            .height(AddButtonHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else SurfaceSoft)
            .border(1.dp, accent, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(icon), null, Modifier.size(24.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            fontSize = 11.sp,
            color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Tombol pada kolom samping kanan; ikon dan label, atau satu huruf besar bila ikon null. */
@Composable
private fun SideButton(label: String, icon: Int?, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(AddButtonHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceSoft)
            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon == null) {
            Text(label, fontSize = 24.sp, color = Color.White)
        } else {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 10.sp, color = Color.White, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

/** Tombol kecil untuk menyaring isi galeri media. */
@Composable
private fun MediaFilterRow(selected: MediaFilter, onSelect: (MediaFilter) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MediaFilter.values().forEach { filter ->
            val active = filter == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color(0xFF1C1C21))
                    .clickable { onSelect(filter) },
                contentAlignment = Alignment.Center,
            ) {
                Text(filter.label, color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

/** Kotak seukuran isi lain yang membuka area lebih luas. */
@Composable
private fun ExpandTile(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .background(Color(0xFF2A2A31), RoundedCornerShape(10.dp))
            .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(20.dp), tint = Color.White)
            Spacer(Modifier.height(3.dp))
            Text("Lebih", color = Color(0xFFBDBDC6), fontSize = 9.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MediaGrid(
    entries: List<MediaEntry>,
    columns: Int,
    showExpand: Boolean,
    onExpand: () -> Unit,
    onPick: (MediaEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showExpand) {
            item { ExpandTile(Modifier.aspectRatio(1f), onExpand) }
        }
        items(entries) { entry ->
            Box(
                Modifier
                    .aspectRatio(1f)
                    .background(Color(0xFF1C1C21), RoundedCornerShape(10.dp))
                    .clickable { onPick(entry) },
                contentAlignment = Alignment.Center,
            ) {
                MediaThumbnail(entry.uri)
                if (entry.isVideo) {
                    Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.BottomEnd) {
                        Text(
                            formatDuration(entry.durationMs),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Icon(painterResource(R.drawable.ic_play), null, Modifier.size(20.dp), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AudioList(
    entries: List<AudioEntry>,
    columns: Int,
    showExpand: Boolean,
    onExpand: () -> Unit,
    onPick: (AudioEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showExpand) {
            item { ExpandTile(Modifier.fillMaxWidth().height(56.dp), onExpand) }
        }
        items(entries) { entry ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1C1C21), RoundedCornerShape(10.dp))
                    .clickable { onPick(entry) }
                    .padding(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_music), null, Modifier.size(24.dp), tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        entry.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(formatDuration(entry.durationMs), color = Color(0xFF8A8A92), fontSize = 11.sp)
            }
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
    val images = mutableListOf<MediaEntry>()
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
        while (c.moveToNext() && images.size < 120) {
            val id = c.getLong(idCol)
            images += MediaEntry(android.content.ContentUris.withAppendedId(imgUri, id), false, 0L)
        }
    }
    // video
    val videos = mutableListOf<MediaEntry>()
    val vidUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    resolver.query(
        vidUri,
        arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DURATION),
        null, null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
    )?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val durCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
        while (c.moveToNext() && videos.size < 120) {
            val id = c.getLong(idCol)
            val dur = if (durCol >= 0) c.getLong(durCol) else 0L
            videos += MediaEntry(android.content.ContentUris.withAppendedId(vidUri, id), true, dur)
        }
    }
    return images + videos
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
