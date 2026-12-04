package id.iasryu.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.MIN_CLIP_MS
import id.iasryu.editor.domain.Music

fun readClips(context: Context, uris: List<Uri>): List<Clip> = uris.mapNotNull { uri ->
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

fun readMusic(context: Context, uri: Uri): Music? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        if (ms != null && ms >= MIN_CLIP_MS) Music(uri.toString(), ms) else null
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
