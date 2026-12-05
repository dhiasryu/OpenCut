package id.iasryu.editor.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class MediaEntry(val uri: Uri, val isVideo: Boolean, val durationMs: Long)

/** Daftar video dan foto di perangkat yang boleh dibaca, terbaru lebih dulu. */
fun queryMedia(context: Context): List<MediaEntry> {
    val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    val columns = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.DURATION,
    )
    val image = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
    val video = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
    val result = mutableListOf<MediaEntry>()
    context.contentResolver.query(
        files,
        columns,
        "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN ($image, $video)",
        null,
        "${MediaStore.Files.FileColumns.DATE_ADDED} DESC",
    )?.use { cursor ->
        while (cursor.moveToNext()) {
            val isVideo = cursor.getInt(1) == video
            val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            result += MediaEntry(ContentUris.withAppendedId(base, cursor.getLong(0)), isVideo, cursor.getLong(2))
        }
    }
    return result
}
