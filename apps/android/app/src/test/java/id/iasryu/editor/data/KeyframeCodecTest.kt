package id.iasryu.editor.data

import id.iasryu.editor.domain.AudioItem
import id.iasryu.editor.domain.Curve
import id.iasryu.editor.domain.Keyframe
import id.iasryu.editor.domain.Project
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyframeCodecTest {
    @Test fun keyframeVolumeTersimpanDanTerbaca() {
        val keys = listOf(Keyframe(0, 0.2f), Keyframe(2500, 1f, Curve(0.3f, -0.4f, 0.7f, 1.5f)))
        val saved = SavedProject(
            "k1", "Keyframe", 1L,
            Project(audios = listOf(AudioItem(1, "content://a", 9000, 0, 9000, volumeKeys = keys))),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Berkas lama tidak punya kunci volumeKeys; volume tetap tanpa keyframe.
    @Test fun berkasLamaTanpaKeyframe() {
        val frozen = """{"version":15,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "audios":[{"id":1,"uri":"content://a","sourceMs":9000,"startMs":0,"endMs":9000,"volume":0.5}]}"""
        val audio = ProjectCodec.decode(frozen).project.audios.single()
        assertEquals(emptyList<Keyframe>(), audio.volumeKeys)
        assertEquals(0.5f, audio.volume, 0f)
    }
}
