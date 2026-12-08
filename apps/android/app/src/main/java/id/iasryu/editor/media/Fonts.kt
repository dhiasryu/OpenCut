package id.iasryu.editor.media

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Huruf yang ditemukan di penyimpanan ponsel: huruf sistem dan huruf yang ditambahkan pemilik.
 * [imported] menandai huruf hasil tombol Import (tersimpan di `files/fonts`).
 */
data class DeviceFont(val path: String, val label: String, val imported: Boolean = false)

/**
 * Hasil impor huruf: path yang benar-benar tersimpan, jumlah huruf kembar yang ditolak
 * ([duplicates]), dan jumlah berkas yang gagal dibaca atau di luar batas ([rejected]).
 */
data class ImportResult(
    val paths: List<String> = emptyList(),
    val duplicates: Int = 0,
    val rejected: Int = 0,
)

/**
 * Huruf di luar huruf bawaan Compose.
 *
 * Huruf sistem dibaca dari folder font bawaan Android (tidak butuh izin), sedangkan huruf pilihan
 * pemilik disalin ke `files/fonts` lewat pemilih berkas sistem agar tetap bisa dipakai setelah
 * pemilih ditutup. Berkas .zip diekstrak dan semua huruf di dalamnya ikut dikumpulkan. Huruf yang
 * terlalu besar dilewati supaya memori tidak habis saat pratinjau.
 */
object Fonts {
    private val typefaces = HashMap<String, Typeface?>()
    private val digests = HashMap<String, String?>()
    private var scanned: List<DeviceFont>? = null

    private val Extensions = setOf("ttf", "otf", "ttc")
    private const val MIN_BYTES = 1024L
    private const val MAX_BYTES = 6L * 1024 * 1024

    /** Batas isi arsip .zip: jumlah huruf dan ukuran total agar penyimpanan tidak penuh. */
    private const val MAX_ARCHIVE_FONTS = 40
    private const val MAX_ARCHIVE_BYTES = 32L * 1024 * 1024

    private val zipTypes = setOf(
        "application/zip", "application/x-zip-compressed", "application/x-zip", "multipart/x-zip",
    )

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
     * Menyalin huruf pilihan pemilik ke penyimpanan aplikasi. Bila berkasnya arsip .zip, semua
     * huruf di dalamnya diekstrak lebih dulu (hanya nama berkasnya, tanpa folder arsip).
     * Huruf yang isinya sama dengan huruf yang sudah ada (termasuk kembar di dalam satu arsip)
     * dilewati agar koleksi Import tidak berisi salinan kembar.
     */
    fun install(context: Context, uri: Uri): ImportResult {
        val name = displayName(context, uri) ?: "huruf-${System.currentTimeMillis()}.ttf"
        val type = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val archive = name.substringAfterLast('.', "").equals("zip", ignoreCase = true) ||
            (type != null && type in zipTypes)
        val into = Collect(existingDigests(context))
        if (archive) {
            extractArchive(context, uri, into)
        } else {
            val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            if (input == null) into.rejected++ else input.use { save(context, it, name, MAX_BYTES, into) }
        }
        if (into.paths.isNotEmpty()) {
            into.paths.forEach { typefaces.remove(it) }
            scanned = null
        }
        return into.result()
    }

    /** Menghapus huruf hasil impor; hanya berkas di dalam `files/fonts` yang boleh dihapus. */
    fun remove(context: Context, path: String): Boolean {
        val dir = runCatching { userDir(context).canonicalPath }.getOrNull() ?: return false
        val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return false
        if (file.parentFile?.canonicalPath != dir || !file.isFile) return false
        val deleted = runCatching { file.delete() }.getOrDefault(false)
        if (deleted) {
            typefaces.remove(path)
            typefaces.remove(file.absolutePath)
            digests.remove(path)
            digests.remove(file.absolutePath)
            scanned = null
        }
        return deleted
    }

