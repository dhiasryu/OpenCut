package id.iasryu.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.VideoItem
import id.iasryu.editor.domain.EffectKind
import id.iasryu.editor.domain.at
import id.iasryu.editor.domain.blurRadiusPx
import id.iasryu.editor.domain.colorMatrix
import id.iasryu.editor.domain.fadeFactor
import id.iasryu.editor.domain.photoCornerRadius
import kotlin.math.roundToInt

/**
 * Foto yang tampil pada klip yang dimulai di offsetMs. Tiap foto menjadi bingkai
 * transparan seukuran video, sehingga posisi dan ukurannya sama dengan pratinjau.
 * Bingkai dibuat sekali per foto lalu dipakai bersama semua klip.
 */
@OptIn(UnstableApi::class)
class PhotoFrames(private val context: Context, private val width: Int, private val height: Int) {
    private val frames = HashMap<Long, Bitmap?>()
    private val sources = HashMap<Long, Bitmap?>()
    private val spare = ArrayList<Bitmap>()

    fun release() {
        frames.values.forEach { it?.recycle() }
        frames.clear()
        sources.values.forEach { it?.recycle() }
        sources.clear()
        spare.forEach { it.recycle() }
        spare.clear()
    }

    fun effects(images: List<ImageItem>, offsetMs: Long, lengthMs: Long): List<Effect> =
        images.filter { it.startMs < offsetMs + lengthMs && it.endMs > offsetMs }
            .mapNotNull { item ->
                if (item.tracks.isNotEmpty()) animated(item, offsetMs)
                else frame(item)?.let { OverlayEffect(listOf<TextureOverlay>(TimedImage(it, item, offsetMs))) }
            }

    /**
     * Foto dengan keyframe digambar ulang tiap bingkai. Dua bitmap dipakai bergantian karena
     * BitmapOverlay hanya mengunggah ulang tekstur bila instans bitmap yang dikembalikan berbeda.
     */
    private fun animated(item: ImageItem, offsetMs: Long): Effect? {
        val source = sources.getOrPut(item.id) { decode(item.uri) } ?: return null
        val pair = arrayOf(
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888),
        )
        val blank = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        spare.addAll(pair); spare.add(blank)
        val alpha = item.alpha.coerceIn(0f, 1f)
        val overlay = object : BitmapOverlay() {
            private var firstUs: Long? = null
            private var flip = 0

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val base = firstUs ?: presentationTimeUs.also { firstUs = it }
                val at = offsetMs + (presentationTimeUs - base) / 1000L
                if (!item.visibleAt(at)) return blank
                flip = 1 - flip
                val target = pair[flip]
                draw(target, source, item.at(at - item.startMs))
                return target
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                val base = firstUs ?: presentationTimeUs.also { firstUs = it }
                val at = offsetMs + (presentationTimeUs - base) / 1000L
                val fade = fadeFactor(item.fx, at - item.startMs, item.endMs - item.startMs)
                return StaticOverlaySettings.Builder().setAlphaScale((alpha * fade).coerceIn(0f, 1f)).build()
            }
        }
        return OverlayEffect(listOf<TextureOverlay>(overlay))
    }

    private fun frame(item: ImageItem): Bitmap? {
        if (!frames.containsKey(item.id)) frames[item.id] = compose(item)
        return frames[item.id]
    }

    private fun compose(item: ImageItem): Bitmap? {
        val source = decode(item.uri) ?: return null
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(frame, source, item)
        source.recycle()
        return frame
    }

    /** Menggambar foto ke [frame] (dikosongkan dulu) menurut nilai [item]; dipakai foto tetap dan beranimasi. */
    private fun draw(frame: Bitmap, source: Bitmap, item: ImageItem) {
        frame.eraseColor(0)
        val target = width * item.scale
        val shape = if (source.width <= 0) 1f else source.height.toFloat() / source.width
        val w = target.roundToInt().coerceAtLeast(1)
        val h = (target * shape * item.stretch).roundToInt().coerceAtLeast(1)
        val left = (width * item.x - w / 2f).roundToInt()
        val top = (height * item.y - h / 2f).roundToInt()
        // putaran dan bentuk dipanggang ke bingkai, di sekitar titik tengah foto, agar sama dengan pratinjau
        val canvas = Canvas(frame)
        if (item.rotation != 0f) canvas.rotate(item.rotation, left + w / 2f, top + h / 2f)
        applySkew(canvas, item.skewX, item.skewY, left + w / 2f, top + h / 2f)
        val area = RectF(left.toFloat(), top.toFloat(), (left + w).toFloat(), (top + h).toFloat())
        mask(item.shape, area)?.let { canvas.clipPath(it) }
        val paint = fxPaint(item.fx.colorMatrix(), 1f)
        val blur = blurRadiusPx(item.fx[EffectKind.BLUR.key] ?: 0f, w.toFloat(), h.toFloat())
        val drawn = if (blur >= 0.5f) blurred(source, blur, w, h) else source
        canvas.drawBitmap(drawn, null, Rect(left, top, left + w, top + h), paint)
        if (drawn !== source) drawn.recycle()
    }

    /** Jalur masker dalam bingkai video; null berarti foto tampil utuh. Sama dengan bentuk di pratinjau. */
    private fun mask(shape: PhotoShape, area: RectF): Path? = when (shape) {
        PhotoShape.RECT -> null
        PhotoShape.ROUNDED -> Path().apply {
            val radius = photoCornerRadius(minOf(area.width(), area.height()))
            addRoundRect(area, radius, radius, Path.Direction.CW)
        }
        PhotoShape.CIRCLE -> Path().apply { addOval(area, Path.Direction.CW) }
    }

    /** Sumber diperkecil secukupnya agar hemat memori; null bila berkas tidak terbaca. */
    private fun decode(uri: String): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val parsed = Uri.parse(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        val enough = maxOf(width, 720)
        while (bounds.outWidth / (sample * 2) >= enough) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

    private companion object {
        val PAINT = Paint(Paint.FILTER_BITMAP_FLAG)
    }
}

