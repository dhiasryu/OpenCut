package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TextItemTest {
    private val project = Project().append(listOf(Clip("a", 4000, 0, 4000), Clip("b", 6000, 0, 6000)))

    private fun ranges(p: Project) = p.texts.map { it.startMs to it.endMs }

    @Test fun tambahDibatasiPanjangVideo() {
        assertEquals(listOf(1000L to 4000L), ranges(project.addText(1000, "a")))
        assertEquals(listOf(9500L to 10000L), ranges(project.addText(10000, "a")))
    }

    @Test fun geserDanTarikPegangan() {
        val one = project.addText(1000, "a")
        assertEquals(listOf(7000L to 10000L), ranges(one.moveText(1, 99999)))
        assertEquals(listOf(3500L to 4000L), ranges(one.setTextStart(1, 99999)))
        assertEquals(listOf(1000L to 1500L), ranges(one.setTextEnd(1, 0)))
        // pegangan kanan tidak lagi dibatasi akhir klip: teks yang paling belakang
        // memanjangkan video, sisanya diisi latar kanvas
        assertEquals(listOf(1000L to 99999L), ranges(one.setTextEnd(1, 99999)))
    }

    @Test fun belahDanDuplikat() {
        val one = project.addText(1000, "a")
        assertEquals(listOf(1000L to 2000L, 2000L to 4000L), ranges(one.splitText(1, 2000)))
        assertEquals(one, one.splitText(1, 1200))
        assertEquals(listOf(1L, 2L), one.duplicateText(1).texts.map { it.id })
        assertEquals(emptyList<TextItem>(), one.removeText(1).texts)
    }

    @Test fun teksBertumpukPindahBaris() {
        val p = project.addText(0, "a").addText(1000, "b").addText(3000, "c")
        assertEquals(mapOf(1L to 0, 2L to 1, 3L to 0), lanesOf(p.texts))
    }

    @Test fun teksTetapTerjangkauSetelahKlipDihapus() {
        // panjang video mengikuti teks, jadi teks tidak perlu ditarik kembali saat klip dihapus
        val p = project.addText(8000, "a").copy(selected = 1).removeSelected()
        assertEquals(listOf(8000L to 10000L), ranges(p))
        assertEquals(10000L, p.totalMs)
    }
}
