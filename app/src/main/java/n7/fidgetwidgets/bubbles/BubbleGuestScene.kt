package n7.fidgetwidgets.bubbles

import android.graphics.Paint
import android.graphics.Path
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.bubbles.BubbleGuest.BANDS
import n7.fidgetwidgets.bubbles.BubbleGuest.BOTTOM
import n7.fidgetwidgets.bubbles.BubbleGuest.GROOVES
import n7.fidgetwidgets.bubbles.BubbleGuest.TAIL_W
import n7.fidgetwidgets.bubbles.BubbleGuest.TAIL_X
import n7.fidgetwidgets.bubbles.BubbleGuest.TOP
import n7.fidgetwidgets.bubbles.BubbleGuest.UNIT
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.DROPS
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.IN
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.LEAVE
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.PRESS_AT
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.PRESS_EVERY
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.PRESS_HALF
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.RING_LEN
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SELF
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_DROPS
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_FROM
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_TO
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.STRAIN

/**
 * Glitch in the bubble wrap's document: the same keys and the same drawing as the classic picture ([BubbleGuest.draw],
 * [BubbleGuestMotion.pose]), as formulas of the visit's time. Nothing here is remembered between frames: the document
 * keeps only when the visit began and when he was freed (BubbleScene: G0, FT).
 */
internal object BubbleGuestScene {
    /** The paths he is drawn with, added to the document once. */
    class Ids(val body: Int, val lit: Int, val film: Int)

    fun ids(c: RemoteComposeContextAndroid, index: Int) = with(c) {
        Ids(
            mRemoteWriter.addPathData(BubbleGuest.bodyPath()),
            mRemoteWriter.addPathData(BubbleGuest.bodyPath(-1f, -1.2f)),
            mRemoteWriter.addPathData(Path().apply { addCircle(0f, 0f, Bubbles.all[index].r - 1.5f, Path.Direction.CW) }),
        )
    }

