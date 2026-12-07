package id.iasryu.editor.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.iasryu.editor.R
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.PlayClock

internal val PanelColor = Color(0xFF1C1C21)
internal val SurfaceSoft = Color(0xFF2A2A32)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddOption(label: String, icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .background(SurfaceSoft, RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF3A3A42), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), null, Modifier.size(34.dp), tint = Color.White)
        }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(editor: EditorViewModel, onPickAudio: (Long, Long?) -> Unit) {
    val project = editor.project
    val positionState = remember { mutableLongStateOf(0L) }
    var position by positionState
    val position0 = remember { { positionState.longValue } }

    // foto dipilih lewat pemilih bawaan sistem, tanpa izin tambahan
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val pick = editor.imagePick
        val forBackground = editor.backgroundPick
        editor.imagePickHandled()
        editor.backgroundPickHandled()
        when {
            forBackground -> if (uri != null) editor.backgroundImagePicked(uri)
            uri != null && pick != null -> {
                val target = pick.replaces
                if (target == null) editor.onImagePicked(uri, position0()) else editor.replaceImage(target, uri)
            }
        }
    }
    LaunchedEffect(editor.imagePick, editor.backgroundPick) {
        if (editor.imagePick != null || editor.backgroundPick) {
            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    // video dipilih lewat pemilih bawaan sistem
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val pick = editor.videoPick
        editor.videoPickHandled()
        if (uri != null && pick != null) {
            val target = pick.replaces
            if (target == null) editor.onVideoPicked(uri, position0()) else editor.replaceVideo(target, uri)
        }
    }
    LaunchedEffect(editor.videoPick) {
        if (editor.videoPick != null) {
            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        }
    }

    // jam pratinjau: tidak ada pemutar video utama lagi, waktu berjalan dari selang bingkai
    LaunchedEffect(Unit) {
        val clock = PlayClock()
        var previous = 0L
        while (true) {
            val now = withFrameMillis { it }
            val elapsed = if (previous == 0L) 0L else now - previous
            previous = now
            val end = editor.project.totalMs
            position = clock.tick(
                key = editor.seekCount,
                reportedMs = if (editor.playing) editor.anchor() else editor.positionMs,
                elapsedMs = elapsed,
                running = editor.playing,
                isImage = true,
                endMs = end,
            )
            editor.advance(position)
            if (editor.playing && position >= end) editor.pause()
            editor.syncAudio(position)
        }
    }

    // tombol kembali menutup panel atau pilihan dulu sebelum keluar dari editor
    BackHandler(editor.selection != Selection.NONE || editor.tool != null) {
        if (editor.tool != null) editor.closeTool() else editor.clearSelection()
    }

    // mencegah menu bertumpuk: saat pilihan berubah, tutup panel yang tidak sesuai
    LaunchedEffect(editor.selection) {
        val t = editor.tool ?: return@LaunchedEffect
        val isBackground = t == Tool.BACKGROUND
        if (editor.selection == Selection.NONE) {
            if (!isBackground) editor.closeTool()
        } else {
            if (isBackground) editor.closeTool()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(editor)
        Preview(editor, position0, Modifier.weight(1f).fillMaxWidth().tapToClear(editor))

        Column(Modifier.fillMaxWidth().background(PanelColor)) {
            Divider { editor.extraHeight = (editor.extraHeight - it).coerceIn(-60f, 220f) }
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                TimeLabel(position0, project.totalMs, Modifier.align(Alignment.CenterStart))
                Row(Modifier.align(Alignment.CenterEnd)) {
                    ControlButton(R.drawable.ic_undo, "Urungkan", editor.canUndo) { editor.undo() }
                    ControlButton(R.drawable.ic_redo, "Ulangi", editor.canRedo) { editor.redo() }
                }
                Row(Modifier.align(Alignment.Center)) {
                    ControlButton(R.drawable.ic_start, "Ke awal") { editor.seek(0L) }
                    ControlButton(if (editor.playing) R.drawable.ic_pause else R.drawable.ic_play, "Putar atau jeda") {
                        editor.togglePlaying()
                    }
                    ControlButton(R.drawable.ic_end, "Ke akhir") { editor.seek(project.totalMs - 100) }
                }
            }

            TimeRuler(position0, BASE_SECOND * editor.zoom, project.totalMs)
            Timeline(
                editor, position0, onPickAudio, { editor.requestImage() }, { editor.requestVideo() },
                editor.extraHeight.dp, editor.zoom,
            ) { editor.zoom = zoomed(editor.zoom, it) }

            var addMenu by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxWidth()) {
                FloatingActionButton(
                    onClick = { addMenu = true },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp, bottom = 6.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_plus), "Tambah", Modifier.size(26.dp))
                }
            }
            if (addMenu) {
                val sheetState = rememberModalBottomSheetState()
                ModalBottomSheet(
                    onDismissRequest = { addMenu = false },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    containerColor = PanelColor,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Tambah", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { addMenu = false }) {
                                Text("×", fontSize = 24.sp, color = Color.White)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AddOption("Teks", R.drawable.ic_text, Modifier.weight(1f)) { addMenu = false; editor.addText(position0()) }
                                AddOption("Foto", R.drawable.ic_photo, Modifier.weight(1f)) { addMenu = false; editor.requestImage() }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AddOption("Video", R.drawable.ic_video, Modifier.weight(1f)) { addMenu = false; editor.requestVideo() }
                                AddOption("Audio", R.drawable.ic_music, Modifier.weight(1f)) { addMenu = false; onPickAudio(position0(), null) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            editor.tool?.let { ToolPanel(it, editor) { editor.closeTool() } }
            Toolbar(editor, position0, onPickAudio)
        }
    }
}

