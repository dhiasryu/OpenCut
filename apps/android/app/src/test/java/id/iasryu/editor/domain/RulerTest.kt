package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RulerTest {
    @Test fun garisMenyesuaikanZoom() {
        assertEquals(100L, minorStep(0.2f, 12f))
        assertEquals(500L, minorStep(0.05f, 12f))
        assertEquals(1000L, labelStep(0.2f, 100f))
        assertEquals(5000L, labelStep(0.02f, 100f))
    }

    @Test fun magnetHanyaDekatDetik() {
        assertEquals(2000L, snapToSecond(1920, 100))
        assertEquals(2000L, snapToSecond(2090, 100))
        assertEquals(2400L, snapToSecond(2400, 100))
        assertEquals(0L, snapToSecond(60, 100))
    }
}
