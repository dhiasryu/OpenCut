package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bagian bingkai yang ditempati gambar klip, dipakai latar kanvas saat ekspor. */
class BackgroundTest {
    @Test
    fun `latar mengisi bagian kosong video tegak di bingkai mendatar`() {
        val area = backgroundFitRect(1920, 1080, 1080, 1920)
        assertEquals(FitRect(left = 656, top = 0, width = 607, height = 1080), area)
    }

    @Test
    fun `latar mengisi bagian kosong video mendatar di bingkai tegak`() {
        val area = backgroundFitRect(1080, 1920, 1920, 1080)
        assertEquals(FitRect(left = 0, top = 656, width = 1080, height = 607), area)
    }

    @Test
    fun `tidak ada bagian kosong bila rasio sama`() {
        assertNull(backgroundFitRect(1080, 1920, 1080, 1920))
    }

    @Test
    fun `ukuran tidak masuk akal diabaikan`() {
        assertNull(backgroundFitRect(0, 1920, 1080, 1920))
        assertNull(backgroundFitRect(1080, 1920, 0, 0))
    }
}
