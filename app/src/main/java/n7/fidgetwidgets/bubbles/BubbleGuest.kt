package n7.fidgetwidgets.bubbles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.DROPS
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.RING_LEN
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_DROPS
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_FROM
import n7.fidgetwidgets.bubbles.BubbleGuestMotion.SHAKE_TO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Glitch in the bubble wrap ([BubbleGuestMotion] has the story and the keys): what the app remembers of a visit, and
 * the classic picture of him. His form is the one he has everywhere (a dome with straight sides, a tail of four
 * swaying bars, dark capsule eyes, bands that shift sideways when he glitches), white like the board's.
 */
object BubbleGuest {
    // ---- what the app remembers of the visit now on: which bubble, and when (visit seconds) he was freed
    private fun prefs(context: Context) = context.getSharedPreferences("bubbles_guest", Context.MODE_PRIVATE)

    /** The visit that began at [since]: his bubble (picked once, so a rebuilt document puts him in the same one). */
    fun index(context: Context, since: Long): Int {
        val p = prefs(context)
        if (p.getLong("since", -1L) == since) return p.getInt("index", 0)
        val index = BubbleGuestMotion.pick(Bubbles.ages(context), since)
        p.edit().putLong("since", since).putInt("index", index).putFloat("freed", 0f).apply()
        return index
    }

    /** Visit seconds when he was freed, 0 while he sits in his bubble. */
    fun freed(context: Context, since: Long): Float =
        prefs(context).let { if (it.getLong("since", -1L) == since) it.getFloat("freed", 0f) else 0f }

    fun free(context: Context, since: Long, at: Float) {
        index(context, since)
        prefs(context).edit().putFloat("freed", at).apply()
    }

