package id.iasryu.editor.ui.editor

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.iasryu.editor.data.ProjectStore
import id.iasryu.editor.data.SavedProject
import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Curve
import id.iasryu.editor.domain.Tracks
import id.iasryu.editor.domain.EffectKind
import id.iasryu.editor.domain.addFxKey
import id.iasryu.editor.domain.addKeys
import id.iasryu.editor.domain.removeFxKey
import id.iasryu.editor.domain.setFx
import id.iasryu.editor.domain.toggleFx
import id.iasryu.editor.domain.valueAt
import id.iasryu.editor.domain.moveKeys
import id.iasryu.editor.domain.edit
import id.iasryu.editor.domain.hasKeyAt
import id.iasryu.editor.domain.removeKeys
import id.iasryu.editor.domain.withCurve
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.History
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.OverlayKind
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.addAudio
import id.iasryu.editor.domain.addImage
import id.iasryu.editor.domain.addText
import id.iasryu.editor.domain.addVideo
import id.iasryu.editor.domain.audio
import id.iasryu.editor.domain.audibleAudios
import id.iasryu.editor.domain.duplicateAudio
import id.iasryu.editor.domain.duplicateImage
import id.iasryu.editor.domain.duplicateText
import id.iasryu.editor.domain.duplicateVideo
import id.iasryu.editor.domain.image
import id.iasryu.editor.domain.moveAudio
import id.iasryu.editor.domain.moveImage
import id.iasryu.editor.domain.moveText
import id.iasryu.editor.domain.moveVideo
import id.iasryu.editor.domain.removeAudio
import id.iasryu.editor.domain.removeImage
import id.iasryu.editor.domain.removeText
import id.iasryu.editor.domain.removeVideo
import id.iasryu.editor.domain.replaceAudio
import id.iasryu.editor.domain.replaceImage
import id.iasryu.editor.domain.replaceVideo
import id.iasryu.editor.domain.setAudioEnd
import id.iasryu.editor.domain.setAudioOffset
import id.iasryu.editor.domain.setAudioStart
import id.iasryu.editor.domain.setImageEnd
import id.iasryu.editor.domain.setImageStart
import id.iasryu.editor.domain.setOverlayLane
import id.iasryu.editor.domain.setTextEnd
import id.iasryu.editor.domain.setTextStart
import id.iasryu.editor.domain.setVideoEnd
import id.iasryu.editor.domain.setVideoOffset
import id.iasryu.editor.domain.setVideoStart
import id.iasryu.editor.domain.splitAudio
import id.iasryu.editor.domain.splitImage
import id.iasryu.editor.domain.splitText
import id.iasryu.editor.domain.splitVideo
import id.iasryu.editor.domain.text
import id.iasryu.editor.domain.toggleAudioHidden
import id.iasryu.editor.domain.toggleAudioLock
import id.iasryu.editor.domain.toggleHidden
import id.iasryu.editor.domain.toggleImageHidden
import id.iasryu.editor.domain.toggleImageLock
import id.iasryu.editor.domain.toggleOverlayHidden
import id.iasryu.editor.domain.toggleTextHidden
import id.iasryu.editor.domain.toggleTextLock
import id.iasryu.editor.domain.toggleVideoOverlayHidden
import id.iasryu.editor.domain.toggleVideoOverlayLock
import id.iasryu.editor.domain.updateAudio
import id.iasryu.editor.domain.updateImage
import id.iasryu.editor.domain.updateText
import id.iasryu.editor.domain.updateVideo
import id.iasryu.editor.domain.video
import id.iasryu.editor.media.AudioPreview
import id.iasryu.editor.media.readAudioDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Screen { HOME, EDITOR, EXPORT }

/** Objek yang sedang dipilih; menentukan isi menu bawah. */
enum class Selection { NONE, TEXT, AUDIO, IMAGE, VIDEO }