    private fun fill(c: RemoteComposeContextAndroid, color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()

    private fun smooth(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = rf(x.toFloat())
        rf((t * t * (t * -2f + 3f)).toFloat())
    }

    /** 1 once [x] is above 0 (the document's step: `clamp(x * 1000)`). */
    private fun step(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) { rf(clamp(0f, 1f, x * 1000f).toFloat()) }

    /** Sums of many terms, kept short: a formula may hold only so many items. */
    private fun sum(c: RemoteComposeContextAndroid, terms: List<RFloat>, base: Float = 0f): RFloat = with(c) {
        var acc: RFloat? = null
        terms.chunked(6).forEach { chunk ->
            var part: RFloat = chunk[0]
            for (i in 1 until chunk.size) part = part + chunk[i]
            val stored = rf(part.toFloat())
            acc = if (acc == null) stored else rf((acc!! + stored).toFloat())
        }
        rf(((acc ?: rf(0f)) + base).toFloat())
    }

    /** A [BubbleGuestMotion.Track] at time [t], as formulas. */
    private fun track(c: RemoteComposeContextAndroid, t: RFloat, track: BubbleGuestMotion.Track): RFloat = with(c) {
        val pts = track.pts
        val terms = (1 until pts.size).filter { pts[it].second != pts[it - 1].second }.map { i ->
            val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
            rf((smooth(c, clamp(0f, 1f, (t - a) / (b - a))) * (vb - va)).toFloat())
        }
        if (terms.isEmpty()) rf(pts[0].second) else sum(c, terms, pts[0].second)
    }

    private class Pose(
        val x: RFloat, val y: RFloat, val u: RFloat, val sx: RFloat, val sy: RFloat, val tilt: RFloat, val glitch: RFloat,
        val shiver: RFloat, val joy: RFloat, val inside: RFloat, val outside: RFloat, val bsx: RFloat, val bsy: RFloat, val d: RFloat,
    )

    /** [BubbleGuestMotion.pose] as formulas: [gt] the visit's time, [ft] when he was freed (0 = not yet). */
    private fun pose(c: RemoteComposeContextAndroid, m: BubbleGuestMotion.Moves, gt: RFloat, ft: RFloat): Pose = with(c) {
        val e = 2.7182817f
        val freed = step(c, ft)
        val kept = rf((freed * -1f + 1f).toFloat())
        val d = rf(((gt - ft) * freed + kept * BubbleGuestMotion.NOT_YET).toFloat())
        val out = rf(clamp(0f, 1f, d / 0.35f).toFloat())
        val sit = rf((smooth(c, clamp(0f, 1f, (gt - IN) / 0.55f)) * (out * -1f + 1f)).toFloat())
        val strain = rf((smooth(c, clamp(0f, 1f, (gt - (SELF - STRAIN)) / STRAIN)) * kept).toFloat())
        val q = rf(((gt + (PRESS_EVERY / 2f + 2f * PRESS_EVERY - PRESS_AT)) % PRESS_EVERY).toFloat())
        val press = rf((clamp(0f, 1f, abs(q - PRESS_EVERY / 2f) / -PRESS_HALF + 1f) * sit * (strain * -1f + 1f)).toFloat())
        val en = rf((gt - 2.1f).toFloat())
        val wob = rf((sin(en * 18f) * pow(e, min(en * -3.5f, 0f)) * 0.13f * step(c, en) * kept).toFloat())
        val squeeze = rf((clamp(0f, 1f, abs(gt - 2.2f) / -0.35f + 1f) * kept * 0.2f).toFloat())
        val l = rf((d - 1.1f).toFloat())
        val land = rf((sin(l * 13f) * pow(e, min(l * -4f, 0f)) * 0.14f * step(c, l)).toFloat())
        val tremble = rf((sin(gt * 40f) * 0.025f * strain).toFloat())
        val inside = rf((step(c, gt - IN) * kept).toFloat())
        val swell = rf((press * 0.08f + strain * 0.12f).toFloat())
        return Pose(
            x = rf((track(c, gt, m.inX) + track(c, d, m.leaveX) + sin(gt * 1.3f) * 4.3f * sit + m.bx).toFloat()),
            y = rf((track(c, gt, m.inY) + track(c, d, m.leaveY) + sin(gt * 2f) * 2.7f * sit + m.by).toFloat()),
            u = rf((track(c, gt, m.inU) + track(c, d, m.leaveU) + press * 3.3f + strain * 1.6f).toFloat()),
            sx = rf((squeeze + land + 1f).toFloat()), sy = rf(((squeeze + land) * -1f + 1f).toFloat()),
            tilt = rf((track(c, d, m.tilt) + sin(gt * 1.1f) * 6f * sit).toFloat()),
            glitch = rf((track(c, d, m.glitch) * freed).toFloat()),
            shiver = rf(max(track(c, d, m.shiver), strain).toFloat()),
            joy = track(c, gt, m.joy),
            inside = inside,
            outside = rf(((inside * -1f + 1f) * step(c, d * -1f + LEAVE)).toFloat()),
            bsx = rf((wob + swell + tremble + 1f).toFloat()),
            bsy = rf((wob * -0.8f + swell - tremble + 1f).toFloat()),
            d = d,
        )
    }

    /**
     * His bubble (the sheet leaves it out while he visits), him inside behind its film or outside, the burst and the
     * shaken-off drops; in sheet units. [size]: the bubble's own size from the sheet's memory (1 at rest, 0 flat).
     */
    fun draw(c: RemoteComposeContextAndroid, index: Int, gt: RFloat, ft: RFloat, clock: RFloat, size: Float, ids: Ids) = with(c) {
        val b = Bubbles.all[index]
        val m = BubbleGuestMotion.moves(index)
        val p = pose(c, m, gt, ft)
        val sx = rf((rf(size) * p.bsx).toFloat())
        val sy = rf((rf(size) * p.bsy).toFloat())
        val tone = BubbleGuest.TONES[b.tone]
        save()
        translate(b.x, b.y)
        scale(sx.toFloat(), sy.toFloat())
        fill(c, tone); drawCircle(0f, 0f, b.r)
        // him inside, seen through the film: clipped to the bubble, not stretched with it
        save()
        addClipPath(ids.film)
        scale((p.inside / max(sx, 0.05f)).toFloat(), (p.inside / max(sy, 0.05f)).toFloat())
        ghost(c, rf((p.x - b.x).toFloat()), rf((p.y - b.y).toFloat()), p, clock, ids)
        restore()
        save()
        scale(p.inside.toFloat(), p.inside.toFloat())
        fill(c, (tone and 0xFFFFFF) or (BubbleGuest.FILM_ALPHA shl 24)); drawCircle(0f, 0f, b.r)
        fill(c, BubbleGuest.FILM_SHEEN); drawCircle(0f, 0f, b.r)
        restore()
        fill(c, BubbleGuest.LITE); drawCircle(-b.r * 0.16f, -b.r * 0.18f, b.r * 0.68f)
        fill(c, BubbleGuest.SHINE); drawCircle(-b.r * 0.38f, -b.r * 0.4f, b.r * 0.2f)
        restore()

        // the burst: a ring flying out, drops thrown round
        val d = p.d
        val q = rf(clamp(0f, 1f, d / RING_LEN).toFloat())
        val live = rf((step(c, d) * step(c, d * -1f + RING_LEN)).toFloat())
        save()
        translate(b.x, b.y)
        val rk = rf(((q * (21.7f / b.r) + 1f) * live).toFloat())
        scale(rk.toFloat(), rk.toFloat())
        painter.setColor(BubbleGuest.RING).setStyle(Paint.Style.STROKE).setStrokeWidth(1.6f).commit()
        drawCircle(0f, 0f, b.r)
        restore()
        fill(c, BubbleGuest.DROP)
        val reach = rf((q * 38f + b.r).toFloat())
        val dr = rf(((q * -0.7f + 1f) * 2.7f * live).toFloat())
        for (i in 0 until DROPS) {
            val a = BubbleGuestMotion.dropAngle(i)
            save()
            translate((reach * kotlin.math.cos(a) + b.x).toFloat(), (reach * kotlin.math.sin(a) + b.y).toFloat())
            scale(dr.toFloat(), dr.toFloat())
            drawCircle(0f, 0f, 1f)
            restore()
        }
        // shaking the drops off
        val shake = rf((step(c, d - SHAKE_FROM) * step(c, d * -1f + SHAKE_TO)).toFloat())
        fill(c, BubbleGuest.SHAKE)
        for (i in 0 until SHAKE_DROPS) {
            // + 400: keeps the remainder's argument above 0 while it is not shown (d is far below then)
            val sq = rf(((d * 3f + (i / SHAKE_DROPS.toFloat() - SHAKE_FROM * 3f + 400f)) % 1f).toFloat())
            val s = BubbleGuestMotion.shakeSide(i)
            save()
            translate((p.x + (sq * 27f + 16f) * s).toFloat(), (p.y + sq * sq * 21.7f + ((i - 3) * 4.3f - 5.4f)).toFloat())
            val k = rf(((sq * -1f + 1f) * 2.2f * shake).toFloat())
            scale(k.toFloat(), k.toFloat())
            drawCircle(0f, 0f, 1f)
            restore()
        }
        // him outside: flying in, tumbling out, flying home
        save()
        scale(p.outside.toFloat(), p.outside.toFloat(), 0f, 0f)
        ghost(c, p.x, p.y, p, clock, ids)
        restore()
    }

    /** Glitch with his centre at ([x], [y]) (see [BubbleGuest] for the same drawing on a Canvas). */
    private fun ghost(c: RemoteComposeContextAndroid, x: RFloat, y: RFloat, p: Pose, clock: RFloat, ids: Ids) = with(c) {
        val glitch = p.glitch
        save()
        translate(x.toFloat(), (y - abs(sin(clock * 9f)) * 0.25f * p.u * p.joy).toFloat())
        rotate((p.tilt + sin(clock * 31f) * 7f * p.shiver).toFloat(), 0f, 0f)
        val k = rf((p.u / UNIT).toFloat())
        scale((k * p.sx).toFloat(), (k * p.sy).toFloat())
        for (kk in 3 downTo 0) {
            val bx = rf((sin(clock * 3.2f - kk * 0.9f) * (UNIT * 0.1f * (kk + 1)) + TAIL_X[kk] + sin(clock * 61f + kk * 5.1f) * (UNIT * 0.7f) * glitch).toFloat())
            val ty = BOTTOM + 0.12f * UNIT + kk * 0.3f * UNIT
            val w = TAIL_W[kk]
            save()
            translate(bx.toFloat(), 0f)
            fill(c, BubbleGuest.SHADE); drawRoundRect(-w / 2f + 0.5f, ty + 0.6f, w / 2f + 0.5f, ty + 2.6f, 1f, 1f)
            fill(c, BubbleGuest.WHITE); drawRoundRect(-w / 2f, ty, w / 2f, ty + 2f, 1f, 1f)
            restore()
        }
        for (i in 0 until 4) {
            save()
            clipRect(-30f, BANDS[i], 30f, BANDS[i + 1])
            translate((sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch).toFloat(), 0f)
            addClipPath(ids.body)
            fill(c, BubbleGuest.SHADE); drawRect(-20f, -20f, 20f, 20f)
            fill(c, BubbleGuest.WHITE); drawPath(ids.lit)
            fill(c, BubbleGuest.GROOVE)
            for (g in GROOVES) drawRect(-20f, g, 20f, g + 0.6f)
            fill(c, 0xCCFFFFFF.toInt()); drawOval(-7.5f, -7.5f, -2.5f, -4.5f)
            restore()
        }
        // eyes: dark capsules with a glint, a blink now and then; a small mouth
        save()
        translate((sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch).toFloat(), 0f)
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f
        val open = rf((clamp(0f, 1f, ((clock + 1f) % 3.9f - 0.14f) * 1000f) * 0.85f + 0.15f).toFloat())
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f
            save()
            scale(1f, open.toFloat(), ex, ey)
            fill(c, BubbleGuest.EYE); drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f)
            fill(c, BubbleGuest.WHITE); drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f)
            restore()
        }
        fill(c, BubbleGuest.EYE); drawRoundRect(-UNIT * 0.09f, TOP + UNIT * 1.4f, UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f)
        restore()
        restore()
    }
}
