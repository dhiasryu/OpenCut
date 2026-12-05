package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioItemTest {
    private val project = Project().append(listOf(Clip("a", 10000, 0, 10000)))
    private val one = project.addAudio("m", 20000, 2000)

    private fun spans(p: Project) = p.audios.map { Triple(it.startMs, it.endMs, it.offsetMs) }

    @Test fun volumeMengikutiFadeDanAkhirVideo() {
        val item = AudioItem(1, "m", 20000, 1000, 21000, volume = 1f, fadeIn = true, fadeOut = true)
        assertEquals(0f, item.gainAt(500, 8000), 0.001f)
        assertEquals(0.5f, item.gainAt(1750, 8000), 0.001f)
        assertEquals(1f, item.gainAt(4000, 8000), 0.001f)
        assertEquals(0.5f, item.gainAt(7250, 8000), 0.001f)
        assertEquals(0f, item.gainAt(8000, 8000), 0.001f)
    }

    @Test fun pegangan() {
        val moved = one.setAudioStart(1, 5000)
        assertEquals(listOf(Triple(5000L, 22000L, 3000L)), spans(moved))
        // tidak bisa ditarik melewati awal berkas
        assertEquals(listOf(Triple(2000L, 22000L, 0L)), spans(moved.setAudioStart(1, 0)))
        assertEquals(listOf(Triple(2000L, 10000L, 0L)), spans(one.setAudioEnd(1, 99999)))
    }

    @Test fun belahMelanjutkanPosisiBerkas() {
        val split = one.updateAudio(1) { it.copy(fadeIn = true, fadeOut = true) }.splitAudio(1, 5000)
        assertEquals(listOf(Triple(2000L, 5000L, 0L), Triple(5000L, 22000L, 3000L)), spans(split))
        assertEquals(listOf(true to false, false to true), split.audios.map { it.fadeIn to it.fadeOut })
    }

    @Test fun titikMulaiBerkasBisaDikembalikan() {
        val back = one.setAudioOffset(1, 19000).setAudioOffset(1, 0)
        assertEquals(spans(one), spans(back))
    }
}
