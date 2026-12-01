package n7.fidgetwidgets.bottle

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Glitch helping with the bottle flip (the board of 01.12.2026, «сидит внутри вместо воды»). Three throws in a row that
 * did not stand call him (help, out of turn). He flies in, shrinks, dives into the neck and sits at the bottom instead of
 * the water: white, a little squashed, the eyes seen through the glass, the water's tint over him. While he sits there
 * every throw stands: he turns the bottle from inside (the spin is made to end upright, a little leaning, and it rocks
 * back). He sloshes inside during the flip and cheers after it. After [HELPS] throws, or a minute without one, he pops
 * out through the neck, shakes off and flies home.
 *
 * Rules chosen here: a throw with him always stands (never on the cap: +1 to the streak, like any stand); while he gets
 * in or out the bottle takes no throws; a cap landing ends a run of misses like a stand.
 *
 * Everything is timed by two clocks: the visit's own ([at] seconds since he set off, for the arrival) and the exit's
 * (seconds since he started to climb out). The document ([BottleScene]) and the classic picture play the same keys.
 * Units: the 260 card of [BottleScene]; his form is the useless machine's Glitch (unit [UNIT]) scaled by `S`.
 */
object BottleGuest {
    /** He passes the neck at this moment of the visit and sits at the bottom from [ARRIVE]. */
    const val IN_AT = 2.45f
    const val ARRIVE = 2.9f
    /** After the throw that ends his help he cheers this long (from its landing) before climbing out. */
    const val CHEER = 1.5f
    /** Climbing out, shaking off and flying home. */
    const val EXIT = 3.0f
    /** Into the exit, he is out of the glass. */
    const val OUT_GLASS = 0.36f
    /** A minute without a throw: he climbs out himself. */
    const val IDLE = 60f
    /** Throws he stands before he goes. */
    const val HELPS = 2
    /** A throw he turns lands this far past upright and rocks back. */
    const val LEAN = 14f
    /** Added to the spin the document tells the app (`up;spin;age`): Glitch stood this throw. */
    const val FORCED = 10000f

    /** Where he sits: the body's centre, low in the bottle (its base is at [BottlePhysics.TABLE]). */
    const val REST_X = 130f
    const val REST_Y = 192.5f

    /** What the document is told of a visit when it is made: see [BottleScene.document]. */
    class Spec(
        /** Seconds into the visit now. */
        val at: Float,
        /** Throws still to stand before he goes. */
        val need: Int,
        /** The visit second his minute without a throw counts from. */
        val idleFrom: Float,
        /** The visit second his exit starts, when already known (the app planned it), or null. */
        val outAt: Float?,
    )

    /** The spin that turns a throw of up speed [up] into a stand: whole turns (at least one), [LEAN] past upright. */
    fun forcedSpin(up: Float): Float {
        val k = turnFactor(up)
        val turns = max(1f, floor(up * BottlePhysics.SPIN_PER_UP * k / 360f + 0.5f))
        return (turns * 360f + LEAN) / k
    }

    /** Angle on landing per unit of spin: (1 - e^(-DAMP T)) / DAMP. */
    fun turnFactor(up: Float): Float = (1f - exp(-BottlePhysics.DAMP * 2f * up / BottlePhysics.G)) / BottlePhysics.DAMP

    /** The rules alone, without the phone (BottleGuestTest). */
    object Rules {
        /** Misses in a row that call him. */
        const val MISSES = 3

        /** One throw's [outcome] after [misses] misses in a row: (what to keep, call him now). */
        fun miss(misses: Int, outcome: BottlePhysics.Outcome): Pair<Int, Boolean> {
            if (outcome != BottlePhysics.Outcome.FALL) return 0 to false
            val now = misses + 1
            return if (now >= MISSES) 0 to true else now to false
        }

        /** The throws he still stands, with [helped] done. */
        fun need(helped: Int) = (HELPS - helped).coerceAtLeast(0)
    }

