package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.Music
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.Transition
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectCodecTest {
    @Test fun simpanLaluBacaKembaliSama() {
        val clip = Clip("content://a", 5000, 500, 4000, 0.5f, true, Transition.FADE, Transition.ZOOM)
        val photo = Clip("content://p", 30000, 0, 3000, isImage = true, mime = "image/png")
        val saved = SavedProject(
            "id1", "Proyek", 123L,
            Project(listOf(clip, photo), ratio = AspectRatio.SQUARE, music = Music("content://m", 9000, 1000, 0.3f, true, false),
                texts = listOf(TextItem(3, "halo \"dunia\"", 100, 2000, -65536, 1.5f, 0.25f, 0.75f)),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    @Test fun teksLamaPerKlipDiubahMenjadiTeksBebas() {
        val old = """{"version":1,"id":"x","clips":[
            {"uri":"a","sourceMs":4000,"startMs":0,"endMs":4000,"text":""},
            {"uri":"b","sourceMs":3000,"startMs":0,"endMs":3000,"text":"halo"}]}"""
        assertEquals(listOf(TextItem(1, "halo", 4000, 7000)), ProjectCodec.decode(old).project.texts)
    }
}
