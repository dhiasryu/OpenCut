package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageItemTest {
    private val project = Project().append(listOf(Clip("a", 4000, 0, 4000), Clip("b", 6000, 0, 6000)))

    private fun ranges(p: Project) = p.images.map { it.startMs to it.endMs }

    @Test fun tambahFotoDibatasiPanjangVideo() {
        assertEquals(listOf(1000L to 4000L), ranges(project.addImage("f1", 1000)))
        assertEquals(listOf(9500L to 10000L), ranges(project.addImage("f1", 99999)))
        // video kosong belum bisa menampung foto
        assertEquals(emptyList<ImageItem>(), Project().addImage("f", 0).images)
    }

    @Test fun geserDanTarikPegangan() {
        val one = project.addImage("f1", 1000)
        assertEquals(listOf(7000L to 10000L), ranges(one.moveImage(1, 99999)))
        assertEquals(listOf(3500L to 4000L), ranges(one.setImageStart(1, 99999)))
        assertEquals(listOf(1000L to 1500L), ranges(one.setImageEnd(1, 0)))
        // pegangan kanan tidak lagi dibatasi akhir klip: foto yang paling belakang
        // memanjangkan video, sisanya diisi latar kanvas
        assertEquals(listOf(1000L to 99999L), ranges(one.setImageEnd(1, 99999)))
    }

    @Test fun duplikatDanHapus() {
        val one = project.addImage("f1", 1000)
        val two = one.duplicateImage(1)
        assertEquals(listOf(1L, 2L), two.images.map { it.id })
        assertTrue(two.images.last().x > two.images.first().x)
        assertEquals(emptyList<ImageItem>(), one.removeImage(1).images)
    }

    @Test fun fotoBertumpukPindahBaris() {
        val p = project.addImage("a", 0).addImage("b", 1000).addImage("c", 3000)
        assertEquals(mapOf(1L to 0, 2L to 1, 3L to 0), lanesOf(p.images))
    }

    @Test fun barisAtasTampilPalingDepan() {
        val p = project.addImage("a", 0).addImage("b", 1000)
        // id 1 di baris atas, sehingga digambar terakhir (paling depan)
        assertEquals(listOf(2L, 1L), p.imagesInDrawOrder().map { it.id })
        assertEquals(listOf(2L, 1L), p.visibleImages().map { it.id })
    }

    @Test fun fotoBisaDisembunyikan() {
        val satu = project.addImage("a", 0)
        assertEquals(emptyList<ImageItem>(), satu.toggleHidden(Track.IMAGE).visibleImages())
        assertEquals(emptyList<ImageItem>(), satu.toggleImageHidden(1).visibleImages())
    }

    @Test fun fotoTerkunciTidakBerubah() {
        val p = project.addImage("a", 1000).toggleImageLock(1)
        assertEquals(p, p.moveImage(1, 5000))
        assertEquals(p, p.removeImage(1))
        assertEquals(p, p.setImageEnd(1, 9000))
    }

    @Test fun fotoTetapTerjangkauSetelahKlipDihapus() {
        // panjang video mengikuti foto, jadi foto tidak perlu ditarik kembali saat klip dihapus
        val p = project.addImage("a", 8000).copy(selected = 1).removeSelected()
        assertEquals(listOf(8000L to 10000L), ranges(p))
        assertEquals(10000L, p.totalMs)
    }

    @Test fun gantiBerkasMempertahankanPengaturan() {
        val p = project.addImage("lama", 1000).updateImage(1) { it.copy(scale = 0.8f, alpha = 0.5f) }
        val next = p.replaceImage(1, "baru")
        assertEquals(listOf(1000L to 4000L), ranges(next))
        assertEquals("baru", next.images.single().uri)
        assertEquals(0.8f, next.images.single().scale)
        assertEquals(0.5f, next.images.single().alpha)
    }

    @Test fun putaranIkutTerbawaSaatDigeserDanDiduplikat() {
        val p = project.addImage("a", 1000).updateImage(1) { it.copy(rotation = -90f) }
        assertEquals(-90f, p.images.single().rotation)
        assertEquals(-90f, p.moveImage(1, 5000).images.single().rotation)
        assertEquals(-90f, p.duplicateImage(1).images.last().rotation)
        assertEquals(0f, p.updateImage(1) { it.copy(rotation = 0f) }.images.single().rotation)
    }

    @Test fun potongFotoMenjadiDua() {
        val p = project.addImage("a", 1000).updateImage(1) { it.copy(scale = 0.8f, alpha = 0.6f) }
        assertTrue(p.canSplitImage(1, 2500))
        val split = p.splitImage(1, 2500)
        assertEquals(listOf(1000L to 2500L, 2500L to 4000L), ranges(split))
        assertEquals(listOf(0.8f, 0.8f), split.images.map { it.scale })
        assertEquals(listOf(0.6f, 0.6f), split.images.map { it.alpha })
        // semuanya di baris yang sama karena tidak bertumpuk
        assertEquals(listOf(0, 0), lanesOf(split.images).values.toList())
    }

    @Test fun potongFotoDitolakBilaTerlaluPendekAtauTerkunci() {
        val p = project.addImage("a", 1000)
        assertFalse(p.canSplitImage(1, 1200))
        assertFalse(p.canSplitImage(1, 3900))
        assertEquals(p, p.splitImage(1, 1200))
        val locked = p.toggleImageLock(1)
        assertFalse(locked.canSplitImage(1, 2500))
        assertEquals(locked, locked.splitImage(1, 2500))
    }

    @Test fun potongFotoHanyaMemotongBagianSendiri() {
        val p = project.addImage("a", 0).updateImage(1) { it.copy(endMs = 2500) }
            .addImage("b", 2500)
        val split = p.splitImage(1, 2000)
        assertEquals(listOf(1L to (0L to 2000L), 2L to (2500L to 5500L), 3L to (2000L to 2500L)),
            split.images.map { it.id to (it.startMs to it.endMs) }.sortedBy { it.first })
        assertEquals("a", split.images.first { it.id == 3L }.uri)
    }

    @Test fun bentukFotoBawaanKotak() {
        assertEquals(PhotoShape.RECT, project.addImage("a", 1000).images.single().shape)
    }

    @Test fun bentukFotoIkutSaatDigeserDiduplikatDanDipisah() {
        val p = project.addImage("a", 1000).updateImage(1) { it.copy(shape = PhotoShape.CIRCLE) }
        assertEquals(PhotoShape.CIRCLE, p.moveImage(1, 5000).images.single().shape)
        assertEquals(PhotoShape.CIRCLE, p.duplicateImage(1).images.last().shape)
        assertEquals(listOf(PhotoShape.CIRCLE, PhotoShape.CIRCLE), p.splitImage(1, 2500).images.map { it.shape })
        assertEquals(PhotoShape.ROUNDED, p.updateImage(1) { it.copy(shape = PhotoShape.ROUNDED) }.images.single().shape)
        // foto terkunci tidak berubah bentuk
        val terkunci = p.toggleImageLock(1)
        assertEquals(terkunci, terkunci.updateImage(1) { it.copy(shape = PhotoShape.ROUNDED) })
    }

    @Test fun jariJariSudutMengikutiSisiTerpendek() {
        assertEquals(18f, photoCornerRadius(100f), 0.001f)
        assertEquals(9f, photoCornerRadius(50f), 0.001f)
    }

    @Test fun tampilHanyaDalamRentangnya() {
        val item = project.addImage("a", 1000).images.single()
        assertFalse(item.visibleAt(999))
        assertTrue(item.visibleAt(1000))
        assertTrue(item.visibleAt(3999))
        assertFalse(item.visibleAt(4000))
    }
}
