package n7.fidgetwidgets.sick

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws [Seasick]: the dot face behind the glass, gobs flying out at the viewer, and the splats
 * they leave on the glass.
 *
 * Splats are a "metaball" surface: every lump is a soft blob, the blobs are added up and cut at
 * a threshold, so lumps, specks and drips melt into one wet shape. That shape casts a shadow on
 * the face behind it (it sits on the glass, in front), is filled with a gradient from a light
 * corner to a deep one, and gets a sheen and a glint on every lump, so it reads as thick liquid.
 */
class SickScene {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var field: Bitmap? = null
    private var mask: Bitmap? = null
    private val clip = Path()
    private val threshold = Paint().apply {
        // Alpha becomes 26 * a - 26 * 110: faint blob edges vanish, the rest is solid.
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 26f, -26f * 110f,
        )))
    }
    private val shadow = Paint().apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0.55f, 0f,
        )))
    }
    private val add = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val inside = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }

    /** Draws a frame into [c], which is [width] x [height] pixels. */
    fun draw(c: Canvas, width: Int, height: Int, sim: Seasick) {
        val s = minOf(width, height) / Seasick.SIZE
        // A splat hitting the glass shakes the whole picture for a moment.
        val shakeX = sim.jolt * sin(sim.time * 95f) * 3.5f * s
        val shakeY = sim.jolt * cos(sim.time * 81f) * 2.5f * s
        val ox = (width - s * Seasick.SIZE) / 2f + shakeX
        val oy = (height - s * Seasick.SIZE) / 2f + shakeY
        val corner = minOf(width, height) * 0.17f
        c.save()
        clip.reset()
        clip.addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), corner, corner, Path.Direction.CW)
        c.clipPath(clip)
        c.drawColor(COLOR_BG)
        c.save()
        c.translate(ox, oy)
        c.scale(s, s)
        drawFace(c, sim)
        c.restore()
        if (sim.stains.isNotEmpty()) drawSplats(c, width, height, s, ox, oy, sim)
        if (sim.gobs.isNotEmpty()) {
            c.save()
            c.translate(ox, oy)
            c.scale(s, s)
            drawGobs(c, sim)
            c.restore()
        }
        c.restore()
    }

    fun render(size: Int, sim: Seasick): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), size, size, sim)
        return bmp
    }

    private fun drawFace(c: Canvas, sim: Seasick) {
        val g = sim.grid()
        paint.style = Paint.Style.FILL
        paint.shader = null
        for (i in g.indices) {
            val code = g[i]
            if (code == 0) continue
            paint.color = DOT_COLORS[code]
            c.drawCircle(Seasick.cell((i % Seasick.N).toFloat()), Seasick.cell((i / Seasick.N).toFloat()), if (code == 4) 1.6f else 3.7f, paint)
        }
    }

    /** Gobs in flight: shiny balls that grow as they come at the viewer. */
    private fun drawGobs(c: Canvas, sim: Seasick) {
        // Farthest first, so the nearer ones cover them.
        for (g in sim.gobs.sortedBy { it.z }) {
            val r = g.radius
            val x = g.x
            val y = g.y
            paint.shader = RadialGradient(
                x - r * 0.35f, y - r * 0.4f, r * 1.35f,
                intArrayOf(COLOR_LIGHT, COLOR_TOP, COLOR_DEEP), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawCircle(x, y, r, paint)
            paint.shader = null
            if (g.chunk) {
                paint.color = COLOR_CHUNK
                c.drawCircle(x + r * 0.2f, y + r * 0.15f, r * 0.35f, paint)
            }
            paint.color = COLOR_GLINT
            c.drawOval(RectF(x - r * 0.62f, y - r * 0.62f, x - r * 0.2f, y - r * 0.35f), paint)
        }
    }

    private fun drawSplats(c: Canvas, width: Int, height: Int, s: Float, ox: Float, oy: Float, sim: Seasick) {
        val f = field?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { field = it }
        val m = mask?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { mask = it }
        f.eraseColor(Color.TRANSPARENT)
        m.eraseColor(Color.TRANSPARENT)

        // 1. The field: soft blobs added up. Drying splats shrink.
        val fc = Canvas(f)
        fc.translate(ox, oy)
        fc.scale(s, s)
        fun blob(x: Float, y: Float, r: Float) {
            if (r < 0.6f) return
            val reach = r * 1.7f
            add.shader = RadialGradient(x, y, reach, intArrayOf(Color.WHITE, 0x90FFFFFF.toInt(), Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            fc.drawCircle(x, y, reach, add)
        }
        for (st in sim.stains) {
            val k = ease(st.life)
            for (b in st.blobs) blob(st.x + b.dx, st.y + b.dy, b.r * k)
        }
        for (d in sim.drips) {
            val k = ease(d.stain.life)
            val x = d.stain.x + d.dx
            var y = d.stain.y
            val end = d.stain.y + d.length
            // A run is a thin trail with a heavier bead at its end.
            while (y < end) {
                blob(x, y, d.width * k)
                y += 2.5f
            }
            blob(x, end, d.width * 1.5f * k)
        }
        add.shader = null

        // 2. Cut at the threshold: one wet shape.
        Canvas(m).drawBitmap(f, 0f, 0f, threshold)

        // 3. Its shadow on the face behind the glass, a little down and right.
        c.drawBitmap(m, 2.6f * s, 3.4f * s, shadow)

        // 4. The liquid itself, lit from the top left.
        // Not quite opaque: the face still shows faintly through the muck.
        val layer = c.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), 232)
        c.drawBitmap(m, 0f, 0f, null)
        c.translate(ox, oy)
        c.scale(s, s)
        inside.shader = LinearGradient(40f, 30f, 220f, 250f, COLOR_TOP, COLOR_DEEP, Shader.TileMode.CLAMP)
        c.drawRect(-20f, -20f, Seasick.SIZE + 20f, Seasick.SIZE + 40f, inside)
        inside.shader = null
        for (st in sim.stains) {
            val k = ease(st.life)
            for ((i, b) in st.blobs.withIndex()) {
                val r = b.r * k
                if (r < 4f) continue
                val x = st.x + b.dx
                val y = st.y + b.dy
                if (st.chunk && i == 1) {
                    inside.color = COLOR_CHUNK
                    c.drawCircle(x + r * 0.1f, y + r * 0.1f, r * 0.45f, inside)
                }
                // Every lump is a little dome: a soft sheen and a sharp glint towards the light.
                inside.color = COLOR_SHEEN
                c.drawCircle(x - r * 0.22f, y - r * 0.26f, r * 0.7f, inside)
                // Only the main lump of a splat gets the sharp glint: more of them reads as foam.
                if (i == 0) {
                    inside.color = COLOR_GLINT
                    c.drawOval(RectF(x - r * 0.58f, y - r * 0.6f, x - r * 0.18f, y - r * 0.36f), inside)
                }
            }
        }
        for (d in sim.drips) {
            val k = ease(d.stain.life)
            val x = d.stain.x + d.dx
            val end = d.stain.y + d.length
            inside.color = COLOR_GLINT
            c.drawCircle(x - d.width * 0.5f * k, end - d.width * 0.6f * k, d.width * 0.45f * k, inside)
        }
        c.restoreToCount(layer)
    }

    private fun ease(life: Float) = life.coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }

    companion object {
        private const val COLOR_BG = 0xFF141416.toInt()
        private val DOT_COLORS = intArrayOf(0, 0xFFF4F4F5.toInt(), 0xFF6E6E77.toInt(), 0xFFB03DFF.toInt(), 0xFF2A2A30.toInt())
        private const val COLOR_LIGHT = 0xFFF2FFC2.toInt()
        private const val COLOR_TOP = 0xFFB9D85A.toInt()
        private const val COLOR_DEEP = 0xFF55801A.toInt()
        private const val COLOR_SHEEN = 0x3CFFFFF0
        private const val COLOR_GLINT = 0xE0FFFFFF.toInt()
        private const val COLOR_CHUNK = 0x80A06E1A.toInt()
    }
}
