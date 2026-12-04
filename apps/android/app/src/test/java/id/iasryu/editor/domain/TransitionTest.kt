package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TransitionTest {
    @Test fun tengahVideoNormal() {
        assertEquals(FrameLook(), frameLook(Transition.FADE, Transition.ZOOM, 2000, 4000))
    }

    @Test fun efekMasukDanKeluar() {
        assertEquals(0f, frameLook(Transition.FADE, Transition.NONE, 0, 4000).brightness, 0.001f)
        assertEquals(1.3f, frameLook(Transition.NONE, Transition.ZOOM, 4000, 4000).scale, 0.001f)
        assertEquals(1f, frameLook(Transition.SLIDE, Transition.NONE, 0, 4000).offsetX, 0.001f)
        assertEquals(-1f, frameLook(Transition.NONE, Transition.SLIDE, 4000, 4000).offsetX, 0.001f)
    }
}
