package id.iasryu.editor.ui.editor

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.withTransform
import id.iasryu.editor.domain.skewFactor

/**
 * Memiringkan isi di sekitar titik tengahnya, di dalam putaran (putaran = luar, skew = dalam).
 * Rumusnya sama dengan `applySkew` pada ekspor: x' = x + kx * (y - cy), y' = y + ky * (x - cx).
 */
internal fun Modifier.skewed(skewX: Float, skewY: Float): Modifier {
    if (skewX == 0f && skewY == 0f) return this
    return drawWithContent {
        val kx = skewFactor(skewX)
        val ky = skewFactor(skewY)
        val cx = size.width / 2f
        val cy = size.height / 2f
        // kolom-utama: indeks 4 = geser x terhadap y, indeks 1 = geser y terhadap x, 12/13 = pergeseran
        val m = Matrix(
            floatArrayOf(
                1f, ky, 0f, 0f,
                kx, 1f, 0f, 0f,
                0f, 0f, 1f, 0f,
                -kx * cy, -ky * cx, 0f, 1f,
            ),
        )
        withTransform({ transform(m) }) { this@drawWithContent.drawContent() }
    }
}
