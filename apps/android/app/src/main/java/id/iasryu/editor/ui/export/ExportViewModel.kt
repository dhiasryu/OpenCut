package id.iasryu.editor.ui.export

import android.app.Application
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.util.UnstableApi
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.textsInDrawOrder
import id.iasryu.editor.media.ExportJob
import id.iasryu.editor.media.ExportSettings
import id.iasryu.editor.media.exportVideo
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class ExportViewModel(application: Application) : AndroidViewModel(application) {
    var resolution by mutableIntStateOf(1080)
    var fps by mutableIntStateOf(30)
    var bitrate by mutableIntStateOf(13)
    var status by mutableStateOf("")
        private set
    var running by mutableStateOf(false)
        private set
    private var job: ExportJob? = null

    fun start(project: Project) {
        if (running || project.clips.isEmpty()) return
        val unit = resolution.toFloat() / minOf(project.ratio.width, project.ratio.height)
        val settings = ExportSettings(
            (project.ratio.width * unit).roundToInt() / 2 * 2,
            (project.ratio.height * unit).roundToInt() / 2 * 2,
            fps, bitrate,
            if (Track.AUDIO in project.hidden) emptyList() else project.audios,
            project.totalMs,
            if (Track.TEXT in project.hidden) emptyList() else project.textsInDrawOrder(),
            hidePicture = Track.VIDEO in project.hidden,
        )
        status = "Mengekspor..."
        running = true
        runCatching {
            exportVideo(getApplication(), project.clips, settings, { status = it }) {
                status = it
                running = false
            }
        }
            .onSuccess { job = it }
            .onFailure {
                status = "Ekspor gagal: ${it.message}"
                running = false
            }
    }

    /** Membatalkan ekspor dan mengembalikan pengaturan awal. */
    fun reset() {
        if (running) job?.cancel()
        job = null
        running = false
        status = ""
        resolution = 1080
        fps = 30
        bitrate = 13
    }

    override fun onCleared() {
        if (running) job?.cancel()
    }
}
