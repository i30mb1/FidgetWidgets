package n7.fidgetwidgets.sick

import n7.fidgetwidgets.sick.Doomscroll.Meter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How long one sits in the feeds, and when «Укачало» throws up over them (sick/Doomscroll.kt). */
class DoomscrollTest {
    private val min = 60_000L
    private val start = 1_000 * min
    private val limit = 30 * min

    @Test fun countsTimeInARowAcrossFeeds() {
        val m = Meter()
        m.front(true, start)
        m.front(true, start + 10 * min)          // from TikTok straight to YouTube: the same sitting
        assertEquals(20 * min, m.total(start + 20 * min))
        assertFalse(m.due(start + 29 * min, limit))
        assertTrue(m.due(start + 30 * min, limit))
    }

    @Test fun aShortBreakDoesNotCountAndDoesNotReset() {
        val m = Meter()
        m.front(true, start)
        m.front(false, start + 20 * min)
        m.front(true, start + 24 * min)          // four minutes in a messenger
        assertEquals(21 * min, m.total(start + 25 * min))
    }

    @Test fun aRealBreakStartsAnew() {
        val m = Meter()
        m.front(true, start)
        m.thrown(start + 30 * min)
        m.front(false, start + 31 * min)
        m.front(true, start + 36 * min)          // five minutes away
        assertEquals(0, m.times)
        assertEquals(min, m.total(start + 37 * min))
    }

    @Test fun neverOverAnotherApp() {
        val m = Meter()
        m.front(true, start)
        m.front(false, start + 40 * min)
        assertFalse(m.due(start + 41 * min, limit))
        m.front(true, start + 42 * min)          // back within the break: at once
        assertTrue(m.due(start + 42 * min, limit))
    }

    @Test fun soonerAndSooner() {
        val m = Meter()
        m.front(true, start)
        val at = ArrayList<Long>()
        for (i in 0..60 * 60) { val now = start + i * 1000L; if (m.due(now, limit)) { m.thrown(now); at += (now - start) / min } }
        assertEquals(listOf(30L, 35L, 39L, 42L, 44L, 45L, 46L), at.take(7))
    }
}
