package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Log
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ghost.GhostWideDef
import n7.fidgetwidgets.ghost.Ghosts
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.k
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Design board only (`AdventCheck --es guest ghostvomit3`): three more looks for Glitch's sick, over his real wide widget:
 * A his own glowing scan lines pour out like his tail, stack up and get sucked back in; B glossy RGB goo, drops with a
 * shadow, a soft light and a sharp glint, the colours slipping apart; C he throws up the time: the clock's digits tumble out,
 * bounce and fly back. files/ghost_vomit_mock2.png.
 */
object GhostVomitMock2 {
    private const val W = 520
    private const val H = 260
    private const val GX = 260f
    private const val GY = 52f
    private val MX = GX + 4f
    private val MY = GY + GhostArt.U * 1.4f
    private const val FLOOR = 240f

    fun run(context: Context) {
        val was = Visits.away(context)
        Visits.pretend(context, ""); Visits.anywhere = true
        val ink = try { GhostWideDef.ink(context) } finally { Visits.pretend(context, was); Visits.anywhere = false }
        val bare = GhostWideDef.samples(context).first().second.copyOf().also { e -> e[1] = -900f; for (kk in 0 until 4) e[3 + kk] = -900f }
        val back = InkWidgets.picture(ink, bare, W.toFloat(), H.toFloat(), 1f)
        val look = GhostArt.look(Ghosts.style(context))
        val slices = look.slices[0].map { it.bmp }

        val rows = listOf(
            "A. своими строчками" to listOf(0.5f, 1.3f, 2.2f, 3.0f),
            "B. глянцевая RGB-жижа" to listOf(0.6f, 1.1f, 1.8f, 3.0f),
            "C. выблёвывает время" to listOf(1.1f, 2.0f, 2.8f, 3.25f),
        )
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 18f }
        val gap = 8; val lh = 26
        val sheet = Bitmap.createBitmap(4 * (W + gap), 3 * (H + lh + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF2A2A2E.toInt())
        rows.forEachIndexed { r, (name, times) ->
            times.forEachIndexed { ci, t ->
                val b = back.copy(Bitmap.Config.ARGB_8888, true)
                val c = Canvas(b)
                when (r) {
                    0 -> lines(context, c, slices, t)
                    1 -> goo(context, c, t)
                    else -> time(context, c, t)
                }
                val x = ci * (W + gap); val y = r * (H + lh + gap)
                cv.drawBitmap(b, x.toFloat(), (y + lh).toFloat(), null)
                cv.drawText("$name, %.1f с".format(t), x + 4f, y + 19f, text)
            }
        }
        val out = File(context.getExternalFilesDir(null), "ghost_vomit_mock2.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("AdventCheck", "ghost vomit mock2: ${out.absolutePath}")
    }

    private fun ghost(context: Context, c: Canvas, t: Float, squash: Float = 1f, dx: Float = 0f) {
        val ink = Ink().apply { miniGhost(context, k(80f), k(10f), 1f, k(1.3f + t), k(0f)) }
        val g = InkWidgets.picture(ink, FloatArray(4), 160f, 170f, 1f)
        c.save(); c.translate(GX - 80f + dx, GY - 10f); c.scale(1f / squash, squash, 80f, 160f)
        c.drawBitmap(g, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG)); c.restore()
    }

