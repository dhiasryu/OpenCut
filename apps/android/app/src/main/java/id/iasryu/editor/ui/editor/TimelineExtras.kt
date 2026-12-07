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
import id.iasryu.editor.domain.overlayLanes

/**
 * Kolom ikon yang menetap di kiri.
 * Satu baris per objek (bukan per jenis), berisi ikon mata dan ikon jenis objek di baris itu.
 * Di bawahnya baris latar yang tidak bisa dipindah.
 */
@Composable
internal fun Gutter(editor: EditorViewModel, rows: Int) {
    val project = editor.project
    val spans = unifiedSpans(project)
    val lanes = project.overlayLanes()
    Column(Modifier.background(Color(0xE61C1C21))) {
        (0 until rows).forEach { lane ->
            val item = spans.firstOrNull { lanes[it.id] == lane }
            Row(Modifier.height(LANE), verticalAlignment = Alignment.CenterVertically) {
                if (item == null) {
                    Spacer(Modifier.size(28.dp, LANE))
                } else {
                    val hidden = item.hidden
                    Box(
                        Modifier.size(28.dp, LANE).clickable {
                            editor.toggleItemHidden(item.kind.overlay, item.itemId)
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye),
                            if (hidden) "Tampilkan ${item.kind.kindLabel} baris ${lane + 1}"
                            else "Sembunyikan ${item.kind.kindLabel} baris ${lane + 1}",
                            Modifier.size(18.dp),
                            tint = if (hidden) Color(0xFF7A7A82) else Color.White,
                        )
                    }
                    Icon(
                        painterResource(item.kind.icon), item.kind.kindLabel,
                        Modifier.size(16.dp), tint = item.kind.color,
                    )
                }
            }
        }
        Spacer(Modifier.height(AREA_GAP))
        // baris latar: menetap di paling bawah dan tidak bisa dipindah
        val background = project.background
        Row(
            Modifier.height(LANE).clickable { editor.toggleTool(Tool.BACKGROUND) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(28.dp, LANE))
            Icon(
                painterResource(R.drawable.ic_background), "latar", Modifier.size(16.dp),
                tint = if (background.hasImage) Color.White else Color(0xFFB9B9C2),
            )
        }
    }
}

@Composable
internal fun LockBadge(modifier: Modifier) {
    Box(modifier.padding(2.dp).background(Color(0xB3000000), RoundedCornerShape(3.dp)).padding(2.dp)) {
        Icon(painterResource(R.drawable.ic_lock), "Terkunci", Modifier.size(10.dp), tint = Color.White)
    }
}
