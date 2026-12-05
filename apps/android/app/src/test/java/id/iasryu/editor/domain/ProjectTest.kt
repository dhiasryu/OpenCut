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

    @Test fun volumeMusikMengikutiFade() {
        val music = Music("m", 10000, startMs = 2000, volume = 1f, fadeIn = true, fadeOut = true)
        assertEquals(7000L, music.playMs(7000))
        assertEquals(0.5f, music.gainAt(750, 7000), 0.001f)
        assertEquals(1f, music.gainAt(3000, 7000), 0.001f)
        assertEquals(0.5f, music.gainAt(6250, 7000), 0.001f)
        assertEquals(0f, music.gainAt(8000, 20000), 0.001f)
    }

    @Test fun pengaturanHanyaUntukKlipTerpilih() {
        val result = project.copy(selected = 1).updateSelected { it.copy(text = "halo", volume = 0.5f) }
        assertEquals("", result.clips[0].text)
        assertEquals("halo", result.clips[1].text)
        val text = result.applySelectedToAll(SettingGroup.TEXT)
        assertEquals(listOf("halo", "halo"), text.clips.map { it.text })
        // hanya teks yang disalin, volume klip lain tetap
        assertEquals(listOf(1f, 0.5f), text.clips.map { it.volume })
        val volume = result.applySelectedToAll(SettingGroup.VOLUME)
        assertEquals(listOf("", "halo"), volume.clips.map { it.text })
        assertEquals(listOf(0.5f, 0.5f), volume.clips.map { it.volume })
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
