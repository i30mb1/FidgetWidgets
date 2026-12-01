package n7.fidgetwidgets.crack

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import n7.fidgetwidgets.crack.CrackGeo.C
import n7.fidgetwidgets.crack.CrackGeo.Crack
import n7.fidgetwidgets.crack.CrackGeo.SIZE
import n7.fidgetwidgets.crack.CrackModel.Companion.FALL_DELAY
import n7.fidgetwidgets.crack.CrackModel.Companion.FALL_LEN
import n7.fidgetwidgets.crack.CrackModel.Companion.GLASS_EGG
import n7.fidgetwidgets.crack.CrackModel.Companion.ICE_DELAY
import n7.fidgetwidgets.crack.CrackModel.Companion.PLATE_EGG
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * "Трещины" drawn by the app into a bitmap (the classic variant, and the picture in the gallery):
 * the same shapes and timings as the document, from a [CrackModel] at time t.
 */
object CrackPicture {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun clamp01(v: Float) = v.coerceIn(0f, 1f)
    private fun easeOut(t: Float) = 1f - (1f - clamp01(t)).pow(3)
    private fun smooth(t: Float) = clamp01(t).let { it * it * (3f - 2f * it) }

    private fun fill(color: Int) = paint.apply { style = Paint.Style.FILL; this.color = color }
    private fun stroke(color: Int, width: Float) = paint.apply { style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; this.color = color }

    private fun lines(canvas: Canvas, c: Crack, color: Int, width: Float, dx: Float = 0f, dy: Float = 0f, pick: (CrackGeo.Seg) -> Boolean = { true }) {
        stroke(color, width)
        for (s in c.segs) if (pick(s)) canvas.drawLine(s.ax + dx, s.ay + dy, s.bx + dx, s.by + dy, paint)
    }

