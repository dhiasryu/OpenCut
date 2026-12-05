package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrangeTest {
    private val a = Clip("a", 5000, 0, 5000)
    private val b = Clip("b", 5000, 0, 5000)
    private val project = Project().append(listOf(a, b))

    @Test fun geserBarisMenukarYangBertumpuk() {
        val two = project.addText(0, "a").addText(1000, "b")
        assertEquals(mapOf(1L to 0, 2L to 1), lanesOf(two.texts))
        val swapped = two.setTextLane(1, 1)
        assertEquals(mapOf(1L to 1, 2L to 0), lanesOf(swapped.texts))
        assertEquals(listOf(1L, 2L), swapped.textsInDrawOrder().map { it.id })
    }

    @Test fun pindahKeBarisBaruTanpaTumpukan() {
        val two = project.addText(0, "a").addText(6000, "b")
        assertEquals(mapOf(1L to 1, 2L to 0), lanesOf(two.setTextLane(1, 1).texts))
    }

    @Test fun itemTerkunciTidakBerubah() {
        val locked = project.addText(1000, "a").toggleTextLock(1)
        assertEquals(locked, locked.moveText(1, 5000))
        assertEquals(locked, locked.removeText(1))
        assertEquals(locked, locked.splitText(1, 2000))
        val clip = project.copy(selected = 0).toggleClipLock()
        assertEquals(clip, clip.removeSelected())
        assertEquals(clip, clip.trim(0, 0, 2000))
        assertEquals(listOf(false, true), clip.updateAll { it.copy(crop = true) }.clips.map { it.crop })
    }

    @Test fun sembunyikanPerObjekDanPerArea() {
        val p = project.addText(0, "a").addAudio("m", 3000, 0)
        val clip = p.copy(selected = 0).toggleClipHidden()
        assertEquals(listOf(0f, 1f), listOf(clip.clipVolume(0), clip.clipVolume(1)))
        assertEquals(0f, p.toggleHidden(Track.VIDEO).clipVolume(1), 0f)
        assertEquals(0, p.toggleTextHidden(1).visibleTexts().size)
        assertEquals(0, p.toggleAudioHidden(1).audibleAudios().size)
        assertEquals(1, p.audibleAudios().size)
    }

    @Test fun sisipGantiDanSambungan() {
        val c = Clip("c", 2000, 0, 2000)
        assertEquals(listOf("a", "c", "b"), project.insert(1, listOf(c)).clips.map { it.uri })
        assertEquals(listOf(2000L, 5000L), project.replaceClip(0, c).clips.map { it.lengthMs })
        val joined = project.setBoundary(1, Transition.FADE)
        assertEquals(listOf(Transition.NONE to Transition.FADE, Transition.FADE to Transition.NONE),
            joined.clips.map { it.intro to it.outro })
    }
}