/** Pembatas pratinjau dan area edit. onDrag menerima geseran tegak dalam dp. */
@Composable
private fun Divider(onDrag: (Float) -> Unit) {
    val density = LocalDensity.current
    val drag = rememberDraggableState { onDrag(it / density.density) }
    Box(
        Modifier.fillMaxWidth().height(20.dp).draggable(drag, Orientation.Vertical),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(52.dp, 5.dp).background(Color(0xFF66666E), RoundedCornerShape(3.dp)))
    }
}

@Composable
private fun TimeLabel(position: () -> Long, totalMs: Long, modifier: Modifier) {
    Text("${time(position())} / ${time(totalMs)}", modifier, fontSize = 12.sp)
}

@Composable
private fun TopBar(editor: EditorViewModel) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().background(PanelColor).padding(horizontal = 8.dp, vertical = 6.dp)) {
        IconButton(
            onClick = { editor.open(Screen.HOME) },
            Modifier.align(Alignment.CenterStart)
                .size(40.dp).background(SurfaceSoft, RoundedCornerShape(12.dp)),
        ) {
            Icon(painterResource(R.drawable.ic_back), "Kembali")
        }
        Box(Modifier.align(Alignment.Center)) {
            Row(
                Modifier.background(SurfaceSoft, RoundedCornerShape(14.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { editor.toggleAlignGuides() },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_guide),
                        "Garis panduan simetri",
                        tint = if (editor.showAlignGuides) SelectedColor else Color(0xFF66666E),
                    )
                }
                TextButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_ratio), null, Modifier.size(18.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("${editor.project.ratio.label} ▾", color = Color.White, fontSize = 13.sp)
                }
            }
            DropdownMenu(menu, { menu = false }) {
                AspectRatio.entries.forEach {
                    DropdownMenuItem({ Text(it.label) }, { editor.setRatio(it); menu = false })
                }
            }
        }
        FilledIconButton(
            onClick = { editor.open(Screen.EXPORT) },
            modifier = Modifier.align(Alignment.CenterEnd).size(40.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Icon(painterResource(R.drawable.ic_export), "Ekspor") }
    }
}

@Composable
private fun ControlButton(icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick,
        Modifier.size(42.dp).background(SurfaceSoft, RoundedCornerShape(12.dp)),
        enabled = enabled,
    ) {
        Icon(painterResource(icon), label, tint = if (enabled) Color.White else Color(0xFF66666E))
    }
}
