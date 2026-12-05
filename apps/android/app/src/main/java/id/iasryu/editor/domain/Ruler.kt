package id.iasryu.editor.domain

import kotlin.math.abs

/*
 * Perhitungan penggaris waktu dan magnet detik.
 */

private val MINOR_STEPS = listOf(100L, 200L, 500L, 1000L, 2000L, 5000L, 10_000L, 30_000L)
private val LABEL_STEPS = listOf(1000L, 2000L, 5000L, 10_000L, 30_000L, 60_000L, 120_000L)

/** Jarak antar garis kecil terkecil yang masih berjarak minimal minGap piksel. */
fun minorStep(pxPerMs: Float, minGap: Float) =
    MINOR_STEPS.firstOrNull { it * pxPerMs >= minGap } ?: MINOR_STEPS.last()

/** Jarak antar angka detik. */
fun labelStep(pxPerMs: Float, minGap: Float) =
    LABEL_STEPS.firstOrNull { it * pxPerMs >= minGap } ?: LABEL_STEPS.last()

/** Menarik posisi ke detik bulat terdekat bila jaraknya tidak lebih dari thresholdMs. */
fun snapToSecond(ms: Long, thresholdMs: Long): Long {
    val nearest = (ms + 500) / 1000 * 1000
    return if (abs(ms - nearest) <= thresholdMs) nearest else ms
}
