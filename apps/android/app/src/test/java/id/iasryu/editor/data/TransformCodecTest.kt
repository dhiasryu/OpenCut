package id.iasryu.editor.data

import id.iasryu.editor.domain.ImageItem
import id.iasryu.editor.domain.Project
import id.iasryu.editor.domain.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Test

class TransformCodecTest {
    @Test fun skewDanTinggiTersimpanDanTerbaca() {
        val saved = SavedProject(
            "t1", "Transform", 1L,
            Project(
                images = listOf(ImageItem(1, "content://f", 0, 1000, stretch = 1.5f, skewX = 12f, skewY = -8f)),
                videos = listOf(VideoItem(1, "content://v", 4000, 0, 1000, stretch = 0.5f, skewX = -20f, skewY = 30f)),
            ),
        )
        assertEquals(saved, ProjectCodec.decode(ProjectCodec.encode(saved)))
    }

    // Berkas lama (sebelum versi 15) belum punya kunci stretch/skew; harus dianggap tanpa perubahan.
    @Test fun berkasLamaTanpaKunciTransformTidakBerubahBentuk() {
        val frozen = """{"version":14,"id":"x","name":"P","updatedAt":5,"ratio":"SQUARE",
            "images":[{"id":1,"uri":"content://f","startMs":0,"endMs":1000,"rotation":45}],
            "videos":[{"id":1,"uri":"content://v","sourceMs":4000,"startMs":0,"endMs":1000}]}"""
        val project = ProjectCodec.decode(frozen).project
        val image = project.images.single()
        assertEquals(1f, image.stretch)
        assertEquals(0f, image.skewX)
        assertEquals(0f, image.skewY)
        val video = project.videos.single()
        assertEquals(1f, video.stretch)
        assertEquals(0f, video.skewX)
        assertEquals(0f, video.skewY)
    }
}
