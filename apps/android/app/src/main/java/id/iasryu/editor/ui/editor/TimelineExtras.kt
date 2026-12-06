package id.iasryu.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.iasryu.editor.R
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.Transition

/** Kolom ikon yang menetap di kiri: tambah per jenis dan tampil/sembunyi. */
@Composable
internal fun Gutter(
    editor: EditorViewModel,
    audioHeight: Dp,
    textHeight: Dp,
    imageHeight: Dp,
    videoOverlayHeight: Dp,
    videoHeight: Dp,
    onAddAudio: () -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onAddVideo: () -> Unit,
    onAddClip: () -> Unit,
) {
    Column(Modifier.background(Color(0xE61C1C21)), verticalArrangement = Arrangement.spacedBy(AREA_GAP)) {
        GutterRow(editor, Track.AUDIO, R.drawable.ic_music, "audio", audioHeight, AudioColor, onAddAudio)
        GutterRow(editor, Track.TEXT, R.drawable.ic_text, "teks", textHeight, TextColor, onAddText)
        GutterRow(editor, Track.IMAGE, R.drawable.ic_photo, "foto", imageHeight, ImageColor, onAddImage)
        GutterRow(editor, Track.VIDEO_OVERLAY, R.drawable.ic_plus, "video overlay", videoOverlayHeight, VideoColor, onAddVideo)
        GutterRow(editor, Track.VIDEO, R.drawable.ic_plus, "klip", videoHeight, VideoColor, onAddClip)
    }
}

@Composable
private fun GutterRow(
    editor: EditorViewModel,
    track: Track,
    icon: Int,
    name: String,
    height: Dp,
    color: Color,
    onAdd: () -> Unit,
) {
    val hidden = track in editor.project.hidden
    Row(Modifier.height(height).background(color.copy(alpha = 0.16f)), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp, 32.dp).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), "Tambah $name", Modifier.size(18.dp), tint = Color.White)
        }
        Box(Modifier.size(30.dp, 32.dp).clickable { editor.toggleHidden(track) }, contentAlignment = Alignment.Center) {
            Icon(
                painterResource(if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye),
                if (hidden) "Tampilkan $name" else "Sembunyikan $name",
                Modifier.size(18.dp),
                tint = if (hidden) Color(0xFF7A7A82) else Color.White,
            )
        }
    }
}

/** Tombol + pada sambungan: tambah klip di sini atau pilih efek sambungan. */
@Composable
internal fun BoundaryButton(
    editor: EditorViewModel,
    boundary: Int,
    x: Dp,
    areaHeight: Dp,
    onAdd: (Int?, Int?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val size = 20.dp
    Box(Modifier.offset(x = x - size / 2, y = (areaHeight - size) / 2)) {
        Box(
            Modifier.size(size).background(Color.White, RoundedCornerShape(5.dp)).clickable {
                editor.pause()
                open = true
            },
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_plus), "Tambah klip atau efek", Modifier.size(14.dp), tint = Color.Black) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Tambah klip di sini") }, { open = false; onAdd(boundary, null) })
            val title = when (boundary) {
                0 -> "Efek masuk"
                editor.project.clips.size -> "Efek keluar"
                else -> "Efek sambungan"
            }
            Transition.entries.forEach {
                DropdownMenuItem({ Text("$title: ${it.label}") }, { open = false; editor.setBoundary(boundary, it) })
            }
        }
    }
}

@Composable
internal fun LockBadge(modifier: Modifier) {
    Box(modifier.padding(2.dp).background(Color(0xB3000000), RoundedCornerShape(3.dp)).padding(2.dp)) {
        Icon(painterResource(R.drawable.ic_lock), "Terkunci", Modifier.size(10.dp), tint = Color.White)
    }
}
