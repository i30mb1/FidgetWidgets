package n7.fidgetwidgets.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fixed simulation steps up to "now" (ghost, fluff, aquarium), whatever the phone's uptime. */
class StepsTest {

    private fun run(from: Float, to: Float, step: Float): Pair<Int, Float> {
        var n = 0
        var sum = 0f
        var at = from
        steps(from, to, step) { dt, t -> n++; sum += dt; at = t }
        assertEquals(to, at)
        return n to sum
    }

    @Test fun cutsASecondIntoSixtySteps() {
        val (n, sum) = run(10f, 11f, 1f / 60f)
        assertEquals(60, n)
        assertEquals(1f, sum, 1e-4f)
    }

    // 02.12.2026 ANRs: elapsedRealtime in seconds as Float after ~6 days of uptime — adding 1/60 no longer moves it
    @Test(timeout = 2000) fun endsAfterAWeekOfUptime() {
        val week = 7 * 24 * 3600f
        val (n, _) = run(week, week + 3f, 1f / 60f)
        assertEquals(180, n)
    }

    @Test(timeout = 2000) fun endsAfterAMonthOfUptime() {
        val month = 30 * 24 * 3600f
        val (n, _) = run(month, month + 2f, 1f / 30f)
        assertEquals(60, n)
    }

    @Test fun nothingWhenTimeDidNotMove() {
        var n = 0
        steps(5f, 5f, 1f / 60f) { _, _ -> n++ }
        steps(5f, 4f, 1f / 60f) { _, _ -> n++ }
        assertEquals(0, n)
    }
}
