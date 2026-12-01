package n7.fidgetwidgets.bubbles

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Glitch visiting the bubble wrap (the board of 01.12.2026, «Лопай пузырьки»): nobody has touched the sheet for 3
 * minutes, so he comes on his own. He flies in, picks a big bubble, squeezes into it (it wobbles), sits inside seen
 * through the film and now and then presses his face to it (it bulges). Pop that bubble and he tumbles out with the
 * burst, shakes the drops off and flies home; other bubbles do not free him. Not found within [SELF] seconds, he
 * strains and pops it from inside himself.
 *
 * The timeline and the numbers only, without Android (tested in BubbleGuestTest); the classic picture
 * ([BubbleGuest]) and the document ([BubbleGuestScene]) both play these keys. Units are the sheet's (the bubble
 * wrap's [Bubbles.W] × [Bubbles.H]), times in seconds: [gt] since the visit began, `d` since he was freed.
 */
object BubbleGuestMotion {
    /** He is through the film: from now on a pop of his bubble frees him. */
    const val IN = 2.25f
    /** Nobody found him: he pops it himself. */
    const val SELF = 60f
    /** He starts straining against the film this long before [SELF]. */
    const val STRAIN = 1.3f
    /** From the pop to past the widget's edge. */
    const val LEAVE = 3.6f
    /** A press of his face to the film comes this often, the first at [PRESS_AT], each lasting about 2 × [PRESS_HALF]. */
    const val PRESS_EVERY = 5.3f
    const val PRESS_AT = 4.3f
    const val PRESS_HALF = 0.42f
    /** Not yet freed: the time since he was freed is this, far before the leaving keys. */
    const val NOT_YET = -100f

    /** His size (the dome's radius) flying and sitting; the board's 30 and 20 px of a 1004 px picture. */
    const val U_FLY = 16.25f
    const val U_IN = 10.85f
    /** The burst ring and its drops. */
    const val RING_LEN = 0.45f
    const val DROPS = 10
    /** Shaking the drops off, after the tumble. */
    const val SHAKE_FROM = 1.3f
    const val SHAKE_TO = 2.2f
    const val SHAKE_DROPS = 6

    /** A channel: values at moments, eased between them (slow at both ends). */
    class Track(vararg val pts: Pair<Float, Float>) {
        fun at(t: Float): Float {
            if (t <= pts[0].first) return pts[0].second
            for (i in 1 until pts.size) if (t <= pts[i].first) {
                val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
                val u = ((t - a) / (b - a)).coerceIn(0f, 1f)
                return va + (vb - va) * u * u * (3f - 2f * u)
            }
            return pts.last().second
        }
    }

    /**
     * Which bubble he hides in: a big one (he must fit), not popped as far as the app knows ([ages], seconds since each
     * pop), chosen by the visit's start [since] so that every copy of the visit agrees.
     */
    fun pick(ages: FloatArray, since: Long): Int {
        val big = Bubbles.all.indices.filter { Bubbles.all[it].r >= 27f }.ifEmpty { Bubbles.all.indices.toList() }
        val whole = big.filter { ages.getOrElse(it) { Bubbles.UNTOUCHED } >= Bubbles.REGROW + Bubbles.GROW }.ifEmpty { big }
        return whole[((since / 1000L) % whole.size).toInt()]
    }

    /** Where he comes from and goes to, for the bubble at ([bx], [by]): its side of the sheet decides (+1 right, -1 left). */
    fun side(bx: Float) = if (bx >= Bubbles.W / 2f) 1f else -1f

    /** The keys of one visit, as offsets from the chosen bubble's centre. */
    class Moves(val bx: Float, val by: Float, val r: Float) {
        val dir = side(bx)
        // flies in from the far side (the board: from the left to a bubble on the right), hovers above it, sinks in
        private val fromX = (if (dir > 0f) -44f else Bubbles.W + 44f) - bx
        val inX = Track(0f to fromX, 1.4f to 0f)
        val inY = Track(0f to 5.6f - by, 1.4f to -66f, 1.6f to -66f, 2.4f to 0f)
        val inU = Track(0f to U_FLY, 1.7f to U_FLY, 2.4f to U_IN * r / 27f)
        val joy = Track(0f to 0.5f, 1.25f to 0.5f, 1.5f to 0f)
        // tumbles out up and away from the middle, hovers shaking the drops off, flies out over the near edge
        private val hopX = dir * minOf(39f, if (dir > 0f) Bubbles.W - 22f - bx else bx - 22f)
        private val outX = (if (dir > 0f) Bubbles.W + 80f else -80f) - bx
        val leaveX = Track(0f to 0f, 1.1f to hopX, 2.5f to hopX, LEAVE to outX)
        val leaveY = Track(0f to 0f, 1.1f to -50f, 2.5f to -50f, LEAVE to -60f - by)
        val leaveU = Track(0f to 0f, 1.1f to U_FLY - U_IN * r / 27f)
        val tilt = Track(0f to 0f, 1.1f to -360f * dir, 2.5f to -360f * dir, 2.9f to -374f * dir)
        val glitch = Track(0f to 0.6f, 0.45f to 0.6f, 0.6f to 0f)
        val shiver = Track(SHAKE_FROM to 0f, SHAKE_FROM + 0.05f to 1f, SHAKE_TO - 0.05f to 1f, SHAKE_TO to 0f)
    }

