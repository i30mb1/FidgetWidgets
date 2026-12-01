package n7.fidgetwidgets.crack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Glitch's visit to «Трещины»: which crack he takes, when a tap calls him out, where he flies. */
class CrackGuestTest {
    private fun glass(vararg pts: Pair<Float, Float>) = CrackModel(CrackModel.GLASS).apply {
        pts.forEachIndexed { i, (x, y) -> tap(x, y, i.toFloat()) }
    }

    @Test fun heTakesTheNewestCrackAndTheOthersStay() {
        val m = glass(40f to 50f, 120f to 200f, 200f to 90f)
        val spot = CrackGuest.pick(m, 10f, 1L)
        assertEquals(200f, spot.x, 0f)
        assertEquals(90f, spot.y, 0f)
        assertEquals("the pattern of the slot it was in", 2, spot.pattern)
        assertEquals(2, m.hits.size)
        assertEquals(120f, m.hits.last().x, 0f)
        // a new tap takes the freed slot, and the sheet breaks only after all the others
        assertEquals(CrackModel.Event.CRACK, m.tap(60f, 220f, 11f))
        assertEquals(3, m.hits.size)
    }

    @Test fun onACleanSheetHeKnocksHisOwn() {
        for (material in 0..2) {
            val m = CrackModel(material)
            val spot = CrackGuest.pick(m, 1f, 7L)
            assertTrue(spot.own)
            if (material == CrackModel.PLATE) {
                val dx = spot.x - CrackGeo.C; val dy = spot.y - CrackGeo.C
                assertTrue("on the plate", dx * dx + dy * dy < CrackModel.PLATE_R * CrackModel.PLATE_R)
            }
        }
    }

    @Test fun nothingIsTakenWhileTheSheetBreaks() {
        val m = glass(*Array(8) { (20f + it * 30f) to 130f })
        assertTrue(m.locked(7.5f))
        assertNull(m.takeLast(7.5f))
        assertTrue(CrackGuest.pick(m, 7.5f, 0L).own)
    }

    @Test fun aTapNearHimWhilePeekingCallsHimOut() {
        val spot = CrackGuest.Spot(150f, 150f, 0)
        assertTrue(CrackGuest.calls(spot, 170f, 130f, 5f, null))
        assertFalse("too far", CrackGuest.calls(spot, 60f, 150f, 5f, null))
        assertFalse("he is out already", CrackGuest.calls(spot, 150f, 150f, 8f, 6f))
        assertEquals("not before his eyes are in", CrackGuest.PEEK0, CrackGuest.outFor(0.3f), 0f)
        assertEquals(12f, CrackGuest.outFor(12f), 0f)
        assertEquals(CrackGuest.PEEK_MAX + CrackGuest.END, CrackGuest.over(null), 0f)
        // a classic tap lands on the middle of a 65-unit cell (nudged by up to 6): the cell holding the crack always counts
        val cx = 130f + 32.5f + 6f
        assertTrue(CrackGuest.near(CrackGuest.Spot(130.1f, 130.1f, 0), cx, cx))
    }

    @Test fun heStaysOnTheCardAndLeavesPastTheEdge() {
        for ((x, y) in listOf(10f to 10f, 250f to 250f, 130f to 130f, 240f to 30f)) {
            val spot = CrackGuest.Spot(x, y, 0)
            var t = CrackGuest.out(null)
            while (t < CrackGuest.out(null) + CrackGuest.BOW1) {
                val p = CrackGuest.pose(spot, t, null, t, false)
                if (t - CrackGuest.out(null) > CrackGuest.SQUEEZE1) {
                    assertTrue("x ${p.x} at $t for $x,$y", p.x in CrackGuest.UNIT..CrackGeo.SIZE - CrackGuest.UNIT)
                    assertTrue("y ${p.y} at $t for $x,$y", p.y in CrackGuest.UNIT..CrackGeo.SIZE - 2f * CrackGuest.UNIT)
                }
                t += 0.05f
            }
            val gone = CrackGuest.pose(spot, CrackGuest.over(null), null, 0f, false)
            assertTrue("off the card at the end", gone.x < -CrackGuest.UNIT || gone.x > CrackGeo.SIZE + CrackGuest.UNIT || gone.y < -2f * CrackGuest.UNIT)
        }
    }

    @Test fun theCrackIsSewnSectorBySectorAndTheStitchesFade() {
        for (b in 0 until CrackGuest.SECTORS) {
            assertEquals(0f, CrackGuest.sewn(0f, b), 0f)
            assertEquals(1f, CrackGuest.sewn(1f, b), 0f)
        }
        assertTrue(CrackGuest.sewn(0.5f, 2) == 1f && CrackGuest.sewn(0.5f, 9) == 0f)
        for (i in 0 until CrackGuest.STITCHES) assertEquals(0f, CrackGuest.stitch(1f + CrackGuest.STITCH_LIFE + 0.01f, i), 0f)
        // every piece of every crack lies in one sector
        for (material in 0..2) for (pattern in listOf(CrackGuest.OWN, 0, 3)) {
            val crack = CrackGuest.crack(material, CrackGuest.Spot(100f, 100f, pattern))
            val s = CrackSectors(crack)
            assertEquals(crack.segs.size, s.segs.sumOf { it.size })
            assertEquals(crack.dust.size, s.dust.sumOf { it.size })
        }
    }

    @Test fun theSpotSurvivesTheAppGoing() {
        val s = CrackGuest.Spot(12.5f, 200f, 4)
        val back = CrackGuest.Spot.decode(s.encode())!!
        assertEquals(12.5f, back.x, 0f); assertEquals(200f, back.y, 0f); assertEquals(4, back.pattern)
        assertNull(CrackGuest.Spot.decode("junk"))
    }
}
