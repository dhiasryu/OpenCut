package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoItemTest {
    private val project = Project().append(listOf(Clip("a", 4000, 0, 4000), Clip("b", 6000, 0, 6000)))

    private fun ranges(p: Project) = p.videos.map { it.startMs to it.endMs }

    @Test fun tambahVideoDibatasiPanjangVideo() {
        assertEquals(listOf(1000L to 4000L), ranges(project.addVideo("v1", 4000, 1000)))
        // video kosong belum bisa menampung lapisan video
        assertEquals(emptyList<VideoItem>(), Project().addVideo("v", 4000, 0).videos)
    }

    @Test fun geserDanTarikPegangan() {
        val one = project.addVideo("v1", 4000, 1000)
        assertEquals(listOf(7000L to 10000L), ranges(one.moveVideo(1, 99999)))
        assertEquals(listOf(3500L to 4000L), ranges(one.setVideoStart(1, 99999)))
        assertEquals(listOf(1000L to 1500L), ranges(one.setVideoEnd(1, 0)))
    }

    @Test fun duplikatDanHapus() {
        val one = project.addVideo("v1", 4000, 1000)
        val two = one.duplicateVideo(1)
        assertEquals(listOf(1L, 2L), two.videos.map { it.id })
        assertTrue(two.videos.last().x > two.videos.first().x)
        assertEquals(emptyList<VideoItem>(), one.removeVideo(1).videos)
    }

    @Test fun videoTerkunciTidakBerubah() {
        val p = project.addVideo("v1", 4000, 1000).toggleVideoOverlayLock(1)
        assertEquals(p, p.moveVideo(1, 5000))
        assertEquals(p, p.removeVideo(1))
        assertEquals(p, p.setVideoEnd(1, 9000))
    }

    @Test fun videoBisaDisembunyikan() {
        val satu = project.addVideo("v1", 4000, 1000)
        assertEquals(emptyList<VideoItem>(), satu.toggleHidden(Track.VIDEO_OVERLAY).visibleVideos())
        assertEquals(emptyList<VideoItem>(), satu.toggleVideoOverlayHidden(1).visibleVideos())
    }

    @Test fun tampilHanyaDalamRentangnya() {
        val item = project.addVideo("v1", 4000, 1000).videos.single()
        assertFalse(item.visibleAt(999))
        assertTrue(item.visibleAt(1000))
        assertTrue(item.visibleAt(3999))
        assertFalse(item.visibleAt(4000))
    }
}