    private fun heave(t: Float) = 1f - bump(t, 0.2f, 0.45f, 0.55f, 0.75f) * 0.12f + bump(t, 0.75f, 0.85f, 2.2f, 2.5f) * 0.05f
    private fun bump(t: Float, a: Float, b: Float, c: Float, d: Float): Float {
        fun sm(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        return sm((t - a) / (b - a)) * (1f - sm((t - c) / (d - c)))
    }

    /** A: his own scan lines pour out in a wavy ribbon, stack on the floor, then get sucked back up into him. */
    private fun lines(context: Context, c: Canvas, slices: List<Bitmap>, t: Float) {
        val suck = ((t - 2.6f) / 0.8f).coerceIn(0f, 1f)
        ghost(context, c, t, heave(t))
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        val n = 16
        for (i in 0 until n) {
            val launch = 0.75f + i * 0.07f
            val q = ((t - launch) / 0.55f).coerceIn(0f, 1f)
            if (t < launch) continue
            // flying: an arc out of the mouth down to the stack; landed: one bar of the stack, a little askew
            val sx = MX + 95f + (i % 3) * 4f; val sy = FLOOR - 6f - i * 8f
            var x = MX + (sx - MX) * q + sin(q * 3.1f + i) * 14f * (1f - q)
            var y = MY + 6f + (sy - MY) * q - sin(q * Math.PI).toFloat() * 24f
            var a = (sin(i * 1.3f) * 4f) * q + (1f - q) * 25f * sin(t * 6f + i)
            // sucked back: up along the arc into the mouth, the top bars first
            val sq = ((suck * 1.6f) - (n - 1 - i) / n.toFloat() * 0.6f).coerceIn(0f, 1f)
            x += (MX - x) * sq; y += (MY + 4f - y) * sq; a *= (1f - sq)
            val s = slices[i % slices.size]
            val w = 104f * (1f - sq * 0.7f); val h = s.height * w / s.width * 1.3f
            c.save(); c.translate(x, y); c.rotate(a)
            p.alpha = (255 * (1f - sq * 0.6f)).toInt()
            c.drawBitmap(s, null, RectF(-w / 2, -h / 2, w / 2, h / 2), p)
            c.restore()
        }
        if (t > 3.1f) say(c, "…фух, всё назад", GX - 10f, GY - 6f)
        else if (t < 0.6f) say(c, "ой…", GX - 10f, GY - 6f)
    }

    /** B: glossy goo in his colours, the colours slipping apart; drops grow as they fall and splat into glossy puddles. */
    private fun goo(context: Context, c: Canvas, t: Float) {
        ghost(context, c, t, heave(t))
        val cols = intArrayOf(0xFFB03DFF.toInt(), 0xFF57E3FF.toInt(), 0xFFFF3DBE.toInt())
        // the stream: a thick glossy ribbon of drops
        for (i in 0 until 14) {
            val launch = 0.75f + i * 0.06f
            if (t < launch) continue
            val q = ((t - launch) / 0.6f).coerceIn(0f, 1f)
            if (q >= 1f) continue
            val x = MX + 10f + q * 120f
            val y = MY + 4f - sin(q * Math.PI).toFloat() * 26f + q * q * (FLOOR - 14f - MY)
            drop(c, x, y, 11f + q * 9f, cols[i % 3])
        }
        // the puddle: glossy blobs that land and spread
        val landed = ((t - 1.3f) / 0.8f).coerceIn(0f, 1f)
        val fade = ((t - 3.3f) / 0.6f).coerceIn(0f, 1f)
        if (landed > 0f) for (j in 0 until 7) {
            val r = (18f + (j * 7 % 14)) * landed * (1f - fade)
            if (r < 1f) continue
            puddle(c, MX + 70f + j * 24f + sin(j * 2f) * 6f, FLOOR - 6f - (j % 2) * 4f, r * 1.7f, r * 0.55f, cols[j % 3])
        }
        if (t > 2.8f) say(c, "это от соседа…", GX - 10f, GY - 6f) else if (t < 0.6f) say(c, "ой…", GX - 10f, GY - 6f)
    }

    private fun drop(c: Canvas, x: Float, y: Float, r: Float, col: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // the colours slipping apart (his glitch), the shadow, the body, a soft light, a sharp glint
        p.color = 0x55FF3D5A; c.drawCircle(x - 2.5f, y, r, p)
        p.color = 0x5557E3FF; c.drawCircle(x + 2.5f, y, r, p)
        p.color = 0x55000000; c.drawCircle(x + r * 0.25f, y + r * 0.35f, r, p)
        p.shader = RadialGradient(x - r * 0.3f, y - r * 0.3f, r * 1.3f, lighten(col), col, Shader.TileMode.CLAMP); c.drawCircle(x, y, r, p); p.shader = null
        p.color = 0x66FFFFFF; c.drawCircle(x - r * 0.25f, y - r * 0.3f, r * 0.45f, p)
        p.color = Color.WHITE; c.drawCircle(x - r * 0.38f, y - r * 0.42f, r * 0.16f, p)
    }

    private fun puddle(c: Canvas, x: Float, y: Float, rx: Float, ry: Float, col: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0x55000000; c.drawOval(RectF(x - rx + 2, y - ry + 3, x + rx + 2, y + ry + 3), p)
        p.shader = LinearGradient(0f, y - ry, 0f, y + ry, lighten(col), col, Shader.TileMode.CLAMP); c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), p); p.shader = null
        p.color = 0x88FFFFFF.toInt(); c.drawOval(RectF(x - rx * 0.6f, y - ry * 0.7f, x - rx * 0.05f, y - ry * 0.25f), p)
        p.color = Color.WHITE; c.drawCircle(x - rx * 0.45f, y - ry * 0.45f, ry * 0.18f + 0.8f, p)
    }

    private fun lighten(col: Int) = Color.rgb((Color.red(col) + 255) / 2, (Color.green(col) + 255) / 2, (Color.blue(col) + 255) / 2)

    /** C: the clock's digits fall out of him, tumble and bounce on the floor, then fly back up onto the dial. */
    private fun time(context: Context, c: Canvas, t: Float) {
        ghost(context, c, t, heave(t))
        val digits = listOf("1", "0", ":", "0", "9")   // the time on his clock in the picture
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER }
        val back = ((t - 2.4f) / 0.9f).coerceIn(0f, 1f)
        digits.forEachIndexed { i, d ->
            val launch = 0.8f + i * 0.13f
            if (t < launch) return@forEachIndexed
            val q = ((t - launch) / 0.7f).coerceIn(0f, 1f)
            // out of the mouth, a high arc to its spot on the floor, a bounce, a lying tilt
            val fx = MX + 50f + i * 40f; val fy = FLOOR - 6f
            var x = MX + (fx - MX) * q
            val bounce = if (q >= 1f) kotlin.math.abs(sin((t - launch - 0.7f) * 9f)) * 14f * kotlin.math.exp(-(t - launch - 0.7f) * 3f) else 0f
            var y = MY + (fy - MY) * q * q - sin(q * Math.PI).toFloat() * 40f - bounce
            var rot = q * 260f + i * 30f
            var size = 34f + q * 16f
            // back on the dial: up to where the clock's digit stands, upright, full size
            val dialX = floatArrayOf(98f, 185f, 262f, 332f, 425f)[i]; val dialY = 196f
            x += (dialX - x) * back; y += (dialY - y) * back; rot *= (1f - back); size += (150f - size) * back; tp.alpha = 255
            c.save(); c.translate(x, y); c.rotate(rot)
            tp.textSize = size
            val a = (255 * (1f - ((back - 0.8f) / 0.2f).coerceIn(0f, 1f))).toInt()
            tp.color = 0x99FF3DBE.toInt(); tp.alpha = a * 6 / 10; c.drawText(d, -2f, 0f, tp)
            tp.color = 0xFFF4F1FF.toInt(); tp.alpha = a; c.drawText(d, 0f, 0f, tp)
            // his scan lines across the digit
            val lp = Paint().apply { color = 0x66111318 }
            var ly = -size * 0.75f; while (ly < 0f) { c.drawRect(-size * 0.4f, ly, size * 0.4f, ly + 1.5f, lp); ly += 4f }
            c.restore()
        }
        if (t > 2.6f) say(c, "который час? был", GX - 10f, GY - 6f) else if (t < 0.6f) say(c, "ой…", GX - 10f, GY - 6f)
    }

    private fun say(c: Canvas, text: String, rightX: Float, y: Float) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; color = 0xFF111111.toInt(); isFakeBoldText = true }
        val w = tp.measureText(text) + 20f
        c.drawRoundRect(RectF(rightX - w, y - 16f, rightX, y + 9f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2F1EFE9.toInt() })
        c.drawText(text, rightX - w + 10f, y + 2f, tp)
    }
}
