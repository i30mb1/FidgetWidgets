package n7.fidgetwidgets.crack

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import n7.fidgetwidgets.crack.CrackGeo.C
import n7.fidgetwidgets.crack.CrackGuest.UNIT
import n7.fidgetwidgets.ui.Ds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Glitch's visit drawn by the app (the classic variant): the crack he sews, the gap he peeks through, the stitches and
 * him, the same keys as the document ([CrackGuestDoc]).
 */
object CrackGuestArt {
    // ---- his form: units of the card, origin at the body's centre (as UselessGuest's, a little bigger)
    const val TOP = -0.86f * UNIT
    const val BOTTOM = 0.86f * UNIT
    private const val K = UNIT / 12.5f
    val TAIL_W = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f).map { it * 2f * UNIT }
    val TAIL_X = floatArrayOf(0f, 0.14f, -0.06f, 0.22f).map { it * UNIT }
    const val TAIL_H = 2f * K
    const val WHITE = 0xFFF4F4F6.toInt()
    const val SHADE = 0xFFD3D3DA.toInt()
    const val GROOVE = 0xFFE6E6EB.toInt()
    const val EYE = 0xFF0B1B2C.toInt()
    /** His scanlines: fine grooves in the lower body. */
    val GROOVES = floatArrayOf(-2.5f * K, 1f * K, 4.5f * K, 8f * K)
    /** The four bands he scatters in. */
    val BANDS = floatArrayOf(TOP - 1f, TOP / 2f, 0f, BOTTOM / 2f, BOTTOM + 2f)
    val SHINE = floatArrayOf(-7.5f * K, -7.5f * K, -2.5f * K, -4.5f * K)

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

    fun gapPath() = Path().apply {
        val g = CrackGuest.GAP
        moveTo(g[0], g[1])
        for (i in 1 until g.size / 2) lineTo(g[2 * i], g[2 * i + 1])
        close()
    }

    /** The hole behind the gap, its rim, and the knocks' rings: per material. */
    fun holeColor(material: Int) = when (material) { CrackModel.GLASS -> 0xFF050507.toInt(); CrackModel.ICE -> 0xFF0B2536.toInt(); else -> 0xFF2B241D.toInt() }
    fun rimColor(material: Int) = when (material) { CrackModel.GLASS -> 0x99FFFFFF.toInt(); CrackModel.ICE -> 0xCCFFFFFF.toInt(); else -> 0xFF5B4E40.toInt() }
    fun knockColor(material: Int) = if (material == CrackModel.PLATE) 0x995B4E40.toInt() else 0xCCFFFFFF.toInt()
    const val STITCH_GLOW = 0x55B03DFF
    const val STITCH_LIGHT = 0xFFE3BCFF.toInt()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = bodyPath()
    private val lit = bodyPath(-1f, -1.2f)
    private val shadowBody = bodyPath(2.5f, 3.5f)
    private val gap = gapPath()
    private var sectorsKey = ""
    private var sectors: CrackSectors? = null

    private fun fill(color: Int, a: Float = 1f) = paint.apply { style = Paint.Style.FILL; this.color = color; alpha = (alpha * a).toInt().coerceIn(0, 255) }
    private fun stroke(color: Int, width: Float) = paint.apply { style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; this.color = color }

    private fun sectorsOf(material: Int, spot: CrackGuest.Spot): CrackSectors {
        val key = "$material/${spot.pattern}"
        sectors?.let { if (key == sectorsKey) return it }
        return CrackSectors(CrackGuest.crack(material, spot)).also { sectors = it; sectorsKey = key }
    }

    /**
     * The visit on top of the widget's picture: [gt] seconds into it, [outAt] when a tap called him out (null: not yet),
     * [clock] seconds for his idle motion, [gone] after a break or an egg during the visit.
     */
    fun draw(c: Canvas, material: Int, spot: CrackGuest.Spot, gt: Float, outAt: Float?, clock: Float, gone: Boolean) {
        if (gone) return
        val o = gt - CrackGuest.out(outAt)
        val p = CrackGuest.orbit(o)
        val pose = CrackGuest.pose(spot, gt, outAt, clock, gone)

        // ---- the crack he sews, closing sector by sector behind him
        val grow = if (spot.own) easeOut((gt - CrackGuest.KNOCK2) / growTime(material)) else 1f
        if (grow > 0f) {
            val s = sectorsOf(material, spot)
            c.save()
            if (material == CrackModel.PLATE) c.clipPath(Path().apply { addCircle(C, C, 108f, Path.Direction.CW) })
            c.translate(spot.x, spot.y)
            for (b in 0 until CrackGuest.SECTORS) {
                val k = grow * (1f - CrackGuest.sewn(p, b))
                if (k < 0.01f) continue
                c.save()
                c.scale(k, k)
                drawSector(c, material, spot, s, b)
                c.restore()
            }
            if (material == CrackModel.ICE) {
                val k = grow * (1f - CrackGuest.sewn(p, CrackGuest.SECTORS - 1))
                c.drawCircle(0f, 0f, 3.5f * k, fill(0xD9FFFFFF.toInt()))
            }
            c.restore()
        }

        // ---- two knocks from inside
        for ((at, r) in listOf(CrackGuest.KNOCK1 to 10f, CrackGuest.KNOCK2 to 17f)) {
            val u = CrackGuest.knock(gt, at)
            if (u <= 0f) continue
            c.drawCircle(spot.x, spot.y, 3f + r * u, stroke(knockColor(material), 2.2f * (1f - u)))
        }

        // ---- the dark hole of the gap
        if (pose.hole > 0.01f) {
            c.save()
            c.translate(spot.x, spot.y)
            c.scale(pose.hole, pose.hole)
            c.drawPath(gap, fill(holeColor(material)))
            c.drawPath(gap, stroke(rimColor(material), 0.8f))
            c.restore()
        }

        // ---- the stitches round the crack
        val q = CrackGuest.orbitFree(o)
        for (i in 0 until CrackGuest.STITCHES) {
            val s = CrackGuest.stitch(q, i)
            if (s <= 0f) continue
            val a = -PI.toFloat() / 2f + CrackGuest.stitchAt(i) * 2f * PI.toFloat()
            c.save()
            c.translate(spot.ox + (CrackGuest.RX - 8f) * cos(a), spot.oy + (CrackGuest.RY - 7f) * sin(a))
            c.rotate(a * 180f / PI.toFloat())
            c.scale(s, s)
            stitch(c)
            c.restore()
        }

        // ---- him, through the gap until he is out
        if (pose.shown > 0f) {
            c.save()
            c.translate(spot.x, spot.y)
            c.scale(pose.clip, pose.clip)
            c.clipPath(gap)
            c.scale(1f / pose.clip, 1f / pose.clip)
            c.translate(-spot.x, -spot.y)
            ghost(c, pose, clock)
            c.restore()
        }

        // ---- a flash of ultraviolet where the crack was, once it is sewn
        val u = (o - CrackGuest.ORBIT1 + 0.05f) / 0.55f
        if (u in 0f..1f) {
            c.drawCircle(spot.x, spot.y, 18f * (1f - u), fill(0x33B03DFF))
            c.drawCircle(spot.x, spot.y, 6f + 40f * u, stroke(Ds.ACCENT, 3f * (1f - u)))
        }
    }

    fun growTime(material: Int) = when (material) { CrackModel.GLASS -> 0.22f; CrackModel.ICE -> 0.5f; else -> 0.25f }

    /** One stitch: an ultraviolet scanline across the seam, with a glow and a light line along it. */
    private fun stitch(c: Canvas) {
        c.drawRoundRect(-7f, -2.2f, 7f, 2.2f, 2.2f, 2.2f, fill(STITCH_GLOW))
        c.drawRoundRect(-5.5f, -1.1f, 5.5f, 1.1f, 1.1f, 1.1f, fill(Ds.ACCENT))
        c.drawRect(-4.5f, -0.75f, 4.5f, -0.3f, fill(STITCH_LIGHT))
    }

    private fun easeOut(t: Float) = 1f - (1f - t.coerceIn(0f, 1f)).let { it * it * it }

    private fun lines(c: Canvas, segs: List<CrackGeo.Seg>, color: Int, width: Float, dx: Float = 0f, dy: Float = 0f) {
        stroke(color, width)
        for (s in segs) c.drawLine(s.ax + dx, s.ay + dy, s.bx + dx, s.by + dy, paint)
    }

    /** One sector of the crack in the material's look (the same layers as CrackPicture draws a hit with). */
    private fun drawSector(c: Canvas, material: Int, spot: CrackGuest.Spot, s: CrackSectors, b: Int) {
        val segs = s.segs[b]
        when (material) {
            CrackModel.GLASS -> {
                for (f in s.facets[b]) c.drawPath(Path().apply { moveTo(f.pts[0], f.pts[1]); lineTo(f.pts[2], f.pts[3]); lineTo(f.pts[4], f.pts[5]); close() }, fill(if (f.blue) 0x129FB4FF else 0x14FFFFFF))
                lines(c, segs, 0x8C000000.toInt(), 1.5f, 0.9f, 1.1f)
                lines(c, segs.filter { !it.main }, 0xB3C9D2E0.toInt(), 0.7f)
                lines(c, segs.filter { it.main }, 0xEBEEF2F8.toInt(), 0.95f)
                lines(c, segs.filter { it.main && it.d1 < 7f }, 0xFFFFFFFF.toInt(), 1.6f, -0.3f, -0.3f)
                fill(0xE6FFFFFF.toInt())
                for (d in s.dust[b]) c.drawCircle(d[0], d[1], d[2], paint)
            }
            CrackModel.ICE -> {
                fill(0xD9FFFFFF.toInt())
                for (d in s.dust[b]) c.drawCircle(d[0], d[1], d[2], paint)
                lines(c, segs.filter { it.main }, 0xFF4F87B0.toInt(), 2.4f, 1f, 1.4f)
                lines(c, segs.filter { it.main }, 0xFFFFFFFF.toInt(), 1.3f)
                lines(c, segs.filter { !it.main }, 0xE6FFFFFF.toInt(), 0.8f)
            }
            else -> {
                lines(c, segs, 0xFF5B4E40.toInt(), 1.3f)
                if (!spot.own) {
                    // a vein the user made is gold already
                    lines(c, segs, 0xFF9C6E1E.toInt(), 3.2f, 0.5f, 0.7f)
                    lines(c, segs, 0xFFE2B04A.toInt(), 2.4f)
                    lines(c, segs, 0xFFFFF0BE.toInt(), 0.9f, -0.5f, -0.6f)
                }
            }
        }
    }

    /** Glitch: tail, body in four bands that scatter, eyes that look about and blink; a shadow when he is out. */
    fun ghost(c: Canvas, pose: CrackGuest.Pose, clock: Float) {
        val glitch = pose.glitch
        val gy = pose.y - abs(sin(clock * 9f)) * 3f * pose.joy
        c.save()
        c.translate(pose.x, gy)
        c.rotate(pose.tilt)
        if (pose.shadow > 0.01f) c.drawPath(shadowBody, fill(0x38000000, pose.shadow))
        for (k in 3 downTo 0) {
            val bx = sin(clock * 3.2f - k * 0.9f) * (UNIT * 0.1f * (k + 1)) + TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (UNIT * 0.7f) * glitch
            val y = BOTTOM + 0.12f * UNIT + k * 0.3f * UNIT
            val w = TAIL_W[k]
            c.drawRoundRect(bx - w / 2f + 0.5f, y + 0.6f, bx + w / 2f + 0.5f, y + TAIL_H + 0.6f, 1.1f, 1.1f, fill(SHADE))
            c.drawRoundRect(bx - w / 2f, y, bx + w / 2f, y + TAIL_H, 1.1f, 1.1f, fill(WHITE))
        }
        for (i in 0 until 4) {
            val j = sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch
            c.save()
            c.clipRect(-3f * UNIT, BANDS[i], 3f * UNIT, BANDS[i + 1])
            c.translate(j, 0f)
            c.clipPath(body)
            c.drawRect(-2f * UNIT, -2f * UNIT, 2f * UNIT, 2f * UNIT, fill(SHADE))
            c.drawPath(lit, fill(WHITE))
            fill(GROOVE)
            for (y in GROOVES) c.drawRect(-2f * UNIT, y, 2f * UNIT, y + 0.6f, paint)
            c.drawOval(SHINE[0], SHINE[1], SHINE[2], SHINE[3], fill(0xCCFFFFFF.toInt()))
            c.restore()
        }
        // eyes: dark capsules with a glint, looking about, a blink now and then; a small mouth
        val j2 = sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch + pose.look * UNIT * 0.14f
        val blink = if ((clock + 1f) % 3.9f < 0.14f) 0.15f else 1f
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f * blink
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f + j2
            c.drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f, fill(EYE))
            if (blink > 0.5f) c.drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f, fill(WHITE))
        }
        c.drawRoundRect(j2 - UNIT * 0.09f, TOP + UNIT * 1.4f, j2 + UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f, fill(EYE))
        c.restore()
    }
}
