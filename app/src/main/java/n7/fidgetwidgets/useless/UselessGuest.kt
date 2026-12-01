package n7.fidgetwidgets.useless

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import n7.fidgetwidgets.useless.UselessMotion.H
import n7.fidgetwidgets.useless.UselessMotion.L
import n7.fidgetwidgets.useless.UselessMotion.R
import n7.fidgetwidgets.useless.UselessMotion.U
import kotlin.math.abs
import kotlin.math.sin

/**
 * Glitch visiting the useless machine (the owner, 01.12.2026: «он сам щёлкает тумблер, рука выключает, кто-то сдаётся»;
 * «чтобы он органично вписался»). Left alone for [BORED_MS], the machine gets a visit, a pantomime of [LEN] seconds:
 *  1-2. he pushes the lever on, the hand flicks it off (calm, then fast and cross);
 *  3. he sits on the lever's ball; the machine peeps at him, the hand pokes him off (he scatters) and flicks it off;
 *  4. he dives into the box through the lid (he is a ghost): a rumble inside, the lever flips on from below, the lid
 *     opens on the white flag; he pops out glad, waves off and flies home;
 *  5. the last word is the machine's: the hand sneaks out once more and flicks the lever off.
 * He is made of the machine's own stuff: the matte white of its glove with the glove's grey shade, a soft highlight
 * and a shadow on the box; his scanlines are grooves in it; the warm light from the open box lights him from below.
 * The document ([UselessScene]) and the classic picture ([UselessPicture]) play the same keys.
 */
object UselessGuest {
    const val LEN = 17.8f
    /** The machine untouched this long: Glitch may come to play with it (the owner, 01.12.2026: 20 minutes was far too long). */
    const val BORED_MS = 3 * 60_000L

    /** A channel: values at moments, eased between them. */
    class Track(vararg val pts: Pair<Float, Float>) {
        fun at(t: Float): Float {
            if (t <= pts[0].first) return pts[0].second
            for (i in 1 until pts.size) if (t <= pts[i].first) {
                val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
                val u = ((t - a) / (b - a)).coerceIn(0f, 1f)
                return va + (vb - va) * u * u * (3f - 2f * u)
            }
            return pts.last().second
        }
    }

    private val POKE = floatArrayOf(169f, 78f, 180f)     // the finger at his side as he sits on the lever
    private val HAND = listOf(
        0f to H, 2.62f to H, 2.82f to U, 3.0f to R, 3.14f to L, 3.32f to U, 3.5f to H,
        5.28f to H, 5.4f to R, 5.49f to L, 5.62f to H,
        8.55f to H, 8.75f to U, 8.95f to POKE, 9.12f to R, 9.3f to L, 9.48f to U, 9.65f to H,
        16.55f to H, 16.78f to R, 16.95f to L, 17.15f to H,
    )
    private fun hand(i: Int) = Track(*HAND.map { it.first to it.second[i] }.toTypedArray())

    /** The machine: lid, wrist x, wrist y, glove angle, lever, eyes, shake (the order of [UselessMotion.pose]). */
    val MACHINE = listOf(
        Track(0f to 0f, 2.4f to 0f, 2.62f to 1f, 3.5f to 1f, 3.7f to 0f, 5.2f to 0f, 5.28f to 1f, 5.62f to 1f, 5.72f to 0f,
            7.0f to 0f, 7.6f to 0.3f, 8.4f to 0.3f, 8.55f to 1f, 9.65f to 1f, 9.85f to 0f,
            11.35f to 0f, 11.5f to 0.25f, 11.65f to 0f, 11.85f to 0.3f, 12.0f to 0f, 12.15f to 0.2f, 12.3f to 0f,
            12.6f to 0f, 12.8f to 1f, 14.8f to 1f, 15.0f to 0f, 16.4f to 0f, 16.55f to 1f, 17.15f to 1f, 17.35f to 0f),
        hand(0), hand(1), hand(2),
        Track(0f to -1f, 1.5f to -1f, 1.9f to 1f, 3.0f to 1f, 3.14f to -1f, 4.62f to -1f, 5.0f to 1f, 5.4f to 1f, 5.49f to -1f,
            6.4f to -1f, 6.8f to 1f, 9.12f to 1f, 9.3f to -1f, 11.9f to -1f, 12.2f to 1f, 16.78f to 1f, 16.95f to -1f),
        Track(0f to 0f, 7.0f to 0f, 7.6f to 1f, 8.4f to 1f, 8.55f to 0f),
        Track(0f to 0f, 3.7f to 0f, 3.76f to 1.5f, 3.9f to 0f, 5.72f to 0f, 5.77f to 2f, 5.92f to 0f, 9.85f to 0f, 9.9f to 2.5f, 10.05f to 0f,
            11.2f to 0f, 11.35f to 1.6f, 12.45f to 1.6f, 12.6f to 0f, 15.0f to 0f, 15.05f to 1f, 15.2f to 0f, 17.35f to 0f, 17.4f to 1.5f, 17.55f to 0f),
    )

