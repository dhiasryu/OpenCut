package id.iasryu.editor.ui.editor

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Music
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Transition
import id.iasryu.editor.media.load
import id.iasryu.editor.media.readClips
import id.iasryu.editor.media.readMusic
import id.iasryu.editor.media.seekToTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

enum class Screen { HOME, EDITOR, EXPORT }

/** Pemilik keadaan proyek dan pemutar video. */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    val player = ExoPlayer.Builder(application).build()
    private val musicPlayer = ExoPlayer.Builder(application).build()

    var project by mutableStateOf(Project())
        private set
    var screen by mutableStateOf(Screen.HOME)
        private set
    var message by mutableStateOf("")
        private set

    fun open(target: Screen) {
        pause()
        screen = target
    }

    fun pause() {
        player.pause()
        musicPlayer.pause()
    }

    fun addMusic(uri: Uri) {
        viewModelScope.launch {
            val music = withContext(Dispatchers.IO) { readMusic(getApplication(), uri) } ?: return@launch
            project = project.copy(music = music)
            musicPlayer.setMediaItem(MediaItem.fromUri(uri))
            musicPlayer.prepare()
        }
    }

    fun updateMusic(music: Music?) {
        project = project.copy(music = music)
        if (music == null) {
            musicPlayer.stop()
            musicPlayer.clearMediaItems()
        }
    }

    /** Menyelaraskan pemutar musik dengan posisi video saat pratinjau. */
    fun syncMusic(positionMs: Long) {
        player.volume = project.videoVolume
        val music = project.music ?: return
        val audible = player.isPlaying && positionMs < music.playMs(project.totalMs)
        if (!audible) {
            if (musicPlayer.playWhenReady) musicPlayer.pause()
            return
        }
        val target = music.startMs + positionMs
        // Lompat hanya saat mulai memutar atau melenceng jauh. Saat masih memuat,
        // jangan melompat lagi karena itu membuat suara patah-patah.
        if (!musicPlayer.playWhenReady) {
            musicPlayer.seekTo(target)
            musicPlayer.play()
        } else if (musicPlayer.playbackState == Player.STATE_READY &&
            abs(musicPlayer.currentPosition - target) > 1000
        ) {
            musicPlayer.seekTo(target)
        }
        val gain = music.gainAt(positionMs, project.totalMs)
        if (abs(musicPlayer.volume - gain) > 0.02f) musicPlayer.volume = gain
    }

    fun addVideos(uris: List<Uri>, newProject: Boolean) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) { readClips(getApplication(), uris) }
            if (added.isEmpty()) {
                message = "Video tidak bisa dibaca"
                return@launch
            }
            message = ""
            if (newProject) updateMusic(null)
            val base = if (newProject) Project() else project
            reload(base.append(added))
            screen = Screen.EDITOR
        }
    }

    private fun reload(next: Project) {
        project = next
        player.load(next, next.offsetOf(next.selectedIndex))
    }

    fun split(positionMs: Long) = reload(project.split(positionMs))
    fun removeSelected() = reload(project.removeSelected())
    fun moveSelected(step: Int) = reload(project.moveSelected(step))

    fun trim(index: Int, startMs: Long, endMs: Long) {
        project = project.trim(index, startMs, endMs)
        player.load(project, project.offsetOf(index))
    }

    fun select(index: Int, insideMs: Long) {
        project = project.copy(selected = index)
        player.seekToTimeline(project, project.offsetOf(index) + insideMs)
    }

    fun seek(positionMs: Long) = player.seekToTimeline(project, positionMs)

    fun setRatio(ratio: AspectRatio) { project = project.copy(ratio = ratio) }
    fun setCrop(crop: Boolean) { project = project.copy(crop = crop) }
    fun setText(text: String) { project = project.copy(text = text) }
    fun setIntro(value: Transition) {
        project = project.copy(intro = value)
        player.seekToTimeline(project, 0L)
        player.play()
    }

    fun setOutro(value: Transition) {
        project = project.copy(outro = value)
        player.seekToTimeline(project, (project.totalMs - 1500).coerceAtLeast(0L))
        player.play()
    }

    fun setVideoVolume(volume: Float) { project = project.copy(videoVolume = volume) }

    override fun onCleared() {
        player.release()
        musicPlayer.release()
    }
}
