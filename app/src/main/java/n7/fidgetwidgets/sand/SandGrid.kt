package n7.fidgetwidgets.sand

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Sand as grains on a grid, one grain per cell.
 *
 * The rule is the one real sand follows: a grain moves only when there is room for it lower
 * down, steep enough to slide into. A grain inside the heap has no free cell around it, so it
 * never moves; a grain on a slope gentler than the angle of repose has nowhere steep enough to
 * go, so it stays too. Only what lies on top and is free falls or slides. Every grain keeps its
 * own colour for life, so nothing flickers.
 *
 * Each step every grain moves at most once, lowest grains first, so a falling column opens up
 * from the bottom like a real one. A grain on the surface looks up to [REACH] cells around it
 * for a free place lower down, steepest first: that lets the heap hold slopes of about 30
 * degrees at any tilt of the phone, not just in steps of 45.
 */
class SandGrid(val cols: Int, val rows: Int, fill: Float = FILL) {
    /** 0 = empty, otherwise 1 + the grain's tone. [MARK] is the one odd grain. */
    val cells = IntArray(cols * rows)
    private var steps = 0
    /** How many grains moved on the last step: 0 means the sand is at rest. */
    var moved = 0
        private set
    private val order = IntArray(cols * rows)
    private val keys = FloatArray(cols * rows)
    private val touched = BooleanArray(cols * rows)

    init {
        val count = (cols * rows * fill).toInt()
        // Lay the sand down flat at the bottom, row by row, each grain with its own tone.
        for (i in 0 until count) {
            val index = cols * rows - 1 - i
            cells[index] = 1 + Math.floorMod(hash(index, 7), TONES)
        }
        // The odd grain lies on top, in the middle.
        val topRow = rows - 1 - (count - 1) / cols
        cells[topRow * cols + cols / 2] = MARK
    }

    private fun hash(a: Int, b: Int): Int {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    val grains: Int get() = cells.count { it != 0 }

    /** Moves free grains once. [gx], [gy]: gravity on the screen, y down; its length does not matter. */
    fun step(gx: Float, gy: Float) {
        moved = 0
        val length = sqrt(gx * gx + gy * gy)
        if (length < 1e-3f) return
        val nx = gx / length
        val ny = gy / length
        steps++
        // Lowest first: sort the grains by how far down the gravity they already are.
        var n = 0
        for (i in cells.indices) if (cells[i] != 0) {
            order[n] = i
            keys[n] = -((i % cols) * nx + (i / cols) * ny)
            n++
        }
        sortByKey(n)
        touched.fill(false)
        val targets = targets(nx, ny)
        for (k in 0 until n) {
            val from = order[k]
            if (touched[from]) continue
            val x = from % cols
            val y = from / cols
            // A grain with no free cell around it is buried: it does not even look.
            if (!open(x, y)) continue
            var best = -1
            var bestDrop = 0f
            var bestReach = 0
            val salt = hash(from, steps)
            for ((t, target) in targets.withIndex()) {
                // Targets are sorted steepest first, then nearest: once worse than the best found, stop.
                if (best >= 0 && (target.drop < bestDrop - 1e-4f || target.reach > bestReach)) break
                val tx = x + target.dx
                val ty = y + target.dy
                if (tx !in 0 until cols || ty !in 0 until rows) continue
                val to = ty * cols + tx
                if (cells[to] != 0 || !clear(x, y, target.dx, target.dy, nx, ny)) continue
                // Equally good targets (the two diagonals under a grain): pick one by chance.
                if (best < 0 || ((salt ushr (t and 15)) and 1) == 1) {
                    best = to
                    bestDrop = target.drop
                    bestReach = target.reach
                }
            }
            if (best < 0) continue
            cells[best] = cells[from]
            cells[from] = 0
            touched[best] = true
            moved++
        }
    }

    private fun free(x: Int, y: Int) = x in 0 until cols && y in 0 until rows && cells[y * cols + x] == 0

    private fun open(x: Int, y: Int): Boolean {
        for (dy in -1..1) for (dx in -1..1) if ((dx != 0 || dy != 0) && free(x + dx, y + dy)) return true
        return false
    }

    /**
     * True when the way to the target is free: no jumping through grains. A grain rolls over the
     * surface, so the way is traced half a cell above the straight line (against gravity).
     */
    private fun clear(x: Int, y: Int, dx: Int, dy: Int, nx: Float, ny: Float): Boolean {
        val far = maxOf(abs(dx), abs(dy))
        for (i in 1 until far) {
            val cx = x + Math.round(dx * i / far.toFloat() - nx * 0.5f)
            val cy = y + Math.round(dy * i / far.toFloat() - ny * 0.5f)
            if ((cx != x || cy != y) && !free(cx, cy)) return false
        }
        // A diagonal step must not squeeze between two grains touching at the corner.
        if (far == 1 && dx != 0 && dy != 0 && !free(x + dx, y) && !free(x, y + dy)) return false
        return true
    }

    private class Target(val dx: Int, val dy: Int, val drop: Float, val reach: Int)

    private var cachedFor = Int.MIN_VALUE
    private var cached: List<Target> = emptyList()

    /**
     * Every place within [REACH] cells a grain could go, steep enough to slide into, steepest
     * first and nearest first. Looking a few cells along the surface is what lets a slope that
     * is too steep give way even when the next cell is taken.
     */
    private fun targets(nx: Float, ny: Float): List<Target> {
        val key = Math.round(Math.toDegrees(atan2(nx, ny).toDouble()) * 4).toInt()
        if (key == cachedFor) return cached
        cachedFor = key
        cached = buildList {
            for (dy in -REACH..REACH) for (dx in -REACH..REACH) {
                val reach = dx * dx + dy * dy
                if (reach == 0 || reach > REACH * REACH) continue
                val drop = (dx * nx + dy * ny) / sqrt(reach.toFloat())
                if (drop > REPOSE) add(Target(dx, dy, Math.round(drop * 50) / 50f, reach))
            }
        }.sortedWith(compareByDescending<Target> { it.drop }.thenBy { it.reach })
        return cached
    }

    private fun sortByKey(n: Int) {
        // Insertion sort: from one step to the next the order barely changes, so this is nearly linear.
        for (i in 1 until n) {
            val key = keys[i]
            val value = order[i]
            var j = i - 1
            while (j >= 0 && keys[j] > key) {
                keys[j + 1] = keys[j]
                order[j + 1] = order[j]
                j--
            }
            keys[j + 1] = key
            order[j + 1] = value
        }
    }

    /** True when the cell against gravity from ([col], [row]) is empty or outside: the grain lies on top. */
    fun exposed(col: Int, row: Int, gx: Float, gy: Float): Boolean {
        val length = sqrt(gx * gx + gy * gy).coerceAtLeast(1e-3f)
        val ux = if (gx / length > 0.38f) -1 else if (gx / length < -0.38f) 1 else 0
        val uy = if (gy / length > 0.38f) -1 else if (gy / length < -0.38f) 1 else 0
        val cx = col + ux
        val cy = row + uy
        return cx !in 0 until cols || cy !in 0 until rows || cells[cy * cols + cx] == 0
    }

    companion object {
        const val FILL = 0.42f
        const val TONES = 4
        const val MARK = 100
        /** Sine of the gentlest move a grain makes: slopes gentler than ~30 degrees hold. */
        const val REPOSE = 0.42f
        /** How far, in cells, a grain looks for somewhere lower to go. */
        const val REACH = 6
    }
}