    const val GX = 0; const val GY = 1; const val TILT = 2; const val GLITCH = 3; const val ALPHA = 4; const val JOY = 5; const val SHIVER = 6; const val FLAG = 7
    /** Glitch: body centre x, y, tilt (degrees), scatter, presence, joy (bouncing), shiver; and the machine's white flag. */
    val GHOST = listOf(
        Track(0f to -30f, 1.2f to 90f, 1.5f to 90f, 1.9f to 123f, 2.4f to 98f, 4.5f to 97f, 5.0f to 123f, 5.25f to 102f, 6.4f to 97f,
            6.8f to 123f, 7.05f to 141f, 8.98f to 141f, 9.3f to 112f, 10.4f to 112f, 11.1f to 130f, 12.9f to 112f, 13.4f to 100f, 15.0f to 100f, 16.2f to -30f),
        Track(0f to 30f, 1.2f to 100f, 6.8f to 100f, 7.05f to 75f, 8.98f to 75f, 9.3f to 54f, 10.4f to 56f, 11.1f to 106f, 12.9f to 112f,
            13.4f to 72f, 15.0f to 72f, 16.2f to 8f),
        Track(1.5f to 0f, 1.65f to 14f, 1.9f to 14f, 2.2f to 0f, 4.55f to 0f, 4.7f to 16f, 5.0f to 16f, 5.25f to 0f, 6.4f to 0f, 6.55f to 18f,
            6.8f to 18f, 7.05f to 0f, 8.98f to 0f, 9.1f to -25f, 9.4f to 0f, 15.0f to 0f, 15.3f to -15f, 16.2f to -15f),
        Track(0f to 0.9f, 0.7f to 0f, 8.96f to 0f, 9.0f to 1f, 9.5f to 0.6f, 9.9f to 0f, 10.5f to 0f, 11.0f to 1f, 13.0f to 1f, 13.5f to 0f, 15.2f to 0f, 16.0f to 1f),
        Track(0f to 0f, 0.35f to 1f, 10.6f to 1f, 11.1f to 0f, 12.95f to 0f, 13.1f to 1f, 15.6f to 1f, 16.2f to 0f),
        Track(1.9f to 0f, 2.0f to 1f, 2.6f to 1f, 2.8f to 0f, 13.4f to 0f, 13.5f to 1f, 14.8f to 1f, 15.0f to 0f),
        Track(7.6f to 0f, 7.7f to 0.4f, 8.45f to 0.4f, 8.5f to 0f, 9.35f to 0f, 9.45f to 1f, 10.2f to 1f, 10.3f to 0f),
        Track(12.85f to 0f, 13.35f to 1f, 14.4f to 1f, 14.8f to 0f),
    )

    fun machine(t: Float) = FloatArray(MACHINE.size) { MACHINE[it].at(t) }
    fun ghost(t: Float) = FloatArray(GHOST.size) { GHOST[it].at(t) }

