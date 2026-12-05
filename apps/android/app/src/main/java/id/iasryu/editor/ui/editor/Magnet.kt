package id.iasryu.editor.ui.editor

import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import id.iasryu.editor.domain.snapToSecond

private const val SNAP_MAX_MS = 150L

/** Magnet detik dengan getaran halus saat baru menempel. */
internal class Magnet(private val thresholdMs: Long, private val haptic: HapticFeedback) {
    private var held = -1L

    fun snap(ms: Long): Long {
        val target = snapToSecond(ms, thresholdMs)
        val snapped = target % 1000L == 0L
        if (snapped && target != held) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        held = if (snapped) target else -1L
        return target
    }

    /** Untuk item yang digeser utuh: menempel pada awalnya, atau bila tidak, pada akhirnya. */
    fun snapMove(startMs: Long, lengthMs: Long): Long {
        if (snapToSecond(startMs, thresholdMs) % 1000L == 0L) return snap(startMs)
        return snap(startMs + lengthMs) - lengthMs
    }
}

@Composable
internal fun rememberMagnet(): Magnet {
    val pxPerMs = with(LocalDensity.current) { LocalSecond.current.toPx() } / 1000f
    val reach = with(LocalDensity.current) { 8.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    return remember(pxPerMs, haptic) { Magnet(minOf((reach / pxPerMs).toLong(), SNAP_MAX_MS), haptic) }
}
