package n7.fidgetwidgets.bottle

import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.clamp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The bottle flip's easter egg, drawn live in the document (no pre-rendered frames, so it is
 * sharp at any size), in the same glossy-liquid look as the "Seasick" splats: the cap pops and
 * flies at the viewer, a geyser of water bursts from the neck, gobs grow as they come closer and
 * splat on the glass — lumps, specks, a shadow, a sheen and a glint — then run down and dry.
 * Everything is a function of the time since the egg began.
 */
object Geyser {
    const val POP = 0.4f
    private const val GOBS = 18
    private const val C = 130f

    private const val WATER = 0xFF4F86C6.toInt()
    private const val WATER_LIGHT = 0x66BFE0FF
    private const val GLINT = 0xE6FFFFFF.toInt()
    private const val SHADOW = 0x59000000
    private const val CAP = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val CAP_SHINE = 0x88FFC0B8.toInt()

    private class Gob(val launch: Float, val flight: Float, val tx: Float, val ty: Float, val r: Float, val lumps: List<FloatArray>, val drips: List<FloatArray>)

    private val gobs: List<Gob> = Random(42).let { rnd ->
        List(GOBS) { i ->
            val r = 4.6f + rnd.nextFloat() * 3f
            val size = r * 2.6f
            val lumps = ArrayList<FloatArray>()
            lumps += floatArrayOf(0f, 0f, size)
            repeat(4 + rnd.nextInt(3)) {
                val a = rnd.nextFloat() * 6.2832f
                val d = size * (0.45f + rnd.nextFloat() * 0.45f)
                lumps += floatArrayOf(cos(a) * d, sin(a) * d, size * (0.38f + rnd.nextFloat() * 0.3f))
            }
            repeat(4 + rnd.nextInt(4)) {
                val a = rnd.nextFloat() * 6.2832f
                val d = size * (1.3f + rnd.nextFloat() * 1.0f)
                lumps += floatArrayOf(cos(a) * d, sin(a) * d, 1.4f + rnd.nextFloat() * 1.8f)
            }
            val drips = List(if (rnd.nextFloat() < 0.75f) 1 + rnd.nextInt(2) else 0) {
                floatArrayOf((rnd.nextFloat() - 0.5f) * size, 2.2f + rnd.nextFloat() * 1.8f, 20f + rnd.nextFloat() * 40f)
            }
            Gob(
                launch = POP + 0.05f + i * 0.055f + rnd.nextFloat() * 0.03f,
                flight = 0.26f + rnd.nextFloat() * 0.16f,
                tx = C + (rnd.nextFloat() - 0.5f) * 200f,
                ty = 34f + rnd.nextFloat() * 160f,
                r = r, lumps = lumps, drips = drips,
            )
        }
    }

    /** When each gob hits the glass, in the egg's own time: the app's haptics thud there. */
    val impacts: List<Float> get() = gobs.map { it.launch + it.flight }

    fun draw(c: RemoteComposeContextAndroid, et: RFloat, on: RFloat, bottleY: RFloat) = with(c) {
        fun stored(x: RFloat) = rf(x.toFloat())
        val neckY = stored(bottleY - 64f)

        // ---- splats on the glass, under the gobs still flying
        for (g in gobs) {
            val hit = g.launch + g.flight
            val age = stored(et - hit)
            val landed = stored(on * clamp(0f, 1f, age * 1000f))
            // A splat pops in with a little overshoot, clings, then slides and dries.
            val pop = stored(clamp(0f, 1f, age / 0.12f))
            val dry = stored(clamp(0f, 1f, (age - 1.3f) / 1.4f))
            val k = stored(landed * (pop * (pop * -1f + 1f) * 0.6f + pop) * (dry * dry * -1f + 1f))
            val slide = stored(clamp(0f, 1f, (age - 0.6f) / 2f) * 26f)
            // Its shadow on the bottle and table behind the glass.
            save()
            translate(g.tx + 2.4f, (slide + (g.ty + 3.2f)).toFloat())
            scale(k.toFloat(), k.toFloat())
            painter.setColor(SHADOW).commit()
            for (l in g.lumps) drawCircle(l[0], l[1], l[2])
            restore()
            save()
            translate(g.tx, (slide + g.ty).toFloat())
            scale(k.toFloat(), k.toFloat())
            painter.setColor(WATER).commit()
            for (l in g.lumps) drawCircle(l[0], l[1], l[2])
            // Runs creeping down from it.
            for (d in g.drips) {
                val len = stored(clamp(0f, 1f, (age - 0.35f) / 1.4f) * d[2])
                drawRect(d[0] - d[1] / 2f, 0f, d[0] + d[1] / 2f, len.toFloat())
                save()
                translate(0f, len.toFloat())
                drawCircle(d[0], 0f, d[1] * 0.9f)
                restore()
            }
            // Every lump is a little dome: a soft sheen towards the light, a sharp glint on the big one.
            painter.setColor(WATER_LIGHT).commit()
            for (l in g.lumps) if (l[2] > 3f) drawCircle(l[0] - l[2] * 0.22f, l[1] - l[2] * 0.26f, l[2] * 0.66f)
            painter.setColor(GLINT).commit()
            val m = g.lumps[0]
            drawOval(m[0] - m[2] * 0.58f, m[1] - m[2] * 0.6f, m[0] - m[2] * 0.16f, m[1] - m[2] * 0.34f)
            restore()
        }

        // ---- gobs in flight: shiny balls growing as they come at the viewer
        for (g in gobs) {
            val z = stored(clamp(0f, 1f, (et - g.launch) / g.flight))
            val flying = stored(on * clamp(0f, 1f, (et - g.launch) * 1000f) * clamp(0f, 1f, (z * -1f + 1f) * 1000f))
            val r = stored(flying * (z * z * 2.6f + 0.45f) * g.r)
            // Up out of the neck first, then out at the glass.
            val x = stored(z * (g.tx - C) + C)
            val y = stored(neckY + (z * (g.ty) - z * neckY) - (z * (z * -1f + 1f)) * 90f)
            save()
            translate(x.toFloat(), y.toFloat())
            scale(r.toFloat(), r.toFloat())
            painter.setColor(WATER).commit()
            drawCircle(0f, 0f, 1f)
            painter.setColor(WATER_LIGHT).commit()
            drawCircle(-0.22f, -0.26f, 0.66f)
            painter.setColor(GLINT).commit()
            drawCircle(-0.38f, -0.4f, 0.24f)
            restore()
        }

        // ---- the cap: off with a pop, tumbling at the viewer
        val capT = stored(clamp(0f, 1f, (et - POP) / 0.55f))
        val capOn = stored(on * clamp(0f, 1f, (et - POP) * 1000f) * clamp(0f, 1f, (capT * -1f + 1f) * 1000f))
        val capScale = stored(capOn * (capT * capT * 5f + 1f))
        save()
        translate((capT * 40f + C).toFloat(), (neckY - capT * 70f + capT * capT * 30f).toFloat())
        rotate((capT * 760f).toFloat(), 0f, 0f)
        scale(capScale.toFloat(), capScale.toFloat())
        painter.setColor(CAP).commit()
        drawRoundRect(-7.5f, -3.5f, 7.5f, 3.5f, 2f, 2f)
        painter.setColor(CAP_SHINE).commit()
        drawRoundRect(-6f, -3f, 1f, -1.5f, 1f, 1f)
        restore()
    }
}
