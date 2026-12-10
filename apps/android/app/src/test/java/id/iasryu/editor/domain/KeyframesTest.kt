package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyframesTest {
    private val keys = listOf(Keyframe(1000, 0f), Keyframe(3000, 1f))

    @Test fun tanpaKeyframeMemakaiNilaiDasar() {
        assertEquals(0.8f, emptyList<Keyframe>().valueAt(500, 0.8f), 0f)
    }

    @Test fun nilaiDitahanDiLuarJangkauan() {
        assertEquals(0f, keys.valueAt(0, 0.8f), 0f)
        assertEquals(1f, keys.valueAt(9000, 0.8f), 0f)
    }

    @Test fun linearDiTengah() {
        assertEquals(0.5f, keys.valueAt(2000, 0f), 0.001f)
        assertEquals(0.25f, keys.valueAt(1500, 0f), 0.001f)
    }

    @Test fun kurvaEaseMenjagaUjungDanBergerakMonoton() {
        for (curve in listOf(Curve.EASE_IN, Curve.EASE_OUT, Curve.EASE_IN_OUT)) {
            assertEquals(0f, curve.ease(0f), 0.001f)
            assertEquals(1f, curve.ease(1f), 0.001f)
            var last = -1f
            for (i in 0..20) {
                val y = curve.ease(i / 20f)
                assertTrue(y >= last - 0.0001f)
                last = y
            }
        }
        // ease in lambat di awal, ease out cepat di awal
        assertTrue(Curve.EASE_IN.ease(0.25f) < 0.25f)
        assertTrue(Curve.EASE_OUT.ease(0.25f) > 0.25f)
        assertEquals(0.5f, Curve.EASE_IN_OUT.ease(0.5f), 0.01f)
    }

    @Test fun kurvaDipakaiPadaBagianMenujuKeyframeBerikutnya() {
        val eased = keys.withCurve(0, Curve.EASE_IN)
        assertTrue(eased.valueAt(1500, 0f) < 0.25f)
    }

    @Test fun titikKendaliXDibatasi() {
        val c = Curve(-3f, 0f, 9f, 1f).normalized()
        assertEquals(0f, c.x1, 0f)
        assertEquals(1f, c.x2, 0f)
    }

    @Test fun tambahGantiHapusKeyframe() {
        val added = keys.withKey(2000, 0.3f)
        assertEquals(listOf(1000L, 2000L, 3000L), added.map { it.timeMs })
        // di waktu yang sama nilai diganti, kurva dipertahankan
        val curved = keys.withCurve(0, Curve.EASE_OUT)
        val replaced = curved.withKey(1030, 0.6f)
        assertEquals(2, replaced.size)
        assertEquals(0.6f, replaced[0].value, 0f)
        assertEquals(Curve.EASE_OUT, replaced[0].curve)
        assertEquals(1, keys.withoutKey(1010).size)
        assertEquals(keys, keys.withoutKey(2000))
    }

    @Test fun geserWaktu() {
        assertEquals(listOf(500L, 2500L), keys.shifted(-500).map { it.timeMs })
    }

    @Test fun volumeAudioMengikutiKeyframeDanFade() {
        val item = AudioItem(
            1, "m", 20000, 2000, 12000, volume = 0.8f,
            volumeKeys = listOf(Keyframe(0, 0f), Keyframe(4000, 1f)),
        )
        assertEquals(0.5f, item.gainAt(4000, 20000), 0.001f)
        assertEquals(1f, item.gainAt(9000, 20000), 0.001f)
        // fade tetap dikalikan
        assertEquals(0.25f, item.copy(fadeIn = true, volumeKeys = listOf(Keyframe(0, 1f))).gainAt(2000 + 375, 20000), 0.01f)
    }

    @Test fun potongKiriMenggeserKeyframe() {
        val p = Project(lengthMs = 20_000L).addAudio("m", 20000, 2000)
            .updateAudio(1) { it.copy(volumeKeys = listOf(Keyframe(0, 0f), Keyframe(8000, 1f))) }
            .setAudioStart(1, 5000)
        assertEquals(listOf(-3000L, 5000L), p.audio(1)!!.volumeKeys.map { it.timeMs })
    }

    @Test fun bagiMemisahkanKeyframeDenganWaktuRelatif() {
        val p = Project(lengthMs = 20_000L).addAudio("m", 20000, 0)
            .updateAudio(1) { it.copy(volumeKeys = listOf(Keyframe(0, 0f), Keyframe(8000, 1f))) }
            .splitAudio(1, 5000)
        assertEquals(listOf(0L, 8000L), p.audio(1)!!.volumeKeys.map { it.timeMs })
        assertEquals(listOf(-5000L, 3000L), p.audios[1].volumeKeys.map { it.timeMs })
        // nilai pada posisi timeline yang sama tidak berubah di bagian kedua
        val before = AudioItem(1, "m", 20000, 0, 20000, volumeKeys = listOf(Keyframe(0, 0f), Keyframe(8000, 1f)))
        assertEquals(before.gainAt(6000, 30000), p.audios[1].gainAt(6000, 30000), 0.001f)
    }

    @Test fun keyframeObjekTerkunciTidakBerubah() {
        val p = Project(lengthMs = 10_000L).addAudio("m", 5000, 0).updateAudio(1) { it.copy(locked = true) }
        assertEquals(p, p.updateAudio(1) { it.copy(volumeKeys = listOf(Keyframe(0, 0f))) })
    }
}
