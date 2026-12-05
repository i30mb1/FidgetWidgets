package n7.fidgetwidgets.liquid

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Water on a dot grid under gravity of any direction.
 *
 * The body of water is "everything below a surface". The surface is a line square to gravity
 * that lags behind it on a spring (the slosh), plus a 1-D wave running along it (the splash
 * thrown up a wall when the surface turns fast). Exactly [count] cells are wet on every frame,
 * so water is never created or lost. Ported from docs/mockups/matter/engine.js.
 */
class WaterSim(val cols: Int, val rows: Int) {
    /** Where the surface's "down" points; follows gravity on a spring. Not normalised. */
    private var sx = 0f
    private var sy = 1f
    private var vx = 0f
    private var vy = 0f
    private val wave = FloatArray(SAMPLES)
    private val waveV = FloatArray(SAMPLES)
    private var time = 0f
    private val half = sqrt((cols * cols + rows * rows).toFloat()) / 2f
    val count = (cols * rows * FILL).roundToInt()

    private val values = FloatArray(cols * rows)
    private val sorted = FloatArray(cols * rows)

    /** After [settle]: depth of each cell under the surface in 10-unit cells; negative = dry. */
    val depth = FloatArray(cols * rows)
    /** After [settle]: each cell's place along the surface, -1..1. */
    val along = FloatArray(cols * rows)
    /** After [settle]: the unit vector the water has settled towards (y down). */
    var downX = 0f; private set
    var downY = 1f; private set

    /** Advances by [dt] seconds; [gx], [gy] is gravity on the screen as a unit vector, y down. */
    fun step(gx: Float, gy: Float, dt: Float) {
        val h = dt / SUBSTEPS
        repeat(SUBSTEPS) {
            val px = sx
            val py = sy
            // Stiff enough to follow, loose enough to overshoot once or twice.
            vx += (STIFF * (gx - sx) - DAMP * vx) * h
            vy += (STIFF * (gy - sy) - DAMP * vy) * h
            sx += vx * h
            sy += vy * h
            // How fast the surface is turning: that is what throws a wave up the wall.
            val turn = (px * sy - py * sx) / h
            for (j in 0 until SAMPLES) {
                val u = (j / (SAMPLES - 1f) - 0.5f) * 2f
                val left = wave[if (j > 0) j - 1 else 0]
                val right = wave[if (j < SAMPLES - 1) j + 1 else SAMPLES - 1]
                waveV[j] += (900f * (left + right - 2f * wave[j]) - 26f * wave[j] - 2.4f * waveV[j] + turn * u * 9f) * h
            }
            var mean = 0f
            for (j in 0 until SAMPLES) {
                wave[j] += waveV[j] * h
                mean += wave[j]
            }
            mean /= SAMPLES
            for (j in 0 until SAMPLES) wave[j] -= mean
        }
        time += dt
    }

    /** Works out which cells are wet right now. [fine] = how much finer the grid is than 10 units. */
    fun settle(fine: Float) {
        val length = sqrt(sx * sx + sy * sy).takeIf { it > 1e-4f } ?: 1f
        val nx = sx / length
        val ny = sy / length
        downX = nx
        downY = ny
        for (row in 0 until rows) for (col in 0 until cols) {
            val x = col - (cols - 1) / 2f
            val y = row - (rows - 1) / 2f
            val u = (x * -ny + y * nx) / half
            val f = (u * 0.5f + 0.5f) * (SAMPLES - 1)
            val i = floor(f).toInt().coerceIn(0, SAMPLES - 2)
            // The splash wave plus a slow swell, so that still water is never dead.
            val lift = wave[i] + (wave[i + 1] - wave[i]) * (f - i) + SWELL * sin(time * 1.9f + u * 7f) * fine
            val index = row * cols + col
            along[index] = u
            values[index] = x * nx + y * ny + lift * fine
        }
        values.copyInto(sorted)
        sorted.sort()
        val level = sorted[sorted.size - count]
        for (i in values.indices) depth[i] = (values[i] - level) / fine
    }

    /**
     * The surface has caught up with gravity and the splash has died down: only the slow swell is left, so the water
     * can be drawn a few times a second instead of every frame.
     */
    val calm: Boolean get() {
        if (vx * vx + vy * vy > CALM_SPEED * CALM_SPEED) return false
        for (j in 0 until SAMPLES) if (kotlin.math.abs(wave[j]) > CALM_WAVE || kotlin.math.abs(waveV[j]) > CALM_WAVE * 10f) return false
        return true
    }

    /** Seconds this water has been simulated for. */
    val seconds: Float get() = time

    companion object {
        /** Share of the widget that is water. */
        const val FILL = 0.46f
        private const val SAMPLES = 64
        private const val SUBSTEPS = 4
        const val STIFF = 70f
        const val DAMP = 4.2f
        const val SWELL = 0.22f
        private const val CALM_SPEED = 0.01f
        private const val CALM_WAVE = 0.01f
    }
}