    /** [over]: drawn on top in card units (Glitch's visit, [CrackGuestArt]). */
    fun render(size: Int, model: CrackModel, t: Float, over: ((Canvas) -> Unit)? = null): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val k = size / SIZE
        canvas.scale(k, k)
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, SIZE, SIZE), 44f, 44f, Path.Direction.CW) })
        model.settle(t)
        when (model.material) {
            CrackModel.GLASS -> glass(canvas, model, t)
            CrackModel.ICE -> ice(canvas, model, t)
            else -> plate(canvas, model, t)
        }
        over?.invoke(canvas)
        return bitmap
    }

    private fun label(canvas: Canvas, text: String, color: Int) {
        fill(color).textSize = 20f
        paint.letterSpacing = 0.16f
        canvas.drawText(text, 24f, 46f, paint)
        paint.letterSpacing = 0f
    }

    private fun shardPath(s: CrackGeo.Shard) = s.path()

    // ---------------------------------------------------------------- glass

    private fun glass(canvas: Canvas, m: CrackModel, t: Float) {
        canvas.drawColor(0xFF17181D.toInt())
        canvas.drawPath(Path().apply { moveTo(0f, 0f); lineTo(120f, 0f); lineTo(0f, 150f); close() }, fill(0x0CFFFFFF))
        label(canvas, "СТЕКЛО", 0xFF8A8A93.toInt())
        val ft = t - m.phaseAt - FALL_DELAY
        val falling = m.phaseAt > CrackModel.NEVER && ft >= 0f && ft < FALL_LEN
        val et = t - m.eggAt
        val egg = et >= 0f && et < GLASS_EGG
        if (!falling && !egg) m.hits.forEachIndexed { i, hit ->
            val web = CrackGeo.glassWebs[i]
            val g = easeOut((t - hit.t) / 0.22f)
            canvas.save()
            canvas.translate(hit.x, hit.y)
            canvas.scale(g, g)
            for (f in web.facets) canvas.drawPath(Path().apply { moveTo(f.pts[0], f.pts[1]); lineTo(f.pts[2], f.pts[3]); lineTo(f.pts[4], f.pts[5]); close() }, fill(if (f.blue) 0x129FB4FF else 0x14FFFFFF))
            lines(canvas, web, 0x8C000000.toInt(), 1.5f, 0.9f, 1.1f)
            lines(canvas, web, 0xB3C9D2E0.toInt(), 0.7f) { !it.main }
            lines(canvas, web, 0xEBEEF2F8.toInt(), 0.95f) { it.main }
            lines(canvas, web, 0xFFFFFFFF.toInt(), 1.6f, -0.3f, -0.3f) { it.main && it.d1 < 7f }
            fill(0xE6FFFFFF.toInt())
            for (d in web.dust) canvas.drawCircle(d[0], d[1], d[2], paint)
            canvas.restore()
        }
        if (falling) for (sh in CrackGeo.glassShards) {
            val dist = (abs(sh.cx - m.px) + abs(sh.cy - m.py)) * 0.75f
            val tau = max(0f, ft - dist / 420f)
            val flip = cos(tau * sh.spin)
            canvas.save()
            canvas.translate(tau * (sh.cx - C) * 0.35f, tau * tau * 550f - tau * 60f)
            canvas.rotate(tau * sh.rot, sh.cx, sh.cy)
            canvas.scale(flip, 1f, sh.cx, sh.cy)
            val path = shardPath(sh)
            canvas.drawPath(path, fill(0xFF22242B.toInt()))
            canvas.drawPath(path, stroke(if (tau > 0f) 0xFF9AA1B4.toInt() else 0xFF3A3D47.toInt(), if (tau > 0f) 0.9f else 0.6f))
            if (abs(flip) > 0.7f && tau > 0f) canvas.drawPath(path, fill(0x30FFFFFF))
            canvas.restore()
        }
        if (egg) {
            val rew = et > 2.1f
            val back = 1f - smooth((et - 2.1f) / 0.85f)
            for (sh in CrackGeo.glassShards) {
                val dist = (abs(sh.cx - m.ex) + abs(sh.cy - m.ey)) * 0.75f / 700f
                val go = if (rew) easeOut((2.1f - dist) / 1.5f) * back else easeOut((et - dist) / 1.5f)
                if (go < 0.01f) continue
                val kk = 1f / (1f - go * 0.9f * sh.z)
                val flip = cos(go * sh.spin * 1.6f)
                canvas.save()
                canvas.translate(m.ex, m.ey)
                canvas.scale(kk, kk)
                canvas.translate((sh.cx - m.ex) * go * 0.25f - m.ex, (sh.cy - m.ey) * go * 0.25f - m.ey)
                canvas.rotate(go * sh.rot * 1.5f, sh.cx, sh.cy)
                canvas.scale(flip, 1f, sh.cx, sh.cy)
                val path = shardPath(sh)
                canvas.drawPath(path, fill(0xFF2C2F38.toInt()))
                canvas.save(); canvas.translate(1.6f, 0f); canvas.drawPath(path, stroke(0xCCFF5C7A.toInt(), 1.2f)); canvas.restore()
                canvas.save(); canvas.translate(-1.6f, 0f); canvas.drawPath(path, stroke(0xCC6FA8FF.toInt(), 1.2f)); canvas.restore()
                canvas.drawPath(path, stroke(0xFFE6ECF7.toInt(), 1f))
                canvas.restore()
            }
            val fl = clamp01(et / 0.35f)
            canvas.drawCircle(m.ex, m.ey, (1f - fl) * (1f - fl) * 70f, fill(0xEEFFFFFF.toInt()))
            if (rew && et < 3f) {
                fill(0x22FFFFFF)
                for (b in 0 until 5) canvas.drawRect(0f, sin(t * (7f + b * 3.3f) + b * 1.7f) * 125f + C, SIZE, sin(t * (7f + b * 3.3f) + b * 1.7f) * 125f + C + 1.5f + b * 0.8f, paint)
                if (sin(t * 19f) > 0f) {
                    fill(0xFFF4F4F5.toInt()).textSize = 20f
                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("◀◀", 236f, 46f, paint)
                    paint.textAlign = Paint.Align.LEFT
                }
            }
        }
        val since = t - maxOf(m.phaseAt + FALL_DELAY + FALL_LEN, m.eggAt + 2.95f)
        if (since in 0f..0.8f) {
            canvas.save()
            canvas.translate(smooth(since / 0.8f) * 420f - 80f, 0f)
            canvas.drawPath(Path().apply { moveTo(0f, 0f); lineTo(34f, 0f); lineTo(-226f, SIZE); lineTo(-260f, SIZE); close() }, fill(0x1FFFFFFF))
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------- ice

    private fun ice(canvas: Canvas, m: CrackModel, t: Float) {
        canvas.drawColor(0xFF123A55.toInt())
        val te = t - m.phaseAt - ICE_DELAY
        if (m.iceOpen(t)) {
            for (k in 0 until 3) {
                val rt = te - k * 0.45f
                if (rt <= 0f || rt >= 1.6f) continue
                canvas.drawCircle(m.px, m.py, 6f + rt * 55f, stroke(0xFF9FD3F0.toInt(), 2f * (1f - rt / 1.6f)))
            }
            val drift = easeOut(te / 0.9f)
            for (sh in CrackGeo.iceFloes) {
                val dist = (abs(sh.cx - m.px) + abs(sh.cy - m.py)) * 0.75f + 1f
                val push = (16f / (1f + dist / 70f) + 8f) * drift
                canvas.save()
                canvas.translate((sh.cx - m.px) / dist * push, (sh.cy - m.py) / dist * push + sin(te * 2.6f + sh.ph) * 1.2f)
                canvas.rotate(drift * sh.rot * 0.05f, sh.cx, sh.cy)
                canvas.scale(0.94f, 0.94f, sh.cx, sh.cy)
                val path = shardPath(sh)
                canvas.save(); canvas.translate(1.2f, 2.6f); canvas.drawPath(path, fill(0xFF5F93B8.toInt())); canvas.restore()
                canvas.drawPath(path, fill(0xFFBFE0F2.toInt()))
                canvas.drawPath(path, stroke(0xFFFFFFFF.toInt(), 1.2f))
                canvas.restore()
            }
            fish(canvas, m, t)
            val rg = clamp01((t - m.openEnd + CrackModel.REFREEZE) / CrackModel.REFREEZE)
            if (rg > 0f) {
                val r = smooth(rg) * 200f
                val e = CrackGeo.iceEdge
                canvas.drawPath(Path().apply {
                    moveTo(C + e[0] * r, C + e[1] * r)
                    for (i in 1 until e.size / 2) lineTo(C + e[2 * i] * r, C + e[2 * i + 1] * r)
                    close()
                }, fill(0xFFB9DBEF.toInt()))
            }
            return
        }
        canvas.drawColor(0xFFB9DBEF.toInt())
        canvas.drawPath(Path().apply { moveTo(0f, 0f); lineTo(190f, 0f); lineTo(0f, 170f); close() }, fill(0x99E4F3FB.toInt()))
        canvas.drawRect(0f, 200f, SIZE, SIZE, fill(0x2E2A6C99))
        fill(0x8CFFFFFF.toInt())
        for (d in CrackGeo.frost) canvas.drawCircle(d[0], d[1], d[2], paint)
        stroke(0x99FFFFFF.toInt(), 1f)
        for (d in CrackGeo.airBubbles) canvas.drawCircle(d[0], d[1], d[2], paint)
        label(canvas, "ЛЁД", 0xFF5C7F99.toInt())
        m.hits.forEachIndexed { i, hit ->
            val c = CrackGeo.iceCracks[i]
            val g = easeOut((t - hit.t) / 0.5f)
            canvas.save()
            canvas.translate(hit.x, hit.y)
            canvas.scale(g, g)
            fill(0xD9FFFFFF.toInt())
            canvas.drawCircle(0f, 0f, 3.5f, paint)
            for (d in c.dust) canvas.drawCircle(d[0], d[1], d[2], paint)
            lines(canvas, c, 0xFF4F87B0.toInt(), 2.4f, 1f, 1.4f) { it.main }
            lines(canvas, c, 0xFFFFFFFF.toInt(), 1.3f) { it.main }
            lines(canvas, c, 0xE6FFFFFF.toInt(), 0.8f) { !it.main }
            canvas.restore()
        }
    }

    private fun fish(canvas: Canvas, m: CrackModel, t: Float) {
        val ft = t - m.fishAt
        val u = clamp01(ft / CrackModel.FISH_LEN)
        if (u > 0.04f && u < 0.97f) {
            val arc = sin(u * Math.PI.toFloat())
            canvas.save()
            canvas.translate(m.fx + (C - m.fx) * 0.4f * u + u * 30f - 15f, m.fy - arc * 80f)
            canvas.rotate(u * 290f - 55f)
            val s = arc * 1.7f + 0.5f
            canvas.scale(s, s)
            canvas.drawPath(CrackGeo.fishTail(), fill(0xFFFF9A5A.toInt()))
            canvas.drawPath(CrackGeo.fishBody(), fill(0xFFFF6F2A.toInt()))
            canvas.drawPath(CrackGeo.fishFin(), fill(0xFFFF9A5A.toInt()))
            fill(0xFFFFF6EE.toInt())
            canvas.drawOval(-5f, -4f, 9f, 6f, paint)
            canvas.drawOval(-16f, -5f, -8f, 1f, paint)
            canvas.drawOval(-10f, -8.4f, 12f, -3.6f, fill(0x8CFFFFFF.toInt()))
            canvas.drawCircle(14f, -2f, 2f, fill(0xFF141416.toInt()))
            canvas.drawCircle(14.6f, -2.6f, 0.7f, fill(0xFFFFFFFF.toInt()))
            canvas.restore()
        }
        fill(0xFFCFEAFA.toInt())
        for (sp in 0 until 2) {
            val st = ft - sp * 1.45f
            if (st < 0f || st > 0.8f) continue
            val sx = if (sp == 0) m.fx else m.fx + (C - m.fx) * 0.4f + 15f
            for (d in CrackGeo.splash) {
                canvas.drawCircle(sx + st * cos(d[0]) * d[1], m.fy + st * sin(d[0]) * d[1] + st * st * 260f, (1f - st / 0.8f) * d[2] * (if (sp == 0) 1f else 1.4f), paint)
            }
        }
    }

    // ---------------------------------------------------------------- kintsugi

    private fun plate(canvas: Canvas, m: CrackModel, t: Float) {
        canvas.drawColor(0xFF141416.toInt())
        val et = t - m.eggAt
        val egg = et >= 0f && et < PLATE_EGG
        val lift = if (egg) smooth(et / 0.35f) * (1f - smooth((et - 2.25f) / 0.4f)) else 0f
        val th = if (egg) smooth((et - 0.35f) / 1.75f) * 4f * Math.PI.toFloat() else 0f
        val sx = cos(th)
        val late = et - 2.25f
        val bounce = if (egg && late > 0f) sin(late * 14f) * exp(-late * 6f) * 0.04f else 0f
        val sc = 1f + lift * 0.05f + bounce
        val shadow = (1f - lift * 0.2f) * max(abs(sx), 0.25f) * 110f
        canvas.drawOval(134f - shadow, 138f + lift * 10f - shadow, 134f + shadow, 138f + lift * 10f + shadow, fill(0x73000000))
        canvas.save()
        canvas.translate(C, C - lift * 6f)
        canvas.scale(sx * sc, sc)
        canvas.translate(-C, -C)
        if (sx >= 0f) {
            canvas.drawCircle(C, C, 108f, fill(0xFFE9E1D3.toInt()))
            canvas.drawCircle(C - 12f, C - 14f, 82f, fill(0xFFF8F3EA.toInt()))
            canvas.drawCircle(C, C, 100f, stroke(0xFFD2C7B4.toInt(), 5f))
            canvas.drawCircle(C, C, 62f, stroke(0xFFE2D9CA.toInt(), 1.5f))
            fill(0xFF3E5C9A.toInt())
            for (d in CrackGeo.ornament) canvas.drawCircle(d[0], d[1], d[2], paint)
            canvas.save()
            canvas.clipPath(Path().apply { addCircle(C, C, 108f, Path.Direction.CW) })
            if (!(egg && et > 0.8f)) m.hits.forEachIndexed { i, hit ->
                val vein = CrackGeo.plateVeins[i]
                val age = t - hit.t
                val g = easeOut(age / 0.25f)
                val reveal = smooth((age - 0.45f) / 1.2f) * vein.maxD
                canvas.save()
                canvas.translate(hit.x, hit.y)
                canvas.save()
                canvas.scale(g, g)
                lines(canvas, vein, 0xFF5B4E40.toInt(), 1.3f)
                canvas.restore()
                val shown: (CrackGeo.Seg) -> Boolean = { it.d0 < reveal }
                lines(canvas, vein, 0xFF9C6E1E.toInt(), 3.2f, 0.5f, 0.7f, shown)
                lines(canvas, vein, 0xFFE2B04A.toInt(), 2.4f, pick = shown)
                lines(canvas, vein, 0xFFFFF0BE.toInt(), 0.9f, -0.5f, -0.6f, shown)
                canvas.restore()
            }
            canvas.restore()
        } else {
            canvas.drawCircle(C, C, 108f, fill(0xFFD9A63E.toInt()))
            canvas.drawCircle(C - 10f, C - 12f, 84f, fill(0xFFF3CF78.toInt()))
            canvas.drawCircle(C - 28f, C - 32f, 30f, fill(0xFFFFE9A6.toInt()))
            canvas.drawCircle(C, C, 100f, stroke(0xFFFFF0BE.toInt(), 2f))
        }
        val sw = clamp01((et - 0.5f) / 1.6f)
        if (egg && sw > 0f && sw < 1f) {
            canvas.save()
            canvas.clipPath(Path().apply { addCircle(C, C, 108f, Path.Direction.CW) })
            canvas.translate(sw * 380f - 60f, 0f)
            canvas.drawPath(Path().apply { moveTo(0f, 0f); lineTo(26f, 0f); lineTo(-134f, SIZE); lineTo(-160f, SIZE); close() }, fill(0x73FFFFFF))
            canvas.restore()
        }
        canvas.restore()
        if (egg) CrackGeo.fireflies.forEachIndexed { i, ff ->
            val ft = et - 0.3f - ff[2]
            if (ft < 0f || ft > 2.2f) return@forEachIndexed
            val r = (abs(sin(ft * 9f + i * 1.7f)) * 1.8f + 1f) * (1f - clamp01((ft - 1.6f) / 0.6f))
            val x = ff[0] + sin(ft * 3f + i) * 8f
            val y = ff[1] - ft * 50f
            canvas.drawCircle(x, y, r * 1.7f, fill(0xFFFFD36E.toInt()))
            canvas.drawCircle(x, y, r * 0.6f, fill(0xFFFFFFFF.toInt()))
        }
    }
}
