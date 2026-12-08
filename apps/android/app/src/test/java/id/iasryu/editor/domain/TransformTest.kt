package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransformTest {
    private val frame = 1080

    @Test fun ukuranPiksel() {
        val s = layerSizePx(0.5f, 1f, 2f, frame)
        assertEquals(540f, s.width, 0.01f)
        assertEquals(270f, s.height, 0.01f)
        assertEquals(540f, layerSizePx(0.5f, 2f, 2f, frame).height, 0.01f)
    }

    @Test fun lebarTerkunciMenjagaBentuk() {
        val r = resizeWidth(0.5f, 1f, 810f, frame, lock = true, minScale = 0.1f, maxScale = 10f)
        assertEquals(0.75f, r.scale, 0.001f)
        assertEquals(1f, r.stretch, 0.001f)
    }

    @Test fun lebarTanpaKunciMenjagaTinggi() {
        val before = layerSizePx(0.5f, 1f, 1.5f, frame)
        val r = resizeWidth(0.5f, 1f, 810f, frame, lock = false, minScale = 0.1f, maxScale = 10f)
        val after = layerSizePx(r.scale, r.stretch, 1.5f, frame)
        assertEquals(810f, after.width, 0.1f)
        assertEquals(before.height, after.height, 0.1f)
    }

    @Test fun tinggiTerkunciDanTidakTerkunci() {
        val locked = resizeHeight(0.5f, 1f, 540f, 2f, frame, lock = true, minScale = 0.1f, maxScale = 10f)
        assertEquals(1f, locked.scale, 0.001f)
        assertEquals(1f, locked.stretch, 0.001f)
        val free = resizeHeight(0.5f, 1f, 540f, 2f, frame, lock = false, minScale = 0.1f, maxScale = 10f)
        assertEquals(0.5f, free.scale, 0.001f)
        assertEquals(2f, free.stretch, 0.001f)
    }

    @Test fun nilaiTidakSahDiabaikanDanDibatasi() {
        assertEquals(SizeChange(0.5f, 1f), resizeWidth(0.5f, 1f, 0f, frame, true, 0.1f, 10f))
        assertEquals(10f, resizeWidth(0.5f, 1f, 1_000_000f, frame, true, 0.1f, 10f).scale, 0.001f)
        assertEquals(STRETCH_MAX, resizeHeight(0.5f, 1f, 1_000_000f, 1f, frame, false, 0.1f, 10f).stretch, 0.001f)
    }

    @Test fun skewDibatasi() {
        assertEquals(0f, skewFactor(0f), 0f)
        assertEquals(skewFactor(SKEW_MAX), skewFactor(89f), 0.0001f)
        assertTrue(skewFactor(-30f) < 0f)
    }

    @Test fun ukuranBingkaiMengikutiResolusiDanRasio() {
        val p = Project(ratio = AspectRatio.PORTRAIT, resolution = 1080)
        assertEquals(1080 to 1920, p.frameWidthPx() to p.frameHeightPx())
        val l = Project(ratio = AspectRatio.LANDSCAPE, resolution = 720)
        assertEquals(1280 to 720, l.frameWidthPx() to l.frameHeightPx())
    }

    @Test fun tumpukanZ() {
        val p = Project(lengthMs = 10_000L).addImage("a", 0).addImage("b", 0).addImage("c", 0)
        // objek terbaru berada di baris paling atas = paling depan
        assertEquals(2, p.stackIndex(OverlayKind.IMAGE, 3))
        assertEquals(0, p.stackIndex(OverlayKind.IMAGE, 1))
        val moved = p.setStackIndex(OverlayKind.IMAGE, 1, 99)
        assertEquals(2, moved.stackIndex(OverlayKind.IMAGE, 1))
        assertEquals(0, moved.stackIndex(OverlayKind.IMAGE, 2).coerceAtMost(1))
    }

    @Test fun tumpukanObjekTerkunciTidakBerubah() {
        val p = Project(lengthMs = 10_000L).addImage("a", 0).addImage("b", 0).toggleImageLock(1)
        assertEquals(p, p.setStackIndex(OverlayKind.IMAGE, 1, 1))
    }

    @Test fun ubahUkuranObjekTerkunciTidakBerubah() {
        val p = Project(lengthMs = 10_000L).addImage("a", 0).toggleImageLock(1)
        assertEquals(p, p.updateImage(1) { it.copy(skewX = 20f, stretch = 2f) })
    }
}
