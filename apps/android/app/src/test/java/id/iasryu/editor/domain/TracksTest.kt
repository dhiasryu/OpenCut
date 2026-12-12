package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TracksTest {
    private val xs = listOf(Keyframe(0, 0.2f), Keyframe(2000, 0.8f))

    @Test fun tanpaJalurNilaiTetap() {
        val item = ImageItem(1, "u", 0, 4000, x = 0.3f)
        assertEquals(item, item.at(1000))
    }

    @Test fun jalurMenganimasikanFotoDanVideoDanTeks() {
        val img = ImageItem(1, "u", 1000, 5000, tracks = mapOf(Prop.X to xs)).at(1000)
        assertEquals(0.5f, img.x, 0.001f)
        val vid = VideoItem(1, "u", 9000, 0, 5000, tracks = mapOf(Prop.ROTATION to listOf(Keyframe(0, 0f), Keyframe(1000, 90f)))).at(500)
        assertEquals(45f, vid.rotation, 0.01f)
        val txt = TextItem(1, "a", 0, 5000, tracks = mapOf(Prop.SIZE to listOf(Keyframe(0, 1f), Keyframe(1000, 3f)))).at(500)
        assertEquals(2f, txt.size, 0.001f)
    }

    @Test fun pasangKeyDanHapus() {
        var t: Tracks = emptyMap()
        t = t.withKeys(mapOf(Prop.X to 0.1f, Prop.Y to 0.9f), 500)
        assertTrue(t.hasKeyAt(listOf(Prop.X, Prop.Y), 520))
        t = t.withKeys(mapOf(Prop.X to 0.4f), 500)
        assertEquals(0.4f, t[Prop.X]!!.single().value, 0f)
        t = t.withoutKeys(listOf(Prop.X, Prop.Y), 500)
        assertTrue(t.isEmpty())
        assertFalse(t.hasKeyAt(listOf(Prop.X), 500))
    }

    @Test fun kurvaDipasangDiSemuaJalurGrup() {
        val t = emptyMap<String, List<Keyframe>>()
            .withKeys(mapOf(Prop.X to 0f, Prop.Y to 0f), 0).withKeys(mapOf(Prop.X to 1f, Prop.Y to 1f), 1000)
            .withCurve(listOf(Prop.X, Prop.Y), 0, Curve.EASE_IN)
        assertEquals(Curve.EASE_IN, t[Prop.X]!![0].curve)
        assertEquals(Curve.EASE_IN, t[Prop.Y]!![0].curve)
    }

    @Test fun potongKiriMenggeserKeyframeAgarTetapDiTempatSama() {
        val project = Project(images = listOf(ImageItem(1, "u", 1000, 6000, tracks = mapOf(Prop.X to xs))), lengthMs = 10000)
        val trimmed = project.setImageStart(1, 2000).image(1)!!
        // keyframe pertama yang tadinya di 1000+0 ms kini relatif -1000
        assertEquals(-1000L, trimmed.tracks[Prop.X]!!.first().timeMs)
        assertEquals(project.image(1)!!.at(1500).x, trimmed.at(500).x, 0.001f)
    }

    @Test fun splitMemberiBagianKeduaKeyframeYangSejajar() {
        val project = Project(images = listOf(ImageItem(1, "u", 0, 6000, tracks = mapOf(Prop.X to xs))), lengthMs = 10000)
        val split = project.splitImage(1, 1000)
        val second = split.images.last()
        assertEquals(project.image(1)!!.at(1500).x, second.at(500).x, 0.001f)
    }

    @Test fun nilaiDekatKeyframeSamaDenganKeyframe() {
        val t = mapOf(Prop.X to listOf(Keyframe(0, 0.2f), Keyframe(1000, 0.8f)))
        // 60 ms dari keyframe pertama: masih dalam jendela tempel
        assertEquals(0.2f, t.valueAt(Prop.X, 60, 0f), 0f)
        assertEquals(0.8f, t.valueAt(Prop.X, 960, 0f), 0f)
    }

    @Test fun pindahKeyframeDijepitDiAntaraTetangga() {
        val t = mapOf(
            Prop.X to listOf(Keyframe(0, 0f), Keyframe(1000, 0.5f), Keyframe(2000, 1f)),
            Prop.Y to listOf(Keyframe(1000, 0.1f)),
        )
        val (moved, at) = t.moveKeys(1000, 1500, 3000)
        assertEquals(1500L, at)
        assertEquals(1500L, moved[Prop.X]!![1].timeMs)
        assertEquals(1500L, moved[Prop.Y]!![0].timeMs)
        assertEquals(2000L - KEYFRAME_SNAP_MS, t.moveKeys(1000, 9000, 3000).second)
        assertEquals(KEYFRAME_SNAP_MS, t.moveKeys(1000, -50, 3000).second)
    }
}

class FxEditTest {
    private val base = ImageItem(1, "u", 0, 5000)

    @Test fun nyalakanDanMatikanEfek() {
        val on = base.toggleFx(EffectKind.SEPIA)
        assertEquals(1f, on.fx[EffectKind.SEPIA.key]!!, 0f)
        assertTrue(on.toggleFx(EffectKind.SEPIA).fx.isEmpty())
    }

    @Test fun efekDenganKeyframeBerubahMenurutWaktu() {
        var item = base.toggleFx(EffectKind.BLUR).setFx(EffectKind.BLUR, 0f, 0)
        item = item.addFxKey(EffectKind.BLUR, 0).setFx(EffectKind.BLUR, 1f, 1000)
        assertEquals(0f, item.at(0).fx[EffectKind.BLUR.key]!!, 0.001f)
        assertEquals(0.5f, item.at(500).fx[EffectKind.BLUR.key]!!, 0.001f)
        assertEquals(1f, item.at(1000).fx[EffectKind.BLUR.key]!!, 0.001f)
    }

    @Test fun hapusKeyframeTerakhirMenyisakanNilaiTampil() {
        val item = base.toggleFx(EffectKind.CONTRAST).addFxKey(EffectKind.CONTRAST, 0).setFx(EffectKind.CONTRAST, 0.8f, 0)
        val removed = item.removeFxKey(EffectKind.CONTRAST, 0)
        assertTrue(removed.tracks.isEmpty())
        assertEquals(0.8f, removed.fx[EffectKind.CONTRAST.key]!!, 0.001f)
    }
}
