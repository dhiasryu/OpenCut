package id.iasryu.editor.ui.editor

/*
 * Pemilih huruf untuk panel Edit Teks.
 *
 * Area huruf berupa satu tombol panjang; menekannya membuka menu huruf berisi huruf bawaan
 * aplikasi (Sans, Serif, Mono, Cursive) dan huruf yang terdeteksi di penyimpanan ponsel.
 * Bentuk tombol dan barisnya mengikuti MenuTheme.kt.
 */

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.media.DeviceFont
import id.iasryu.editor.media.Fonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Huruf Compose untuk pilihan teks: berkas dari penyimpanan bila ada, selain itu keluarga bawaan. */
internal fun fontFamilyOf(font: TextFont, path: String? = null): FontFamily {
    if (path != null) {
        val typeface = Fonts.typeface(path)
        if (typeface != null) return FontFamily(typeface)
    }
    return when (font) {
        TextFont.SANS -> FontFamily.SansSerif
        TextFont.SERIF -> FontFamily.Serif
        TextFont.MONO -> FontFamily.Monospace
        TextFont.CURSIVE -> FontFamily.Cursive
    }
}

/** Nama huruf yang sedang dipakai, untuk ditulis di tombol panjang. */
internal fun fontLabelOf(item: TextItem): String =
    item.fontPath?.substringAfterLast('/')?.substringBeforeLast('.') ?: item.font.label

/**
 * Bagian "Huruf" pada panel Edit Teks: satu tombol selebar panel yang membuka menu huruf.
 * [onFont] dipakai untuk huruf bawaan, [onPath] untuk huruf dari penyimpanan ponsel.
 */
@Composable
internal fun FontSection(item: TextItem, onFont: (TextFont) -> Unit, onPath: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    MenuSectionTitle("Huruf")
    Spacer(Modifier.height(4.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(MenuCorner))
            .background(SurfaceSoft)
            .border(1.dp, MenuBorderColor, RoundedCornerShape(MenuCorner))
            .clickable { open = true }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            fontLabelOf(item),
            Modifier.weight(1f),
            fontFamily = fontFamilyOf(item.font, item.fontPath),
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = Color.White,
        )
        Text("Pilih", fontSize = MenuLabelSize, color = Color(0xFF8A8A92))
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 16.sp, color = Color(0xFF8A8A92))
    }
    if (open) {
        FontPickerDialog(
            item = item,
            onDismiss = { open = false },
            onPickApp = { font -> open = false; onFont(font) },
            onPickFile = { path -> open = false; onPath(path) },
        )
    }
}

/**
 * Menu huruf: kelompok Import (huruf yang ditambahkan pemilik) di paling atas, lalu huruf bawaan
 * aplikasi, lalu huruf lain yang terdeteksi di penyimpanan ponsel. Tombol Import di samping tombol
 * tutup menerima satu berkas huruf atau arsip .zip yang seluruh hurufnya ikut diekstrak.
 */
