package id.iasryu.editor.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.SilenceMediaSource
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
@OptIn(UnstableApi::class)
fun ExoPlayer.load(context: Context, project: Project, positionMs: Long) {
    pause()
    val factory = DefaultMediaSourceFactory(context)
    setMediaSources(
        project.playbackClips().map { clip ->
            // Foto dan bingkai latar digambar oleh layar pratinjau. Pemutar cukup menjalankan
            // trek hening sepanjang durasinya agar waktu berjalan halus.
            if (clip.isImage) SilenceMediaSource(clip.lengthMs * 1000)
            else factory.createMediaSource(clip.toMediaItem())
        }
    )
    prepare()
    seekToTimeline(project, positionMs)
}

fun Player.seekToTimeline(project: Project, positionMs: Long) {
    if (project.totalMs <= 0L) return
    val (index, inside) = project.locate(positionMs)
    seekTo(index, inside)
}
