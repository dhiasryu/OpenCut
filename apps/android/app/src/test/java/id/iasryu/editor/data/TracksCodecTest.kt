package id.iasryu.editor.data

import id.iasryu.editor.domain.Curve
import id.iasryu.editor.domain.EffectKind
import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.Keyframe
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.Prop
import id.iasryu.editor.domain.TextItem
import id.iasryu.editor.domain.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Test

class TracksCodecTest {
    private val keys = listOf(Keyframe(0, 0.2f), Keyframe(1500, 0.9f, Curve(0.3f, -0.4f, 0.7f, 1.5f)))

    @Test fun jalurKeyframeTersimpanDanTerbaca() {
        val tr = mapOf(Prop.X to keys, Prop.ROTATION to keys)
        val saved = SavedProject(
            "t1", "Jalur", 1L,
            Project(
                images = listOf(ImageItem(1, "u", 0, 3000, tracks = tr)),
                videos = listOf(VideoItem(1, "u", 9000, 0, 3000, tracks = tr)),
                texts = listOf(TextItem(1, "a", 0, 3000, tracks = mapOf(Prop.SIZE to keys))),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Berkas lama tidak punya kunci tracks; objek tetap tanpa animasi.
    @Test fun berkasLamaTanpaJalur() {
        val frozen = """{"version":16,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "images":[{"id":1,"uri":"u","startMs":0,"endMs":2000,"x":0.3}]}"""
        val image = ProjectCodec.decode(frozen).project.images.single()
        assertEquals(emptyMap<String, List<Keyframe>>(), image.tracks)
        assertEquals(0.3f, image.x, 0f)
    }
}

class FxCodecTest {
    @Test fun efekTersimpanDanTerbaca() {
        val fx = mapOf(EffectKind.SEPIA.key to 0.7f, EffectKind.FADE_IN.key to 1500f)
        val saved = SavedProject(
            "t2", "Efek", 1L,
            Project(
                images = listOf(ImageItem(1, "u", 0, 3000, fx = fx)),
                videos = listOf(VideoItem(1, "u", 9000, 0, 3000, fx = fx)),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }
}
