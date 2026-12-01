package n7.fidgetwidgets.spinner

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Glitch rides the spinner (the board of 01.12.2026: «садится на лопасть, спиннер катает его, как карусель; крутанёшь
 * быстрее — его сдувает»). An own-will visit to a bored spinner:
 *  - he flies in from the top right and lands on the bearing of the blade nearest [SEAT_AT] (a springy squash);
 *  - he pushes off and the spinner turns by itself at [CRUISE] carrying him round (he stays upright, leans, bounces,
 *    his tail streams);
 *  - spun faster than [FLING] he is blown off along the blade's path, tumbling, dizzy, out of the widget, and goes home;
 *  - a touch near him while riding: he waves (and any touch keeps him a while longer);
 *  - left alone for [IDLE] seconds (no later than [CAP] into the visit), the motor stops, the spinner coasts out and he
 *    climbs off and flies home.
 * Only numbers here (no Android): the document's formulas ([SpinnerScene]) and the classic picture ([SpinnerGuest]) play
 * the same rules; units are those of the spinner's 260 card, angles in degrees clockwise from straight up.
 */
object SpinnerRide {
    const val C = 130f
    /** The blade's reach (SpinnerScene.REACH) and how high above the bearing's centre his body sits. */
    const val R = 84f
    const val LIFT = 8f
    /** His unit (half his width). */
    const val U = 13f

    const val ARRIVE = 1.4f
    const val PUSH = 1.8f
    const val IDLE = 60f
    /** He has left by [CAP] + [LEAVE_LEN] seconds, before the visit alarm's 80 s (Visits.SHORT) would cut him off. */
    const val CAP = 72f
    /** The motor stops this long before he climbs off: the spinner coasts nearly still first. */
    const val COAST = 3f
    const val LEAVE_LEN = 2.2f
    const val FLY_V = 282f
    const val FLY_G = 141f
    const val TUMBLE = 900f
    /** Seconds after the throw until he is out of the widget for good. */
    const val FLY_LEN = 1.6f
    const val CRUISE = 315f
    const val FLING = 800f
    const val WAVE_LEN = 1.2f
    const val SEAT_AT = 30f

    // where he comes from and where he leaves to (past the top right corner), and the arcs on the way
    const val SX = 282f
    const val SY = -16f
    const val HOP = 22f
    const val EX = 296f
    const val EY = -44f
    const val ARC = 30f

    /** Push of the motor, degrees a second each second: holds [CRUISE] against the document's friction. */
    const val MOTOR = CRUISE * SpinnerScene.FRICTION + SpinnerScene.DRY_FRICTION

    /** When he climbs off: [IDLE] after the last touch (0: none), never past [CAP]. */
    fun leaveAt(lastTouch: Float) = min(max(lastTouch, 0f) + IDLE, CAP)

    /** Of the blades at [rest] + i * step, the one nearest [SEAT_AT]: its i * step, added to the spinner's angle. */
    fun seatAdd(rest: Float, blades: Int): Float {
        val step = 360f / blades
        return (0 until blades).minBy { abs(wrap(rest + it * step - SEAT_AT)) } * step
    }

    /** An angle brought into -180..180. */
    fun wrap(a: Float): Float { val m = ((a + 180f) % 360f + 360f) % 360f; return m - 180f }

    /** Seated on the bearing and not thrown: the time a fast spin can blow him off and touches keep him. */
    fun riding(gt: Float, leaveAt: Float, flungAt: Float) = gt >= ARRIVE && gt < leaveAt && flungAt <= 0f
    fun motor(gt: Float, leaveAt: Float, flungAt: Float) = riding(gt, leaveAt, flungAt) && gt >= PUSH && gt < leaveAt - COAST
    fun flings(speed: Float, gt: Float, leaveAt: Float, flungAt: Float) = riding(gt, leaveAt, flungAt) && abs(speed) > FLING

    /**
     * The app's reading of a finger letting go of the home-screen spinner: the document says it threw him ([docFlung]:
     * its moment, 0 if not), or the release was clearly faster than [FLING] (it throws him a frame later). The margin
     * keeps the app from sending him home while the document, a hair under the line, still has him.
     */
    fun flungOnRelease(docFlung: Float, speed: Float, gt: Float, leaveAt: Float) =
        gt >= ARRIVE && gt < leaveAt && (docFlung > 0f || abs(speed) > FLING * 1.1f)

    fun smooth(x: Float): Float { val u = x.coerceIn(0f, 1f); return u * u * (3f - 2f * u) }

    /**
     * His pose. [gt]: seconds into the visit; [seat]: his blade's angle now; [speed]: the spinner's, degrees a second;
     * [flungAt] (0: not), [flingSeat], [flingDir] (+1 / -1): the throw; [waveAt] (0: never): the last wave.
     */
    class Pose(
        val x: Float, val y: Float, val tilt: Float, val sx: Float, val sy: Float, val glitch: Float, val dizzy: Float,
        val joy: Float, val alpha: Float, val tailShift: Float, val seated: Float, val trailDir: Float, val trail: Float,
    )

