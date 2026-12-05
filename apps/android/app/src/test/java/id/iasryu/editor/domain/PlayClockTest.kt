package id.iasryu.editor.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayClockTest {
    @Test fun fotoBergerakHalusWalauLaporanMelompat() {
        val clock = PlayClock()
        assertEquals(0L, clock.tick(1, 0, 16, true, true, 3000))
        assertEquals(16L, clock.tick(1, 0, 16, true, true, 3000))
        assertEquals(32L, clock.tick(1, 1500, 16, true, true, 3000))
        assertEquals(3000L, clock.tick(1, 1500, 9000, true, true, 3000))
    }

    @Test fun diselaraskanSaatPindahJedaAtauVideo() {
        val clock = PlayClock()
        clock.tick(1, 100, 16, true, true, 3000)
        assertEquals(2000L, clock.tick(2, 2000, 16, true, true, 3000))
        assertEquals(500L, clock.tick(2, 500, 16, false, true, 3000))
        assertEquals(700L, clock.tick(2, 700, 16, true, false, 3000))
    }
}
