package id.iasryu.editor.ui.editor

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import id.iasryu.editor.domain.EffectKind
import id.iasryu.editor.domain.blurRadiusPx

/**
 * Efek pratinjau, memakai rumus yang sama dengan ekspor (domain/Effects.kt).
 * Blur Gauss hanya tampil di Android 12 ke atas; di bawahnya pratinjau tanpa blur, ekspor tetap diblur.
 */
internal fun Modifier.fxBlur(fx: Map<String, Float>): Modifier {
    val amount = fx[EffectKind.BLUR.key] ?: 0f
    if (amount <= 0.001f) return this
    return graphicsLayer {
        val radius = blurRadiusPx(amount, size.width, size.height) / 2f
        if (radius >= 0.5f) renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    }
}

/** Matriks warna efek untuk isi apa pun (termasuk PlayerView); tanpa efek warna tidak mengubah apa-apa. */
internal fun Modifier.fxColor(matrix: FloatArray?): Modifier {
    if (matrix == null) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrix)) }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
}
