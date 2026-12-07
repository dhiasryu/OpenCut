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
 * Satu bingkai latar sepanjang video, lalu foto, video, dan teks sebagai lapisan di atasnya.
 * Tidak ada lagi klip per potongan; semua objek digambar pada bingkai acuan yang sama,
 * sehingga hasilnya sama dengan pratinjau.
 */
@OptIn(UnstableApi::class)
fun exportVideo(
    context: Context,
    s: ExportSettings,
    onProgress: (String) -> Unit,
    onDone: (String) -> Unit,
): ExportJob {
    // audio yang seluruhnya berada setelah akhir video diabaikan
    val audios = s.audios.filter { it.endIn(s.totalMs) > it.startMs }
    val canvas = File(context.cacheDir, "canvas.png")
    val result = File(context.cacheDir, "export.mp4")
    val job = ExportJob(listOf(canvas, result))
    job.clean()
    // bingkai foto dibuat sekali, lalu dipakai ulang
    val frames = PhotoFrames(context, s.width, s.height)
    val videoFrames = VideoFrames(context, s.width, s.height)
    val backgrounds = BackgroundFrames(context, s.width, s.height)
    job.extraClean = { frames.release(); videoFrames.release(); backgrounds.release() }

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

    fun run(composition: Composition, output: File) {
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
                    finish(output)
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

    onProgress("Menyiapkan video...")
    val painted = backgrounds.file(s.background, canvas)
    if (painted == null) {
        fail("Latar kanvas tidak bisa dibuat")
        return job
    }

    // urutan: ukuran bingkai, pembatas FPS, foto, video, lalu teks agar teks tidak ikut bergerak
    val effects = mutableListOf<Effect>(
        Presentation.createForWidthAndHeight(s.width, s.height, Presentation.LAYOUT_SCALE_TO_FIT),
        FrameDropEffect.createDefaultFrameDropEffect(s.fps.toFloat()),
    )
    effects += frames.effects(s.images, 0L, s.totalMs)
    effects += videoFrames.effects(s.videos, 0L, s.totalMs)
    effects += textEffects(s.texts, 0L, s.totalMs, minOf(s.width, s.height))

    val base = EditedMediaItem.Builder(
        MediaItem.Builder()
            .setUri(Uri.fromFile(painted))
            .setMimeType("image/jpeg")
            .setImageDurationMs(s.totalMs)
            .build()
    )
        .setFrameRate(s.fps)
        .setRemoveAudio(audios.isEmpty())
        .setEffects(Effects(emptyList(), effects))
        .build()
    val sequences = mutableListOf(EditedMediaItemSequence.Builder(listOf(base)).build())
    audios.forEach { sequences += audioSequence(it, s.totalMs) }
    val composition = Composition.Builder(sequences)
        .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        .build()

    onProgress(if (audios.isEmpty()) "Membuat video..." else "Membuat video dan mencampur audio...")
    run(composition, result)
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
