package n7.fidgetwidgets.sick

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import n7.fidgetwidgets.engine.ScreenFx
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * "Seasick" throwing up over the whole screen ([ScreenFx]): the same three heaves as in the widget, but the gobs fly out
 * of the face's mouth at the viewer and splat all over the phone's glass, cling, slide down with drips, and dry off.
 * Drawn like [SickScene]'s splats (soft blobs added up and cut at a threshold, so they melt into one wet shape, then a
 * shadow, a gradient, a sheen and a glint), with the field worked out at a quarter of the screen's size.
 *
 * Everything is a formula of the time since the start, so a frame needs no memory of the one before.
 *
 * [spot]: the widget on the screen (pixels); [mouthX], [mouthY]: the mouth in the widget's 260 design units. [dose]: how
 * many gobs, 1 = as ever ([Doomscroll] throws more and more).
 */
class SickSplash(
    private val spot: Rect, private val mouthX: Float, private val mouthY: Float, seed: Int,
    private val ink: SickInk = SickInk.ALL[0], private val dose: Float = 1f,
) : ScreenFx.Scene {
    override val duration = 5.2f

    private class Lump(val dx: Float, val dy: Float, val r: Float)
    private class Gob(val go: Float, val flight: Float, val tx: Float, val ty: Float, val r: Float, val chunk: Boolean, val lumps: List<Lump>, val drips: List<FloatArray>)

    private val random = Random(seed)
    private var gobs: List<Gob>? = null
    private var unit = 1f

    /** The gobs, made once the screen's size is known: three heaves, each a burst over the whole glass. */
    private fun gobs(width: Int, height: Int): List<Gob> = gobs ?: run {
        unit = width / 260f
        val u = unit
        val list = ArrayList<Gob>()
        for (heave in 0 until HEAVES) {
            val count = ((9 - heave * 2 + random.nextInt(3)) * dose).toInt()
            repeat(count) { i ->
                // spread over the glass: a loose grid of the screen with a shake, so nowhere stays clean and nothing piles up
                val tx = (random.nextFloat() * 1.1f - 0.05f) * width
                val ty = (random.nextFloat() * 1.05f - 0.03f) * height
                val r = (5f + random.nextFloat() * 6f) * u * (1f - heave * 0.12f)
                val size = r * 2.4f
                val lumps = ArrayList<Lump>()
                lumps += Lump(0f, 0f, size)
                repeat(4 + random.nextInt(4)) {
                    val a = random.nextFloat() * 6.2832f
                    val d = size * (0.45f + random.nextFloat() * 0.5f)
                    lumps += Lump(cos(a) * d, sin(a) * d, size * (0.35f + random.nextFloat() * 0.35f))
                }
                repeat(5 + random.nextInt(6)) {
                    val a = random.nextFloat() * 6.2832f
                    val d = size * (1.3f + random.nextFloat() * 1.2f)
                    lumps += Lump(cos(a) * d, sin(a) * d, (1.2f + random.nextFloat() * 2.2f) * u)
                }
                val drips = ArrayList<FloatArray>()
                repeat(if (random.nextFloat() < 0.75f) 1 + random.nextInt(2) else 0) {
                    // where along the splat, how thick, how fast it creeps, and the phase of its fits and starts
                    drips += floatArrayOf((random.nextFloat() - 0.5f) * size * 1.2f, (2.2f + random.nextFloat() * 2.2f) * u, (4f + random.nextFloat() * 10f) * u, random.nextFloat() * 6f)
                }
                list += Gob(heave * HEAVE_GAP + i * 0.022f, 0.24f + random.nextFloat() * 0.26f, tx, ty, r, random.nextFloat() < 0.3f, lumps, drips)
            }
        }
        list.also { gobs = it }
    }

    private val mx get() = spot.exactCenterX() + (mouthX - Seasick.SIZE / 2f) * spot.width().coerceAtMost(spot.height()) / Seasick.SIZE
    private val my get() = spot.exactCenterY() + (mouthY - Seasick.SIZE / 2f) * spot.width().coerceAtMost(spot.height()) / Seasick.SIZE

    // ---- drawing
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val inside = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val threshold = Paint().apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 26f, -26f * 110f,
        )))
    }
    private val shadow = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0.5f, 0f,
        )))
    }
    /** One soft blob, drawn scaled for every lump (much cheaper than a gradient each). */
    private val blob: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(32f, 32f, 32f, intArrayOf(Color.WHITE, 0x90FFFFFF.toInt(), Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        Canvas(it).drawCircle(32f, 32f, 32f, p)
    }
    private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val smear = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    /** Where the finger wiped the glass: x, y, the time, the stroke's number. What had landed there before is gone. */
    private val wipes = ArrayList<FloatArray>()
    private var stroke = 0
    private val wipeR get() = 20f * unit

    override fun touch(x: Float, y: Float, action: Int, t: Float) {
        if (action == android.view.MotionEvent.ACTION_DOWN) stroke++
        if (action != android.view.MotionEvent.ACTION_DOWN && action != android.view.MotionEvent.ACTION_MOVE) return
        if (wipes.size > 1500) return           // a few seconds of wiping never need more; drawing stays cheap
        // dots close enough to make one clean band, even for a quick swipe
        val prev = wipes.lastOrNull()?.takeIf { it[3] == stroke.toFloat() }
        if (prev != null) {
            val d = kotlin.math.hypot(x - prev[0], y - prev[1])
            val n = (d / (wipeR * 0.4f)).toInt()
            for (i in 1..n) wipes += floatArrayOf(prev[0] + (x - prev[0]) * i / (n + 1), prev[1] + (y - prev[1]) * i / (n + 1), t, stroke.toFloat())
        }
        wipes += floatArrayOf(x, y, t, stroke.toFloat())
    }

    private var field: Bitmap? = null
    private var mask: Bitmap? = null
    private val dst = RectF()

    /** 1 while fresh, down to 0 as the glass dries ([DRY]..[duration]). */
    private fun life(t: Float) = (1f - (t - DRY) / (duration - DRY - 0.1f)).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }

    /** How far a splat [age] seconds old has slid down: it clings, then slides faster and faster. */
    private fun slide(age: Float): Float {
        val a = age - 1.2f
        if (a <= 0f) return 0f
        val ramp = 14f / 4f                   // seconds to reach full speed
        return unit * if (a < ramp) 2f * a * a else 2f * ramp * ramp + 14f * (a - ramp)
    }

    override fun draw(c: Canvas, t: Float, width: Int, height: Int) {
        val all = gobs(width, height)
        val life = life(t)
        val landed = all.filter { t >= it.go + it.flight }
        if (landed.isNotEmpty() && life > 0f) splats(c, t, width, height, landed, life)
        // in flight: shiny balls that grow as they come at the viewer, farthest first
        val flying = all.filter { t >= it.go && t < it.go + it.flight }.sortedBy { (t - it.go) / it.flight }
        for (g in flying) {
            val z = (t - g.go) / g.flight
            val x = mx + (g.tx - mx) * z
            val y = my + (g.ty - my) * z - sin(z * 3.1416f) * unit * 18f     // a little arc up out of the mouth
            val r = g.r * (0.3f + 2.75f * z * z)
            paint.shader = RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.35f, intArrayOf(ink.light, ink.top, ink.deep), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, paint)
            paint.shader = null
            if (g.chunk) { paint.color = ink.chunk; c.drawCircle(x + r * 0.2f, y + r * 0.15f, r * 0.35f, paint) }
            paint.color = GLINT
            dst.set(x - r * 0.62f, y - r * 0.62f, x - r * 0.2f, y - r * 0.35f); c.drawOval(dst, paint)
        }
    }

    private fun splats(c: Canvas, t: Float, width: Int, height: Int, landed: List<Gob>, life: Float) {
        val fw = width / SCALE; val fh = height / SCALE
        val f = field?.takeIf { it.width == fw && it.height == fh } ?: Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888).also { field = it }
        val m = mask?.takeIf { it.width == fw && it.height == fh } ?: Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888).also { mask = it }
        f.eraseColor(Color.TRANSPARENT)
        m.eraseColor(Color.TRANSPARENT)
        // 1. the field, a quarter of the size: soft blobs added up (each splat pops in a little bigger and settles)
        val fc = Canvas(f)
        fc.scale(1f / SCALE, 1f / SCALE)
        fun soft(x: Float, y: Float, r: Float) {
            if (r < 0.6f * unit) return
            val reach = r * 1.7f
            dst.set(x - reach, y - reach, x + reach, y + reach)
            fc.drawBitmap(blob, null, dst, add)
        }
        // in the order things happened: a splat adds to the field, a wipe clears what is there by then
        var w = 0
        fun wipeUntil(time: Float) {
            while (w < wipes.size && wipes[w][2] < time) { val p = wipes[w]; fc.drawCircle(p[0], p[1], wipeR, clear); w++ }
        }
        for (g in landed.sortedBy { it.go + it.flight }) {
            wipeUntil(g.go + g.flight)
            val age = t - g.go - g.flight
            val pop = 1f + 0.25f * (1f - (age / 0.18f).coerceIn(0f, 1f))
            val y0 = g.ty + slide(age)
            for (l in g.lumps) soft(g.tx + l.dx * pop, y0 + l.dy * pop, l.r * life * pop)
            for (d in g.drips) {
                // a run creeps in fits and starts: a thin trail with a heavier bead at its end
                val len = g.r * 1.4f + d[2] * (age + 0.25f * sin(age * 2.3f + d[3])).coerceAtLeast(0f)
                var y = y0
                while (y < y0 + len) { soft(g.tx + d[0], y, d[1] * life); y += 2.5f * unit }
                soft(g.tx + d[0], y0 + len, d[1] * 1.5f * life)
            }
        }
        wipeUntil(Float.MAX_VALUE)
        // 2. cut at the threshold: one wet shape
        Canvas(m).drawBitmap(f, 0f, 0f, threshold)
        val full = RectF(0f, 0f, width.toFloat(), height.toFloat())
        // 3. its shadow on the home screen behind the glass, a little down and right
        c.drawBitmap(m, null, RectF(2.6f * unit, 3.4f * unit, width + 2.6f * unit, height + 3.4f * unit), shadow)
        // 4. the liquid, lit from the top left, not quite opaque
        val layer = c.saveLayerAlpha(full, 236)
        c.drawBitmap(m, null, full, smooth)
        inside.color = Color.BLACK         // opaque: the gradient takes the paint's alpha (a glint's, left from the last frame, paled it)
        inside.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), ink.top, ink.deep, Shader.TileMode.CLAMP)
        c.drawRect(full, inside)
        inside.shader = null
        for (g in landed) {
            val age = t - g.go - g.flight
            val y0 = g.ty + slide(age)
            for ((i, l) in g.lumps.withIndex()) {
                val r = l.r * life
                if (r < 4f * unit) continue
                val x = g.tx + l.dx
                val y = y0 + l.dy
                if (g.chunk && i == 1) { inside.color = ink.chunk; c.drawCircle(x + r * 0.1f, y + r * 0.1f, r * 0.45f, inside) }
                inside.color = SHEEN
                c.drawCircle(x - r * 0.22f, y - r * 0.26f, r * 0.7f, inside)
                if (i == 0) {
                    inside.color = GLINT
                    dst.set(x - r * 0.58f, y - r * 0.6f, x - r * 0.18f, y - r * 0.36f); c.drawOval(dst, inside)
                }
            }
        }
        c.restoreToCount(layer)
        // 5. the wiped glass is not quite clean: a thin green smear along each stroke, with streaks, drying off
        var i = 0
        while (i < wipes.size) {
            val id = wipes[i][3]
            val path = android.graphics.Path()
            path.moveTo(wipes[i][0], wipes[i][1])
            var j = i + 1
            while (j < wipes.size && wipes[j][3] == id) { path.lineTo(wipes[j][0], wipes[j][1]); j++ }
            if (j - i == 1) path.lineTo(wipes[i][0] + 0.1f, wipes[i][1])
            val k = life * (1f - ((t - wipes[i][2]) / 2.5f).coerceIn(0f, 0.6f))
            smear.strokeWidth = wipeR * 1.7f
            smear.color = ((0x34 * k).toInt() shl 24) or (ink.top and 0xFFFFFF)
            c.drawPath(path, smear)
            smear.strokeWidth = unit * 1.2f
            smear.color = ((0x40 * k).toInt() shl 24) or 0xFFFFFF
            for (o in floatArrayOf(-0.55f, 0.1f, 0.6f)) { c.save(); c.translate(o * wipeR, o * wipeR * 0.3f); c.drawPath(path, smear); c.restore() }
            i = j
        }
    }

    companion object {
        const val HEAVES = 3
        /** The widget's heaves come every VOMIT_TIME / HEAVES seconds. */
        val HEAVE_GAP = Seasick.VOMIT_TIME / HEAVES
        /** When the glass starts to dry off. */
        const val DRY = 3.4f
        /** The field is worked out at 1 / SCALE of the screen. */
        const val SCALE = 4
        private const val SHEEN = 0x3CFFFFF0
        private const val GLINT = 0xE0FFFFFF.toInt()
    }
}