    fun moves(index: Int) = Bubbles.all[index].let { Moves(it.x, it.y, it.r) }

    private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    private fun step(x: Float) = (x * 1000f).coerceIn(0f, 1f)

    /** Everything that is drawn at one moment. */
    class Pose(
        val x: Float, val y: Float, val u: Float, val sx: Float, val sy: Float, val tilt: Float, val glitch: Float,
        val shiver: Float, val joy: Float,
        /** 1 while he is inside the bubble (drawn behind its film), 0 outside. */
        val inside: Float,
        /** 1 while he is to be drawn outside the bubble. */
        val outside: Float,
        /** The bubble's stretch across and up (1 = at rest). */
        val bsx: Float, val bsy: Float,
        /** Seconds since he was freed, or [NOT_YET]. */
        val d: Float,
    )

    /** Seconds since he was freed at [ft] (0 = not yet). */
    fun since(gt: Float, ft: Float) = if (ft > 0f) gt - ft else NOT_YET

    /** How hard he presses his face to the film at [gt] (0..1). */
    fun press(gt: Float): Float {
        val q = ((gt - PRESS_AT + PRESS_EVERY / 2f + 2f * PRESS_EVERY) % PRESS_EVERY + PRESS_EVERY) % PRESS_EVERY
        return (1f - abs(q - PRESS_EVERY / 2f) / PRESS_HALF).coerceIn(0f, 1f)
    }

    fun pose(m: Moves, gt: Float, ft: Float): Pose {
        val freed = step(ft)
        val d = since(gt, ft)
        val out = (d / 0.35f).coerceIn(0f, 1f)
        val sit = smooth((gt - IN) / 0.55f) * (1f - out)
        val strain = smooth((gt - (SELF - STRAIN)) / STRAIN) * (1f - freed)
        val press = press(gt) * sit * (1f - strain)
        // the entry: a damped jelly wobble of the bubble, and he squashes as he squeezes through the film
        val e = gt - 2.1f
        val wob = sin(e * 18f) * exp(-maxOf(e, 0f) * 3.5f) * 0.13f * step(e) * (1f - freed)
        val squeeze = (1f - abs(gt - 2.2f) / 0.35f).coerceIn(0f, 1f) * (1f - freed) * 0.2f
        // landing after the tumble: a spring in his body
        val l = d - 1.1f
        val land = sin(l * 13f) * exp(-maxOf(l, 0f) * 4f) * 0.14f * step(l)
        val tremble = sin(gt * 40f) * 0.025f * strain
        val inside = step(gt - IN) * (1f - freed)
        return Pose(
            x = m.bx + m.inX.at(gt) + m.leaveX.at(d) + sin(gt * 1.3f) * 4.3f * sit,
            y = m.by + m.inY.at(gt) + m.leaveY.at(d) + sin(gt * 2f) * 2.7f * sit,
            u = m.inU.at(gt) + m.leaveU.at(d) + press * 3.3f + strain * 1.6f,
            sx = 1f + squeeze + land, sy = 1f - squeeze - land,
            tilt = m.tilt.at(d) + sin(gt * 1.1f) * 6f * sit,
            glitch = m.glitch.at(d) * freed,
            shiver = maxOf(m.shiver.at(d), strain),
            joy = m.joy.at(gt),
            inside = inside,
            outside = (1f - inside) * step(LEAVE - d),
            bsx = 1f + wob + press * 0.08f + strain * 0.12f + tremble,
            bsy = 1f - wob * 0.8f + press * 0.08f + strain * 0.12f - tremble,
            d = d,
        )
    }

    /** The visit is over for good at [gt] (freed at [ft], 0 = not yet): he is past the edge. */
    fun over(gt: Float, ft: Float) = gt > (if (ft > 0f) ft else SELF) + LEAVE

    /** Seconds until he is past the edge. */
    fun left(gt: Float, ft: Float) = (if (ft > 0f) ft else SELF) + LEAVE - gt

    /** A pop of [index] at [gt] frees him when it is his bubble, he is inside, and he is not free yet. */
    fun frees(index: Int, guest: Int, gt: Float, ft: Float) = index == guest && gt >= IN && ft <= 0f

    /** One drop of the burst: angle. */
    fun dropAngle(i: Int) = i * 0.63f + 0.3f
    /** One drop shaken off: its phase 0..1 at [d], its side. */
    fun shakePhase(d: Float, i: Int) = (((d - SHAKE_FROM) * 3f + i / SHAKE_DROPS.toFloat()) % 1f + 1f) % 1f
    fun shakeSide(i: Int) = if (i % 2 == 1) 1f else -1f

}