    // ---- his form in the machine's world: units of the 260 card, origin at the body's centre
    const val UNIT = 12.5f
    const val TOP = -0.86f * UNIT
    const val BOTTOM = 0.86f * UNIT
    val TAIL_W = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f).map { it * 2f * UNIT }
    val TAIL_X = floatArrayOf(0f, 0.14f, -0.06f, 0.22f).map { it * UNIT }
    const val WHITE = 0xFFF4F4F6.toInt()     // the glove's
    const val SHADE = 0xFFD3D3DA.toInt()
    const val GROOVE = 0xFFE6E6EB.toInt()
    const val EYE = 0xFF0B1B2C.toInt()
    /** His scanlines: fine grooves in the lower body. */
    val GROOVES = floatArrayOf(-2.5f, 1f, 4.5f, 8f)
    /** The four bands he scatters in. */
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
    private val body = bodyPath()
    private val lit = bodyPath(-1f, -1.2f)

    /** The classic picture: Glitch at time [t] of the visit, [clock] seconds for his idle motion, [lid] how open the box is. */
    fun draw(c: Canvas, t: Float, clock: Float, lid: Float) {
        val g = ghost(t)
        val a = g[ALPHA]
        if (a < 0.01f) return
        val gx = g[GX]; val gy = g[GY] - abs(sin(clock * 9f)) * 3f * g[JOY]
        val glitch = g[GLITCH]
        // his shadow on the box's top
        val over = ((gx - 56f) / 8f).coerceIn(0f, 1f) * ((204f - gx) / 8f).coerceIn(0f, 1f) * a
        if (over > 0.01f) {
            paint.color = 0x40000000; paint.alpha = (0x40 * over).toInt()
            val w = 10f + (123f - gy).coerceIn(0f, 60f) * -0.08f + 4f
            c.drawOval(gx - w, 121.5f, gx + w, 125f, paint)
        }
        c.save()
        c.translate(gx, gy)
        c.rotate(g[TILT] + sin(clock * 31f) * 7f * g[SHIVER])
        c.scale(0.6f + 0.4f * a, 0.6f + 0.4f * a)
        val alpha = (255 * a).toInt()
        // the tail: four bars, swaying
        for (k in 3 downTo 0) {
            val bx = sin(clock * 3.2f - k * 0.9f) * (UNIT * 0.1f * (k + 1)) + TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (UNIT * 0.7f) * glitch
            val y = BOTTOM + 0.12f * UNIT + k * 0.3f * UNIT
            val w = TAIL_W[k]
            paint.color = SHADE; paint.alpha = alpha; c.drawRoundRect(bx - w / 2f + 0.5f, y + 0.6f, bx + w / 2f + 0.5f, y + 2.6f, 1f, 1f, paint)
            paint.color = WHITE; paint.alpha = alpha; c.drawRoundRect(bx - w / 2f, y, bx + w / 2f, y + 2f, 1f, 1f, paint)
        }
        val warm = lid * (1f - abs(gx - 130f) / 50f).coerceIn(0f, 1f)
        for (i in 0 until 4) {
            val j = sin(clock * 61f + i * 7.3f) * (UNIT * 0.8f) * glitch
            c.save()
            c.clipRect(-30f, BANDS[i], 30f, BANDS[i + 1])
            c.translate(j, 0f)
            c.clipPath(body)
            paint.color = SHADE; paint.alpha = alpha; c.drawRect(-20f, -20f, 20f, 20f, paint)
            paint.color = WHITE; paint.alpha = alpha; c.drawPath(lit, paint)
            paint.color = GROOVE; paint.alpha = alpha
            for (y in GROOVES) c.drawRect(-20f, y, 20f, y + 0.6f, paint)
            paint.color = 0xCCFFFFFF.toInt(); paint.alpha = (0xCC * a).toInt(); c.drawOval(-7.5f, -7.5f, -2.5f, -4.5f, paint)
            if (warm > 0.01f) { paint.color = 0x66FFD08A; paint.alpha = (0x66 * warm * a).toInt(); c.drawOval(-14f, 4f, 14f, 16f, paint) }
            c.restore()
        }
        // eyes: dark capsules with a glint, a blink now and then; a small mouth
        val j2 = sin(clock * 61f + 2 * 7.3f) * (UNIT * 0.8f) * glitch
        val blink = if ((clock + 1f) % 3.9f < 0.14f) 0.15f else 1f
        val ey = TOP + UNIT * 1.05f; val ew = UNIT * 0.24f; val eh = UNIT * 0.42f * blink
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * UNIT * 0.38f + j2
            paint.color = EYE; paint.alpha = alpha; c.drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f, paint)
            if (blink > 0.5f) { paint.color = WHITE; paint.alpha = alpha; c.drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f, paint) }
        }
        paint.color = EYE; paint.alpha = alpha; c.drawRoundRect(j2 - UNIT * 0.09f, TOP + UNIT * 1.4f, j2 + UNIT * 0.09f, TOP + UNIT * 1.45f, 0.6f, 0.6f, paint)
        c.restore()
        paint.alpha = 255
    }
}
