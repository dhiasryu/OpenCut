package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EffectsTest {
    private fun apply(m: FloatArray, r: Float, g: Float, b: Float): Triple<Float, Float, Float> = Triple(
        m[0] * r + m[1] * g + m[2] * b + m[4],
        m[5] * r + m[6] * g + m[7] * b + m[9],
        m[10] * r + m[11] * g + m[12] * b + m[14],
    )

    @Test fun tanpaEfekWarnaTidakAdaMatriks() {
        assertNull(emptyMap<String, Float>().colorMatrix())
        assertNull(mapOf(EffectKind.BLUR.key to 0.5f, EffectKind.FADE_IN.key to 1000f).colorMatrix())
    }

    @Test fun negatifPenuhMembalikWarna() {
        val m = mapOf(EffectKind.NEGATIVE.key to 1f).colorMatrix()!!
        val (r, g, b) = apply(m, 255f, 0f, 100f)
        assertEquals(0f, r, 0.01f); assertEquals(255f, g, 0.01f); assertEquals(155f, b, 0.01f)
    }

    @Test fun kecerahanMenambahOffset() {
        val m = mapOf(EffectKind.BRIGHTNESS.key to 0.2f).colorMatrix()!!
        assertEquals(51f + 10f, apply(m, 10f, 10f, 10f).first, 0.01f)
    }

    @Test fun hitamPutihMembuatKanalSama() {
        val m = mapOf(EffectKind.GRAYSCALE.key to 1f).colorMatrix()!!
        val (r, g, b) = apply(m, 200f, 50f, 10f)
        assertEquals(r, g, 0.01f); assertEquals(g, b, 0.01f)
    }

    @Test fun kontrasMenjaga128Tetap() {
        val m = mapOf(EffectKind.CONTRAST.key to 0.5f).colorMatrix()!!
        assertEquals(128f, apply(m, 128f, 128f, 128f).first, 0.01f)
    }

    @Test fun fadeInDanFadeOut() {
        val fx = mapOf(EffectKind.FADE_IN.key to 1000f, EffectKind.FADE_OUT.key to 2000f)
        assertEquals(0f, fadeFactor(fx, 0, 10000), 0f)
        assertEquals(0.5f, fadeFactor(fx, 500, 10000), 0.001f)
        assertEquals(1f, fadeFactor(fx, 5000, 10000), 0f)
        assertEquals(0.5f, fadeFactor(fx, 9000, 10000), 0.001f)
        assertEquals(1f, fadeFactor(emptyMap(), 0, 10000), 0f)
    }

    @Test fun jariJariBlurMengikutiSisiPendek() {
        assertEquals(0f, blurRadiusPx(0f, 100f, 50f), 0f)
        assertEquals(2.5f, blurRadiusPx(1f, 100f, 50f), 0.001f)
    }
}
