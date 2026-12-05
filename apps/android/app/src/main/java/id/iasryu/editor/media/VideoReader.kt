package id.iasryu.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import id.iasryu.editor.domain.IMAGE_DEFAULT_MS
import id.iasryu.editor.domain.IMAGE_MAX_MS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.MIN_CLIP_MS

fun readClips(context: Context, uris: List<Uri>): List<Clip> = uris.mapNotNull { uri ->
    val mime = context.contentResolver.getType(uri).orEmpty()
    if (mime.startsWith("image/")) {
        return@mapNotNull Clip(uri.toString(), IMAGE_MAX_MS, 0L, IMAGE_DEFAULT_MS, isImage = true, mime = mime)
    }
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        if (ms != null && ms >= MIN_CLIP_MS) Clip(uri.toString(), ms, 0L, ms) else null
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

/** Gambar ukuran kecil atau sedang; null bila berkas tidak bisa dibaca. */
fun loadPicture(context: Context, uri: Uri, size: Int): Bitmap? =
    runCatching { context.contentResolver.loadThumbnail(uri, Size(size, size), null) }.getOrNull()

// foto pratinjau disimpan agar tidak dimuat ulang tepat saat gilirannya tampil
private val previewCache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}

fun cachedPreview(uri: String): Bitmap? = previewCache.get(uri)

suspend fun loadPreview(context: Context, uri: String): Bitmap? = previewCache.get(uri)
    ?: withContext(Dispatchers.IO) { loadPicture(context, Uri.parse(uri), 1080) }
        ?.also { previewCache.put(uri, it) }

/** Lama berkas audio dalam milidetik, atau null bila tidak bisa dipakai. */
fun readAudioDuration(context: Context, uri: Uri): Long? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?.takeIf { it >= MIN_CLIP_MS }
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

// satu per satu agar decoder tidak berebut dengan pemutar, hasilnya disimpan
private val thumbnailLock = Mutex()
private val thumbnailCache = LruCache<String, List<Bitmap>>(40)

suspend fun loadThumbnails(context: Context, clip: Clip): List<Bitmap> {
    val key = "${clip.uri}:${clip.startMs}:${clip.endMs}"
    return thumbnailLock.withLock {
        thumbnailCache.get(key) ?: withContext(Dispatchers.IO) { readThumbnails(context, clip) }
            .also { thumbnailCache.put(key, it) }
    }
}

private fun readThumbnails(context: Context, clip: Clip): List<Bitmap> {
    if (clip.isImage) {
        val picture = loadPicture(context, Uri.parse(clip.uri), 96) ?: return emptyList()
        return List((clip.lengthMs / 1000).toInt().coerceIn(1, 10)) { picture }
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(clip.uri))
        val count = (clip.lengthMs / 1000).toInt().coerceIn(1, 10)
        (0 until count).mapNotNull {
            retriever.getScaledFrameAtTime(
                (clip.startMs + clip.lengthMs * it / count) * 1000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                96, 96,
            )
        }
    } catch (e: RuntimeException) {
        emptyList()
    } finally {
        retriever.release()
    }
}