    /** Nama tampilan berkas dari pemilih sistem, dipakai untuk mengenali jenis dan nama salinan. */
    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    private fun isFontName(name: String) = name.substringAfterLast('.', "").lowercase() in Extensions

    /** Sidik isi (SHA-256) semua huruf yang sudah tampil, dipakai untuk menolak impor kembar. */
    private fun existingDigests(context: Context): MutableSet<String> {
        val known = HashSet<String>()
        deviceFonts(context).forEach { font -> digestOf(font.path)?.let { known += it } }
        return known
    }

    /** Sidik isi satu berkas huruf; hasilnya disimpan agar berkas yang sama tidak dibaca ulang. */
    private fun digestOf(path: String): String? {
        if (digests.containsKey(path)) return digests[path]
        val value = runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            File(path).inputStream().use { stream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    md.update(buffer, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
        digests[path] = value
        return value
    }

    /** Nama berkas dibersihkan dan dibuat unik agar huruf dari arsip tidak saling menimpa. */
    private fun targetFile(context: Context, name: String): File {
        val dir = userDir(context).apply { mkdirs() }
        val base = name.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "huruf" }
        val ext = name.substringAfterLast('.', "").lowercase()
        var file = File(dir, "$base.$ext")
        var index = 2
        while (file.exists()) file = File(dir, "$base-$index.$ext").also { index++ }
        return file
    }

    /** Penampung hasil impor: sidik huruf yang sudah ada, path tersimpan, dan yang dilewati. */
    private class Collect(val known: MutableSet<String>) {
        val paths = ArrayList<String>()
        var duplicates = 0
        var rejected = 0

        fun result() = ImportResult(paths.toList(), duplicates, rejected)
    }

    /**
     * Menyimpan satu aliran huruf ke berkas baru. Berkas yang isinya sama dengan huruf yang sudah
     * ada dihapus lagi supaya koleksi tidak berisi salinan kembar. Mengembalikan bita tersimpan.
     */
    private fun save(context: Context, input: InputStream, name: String, limit: Long, into: Collect): Long {
        val target = targetFile(context, name)
        val copied = runCatching {
            target.outputStream().use { sink -> copyLimited(input, sink, limit) }
        }.getOrDefault(false)
        if (!copied) {
            discard(target)
            into.rejected++
            return 0L
        }
        val digest = digestOf(target.absolutePath)
        if (digest != null && !into.known.add(digest)) {
            discard(target)
            into.duplicates++
            return 0L
        }
        into.paths += target.absolutePath
        return target.length()
    }

    /** Menghapus berkas yang batal dipakai beserta sidik isinya agar tidak menyesatkan impor berikutnya. */
    private fun discard(target: File) {
        target.delete()
        digests.remove(target.absolutePath)
    }

    /** Membaca arsip .zip dan menyimpan semua huruf di dalamnya; folder di arsip diabaikan. */
    private fun extractArchive(context: Context, uri: Uri, into: Collect) {
        var total = 0L
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        if (input == null) {
            into.rejected++
            return
        }
        runCatching {
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && into.paths.size < MAX_ARCHIVE_FONTS) {
                    val entryName = entry.name
                    val usable = !entry.isDirectory && isFontName(entryName) &&
                        !entryName.startsWith("__MACOSX") && total < MAX_ARCHIVE_BYTES
                    if (usable) {
                        val room = minOf(MAX_BYTES, MAX_ARCHIVE_BYTES - total)
                        total += save(context, zip, entryName.substringAfterLast('/'), room, into)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
    }

    /** Menyalin aliran sampai [limit] bita; false bila terlalu besar atau terlalu kecil. */
    private fun copyLimited(input: InputStream, output: OutputStream, limit: Long): Boolean {
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) return false
            output.write(buffer, 0, read)
        }
        return total >= MIN_BYTES
    }

    /** Nama berkas huruf dirapikan agar mudah dibaca, tanpa akhiran dan pemisah. */
    private fun label(name: String) = name.substringBeforeLast('.').replace('-', ' ').replace('_', ' ')
}
