package id.iasryu.editor.media

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.Project

fun Clip.toMediaItem(): MediaItem = if (isImage) {
    // foto tidak punya durasi sendiri, jadi ditentukan di sini
    MediaItem.Builder()
        .setUri(Uri.parse(uri))
        .setMimeType(mime)
        .setImageDurationMs(lengthMs)
        .build()
} else MediaItem.Builder()
    .setUri(Uri.parse(uri))
    .setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
    )
    .build()

/** Memuat ulang daftar klip ke pemutar lalu pindah ke posisi tertentu. */
fun Player.load(project: Project, positionMs: Long) {
    pause()
    setMediaItems(project.clips.map { it.toMediaItem() })
    prepare()
    seekToTimeline(project, positionMs)
}

fun Player.seekToTimeline(project: Project, positionMs: Long) {
    if (project.clips.isEmpty()) return
    val (index, inside) = project.locate(positionMs)
    seekTo(index, inside)
}
