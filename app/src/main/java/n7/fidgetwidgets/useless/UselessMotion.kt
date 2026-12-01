package n7.fidgetwidgets.useless

import kotlin.math.floor

/**
 * How the useless machine moves, as key poses in time: one routine per character. The
 * document, the classic picture and the app's haptics all play from these keys, so they agree.
 * Units: a 260 x 260 card, seconds, the lever from -1 (off) to 1 (on).
 */
object UselessMotion {
    /** One key pose: lid 0..1, wrist x/y, glove angle (degrees, 180 = pointing left), lever, eyes 0..1, shake. */
    class Key(val t: Float, val lid: Float, val wx: Float, val wy: Float, val angle: Float, val lever: Float, val eyes: Float = 0f, val shake: Float = 0f)

    class Routine(val name: String, val keys: List<Key>) {
        val length = keys.last().t
        /** When the lever is back off: the next tap is taken from then on. */
        val offAt = keys.first { it.lever <= -0.99f }.t
        /** When the lid lands shut after being open (for the haptics), and when the hand flicks the lever. */
        val slams: List<Float> = keys.zipWithNext().filter { (a, b) -> a.lid > 0.2f && b.lid < 0.05f }.map { it.second.t }
        val flick = keys.zipWithNext().first { (a, b) -> a.lever > 0f && b.lever < 0f }.second.t
    }

    // Wrist positions; the finger points 15 units from the wrist along the glove's angle.
    internal val H = floatArrayOf(152f, 156f, -90f)    // hidden in the box, pointing up
    internal val U = floatArrayOf(168f, 80f, -140f)    // up out of the box
    internal val R = floatArrayOf(165f, 103f, 180f)    // touching the lever's ball from the right
    internal val L = floatArrayOf(139f, 103f, 180f)    // the lever pushed over
    private val HOVER = floatArrayOf(174f, 92f, 168f) // dithering

    private fun k(t: Float, lid: Float, p: FloatArray, lever: Float, eyes: Float = 0f, shake: Float = 0f) = Key(t, lid, p[0], p[1], p[2], lever, eyes, shake)

    val NORMAL = Routine("normal", listOf(
        k(0f, 0f, H, 1f), k(0.22f, 1f, H, 1f), k(0.42f, 1f, U, 1f), k(0.6f, 1f, R, 1f), k(0.74f, 1f, L, -1f),
        k(0.92f, 1f, U, -1f), k(1.1f, 1f, H, -1f), k(1.3f, 0f, H, -1f), k(1.36f, 0f, H, -1f, 0f, 1.5f), k(1.5f, 0f, H, -1f),
    ))
    val FAST = Routine("fast", listOf(
        k(0f, 0f, H, 1f), k(0.08f, 1f, H, 1f), k(0.2f, 1f, R, 1f), k(0.27f, 1f, L, -1f), k(0.4f, 1f, H, -1f),
        k(0.5f, 0f, H, -1f), k(0.55f, 0f, H, -1f, 0f, 2f), k(0.7f, 0f, H, -1f),
    ))
    val TEASE = Routine("tease", listOf(
        k(0f, 0f, H, 1f), k(0.9f, 0.3f, H, 1f, 1f), k(1.6f, 0.3f, H, 1f, 1f), k(1.75f, 1f, H, 1f), k(1.95f, 1f, U, 1f),
        k(2.1f, 1f, R, 1f), k(2.2f, 1f, L, -1f), k(2.4f, 1f, H, -1f), k(2.55f, 0f, H, -1f), k(2.6f, 0f, H, -1f, 0f, 1.5f), k(2.75f, 0f, H, -1f),
    ))
    val FAKE = Routine("fake", listOf(
        k(0f, 0f, H, 1f), k(0.22f, 1f, H, 1f), k(0.45f, 1f, U, 1f), k(0.62f, 1f, HOVER, 1f), k(0.8f, 1f, R, 1f), k(0.95f, 1f, HOVER, 1f),
        k(1.1f, 1f, R, 1f), k(1.3f, 1f, U, 1f), k(1.75f, 1f, U, 1f), k(1.85f, 1f, R, 1f), k(1.93f, 1f, L, -1f), k(2.1f, 1f, U, -1f),
        k(2.25f, 1f, H, -1f), k(2.45f, 0f, H, -1f), k(2.6f, 0f, H, -1f),
    ))
    val WAIT = Routine("wait", listOf(
        k(0f, 0f, H, 1f), k(1.4f, 0f, H, 1f), k(1.5f, 1f, H, 1f), k(1.62f, 1f, R, 1f), k(1.7f, 1f, L, -1f), k(1.84f, 1f, H, -1f),
        k(1.95f, 0f, H, -1f), k(2.0f, 0f, H, -1f, 0f, 2.5f), k(2.15f, 0f, H, -1f),
    ))
    val ANGRY = Routine("angry", listOf(
        k(0f, 0f, H, 1f), k(0.15f, 1f, H, 1f), k(0.32f, 1f, R, 1f), k(0.42f, 1f, L, -1f), k(0.58f, 1f, H, -1f), k(0.72f, 0f, H, -1f, 0f, 3f),
        k(0.85f, 0.35f, H, -1f, 1f, 3f), k(0.95f, 0f, H, -1f, 0f, 3f), k(1.08f, 0.3f, H, -1f, 1f, 3f), k(1.18f, 0f, H, -1f, 0f, 2f), k(1.4f, 0f, H, -1f),
    ))

