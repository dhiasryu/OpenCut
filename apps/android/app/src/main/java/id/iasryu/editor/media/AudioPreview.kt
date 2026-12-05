package id.iasryu.editor.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import id.iasryu.editor.domain.AudioItem
import kotlin.math.abs

private const val PREPARE_AHEAD_MS = 3000L

/**
 * Memutar audio tambahan saat pratinjau. Pemutar hanya dibuat untuk audio yang sedang
 * atau segera terdengar agar hemat memori.
 */
class AudioPreview(private val context: Context) {
    private class Voice(val uri: String, val player: ExoPlayer)

    private val voices = mutableMapOf<Long, Voice>()

    fun sync(audios: List<AudioItem>, positionMs: Long, videoMs: Long, playing: Boolean) {
        val near = audios.filter {
            positionMs >= it.startMs - PREPARE_AHEAD_MS && positionMs < it.endIn(videoMs)
        }
        // buang pemutar yang tidak diperlukan atau berkasnya sudah diganti
        val iterator = voices.iterator()
        while (iterator.hasNext()) {
            val (id, voice) = iterator.next()
            if (near.none { it.id == id && it.uri == voice.uri }) {
                voice.player.release()
                iterator.remove()
            }
        }
        near.forEach { audio ->
            val player = voices.getOrPut(audio.id) { Voice(audio.uri, create(audio)) }.player
            if (!playing || positionMs < audio.startMs) {
                if (player.playWhenReady) player.pause()
                return@forEach
            }
            val target = audio.offsetMs + (positionMs - audio.startMs)
            // Lompat hanya saat mulai memutar atau melenceng jauh. Saat masih memuat,
            // jangan melompat lagi karena itu membuat suara patah-patah.
            if (!player.playWhenReady) {
                if (abs(player.currentPosition - target) > 100) player.seekTo(target)
                player.play()
            } else if (player.playbackState == Player.STATE_READY && abs(player.currentPosition - target) > 1000) {
                player.seekTo(target)
            }
            val gain = audio.gainAt(positionMs, videoMs)
            if (abs(player.volume - gain) > 0.02f) player.volume = gain
        }
    }

    private fun create(audio: AudioItem) = ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(Uri.parse(audio.uri)))
        seekTo(audio.offsetMs)
        prepare()
    }

    fun pause() {
        voices.values.forEach { it.player.pause() }
    }

    fun release() {
        voices.values.forEach { it.player.release() }
        voices.clear()
    }
}
