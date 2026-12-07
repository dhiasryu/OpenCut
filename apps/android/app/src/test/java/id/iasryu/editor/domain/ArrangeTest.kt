package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ArrangeTest {
    private val project = Project(lengthMs = 10_000L)

    @Test fun geserBarisMenukarYangBertumpuk() {
        val two = project.addText(0, "a").addText(1000, "b")
        assertEquals(mapOf(1L to 1, 2L to 0), lanesOf(two.texts))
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
    }

    @Test fun sembunyikanPerObjekDanPerArea() {
        val p = project.addText(0, "a").addAudio("m", 3000, 0)
        assertEquals(0, p.toggleHidden(Track.TEXT).visibleTexts().size)
        assertEquals(0, p.toggleTextHidden(1).visibleTexts().size)
        assertEquals(0, p.toggleAudioHidden(1).audibleAudios().size)
        assertEquals(1, p.audibleAudios().size)
    }

    @Test fun ruangBarisBersamaLintasJenis() {
        val p = project.addText(0, "a").addAudio("m", 3000, 0)
        // teks dan audio bertumpuk, jadi tidak boleh menempati baris yang sama
        assertEquals(2, p.overlayLanes().values.toSet().size)
        // objek boleh dipindah ke baris berapa pun tanpa peduli jenisnya
        val after = p.setOverlayLane(OverlayKind.TEXT, 1, 5).overlayLanes()
        assertEquals(1, after.getValue(overlayKey(OverlayKind.TEXT, 1)))
        assertEquals(2, after.values.toSet().size)
        assertNotEquals(p.overlayLanes()[overlayKey(OverlayKind.AUDIO, 1)], after[overlayKey(OverlayKind.AUDIO, 1)])
        // objek terkunci tidak boleh pindah baris
        val locked = p.toggleTextLock(1)
        assertEquals(locked, locked.setOverlayLane(OverlayKind.TEXT, 1, 3))
    }

    @Test fun satuObjekSatuBarisWalauTidakBertumpuk() {
        // dua teks yang rentangnya tidak bertumpuk tetap masing-masing satu baris
        val two = project.addText(0, "a").addText(4000, "b")
        assertEquals(setOf(0, 1), two.overlayLanes().values.toSet())
        // item yang baru ditambah berada di baris paling atas
        assertEquals(1, two.overlayLanes().getValue(overlayKey(OverlayKind.TEXT, 1)))
        assertEquals(0, two.overlayLanes().getValue(overlayKey(OverlayKind.TEXT, 2)))
        // memindah baris menukar urutannya
        val swapped = two.setOverlayLane(OverlayKind.TEXT, 1, 1)
        assertEquals(2, swapped.overlayLanes().values.toSet().size)
        assertEquals(1, swapped.overlayLanes().getValue(overlayKey(OverlayKind.TEXT, 1)))
        assertEquals(0, swapped.overlayLanes().getValue(overlayKey(OverlayKind.TEXT, 2)))
    }
}
