package n7.fidgetwidgets.crack

import android.graphics.Paint
import android.graphics.Path
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.crack.CrackGeo.C
import n7.fidgetwidgets.crack.CrackGuest.UNIT
import n7.fidgetwidgets.crack.CrackGuestArt.BANDS
import n7.fidgetwidgets.crack.CrackGuestArt.BOTTOM
import n7.fidgetwidgets.crack.CrackGuestArt.TOP
import n7.fidgetwidgets.ui.Ds
import kotlin.math.PI

/**
 * Glitch's visit in the home-screen document: the same keys as [CrackGuestArt] draws, as formulas of the visit's time.
 * The visit's time is the clock since the document's first frames (slot g0) plus how far into the visit the document
 * was made, so a document sent again mid-visit carries on; when he comes out is a memory slot a tap near him moves
 * forward (see the formulas in [CrackScene]). Nothing here is remembered: it is all worked out from those slots.
 */
object CrackGuestDoc {
    /** The path data of the visit: him, the gap, and the crack he sews in sectors, layer by layer. */
    class Ids(private val c: RemoteComposeContextAndroid, material: Int, val spot: CrackGuest.Spot) {
        private fun add(p: Path) = c.mRemoteWriter.addPathData(p)
        val body = add(CrackGuestArt.bodyPath())
        val lit = add(CrackGuestArt.bodyPath(-1f, -1.2f))
        val shadow = add(CrackGuestArt.bodyPath(2.5f, 3.5f))
        val gap = add(CrackGuestArt.gapPath())
        val plate = add(Path().apply { addCircle(C, C, 108f, Path.Direction.CW) })
        val layers = layers(material, spot.own)
        /** [sector][layer]: a path id, or -1 where the sector has nothing of that layer. */
        val sectors: Array<IntArray>

        init {
            val s = CrackSectors(CrackGuest.crack(material, spot))
            sectors = Array(CrackGuest.SECTORS) { b -> IntArray(layers.size) { l -> layers[l].path(s, b)?.let { add(it) } ?: -1 } }
        }
    }

    /** One layer of the crack's look: filled or stroked, its colour, and its path in a sector (null: nothing there). */
    class Layer(val fill: Boolean, val color: Int, val width: Float, val path: (CrackSectors, Int) -> Path?)

    private fun lines(s: CrackSectors, b: Int, dx: Float = 0f, dy: Float = 0f, pick: (CrackGeo.Seg) -> Boolean = { true }): Path? {
        val segs = s.segs[b].filter(pick)
        if (segs.isEmpty()) return null
        return Path().apply { for (g in segs) { moveTo(g.ax + dx, g.ay + dy); lineTo(g.bx + dx, g.by + dy) } }
    }
    private fun facets(s: CrackSectors, b: Int, blue: Boolean): Path? {
        val fs = s.facets[b].filter { it.blue == blue }
        if (fs.isEmpty()) return null
        return Path().apply { for (f in fs) { moveTo(f.pts[0], f.pts[1]); lineTo(f.pts[2], f.pts[3]); lineTo(f.pts[4], f.pts[5]); close() } }
    }
    private fun dust(s: CrackSectors, b: Int, center: Float = 0f): Path? {
        val ds = s.dust[b]
        if (ds.isEmpty() && (center == 0f || b != CrackGuest.SECTORS - 1)) return null
        return Path().apply {
            for (d in ds) addCircle(d[0], d[1], d[2], Path.Direction.CW)
            if (center > 0f && b == CrackGuest.SECTORS - 1) addCircle(0f, 0f, center, Path.Direction.CW)
        }
    }

