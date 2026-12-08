package id.iasryu.editor.ui.editor

/*
 * Bentuk baku tombol dan menu Ias Motion.
 *
 * Menu bar dan menu Tambah (+) menjadi contoh acuan: semua tombol memakai tinggi, sudut,
 * warna permukaan, garis, ikon, dan ukuran label yang sama, lalu berbagi lebar baris dengan
 * bobot. Menu baru cukup memakai konstanta dan komponen di berkas ini agar bentuknya seragam.
 * Aturan lengkapnya ada di PANDUAN.md.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tinggi tombol menu (menu bar, menu Tambah, dan baris panel pengaturan). */
internal val MenuButtonHeight = 62.dp

/** Lebar kolom tombol di samping kanan menu Tambah. */
internal val MenuSideWidth = 66.dp

/** Sudut membulat semua tombol menu. */
internal val MenuCorner = 14.dp

/** Garis tepi tombol menu. */
internal val MenuBorderColor = Color(0xFF3A3A42)

/** Warna tombol/label yang tidak bisa dipakai. */
internal val MenuDisabledColor = Color(0xFF66666E)

/** Ukuran ikon di dalam tombol menu. */
internal val MenuIconSize = 26.dp

/** Ukuran label di bawah ikon tombol menu. */
internal val MenuLabelSize = 11.sp

/** Versi rapat tombol menu untuk panel pengaturan yang memuat banyak pilihan. */
internal val MenuChipHeight = 38.dp

/** Tombol menu berlabel satu baris; bentuk dan warnanya sama dengan tombol menu bar. */
@Composable
internal fun MenuChip(
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.height(MenuChipHeight)
            .clip(RoundedCornerShape(MenuCorner))
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else SurfaceSoft,
            )
            .border(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary else MenuBorderColor,
                RoundedCornerShape(MenuCorner),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = MenuLabelSize,
            maxLines = 1,
            textAlign = TextAlign.Center,
            color = if (enabled) Color.White else MenuDisabledColor,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/** Tombol tutup ringkas: hanya huruf X dengan bentuk dan warna tombol menu lain. */
@Composable
internal fun MenuCloseButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(MenuChipHeight)
            .clip(RoundedCornerShape(MenuCorner))
            .background(SurfaceSoft)
            .border(1.dp, MenuBorderColor, RoundedCornerShape(MenuCorner))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("✕", fontSize = 15.sp, color = Color.White)
    }
}

/** Judul kecil di atas sekelompok tombol panel pengaturan. */
@Composable
internal fun MenuSectionTitle(label: String) {
    Text(label, fontSize = 11.sp, color = Color(0xFF8A8A92), fontWeight = FontWeight.Medium)
}
