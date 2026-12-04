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

    @Test fun potongDibatasiPanjangSumber() {
        assertEquals(3000L, project.trim(0, 1000, 9000).clips[0].lengthMs)
        assertEquals(project, project.trim(0, 1000, 1200))
    }
}