/** Bingkai tetap, hanya transparansinya yang berubah mengikuti waktu tampil. */
@OptIn(UnstableApi::class)
private class TimedImage(
    private val frame: Bitmap,
    private val item: ImageItem,
    private val offsetMs: Long,
) : TextureOverlay() {
    private val inner: BitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(frame)
    private val shown = settings(item.alpha)
    private val hidden = settings(0f)
    private val fades = item.fx.containsKey(EffectKind.FADE_IN.key) || item.fx.containsKey(EffectKind.FADE_OUT.key)
    private var firstUs: Long? = null

    private fun settings(alpha: Float) = StaticOverlaySettings.Builder()
        .setAlphaScale(alpha.coerceIn(0f, 1f))
        .build()

    override fun configure(videoSize: Size) {
        inner.configure(videoSize)
    }

    override fun getTextureId(presentationTimeUs: Long): Int = inner.getTextureId(presentationTimeUs)

    override fun getTextureSize(presentationTimeUs: Long): Size = inner.getTextureSize(presentationTimeUs)

    // BitmapOverlay membalik sumbu Y (Android ke OpenGL); tanpa diteruskan, foto terbalik di ekspor.
    override fun getVertexTransformation(presentationTimeUs: Long): FloatArray =
        inner.getVertexTransformation(presentationTimeUs)

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val base = firstUs ?: presentationTimeUs.also { firstUs = it }
        val at = offsetMs + (presentationTimeUs - base) / 1000
        if (!item.visibleAt(at)) return hidden
        if (!fades) return shown
        return settings(item.alpha * fadeFactor(item.fx, at - item.startMs, item.endMs - item.startMs))
    }

    // bingkai dimiliki PhotoFrames, jadi hanya tekstur di sini yang dilepas
    override fun release() {
        inner.release()
    }
}

/** Bingkai video overlay diekspor per klip, mirip PhotoFrames. */
@OptIn(UnstableApi::class)
class VideoFrames(private val context: Context, private val width: Int, private val height: Int) {
    private val retrievers = HashMap<Long, MediaMetadataRetriever?>()
    private val transparent = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    fun release() {
        retrievers.values.forEach { it?.release() }
        retrievers.clear()
    }

    fun effects(videos: List<VideoItem>, offsetMs: Long, lengthMs: Long): List<Effect> =
        videos.filter { it.startMs < offsetMs + lengthMs && it.endMs > offsetMs }
            .mapNotNull { item -> overlay(item, offsetMs) }