    /** The same layers as CrackPicture draws a hit with in each material. */
    fun layers(material: Int, own: Boolean): List<Layer> = when (material) {
        CrackModel.GLASS -> listOf(
            Layer(true, 0x14FFFFFF, 0f) { s, b -> facets(s, b, false) },
            Layer(true, 0x129FB4FF, 0f) { s, b -> facets(s, b, true) },
            Layer(false, 0x8C000000.toInt(), 1.5f) { s, b -> lines(s, b, 0.9f, 1.1f) },
            Layer(false, 0xB3C9D2E0.toInt(), 0.7f) { s, b -> lines(s, b) { !it.main } },
            Layer(false, 0xEBEEF2F8.toInt(), 0.95f) { s, b -> lines(s, b) { it.main } },
            Layer(false, 0xFFFFFFFF.toInt(), 1.6f) { s, b -> lines(s, b, -0.3f, -0.3f) { it.main && it.d1 < 7f } },
            Layer(true, 0xE6FFFFFF.toInt(), 0f) { s, b -> dust(s, b) },
        )
        CrackModel.ICE -> listOf(
            Layer(true, 0xD9FFFFFF.toInt(), 0f) { s, b -> dust(s, b, center = 3.5f) },
            Layer(false, 0xFF4F87B0.toInt(), 2.4f) { s, b -> lines(s, b, 1f, 1.4f) { it.main } },
            Layer(false, 0xFFFFFFFF.toInt(), 1.3f) { s, b -> lines(s, b) { it.main } },
            Layer(false, 0xE6FFFFFF.toInt(), 0.8f) { s, b -> lines(s, b) { !it.main } },
        )
        else -> listOf(Layer(false, 0xFF5B4E40.toInt(), 1.3f) { s, b -> lines(s, b) }) + (if (own) emptyList() else listOf(
            // a vein the user made is gold already
            Layer(false, 0xFF9C6E1E.toInt(), 3.2f) { s, b -> lines(s, b, 0.5f, 0.7f) },
            Layer(false, 0xFFE2B04A.toInt(), 2.4f) { s, b -> lines(s, b) },
            Layer(false, 0xFFFFF0BE.toInt(), 0.9f) { s, b -> lines(s, b, -0.5f, -0.6f) },
        ))
    }