    /**
     * One visit as the app sees it (wall-clock ms): when it began ([since], Visits.sinceMs), throws stood so far, the
     * launch of the last throw (0: none), when he starts to climb out (0: not planned yet). The classic variant plays
     * from it; the document is told it ([spec]) and plays the same by itself.
     */
    data class Visit(val since: Long, val helped: Int = 0, val last: Long = 0L, val out: Long = 0L) {
        /** Seconds into the visit. */
        fun t(now: Long) = (now - since) / 1000f
        /** Seconds into the exit, -1 before it. */
        fun xt(now: Long) = if (out == 0L || now < out) -1f else (now - out) / 1000f
        /** He sits inside (helping, or cheering the last one). */
        fun sitting(now: Long) = t(now) >= ARRIVE && (out == 0L || now < out)
        /** The next throw is his: it stands. */
        fun helping(now: Long) = t(now) >= ARRIVE && out == 0L && helped < HELPS
        /** The bottle takes a throw: he helps, or he has gone (never while he gets in or out). */
        fun open(now: Long) = helping(now) || (out != 0L && now >= out + (EXIT * 1000).toLong())
        /** Something to draw frame by frame: the arrival, or the cheer and the exit. */
        fun moving(now: Long) = t(now) < ARRIVE + 0.1f || (out != 0L && now < out + (EXIT * 1000).toLong() + 100L)
        /** The visit second his minute without a throw counts from. */
        fun idleFrom() = max(ARRIVE, if (last == 0L) 0f else t(last))
        /** When he leaves for want of throws, unless one comes first. */
        fun idleEnd() = since + ((idleFrom() + IDLE) * 1000).toLong()
        /** Where the visit is at [now] for a new document. */
        fun spec(now: Long) = Spec(t(now).coerceAtLeast(0f), Rules.need(helped), idleFrom(), if (out == 0L) null else t(out))

        /**
         * A throw launched at [launch] that flies [flight] seconds, [forced] when he stood it ([egg]: it set off the
         * egg, which plays before he climbs out). The last of his throws plans his exit.
         */
        fun thrown(launch: Long, flight: Float, forced: Boolean, egg: Boolean): Visit {
            if (!forced) return copy(last = launch)
            val n = helped + 1
            val land = launch + (flight * 1000).toLong()
            val plan = if (n >= HELPS) land + ((if (egg) max(CHEER, BottleScene.EGG_LEN) else CHEER) * 1000).toLong() else out
            return copy(helped = n, last = launch, out = plan)
        }

        /** The classic picture's moment: [flight] 0..1 while the bottle flies (-1 not), [landed] seconds since it landed (-1 not). */
        fun frame(now: Long, flight: Float = -1f, landed: Float = -1f) =
            Frame(t(now), xt(now), sitting(now), flight, landed, (now % 3_600_000L) / 1000f)
    }

    /** A channel: values at moments, eased between them. */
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

    const val X = 0; const val Y = 1; const val S = 2; const val SX = 3; const val SY = 4
    const val TILT = 5; const val GLITCH = 6; const val JOY = 7; const val SHIVER = 8
    /** Each channel at rest, sitting in the bottle: where the arrival ends and the exit starts. */
    val REST = floatArrayOf(REST_X, REST_Y, 0.56f, 1.25f, 0.9f, 0f, 0f, 0f, 0f)

    /** The arrival, by the visit's clock: in from the left, a hover, a crouch, a dive through the neck, a squash at the bottom. */
    val ARRIVAL = listOf(
        Track(0f to -22f, 1.3f to REST_X),
        Track(0f to 65f, 1.3f to 97f, 1.8f to 97f, 2.5f to 147f, 2.9f to REST_Y),
        Track(0f to 1.12f, 1.9f to 1.12f, 2.4f to 0.48f, 2.9f to 0.56f),
        Track(0f to 1f, 1.75f to 1f, 1.85f to 1.15f, 2.05f to 0.85f, 2.5f to 0.95f, 2.9f to 1.25f),
        Track(0f to 1f, 1.75f to 1f, 1.85f to 0.85f, 2.05f to 1.2f, 2.5f to 1.1f, 2.75f to 0.8f, 2.9f to 0.9f),
        Track(0f to 10f, 1.3f to 0f),
        Track(0f to 0.9f, 0.7f to 0f, 2.3f to 0f, 2.42f to 0.6f, 2.7f to 0f),
        Track(0f to 0.5f, 1.2f to 0.5f, 1.4f to 0.25f, 1.75f to 0.25f, 1.8f to 0f),
        Track(0f to 0f),
    )

    /** The exit, by its own clock: up through the neck (stretched), out, a shiver that shakes the water off, a hop, away right. */
    val LEAVING = listOf(
        Track(0f to REST_X, 0.4f to REST_X, 0.8f to 135f, 2.0f to 135f, 3.0f to 282f),
        Track(0f to REST_Y, 0.4f to 142f, 0.8f to 103f, 2.0f to 103f, 3.0f to -22f),
        Track(0f to 0.56f, 0.3f to 0.48f, 0.8f to 1.12f),
        Track(0f to 1.25f, 0.25f to 0.9f, 0.6f to 1.05f, 0.75f to 1f),
        Track(0f to 0.9f, 0.25f to 1.25f, 0.55f to 0.88f, 0.75f to 1f),
        Track(2.0f to 0f, 2.3f to -14f),
        Track(0f to 0f, 0.25f to 0.5f, 0.5f to 0f, 2.3f to 0f, 3.0f to 0.5f),
        Track(1.65f to 0f, 1.75f to 0.6f, 2.1f to 0.6f, 2.3f to 0f),
        Track(0.8f to 0f, 0.9f to 1f, 1.5f to 1f, 1.6f to 0f),
    )

