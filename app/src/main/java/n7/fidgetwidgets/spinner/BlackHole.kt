package n7.fidgetwidgets.spinner

import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.pow
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The spinner's easter egg, drawn live in glossy 2.5D: spun flat out, the spinner becomes a black
 * hole. Dust from the corners spirals in, glowing arms wind round a black disc with a bright rim,
 * the spinner itself shrinks and twists into it; then it collapses to a point, a flash and a
 * shock ring go out, and the spinner springs back out of the middle with a spray of glints.
 * Everything is a function of the egg's time.
 */
object BlackHole {
    const val LEN = 3.4f
    /** The pull lasts this long; the hole then collapses in [SNAP] seconds and the spinner pops back. */
    private const val PULL = 1.8f
    private const val SNAP = 0.2f
    const val POP = PULL + SNAP
    private const val C = 130f

    private const val BG = 0xFF141416.toInt()
    private const val HALO = 0x557A4DFF
    private const val DISC_HOT = 0xFFFF7A1E.toInt()
    private const val DISC_CORE = 0xFFFFD27A.toInt()
    private const val VIOLET = 0xFF9C7DFF.toInt()
    private const val RING = 0xFFC3B2FF.toInt()
    private const val GLINT = 0xE6FFFFFF.toInt()
    private const val DUST = 0xFF9A9AA4.toInt()
    private const val FLASH = 0xF2FFF4DC.toInt()

    private class Mote(val delay: Float, val time: Float, val r0: Float, val a0: Float, val size: Float)

    private val motes: List<Mote> = Random(11).let { rnd ->
        List(26) {
            Mote(
                delay = rnd.nextFloat() * 0.7f,
                time = 0.55f + rnd.nextFloat() * 0.4f,
                r0 = 115f + rnd.nextFloat() * 70f,
                a0 = rnd.nextFloat() * 360f,
                size = 1.6f + rnd.nextFloat() * 2.6f,
            )
        }
    }
    private val glints: List<FloatArray> = Random(5).let { rnd ->
        List(16) { floatArrayOf(rnd.nextFloat() * 360f, 70f + rnd.nextFloat() * 70f, 2f + rnd.nextFloat() * 2.4f) }
    }

    /** How big the spinner is drawn: shrinks into the hole, then springs back out with an overshoot. */
    fun spinnerScale(c: RemoteComposeContextAndroid, et: RFloat, on: RFloat): RFloat = with(c) {
        fun stored(x: RFloat) = rf(x.toFloat())
        val p = stored(clamp(0f, 1f, et / PULL))
        val gate = stored(clamp(0f, 1f, (et - POP) * 1000f))
        val q = stored(clamp(0f, 1f, (et - POP) / 0.9f))
        val pop = stored(pow(2.7182817f, q * -6f) * cos(q * 14f) * -1f + 1f)
        val inEgg = stored(on * ((gate * -1f + 1f) * (p * p * -1f + 1f) + gate * pop))
        stored(on * -1f + 1f + inEgg)
    }

    /** Extra turn of the spinner as it is pulled in, in degrees. */
    fun spinnerTwist(c: RemoteComposeContextAndroid, et: RFloat, on: RFloat): RFloat = with(c) {
        val p = rf(clamp(0f, 1f, et / PULL).toFloat())
        rf((on * clamp(0f, 1f, (et * -1f + POP) * 1000f) * p * p * 900f).toFloat())
    }

    /** Under the spinner: the shock ring going out after the collapse. */
    fun drawUnder(c: RemoteComposeContextAndroid, et: RFloat, on: RFloat) = with(c) {
        fun stored(x: RFloat) = rf(x.toFloat())
        val f = stored(clamp(0f, 1f, (et - POP) / 0.55f))
        val live = stored(on * clamp(0f, 1f, (et - POP) * 1000f) * clamp(0f, 1f, (f * -1f + 1f) * 1000f))
        val outer = stored(live * f * 150f)
        val inner = stored(live * (f * 150f - (f * -1f + 1f) * 30f))
        save()
        translate(C, C)
        save()
        scale(outer.toFloat(), outer.toFloat())
        painter.setColor(RING).commit()
        drawCircle(0f, 0f, 1f)
        restore()
        save()
        scale(max0(inner).toFloat(), max0(inner).toFloat())
        painter.setColor(BG).commit()
        drawCircle(0f, 0f, 1f)
        restore()
        restore()
    }

    private fun RemoteComposeContextAndroid.max0(x: RFloat): RFloat = rf(androidx.compose.remote.creation.max(x, 0f).toFloat())

