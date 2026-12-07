package id.iasryu.editor.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.canvasClip
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.VideoItem
import java.io.File

data class ExportSettings(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateMbps: Int,
    val audios: List<AudioItem>,
    val totalMs: Long,
    val texts: List<TextItem> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val background: Background = Background(),
)

/** Pekerjaan ekspor yang bisa dibatalkan di tahap mana pun. */
@OptIn(UnstableApi::class)
class ExportJob(private val temps: List<File>) {
    var current: Transformer? = null
    /** Pembersihan tambahan, misalnya bingkai foto yang disimpan di memori. */
    var extraClean: (() -> Unit)? = null

    fun cancel() {
        current?.cancel()
        clean()
    }

    fun clean() {
        temps.forEach { it.delete() }
        extraClean?.invoke()
    }
}

/**
 * Tiap klip diproses sendiri, lalu hasilnya disambung tanpa memproses ulang gambar.
 * Ini menghindari pemroses OpenGL berpindah antar klip yang formatnya berbeda.
 */
@OptIn(UnstableApi::class)
fun exportVideo(
    context: Context,
    clips: List<Clip>,
    s: ExportSettings,
    onProgress: (String) -> Unit,
    onDone: (String) -> Unit,
): ExportJob {
    // audio yang seluruhnya berada setelah akhir video diabaikan
    val audios = s.audios.filter { it.endIn(s.totalMs) > it.startMs }
    // waktu setelah klip terakhir diisi latar kanvas, agar video sepanjang objek paling belakang
    val padMs = (s.totalMs - clips.sumOf { it.lengthMs }).coerceAtLeast(0L)
    val canvasFile = if (padMs > 0L) File(context.cacheDir, "canvas.png") else null
    val rendered = if (canvasFile == null) clips else clips + canvasClip(padMs).copy(
        uri = Uri.fromFile(canvasFile).toString(),
        mime = "image/png",
    )
    val parts = rendered.indices.map { File(context.cacheDir, "part$it.mp4") }
    val result = File(context.cacheDir, "export.mp4")
    val job = ExportJob(parts + result + listOfNotNull(canvasFile))
    job.clean()
    // bingkai foto dibuat sekali, lalu dipakai ulang oleh semua klip
    val frames = PhotoFrames(context, s.width, s.height)
    val videoFrames = VideoFrames(context, s.width, s.height)
    val backgrounds = BackgroundFrames(context, s.width, s.height)
    job.extraClean = { frames.release(); videoFrames.release(); backgrounds.release() }
    // berkas latar ditulis setelah pembersihan agar tidak ikut terhapus
    if (canvasFile != null) backgrounds.canvasPng(s.background, canvasFile)

    fun finish(file: File) {
        val message = runCatching { saveToGallery(context, file) }
            .fold({ "Tersimpan di Movies/IasMotion" }, { "Gagal menyimpan: ${it.message}" })
        job.clean()
        onDone(message)
    }

    fun fail(reason: String) {
        job.clean()
        onDone("Ekspor gagal: $reason")
    }

    fun run(composition: Composition, output: File, next: () -> Unit) {
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(
                DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(s.bitrateMbps * 1_000_000)
                            .build()
                    )
                    .build()
            )
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    next()
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    val detail = generateSequence(exportException.cause) { it.cause }
                        .take(4)
                        .joinToString("\n") { "${it.javaClass.simpleName}: ${it.message.orEmpty().take(200)}" }
                    fail("${exportException.errorCodeName}\n$detail")
                }
            })
            .build()
        job.current = transformer
        runCatching { transformer.start(composition, output.absolutePath) }
            .onFailure { fail(it.message.orEmpty()) }
    }

    fun join() {
        onProgress(if (audios.isEmpty()) "Menyambung klip..." else "Mencampur audio...")
        val items = parts.map {
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(it))).build()
        }
        val sequences = mutableListOf(EditedMediaItemSequence.Builder(items).build())
        audios.forEach { sequences += audioSequence(it, s.totalMs) }
        val composition = Composition.Builder(sequences)
            .setTransmuxVideo(true)
            .build()
        run(composition, result) { finish(result) }
    }

    // urutan: ukuran bingkai, pembatas FPS, efek, lalu teks agar teks tidak ikut bergerak
    fun videoEffects(index: Int): List<Effect> {
        val clip = rendered[index]
        val offset = rendered.take(index).sumOf { it.lengthMs }
        val list = mutableListOf<Effect>(
            Presentation.createForWidthAndHeight(
                s.width,
                s.height,
                if (clip.crop) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT,
            ),
            FrameDropEffect.createDefaultFrameDropEffect(s.fps.toFloat()),
        )
        list += transitionEffects(clip.intro, clip.outro, 0L, clip.lengthMs)
        if (clip.hidden) list += blackPicture()
        // latar kanvas paling belakang, lalu foto, video overlay, dan teks di atasnya
        list += backgrounds.effects(s.background, clip)
        // foto di atas video, teks di atas foto
        list += frames.effects(s.images, offset, clip.lengthMs)
        list += videoFrames.effects(s.videos, offset, clip.lengthMs)
        list += textEffects(s.texts, offset, clip.lengthMs, minOf(s.width, s.height))
        return list
    }

    fun renderClip(index: Int) {
        onProgress("Memproses klip ${index + 1} dari ${rendered.size}...")
        // jalur suara tetap dibuat bila ada musik, agar bisa dicampur
        // semua klip harus sama-sama punya atau tidak punya jalur suara
        val silent = rendered.all { it.isImage || it.volume == 0f } && audios.isEmpty()
        val clip = rendered[index]
        val volume = clip.volume
        val processors: List<AudioProcessor> =
            if (volume < 1f) listOf(GainProcessor { volume }) else emptyList()
        val builder = EditedMediaItem.Builder(rendered[index].toMediaItem())
        if (clip.isImage) builder.setFrameRate(s.fps)
        val item = builder
            .setRemoveAudio(silent)
            .setEffects(Effects(processors, videoEffects(index)))
            .build()
        // klip tanpa suara diisi hening agar bisa disambung dengan klip bersuara
        val sequence = EditedMediaItemSequence.Builder(listOf(item))
            .experimentalSetForceAudioTrack(!silent)
            .build()
        val composition = Composition.Builder(sequence)
            // video HDR diubah ke SDR; video SDR tidak terpengaruh
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
        run(composition, parts[index]) {
            when {
                index < rendered.lastIndex -> renderClip(index + 1)
                rendered.size > 1 || audios.isNotEmpty() -> join()
                else -> finish(parts[index])
            }
        }
    }

    renderClip(0)
    return job
}

/** Satu urutan per audio: jeda hening sampai waktu mulainya, lalu potongan berkasnya. */
@OptIn(UnstableApi::class)
private fun audioSequence(audio: AudioItem, videoMs: Long): EditedMediaItemSequence {
    val media = MediaItem.Builder()
        .setUri(Uri.parse(audio.uri))
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(audio.offsetMs)
                .setEndPositionMs(audio.offsetMs + (audio.endIn(videoMs) - audio.startMs))
                .build()
        )
        .build()
    val item = EditedMediaItem.Builder(media)
        .setRemoveVideo(true)
        .setEffects(Effects(listOf(GainProcessor { audio.gainAt(audio.startMs + it, videoMs) }), emptyList()))
        .build()
    val sequence = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
    if (audio.startMs > 0) sequence.addGap(audio.startMs * 1000)
    return sequence.addItem(item).build()
}
