package id.iasryu.editor.media

import android.graphics.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.RgbMatrix
import id.iasryu.editor.domain.FrameLook
import id.iasryu.editor.domain.Transition
import id.iasryu.editor.domain.frameLook

/** Efek masuk/keluar untuk satu klip yang dimulai pada offsetMs di timeline. */
@OptIn(UnstableApi::class)
fun transitionEffects(intro: Transition, outro: Transition, offsetMs: Long, totalMs: Long): List<Effect> {
    if (intro == Transition.NONE && outro == Transition.NONE) return emptyList()
    var firstUs: Long? = null
    fun lookAt(timeUs: Long): FrameLook {
        val base = firstUs ?: timeUs.also { firstUs = it }
        return frameLook(intro, outro, offsetMs + (timeUs - base) / 1000, totalMs)
    }
    val move = MatrixTransformation { timeUs ->
        val look = lookAt(timeUs)
        Matrix().apply {
            postScale(look.scale, look.scale)
            // koordinat bingkai berkisar -1 sampai 1
            postTranslate(look.offsetX * 2f, 0f)
        }
    }
    val fade = RgbMatrix { timeUs, _ ->
        val b = lookAt(timeUs).brightness
        floatArrayOf(b, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 1f)
    }
    return listOf(move, fade)
}

/** Gambar video disembunyikan; teks yang digambar setelahnya tetap tampil. */
@OptIn(UnstableApi::class)
fun blackPicture(): Effect = RgbMatrix { _, _ ->
    floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f)
}
