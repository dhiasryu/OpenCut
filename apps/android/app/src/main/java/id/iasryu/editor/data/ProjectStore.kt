package id.iasryu.editor.data

import android.util.AtomicFile
import java.io.File

/** Satu berkas JSON per proyek di penyimpanan privat aplikasi. */
class ProjectStore(private val folder: File) {
    private fun file(id: String) = AtomicFile(File(folder, "$id.json"))

    fun list(): List<SavedProject> = folder.listFiles { f -> f.name.endsWith(".json") }
        .orEmpty()
        // berkas rusak dilewati, tidak dihapus
        .mapNotNull { f -> runCatching { ProjectCodec.decode(AtomicFile(f).readFully().decodeToString()) }.getOrNull() }
        .sortedByDescending { it.updatedAt }

    fun save(saved: SavedProject) {
        folder.mkdirs()
        val target = file(saved.id)
        val stream = target.startWrite()
        try {
            stream.write(ProjectCodec.encode(saved).encodeToByteArray())
            target.finishWrite(stream)
        } catch (e: Exception) {
            target.failWrite(stream)
            throw e
        }
    }

    fun delete(id: String) = file(id).delete()
}
