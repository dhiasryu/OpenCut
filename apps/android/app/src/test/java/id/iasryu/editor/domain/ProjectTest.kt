package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectTest {
    private val project = Project(lengthMs = 10_000L)

    @Test fun proyekBaruPunyaKanvasAwal() {
        val empty = Project()
        assertEquals(CANVAS_MIN_MS, empty.totalMs)
        assertTrue(empty.isEmpty)
        assertEquals(1, empty.clips.size)
        assertTrue(empty.clips.single().isCanvas)
    }

    @Test fun panjangKanvasMengikutiPengaturan() {
        assertEquals(10_000L, project.totalMs)
        assertEquals(0L, project.offsetOf(0))
    }

    @Test fun objekPalingBelakangMenentukanPanjang() {
        val p = project.addText(1000, "a").setTextEnd(1, 14_000L)
        assertEquals(14_000L, p.totalMs)
        // kanvas tidak menyusut di bawah panjang yang dipilih
        val short = project.setTextEnd(1, 0L)
        assertEquals(10_000L, short.totalMs)
    }

    @Test fun posisiPemutarSelaluDiKanvas() {
        assertEquals(0 to 1000L, project.locate(1000))
        assertEquals(0 to 10_000L, project.locate(99_999))
        assertEquals(0 to 0L, project.locate(-5))
    }

    @Test fun fotoDanVideoIkutMemanjangkanVideo() {
        val withPhoto = project.addImage("f", 1000).setImageEnd(1, 12_000L)
        assertEquals(12_000L, withPhoto.totalMs)
        val withVideo = project.addVideo("v", 9000, 1000)
        assertTrue(withVideo.totalMs >= 4000L)
    }

    @Test fun audioTidakMemanjangkanVideo() {
        assertEquals(10_000L, project.addAudio("m", 9000, 0).totalMs)
    }
}
