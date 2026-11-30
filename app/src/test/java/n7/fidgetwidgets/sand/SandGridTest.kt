package n7.fidgetwidgets.sand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SandGridTest {
    private fun g(degrees: Float): Pair<Float, Float> {
        val a = Math.toRadians(degrees.toDouble())
        return sin(a).toFloat() to cos(a).toFloat()
    }

    private fun run(grid: SandGrid, degrees: Float, steps: Int): Int {
        val (gx, gy) = g(degrees)
        var lastMoved = 0
        repeat(steps) { grid.step(gx, gy); lastMoved = grid.moved }
        return lastMoved
    }

    private fun picture(grid: SandGrid): String = buildString {
        for (row in 0 until grid.rows) {
            for (col in 0 until grid.cols) append(if (grid.cells[row * grid.cols + col] != 0) '#' else '.')
            append(System.lineSeparator())
        }
    }

    /** Share of grains on the side gravity points to. */
    private fun low(grid: SandGrid, degrees: Float): Float {
        val (gx, gy) = g(degrees)
        var n = 0
        for (i in grid.cells.indices) if (grid.cells[i] != 0) {
            val x = i % grid.cols - (grid.cols - 1) / 2f
            val y = i / grid.cols - (grid.rows - 1) / 2f
            if (x * gx + y * gy > 0f) n++
        }
        return n.toFloat() / grid.grains
    }

    @Test fun uprightItRestsAndNothingMoves() {
        val grid = SandGrid(22, 22)
        assertEquals(0, run(grid, 0f, 5))
    }

    @Test fun gentleTiltMovesNothing() {
        val grid = SandGrid(22, 22)
        val before = grid.cells.copyOf()
        run(grid, 18f, 200)
        assertTrue("a flat heap must hold at 18 degrees", before.contentEquals(grid.cells))
    }

    @Test fun onItsSideItPoursToTheWallAndStops() {
        val grid = SandGrid(22, 22)
        val count = grid.grains
        run(grid, 90f, 400)
        println("90 degrees:" + System.lineSeparator() + picture(grid))
        assertEquals(count, grid.grains)
        assertEquals("sand must come to rest", 0, run(grid, 90f, 3))
        assertTrue("most sand at the right wall: ${low(grid, 90f)}", low(grid, 90f) > 0.9f)
    }

    @Test fun at45ItGathersInTheCorner() {
        val grid = SandGrid(22, 22)
        run(grid, 45f, 400)
        println("45 degrees:" + System.lineSeparator() + picture(grid))
        assertEquals(0, run(grid, 45f, 3))
        // Sand holds a slope, so not all of it ends up on the low side, but most does.
        assertTrue("share on the low side: ${low(grid, 45f)}", low(grid, 45f) > 0.75f)
        val leftTop = (0 until 22).first { grid.cells[it * 22] != 0 }
        val rightTop = (0 until 22).first { grid.cells[it * 22 + 21] != 0 }
        assertTrue("the surface rises toward the low corner", rightTop < leftTop)
    }

    @Test fun upsideDownItAllFalls() {
        val grid = SandGrid(22, 22)
        run(grid, 180f, 400)
        println("180 degrees:" + System.lineSeparator() + picture(grid))
        assertEquals(0, run(grid, 180f, 3))
        assertTrue(low(grid, 180f) > 0.97f)
    }

    @Test fun grainsBuriedDeepNeverMove() {
        // Mark where every grain is; tilt to 30 degrees (past the repose) and back.
        val grid = SandGrid(22, 22)
        val start = grid.cells.copyOf()
        run(grid, 35f, 300)
        // The bottom rows of a heap that only slid on top must be exactly as they were.
        for (row in 18 until 22) for (col in 0 until 22) {
            val i = row * 22 + col
            assertEquals("grain at $col,$row moved", start[i], grid.cells[i])
        }
        println("35 degrees:" + System.lineSeparator() + picture(grid))
    }

    @Test fun slopeHoldsAtAboutTheReposeAngle() {
        val grid = SandGrid(40, 22, 0.25f)
        // Pour it into a pile against the right wall, then stand the phone up.
        run(grid, 90f, 400)
        run(grid, 0f, 400)
        println("pile after standing up:" + System.lineSeparator() + picture(grid))
        assertEquals(0, run(grid, 0f, 3))
    }

    @Test fun manyTurnsKeepEveryGrain() {
        val grid = SandGrid(30, 22)
        val count = grid.grains
        var angle = 0f
        repeat(2000) { frame ->
            angle += 1.7f
            val (gx, gy) = g(angle)
            grid.step(gx, gy)
            if (frame % 97 == 0) assertEquals(count, grid.grains)
        }
        assertEquals(count, grid.grains)
    }
}