@Composable
private fun FontPickerDialog(
    item: TextItem,
    onDismiss: () -> Unit,
    onPickApp: (TextFont) -> Unit,
    onPickFile: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fonts by remember { mutableStateOf(emptyList<DeviceFont>()) }
    var note by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<DeviceFont?>(null) }
    // pemindaian folder huruf dibaca di luar thread utama agar menu tidak tersendat
    LaunchedEffect(Unit) {
        fonts = withContext(Dispatchers.IO) { Fonts.deviceFonts(context) }
    }
    // satu berkas huruf langsung dipakai; arsip .zip hanya menambah koleksi lalu bisa dipilih
    val addFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) { Fonts.install(context, uri) }
            fonts = withContext(Dispatchers.IO) { Fonts.deviceFonts(context, rescan = true) }
            when {
                result.paths.isEmpty() && result.duplicates > 0 ->
                    note = "Huruf itu sudah ada di koleksi, tidak ditambahkan lagi"
                result.paths.isEmpty() -> note = "Tidak ada huruf yang bisa dibaca dari berkas itu"
                result.paths.size == 1 && result.duplicates == 0 -> onPickFile(result.paths.first())
                result.duplicates > 0 ->
                    note = "${result.paths.size} huruf ditambahkan, ${result.duplicates} sudah ada"
                else -> note = "${result.paths.size} huruf ditambahkan dari arsip"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(PanelColor)
                .border(1.dp, MenuBorderColor, RoundedCornerShape(18.dp))
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Pilih huruf", Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                MenuChip("Import", modifier = Modifier.width(72.dp)) {
                    note = ""
                    runCatching {
                        addFont.launch(
                            arrayOf(
                                "font/*", "application/zip", "application/x-zip-compressed",
                                "application/octet-stream",
                            ),
                        )
                    }.onFailure { note = "Pemilih berkas tidak tersedia" }
                }
                MenuCloseButton { onDismiss() }
            }
            if (note.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(note, fontSize = 12.sp, color = Color(0xFFFF8A80))
            }
            Spacer(Modifier.height(8.dp))
            val imported = fonts.filter { it.imported }
            val device = fonts.filterNot { it.imported }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (imported.isNotEmpty()) {
                    item { MenuSectionTitle("Import") }
                    item {
                        Text(
                            "Tekan lama sebuah huruf untuk menghapusnya dari koleksi.",
                            fontSize = 11.sp,
                            color = Color(0xFF8A8A92),
                        )
                    }
                    items(imported, key = { it.path }) { font ->
                        FontRow(
                            label = font.label,
                            family = fontFamilyOf(item.font, font.path),
                            active = item.fontPath == font.path,
                            onClick = { onPickFile(font.path) },
                            onLongClick = { pending = font },
                        )
                    }
                    item { Spacer(Modifier.height(6.dp)) }
                }
                item { MenuSectionTitle("Bawaan aplikasi") }
                items(TextFont.entries) { font ->
                    FontRow(
                        label = font.label,
                        family = fontFamilyOf(font),
                        active = item.fontPath == null && item.font == font,
                        onClick = { onPickApp(font) },
                    )
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    MenuSectionTitle("Penyimpanan ponsel (${device.size})")
                }
                if (device.isEmpty()) {
                    item {
                        Text(
                            "Belum ada huruf lain terdeteksi. Tambahkan berkas .ttf, .otf, atau .zip lewat tombol Import.",
                            fontSize = 12.sp,
                            color = Color(0xFF8A8A92),
                        )
                    }
                }
                items(device, key = { it.path }) { font ->
                    FontRow(
                        label = font.label,
                        family = fontFamilyOf(item.font, font.path),
                        active = item.fontPath == font.path,
                        onClick = { onPickFile(font.path) },
                    )
                }
            }
        }
    }
    pending?.let { font ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Hapus huruf?") },
            text = { Text("\"${font.label}\" akan dihapus dari koleksi Import.") },
            confirmButton = {
                TextButton({
                    scope.launch {
                        val removed = withContext(Dispatchers.IO) { Fonts.remove(context, font.path) }
                        fonts = withContext(Dispatchers.IO) { Fonts.deviceFonts(context, rescan = true) }
                        pending = null
                        note = if (removed) "Huruf \"${font.label}\" dihapus" else "Huruf itu tidak bisa dihapus"
                        // teks yang sedang memakai huruf ini kembali ke huruf bawaan
                        if (removed && item.fontPath == font.path) onPickApp(item.font)
                    }
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ pending = null }) { Text("Batal") } },
        )
    }
}

/** Satu baris huruf: namanya ditulis dengan huruf itu sendiri agar mudah dibandingkan. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FontRow(
    label: String,
    family: FontFamily,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(MenuCorner))
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else SurfaceSoft)
            .border(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary else MenuBorderColor,
                RoundedCornerShape(MenuCorner),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                fontFamily = family,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color.White,
            )
            Text(
                "Contoh Ias Motion 123",
                fontFamily = family,
                fontSize = 11.sp,
                maxLines = 1,
                color = Color(0xFF8A8A92),
            )
        }
        if (active) Text("✓", color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
    }
}
