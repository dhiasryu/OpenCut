package id.iasryu.editor.ui.editor

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.snapshotFlow
import id.iasryu.editor.data.ProjectStore
import id.iasryu.editor.data.SavedProject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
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
import id.iasryu.editor.domain.SettingGroup
import id.iasryu.editor.domain.Transition
import id.iasryu.editor.media.load
import id.iasryu.editor.media.readClips
import id.iasryu.editor.media.readMusic
import id.iasryu.editor.media.seekToTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

enum class Screen { HOME, GALLERY, EDITOR, EXPORT }

/** Pemilik keadaan proyek dan pemutar video. */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    // klip berikutnya disiapkan lebih awal agar perpindahan tidak tersendat
    val player = ExoPlayer.Builder(application).build().apply {
        preloadConfiguration = ExoPlayer.PreloadConfiguration(5_000_000L)
    }
    private val musicPlayer = ExoPlayer.Builder(application).build()

    var project by mutableStateOf(Project())
        private set
    /** Bertambah setiap kali posisi dipindahkan, agar jam pratinjau menyelaraskan diri. */
    var seekCount = 0
        private set
    var screen by mutableStateOf(Screen.HOME)
        private set
    var message by mutableStateOf("")
        private set

    private val store = ProjectStore(File(application.filesDir, "projects"))
    var saved by mutableStateOf(store.list())
        private set
    private var projectId = ""
    private var projectName = ""
    private var lastSaved = Project()

    /** Proyek yang berkasnya ada yang hilang, menunggu keputusan pengguna. */
    var incomplete by mutableStateOf<Pair<SavedProject, Int>?>(null)
        private set

    init {
        // simpan otomatis sesaat setelah perubahan berhenti
        viewModelScope.launch {
            snapshotFlow { project }.collectLatest {
                delay(600)
                save()
            }
        }
    }

    fun save() {
        val current = project.copy(selected = 0)
        if (projectId.isEmpty() || current.clips.isEmpty() || current == lastSaved) return
        runCatching { store.save(SavedProject(projectId, projectName, System.currentTimeMillis(), current)) }
            .onSuccess {
                lastSaved = current
                saved = store.list()
            }
            .onFailure { message = "Gagal menyimpan proyek" }
    }

    fun openProject(item: SavedProject) {
        viewModelScope.launch {
            val missing = withContext(Dispatchers.IO) {
                val uris = item.project.clips.map { it.uri } + listOfNotNull(item.project.music?.uri)
                uris.distinct().filterNot { readable(it) }.toSet()
            }
            if (missing.isEmpty()) {
                show(item)
                return@launch
            }
            val usable = item.project.copy(
                clips = item.project.clips.filterNot { it.uri in missing },
                music = item.project.music?.takeUnless { it.uri in missing },
            )
            if (usable.clips.isEmpty()) {
                message = "Berkas sumber proyek ini tidak ditemukan atau izinnya dicabut"
            } else {
                incomplete = item.copy(project = usable) to missing.size
            }
        }
    }

    /** Membuka proyek tanpa berkas yang hilang, sebagai salinan agar aslinya aman. */
    fun openIncomplete() {
        val item = incomplete?.first ?: return
        incomplete = null
        show(item.copy(id = UUID.randomUUID().toString(), name = item.name + " (salinan)"))
        lastSaved = Project()
        save()
    }

    fun dismissIncomplete() { incomplete = null }

    private fun readable(uri: String) = runCatching {
        getApplication<Application>().contentResolver.openAssetFileDescriptor(Uri.parse(uri), "r")!!.close()
    }.isSuccess

    private fun show(item: SavedProject) {
        message = ""
        updateMusic(null)
        projectId = item.id
        projectName = item.name
        lastSaved = item.project
        reload(item.project)
        item.project.music?.let { loadMusic(Uri.parse(it.uri)) }
        screen = Screen.EDITOR
    }

    fun duplicate(item: SavedProject) {
        store.save(
            item.copy(
                id = UUID.randomUUID().toString(),
                name = item.name + " (salinan)",
                updatedAt = System.currentTimeMillis(),
            )
        )
        saved = store.list()
    }

    fun delete(item: SavedProject) {
        store.delete(item.id)
        if (item.id == projectId) projectId = ""
        saved = store.list()
    }

    /** Meminta izin baca yang tetap berlaku setelah aplikasi ditutup. */
    private fun keepAccess(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun loadMusic(uri: Uri) {
        musicPlayer.setMediaItem(MediaItem.fromUri(uri))
        musicPlayer.prepare()
    }

    /** true bila galeri dibuka untuk membuat proyek baru. */
    var picksNewProject = true
        private set

    fun openGallery(newProject: Boolean) {
        picksNewProject = newProject
        message = ""
        open(Screen.GALLERY)
    }

    fun closeGallery() = open(if (picksNewProject) Screen.HOME else Screen.EDITOR)

    fun open(target: Screen) {
        pause()
        save()
        screen = target
    }

    fun pause() {
        player.pause()
        musicPlayer.pause()
    }

    fun addMusic(uri: Uri) {
        keepAccess(uri)
        viewModelScope.launch {
            val music = withContext(Dispatchers.IO) { readMusic(getApplication(), uri) } ?: return@launch
            project = project.copy(music = music)
            loadMusic(uri)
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
        val volume = project.clips.getOrNull(player.currentMediaItemIndex)?.volume ?: 1f
        if (player.volume != volume) player.volume = volume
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
        uris.forEach { keepAccess(it) }
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) { readClips(getApplication(), uris) }
            if (added.isEmpty()) {
                message = "Berkas tidak bisa dibaca"
                return@launch
            }
            message = ""
            if (newProject) {
                save()
                updateMusic(null)
                projectId = UUID.randomUUID().toString()
                projectName = "Proyek " + SimpleDateFormat("d MMM, HH:mm", Locale("id")).format(Date())
                lastSaved = Project()
            }
            val base = if (newProject) Project() else project
            reload(base.append(added))
            screen = Screen.EDITOR
        }
    }

    private fun reload(next: Project) {
        project = next
        seekCount++
        player.load(getApplication(), next, next.offsetOf(next.selectedIndex))
    }

    fun split(positionMs: Long) = reload(project.split(positionMs))
    fun removeSelected() = reload(project.removeSelected())
    fun moveSelected(step: Int) = reload(project.moveSelected(step))

    fun trim(index: Int, startMs: Long, endMs: Long) {
        project = project.trim(index, startMs, endMs)
        seekCount++
        player.load(getApplication(), project, project.offsetOf(index))
    }

    fun select(index: Int, insideMs: Long) {
        project = project.copy(selected = index)
        seek(project.offsetOf(index) + insideMs)
    }

    fun seek(positionMs: Long) {
        seekCount++
        player.seekToTimeline(project, positionMs)
    }

    fun setRatio(ratio: AspectRatio) { project = project.copy(ratio = ratio) }
    // pengaturan di bawah hanya berlaku untuk klip terpilih
    fun setCrop(crop: Boolean) { project = project.updateSelected { it.copy(crop = crop) } }
    fun setText(text: String) { project = project.updateSelected { it.copy(text = text) } }
    fun setVideoVolume(volume: Float) { project = project.updateSelected { it.copy(volume = volume) } }

    fun setIntro(value: Transition) {
        project = project.updateSelected { it.copy(intro = value) }
        seek(project.offsetOf(project.selectedIndex))
        player.play()
    }

    fun setOutro(value: Transition) {
        project = project.updateSelected { it.copy(outro = value) }
        val index = project.selectedIndex
        seek(project.offsetOf(index) + (project.clips[index].lengthMs - 1500).coerceAtLeast(0L))
        player.play()
    }

    fun applyToAll(group: SettingGroup) { project = project.applySelectedToAll(group) }

    /** Klip terpilih mengikuti klip yang sedang berada di garis putar. */
    fun follow(index: Int) {
        if (index != project.selected && index in project.clips.indices) {
            project = project.copy(selected = index)
        }
    }

    override fun onCleared() {
        save()
        player.release()
        musicPlayer.release()
    }
}
