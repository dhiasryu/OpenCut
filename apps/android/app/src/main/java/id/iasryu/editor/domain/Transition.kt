package id.iasryu.editor.domain

const val TRANSITION_MS = 600L

enum class Transition(val label: String) { NONE("Tanpa"), FADE("Fade"), ZOOM("Zoom"), SLIDE("Geser") }

/** Tampilan bingkai pada satu saat. offsetX 1 berarti bergeser selebar bingkai. */
data class FrameLook(val brightness: Float = 1f, val scale: Float = 1f, val offsetX: Float = 0f)

/** Efek masuk di awal video dan efek keluar di akhir video. */
fun frameLook(intro: Transition, outro: Transition, positionMs: Long, totalMs: Long): FrameLook {
    val length = minOf(TRANSITION_MS, totalMs / 2).coerceAtLeast(1L)
    // 0 = efek penuh, 1 = tampilan normal
    val enter = (positionMs.toFloat() / length).coerceIn(0f, 1f)
    val leave = ((totalMs - positionMs).toFloat() / length).coerceIn(0f, 1f)
    var look = FrameLook()
    if (enter < 1f) look = look.apply(intro, enter, 1f)
    if (leave < 1f) look = look.apply(outro, leave, -1f)
    return look
}

private fun FrameLook.apply(type: Transition, amount: Float, direction: Float): FrameLook {
    val rest = (1f - amount) * (1f - amount)
    return when (type) {
        Transition.NONE -> this
        Transition.FADE -> copy(brightness = brightness * amount)
        Transition.ZOOM -> copy(scale = scale * (1f + 0.3f * rest))
        Transition.SLIDE -> copy(offsetX = offsetX + direction * rest)
    }
}
