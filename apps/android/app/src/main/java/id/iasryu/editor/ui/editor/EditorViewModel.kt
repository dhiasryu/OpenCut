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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.History
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.OverlayKind
import id.iasryu.editor.domain.setOverlayLane
import id.iasryu.editor.domain.toggleAudioHidden
import id.iasryu.editor.domain.toggleImageHidden
import id.iasryu.editor.domain.toggleOverlayHidden
import id.iasryu.editor.domain.toggleTextHidden
import id.iasryu.editor.domain.toggleVideoOverlayHidden
import id.iasryu.editor.domain.audio
import id.iasryu.editor.domain.audibleAudios
import id.iasryu.editor.domain.clipVolume
import id.iasryu.editor.domain.toggleClipHidden
import id.iasryu.editor.domain.insert
import id.iasryu.editor.domain.replaceClip
import id.iasryu.editor.domain.setBoundary
import id.iasryu.editor.domain.toggleAudioLock
import id.iasryu.editor.domain.toggleClipLock
import id.iasryu.editor.domain.toggleHidden
import id.iasryu.editor.domain.toggleTextLock
import id.iasryu.editor.domain.addAudio
import id.iasryu.editor.domain.duplicateAudio
import id.iasryu.editor.domain.moveAudio
import id.iasryu.editor.domain.removeAudio
import id.iasryu.editor.domain.replaceAudio
import id.iasryu.editor.domain.setAudioEnd
import id.iasryu.editor.domain.setAudioOffset
import id.iasryu.editor.domain.setAudioStart
import id.iasryu.editor.domain.splitAudio
import id.iasryu.editor.domain.updateAudio
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.addText
import id.iasryu.editor.domain.duplicateText
import id.iasryu.editor.domain.moveText
import id.iasryu.editor.domain.removeText
import id.iasryu.editor.domain.setTextEnd
import id.iasryu.editor.domain.setTextStart
import id.iasryu.editor.domain.splitText
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.updateText
import id.iasryu.editor.domain.addImage
import id.iasryu.editor.domain.addVideo
import id.iasryu.editor.domain.duplicateImage
import id.iasryu.editor.domain.duplicateVideo
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.moveImage
import id.iasryu.editor.domain.moveVideo
import id.iasryu.editor.domain.video
import id.iasryu.editor.domain.removeImage
import id.iasryu.editor.domain.removeVideo
import id.iasryu.editor.domain.replaceImage
import id.iasryu.editor.domain.replaceVideo
import id.iasryu.editor.domain.setImageEnd
import id.iasryu.editor.domain.setImageStart
import id.iasryu.editor.domain.setVideoEnd
import id.iasryu.editor.domain.setVideoOffset
import id.iasryu.editor.domain.setVideoStart
import id.iasryu.editor.domain.splitImage
import id.iasryu.editor.domain.splitVideo
import id.iasryu.editor.domain.toggleImageLock
import id.iasryu.editor.domain.toggleVideoOverlayLock
import id.iasryu.editor.domain.updateImage
import id.iasryu.editor.domain.updateVideo
import id.iasryu.editor.domain.Transition
import id.iasryu.editor.media.load
import id.iasryu.editor.media.readClips
import id.iasryu.editor.media.AudioPreview
import id.iasryu.editor.media.readAudioDuration
import id.iasryu.editor.media.seekToTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, GALLERY, EDITOR, EXPORT }

/** Item yang sedang dipilih; menentukan isi menu bawah. */
enum class Selection { NONE, CLIP, TEXT, AUDIO, IMAGE, VIDEO }