    fun pose(gt: Float, seat: Float, speed: Float, leaveAt: Float, flungAt: Float = 0f, flingSeat: Float = 0f, flingDir: Float = 1f, waveAt: Float = 0f): Pose {
        if (flungAt > 0f && gt >= flungAt) {
            val dt = gt - flungAt
            val r = flingSeat * DEG
            val x = C + R * sin(r) + flingDir * cos(r) * FLY_V * dt
            val y = C - R * cos(r) - LIFT + flingDir * sin(r) * FLY_V * dt + FLY_G * dt * dt
            val on = if (dt < FLY_LEN) 1f else 0f
            return Pose(x, y, flingDir * TUMBLE * dt, 1f, 1f, 0.3f, 1f, 0f, on, 0f, 0f, flingSeat + 90f * (1f - flingDir), on)
        }
        val r = seat * DEG
        val seatX = C + R * sin(r)
        val seatY = C - R * cos(r) - LIFT
        val pa = smooth(gt / ARRIVE)
        val q = gt - leaveAt
        val pl = smooth((q - 0.25f) / 1.95f)
        val x = seatX * (pa - pl) + SX * (1f - pa) + EX * pl
        val y = seatY * (pa - pl) + SY * (1f - pa) + EY * pl - HOP * sin(PI.toFloat() * pa) - ARC * sin(PI.toFloat() * pl)
        val land = gt - ARRIVE
        val on = if (land >= 0f) 1f else 0f
        val seated = if (land >= 0f && q < 0f) 1f else 0f
        val ride = smooth(gt - PUSH) * seated
        val lean = (speed / CRUISE).coerceIn(-1.5f, 1.5f)
        val wv = gt - waveAt
        val waving = if (waveAt > 0f && wv > 0f && wv < WAVE_LEN) 1f else 0f
        val left = if (q >= 0f) 1f else 0f
        val tilt = -15f * sin(PI.toFloat() * (land / 0.4f).coerceIn(0f, 1f)) + 6f * sin(gt * 3f) * ride - 5f * lean * seated +
            waving * 14f * sin(wv * 14f) * (1f - wv / WAVE_LEN) + left * (10f * sin(q * 10f) * (1f - smooth(q / 0.8f)) - 14f * pl)
        val squash = 0.16f * exp(-6f * max(land, 0f)) * cos(16f * land) * on + 0.18f * sin(PI.toFloat() * (q / 0.3f).coerceIn(0f, 1f))
        val joy = 0.4f * (1f - pa) + 0.7f * smooth(gt - 3f) * seated + 0.6f * waving
        val glitch = 0.15f * ((abs(speed) - 500f) / 200f).coerceIn(0f, 1f) * seated
        return Pose(
            x, y, tilt, 1f + 0.7f * squash, 1f - squash, glitch, 0f, joy, if (q < LEAVE_LEN) 1f else 0f,
            -lean * cos(r) * 1.6f * seated, seated * (1f - pl), 0f, 0f,
        )
    }

    // ---- the classic variant: the app turns the spinner itself, by a closed formula

    /** The ride's speed at [gt]: still, a smooth start at [PUSH], [CRUISE], then coasting out from leaveAt - [COAST]. */
    fun rideSpeed(gt: Float, leaveAt: Float): Float {
        val off = leaveAt - COAST
        return if (gt < off) CRUISE * smooth((gt - PUSH) / RAMP) else CRUISE * exp(-Spinner.K * (gt - off))
    }

    /** How far the ride has turned the spinner by [gt] (the integral of [rideSpeed]). */
    fun rideAngle(gt: Float, leaveAt: Float): Float {
        val off = leaveAt - COAST
        val t = min(gt, off)
        val u = ((t - PUSH) / RAMP).coerceIn(0f, 1f)
        var a = CRUISE * RAMP * (u * u * u - u * u * u * u / 2f) + CRUISE * max(t - PUSH - RAMP, 0f)
        if (gt > off) a += CRUISE / Spinner.K * (1f - exp(-Spinner.K * (gt - off)))
        return a
    }
    private const val RAMP = 2.2f

    /**
     * The home-screen document's coast from [speed]: (seconds until it stops, degrees it turns), with its friction
     * (SpinnerScene: a share of the speed a second plus a little dry braking) at 120 frames a second.
     */
    fun coast(speed: Float): Pair<Float, Float> {
        val dt = 1f / 120f
        var v = speed.coerceIn(-SpinnerScene.MAX_SPEED, SpinnerScene.MAX_SPEED)
        var a = 0f; var t = 0f
        while (abs(v) > 1f && t < 30f) {
            a += v * dt
            v = v * (1f - SpinnerScene.FRICTION * dt) - (v * 0.05f).coerceIn(-1f, 1f) * dt * SpinnerScene.DRY_FRICTION
            t += dt
        }
        return t to a
    }

    const val DEG = (PI / 180.0).toFloat()
}
