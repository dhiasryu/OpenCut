package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ProjectTest {
    private val a = Clip("a", 4000, 0, 4000)
    private val b = Clip("b", 3000, 0, 3000)
    private val project = Project().append(listOf(a, b))

    @Test fun locateMelintasiKlip() {
        assertEquals(0 to 1000L, project.locate(1000))
        assertEquals(1 to 500L, project.locate(4500))
        assertEquals(1 to 3000L, project.locate(99999))
    }

    @Test fun splitMembelahKlip() {
        val result = project.split(1500)
        assertEquals(listOf(1500L, 2500L, 3000L), result.clips.map { it.lengthMs })
        assertEquals(1, result.selected)
        assertEquals(project.totalMs, result.totalMs)
    }

    @Test fun splitTerlaluDekatTepiDitolak() {
        assertFalse(project.canSplit(100))
        assertEquals(project, project.split(3900))
    }

    @Test fun hapusDanGeser() {
        assertEquals(listOf(a), project.copy(selected = 1).removeSelected().clips)
        assertEquals(listOf(b, a), project.moveSelected(1).clips)
        assertEquals(project, project.moveSelected(-1))
    }

    @Test fun pengaturanKlipTerpilihDanSemuaKlip() {
        val one = project.copy(selected = 1).updateSelected { it.copy(volume = 0.5f) }
        assertEquals(listOf(1f, 0.5f), one.clips.map { it.volume })
        val all = one.updateAll { it.copy(crop = true) }
        assertEquals(listOf(true, true), all.clips.map { it.crop })
        assertEquals(listOf(1f, 0.5f), all.clips.map { it.volume })
    }

    @Test fun duplikatKlip() {
        val result = project.copy(selected = 0).duplicateSelected()
        assertEquals(listOf(a, a, b), result.clips)
        assertEquals(1, result.selected)
    }

    @Test fun tarikPeganganKlip() {
        val video = Clip("v", 10000, 2000, 6000)
        assertEquals(0L to 6000L, video.dragStart(-9000).let { it.startMs to it.endMs })
        assertEquals(5500L to 6000L, video.dragStart(9000).let { it.startMs to it.endMs })
        assertEquals(2000L to 10000L, video.dragEnd(9000).let { it.startMs to it.endMs })
        assertEquals(2000L to 2500L, video.dragEnd(-9000).let { it.startMs to it.endMs })
        val photo = Clip("p", IMAGE_MAX_MS, 1000, 4000, isImage = true)
        assertEquals(0L to 5000L, photo.dragStart(-2000).let { it.startMs to it.endMs })
        assertEquals(0L to 4000L, photo.dragEnd(1000).let { it.startMs to it.endMs })
    }

    @Test fun durasiFotoBisaDipanjangkan() {
        val photo = Clip("p", IMAGE_MAX_MS, 0, IMAGE_DEFAULT_MS, isImage = true)
        val result = Project().append(listOf(photo)).trim(0, 0, 8000)
        assertEquals(8000L, result.totalMs)
    }

    @Test fun potongDibatasiPanjangSumber() {
        assertEquals(3000L, project.trim(0, 1000, 9000).clips[0].lengthMs)
        assertEquals(project, project.trim(0, 1000, 1200))
    }
}
