package id.iasryu.editor.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import id.iasryu.editor.domain.Background
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Latar kanvas pada hasil ekspor: warna penuh, lalu gambar latar dengan skala penuh.
 * Latar dilukis di atas hitam karena video MP4 tidak menyimpan kanal alfa, lalu
 * disimpan sebagai PNG yang menjadi bingkai acuan sepanjang video.
 */
class BackgroundFrames(private val context: Context, private val width: Int, private val height: Int) {
    private var painted: Pair<String, Bitmap>? = null

    fun release() {
        painted?.second?.let { if (!it.isRecycled) it.recycle() }
        painted = null
    }

    /** Menulis latar kanvas seukuran bingkai ke berkas JPEG (lebih cepat dari PNG). */
    fun file(background: Background, target: File): File? = runCatching {
        val frame = paint(background) ?: return null
        target.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        target
    }.getOrNull()

    /** Latar seukuran bingkai: warna, lalu gambar dengan skala penuh. */
    private fun paint(background: Background): Bitmap? {
        val key = "${background.color}:${background.uri}"
        painted?.let { (cached, bitmap) -> if (cached == key && !bitmap.isRecycled) return bitmap }
        painted?.second?.let { if (!it.isRecycled) it.recycle() }
        painted = null
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        canvas.drawColor(background.color)
        if (background.hasImage) {
            val source = decode(background.uri)
            if (source != null) {
                val scale = max(width.toFloat() / source.width, height.toFloat() / source.height)
                val w = (source.width * scale).roundToInt().coerceAtLeast(1)
                val h = (source.height * scale).roundToInt().coerceAtLeast(1)
                val left = (width - w) / 2
                val top = (height - h) / 2
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(source, null, Rect(left, top, left + w, top + h), paint)
                source.recycle()
            }
        }
        painted = key to frame
        return frame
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
}
