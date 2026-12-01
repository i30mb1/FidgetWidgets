package n7.fidgetwidgets.route

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a lost game of «Маршрут» calls Glitch to help (RouteHelp). */
class RouteHelpTest {
    /** Plays games lost at these way lengths; returns the games (1-based) that called him, the run starting again after each call. */
    private fun calls(vararg lens: Int): List<Int> {
        var run = 0
        val out = ArrayList<Int>()
        for ((i, len) in lens.withIndex()) {
            run = RouteHelp.next(run, len)
            if (RouteHelp.calls(run)) { out += i + 1; run = 0 }
        }
        return out
    }

    @Test fun twoShortGamesInARowCallHim() = assertEquals(listOf(2), calls(3, 3))

    @Test fun aWayOfFourStillCountsAsShort() = assertEquals(listOf(2), calls(4, 3))

    @Test fun oneShortGameDoesNot() = assertEquals(emptyList<Int>(), calls(3))

    @Test fun aLongerGameBreaksTheRun() = assertEquals(emptyList<Int>(), calls(3, 5, 3))

    @Test fun longGamesNeverCallHim() = assertEquals(emptyList<Int>(), calls(5, 7, 9, 12))

    @Test fun theRunStartsAgainAfterACall() = assertEquals(listOf(2, 4), calls(3, 3, 3, 4))

    // ---- a home-screen tap read (RouteTap): the document's memory may be from before the tap or from after it

    /** The memory a tap brings: the way [len] long, at [pos], [exp] wanted, [lost] games lost (the last at [lostLen]), the last cell [lastc] tapped [ago] s ago. */
    private fun extra(input: Boolean = true, len: Int = 3, pos: Int = 0, exp: Int = 4, lost: Int = 0, lostLen: Int = 0, lastc: Int = 0, ago: Float = 9f, shows: Int? = null): FloatArray {
        val clk = 1000f
        val e = floatArrayOf(0f, if (input) 1f else 0f, len.toFloat(), pos.toFloat(), exp.toFloat(), 0f, (lost * 16 + lostLen).toFloat(), lastc.toFloat(), clk, clk + 100f - ago)
        return if (shows == null) e else e + shows.toFloat()
    }
    private fun read(e: FloatArray, cell: Int?, seen: Int = 0) = RouteTap.read(e, cell, seen, 100f)

    @Test fun aWrongCellBeforeTheDocumentKnows() {
        val v = read(extra(len = 3, exp = 4), cell = 2)
        assertEquals(3, v.failedLen); assertEquals(1, v.seen); assertFalse(v.won)
    }

    @Test fun theSameMistakeIsNotCountedTwiceWhenTheDocumentCatchesUp() {
        // counted before it was worked out (seen 1); the next tap shows it in the record: nothing new
        val v = read(extra(input = false, lost = 1, lostLen = 3), cell = null, seen = 1)
        assertEquals(-1, v.failedLen); assertEquals(1, v.seen)
    }

    @Test fun aWrongCellAfterTheDocumentKnows() {
        val v = read(extra(input = false, lost = 1, lostLen = 4, lastc = 2, ago = 0.05f), cell = 2, seen = 0)
        assertEquals(4, v.failedLen); assertEquals(1, v.seen)
    }

    @Test fun aRightCellIsNoMistake() {
        assertEquals(-1, read(extra(exp = 4), cell = 4).failedLen)
        // worked out already, and the next cell wanted happens to be elsewhere: still no mistake (the calm after a tap: input 0)
        assertEquals(-1, read(extra(input = false, pos = 1, exp = 7, lastc = 4, ago = 0.05f), cell = 4).failedLen)
        // a long press: the calm is over, input is 1 again, but the cell was worked out a moment ago
        assertEquals(-1, read(extra(input = true, pos = 1, exp = 7, lastc = 4, ago = 0.3f), cell = 4).failedLen)
    }

    @Test fun theWayRepeatedBeforeOrAfterTheDocumentKnows() {
        assertTrue(read(extra(len = 3, pos = 2, exp = 5, shows = 1), cell = 5).won)
        assertTrue(read(extra(input = false, len = 3, pos = 3, exp = 5, lastc = 5, ago = 0.04f, shows = 1), cell = 5).won)
        assertTrue(read(extra(input = false, shows = RouteGuest.WON), cell = null).won)
        assertFalse(read(extra(len = 3, pos = 1, exp = 5, shows = 1), cell = 5).won)
    }

    @Test fun heGivesUpOnlyAfterHisLastShow() {
        assertFalse(read(extra(exp = 4, shows = 1), cell = 2).gaveUp)
        assertTrue(read(extra(exp = 4, shows = RouteGuest.SHOWS), cell = 2).gaveUp)
        assertTrue(read(extra(input = false, lost = 2, lostLen = 3, shows = RouteGuest.LEFT), cell = null, seen = 2).gaveUp)
    }

    @Test fun anOldDocumentsTapWithoutTheMemory() = assertEquals(-1, read(floatArrayOf(5f), cell = 3).failedLen)

    @Test fun threshold() {
        assertEquals(1, RouteHelp.next(0, RouteHelp.SHORT))
        assertEquals(0, RouteHelp.next(1, RouteHelp.SHORT + 1))
        assertFalse(RouteHelp.calls(RouteHelp.MISTAKES - 1))
        assertTrue(RouteHelp.calls(RouteHelp.MISTAKES))
    }
}
