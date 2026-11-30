package n7.fidgetwidgets.bubbles

import android.content.Context
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Bubble wrap: where the bubbles are, how a pop and a regrowth look over time, and (for the
 * classic variant) which bubbles are popped right now.
 *
 * The rule of the animation: a bubble nobody touched does not move at all. There are two
 * one-shot moments only — the pop (a short swell, a fast collapse, one ring flying out) and,
 * [REGROW] seconds later, a slow regrowth. Tuned in docs/mockups/bubbles.
 */
object Bubbles {
    /** The sheet, in design units. */
    const val W = 500f
    const val H = 188f

    /** Seconds a popped bubble stays flat, and seconds it then takes to grow back. */
    const val REGROW = 8f
    const val GROW = 2.2f
    const val SWELL = 0.055f
    const val COLLAPSE = 0.16f
    const val RING = 0.34f
    /** A bubble can be popped again this long after its last pop: as soon as it starts to grow back. */
    const val READY = REGROW + 0.25f
    /** How much bigger than its rest size a bubble gets just before it collapses. */
    const val BULGE = 1.12f
    /** Age of a bubble that was never popped. */
    const val UNTOUCHED = 1000f

    class Bubble(val x: Float, val y: Float, val r: Float, val tone: Int) {
        /** 0 = small, 1 = medium, 2 = large: decides how hard it clicks. */
        val size get() = if (r < 21f) 0 else if (r < 25f) 1 else 2
        /** Two bubbles of one size still click a little differently. */
        val variant get() = tone % 2
    }

    private fun rnd(i: Int, k: Int): Float {
        val x = sin(i * 127.1 + k * 311.7) * 43758.5453
        return (x - floor(x)).toFloat()
    }

    /** Three staggered rows of eight, each bubble a little off its place and one of three sizes. */
    val all: List<Bubble> = buildList {
        for (row in 0 until 3) for (i in 0 until 8) {
            val n = size
            add(
                Bubble(
                    32f + (row % 2) * 29f + 58f * i + (rnd(n, 1) - 0.5f) * 6f,
                    34f + 60f * row + (rnd(n, 2) - 0.5f) * 6f,
                    floatArrayOf(19f, 23f, 27f)[(rnd(n, 3) * 3).toInt().coerceIn(0, 2)],
                    (rnd(n, 4) * 4).toInt().coerceIn(0, 3),
                )
            )
        }
    }

    /** Slow at both ends. */
    fun ease(p: Float): Float = (1f - cos(p.coerceIn(0f, 1f) * PI.toFloat())) / 2f

    /** Size of a bubble [age] seconds after it was popped: 1 = at rest, 0 = flat. */
    fun size(age: Float): Float = when {
        age < SWELL -> 1f + (BULGE - 1f) * sin(age / SWELL * PI.toFloat() / 2f)
        age < SWELL + COLLAPSE -> ((age - SWELL) / COLLAPSE).let { BULGE * (1f - it) * (1f - it) * (1f - it) }
        else -> ease((age - REGROW) / GROW)
    }

    /** The ring that flies out of a pop: radius as a share of the bubble's and stroke width, or null. */
    fun ring(age: Float): FloatArray? {
        val a = age - SWELL
        if (a < 0f || a > RING) return null
        val p = a / RING
        val out = 1f - (1f - p) * (1f - p) * (1f - p)
        return floatArrayOf(0.95f + 0.33f * out, 2.4f * (1f - p))
    }

    /** True while a bubble of this [age] is changing on screen. */
    fun moving(age: Float): Boolean = age < SWELL + COLLAPSE + RING || (age >= REGROW && age <= REGROW + GROW)

    // ---------------------------------------------------------------- what the classic variant remembers

    private const val PREFS = "bubbles"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun haptics(context: Context): Boolean = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()

    fun count(context: Context): Int = prefs(context).getInt("count", 0)

    /** Seconds since each bubble was popped. */
    fun ages(context: Context, now: Long = System.currentTimeMillis()): FloatArray {
        val stored = prefs(context).getString("pops", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        return FloatArray(all.size) { index ->
            val at = stored.getOrNull(index) ?: 0L
            if (at <= 0L || now < at) UNTOUCHED else ((now - at) / 1000f).coerceAtMost(UNTOUCHED)
        }
    }

    /** Pops bubble [index] if it is grown enough. Returns its radius, or 0 when nothing popped. */
    fun pop(context: Context, index: Int, now: Long = System.currentTimeMillis()): Float {
        if (index !in all.indices || ages(context, now)[index] < READY) return 0f
        val stored = prefs(context).getString("pops", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        val pops = LongArray(all.size) { stored.getOrNull(it) ?: 0L }
        pops[index] = now
        prefs(context).edit().putString("pops", pops.joinToString(",")).putInt("count", count(context) + 1).apply()
        return all[index].r
    }
}