    /** How far the water has gone into him (0 full, 1 he is all of it): by the visit's clock, and back by the exit's. */
    val DRAIN = Track(2.6f to 0f, 3.1f to 1f)
    val REFILL = Track(0.1f to 0f, 0.5f to 1f)
    /** The water drops he shakes off: how far they are, by the exit's clock. */
    const val DROPS_AT = 0.85f
    const val DROPS_LEN = 0.7f
    val DROP_DX = floatArrayOf(-15f, -9f, 10f, 16f)
    val DROP_DY = floatArrayOf(-6f, -13f, -12f, -4f)

    /** One moment of the visit for the classic picture. */
    class Frame(
        /** Seconds into the visit. */
        val gt: Float,
        /** Seconds into the exit, or -1 before it. */
        val xt: Float,
        /** He sits inside and helps (the document's FORCE). */
        val sit: Boolean,
        /** The bottle is in the air: 0..1 of the flight, or -1. */
        val flight: Float,
        /** Seconds since the bottle landed, or -1. */
        val landed: Float,
        /** Seconds, for his idle motion. */
        val clock: Float,
    )

    /** His channels at [f]: the keys, plus what sitting inside adds (bob, slosh in flight, a squash on landing, a cheer). */
    fun pose(f: Frame): FloatArray {
        val p = FloatArray(REST.size) { ARRIVAL[it].at(f.gt) + LEAVING[it].at(f.xt) - REST[it] }
        if (f.sit) {
            val fly = if (f.flight >= 0f) 1f else 0f
            val fp = f.flight.coerceIn(0f, 1f)
            val slosh = fly * sin(fp * 2f * PI.toFloat())
            p[X] += slosh * 4f
            p[Y] += sin(f.clock * 2.2f) * 0.8f - fly * sin(fp * PI.toFloat()) * 3f
            p[TILT] += slosh * -24f
            if (f.landed >= 0f) {
                val spring = exp(-7f * f.landed) * cos(22f * f.landed)
                p[SX] *= 1f + 0.22f * spring
                p[SY] *= 1f - 0.3f * spring
                if (f.landed in 0.15f..1.3f) p[JOY] += 1f
            }
        }
        return p
    }

    fun inside(f: Frame) = f.gt > IN_AT && f.xt < OUT_GLASS
    fun drain(f: Frame) = DRAIN.at(f.gt) * (1f - REFILL.at(f.xt))