    // ---- the form: units of a dome of radius [UNIT], origin at the body's centre; drawn scaled to the pose's size
    const val UNIT = 12.5f
    const val TOP = -0.86f * UNIT
    const val BOTTOM = 0.86f * UNIT
    val TAIL_W = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f).map { it * 2f * UNIT }
    val TAIL_X = floatArrayOf(0f, 0.14f, -0.06f, 0.22f).map { it * UNIT }
    const val WHITE = 0xFFF4F4F6.toInt()
    const val SHADE = 0xFFD3D3DA.toInt()
    const val GROOVE = 0xFFE6E6EB.toInt()
    const val EYE = 0xFF0B1B2C.toInt()
    /** The film over him while he sits inside: the bubble's own tone, thin, so he shows through. */
    const val FILM_ALPHA = 0x48
    const val FILM_SHEEN = 0x14FFFFFF
    const val RING = 0xFFF4F4F6.toInt()
    const val DROP = 0xFFC8C8D2.toInt()
    const val SHAKE = 0xFFC8C8D7.toInt()
    val GROOVES = floatArrayOf(-2.5f, 1f, 4.5f, 8f)
    val BANDS = floatArrayOf(TOP - 1f, TOP / 2f, 0f, BOTTOM / 2f, BOTTOM + 2f)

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

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body by lazy { bodyPath() }
    private val lit by lazy { bodyPath(-1f, -1.2f) }

    /**
     * The guest's bubble and Glitch, in sheet units, at [gt] seconds into the visit ([ft]: freed at, 0 = not yet),
     * [clock] seconds for his idle motion; [size] is the bubble's own size (1 at rest, 0 flat: [Bubbles.size]).
     * Draws the bubble itself (the sheet leaves it out), him inside or outside, the burst and the drops.
     */
    fun draw(c: Canvas, index: Int, gt: Float, ft: Float, clock: Float, size: Float) {
        val b = Bubbles.all[index]
        val m = BubbleGuestMotion.moves(index)
        val p = BubbleGuestMotion.pose(m, gt, ft)
        paint.style = Paint.Style.FILL
        // the bubble, stretched by him
        val sx = size * p.bsx; val sy = size * p.bsy
        if (size > 0.02f) {
            c.save()
            c.translate(b.x, b.y)
            c.scale(sx, sy)
            paint.color = TONES[b.tone]; c.drawCircle(0f, 0f, b.r, paint)
            if (p.inside > 0.5f) {
                c.save()
                c.clipPath(Path().apply { addCircle(0f, 0f, b.r - 1.5f, Path.Direction.CW) })
                c.scale(1f / sx.coerceAtLeast(0.05f), 1f / sy.coerceAtLeast(0.05f))
                ghost(c, p.x - b.x, p.y - b.y, p, clock)
                c.restore()
                // the film over him: a veil of the bubble's tone and a sheen
                paint.color = TONES[b.tone]; paint.alpha = FILM_ALPHA; c.drawCircle(0f, 0f, b.r, paint)
                paint.color = FILM_SHEEN; c.drawCircle(0f, 0f, b.r, paint)
            }
            paint.color = LITE; c.drawCircle(-b.r * 0.16f, -b.r * 0.18f, b.r * 0.68f, paint)
            paint.color = SHINE; c.drawCircle(-b.r * 0.38f, -b.r * 0.4f, b.r * 0.2f, paint)
            c.restore()
        }
        val d = p.d
        // the burst: a ring flying out and drops thrown round
        if (d in 0f..RING_LEN) {
            val q = d / RING_LEN
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.6f * (1f + q * 21.7f / b.r); paint.color = RING
            c.drawCircle(b.x, b.y, b.r + 21.7f * q, paint)
            paint.style = Paint.Style.FILL; paint.color = DROP
            for (i in 0 until DROPS) {
                val a = BubbleGuestMotion.dropAngle(i)
                c.drawCircle(b.x + cos(a) * (b.r + 38f * q), b.y + sin(a) * (b.r + 38f * q), 2.7f * (1f - q * 0.7f), paint)
            }
        }
        // shaking the drops off
        if (d > SHAKE_FROM && d < SHAKE_TO) {
            paint.color = SHAKE
            for (i in 0 until SHAKE_DROPS) {
                val q = BubbleGuestMotion.shakePhase(d, i); val s = BubbleGuestMotion.shakeSide(i)
                c.drawCircle(p.x + s * (16f + 27f * q), p.y - 5.4f + (i - 3) * 4.3f + 21.7f * q * q, 2.2f * (1f - q), paint)
            }
        }
        if (p.outside > 0.5f) ghost(c, p.x, p.y, p, clock)
    }

    /** Glitch with his centre at ([x], [y]). */
    private fun ghost(c: Canvas, x: Float, y: Float, p: BubbleGuestMotion.Pose, clock: Float) {
        val k = p.u / UNIT
        val glitch = p.glitch
        c.save()
        c.translate(x, y - abs(sin(clock * 9f)) * 0.25f * p.u * p.joy)
        c.rotate(p.tilt + sin(clock * 31f) * 7f * p.shiver)
        c.scale(k * p.sx, k * p.sy)
        for (kk in 3 downTo 0) {
            val bx = sin(clock * 3.2f - kk * 0.9f) * (UNIT * 0.1f * (kk + 1)) + TAIL_X[kk] + sin(clock * 61f + kk * 5.1f) * (UNIT * 0.7f) * glitch
            val ty = BOTTOM + 0.12f * UNIT + kk * 0.3f * UNIT
            val w = TAIL_W[kk]
            paint.color = SHADE; c.drawRoundRect(bx - w / 2f + 0.5f, ty + 0.6f, bx + w / 2f + 0.5f, ty + 2.6f, 1f, 1f, paint)
            paint.color = WHITE; c.drawRoundRect(bx - w / 2f, ty, bx + w / 2f, ty + 2f, 1f, 1f, paint)
        }
        for (i in 0 until 4) {
            c.save()
            c.clipRect(-30f, BANDS[i], 30f, BANDS[i + 1])
            c.translate(sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch, 0f)
            c.clipPath(body)
            paint.color = SHADE; c.drawRect(-20f, -20f, 20f, 20f, paint)
            paint.color = WHITE; c.drawPath(lit, paint)
            paint.color = GROOVE
            for (g in GROOVES) c.drawRect(-20f, g, 20f, g + 0.6f, paint)
            paint.color = 0xCCFFFFFF.toInt(); c.drawOval(-7.5f, -7.5f, -2.5f, -4.5f, paint)
            c.restore()
        }
        val j2 = sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch
        val blink = if ((clock + 1f) % 3.9f < 0.14f) 0.15f else 1f
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f * blink
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f + j2
            paint.color = EYE; c.drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f, paint)
            if (blink > 0.5f) { paint.color = WHITE; c.drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f, paint) }
        }
        paint.color = EYE; c.drawRoundRect(j2 - UNIT * 0.09f, TOP + UNIT * 1.4f, j2 + UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f, paint)
        c.restore()
    }

    // the sheet's colours (BubbleScene)
    val TONES = intArrayOf(0xFF34343B.toInt(), 0xFF3F3F47.toInt(), 0xFF4A4A53.toInt(), 0xFF575761.toInt())
    const val LITE = 0x12FFFFFF
    const val SHINE = 0x73FFFFFF
}
