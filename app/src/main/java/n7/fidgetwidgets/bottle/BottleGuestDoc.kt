package n7.fidgetwidgets.bottle

import android.graphics.Paint
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.bottle.BottleGuest as G

/**
 * Glitch in the bottle flip's document: [BottleGuest]'s keys and form as formulas (the same drawing as the classic
 * picture's). Nothing here keeps memory: it is drawn from the visit's clock, the exit's clock and the throw.
 */
internal object BottleGuestDoc {
    private fun RemoteComposeContextAndroid.d(x: RFloat): RFloat = rf(x.toFloat())

    private fun fill(c: RemoteComposeContextAndroid, color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()

    private fun smooth(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = d(x)
        d(t * t * (t * -2f + 3f))
    }

    /** Sums of many terms, kept short: a formula may hold only so many items. */
    private fun sum(c: RemoteComposeContextAndroid, terms: List<RFloat>, base: Float): RFloat = with(c) {
        var acc: RFloat? = null
        terms.chunked(6).forEach { chunk ->
            var part: RFloat = chunk[0]
            for (i in 1 until chunk.size) part = part + chunk[i]
            val stored = d(part)
            acc = if (acc == null) stored else d(acc!! + stored)
        }
        d((acc ?: rf(0f)) + base)
    }

    /** A [BottleGuest.Track] at time [t], as formulas. */
    fun track(c: RemoteComposeContextAndroid, t: RFloat, track: G.Track): RFloat = with(c) {
        val pts = track.pts
        val terms = (1 until pts.size).filter { pts[it].second != pts[it - 1].second }.map { i ->
            val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
            d(smooth(c, clamp(0f, 1f, (t - a) / (b - a))) * (vb - va))
        }
        if (terms.isEmpty()) rf(pts[0].second) else sum(c, terms, pts[0].second)
    }

    /** His channels (see [BottleGuest.pose]) by the visit's clock [gt] and the exit's [xt]. */
    fun channels(c: RemoteComposeContextAndroid, gt: RFloat, xt: RFloat): List<RFloat> = with(c) {
        G.REST.indices.map { i -> d(track(c, gt, G.ARRIVAL[i]) + track(c, xt, G.LEAVING[i]) - G.REST[i]) }
    }

    /** Ids of his body's paths, added to the document once. */
    class Paths(val body: Int, val lit: Int)

    /**
     * Glitch at ([x], [y]), [s] his size, stretched [sx] × [sy], turned [tilt] degrees, scattered [glitch], bouncing
     * [joy], shivering [shiver]; [clock] for the idle motion. A size of 0 draws nothing.
     */
    fun ghost(
        c: RemoteComposeContextAndroid, paths: Paths, x: RFloat, y: RFloat, s: RFloat, sx: RFloat, sy: RFloat,
        tilt: RFloat, glitch: RFloat, joy: RFloat, shiver: RFloat, clock: RFloat,
    ) = with(c) {
        save()
        translate(x.toFloat(), y.toFloat())
        rotate(d(tilt + sin(clock * 31f) * 7f * shiver).toFloat(), 0f, 0f)
        scale(d(s * sx).toFloat(), d(s * sy).toFloat())
        translate(0f, d(abs(sin(clock * 9f)) * -3f * joy).toFloat())
        // the tail: four bars, swaying
        for (k in 3 downTo 0) {
            val bx = d(sin(clock * 3.2f - k * 0.9f) * (G.UNIT * 0.1f * (k + 1)) + G.TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (G.UNIT * 0.7f) * glitch)
            val ty = G.BOTTOM + 0.12f * G.UNIT + k * 0.3f * G.UNIT
            val w = G.TAIL_W[k]
            save()
            translate(bx.toFloat(), 0f)
            fill(c, G.SHADE); drawRoundRect(-w / 2f + 0.5f, ty + 0.6f, w / 2f + 0.5f, ty + 2.6f, 1f, 1f)
            fill(c, G.WHITE); drawRoundRect(-w / 2f, ty, w / 2f, ty + 2f, 1f, 1f)
            restore()
        }
        // the body in four bands that slip sideways when he glitches
        for (i in 0 until 4) {
            save()
            clipRect(-30f, G.BANDS[i], 30f, G.BANDS[i + 1])
            translate(d(sin(clock * 61f + i * 7.3f) * (G.UNIT * 0.8f) * glitch).toFloat(), 0f)
            addClipPath(paths.body)
            fill(c, G.SHADE); drawRect(-20f, -20f, 20f, 20f)
            fill(c, G.WHITE); drawPath(paths.lit)
            fill(c, G.GROOVE)
            for (g in G.GROOVES) drawRect(-20f, g, 20f, g + 0.6f)
            fill(c, 0xCCFFFFFF.toInt()); drawOval(-7.5f, -7.5f, -2.5f, -4.5f)
            restore()
        }
        // eyes: dark capsules with a glint, a blink now and then; a small mouth
        save()
        translate(d(sin(clock * 61f + 2 * 7.3f) * (G.UNIT * 0.8f) * glitch).toFloat(), 0f)
        val ey = G.TOP + G.UNIT * 1.05f; val ew = G.UNIT * 0.24f; val eh = G.UNIT * 0.42f
        val open = d(clamp(0f, 1f, ((clock + 1f) % 3.9f - 0.14f) * 1000f) * 0.85f + 0.15f)
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * G.UNIT * 0.38f
            save()
            scale(1f, open.toFloat(), ex, ey)
            fill(c, G.EYE); drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f)
            fill(c, G.WHITE); drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f)
            restore()
        }
        fill(c, G.EYE); drawRoundRect(-G.UNIT * 0.09f, G.TOP + G.UNIT * 1.4f, G.UNIT * 0.09f, G.TOP + G.UNIT * 1.45f, 0.6f, 0.6f)
        restore()
        restore()
    }

    /** The drops he shakes off, [p] 0..1 of their flight, around his body at ([x], [y]). */
    fun drops(c: RemoteComposeContextAndroid, x: RFloat, y: RFloat, p: RFloat) = with(c) {
        val r = d(clamp(0f, 1f, p * 1000f) * (p * -1f + 1f) * 1.8f)
        fill(c, G.DROP)
        for (i in G.DROP_DX.indices) {
            val dx = d(x + (p + 0.4f) * G.DROP_DX[i])
            val dy = d(y + p * G.DROP_DY[i] + p * p * 26f)
            save()
            translate(dx.toFloat(), dy.toFloat())
            scale(r.toFloat(), r.toFloat())
            drawCircle(0f, 0f, 1f)
            restore()
        }
    }
}
