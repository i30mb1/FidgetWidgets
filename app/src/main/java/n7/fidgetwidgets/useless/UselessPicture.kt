package n7.fidgetwidgets.useless

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import n7.fidgetwidgets.useless.UselessMotion.EGG_LEN
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The useless machine drawn by the app (classic variant and the gallery picture), the same as the document. */
object UselessPicture {
    private const val SIZE = UselessScene.SIZE
    private const val C = SIZE / 2f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val face: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val lid = Path().apply { moveTo(66f, 100f); lineTo(194f, 100f); lineTo(201f, 116f); lineTo(59f, 116f); close() }
    private val strip = Path().apply { moveTo(50f, 130f); lineTo(210f, 130f); lineTo(201f, 116f); lineTo(59f, 116f); close() }
    private val wall = Path().apply { moveTo(66f, 100f); lineTo(194f, 100f); lineTo(192f, 105f); lineTo(68f, 105f); close() }

    private fun clamp01(v: Float) = v.coerceIn(0f, 1f)
    private fun smooth(t: Float) = clamp01(t).let { it * it * (3f - 2f * it) }
    private fun fill(color: Int) = paint.apply { style = Paint.Style.FILL; this.color = color }

    /** [guest]: seconds into Glitch's visit ([UselessGuest]), or below 0 without him. */
    fun render(size: Int, m: UselessMotion.Model, t: Float, guest: Float = -1f): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val s = size / SIZE
        c.scale(s, s)
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, SIZE, SIZE), 44f, 44f, Path.Direction.CW) })
        c.drawColor(0xFF141416.toInt())

        val et = t - m.eggAt
        val egg = et in 0f..EGG_LEN
        val duel = guest in 0f..UselessGuest.LEN
        val p = if (egg) floatArrayOf(0f, 152f, 156f, -90f, if (et < 0.2f) 1f else -1f, 0f, 0f) else if (duel) UselessGuest.machine(guest) else UselessMotion.pose(m.routine, t - m.startAt)
        val (lidOpen, wx, wy, angle, lever, eyes, shake0) = Seven(p)
        val bang = et >= 0.2f
        var squash = 1f
        var shake = shake0
        if (egg) {
            squash = if (!bang) 1f - 0.07f * smooth(et / 0.2f) else 1f + 0.06f * sin((et - 0.2f) * 20f) * exp(-(et - 0.2f) * 6f)
            if (!bang) shake = 2.5f
            if (et in 3.45f..3.7f) shake = 2.5f
        }

        paint.typeface = face
        fill(0xFF8A8A93.toInt()).textSize = 20f
        paint.letterSpacing = 0.16f
        c.drawText("БЕСПОЛЕЗНО", 24f, 46f, paint)
        paint.letterSpacing = 0f
        fill(0xFFF4F4F5.toInt()).textSize = 24f
        paint.textAlign = Paint.Align.RIGHT
        c.drawText(m.count.toString(), 236f, 48f, paint)
        paint.textAlign = Paint.Align.LEFT

        c.drawOval(18f, 210f, 242f, 234f, fill(0x33000000))
        c.drawOval(38f, 214f, 222f, 228f, fill(0x80000000.toInt()))
        c.save()
        c.translate(sin(t * 70f) * shake, 0f)
        c.scale(1f, squash, C, 216f)
        c.drawRoundRect(50f, 128f, 210f, 216f, 10f, 10f, fill(0xFF24242A.toInt()))
        c.drawRoundRect(50f, 128f, 210f, 168f, 10f, 10f, fill(0xFF2C2C33.toInt()))
        c.drawRect(50f, 160f, 210f, 170f, fill(0xFF24242A.toInt()))
        fill(0x24000000); c.drawRect(50f, 140f, 58f, 208f, paint); c.drawRect(202f, 140f, 210f, 208f, paint)
        c.drawRoundRect(50f, 204f, 210f, 216f, 10f, 10f, fill(0x30000000))
        c.drawRoundRect(88f, 176f, 172f, 195f, 4f, 4f, fill(0xFF1C1C21.toInt()))
        fill(0xFF6A6A73.toInt()).textSize = 10f
        paint.textAlign = Paint.Align.CENTER
        c.drawText("НЕ  ТРОГАТЬ", C, 189f, paint)
        paint.textAlign = Paint.Align.LEFT
        c.drawPath(strip, fill(0xFF3A3A43.toInt()))
        c.drawRect(52f, 129.2f, 208f, 130.4f, fill(0xFF57575F.toInt()))
        c.drawRect(54f, 131f, 206f, 132.2f, fill(0xFF4A4A54.toInt()))
        c.drawPath(lid, fill(0xFF060607.toInt()))
        c.drawPath(wall, fill(0xFF18181C.toInt()))
        c.save()
        c.clipPath(lid)
        val glow = if (egg) 1f else lidOpen
        c.save(); c.scale(glow, glow, C, 112f)
        c.drawOval(70f, 100f, 190f, 124f, fill(0x2EFFB347)); c.drawOval(106f, 105f, 154f, 117f, fill(0x66FFD08A))
        c.restore()
        if (eyes > 0.01f) {
            val look = sin(lever * 0.62f) * 2.4f
            for (ex in floatArrayOf(114f, 146f)) {
                c.save(); c.scale(eyes, eyes, ex, 111f)
                c.drawOval(ex - 6.5f, 106.8f, ex + 6.5f, 115.2f, fill(0xFFF4F4F5.toInt()))
                c.drawCircle(ex + look, 111.5f, 2.5f, fill(0xFF060607.toInt()))
                c.restore()
            }
        }
        c.restore()

        // The lid on its hinge (torn off during the egg, dropping back at its end).
        val torn = egg && bang && et < 3.1f
        if (!torn) {
            val drop = if (egg && et >= 3.1f) -(1f - clamp01((et - 3.1f) / 0.35f)).pow(3) * 120f else 0f
            val th = (if (egg) 0f else lidOpen) * 1.92f
            val fy = cos(th) * 16f - sin(th) * 34f + 100f
            val k = (fy - 100f) / 16f
            c.save(); c.translate(0f, drop)
            c.save(); c.scale(1f, k, C, 100f); c.drawPath(lid, fill(if (k >= 0f) 0xFF41414A.toInt() else 0xFF1C1C21.toInt())); c.restore()
            c.drawRect(59f, fy, 201f, fy + 3.5f, fill(0xFF50505A.toInt()))
            c.drawRect(60f, fy, 200f, fy + 0.9f, fill(0xFF63636E.toInt()))
            fill(0xFF5E5E68.toInt()); c.drawRoundRect(78f, 97.5f, 92f, 102.5f, 2f, 2f, paint); c.drawRoundRect(168f, 97.5f, 182f, 102.5f, 2f, 2f, paint)
            c.restore()
        }

        c.save()
        c.clipRect(-60f, -400f, 320f, 116f)
        c.save()
        c.translate(158f, 178f)
        c.rotate(Math.toDegrees(atan2((wy - 178f).toDouble(), (wx - 158f).toDouble())).toFloat())
        val len = hypot(wx - 158f, wy - 178f)
        c.drawRect(0f, -4.5f, len, 4.5f, fill(0xFF4A4A53.toInt()))
        c.drawRect(0f, -4.5f, len, -2.6f, fill(0xFF6C6C76.toInt()))
        c.restore()
        c.save()
        c.translate(wx, wy)
        c.rotate(angle)
        c.drawRoundRect(-10f, -7.5f, -3f, 7.5f, 2.5f, 2.5f, fill(0xFFDADAE0.toInt()))
        c.drawCircle(0.8f, 1.4f, 7.6f, fill(0xFFD3D3DA.toInt()))
        c.drawCircle(-0.4f, -0.6f, 7f, fill(0xFFF4F4F6.toInt()))
        c.drawRoundRect(3f, -1.6f, 16.5f, 3f, 2.4f, 2.4f, fill(0xFFD3D3DA.toInt()))
        c.drawRoundRect(3f, -2.9f, 16.5f, 1.8f, 2.4f, 2.4f, fill(0xFFF4F4F6.toInt()))
        fill(0xFFE9E9EE.toInt()); c.drawCircle(5f, 4.4f, 2.6f, paint); c.drawCircle(1.5f, 5.6f, 2.4f, paint)
        c.drawRoundRect(-2f, -10f, 5f, -5f, 2.4f, 2.4f, paint)
        c.drawOval(-5f, -5.5f, 0.5f, -2f, fill(0xCCFFFFFF.toInt()))
        c.restore()
        if (egg || duel) {
            val rise = if (duel) UselessGuest.GHOST[UselessGuest.FLAG].at(guest) else smooth((et - 0.35f) / 0.5f) * (1f - smooth((et - 2.6f) / 0.4f))
            c.save()
            c.translate(C, 118f - rise * 80f)
            c.drawRect(-1.3f, 0f, 1.3f, 90f, fill(0xFFBDBDC4.toInt()))
            c.drawCircle(0f, -1f, 2.4f, fill(0xFFE6E6EC.toInt()))
            for (i in 0 until 8) {
                val x0 = i * 5f
                val dy = sin(-et * 11f + x0 * 0.18f) * 3f * x0 / 40f
                c.drawRect(1.3f + x0, 1f + dy, 6.4f + x0, 25f + dy, fill(if (i % 2 == 0) 0xFFF4F4F5.toInt() else 0xFFE1E1E7.toInt()))
            }
            c.restore()
        }
        c.restore()

        c.drawRoundRect(114f, 119f, 146f, 129f, 3f, 3f, fill(0xFF2A2A31.toInt()))
        c.drawRect(116f, 119.3f, 144f, 120.3f, fill(0xFF4C4C56.toInt()))
        fill(0xFF6E6E78.toInt()); c.drawCircle(118.5f, 124.5f, 1.3f, paint); c.drawCircle(141.5f, 124.5f, 1.3f, paint)
        c.save()
        c.translate(C, 124f)
        c.rotate(lever * 35.5f)
        c.drawRect(-2.2f, -22f, 2.2f, 0f, fill(0xFFC4C5CD.toInt()))
        c.drawRect(0.7f, -22f, 2.2f, 0f, fill(0xFF8E8F98.toInt()))
        c.drawCircle(0.4f, -21.4f, 6.2f, fill(0xFFB01F12.toInt()))
        c.drawCircle(0f, -22f, 5.8f, fill(0xFFE8321F.toInt()))
        c.drawCircle(-1f, -23.2f, 3.8f, fill(0xFFFF6A4D.toInt()))
        c.drawCircle(-2.2f, -24.8f, 1.5f, fill(0xFFFFFFFF.toInt()))
        c.restore()
        c.drawOval(126f, 122.4f, 134f, 125.6f, fill(0xFF17171B.toInt()))
        val puff = shake * 1.6f
        if (puff > 0.05f) {
            fill(0x8C5A5A63.toInt())
            for (pt in arrayOf(floatArrayOf(60f, 115f), floatArrayOf(200f, 115f), floatArrayOf(72f, 110f), floatArrayOf(188f, 110f))) c.drawCircle(pt[0], pt[1], puff, paint)
        }
        c.restore()
        if (duel) UselessGuest.draw(c, guest, t, lidOpen)

        if (egg && bang) {
            val u = 1f - (1f - clamp01((et - 0.2f) / 1.1f)).pow(3)
            if (u < 0.995f) {
                val g = u * 3.2f + 1f
                c.save()
                c.translate(C, 108f - u * 170f)
                c.scale(g, g * cos(u * 9.4f))
                c.translate(-C, -108f)
                c.drawPath(lid, fill(0xFF41414A.toInt()))
                c.drawRect(59f, 116f, 201f, 119.5f, fill(0xFF50505A.toInt()))
                c.restore()
            }
            val colors = intArrayOf(0xFFFF4533.toInt(), 0xFFFFD34D.toInt(), 0xFF4DD9FF.toInt(), 0xFF7CFF8A.toInt(), 0xFFF4F4F5.toInt())
            val rnd = Random(9)
            for (i in 0 until 36) {
                val vx = (rnd.nextFloat() - 0.5f) * 300f
                val vy = -260f - rnd.nextFloat() * 260f
                val z = rnd.nextFloat()
                val spin = (rnd.nextFloat() - 0.5f) * 800f
                val flip = 4f + rnd.nextFloat() * 8f
                val delay = 0.2f + rnd.nextFloat() * 0.15f
                val tt = et - delay
                if (tt <= 0f) continue
                val sc = tt * z * 1.4f + 1f
                c.save()
                c.translate(tt * vx + C, tt * tt * 420f + tt * vy + 108f)
                c.rotate(tt * spin)
                c.scale(cos(tt * flip) * sc, sc)
                c.drawRect(-3.2f, -1.8f, 3.2f, 1.8f, fill(colors[i % colors.size]))
                c.drawRect(-3.2f, -1.8f, 3.2f, -0.6f, fill(0x55FFFFFF))
                c.restore()
            }
        }
        return bitmap
    }

    private class Seven(val v: FloatArray) {
        operator fun component1() = v[0]
        operator fun component2() = v[1]
        operator fun component3() = v[2]
        operator fun component4() = v[3]
        operator fun component5() = v[4]
        operator fun component6() = v[5]
        operator fun component7() = v[6]
    }
}
