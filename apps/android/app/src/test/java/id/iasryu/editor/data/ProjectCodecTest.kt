package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.Music
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Transition
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectCodecTest {
    @Test fun simpanLaluBacaKembaliSama() {
        val clip = Clip("content://a", 5000, 500, 4000, 0.5f, true, "halo \"dunia\"", Transition.FADE, Transition.ZOOM)
        val photo = Clip("content://p", 30000, 0, 3000, isImage = true, mime = "image/png")
        val saved = SavedProject(
            "id1", "Proyek", 123L,
            Project(listOf(clip, photo), ratio = AspectRatio.SQUARE, music = Music("content://m", 9000, 1000, 0.3f, true, false)),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }
}
