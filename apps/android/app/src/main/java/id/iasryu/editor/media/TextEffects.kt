package id.iasryu.editor.media

import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.graphics.Typeface
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import id.iasryu.editor.domain.TextItem
import kotlin.math.roundToInt

/**
 * Teks yang tampil pada klip yang dimulai di offsetMs. Tiap teks menjadi satu lapisan
 * agar jumlahnya tidak dibatasi oleh satu shader.
 */
@OptIn(UnstableApi::class)
fun textEffects(texts: List<TextItem>, offsetMs: Long, lengthMs: Long, shortSide: Int): List<Effect> =
    texts.filter { it.content.isNotBlank() && it.startMs < offsetMs + lengthMs && it.endMs > offsetMs }
        .map { OverlayEffect(listOf<TextureOverlay>(TimedText(it, offsetMs, shortSide))) }

@OptIn(UnstableApi::class)
private class TimedText(
    private val item: TextItem,
    private val offsetMs: Long,
    shortSide: Int,
) : TextOverlay() {
    private val span = SpannableString(item.content).apply {
        val pixels = (shortSide / 18f * item.size).roundToInt()
        setSpan(AbsoluteSizeSpan(pixels), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(item.color), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        setSpan(TypefaceSpan(item.font.family), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        val style = (if (item.bold) Typeface.BOLD else 0) or (if (item.italic) Typeface.ITALIC else 0)
        if (style != 0) setSpan(StyleSpan(style), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        if (item.underline) setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
    }
    private val shown = settings(1f)
    private val hidden = settings(0f)
    private var firstUs: Long? = null

    // posisi 0..1 diubah ke koordinat bingkai -1..1 dengan sumbu y ke atas
    private fun settings(alpha: Float) = StaticOverlaySettings.Builder()
        .setBackgroundFrameAnchor(item.x * 2f - 1f, 1f - item.y * 2f)
        .setAlphaScale(alpha)
        .setRotationDegrees(item.rotation)
        .build()

    override fun getText(presentationTimeUs: Long) = span

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val base = firstUs ?: presentationTimeUs.also { firstUs = it }
        val at = offsetMs + (presentationTimeUs - base) / 1000
        return if (item.visibleAt(at)) shown else hidden
    }
}
