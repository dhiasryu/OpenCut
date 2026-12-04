package id.iasryu.editor

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File

data class ExportSettings(
    val width: Int,
    val height: Int,
    val crop: Boolean,
    val fps: Int,
    val bitrateMbps: Int,
    val mute: Boolean,
    val text: String,
)

@OptIn(UnstableApi::class)
fun exportVideo(
    context: Context,
    clips: List<Clip>,
    s: ExportSettings,
    onDone: (String) -> Unit,
): Transformer {
    val effects = mutableListOf<Effect>()
    effects += Presentation.createForWidthAndHeight(
        s.width,
        s.height,
        if (s.crop) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT,
    )
    // pembatas FPS diletakkan setelah ukuran bingkai agar semua klip sudah seragam
    effects += FrameDropEffect.createDefaultFrameDropEffect(s.fps.toFloat())
    if (s.text.isNotBlank()) {
        val span = SpannableString(s.text)
        span.setSpan(
            AbsoluteSizeSpan(minOf(s.width, s.height) / 18),
            0, span.length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE,
        )
        effects += OverlayEffect(listOf<TextureOverlay>(TextOverlay.createStaticTextOverlay(span)))
    }

    val items = clips.map {
        EditedMediaItem.Builder(it.toMediaItem())
            .setRemoveAudio(s.mute)
            .setEffects(Effects(emptyList(), effects))
            .build()
    }
    // klip tanpa suara diisi hening agar bisa digabung dengan klip bersuara
    val sequence = EditedMediaItemSequence.Builder(items)
        .experimentalSetForceAudioTrack(!s.mute)
        .build()
    val composition = Composition.Builder(sequence)
        // video HDR diubah ke SDR; video SDR tidak terpengaruh
        .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        .build()

    val temp = File(context.cacheDir, "export.mp4").apply { delete() }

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
                val message = runCatching { saveToGallery(context, temp) }
                    .fold({ "Tersimpan di Movies/IasMotion" }, { "Gagal menyimpan: ${it.message}" })
                temp.delete()
                onDone(message)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
            ) {
                temp.delete()
                val detail = generateSequence(exportException.cause) { it.cause }
                    .take(4)
                    .joinToString("\n") { "${it.javaClass.simpleName}: ${it.message.orEmpty().take(200)}" }
                onDone("Ekspor gagal: ${exportException.errorCodeName}\n$detail")
            }
        })
        .build()

    transformer.start(composition, temp.absolutePath)
    return transformer
}

private fun saveToGallery(context: Context, file: File) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "edit_${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/IasMotion")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            file.inputStream().use { it.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
}