    /** In the order of their ids. */
    val ROUTINES = listOf(NORMAL, FAST, TEASE, FAKE, WAIT, ANGRY)
    /** The share of taps each character gets (the first tap is always NORMAL). */
    private val CUMULATIVE = floatArrayOf(0.3f, 0.45f, 0.6f, 0.75f, 0.87f)
    val THRESHOLDS: FloatArray get() = CUMULATIVE.copyOf()
    const val ANGRY_ID = 5
    /** Taps in a row (each within STREAK_GAP of the last) after which it gets angry half the time, and gives up. */
    const val ANGRY_STREAK = 6
    const val EGG_STREAK = 20
    const val STREAK_GAP = 4f
    const val GAP = 0.15f
    const val EGG_LEN = 3.9f

    /** A steady, well spread "random" number for the [count]th tap, the same in the document. */
    fun random(count: Int): Float = (count * 0.618034f + 0.31f).let { it - floor(it) }

    fun choose(count: Int, streak: Int): Int {
        if (count == 0) return 0
        val r = random(count)
        if (streak >= ANGRY_STREAK && r > 0.5f) return ANGRY_ID
        return CUMULATIVE.count { r > it }
    }

    private fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    /** The pose of [routine] at time [t] into it: lid, wx, wy, angle, lever, eyes, shake. */
    fun pose(routine: Routine, t: Float): FloatArray {
        val ks = routine.keys
        fun of(k: Key) = floatArrayOf(k.lid, k.wx, k.wy, k.angle, k.lever, k.eyes, k.shake)
        if (t <= 0f) return of(ks.first())
        for (i in 1 until ks.size) if (t <= ks[i].t) {
            val a = of(ks[i - 1])
            val b = of(ks[i])
            val u = smooth((t - ks[i - 1].t) / (ks[i].t - ks[i - 1].t))
            return FloatArray(a.size) { a[it] + (b[it] - a[it]) * u }
        }
        return of(ks.last())
    }

    /** The machine's state as the app keeps it: the classic variant and the home-screen haptics. */
    class Model {
        var count = 0; private set
        var streak = 0; private set
        var lastTap = -100f; private set
        var routine = NORMAL; private set
        var startAt = -100f; private set
        var eggAt = -100f; private set

        enum class Event { NONE, ROUTINE, EGG }

        fun ready(t: Float) = t >= startAt + routine.offAt && t >= eggAt + EGG_LEN && t - lastTap >= GAP

        fun tap(t: Float): Event {
            if (!ready(t)) return Event.NONE
            // Chosen from the numbers before this tap, as the document does.
            val choice = choose(count, streak)
            val near = t - lastTap < STREAK_GAP
            if (near && streak >= EGG_STREAK - 1) {
                eggAt = t
                streak = 0
                lastTap = t
                count++
                return Event.EGG
            }
            streak = if (near) streak + 1 else 1
            lastTap = t
            routine = ROUTINES[choice]
            startAt = t
            count++
            return Event.ROUTINE
        }

        fun moving(t: Float) = t < startAt + routine.length + 0.1f || t < eggAt + EGG_LEN + 0.1f
    }
}