/** Pemilik keadaan proyek dan pemutar video. */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    // klip berikutnya disiapkan lebih awal agar perpindahan tidak tersendat
    val player = ExoPlayer.Builder(application).build().apply {
        preloadConfiguration = ExoPlayer.PreloadConfiguration(5_000_000L)
    }
    private val audioPreview = AudioPreview(application)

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

    var selection by mutableStateOf(Selection.NONE)
        private set
    var selectedText by mutableStateOf<Long?>(null)
        private set
    var selectedAudio by mutableStateOf<Long?>(null)
        private set
    var selectedImage by mutableStateOf<Long?>(null)
        private set
    var selectedVideo by mutableStateOf<Long?>(null)
        private set

    /** Permintaan membuka pemilih foto; replaces berisi id foto yang diganti. */
    data class ImagePick(val replaces: Long? = null)

    var imagePick by mutableStateOf<ImagePick?>(null)
        private set

    fun requestImage(replaces: Long? = null) {
        pause()
        imagePick = ImagePick(replaces)
    }

    internal fun imagePickHandled() { imagePick = null }

    /** Permintaan membuka pemilih video overlay; replaces berisi id yang diganti. */
    data class VideoPick(val replaces: Long? = null)

    var videoPick by mutableStateOf<VideoPick?>(null)
        private set

    fun requestVideo(replaces: Long? = null) {
        pause()
        videoPick = VideoPick(replaces)
    }

    internal fun videoPickHandled() { videoPick = null }
    // tujuan berkas audio yang sedang dipilih lewat pemilih sistem
    private var pickAt = 0L
    private var pickReplaces: Long? = null
    /** Panel pengaturan yang sedang terbuka di atas menu bawah. */
    internal var tool by mutableStateOf<Tool?>(null)
        private set
    private var projectName = ""
    private var lastSaved = Project()
    private var history by mutableStateOf(History(Project()))

    // pilihan klip bukan bagian dari isi proyek
    private fun content() = project.copy(selected = 0)
    val canUndo get() = history.canUndo || content() != history.present
    val canRedo get() = history.canRedo && content() == history.present

    /** Proyek yang berkasnya ada yang hilang, menunggu keputusan pengguna. */
    var incomplete by mutableStateOf<Pair<SavedProject, Int>?>(null)
        private set

    /** Proyek yang seluruh berkas klipnya hilang, menunggu pemilik memilih berkasnya lagi. */
    var broken by mutableStateOf<SavedProject?>(null)
        private set

    init {
        // simpan otomatis sesaat setelah perubahan berhenti
        viewModelScope.launch {
            snapshotFlow { project }.collectLatest {
                // perubahan beruntun (geser, penggeser) dicatat sebagai satu langkah
                delay(600)
                history = history.push(content())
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
                val uris = item.project.clips.map { it.uri } + item.project.audios.map { it.uri } +
                    item.project.images.map { it.uri } + item.project.videos.map { it.uri }
                uris.distinct().filterNot { readable(it) }.toSet()
            }
            if (missing.isEmpty()) {
                show(item)
                return@launch
            }
            val usable = item.project.copy(
                clips = item.project.clips.filterNot { it.uri in missing },
                audios = item.project.audios.filterNot { it.uri in missing },
                images = item.project.images.filterNot { it.uri in missing },
                videos = item.project.videos.filterNot { it.uri in missing },
            )
            if (usable.clips.isEmpty()) {
                // tidak ada klip yang bisa diputar: tawarkan memilih ulang berkasnya, jangan disimpan suntingannya
                broken = item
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

    fun dismissBroken() { broken = null }

    /**
     * Memilih ulang berkas untuk proyek yang seluruh klipnya tidak terbaca (izin galeri
     * dicabut atau berkas dipindah). Berkas dicocokkan urut timeline, lalu proyek dibuka.
     */
    fun relink(uris: List<Uri>) {
        val item = broken ?: return
        broken = null
        if (uris.isEmpty()) return
        uris.forEach { keepAccess(it) }
        viewModelScope.launch {
            val fresh = withContext(Dispatchers.IO) { readClips(getApplication(), uris) }
            if (fresh.isEmpty()) {
                broken = item
                message = "Berkas tidak bisa dibaca"
                return@launch
            }
            val repaired = item.copy(
                updatedAt = System.currentTimeMillis(),
                project = item.project.relinkMissing(item.project.clips.map { it.uri }.toSet(), fresh),
            )
            if (runCatching { store.save(repaired) }.isFailure) {
                broken = item
                message = "Gagal menyimpan proyek"
                return@launch
            }
            saved = store.list()
            openProject(repaired)
        }
    }

    /**
     * Sebagian penyedia hanya melayani salah satu cara membuka berkas, jadi keduanya dicoba.
     * Tanpa ini berkas yang sebenarnya bisa diputar bisa dianggap hilang.
     */
    private fun readable(uri: String): Boolean {
        val resolver = getApplication<Application>().contentResolver
        val parsed = Uri.parse(uri)
        val stream = runCatching {
            (resolver.openInputStream(parsed) ?: return@runCatching false).close()
            true
        }.getOrDefault(false)
        if (stream) return true
        return runCatching {
            (resolver.openAssetFileDescriptor(parsed, "r") ?: return@runCatching false).close()
            true
        }.getOrDefault(false)
    }

    private fun show(item: SavedProject) {
        message = ""
        broken = null
        clearSelection()
        resetView()
        audioPreview.release()
        projectId = item.id
        projectName = item.name
        lastSaved = item.project
        reload(item.project)
        history = History(content())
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

    /** true bila galeri dibuka untuk membuat proyek baru. */
    var picksNewProject = true
        private set

    /** Rasio yang diminta untuk proyek baru (dari dialog proyek baru). */
    var pendingNewRatio: AspectRatio? = null

    // tujuan klip dari galeri: disisipkan di insertAt, atau menggantikan replaceAt
    private var insertAt: Int? = null
    private var replaceAt: Int? = null

    fun openGallery(newProject: Boolean, insert: Int? = null, replace: Int? = null) {
        insertAt = insert
        replaceAt = replace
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
        audioPreview.pause()
    }

    /** Dipanggil sebelum membuka pemilih berkas audio. */
    fun prepareAudioPick(positionMs: Long, replaces: Long?) {
        pause()
        pickAt = positionMs
        pickReplaces = replaces
    }

    fun onAudioPicked(uri: Uri) {
        keepAccess(uri)
        val replaces = pickReplaces
        val at = pickAt
        viewModelScope.launch {
            val duration = withContext(Dispatchers.IO) { readAudioDuration(getApplication(), uri) }
            if (duration == null) {
                message = "Berkas audio tidak bisa dibaca"
                return@launch
            }
            if (replaces != null) {
                project = project.replaceAudio(replaces, uri.toString(), duration)
            } else {
                project = project.addAudio(uri.toString(), duration, at)
                selectAudio(project.audios.last().id)
            }
        }
    }

    fun selectAudio(id: Long) {
        if (selection != Selection.AUDIO || selectedAudio != id) clearSelection()
        quickMenu = false
        selection = Selection.AUDIO
        selectedAudio = id
    }

    fun updateAudio(change: (AudioItem) -> AudioItem) {
        selectedAudio?.let { project = project.updateAudio(it, change) }
    }

    fun setAudioOffset(offsetMs: Long) {
        selectedAudio?.let { project = project.setAudioOffset(it, offsetMs) }
    }

    fun moveAudio(id: Long, startMs: Long) { project = project.moveAudio(id, startMs) }
    fun setAudioStart(id: Long, startMs: Long) { project = project.setAudioStart(id, startMs) }
    fun setAudioEnd(id: Long, endMs: Long) { project = project.setAudioEnd(id, endMs) }

    fun splitAudio(positionMs: Long) {
        selectedAudio?.let { project = project.splitAudio(it, positionMs) }
    }

    fun duplicateAudio() {
        val id = selectedAudio ?: return
        project = project.duplicateAudio(id)
        selectedAudio = project.audios.last().id
    }

    fun removeAudio() {
        val id = selectedAudio ?: return
        if (project.audio(id)?.locked == true) return
        clearSelection()
        project = project.removeAudio(id)
    }

    /** Menyelaraskan suara klip dan audio tambahan dengan posisi pratinjau. */
    fun syncAudio(positionMs: Long) {
        val volume = project.clipVolume(player.currentMediaItemIndex)
        if (player.volume != volume) player.volume = volume
        audioPreview.sync(project.audibleAudios(), positionMs, project.totalMs, player.isPlaying)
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
            clearSelection()
            if (newProject) {
                save()
                resetView()
                audioPreview.release()
                projectId = UUID.randomUUID().toString()
                projectName = "Proyek " + SimpleDateFormat("d MMM, HH:mm", Locale("id")).format(Date())
                lastSaved = Project()
            }
            val ratio = if (newProject) (pendingNewRatio ?: AspectRatio.PORTRAIT) else project.ratio
            pendingNewRatio = null
            val base = if (newProject) Project(ratio = ratio) else project
            val before = if (newProject) null
            else project.offsetOf(player.currentMediaItemIndex) + player.currentPosition
            val replace = replaceAt
            val insert = insertAt
            reload(
                when {
                    !newProject && replace != null -> base.replaceClip(replace, added.first())
                    !newProject && insert != null -> base.insert(insert, added)
                    else -> base.append(added)
                }
            )
            if (newProject) history = History(content())
            before?.let { seek(it.coerceIn(0L, project.totalMs)) }
            screen = Screen.EDITOR
        }
    }

    private fun reload(next: Project) {
        project = next
        seekCount++
        player.load(getApplication(), next, next.offsetOf(next.selectedIndex))
    }

    fun split(positionMs: Long) = reload(project.split(positionMs))
    fun duplicateClip() = reload(project.duplicateSelected())
    fun moveSelected(step: Int) = reload(project.moveSelected(step))
    fun removeSelected() {
        if (project.clips.getOrNull(project.selectedIndex)?.locked == true) return
        clearSelection()
        reload(project.removeSelected())
    }

    fun trim(index: Int, startMs: Long, endMs: Long) {
        project = project.trim(index, startMs, endMs)
        seekCount++
        player.load(getApplication(), project, project.offsetOf(index))
    }

    /** Menerapkan hasil tarikan pegangan, lalu menampilkan titik potong yang baru. */
    fun trimByHandle(index: Int, result: Clip, fromLeft: Boolean) {
        if (project.clips.getOrNull(index) == result) return
        trim(index, result.startMs, result.endMs)
        if (!fromLeft) {
            val length = project.clips[index].lengthMs
            seek(project.offsetOf(index) + (length - 100).coerceAtLeast(0L))
        }
    }

    fun undo() {
        history = history.push(content()).undo()
        restore(history.present)
    }

    fun redo() {
        if (!canRedo) return
        history = history.redo()
        restore(history.present)
    }

    /** Menerapkan keadaan dari riwayat tanpa memindahkan garis putar. */
    private fun restore(target: Project) {
        pause()
        clearSelection()
        val at = project.offsetOf(player.currentMediaItemIndex) + player.currentPosition
        val sameVideo = project.clips.map { listOf(it.uri, it.startMs, it.endMs) } ==
            target.clips.map { listOf(it.uri, it.startMs, it.endMs) }
        project = target.copy(selected = project.selectedIndex.coerceAtMost(target.clips.lastIndex.coerceAtLeast(0)))
        // pemutar hanya dimuat ulang bila susunan klip berubah
        if (!sameVideo) {
            seekCount++
            player.load(getApplication(), project, at.coerceIn(0L, project.totalMs))
        }
    }

    /** Menu kecil di atas item terpilih, muncul saat item ditahan. */
    var quickMenu by mutableStateOf(false)
        private set

    // memilih lewat tahan tidak memindahkan garis putar, agar Split berlaku di posisi saat ini
    fun holdClip(index: Int) {
        clearSelection()
        pause()
        selection = Selection.CLIP
        project = project.copy(selected = index)
        quickMenu = true
    }

    fun holdText(id: Long) {
        clearSelection()
        pause()
        selection = Selection.TEXT
        selectedText = id
        quickMenu = true
    }

    fun holdAudio(id: Long) {
        pause()
        selectAudio(id)
        quickMenu = true
    }

    fun closeQuickMenu() { quickMenu = false }

    val selectionLocked: Boolean
        get() = when (selection) {
            Selection.CLIP -> project.clips.getOrNull(project.selectedIndex)?.locked == true
            Selection.TEXT -> project.text(selectedText)?.locked == true
            Selection.AUDIO -> project.audio(selectedAudio)?.locked == true
            Selection.IMAGE -> project.image(selectedImage)?.locked == true
            Selection.VIDEO -> project.video(selectedVideo)?.locked == true
            Selection.NONE -> false
        }

    fun toggleLock() {
        when (selection) {
            Selection.CLIP -> project = project.toggleClipLock()
            Selection.TEXT -> selectedText?.let { project = project.toggleTextLock(it) }
            Selection.AUDIO -> selectedAudio?.let { project = project.toggleAudioLock(it) }
            Selection.IMAGE -> selectedImage?.let { project = project.toggleImageLock(it) }
            Selection.VIDEO -> selectedVideo?.let { project = project.toggleVideoOverlayLock(it) }
            Selection.NONE -> Unit
        }
    }

    /** Membuka panel pengubah isi untuk teks terpilih. */
    fun editText() {
        closeQuickMenu()
        tool = Tool.TEXT_EDIT
    }

    val selectionHidden: Boolean
        get() = when (selection) {
            Selection.CLIP -> project.clips.getOrNull(project.selectedIndex)?.hidden == true
            Selection.TEXT -> project.text(selectedText)?.hidden == true
            Selection.AUDIO -> project.audio(selectedAudio)?.hidden == true
            Selection.IMAGE -> project.image(selectedImage)?.hidden == true
            Selection.VIDEO -> project.video(selectedVideo)?.hidden == true
            Selection.NONE -> false
        }

    fun toggleSelectionHidden() {
        when (selection) {
            Selection.CLIP -> project = project.toggleClipHidden()
            Selection.TEXT -> selectedText?.let { project = project.toggleTextHidden(it) }
            Selection.AUDIO -> selectedAudio?.let { project = project.toggleAudioHidden(it) }
            Selection.IMAGE -> selectedImage?.let { project = project.toggleImageHidden(it) }
            Selection.VIDEO -> selectedVideo?.let { project = project.toggleVideoOverlayHidden(it) }
            Selection.NONE -> Unit
        }
    }

    // susunan tampilan editor; bertahan saat pindah ke galeri atau ekspor
    var zoom by mutableFloatStateOf(1f)
    var extraHeight by mutableFloatStateOf(0f)
    var trackScroll = 0

    /** Tampilkan garis panduan simetri (tengah pratinjau) saat menggeser item. */
    var showAlignGuides by mutableStateOf(true)

    /** Posisi garis panduan tambahan (snap ke item lain) saat menggeser, ternormalisasi 0..1. */
    var alignSnapLinesX by mutableStateOf<List<Float>>(emptyList())
    var alignSnapLinesY by mutableStateOf<List<Float>>(emptyList())

    fun setAlignSnapLines(xs: List<Float>, ys: List<Float>) {
        alignSnapLinesX = xs
        alignSnapLinesY = ys
    }

    fun clearAlignSnapLines() {
        alignSnapLinesX = emptyList()
        alignSnapLinesY = emptyList()
    }

    private fun resetView() {
        zoom = 1f
        extraHeight = 0f
        trackScroll = 0
    }

    fun toggleAlignGuides() {
        showAlignGuides = !showAlignGuides
        if (!showAlignGuides) clearAlignSnapLines()
    }

    fun toggleHidden(track: Track) { project = project.toggleHidden(track) }

    /** Satu ruang baris untuk semua jenis objek; dipakai area edit dan kolom kiri. */
    fun setOverlayLane(kind: OverlayKind, id: Long, lane: Int) {
        project = project.setOverlayLane(kind, id, lane)
    }

    fun toggleItemHidden(kind: OverlayKind, id: Long) {
        project = project.toggleOverlayHidden(kind, id)
    }

    /** Permintaan memilih gambar untuk latar kanvas. */
    var backgroundPick by mutableStateOf(false)
        private set

    fun requestBackgroundImage() {
        pause()
        backgroundPick = true
    }

    internal fun backgroundPickHandled() { backgroundPick = false }

    fun updateBackground(change: (Background) -> Background) {
        project = project.copy(background = change(project.background))
    }

    fun backgroundImagePicked(uri: Uri) {
        keepAccess(uri)
        updateBackground { it.copy(uri = uri.toString()) }
    }

    fun clearBackgroundImage() = updateBackground { it.copy(uri = "") }

    fun setBoundary(boundary: Int, value: Transition) {
        project = project.setBoundary(boundary, value)
        // putar sedikit sebelum sambungan agar efeknya terlihat
        seek((project.offsetOf(boundary) - 900).coerceAtLeast(0L))
        player.play()
    }

    fun clearSelection() {
        quickMenu = false
        selection = Selection.NONE
        selectedText = null
        selectedAudio = null
        selectedImage = null
        selectedVideo = null
        tool = null
    }

    internal fun toggleTool(value: Tool) { tool = if (tool == value) null else value }
    fun closeTool() { tool = null }

    /** Memilih klip. Garis putar hanya dipindah bila sedang berada di luar klip itu. */
    fun selectClip(index: Int, positionMs: Long) {
        clearSelection()
        selection = Selection.CLIP
        project = project.copy(selected = index)
        if (project.locate(positionMs).first != index) seek(project.offsetOf(index))
    }

    fun selectText(id: Long, positionMs: Long) {
        val item = project.text(id) ?: return
        if (selection != Selection.TEXT || selectedText != id) clearSelection()
        selection = Selection.TEXT
        selectedText = id
        pause()
        if (!item.visibleAt(positionMs)) seek(item.startMs)
    }

    fun addText(positionMs: Long) {
        val next = project.addText(positionMs, "Teks baru")
        if (next == project) return
        project = next
        val id = next.texts.last().id
        selectText(id, positionMs)
        tool = Tool.TEXT_EDIT
    }

    fun updateText(change: (TextItem) -> TextItem) {
        selectedText?.let { project = project.updateText(it, change) }
    }

    fun moveText(id: Long, startMs: Long) { project = project.moveText(id, startMs) }
    fun setTextStart(id: Long, startMs: Long) { project = project.setTextStart(id, startMs) }
    fun setTextEnd(id: Long, endMs: Long) { project = project.setTextEnd(id, endMs) }

    fun splitText(positionMs: Long) {
        selectedText?.let { project = project.splitText(it, positionMs) }
    }

    fun duplicateText() {
        val id = selectedText ?: return
        project = project.duplicateText(id)
        selectedText = project.texts.last().id
    }

    fun removeText() {
        val id = selectedText ?: return
        if (project.text(id)?.locked == true) return
        clearSelection()
        project = project.removeText(id)
    }

    /** Menambahkan foto pada posisi garis putar, lalu langsung dipilih. */
    fun onImagePicked(uri: Uri, positionMs: Long) {
        keepAccess(uri)
        pause()
        val next = project.addImage(uri.toString(), positionMs)
        if (next == project) return
        project = next
        selectImage(next.images.last().id, positionMs)
    }

    fun selectImage(id: Long, positionMs: Long) {
        val item = project.image(id) ?: return
        if (selection != Selection.IMAGE || selectedImage != id) clearSelection()
        selection = Selection.IMAGE
        selectedImage = id
        pause()
        if (!item.visibleAt(positionMs)) seek(item.startMs)
    }

    fun holdImage(id: Long) {
        pause()
        selectImage(id, project.image(id)?.startMs ?: 0L)
        quickMenu = true
    }

    fun updateImage(change: (ImageItem) -> ImageItem) {
        selectedImage?.let { project = project.updateImage(it, change) }
    }

    fun moveImage(id: Long, startMs: Long) { project = project.moveImage(id, startMs) }
    fun setImageStart(id: Long, startMs: Long) { project = project.setImageStart(id, startMs) }
    fun setImageEnd(id: Long, endMs: Long) { project = project.setImageEnd(id, endMs) }

    fun replaceImage(id: Long, uri: Uri) {
        keepAccess(uri)
        pause()
        project = project.replaceImage(id, uri.toString())
    }

    fun splitImage(positionMs: Long) {
        selectedImage?.let { project = project.splitImage(it, positionMs) }
    }

    fun duplicateImage() {
        val id = selectedImage ?: return
        project = project.duplicateImage(id)
        selectedImage = project.images.last().id
    }

    fun removeImage() {
        val id = selectedImage ?: return
        if (project.image(id)?.locked == true) return
        clearSelection()
        project = project.removeImage(id)
    }

    fun onVideoPicked(uri: Uri, positionMs: Long) {
        keepAccess(uri)
        pause()
        viewModelScope.launch {
            val duration = withContext(Dispatchers.IO) { readAudioDuration(getApplication(), uri) }
            if (duration == null) {
                message = "Berkas video tidak bisa dibaca"
                return@launch
            }
            val next = project.addVideo(uri.toString(), duration, positionMs)
            if (next == project) return@launch
            project = next
            selectVideo(next.videos.last().id, positionMs)
        }
    }

    fun selectVideo(id: Long, positionMs: Long) {
        val item = project.video(id) ?: return
        if (selection != Selection.VIDEO || selectedVideo != id) clearSelection()
        selection = Selection.VIDEO
        selectedVideo = id
        pause()
        if (!item.visibleAt(positionMs)) seek(item.startMs)
    }

    fun holdVideo(id: Long) {
        pause()
        selectVideo(id, project.video(id)?.startMs ?: 0L)
        quickMenu = true
    }

    fun updateVideo(change: (VideoItem) -> VideoItem) {
        selectedVideo?.let { project = project.updateVideo(it, change) }
    }

    fun moveVideo(id: Long, startMs: Long) { project = project.moveVideo(id, startMs) }
    fun setVideoStart(id: Long, startMs: Long) { project = project.setVideoStart(id, startMs) }
    fun setVideoEnd(id: Long, endMs: Long) { project = project.setVideoEnd(id, endMs) }
    fun setVideoOffsetMs(id: Long, offsetMs: Long) { project = project.setVideoOffset(id, offsetMs) }

    fun replaceVideo(id: Long, uri: Uri) {
        keepAccess(uri)
        pause()
        viewModelScope.launch {
            val duration = withContext(Dispatchers.IO) { readAudioDuration(getApplication(), uri) }
            if (duration == null) {
                message = "Berkas video tidak bisa dibaca"
                return@launch
            }
            project = project.replaceVideo(id, uri.toString(), duration)
        }
    }

    fun splitVideo(positionMs: Long) {
        selectedVideo?.let { project = project.splitVideo(it, positionMs) }
    }

    fun duplicateVideo() {
        val id = selectedVideo ?: return
        project = project.duplicateVideo(id)
        selectedVideo = project.videos.last().id
    }

    fun removeVideo() {
        val id = selectedVideo ?: return
        if (project.video(id)?.locked == true) return
        clearSelection()
        project = project.removeVideo(id)
    }

    fun seek(positionMs: Long) {
        seekCount++
        // pemutar perlu dimuat ulang sekali agar bisa mencapai bingkai latar
        if (project.padMs > 0L && player.mediaItemCount <= project.clips.size) {
            player.load(getApplication(), project, positionMs)
            return
        }
        player.seekToTimeline(project, positionMs)
    }

    /**
     * Pemutar hanya memuat bingkai latar sekali, saat kanvas pertama kali melewati klip
     * terakhir. Dipanggil dari putaran bingkai, jadi tidak memuat ulang terus-menerus.
     */
    fun ensureCanvasSource(positionMs: Long) {
        if (project.padMs > 0L && player.mediaItemCount <= project.clips.size) {
            player.load(getApplication(), project, positionMs)
        }
    }

    fun setRatio(ratio: AspectRatio) { project = project.copy(ratio = ratio) }
    /** Klip terpilih bila menu klip terbuka; selain itu pengaturan berlaku ke semua klip. */
    private fun updateClips(change: (Clip) -> Clip) {
        project = if (selection == Selection.CLIP) project.updateSelected(change) else project.updateAll(change)
    }

    private fun previewStart() = if (selection == Selection.CLIP) project.selectedIndex else 0

    fun setCrop(crop: Boolean) = updateClips { it.copy(crop = crop) }
    fun setVideoVolume(volume: Float) = updateClips { it.copy(volume = volume) }

    fun setIntro(value: Transition) {
        updateClips { it.copy(intro = value) }
        seek(project.offsetOf(previewStart()))
        player.play()
    }

    fun setOutro(value: Transition) {
        updateClips { it.copy(outro = value) }
        val index = previewStart()
        seek(project.offsetOf(index) + (project.clips[index].lengthMs - 1500).coerceAtLeast(0L))
        player.play()
    }

    /** Klip terpilih mengikuti klip yang sedang berada di garis putar. */
    fun follow(index: Int) {
        // klip yang dipilih pengguna tidak berpindah sendiri
        if (selection != Selection.CLIP && index != project.selected && index in project.clips.indices) {
            project = project.copy(selected = index)
        }
    }

    override fun onCleared() {
        save()
        player.release()
        audioPreview.release()
    }
}
