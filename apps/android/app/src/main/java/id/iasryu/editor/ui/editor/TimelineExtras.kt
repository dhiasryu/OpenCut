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
import id.iasryu.editor.domain.lanesOf

/**
 * Kolom ikon yang menetap di kiri.
 * Satu baris per objek (bukan per jenis), berisi ikon mata dan ikon jenis objek di baris itu.
 */
@Composable
internal fun Gutter(editor: EditorViewModel, rows: Int, clipHeight: Dp) {
    val project = editor.project
    val spans = unifiedSpans(project)
    val lanes = lanesOf(spans)
    Column(Modifier.background(Color(0xE61C1C21))) {
        (0 until rows).forEach { lane ->
            val items = spans.filter { lanes[it.id] == lane }
            val hidden = items.isNotEmpty() && items.all { it.hidden }
            Row(Modifier.height(LANE), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(28.dp, LANE).clickable {
                        // semua objek di baris ini disembunyikan atau ditampilkan bersama
                        val target = !hidden
                        items.filter { it.hidden != target }.forEach {
                            editor.toggleItemHidden(it.kind.overlay, it.itemId)
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye),
                        if (hidden) "Tampilkan objek baris ${lane + 1}" else "Sembunyikan objek baris ${lane + 1}",
                        Modifier.size(18.dp),
                        tint = if (hidden) Color(0xFF7A7A82) else Color.White,
                    )
                }
                items.forEach { item ->
                    Icon(
                        painterResource(item.kind.icon), item.kind.kindLabel,
                        Modifier.size(16.dp), tint = item.kind.color,
                    )
                }
            }
        }
        Spacer(Modifier.height(AREA_GAP))
        val hidden = Track.VIDEO in project.hidden
        Row(
            Modifier.height(clipHeight).background(VideoColor.copy(alpha = 0.16f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp, clipHeight).clickable { editor.toggleHidden(Track.VIDEO) }, contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye),
                    if (hidden) "Tampilkan video utama" else "Sembunyikan video utama",
                    Modifier.size(18.dp),
                    tint = if (hidden) Color(0xFF7A7A82) else Color.White,
                )
            }
            Icon(painterResource(R.drawable.ic_video), "video utama", Modifier.size(16.dp), tint = VideoColor)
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
