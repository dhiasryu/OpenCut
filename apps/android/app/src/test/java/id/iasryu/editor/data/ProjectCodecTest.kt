package id.iasryu.editor.data

import id.iasryu.editor.domain.AspectRatio
import id.iasryu.editor.domain.Background
import id.iasryu.editor.domain.Clip
import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.PhotoShape
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.Track
import id.iasryu.editor.domain.Transition
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectCodecTest {
    @Test fun simpanLaluBacaKembaliSama() {
        val clip = Clip("content://a", 5000, 500, 4000, 0.5f, true, Transition.FADE, Transition.ZOOM)
        val photo = Clip("content://p", 30000, 0, 3000, isImage = true, mime = "image/png")
        val saved = SavedProject(
            "id1", "Proyek", 123L,
            Project(listOf(clip, photo), ratio = AspectRatio.SQUARE, audios = listOf(AudioItem(2, "content://m", 9000, 500, 4000, 1000, 0.3f, true, false)),
                texts = listOf(TextItem(3, "halo \"dunia\"", 100, 2000, -65536, 1.5f, 0.25f, 0.75f)),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    @Test fun lapisanFotoTersimpanDanTerbaca() {
        val saved = SavedProject(
            "id2", "Proyek foto", 456L,
            Project(
                clips = listOf(Clip("a", 4000, 0, 4000)),
                images = listOf(
                    ImageItem(1, "content://f", 500, 3000, 0.25f, 0.75f, 0.8f, 0.4f, lane = 1, locked = true, hidden = true, rotation = -90f),
                    ImageItem(2, "content://g", 0, 1000),
                ),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Foto dari berkas versi 5 belum punya kunci putaran; harus dianggap tegak.
    @Test fun fotoTanpaKunciPutaranDianggapTegak() {
        val frozen = """{"version":5,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "clips":[{"uri":"a","sourceMs":4000,"startMs":0,"endMs":4000}],
            "images":[{"id":1,"uri":"content://f","startMs":0,"endMs":1000}]}"""
        assertEquals(0f, ProjectCodec.decode(frozen).project.images.single().rotation)
    }

    @Test fun bentukFotoTersimpanDanTerbaca() {
        val saved = SavedProject(
            "id3", "Bentuk", 7L,
            Project(
                clips = listOf(Clip("a", 4000, 0, 4000)),
                images = listOf(
                    ImageItem(1, "content://f", 0, 1000, shape = PhotoShape.CIRCLE),
                    ImageItem(2, "content://g", 1000, 2000, shape = PhotoShape.ROUNDED),
                    ImageItem(3, "content://h", 2000, 3000),
                ),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Foto dari berkas versi 6 belum punya kunci bentuk; harus dianggap kotak.
    @Test fun fotoTanpaKunciBentukDianggapKotak() {
        val frozen = """{"version":6,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "clips":[{"uri":"a","sourceMs":4000,"startMs":0,"endMs":4000}],
            "images":[{"id":1,"uri":"content://f","startMs":0,"endMs":1000,"rotation":90}]}"""
        assertEquals(PhotoShape.RECT, ProjectCodec.decode(frozen).project.images.single().shape)
    }

    // JSON tetap: bila gagal, berkas proyek pengguna tidak lagi terbaca. Jangan ubah isinya.
    @Test fun berkasVersi4TetapTerbaca() {
        val frozen = """{"version":4,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "clips":[{"uri":"a","sourceMs":4000,"startMs":500,"endMs":3000,"volume":0.5,"crop":true,
              "intro":"FADE","outro":"ZOOM","isImage":false,"mime":"","locked":true,"hidden":true}],
            "texts":[{"id":2,"content":"halo","startMs":100,"endMs":900,"color":-1,"size":1.5,
              "x":0.25,"y":0.75,"lane":1,"locked":true,"hidden":true}],
            "audios":[{"id":3,"uri":"m","sourceMs":9000,"startMs":200,"endMs":4000,"offsetMs":300,
              "volume":0.5,"fadeIn":true,"fadeOut":true,"lane":2,"locked":true,"hidden":true}],
            "hidden":["TEXT"]}"""
        val expected = Project(
            clips = listOf(Clip("a", 4000, 500, 3000, 0.5f, true, Transition.FADE, Transition.ZOOM,
                locked = true, hidden = true)),
            ratio = AspectRatio.SQUARE,
            texts = listOf(TextItem(2, "halo", 100, 900, -1, 1.5f, 0.25f, 0.75f, 1, true, true)),
            audios = listOf(AudioItem(3, "m", 9000, 200, 4000, 300, 0.5f, true, true, 2, true, true)),
            hidden = setOf(Track.TEXT),
        )
        assertEquals(expected, ProjectCodec.decode(frozen).project)
    }

    // Berkas versi 9 belum punya latar kanvas; harus dianggap hitam penuh.
    @Test fun latarBawaanHitamPenuh() {
        val old = """{"version":9,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "clips":[{"uri":"a","sourceMs":4000,"startMs":0,"endMs":4000}]}"""
        assertEquals(Background(), ProjectCodec.decode(old).project.background)
    }

    @Test fun latarTersimpanDanTerbaca() {
        val saved = SavedProject(
            "id4", "Latar", 9L,
            Project(
                clips = listOf(Clip("a", 4000, 0, 4000)),
                background = Background(color = -65536, alpha = 0.4f, uri = "content://bg"),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    @Test fun musikLamaDiubahMenjadiAudioBebas() {
        val old = """{"version":2,"id":"x","clips":[],"texts":[],
            "music":{"uri":"m","sourceMs":9000,"startMs":2000,"volume":0.5,"fadeOut":true}}"""
        assertEquals(
            listOf(AudioItem(1, "m", 9000, 0, 7000, 2000, 0.5f, false, true)),
            ProjectCodec.decode(old).project.audios,
        )
    }

    @Test fun teksLamaPerKlipDiubahMenjadiTeksBebas() {
        val old = """{"version":1,"id":"x","clips":[
            {"uri":"a","sourceMs":4000,"startMs":0,"endMs":4000,"text":""},
            {"uri":"b","sourceMs":3000,"startMs":0,"endMs":3000,"text":"halo"}]}"""
        assertEquals(listOf(TextItem(1, "halo", 4000, 7000)), ProjectCodec.decode(old).project.texts)
    }
}