    private fun retriever(item: VideoItem): MediaMetadataRetriever? {
        if (!retrievers.containsKey(item.id)) {
            val r = runCatching {
                MediaMetadataRetriever().apply { setDataSource(context, android.net.Uri.parse(item.uri)) }
            }.getOrNull()
            retrievers[item.id] = r
        }
        return retrievers[item.id]
    }

    private fun overlay(item: VideoItem, offsetMs: Long): Effect? {
        val r = retriever(item) ?: return null
        val bitmapOverlay = object : androidx.media3.effect.BitmapOverlay() {
            private var firstUs: Long? = null

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val base = firstUs ?: presentationTimeUs.also { firstUs = it }
                val at = offsetMs + (presentationTimeUs - base) / 1000L
                if (!item.visibleAt(at)) return transparent
                val frameTimeUs = (item.offsetMs + (at - item.startMs)) * 1000L
                val frame = runCatching {
                    r.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                }.getOrNull() ?: return transparent
                val a = item.at(at - item.startMs)
                val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(out)
                if (a.rotation != 0f) canvas.rotate(a.rotation, width * a.x, height * a.y)
                val target = width * a.scale
                val shape = if (frame.width <= 0) 1f else frame.height.toFloat() / frame.width
                val w = target.roundToInt().coerceAtLeast(1)
                val h = (target * shape * a.stretch).roundToInt().coerceAtLeast(1)
                val left = (width * a.x - w / 2f).roundToInt()
                val top = (height * a.y - h / 2f).roundToInt()
                applySkew(canvas, a.skewX, a.skewY, width * a.x, height * a.y)
                val fade = fadeFactor(a.fx, at - item.startMs, item.endMs - item.startMs)
                val paint = fxPaint(a.fx.colorMatrix(), a.alpha * fade)
                val blur = blurRadiusPx(a.fx[EffectKind.BLUR.key] ?: 0f, w.toFloat(), h.toFloat())
                val drawn = if (blur >= 0.5f) blurred(frame, blur, w, h) else frame
                canvas.drawBitmap(drawn, null, android.graphics.Rect(left, top, left + w, top + h), paint)
                if (drawn !== frame) drawn.recycle()
                frame.recycle()
                return out
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                return StaticOverlaySettings.Builder()
                    .setAlphaScale(1f)
                    .build()
            }
        }
        return OverlayEffect(listOf<TextureOverlay>(bitmapOverlay))
    }
}

/**
 * Memiringkan gambar di sekitar titik tengah ([cx], [cy]); dipanggil setelah putaran, sama dengan
 * urutan di pratinjau (`Modifier.skewed`). Tanpa kemiringan tidak melakukan apa pun.
 */
internal fun applySkew(canvas: Canvas, skewX: Float, skewY: Float, cx: Float, cy: Float) {
    if (skewX == 0f && skewY == 0f) return
    val matrix = android.graphics.Matrix()
    matrix.setSkew(
        id.iasryu.editor.domain.skewFactor(skewX),
        id.iasryu.editor.domain.skewFactor(skewY),
        cx, cy,
    )
    canvas.concat(matrix)
}

/** Cat untuk menggambar bitmap dengan matriks warna efek dan [alpha] (0..1). */
internal fun fxPaint(matrix: FloatArray?, alpha: Float): Paint =
    Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (matrix != null) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(matrix))
        this.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    }

/**
 * Blur murah: bitmap diperkecil lalu digambar membesar dengan filter bilinear. Hasilnya dipakai sebagai
 * sumber gambar berukuran [w] x [h]; pemanggil melepasnya bila instansnya berbeda dari [src].
 * Mendekati blur Gauss di pratinjau dengan sigma [radiusPx] / 2.
 */
internal fun blurred(src: Bitmap, radiusPx: Float, w: Int, h: Int): Bitmap {
    val factor = (radiusPx * 1.25f).coerceAtLeast(1f)
    val sw = (w / factor).roundToInt().coerceIn(2, src.width.coerceAtLeast(2))
    val sh = (h / factor).roundToInt().coerceIn(2, src.height.coerceAtLeast(2))
    return Bitmap.createScaledBitmap(src, sw, sh, true)
}
