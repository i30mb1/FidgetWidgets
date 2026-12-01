package n7.fidgetwidgets.bubbles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BubbleGuestTest {
    private val M = BubbleGuestMotion
    private val fresh = FloatArray(Bubbles.all.size) { Bubbles.UNTOUCHED }

    @Test fun picksABigWholeBubbleTheSameWayEveryTime() {
        for (since in listOf(0L, 61_000L, 1_733_000_000_000L)) {
            val i = M.pick(fresh, since)
            assertEquals(27f, Bubbles.all[i].r)
            assertEquals(i, M.pick(fresh, since))
        }
        // a big one popped a moment ago is passed over
        val i = M.pick(fresh, 5_000L)
        val ages = fresh.copyOf().also { it[i] = 1f }
        assertTrue(M.pick(ages, 5_000L) != i || Bubbles.all.count { it.r >= 27f } == 1)
    }

    @Test fun onlyHisBubbleWhileHeIsInsideFreesHim() {
        assertFalse("flying in", M.frees(3, 3, 1f, 0f))
        assertTrue(M.frees(3, 3, M.IN + 0.1f, 0f))
        assertFalse("another bubble", M.frees(4, 3, 10f, 0f))
        assertFalse("already free", M.frees(3, 3, 20f, 12f))
    }

    @Test fun theVisitEndsAfterTheFarewell() {
        assertFalse(M.over(30f, 0f))
        assertTrue(M.over(M.SELF + M.LEAVE + 0.1f, 0f))
        assertFalse(M.over(12f + M.LEAVE - 0.1f, 12f))
        assertTrue(M.over(12f + M.LEAVE + 0.1f, 12f))
        assertEquals(M.LEAVE, M.left(12f, 12f), 1e-4f)
    }

    @Test fun heIsInsideOrOutsideNeverBoth() {
        for (index in Bubbles.all.indices.filter { Bubbles.all[it].r >= 27f }) {
            val m = M.moves(index)
            var t = 0f
            while (t < 70f) {
                for (ft in floatArrayOf(0f, 20f)) {
                    val p = M.pose(m, t, ft)
                    assertTrue("t $t ft $ft", p.inside + p.outside <= 1f)
                    if (ft == 0f && t > M.IN + 0.01f) assertEquals("sits inside at $t", 1f, p.inside)
                    if (ft > 0f && t > ft) assertEquals(0f, p.inside)
                    assertTrue("a sane size at $t", p.u in 5f..25f && p.bsx in 0.7f..1.3f && p.bsy in 0.7f..1.3f)
                }
                t += 0.05f
            }
            // in his bubble once settled, gone past the edge once the farewell is over
            val sat = M.pose(m, 8f, 0f)
            val b = Bubbles.all[index]
            assertTrue(abs(sat.x - b.x) < 6f && abs(sat.y - b.y) < 4f)
            val gone = M.pose(m, 20f + M.LEAVE + 0.01f, 20f)
            assertEquals(0f, gone.outside)
            val leaving = M.pose(m, 20f + M.LEAVE - 0.05f, 20f)
            assertTrue("past the edge at the end: ${leaving.x}", leaving.x > Bubbles.W + 30f || leaving.x < -30f)
        }
    }

    @Test fun hePressesHisFaceNowAndThen() {
        assertEquals(1f, M.press(M.PRESS_AT), 1e-4f)
        assertEquals(1f, M.press(M.PRESS_AT + M.PRESS_EVERY), 1e-3f)
        assertEquals(0f, M.press(M.PRESS_AT + M.PRESS_EVERY / 2f), 1e-4f)
        assertEquals(1f, BubbleGuestMotion.Track(0f to 0f, 1f to 1f).at(2f))
        assertEquals(0.5f, BubbleGuestMotion.Track(0f to 0f, 1f to 1f).at(0.5f), 1e-5f)
    }
}