    // ---- his form: the useless machine's Glitch (UselessGuest), origin at the body's centre
    const val UNIT = 12.5f
    const val TOP = -0.86f * UNIT
    const val BOTTOM = 0.86f * UNIT
    val TAIL_W = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f).map { it * 2f * UNIT }
    val TAIL_X = floatArrayOf(0f, 0.14f, -0.06f, 0.22f).map { it * UNIT }
    const val WHITE = 0xFFF4F4F6.toInt()
    const val SHADE = 0xFFD3D3DA.toInt()
    const val GROOVE = 0xFFE6E6EB.toInt()
    const val EYE = 0xFF0B1B2C.toInt()
    /** The water over him inside the glass, its surface line, and the drops he shakes off. */
    const val TINT = 0x526E7FA0
    const val TINT_SURFACE = 0x99C9D6F2.toInt()
    const val DROP = 0xFFAFC2E6.toInt()
    val GROOVES = floatArrayOf(-2.5f, 1f, 4.5f, 8f)
    val BANDS = floatArrayOf(TOP - 1f, TOP / 2f, 0f, BOTTOM / 2f, BOTTOM + 2f)

    /** A dome with straight sides, a little narrower at the bottom. */
    fun bodyPath(dx: Float = 0f, dy: Float = 0f) = Path().apply {
        moveTo(-UNIT + dx, TOP + UNIT + dy)
        arcTo(RectF(-UNIT + dx, TOP + dy, UNIT + dx, TOP + 2 * UNIT + dy), 180f, 180f, false)
        lineTo(UNIT * 0.94f + dx, BOTTOM - 2f + dy)
        quadTo(UNIT * 0.94f + dx, BOTTOM + dy, UNIT * 0.94f - 2f + dx, BOTTOM + dy)
        lineTo(-UNIT * 0.94f + 2f + dx, BOTTOM + dy)
        quadTo(-UNIT * 0.94f + dx, BOTTOM + dy, -UNIT * 0.94f + dx, BOTTOM - 2f + dy)
        close()
    }

    // (lazy: the rules above are tested on the JVM, where android.graphics cannot be made)
    private val paint by lazy { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val body by lazy { bodyPath() }
    private val lit by lazy { bodyPath(-1f, -1.2f) }

    /** Inside the bottle (canvas at the bottle's base centre, turned with it, clipped to the glass): him, then the water over him. */
    fun drawInside(c: Canvas, f: Frame, waterTilt: Float) {
        if (!inside(f)) return
        val p = pose(f)
        ghost(c, p, p[X] - REST_X, p[Y] - BottlePhysics.TABLE, f.clock)
        c.save()
        c.rotate(waterTilt, 0f, -23f)
        paint.style = Paint.Style.FILL
        paint.color = TINT; c.drawRect(-60f, -15f, 60f, 60f, paint)
        paint.color = TINT_SURFACE; c.drawRect(-60f, -15.6f, 60f, -14.6f, paint)
        c.restore()
    }

    /** Outside the bottle (canvas in card units): him flying in or out, and the drops he shakes off. */
    fun drawOutside(c: Canvas, f: Frame) {
        if (inside(f)) return
        val p = pose(f)
        val dp = ((f.xt - DROPS_AT) / DROPS_LEN).coerceIn(0f, 1f)
        if (dp > 0f && dp < 1f) {
            paint.style = Paint.Style.FILL; paint.color = DROP
            for (i in DROP_DX.indices) {
                c.drawCircle(p[X] + DROP_DX[i] * (0.4f + dp), p[Y] + DROP_DY[i] * dp + 26f * dp * dp, 1.8f * (1f - dp), paint)
            }
        }
        ghost(c, p, p[X], p[Y], f.clock)
    }

    /** Glitch with channels [p] at ([x], [y]). */
    private fun ghost(c: Canvas, p: FloatArray, x: Float, y: Float, clock: Float) {
        val glitch = p[GLITCH]
        c.save()
        c.translate(x, y)
        c.rotate(p[TILT] + sin(clock * 31f) * 7f * p[SHIVER])
        c.scale(p[S] * p[SX], p[S] * p[SY])
        c.translate(0f, -abs(sin(clock * 9f)) * 3f * p[JOY])
        paint.style = Paint.Style.FILL
        // the tail: four bars, swaying
        for (k in 3 downTo 0) {
            val bx = sin(clock * 3.2f - k * 0.9f) * (UNIT * 0.1f * (k + 1)) + TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (UNIT * 0.7f) * glitch
            val ty = BOTTOM + 0.12f * UNIT + k * 0.3f * UNIT
            val w = TAIL_W[k]
            paint.color = SHADE; c.drawRoundRect(bx - w / 2f + 0.5f, ty + 0.6f, bx + w / 2f + 0.5f, ty + 2.6f, 1f, 1f, paint)
            paint.color = WHITE; c.drawRoundRect(bx - w / 2f, ty, bx + w / 2f, ty + 2f, 1f, 1f, paint)
        }
        // the body in four bands that slip sideways when he glitches
        for (i in 0 until 4) {
            val j = sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch
            c.save()
            c.clipRect(-30f, BANDS[i], 30f, BANDS[i + 1])
            c.translate(j, 0f)
            c.clipPath(body)
            paint.color = SHADE; c.drawRect(-20f, -20f, 20f, 20f, paint)
            paint.color = WHITE; c.drawPath(lit, paint)
            paint.color = GROOVE
            for (g in GROOVES) c.drawRect(-20f, g, 20f, g + 0.6f, paint)
            paint.color = 0xCCFFFFFF.toInt(); c.drawOval(-7.5f, -7.5f, -2.5f, -4.5f, paint)
            c.restore()
        }
        // eyes: dark capsules with a glint, a blink now and then; a small mouth
        val j2 = sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch
        val blink = if ((clock + 1f) % 3.9f < 0.14f) 0.15f else 1f
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f * blink
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f + j2
            paint.color = EYE; c.drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f, paint)
            if (blink > 0.5f) { paint.color = WHITE; c.drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f, paint) }
        }
        paint.color = EYE; c.drawRoundRect(j2 - UNIT * 0.09f, TOP + UNIT * 1.4f, j2 + UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f, paint)
        c.restore()
    }
}
