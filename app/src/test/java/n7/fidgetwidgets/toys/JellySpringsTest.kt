package n7.fidgetwidgets.toys

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class JellySpringsTest {

    /** The frames of [sec] seconds at 25 a second, from the clock's [start]; returns where the clock got to. */
    private fun play(s: JellySprings, start: Float, sec: Float, goL: Float = 0f): Float {
        var upTo = start
        for (n in 1..(sec * 25).toInt()) upTo = s.run(upTo, start + n / 25f, goL, 0f)
        return upTo
    }

    @Test(timeout = 5000) fun aPhoneSwitchedOnForAYearDoesNotHangIt() {
        // the owner's phone, 15.12.2026: 698 369 s since it was switched on, where a float cannot add 0.012; phones stay on for months
        for (start in listOf(1000f, 698_369f, 16_000_000f, 32_000_000f)) play(JellySprings(), start, 10f)
    }

    @Test fun aPokeDiesAway() {
        val s = JellySprings().apply { vl = 5.6f; vs = 2.6f }
        play(s, 1000f, 0.12f)
        assertTrue("it sways", abs(s.lean) > 0.1f)
        play(s, 1000f, 6f)
        assertEquals(0f, s.lean, 0.01f); assertEquals(0f, s.sq, 0.01f); assertEquals(0f, s.lag, 0.01f)
    }

    @Test fun tiltedItRestsLeaning() {
        val s = JellySprings()
        play(s, 1000f, 6f, goL = -0.5f)
        assertEquals(-0.5f, s.lean, 0.01f); assertEquals(-0.5f, s.lag, 0.01f)
    }
}