    /** Over the spinner: the hole with its arms and dust, then the flash and the glints. */
    fun drawOver(c: RemoteComposeContextAndroid, et: RFloat, on: RFloat) = with(c) {
        fun stored(x: RFloat) = rf(x.toFloat())
        val p = stored(clamp(0f, 1f, et / PULL))
        // The hole opens over the pull and collapses to a point in SNAP.
        val open = stored(clamp(0f, 1f, et / 0.5f))
        val collapse = stored(clamp(0f, 1f, (et * -1f + POP) / SNAP))
        val hole = stored(on * open * (open * -1f + 2f) * collapse)

        save()
        translate(C, C)
        val halo = stored(hole * 38f * 1.9f)
        scale(halo.toFloat(), halo.toFloat())
        painter.setColor(HALO).commit()
        drawCircle(0f, 0f, 1f)
        restore()

        // ---- spiral arms: glossy dots winding in, turning faster as it deepens
        save()
        translate(C, C)
        rotate((et * 260f + p * p * 500f).toFloat(), 0f, 0f)
        val arms = stored(hole * (p * -0.2f + 1f))
        scale(arms.toFloat(), arms.toFloat())
        for (arm in 0 until 3) {
            for (k in 0 until 15) {
                val r = 50f + k * 6.4f
                val a = arm * 2.0944f + k * 0.36f
                val x = cos(a) * r
                val y = sin(a) * r
                val dot = 6.6f - k * 0.33f
                painter.setColor(when { k < 4 -> DISC_CORE; k < 8 -> DISC_HOT; else -> VIOLET }).commit()
                drawCircle(x, y, dot)
                painter.setColor(GLINT).commit()
                drawCircle(x - dot * 0.35f, y - dot * 0.38f, dot * 0.32f)
            }
        }
        restore()

        // ---- dust from the corners, spiralling in and shrinking
        for (m in motes) {
            val t = stored(clamp(0f, 1f, (et - m.delay) / m.time))
            val live = stored(on * clamp(0f, 1f, (et - m.delay) * 1000f) * clamp(0f, 1f, (t * -1f + 1f) * 1000f))
            val left = stored(t * -1f + 1f)
            save()
            translate(C, C)
            rotate((t * t * 420f + m.a0).toFloat(), 0f, 0f)
            translate((left * left * m.r0).toFloat(), 0f)
            val s = stored(live * (left * 0.7f + 0.3f) * m.size)
            scale(s.toFloat(), s.toFloat())
            painter.setColor(DUST).commit()
            drawCircle(0f, 0f, 1f)
            painter.setColor(GLINT).commit()
            drawCircle(-0.35f, -0.38f, 0.36f)
            restore()
        }

        // ---- the hole: a violet halo, a hot disc, a black middle with a bright rim at the top left
        save()
        translate(C, C)
        val r = stored(hole * 38f)
        scale(r.toFloat(), r.toFloat())
        painter.setColor(DISC_HOT).commit()
        drawCircle(0f, 0f, 1.38f)
        painter.setColor(DISC_CORE).commit()
        drawCircle(0f, 0f, 1.16f)
        painter.setColor(GLINT).commit()
        drawCircle(0f, 0f, 1.06f)
        painter.setColor(0xFF000000.toInt()).commit()
        drawCircle(0.07f, 0.07f, 1f)
        restore()

        // ---- the flash at the collapse, shrinking fast
        val f = stored(clamp(0f, 1f, (et - POP) / 0.35f))
        val flash = stored(on * clamp(0f, 1f, (et - POP) * 1000f) * (f * -1f + 1f) * (f * -1f + 1f) * 64f)
        save()
        translate(C, C)
        scale(flash.toFloat(), flash.toFloat())
        painter.setColor(FLASH).commit()
        drawCircle(0f, 0f, 1f)
        restore()

        // ---- glints thrown out of the middle as the spinner springs back
        val g = stored(clamp(0f, 1f, (et - POP) / 0.75f))
        val glow = stored(on * clamp(0f, 1f, (et - POP) * 1000f) * (g * -1f + 1f))
        for (s in glints) {
            save()
            translate(C, C)
            rotate(s[0], 0f, 0f)
            translate((g * (g * -1f + 2f) * s[1] + 16f).toFloat(), 0f)
            val k = stored(glow * s[2])
            scale(k.toFloat(), k.toFloat())
            painter.setColor(DISC_CORE).commit()
            drawCircle(0f, 0f, 1f)
            painter.setColor(GLINT).commit()
            drawCircle(-0.3f, -0.3f, 0.45f)
            restore()
        }
    }
}
