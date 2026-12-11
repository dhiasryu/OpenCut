package id.iasryu.editor.media

import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.CharacterStyle
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import id.iasryu.editor.domain.TextFont
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.at
import kotlin.math.roundToInt

/**
 * Teks yang tampil pada klip yang dimulai di offsetMs. Tiap teks menjadi satu lapisan
 * agar jumlahnya tidak dibatasi oleh satu shader. Teks bergaris tepi memakai dua lapisan:
 * garis tepi di bawah, isi teks di atasnya.
 */
@OptIn(UnstableApi::class)
fun textEffects(texts: List<TextItem>, offsetMs: Long, lengthMs: Long, shortSide: Int): List<Effect> =
    texts.filter { it.content.isNotBlank() && it.startMs < offsetMs + lengthMs && it.endMs > offsetMs }
        .flatMap { item ->
            val layers: List<Effect> = if (item.outline > 0f) {
                listOf(
                    OverlayEffect(listOf<TextureOverlay>(TimedText(item, offsetMs, shortSide, outline = true))),
                    OverlayEffect(listOf<TextureOverlay>(TimedText(item, offsetMs, shortSide))),
                )
            } else {
                listOf(OverlayEffect(listOf<TextureOverlay>(TimedText(item, offsetMs, shortSide))))
            }
            layers
        }

@OptIn(UnstableApi::class)
private class TimedText(
    private val item: TextItem,
    private val offsetMs: Long,
    private val shortSide: Int,
    private val outline: Boolean = false,
) : TextOverlay() {
    // ukuran beranimasi dibulatkan per 2% agar teks tidak digambar ulang tiap bingkai
    private val spans = HashMap<Int, SpannableString>()

    private fun spanFor(size: Float): SpannableString =
        spans.getOrPut((size * 50f).roundToInt()) { buildSpan((size * 50f).roundToInt() / 50f) }

    private fun buildSpan(size: Float): SpannableString = SpannableString(item.content).apply {
        val pixels = (shortSide / 18f * size).roundToInt().coerceAtLeast(1)
        setSpan(AbsoluteSizeSpan(pixels), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(if (outline) item.outlineColor else item.color), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        // huruf dari penyimpanan ponsel dipakai langsung; tanpa itu memakai keluarga sistem
        val custom = item.fontPath?.let { Fonts.typeface(it) }
        if (custom != null) {
            setSpan(CustomFontSpan(custom), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        } else {
            setSpan(TypefaceSpan(family(item)), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        }
        if (item.bold || item.italic) {
            val style = when {
                item.bold && item.italic -> Typeface.BOLD_ITALIC
                item.bold -> Typeface.BOLD
                else -> Typeface.ITALIC
            }
            setSpan(StyleSpan(style), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        }
        if (item.underline) setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        if (outline) {
            setSpan(StrokeSpan(pixels * item.outline, item.outlineColor), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        } else if (item.shadow > 0f) {
            setSpan(ShadowSpan(pixels * item.shadow, pixels * 0.08f, item.shadowColor), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        }
    }
    private val animated = item.tracks.isNotEmpty()
    private val staticShown = settings(item, 1f)
    private val hidden = settings(item, 0f)
    private var firstUs: Long? = null

    private fun timeOf(presentationTimeUs: Long): Long {
        val base = firstUs ?: presentationTimeUs.also { firstUs = it }
        return offsetMs + (presentationTimeUs - base) / 1000
    }

    // posisi 0..1 diubah ke koordinat bingkai -1..1 dengan sumbu y ke atas
    private fun settings(at: TextItem, alpha: Float) = StaticOverlaySettings.Builder()
        .setBackgroundFrameAnchor(at.x * 2f - 1f, 1f - at.y * 2f)
        .setAlphaScale(alpha)
        .setRotationDegrees(at.rotation)
        .build()

    override fun getText(presentationTimeUs: Long): SpannableString {
        if (!animated) return spanFor(item.size)
        return spanFor(item.at(timeOf(presentationTimeUs) - item.startMs).size)
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val at = timeOf(presentationTimeUs)
        if (!item.visibleAt(at)) return hidden
        return if (animated) settings(item.at(at - item.startMs), 1f) else staticShown
    }
}

private fun family(item: TextItem): String = when (item.font) {
    TextFont.SANS -> "sans-serif"
    TextFont.SERIF -> "serif"
    TextFont.MONO -> "monospace"
    TextFont.CURSIVE -> "cursive"
}

/** Huruf hasil pemindaian penyimpanan ponsel pada hasil ekspor. */
private class CustomFontSpan(private val typeface: Typeface) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {
        tp.typeface = typeface
    }
}

/** Huruf digambar sebagai garis tepi saja; dipakai lapisan di bawah isi teks. */
private class StrokeSpan(private val width: Float, private val color: Int) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {
        tp.clearShadowLayer()
        tp.style = Paint.Style.STROKE
        tp.strokeWidth = width
        tp.strokeJoin = Paint.Join.ROUND
        tp.strokeCap = Paint.Cap.ROUND
        tp.color = color
    }
}

/** Bayangan huruf pada hasil ekspor. */
private class ShadowSpan(private val radius: Float, private val dy: Float, private val color: Int) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {
        tp.setShadowLayer(radius, 0f, dy, color)
    }
}
