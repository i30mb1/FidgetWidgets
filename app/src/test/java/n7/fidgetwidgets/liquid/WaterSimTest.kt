package n7.fidgetwidgets.liquid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** Turns the "phone" and checks the water keeps its amount, stays one body and ends up at the low wall. */
class WaterSimTest {
    private fun wet(sim: WaterSim) = sim.depth.count { it >= 0f }

    /** Wet cells that have no wet neighbour beside, above or below them. */
    private fun lonely(sim: WaterSim): Int {
        var count = 0
        for (row in 0 until sim.rows) for (col in 0 until sim.cols) {
            fun isWet(c: Int, r: Int) = c in 0 until sim.cols && r in 0 until sim.rows && sim.depth[r * sim.cols + c] >= 0f
            if (isWet(col, row) && !isWet(col + 1, row) && !isWet(col - 1, row) && !isWet(col, row + 1) && !isWet(col, row - 1)) count++
        }
        return count
    }

    @Test fun keepsItsAmountAndStaysTogether() {
        val sim = WaterSim(22, 22)
        var angle = 0f
        for (frame in 0 until 1500) {
            // A new pose every second and a half, anywhere on the full circle.
            val target = ((frame / 45) * 2.39996f) % 6.2832f
            angle += (target - angle) * 0.25f
            sim.step(sin(angle), cos(angle), 1f / 30f)
            sim.settle(1f)
            assertEquals(sim.count, wet(sim))
            assertEquals(0, lonely(sim))
        }
    }

    private fun shareWhere(gx: Float, gy: Float): Float {
        val sim = WaterSim(22, 22)
        repeat(150) { sim.step(gx, gy, 1f / 30f) }
        sim.settle(1f)
        var low = 0
        for (row in 0 until 22) for (col in 0 until 22) {
            if (sim.depth[row * 22 + col] >= 0f && (col - 10.5f) * gx + (row - 10.5f) * gy > 0f) low++
        }
        return low.toFloat() / sim.count
    }

    @Test fun onItsSideStandsAtTheWall() { assertTrue(shareWhere(1f, 0f) > 0.95f) }
    @Test fun upsideDownLiesOnTheCeiling() { assertTrue(shareWhere(0f, -1f) > 0.95f) }

    /** Left still, the water calms down within a few seconds (the service then draws rarely); a turn stirs it again. */
    @Test fun calmsDownWhenStillAndStirsOnATurn() {
        val sim = WaterSim(22, 22)
        repeat(30) { sim.step(0.7f, 0.7f, 1f / 25f) }
        assertTrue(!sim.calm)
        repeat(25 * 5) { sim.step(0f, 1f, 1f / 25f) }
        assertTrue(sim.calm)
        sim.step(0.3f, 0.95f, 1f / 25f)
        assertTrue(!sim.calm)
    }
}
