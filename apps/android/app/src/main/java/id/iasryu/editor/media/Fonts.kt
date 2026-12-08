package id.iasryu.editor.media

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/**
 * Huruf yang ditemukan di penyimpanan ponsel: huruf sistem dan huruf yang ditambahkan pemilik.
 * [imported] menandai huruf hasil tombol Import (tersimpan di `files/fonts`).
 */
data class DeviceFont(val path: String, val label: String, val imported: Boolean = false)

/**
 * Huruf di luar huruf bawaan Compose.
 *
 * Huruf sistem dibaca dari folder font bawaan Android (tidak butuh izin), sedangkan huruf pilihan
 * pemilik disalin ke `files/fonts` lewat pemilih berkas sistem agar tetap bisa dipakai setelah
 * pemilih ditutup. Huruf yang terlalu besar dilewati supaya memori tidak habis saat pratinjau.
 */
object Fonts {
    private val typefaces = HashMap<String, Typeface?>()
    private var scanned: List<DeviceFont>? = null

    private val Extensions = setOf("ttf", "otf", "ttc")
    private const val MIN_BYTES = 1024L
    private const val MAX_BYTES = 6L * 1024 * 1024

    private val systemDirs = listOf(
        "/system/fonts", "/system/font", "/product/fonts", "/vendor/fonts", "/system_ext/fonts",
    )

    private fun userDir(context: Context) = File(context.filesDir, "fonts")

    /** Daftar huruf yang bisa dipakai. Hasil pemindaian disimpan agar tidak diulang tiap panel dibuka. */
    fun deviceFonts(context: Context, rescan: Boolean = false): List<DeviceFont> {
        if (!rescan) scanned?.let { return it }
        val user = userDir(context).absolutePath
        val dirs = systemDirs + user
        val found = LinkedHashMap<String, DeviceFont>()
        dirs.forEach { dir ->
            val imported = dir == user
            val files = runCatching { File(dir).listFiles() }.getOrNull() ?: return@forEach
            files.filter { file ->
                file.isFile && file.length() in MIN_BYTES..MAX_BYTES &&
                    file.name.substringAfterLast('.', "").lowercase() in Extensions
            }.forEach { file ->
                val path = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                found.getOrPut(path) { DeviceFont(path, label(file.name), imported) }
            }
        }
        val list = found.values.sortedBy { it.label.lowercase() }
        scanned = list
        return list
    }

    /** Huruf uji coba dari penyimpanan ponsel. Tidak pernah null: berisi keluarga bawaan bila gagal. */
    fun typeface(path: String): Typeface? {
        if (typefaces.containsKey(path)) return typefaces[path]
        val loaded = runCatching { Typeface.createFromFile(path) }.getOrNull()
        typefaces[path] = loaded
        return loaded
    }

    /**
     * Menyalin huruf pilihan pemilik ke penyimpanan aplikasi. Mengembalikan path berkas salinan,
     * atau null bila berkas tidak bisa dibaca.
     */
    fun install(context: Context, uri: Uri): String? {
        val dir = userDir(context).apply { mkdirs() }
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull() ?: "huruf-${System.currentTimeMillis()}.ttf"
        val target = File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            typefaces.remove(target.absolutePath)
            scanned = null
            target.absolutePath
        }.getOrNull()
    }

    /** Nama berkas huruf dirapikan agar mudah dibaca, tanpa akhiran dan pemisah. */
    private fun label(name: String) = name.substringBeforeLast('.').replace('-', ' ').replace('_', ' ')
}
