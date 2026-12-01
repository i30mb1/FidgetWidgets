package n7.fidgetwidgets.bottle

import n7.fidgetwidgets.bottle.BottlePhysics.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BottleGuestTest {
    private val g = BottleGuest

    @Test fun threeMissesInARowCallHim() {
        var m = 0
        val calls = listOf(Outcome.FALL, Outcome.FALL, Outcome.FALL).map { o -> BottleGuest.Rules.miss(m, o).also { m = it.first }.second }
        assertEquals(listOf(false, false, true), calls)
        assertEquals("the count starts again after a call", 0, m)
    }

    @Test fun aStandOrACapEndsTheRun() {
        assertEquals(0 to false, BottleGuest.Rules.miss(2, Outcome.STAND))
        assertEquals(0 to false, BottleGuest.Rules.miss(2, Outcome.CAP))
        assertEquals(2 to false, BottleGuest.Rules.miss(1, Outcome.FALL))
    }

    @Test fun hisSpinAlwaysStandsInEveryLevel() {
        var up = BottlePhysics.MIN_UP
        while (up <= BottlePhysics.MAX_UP) {
            val th = BottlePhysics.Throw(up, g.forcedSpin(up))
            val a = BottlePhysics.wrap(th.landAngle)
            assertTrue("up $up lands at $a", abs(a - g.LEAN) < 0.5f)
            assertTrue("up $up turns at least once", th.landAngle > 300f)
            // and it stays the flip that was thrown: the nearest whole turn, not an extra one
            val own = BottlePhysics.Throw(up, up * BottlePhysics.SPIN_PER_UP).landAngle
            assertTrue("up $up: $own -> ${th.landAngle}", abs(th.landAngle - maxOf(own, 360f)) <= 180f + g.LEAN)
            up += 5f
        }
    }

    @Test fun aVisitTimeline() {
        val v0 = BottleGuest.Visit(since = 1_000_000L)
        val at = { s: Float -> 1_000_000L + (s * 1000).toLong() }
        assertFalse("arriving: no throw", v0.open(at(1f)))
        assertTrue("sitting: his throw", v0.helping(at(3f)) && v0.open(at(3f)))
        assertTrue("the arrival is drawn frame by frame", v0.moving(at(1f)) && !v0.moving(at(3.5f)))
        // the first throw he stands: still inside
        val v1 = v0.thrown(at(10f), 0.8f, forced = true, egg = false)
        assertEquals(1, v1.helped); assertEquals(0L, v1.out)
        assertEquals(10f, v1.idleFrom(), 0.001f)
        // the last one plans his exit: landed, cheered
        val v2 = v1.thrown(at(20f), 0.8f, forced = true, egg = false)
        assertEquals(at(20f + 0.8f + g.CHEER).toDouble(), v2.out.toDouble(), 2.0)
        assertTrue("cheering: still sitting, no throw", v2.sitting(at(21f)) && !v2.open(at(21f)))
        assertFalse("climbing out: no throw", v2.open(v2.out + 1000L))
        assertTrue("gone: the bottle is free", v2.open(v2.out + (g.EXIT * 1000).toLong()))
        assertEquals(0.5f, v2.xt(v2.out + 500L), 0.001f)
        assertEquals(-1f, v2.xt(v2.out - 500L), 0.001f)
        // with the egg he waits for it to end
        val v3 = v1.thrown(at(20f), 0.8f, forced = true, egg = true)
        assertEquals(at(20f + 0.8f + BottleScene.EGG_LEN).toDouble(), v3.out.toDouble(), 2.0)
    }

    @Test fun whatTheDocumentIsTold() {
        val v = BottleGuest.Visit(since = 0L, helped = 1, last = 12_000L)
        val s = v.spec(30_000L)
        assertEquals(30f, s.at, 0.001f)
        assertEquals(1, s.need)
        assertEquals(12f, s.idleFrom, 0.001f)
        assertNull(s.outAt)
        assertEquals(12_000L + 60_000L, v.idleEnd())
        assertEquals(g.ARRIVE, BottleGuest.Visit(since = 0L).idleFrom(), 0.001f)
        assertEquals(25f, BottleGuest.Visit(0L, 2, 20_000L, 25_000L).spec(26_000L).outAt!!, 0.001f)
    }

    @Test fun keysMeetAtRest() {
        for (i in g.REST.indices) {
            assertEquals("arrival ends at rest ($i)", g.REST[i], g.ARRIVAL[i].at(g.ARRIVE + 1f), 0.001f)
            assertEquals("exit starts at rest ($i)", g.REST[i], g.LEAVING[i].at(-1f), 0.001f)
        }
    }
}