    private fun fill(c: RemoteComposeContextAndroid, color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()
    private fun stroke(c: RemoteComposeContextAndroid, color: Int, width: Float) = c.painter.setColor(color).setStyle(Paint.Style.STROKE).setStrokeWidth(width).commit()

    private fun smooth(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = rf(x.toFloat())
        rf((t * t * (t * -2f + 3f)).toFloat())
    }

    /** A [CrackGuest.Track] at time [t], as formulas (short sums: a formula holds only so many items). */
    private fun track(c: RemoteComposeContextAndroid, t: RFloat, track: CrackGuest.Track): RFloat = with(c) {
        val pts = track.pts
        val terms = (1 until pts.size).filter { pts[it].second != pts[it - 1].second }.map { i ->
            val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
            rf((smooth(c, clamp(0f, 1f, (t - a) / (b - a))) * (vb - va)).toFloat())
        }
        var acc: RFloat? = null
        terms.chunked(5).forEach { chunk ->
            var part: RFloat = chunk[0]
            for (i in 1 until chunk.size) part = part + chunk[i]
            val stored = rf(part.toFloat())
            acc = if (acc == null) stored else rf((acc!! + stored).toFloat())
        }
        rf(((acc ?: rf(0f)) + pts[0].second).toFloat())
    }

    /** 1 while [t] is in [a, b), else 0. */
    private fun window(c: RemoteComposeContextAndroid, t: RFloat, a: Float, b: Float): RFloat = with(c) {
        rf((clamp(0f, 1f, (t - a) * 1000f) * clamp(0f, 1f, (t * -1f + b) * 1000f)).toFloat())
    }

    /**
     * The visit, drawn in card units on top of the material: [clock] as the stored moments count it, [broken] the moment
     * of a break or an egg (he leaves if it came after the visit began), [warm] frames since the document started.
     */
    fun draw(
        c: RemoteComposeContextAndroid, state: FloatArray, gs: CrackScene.GuestSlots, material: Int, g: CrackScene.Guest, ids: Ids,
        clock: RFloat, broken: RFloat, warm: RFloat,
    ) = with(c) {
        val G = CrackGuest
        val spot = g.spot
        val g0 = rf(state[gs.g0])
        val gt = rf((clock - g0 + g.at).toFloat())
        val o = rf((gt - G.out(g.outAt) + rf(state[gs.outK])).toFloat())
        // nothing on the first frames (the visit's start is not in yet) or after a break or an egg
        val live = rf((clamp(0f, 1f, (warm - 2.5f) * 1000f) * (clamp(0f, 1f, (broken - g0) * 1000f) * -1f + 1f)).toFloat())
        val p = rf(clamp(0f, 1f, (o - G.ORBIT0) / (G.ORBIT1 - G.ORBIT0)).toFloat())
        val q = rf(((o - G.ORBIT0) / (G.ORBIT1 - G.ORBIT0)).toFloat())

        // ---- the crack he sews, closing sector by sector behind him
        val grow = if (spot.own) {
            val u = rf(clamp(0f, 1f, (gt - G.KNOCK2) / CrackGuestArt.growTime(material)).toFloat())
            rf(((pow(u * -1f + 1f, 3f) * -1f + 1f) * live).toFloat())
        } else live
        save()
        if (material == CrackModel.PLATE) addClipPath(ids.plate)
        translate(spot.x, spot.y)
        for (b in 0 until G.SECTORS) {
            if (ids.sectors[b].all { it < 0 }) continue
            val k = rf((grow * (clamp(0f, 1f, (p * G.SECTORS.toFloat() - (b + 0.2f)) / 0.8f) * -1f + 1f)).toFloat())
            save()
            scale(k.toFloat(), k.toFloat())
            ids.layers.forEachIndexed { l, layer ->
                val id = ids.sectors[b][l]
                if (id < 0) return@forEachIndexed
                if (layer.fill) fill(c, layer.color) else stroke(c, layer.color, layer.width)
                drawPath(id)
            }
            restore()
        }
        restore()

        // ---- two knocks from inside: a ring grows from the crack's point
        for ((at, r) in listOf(G.KNOCK1 to 10f, G.KNOCK2 to 17f)) {
            val u = rf(clamp(0f, 1f, (gt - at) / 0.4f).toFloat())
            val radius = rf(((u * r + 3f) * window(c, gt, at, at + 0.4f) * live).toFloat())
            stroke(c, CrackGuestArt.knockColor(material), 1.4f)
            drawCircle(spot.x, spot.y, radius.toFloat())
        }

        // ---- the gap: a dark hole he looks out of; it closes behind him as he squeezes out
        val rise = track(c, o, G.RISE)
        val hole = rf((smooth(c, clamp(0f, 1f, (gt - G.KNOCK2) / 0.3f)) * (rise * -1f + 1f) * live).toFloat())
        save()
        translate(spot.x, spot.y)
        scale(hole.toFloat(), hole.toFloat())
        fill(c, CrackGuestArt.holeColor(material)); drawPath(ids.gap)
        stroke(c, CrackGuestArt.rimColor(material), 0.8f); drawPath(ids.gap)
        restore()

        // ---- ultraviolet scanline stitches round the crack, each fading a moment after he passed
        for (i in 0 until G.STITCHES) {
            val at = G.stitchAt(i)
            val s = rf((clamp(0f, 1f, (q - at) * 1000f) * clamp(0f, 1f, (q - at) / -G.STITCH_LIFE + 1f) * live).toFloat())
            val a = -PI.toFloat() / 2f + at * 2f * PI.toFloat()
            save()
            translate(spot.ox + (G.RX - 8f) * kotlin.math.cos(a), spot.oy + (G.RY - 7f) * kotlin.math.sin(a))
            rotate(a * 180f / PI.toFloat(), 0f, 0f)
            scale(s.toFloat(), s.toFloat())
            fill(c, CrackGuestArt.STITCH_GLOW); drawRoundRect(-7f, -2.2f, 7f, 2.2f, 2.2f, 2.2f)
            fill(c, Ds.ACCENT); drawRoundRect(-5.5f, -1.1f, 5.5f, 1.1f, 1.1f, 1.1f)
            fill(c, CrackGuestArt.STITCH_LIGHT); drawRect(-4.5f, -0.75f, 4.5f, -0.3f)
            restore()
        }

        // ---- him: seen through the gap until he is out
        val appear = smooth(c, clamp(0f, 1f, (gt - (G.PEEK0 - 0.45f)) / 0.45f))
        val ang = rf((p * (2f * PI.toFloat()) - PI.toFloat() / 2f).toFloat())
        val ca = rf(cos(ang).toFloat())
        val sa = rf(sin(ang).toFloat())
        val leave = track(c, o, G.LEAVE)
        val joy = track(c, o, G.JOY)
        val x = rf((rise * (spot.ox - spot.x) + spot.x + ca * G.RX + leave * (spot.dir * 230f)).toFloat())
        val y0 = rf(((appear * -1f + 1f) * 16f + rise * (spot.oy - G.RY - spot.y - 2f) + (spot.y + 2f) + sa * G.RY + G.RY).toFloat())
        val y = rf((y0 + sin(clock * 2.2f) * (rise * 0.8f + 0.8f) - leave * 160f - abs(sin(clock * 9f)) * 3f * joy).toFloat())
        val look = rf((sin(clock * 1.3f) * (rise * -1f + 1f) - ca * 0.9f).toFloat())
        val glitch = rf((track(c, o, G.GLITCH) + track(c, gt, G.APPEAR_GLITCH)).toFloat())
        val tilt = track(c, o, G.TILT)
        val shown = rf((clamp(0f, 1f, (gt - (G.PEEK0 - 0.5f)) * 1000f) * live).toFloat())
        val clip = rf((rise * 6f + 1f + clamp(0f, 1f, (o - G.SQUEEZE1) * 1000f) * 60f).toFloat())
        save()
        translate(spot.x, spot.y)
        scale(clip.toFloat(), clip.toFloat())
        addClipPath(ids.gap)
        val inv = rf(pow(clip, -1f).toFloat())
        scale(inv.toFloat(), inv.toFloat())
        translate(-spot.x, -spot.y)
        translate(x.toFloat(), y.toFloat())
        scale(shown.toFloat(), shown.toFloat())
        rotate(tilt.toFloat(), 0f, 0f)
        ghost(c, ids, clock, glitch, look, rise)
        restore()

        // ---- a flash of ultraviolet where the crack was, once it is sewn
        val u = rf(clamp(0f, 1f, (o - (G.ORBIT1 - 0.05f)) / 0.55f).toFloat())
        val on = rf((window(c, o, G.ORBIT1 - 0.05f, G.ORBIT1 + 0.5f) * live).toFloat())
        fill(c, 0x33B03DFF)
        drawCircle(spot.x, spot.y, ((u * -1f + 1f) * 18f * on).toFloat())
        stroke(c, Ds.ACCENT, 2f)
        drawCircle(spot.x, spot.y, ((u * 40f + 6f) * on).toFloat())
    }

    /** Glitch at (0, 0): shadow, tail, four bands that scatter by [glitch], eyes turned by [look] that blink. */
    private fun ghost(c: RemoteComposeContextAndroid, ids: Ids, clock: RFloat, glitch: RFloat, look: RFloat, shadow: RFloat) = with(c) {
        save()
        scale(shadow.toFloat(), shadow.toFloat(), 0f, 0f)
        fill(c, 0x38000000); drawPath(ids.shadow)
        restore()
        for (k in 3 downTo 0) {
            val bx = rf((sin(clock * 3.2f - k * 0.9f) * (UNIT * 0.1f * (k + 1)) + CrackGuestArt.TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (UNIT * 0.7f) * glitch).toFloat())
            val y = BOTTOM + 0.12f * UNIT + k * 0.3f * UNIT
            val w = CrackGuestArt.TAIL_W[k]
            val h = CrackGuestArt.TAIL_H
            save()
            translate(bx.toFloat(), 0f)
            fill(c, CrackGuestArt.SHADE); drawRoundRect(-w / 2f + 0.5f, y + 0.6f, w / 2f + 0.5f, y + h + 0.6f, 1.1f, 1.1f)
            fill(c, CrackGuestArt.WHITE); drawRoundRect(-w / 2f, y, w / 2f, y + h, 1.1f, 1.1f)
            restore()
        }
        for (i in 0 until 4) {
            save()
            clipRect(-3f * UNIT, BANDS[i], 3f * UNIT, BANDS[i + 1])
            translate((sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch).toFloat(), 0f)
            addClipPath(ids.body)
            fill(c, CrackGuestArt.SHADE); drawRect(-2f * UNIT, -2f * UNIT, 2f * UNIT, 2f * UNIT)
            fill(c, CrackGuestArt.WHITE); drawPath(ids.lit)
            fill(c, CrackGuestArt.GROOVE)
            for (gy in CrackGuestArt.GROOVES) drawRect(-2f * UNIT, gy, 2f * UNIT, gy + 0.6f)
            val sh = CrackGuestArt.SHINE
            fill(c, 0xCCFFFFFF.toInt()); drawOval(sh[0], sh[1], sh[2], sh[3])
            restore()
        }
        // eyes: dark capsules with a glint, looking about, a blink now and then; a small mouth
        save()
        translate((sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch + look * (UNIT * 0.14f)).toFloat(), 0f)
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f
        val open = rf((clamp(0f, 1f, ((clock + 1f) % 3.9f - 0.14f) * 1000f) * 0.85f + 0.15f).toFloat())
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f
            save()
            scale(1f, open.toFloat(), ex, ey)
            fill(c, CrackGuestArt.EYE); drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f)
            fill(c, CrackGuestArt.WHITE); drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f)
            restore()
        }
        fill(c, CrackGuestArt.EYE); drawRoundRect(-UNIT * 0.09f, TOP + UNIT * 1.4f, UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f)
        restore()
    }
}