/**
 * Pemilik keadaan proyek. Tidak ada lagi klip video utama: proyek adalah kanvas yang
 * panjangnya mengikuti objek paling belakang.
 */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val audioPreview = AudioPreview(application)

    var project by mutableStateOf(Project())
        private set
    /** Bertambah setiap kali posisi dipindahkan, agar jam pratinjau menyelaraskan diri. */
    var seekCount = 0
        private set
    /** Garis putar saat ini. */
    var positionMs by mutableLongStateOf(0L)
        private set
    /** Titik acuan setelah lompatan posisi. */
    private var anchorMs = 0L
    var playing by mutableStateOf(false)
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
    /** Bentuk asli (lebar / tinggi) video overlay yang sedang tampil; diisi lapisan pratinjau. */
    internal val videoAspect = mutableStateMapOf<Long, Float>()

    /** Permintaan membuka pemilih foto; replaces berisi id foto yang diganti. */
    data class ImagePick(val replaces: Long? = null)

    var imagePick by mutableStateOf<ImagePick?>(null)
        private set

    fun requestImage(replaces: Long? = null) {
        pause()
        imagePick = ImagePick(replaces)
    }

    internal fun imagePickHandled() { imagePick = null }

    /** Permintaan membuka pemilih video; replaces berisi id yang diganti. */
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

    val canUndo get() = history.canUndo || project != history.present
    val canRedo get() = history.canRedo && project == history.present

    /** Proyek yang sebagian berkasnya hilang, menunggu keputusan pengguna. */
    var incomplete by mutableStateOf<Pair<SavedProject, Int>?>(null)
        private set

    init {
        // simpan otomatis sesaat setelah perubahan berhenti
        viewModelScope.launch {
            snapshotFlow { project }.collectLatest {
                // perubahan beruntun (geser, penggeser) dicatat sebagai satu langkah
                delay(600)
                history = history.push(project)
                save()
            }
        }
    }

    fun save() {
        if (projectId.isEmpty() || project == lastSaved) return
        runCatching { store.save(SavedProject(projectId, projectName, System.currentTimeMillis(), project)) }
            .onSuccess {
                lastSaved = project
                saved = store.list()
            }
            .onFailure { message = "Gagal menyimpan proyek" }
    }

    /** Proyek baru: kanvas kosong dengan rasio pilihan. Media ditambahkan di dalam editor. */
    fun newProject(ratio: AspectRatio, resolution: Int = 1080, fps: Int = 30, background: Background = Background()) {
        pause()
        clearSelection()
        resetView()
        audioPreview.release()
        projectId = UUID.randomUUID().toString()
        projectName = "Proyek " + SimpleDateFormat("d MMM, HH:mm", Locale("id")).format(Date())
        lastSaved = Project()
        project = Project(ratio = ratio, resolution = resolution, fps = fps, background = background)
        history = History(project)
        anchorMs = 0L
        positionMs = 0L
        seekCount++
        screen = Screen.EDITOR
        message = ""
        save()
    }

    fun openProject(item: SavedProject) {
        viewModelScope.launch {
            val missing = withContext(Dispatchers.IO) {
                val uris = item.project.audios.map { it.uri } +
                    item.project.images.map { it.uri } + item.project.videos.map { it.uri }
                uris.distinct().filterNot { readable(it) }.toSet()
            }
            if (missing.isEmpty()) {
                show(item)
                return@launch
            }
            val usable = item.project.copy(
                audios = item.project.audios.filterNot { it.uri in missing },
                images = item.project.images.filterNot { it.uri in missing },
                videos = item.project.videos.filterNot { it.uri in missing },
            )
            incomplete = item.copy(project = usable) to missing.size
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
        clearSelection()
        resetView()
        audioPreview.release()
        projectId = item.id
        projectName = item.name
        lastSaved = item.project
        project = item.project
        history = History(project)
        anchorMs = 0L
        positionMs = 0L
        seekCount++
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

    fun open(target: Screen) {
        pause()
        save()
        screen = target
    }

    fun pause() {
        playing = false
        audioPreview.pause()
    }

    /** Mulai atau jeda pemutaran pratinjau. */
    fun togglePlaying() {
        if (playing) {
            pause()
            return
        }
        if (positionMs >= project.totalMs - 100L) seek(0L)
        playing = true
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
        if (selection != Selection.AUDIO || selectedAudio != id) switchTo(Selection.AUDIO)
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

    /** Menyelaraskan suara latar dengan posisi pratinjau. */
    fun syncAudio(positionMs: Long) {
        audioPreview.sync(project.audibleAudios(), positionMs, project.totalMs, playing)
    }

    var quickMenu by mutableStateOf(false)
        private set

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
            Selection.TEXT -> project.text(selectedText)?.locked == true
            Selection.AUDIO -> project.audio(selectedAudio)?.locked == true
            Selection.IMAGE -> project.image(selectedImage)?.locked == true
            Selection.VIDEO -> project.video(selectedVideo)?.locked == true
            Selection.NONE -> false
        }

    fun toggleLock() {
        when (selection) {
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
            Selection.TEXT -> project.text(selectedText)?.hidden == true
            Selection.AUDIO -> project.audio(selectedAudio)?.hidden == true
            Selection.IMAGE -> project.image(selectedImage)?.hidden == true
            Selection.VIDEO -> project.video(selectedVideo)?.hidden == true
            Selection.NONE -> false
        }

    fun toggleSelectionHidden() {
        when (selection) {
            Selection.TEXT -> selectedText?.let { project = project.toggleTextHidden(it) }
            Selection.AUDIO -> selectedAudio?.let { project = project.toggleAudioHidden(it) }
            Selection.IMAGE -> selectedImage?.let { project = project.toggleImageHidden(it) }
            Selection.VIDEO -> selectedVideo?.let { project = project.toggleVideoOverlayHidden(it) }
            Selection.NONE -> Unit
        }
    }

    // susunan tampilan editor; bertahan saat pindah ke ekspor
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

    fun clearSelection() {
        quickMenu = false
        selection = Selection.NONE
        selectedText = null
        selectedAudio = null
        selectedImage = null
        selectedVideo = null
        tool = null
    }

    /**
     * Pindah pilihan ke objek lain. Menu alat tetap terbuka bila jenis objeknya sama (misalnya
     * dari satu foto ke foto lain); jenis yang berbeda menutupnya agar menu tidak tertukar.
     */
    private fun switchTo(kind: Selection) {
        val keep = if (selection == kind) tool else null
        clearSelection()
        tool = keep
    }

    internal fun toggleTool(value: Tool) { quickMenu = false; tool = if (tool == value) null else value }
    fun closeTool() { tool = null; effectExpanded = false; effectCurve = false }

    // ---- efek foto dan video overlay ----
    /** Efek yang sedang diatur oleh penggeser. */
    var effectFocus by mutableStateOf<EffectKind?>(null)
    /** Menu efek dilebarkan menjadi 80% layar. */
    var effectExpanded by mutableStateOf(false)
    /** Editor kurva efek sedang terbuka. */
    var effectCurve by mutableStateOf(false)

    /** Efek, jalur keyframe, dan awal objek media terpilih (foto atau video overlay); null bila tidak ada. */
    internal fun selectedFx(): Triple<Map<String, Float>, Tracks, Long>? = when (selection) {
        Selection.IMAGE -> project.image(selectedImage)?.let { Triple(it.fx, it.tracks, it.startMs) }
        Selection.VIDEO -> project.video(selectedVideo)?.let { Triple(it.fx, it.tracks, it.startMs) }
        else -> null
    }

    /** Nilai efek [kind] yang tampil di playhead, atau null bila efek tidak aktif. */
    fun effectValue(kind: EffectKind): Float? {
        val (fx, tracks, start) = selectedFx() ?: return null
        val base = fx[kind.key] ?: return null
        return tracks.valueAt(kind.key, playhead() - start, base)
    }

    private fun editFx(change: (ImageItem, Long) -> ImageItem, changeV: (VideoItem, Long) -> VideoItem) {
        when (selection) {
            Selection.IMAGE -> selectedImage?.let { id ->
                val item = project.image(id) ?: return
                val rel = playhead() - item.startMs
                project = project.updateImage(id) { change(it, rel) }
            }
            Selection.VIDEO -> selectedVideo?.let { id ->
                val item = project.video(id) ?: return
                val rel = playhead() - item.startMs
                project = project.updateVideo(id) { changeV(it, rel) }
            }
            else -> {}
        }
    }

    /** Menyalakan atau mematikan efek; efek yang dinyalakan menjadi fokus penggeser. */
    fun toggleEffect(kind: EffectKind) {
        val wasOn = selectedFx()?.first?.containsKey(kind.key) == true
        editFx({ it, _ -> it.toggleFx(kind) }, { it, _ -> it.toggleFx(kind) })
        effectFocus = if (wasOn) null else kind
        effectCurve = false
    }

    fun setEffect(kind: EffectKind, value: Float) =
        editFx({ it, rel -> it.setFx(kind, value, rel) }, { it, rel -> it.setFx(kind, value, rel) })

    /** Menggeser nilai efek dari nilai terbaru (bukan dari rekomposisi), agar geseran cepat tidak tertinggal. */
    fun adjustEffect(kind: EffectKind, delta: Float) {
        val now = effectValue(kind) ?: return
        setEffect(kind, now + delta)
    }

    fun toggleEffectKey(kind: EffectKind) {
        val (fx, tracks, start) = selectedFx() ?: return
        if (kind.key !in fx) return
        val has = tracks.hasKeyAt(listOf(kind.key), playhead() - start)
        editFx(
            { it, rel -> if (has) it.removeFxKey(kind, rel) else it.addFxKey(kind, rel) },
            { it, rel -> if (has) it.removeFxKey(kind, rel) else it.addFxKey(kind, rel) },
        )
    }

    fun selectText(id: Long, positionMs: Long) {
        val item = project.text(id) ?: return
        if (selection != Selection.TEXT || selectedText != id) switchTo(Selection.TEXT)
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
        selectedText?.let { id ->
            val item = project.text(id) ?: return
            val rel = playhead() - item.startMs
            project = project.updateText(id) { it.edit(rel, change) }
        }
    }

    /** Pasang atau hapus keyframe grup [props] di posisi playhead untuk objek terpilih. */
    fun toggleKeys(props: List<String>) {
        val rel = playhead()
        when (selection) {
            Selection.IMAGE -> selectedImage?.let { id ->
                val item = project.image(id) ?: return
                val r = rel - item.startMs
                project = project.updateImage(id) { if (it.tracks.hasKeyAt(props, r)) it.removeKeys(props, r) else it.addKeys(props, r) }
            }
            Selection.VIDEO -> selectedVideo?.let { id ->
                val item = project.video(id) ?: return
                val r = rel - item.startMs
                project = project.updateVideo(id) { if (it.tracks.hasKeyAt(props, r)) it.removeKeys(props, r) else it.addKeys(props, r) }
            }
            Selection.TEXT -> selectedText?.let { id ->
                val item = project.text(id) ?: return
                val r = rel - item.startMs
                project = project.updateText(id) { if (it.tracks.hasKeyAt(props, r)) it.removeKeys(props, r) else it.addKeys(props, r) }
            }
            else -> {}
        }
    }

    /** Mengganti kurva keyframe ke-[index] pada grup [props] untuk objek terpilih. */
    fun setTrackCurve(props: List<String>, index: Int, curve: Curve) {
        when (selection) {
            Selection.IMAGE -> selectedImage?.let { id -> project = project.updateImage(id) { it.copy(tracks = it.tracks.withCurve(props, index, curve)) } }
            Selection.VIDEO -> selectedVideo?.let { id -> project = project.updateVideo(id) { it.copy(tracks = it.tracks.withCurve(props, index, curve)) } }
            Selection.TEXT -> selectedText?.let { id -> project = project.updateText(id) { it.copy(tracks = it.tracks.withCurve(props, index, curve)) } }
            else -> {}
        }
    }

    /** Jalur keyframe dan awal objek terpilih (foto, video overlay, atau teks); null bila tidak ada. */
    fun selectedTracks(): Pair<Tracks, Long>? = when (selection) {
        Selection.IMAGE -> project.image(selectedImage)?.let { it.tracks to it.startMs }
        Selection.VIDEO -> project.video(selectedVideo)?.let { it.tracks to it.startMs }
        Selection.TEXT -> project.text(selectedText)?.let { it.tracks to it.startMs }
        else -> null
    }

    /** Posisi playhead; diisi oleh layar karena jam bingkai tinggal di sana. */
    var playhead: () -> Long = { positionMs }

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
        if (selection != Selection.IMAGE || selectedImage != id) switchTo(Selection.IMAGE)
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
        selectedImage?.let { id ->
            val item = project.image(id) ?: return
            val rel = playhead() - item.startMs
            project = project.updateImage(id) { it.edit(rel, change) }
        }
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
        if (selection != Selection.VIDEO || selectedVideo != id) switchTo(Selection.VIDEO)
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
        selectedVideo?.let { id ->
            val item = project.video(id) ?: return
            val rel = playhead() - item.startMs
            project = project.updateVideo(id) { it.edit(rel, change) }
        }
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
        anchorMs = positionMs.coerceIn(0L, project.totalMs)
        this.positionMs = anchorMs
        seekCount++
    }

    /** Diperbarui oleh jam pratinjau setiap bingkai. */
    internal fun advance(position: Long) {
        positionMs = position.coerceIn(0L, project.totalMs)
    }

    /** Posisi acuan untuk jam pratinjau setelah lompatan. */
    internal fun anchor() = anchorMs

    fun setRatio(ratio: AspectRatio) { project = project.copy(ratio = ratio) }

    fun undo() {
        history = history.push(project).undo()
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
        // objek terpilih yang masih ada tetap terpilih dan menu alatnya tetap terbuka
        val stillThere = when (selection) {
            Selection.AUDIO -> target.audios.any { it.id == selectedAudio }
            Selection.TEXT -> target.text(selectedText) != null
            Selection.IMAGE -> target.image(selectedImage) != null
            Selection.VIDEO -> target.video(selectedVideo) != null
            Selection.NONE -> tool == Tool.BACKGROUND
        }
        if (!stillThere) clearSelection()
        quickMenu = false
        project = target
    }

    /** Memindahkan keyframe objek [id] dari [from] ke [to] (waktu relatif); mengembalikan waktu yang dipakai. */
    internal fun moveKey(kind: TrackKind, id: Long, from: Long, to: Long, maxMs: Long): Long {
        var applied = from
        when (kind) {
            TrackKind.AUDIO -> project = project.updateAudio(id) {
                val (t, at) = mapOf("v" to it.volumeKeys).moveKeys(from, to, maxMs)
                applied = at
                it.copy(volumeKeys = t["v"] ?: it.volumeKeys)
            }
            TrackKind.TEXT -> project = project.updateText(id) {
                val (t, at) = it.tracks.moveKeys(from, to, maxMs); applied = at; it.copy(tracks = t)
            }
            TrackKind.IMAGE -> project = project.updateImage(id) {
                val (t, at) = it.tracks.moveKeys(from, to, maxMs); applied = at; it.copy(tracks = t)
            }
            TrackKind.VIDEO_OVERLAY -> project = project.updateVideo(id) {
                val (t, at) = it.tracks.moveKeys(from, to, maxMs); applied = at; it.copy(tracks = t)
            }
        }
        return applied
    }

    override fun onCleared() {
        save()
        audioPreview.release()
    }
}
