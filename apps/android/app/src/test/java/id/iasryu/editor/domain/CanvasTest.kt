package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Panjang video mengikuti objek paling belakang, bukan klip; sisanya bingkai latar kanvas. */
class CanvasTest {
    private val project = Project().append(listOf(Clip("a", 4000, 0, 4000)))

    private fun withText(endMs: Long) = project.addText(1000, "a").setTextEnd(1, endMs)

    @Test
    fun `klip saja tidak meninggalkan sisa waktu`() {
        assertEquals(4000L, project.totalMs)
        assertEquals(0L, project.padMs)
        assertEquals(1, project.playbackClips().size)
        assertNull(project.clipAt(1))
    }

    @Test
    fun `objek yang dipanjangkan memanjangkan video`() {
        val longer = withText(9000)
        assertEquals(9000L, longer.totalMs)
        assertEquals(5000L, longer.padMs)
        assertEquals(4000L, longer.clipMs)
    }

    @Test
    fun `foto juga memanjangkan video`() {
        val longer = project.addImage("f", 1000).setImageEnd(1, 7000)
        assertEquals(7000L, longer.totalMs)
    }

    @Test
    fun `audio tidak memanjangkan video`() {
        assertEquals(4000L, project.addAudio("m", 9000, 0).totalMs)
    }

    @Test
    fun `waktu setelah klip terakhir masuk bingkai latar`() {
        val longer = withText(9000)
        assertEquals(0 to 1000L, longer.locate(1000))
        assertEquals(1 to 0L, longer.locate(4000))
        assertEquals(1 to 2500L, longer.locate(6500))
        val canvas = longer.clipAt(1)
        assertTrue(canvas != null && canvas.isCanvas)
        assertEquals(5000L, canvas?.lengthMs)
        assertNull(longer.clipAt(2))
    }

    @Test
    fun `pemutar mendapat bingkai latar hanya bila perlu`() {
        assertEquals(listOf("a"), project.playbackClips().map { it.uri })
        val longer = withText(9000)
        assertEquals(2, longer.playbackClips().size)
        assertTrue(longer.playbackClips().last().isCanvas)
    }
}
