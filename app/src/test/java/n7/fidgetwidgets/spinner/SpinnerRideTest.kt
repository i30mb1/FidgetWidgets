package n7.fidgetwidgets.spinner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Glitch's ride on the spinner: the rules both variants follow ([SpinnerRide]). */
class SpinnerRideTest {
    private val R = SpinnerRide

    @Test fun leavesAMinuteAfterTheLastTouchButNotPastTheCap() {
        assertEquals(60f, R.leaveAt(0f), 1e-4f)
        assertEquals(70f, R.leaveAt(10f), 1e-4f)
        assertEquals(R.CAP, R.leaveAt(40f), 1e-4f)
        // gone home before the visit alarm's 80 s (Visits.SHORT)
        assertTrue(R.CAP + R.LEAVE_LEN < 78f)
    }

    @Test fun sitsOnTheBladeNearestTheTopRight() {
        assertEquals(0f, R.seatAdd(30f, 3), 1e-4f)
        assertEquals(120f, R.seatAdd(-90f, 3), 1e-4f)   // blades at -90, 30, 150
        assertEquals(180f, R.seatAdd(200f, 2), 1e-4f)   // blades at 200, 380 = 20
        for (rest in listOf(0f, 77f, 181f, 359f)) for (b in listOf(2, 3, 4))
            assertTrue(abs(R.wrap(rest + R.seatAdd(rest, b) - R.SEAT_AT)) <= 180f / b + 1e-3f)
    }

    @Test fun wrapsAngles() {
        assertEquals(10f, R.wrap(370f), 1e-4f)
        assertEquals(-170f, R.wrap(190f), 1e-4f)
        assertEquals(-90f, R.wrap(-450f), 1e-4f)
    }

    @Test fun onlyAFastSpinWhileRidingBlowsHimOff() {
        val leave = 60f
        assertFalse(R.flings(R.CRUISE, 10f, leave, 0f))
        assertTrue(R.flings(R.FLING + 1f, 10f, leave, 0f))
        assertTrue(R.flings(-R.FLING - 1f, 10f, leave, 0f))
        assertFalse("still flying in", R.flings(2000f, 1f, leave, 0f))
        assertFalse("climbing off", R.flings(2000f, 61f, leave, 0f))
        assertFalse("already blown off", R.flings(2000f, 10f, leave, 8f))
        // the motor runs from the push to COAST before he climbs off
        assertFalse(R.motor(1.5f, leave, 0f))
        assertTrue(R.motor(2f, leave, 0f))
        assertFalse(R.motor(leave - R.COAST + 0.1f, leave, 0f))
        // the motor's push holds CRUISE against the document's friction
        assertEquals(R.MOTOR, R.CRUISE * SpinnerScene.FRICTION + SpinnerScene.DRY_FRICTION, 1e-3f)
    }

    @Test fun theAppTrustsTheDocumentOrAClearlyFastRelease() {
        assertTrue(R.flungOnRelease(12.3f, 0f, 13f, 60f))
        assertTrue(R.flungOnRelease(0f, R.FLING * 1.2f, 13f, 60f))
        assertFalse("a hair over the line: the document may still have him", R.flungOnRelease(0f, R.FLING * 1.05f, 13f, 60f))
        assertFalse(R.flungOnRelease(12f, 3000f, 0.5f, 60f))
    }

    @Test fun landsOnTheSeatAndLeavesFromIt() {
        val seat = 40f
        val sx = R.C + R.R * sin(seat * R.DEG); val sy = R.C - R.R * cos(seat * R.DEG) - R.LIFT
        val start = R.pose(0f, seat, 0f, 60f)
        assertTrue("comes from outside the card", start.x > 260f || start.y < 0f)
        val landed = R.pose(R.ARRIVE, seat, 0f, 60f)
        assertEquals(sx, landed.x, 0.01f); assertEquals(sy, landed.y, 0.01f)
        val riding = R.pose(30f, seat, R.CRUISE, 60f)
        assertEquals(sx, riding.x, 0.01f); assertEquals(1f, riding.alpha, 0f); assertEquals(1f, riding.seated, 0f)
        assertEquals("upright, a slight lean only", 0f, riding.tilt, 12f)
        val off = R.pose(60.1f, seat, 0f, 60f)
        assertEquals(sx, off.x, 0.5f)
        val gone = R.pose(60f + R.LEAVE_LEN + 0.01f, seat, 0f, 60f)
        assertEquals(0f, gone.alpha, 0f)
        assertTrue("left past the top right", gone.x > 260f && gone.y < 0f)
    }

    @Test fun blownOffAlongTheBladesPathAndOutOfTheWidget() {
        val seat = 90f    // the blade points right: turning clockwise, it moves down
        val p0 = R.pose(10f, seat, 0f, 60f, flungAt = 10f, flingSeat = seat, flingDir = 1f)
        assertEquals(R.C + R.R, p0.x, 0.01f)
        val p = R.pose(10.1f, seat, 0f, 60f, flungAt = 10f, flingSeat = seat, flingDir = 1f)
        assertTrue(p.y > p0.y + 20f); assertEquals(p0.x, p.x, 0.5f)
        assertEquals(1f, p.dizzy, 0f)
        val back = R.pose(10.1f, seat, 0f, 60f, flungAt = 10f, flingSeat = seat, flingDir = -1f)
        assertTrue(back.y < p0.y - 20f)
        val out = R.pose(10f + R.FLY_LEN * 0.8f, seat, 0f, 60f, flungAt = 10f, flingSeat = seat, flingDir = 1f)
        assertTrue("out of the widget before he vanishes", out.y > 260f + 2 * R.U || out.x > 260f + 2 * R.U || out.x < -2 * R.U || out.y < -2 * R.U)
        assertEquals(0f, R.pose(10f + R.FLY_LEN + 0.01f, seat, 0f, 60f, 10f, seat, 1f).alpha, 0f)
    }

    @Test fun theClassicRideTurnsByItsOwnSpeed() {
        val leave = 60f
        assertEquals(0f, R.rideAngle(R.PUSH, leave), 1e-4f)
        for (t in listOf(2.5f, 3.9f, 20f, 58f, 59f)) {
            val num = (R.rideAngle(t + 0.001f, leave) - R.rideAngle(t - 0.001f, leave)) / 0.002f
            assertEquals("speed at $t", R.rideSpeed(t, leave), num, R.CRUISE * 0.01f)
        }
        assertEquals(R.CRUISE, R.rideSpeed(30f, leave), 1e-3f)
        assertTrue(R.rideSpeed(leave, leave) < R.CRUISE * 0.1f)
    }

    @Test fun coastsLikeTheDocument() {
        val (t, a) = R.coast(1000f)
        assertTrue(t in 3f..7f)
        assertTrue(a > 500f && a < 1000f / SpinnerScene.FRICTION)
        assertEquals(0f, R.coast(0f).second, 0f)
        assertTrue(R.coast(-1000f).second < 0f)
    }
}
