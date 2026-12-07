package id.iasryu.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.backgroundFitRect
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Latar kanvas pada hasil ekspor, sama seperti pratinjau: warna beserta transparansinya,
 * lalu gambar latar yang menutupi bingkai. Latar dilukis pada bagian bingkai yang tidak
 * ditempati gambar klip, sehingga gambar klip tetap utuh di atasnya.
 *
 * Bila gambar klip memenuhi seluruh bingkai (penuhi bingkai atau rasionya sama) atau
 * ukurannya tidak bisa dibaca, latar tidak digambar agar gambar klip tidak tertutup.
 */
@OptIn(UnstableApi::class)
class BackgroundFrames(private val context: Context, private val width: Int, private val height: Int) {
    private var painted: Pair<String, Bitmap>? = null
    private val framed = HashMap<String, Bitmap>()
    private val aspects = HashMap<String, Pair<Int, Int>?>()

    fun release() {
        painted?.second?.let { if (!it.isRecycled) it.recycle() }
        painted = null
        framed.values.forEach { if (!it.isRecycled) it.recycle() }
        framed.clear()
        aspects.clear()
    }

    fun effects(background: Background, clip: Clip): List<Effect> {
        // klip tersembunyi diekspor hitam penuh; latar tidak boleh menembusnya
        if (clip.hidden) return emptyList()
        // latar bawaan (hitam penuh) sudah sama dengan warna bingkai ekspor
        if (!background.hasImage && background.alpha <= 0.004f) return emptyList()
        if (!background.hasImage && background.alpha >= 0.996f && background.color == BLACK) return emptyList()
        val base = paint(background) ?: return emptyList()
        val picture = withHole(base, clip) ?: return emptyList()
        return listOf(OverlayEffect(listOf<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(picture))))
    }

    /**
     * Berkas PNG latar penuh (di atas hitam). Dipakai sebagai bingkai penutup setelah klip
     * terakhir, supaya hasil ekspor ikut sepanjang objek yang paling belakang.
     */
    fun canvasPng(background: Background, file: File): File? = runCatching {
        val frame = paint(background, overBlack = true) ?: return null
        file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.getOrNull()

    /** Latar seukuran bingkai: warna dengan transparansinya, lalu gambar dengan skala penuh. */
    private fun paint(background: Background, overBlack: Boolean = false): Bitmap? {
        val key = "${background.color}:${background.alpha}:${background.uri}:$overBlack"
        painted?.let { (cached, bitmap) -> if (cached == key && !bitmap.isRecycled) return bitmap }
        painted?.second?.let { if (!it.isRecycled) it.recycle() }
        painted = null
        val alpha = (background.alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        // bingkai latar untuk ekspor dilukis di atas hitam, karena MP4 membuang alfa
        if (overBlack) canvas.drawColor(BLACK)
        val color = Paint().apply { this.color = background.color }
        color.alpha = alpha
        canvas.drawRect(Rect(0, 0, width, height), color)
        if (background.hasImage) {
            val source = decode(background.uri)
            if (source != null) {
                val scale = max(width.toFloat() / source.width, height.toFloat() / source.height)
                val w = (source.width * scale).roundToInt().coerceAtLeast(1)
                val h = (source.height * scale).roundToInt().coerceAtLeast(1)
                val left = (width - w) / 2
                val top = (height - h) / 2
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                paint.alpha = alpha
                canvas.drawBitmap(source, null, Rect(left, top, left + w, top + h), paint)
                source.recycle()
            }
        }
        painted = key to frame
        return frame
    }

    /** Salinan latar yang bagian gambar klipnya dibuat tembus pandang. */    private fun withHole(base: Bitmap, clip: Clip): Bitmap? {
        // penuhi bingkai: gambar klip menutupi seluruh bingkai, latar tidak akan terlihat
        if (clip.crop) return null
        val (sourceWidth, sourceHeight) = aspect(clip) ?: return null
        val area = backgroundFitRect(width, height, sourceWidth, sourceHeight) ?: return null
        val key = "${area.left}:${area.top}:${area.width}:${area.height}"
        framed[key]?.let { if (!it.isRecycled) return it }
        val out = base.copy(Bitmap.Config.ARGB_8888, true) ?: return null
        val clear = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        Canvas(out).drawRect(
            Rect(area.left, area.top, area.left + area.width, area.top + area.height),
            clear,
        )
        framed[key] = out
        return out
    }

    /** Ukuran gambar klip setelah putaran, atau null bila tidak terbaca. */
    private fun aspect(clip: Clip): Pair<Int, Int>? = aspects.getOrPut(clip.uri) {
        runCatching {
            if (clip.isImage) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(Uri.parse(clip.uri))
                    ?.use { BitmapFactory.decodeStream(it, null, options) }
                if (options.outWidth <= 0 || options.outHeight <= 0) null
                else options.outWidth to options.outHeight
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(clip.uri))
                    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()
                    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    when {
                        w == null || h == null || w <= 0 || h <= 0 -> null
                        rotation == 90 || rotation == 270 -> h to w
                        else -> w to h
                    }
                } finally {
                    retriever.release()
                }
            }
        }.getOrNull()
    }

    /** Sumber diperkecil secukupnya agar hemat memori; null bila berkas tidak terbaca. */
    private fun decode(uri: String): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val parsed = Uri.parse(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        val enough = maxOf(width, height)
        while (bounds.outWidth / (sample * 2) >= enough) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

    private companion object {
        const val BLACK = -0x1000000
    }
}
