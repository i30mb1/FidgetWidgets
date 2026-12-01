package n7.fidgetwidgets.spinner

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.remote.creation.RemotePath
import n7.fidgetwidgets.spinner.SpinnerRide.U
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Glitch's look on the spinner ([SpinnerRide] says where he is): his own white, the dome with straight sides, a tail of
 * four bars, dark capsule eyes (dizzy spirals once thrown), the bands he scatters in; a soft shadow on the bearing he
 * sits on, streaks behind him in flight. The geometry here is shared by the document ([SpinnerScene]) and the classic
 * picture ([draw]).
 */
object SpinnerGuest {
    const val TOP = -0.86f * U
    const val BOTTOM = 0.86f * U
    val TAIL_W = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f).map { it * 2f * U }
    val TAIL_X = floatArrayOf(0f, 0.14f, -0.06f, 0.22f).map { it * U }
    const val WHITE = 0xFFF4F4F6.toInt()
    const val SHADE = 0xFFD3D3DA.toInt()
    const val GROOVE = 0xFFE6E6EB.toInt()
    const val EYE = 0xFF0B1B2C.toInt()
    /** His scanlines: fine grooves in the lower body. */
    val GROOVES = floatArrayOf(-2.5f, 1f, 4.5f, 8f).map { it * U / 12.5f }
    /** The four bands he scatters in. */
    val BANDS = floatArrayOf(TOP - 1f, TOP / 2f, 0f, BOTTOM / 2f, BOTTOM + 2f)
    const val EYE_Y = TOP + U * 1.05f
    const val EYE_W = U * 0.24f
    const val EYE_H = U * 0.42f
    const val EYE_X = U * 0.38f

    /** The few strokes his outlines are made of, so one tracing serves both a Canvas path and a document's path. */
    private interface Pen {
        fun move(x: Float, y: Float); fun line(x: Float, y: Float); fun quad(x1: Float, y1: Float, x2: Float, y2: Float)
        fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float); fun close()
    }
    private class CanvasPen(val p: Path = Path()) : Pen {
        override fun move(x: Float, y: Float) = p.moveTo(x, y)
        override fun line(x: Float, y: Float) = p.lineTo(x, y)
        override fun quad(x1: Float, y1: Float, x2: Float, y2: Float) = p.quadTo(x1, y1, x2, y2)
        override fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = p.cubicTo(x1, y1, x2, y2, x3, y3)
        override fun close() = p.close()
    }
    private class DocPen(val p: RemotePath = RemotePath()) : Pen {
        override fun move(x: Float, y: Float) = p.moveTo(x, y)
        override fun line(x: Float, y: Float) = p.lineTo(x, y)
        override fun quad(x1: Float, y1: Float, x2: Float, y2: Float) = p.quadTo(x1, y1, x2, y2)
        override fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = p.cubicTo(x1, y1, x2, y2, x3, y3)
        override fun close() = p.close()
    }

    /** A dome with straight sides, a little narrower at the bottom; origin at the body's centre. */
    private fun body(pen: Pen, dx: Float, dy: Float) = with(pen) {
        val cy = TOP + U + dy
        val k = 0.5523f * U    // a half circle as two cubic quarters
        move(-U + dx, cy)
        cubic(-U + dx, cy - k, -k + dx, cy - U, dx, cy - U)
        cubic(k + dx, cy - U, U + dx, cy - k, U + dx, cy)
        line(U * 0.94f + dx, BOTTOM - 2f + dy)
        quad(U * 0.94f + dx, BOTTOM + dy, U * 0.94f - 2f + dx, BOTTOM + dy)
        line(-U * 0.94f + 2f + dx, BOTTOM + dy)
        quad(-U * 0.94f + dx, BOTTOM + dy, -U * 0.94f + dx, BOTTOM - 2f + dy)
        close()
    }

    /** A dizzy eye: a spiral of two and a half turns round (0, 0), to be turned by the clock. */
    private fun spiral(pen: Pen) = with(pen) {
        for (q in 0..40) {
            val an = q * 0.42f
            val rr = q / 40f * 0.2f * U
            if (q == 0) move(0f, 0f) else line(cos(an) * rr, sin(an) * rr)
        }
    }

    fun bodyPath(dx: Float = 0f, dy: Float = 0f): Path = CanvasPen().also { body(it, dx, dy) }.p
    fun spiralPath(): Path = CanvasPen().also { spiral(it) }.p
    /** The same outlines for the document (a path the document library traces itself, without the phone's graphics). */
    fun bodyDoc(dx: Float = 0f, dy: Float = 0f): RemotePath = DocPen().also { body(it, dx, dy) }.p
    fun spiralDoc(): RemotePath = DocPen().also { spiral(it) }.p

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = bodyPath()
    private val lit = bodyPath(-1f, -1.2f)
    private val spiral = spiralPath()

    /** The classic picture: Glitch in pose [p], [clock] seconds for his idle motion (tail sway, blinks, bounce). */
    fun draw(c: Canvas, p: SpinnerRide.Pose, clock: Float) {
        if (p.alpha < 0.01f) return
        paint.style = Paint.Style.FILL
        // his shadow on the bearing
        if (p.seated > 0.01f) {
            paint.color = 0x47000000
            paint.alpha = (0x47 * p.seated).toInt()
            c.drawOval(p.x - 13f + 3f, p.y + 12f, p.x + 13f + 3f, p.y + 19f, paint)
        }
        // streaks behind him in flight
        if (p.trail > 0.01f) {
            c.save()
            c.translate(p.x, p.y)
            c.rotate(p.trailDir)
            for (i in 1 until 5) {
                paint.color = WHITE; paint.alpha = (0x40 * (1f - i / 5f)).toInt()
                c.drawRoundRect(-i * 12f - 8f, -1f, -i * 12f, 1f, 1f, 1f, paint)
            }
            c.restore()
        }
        val glitch = p.glitch
        c.save()
        c.translate(p.x, p.y - abs(sin(clock * 9f)) * 0.25f * U * p.joy)
        c.rotate(p.tilt)
        c.scale(p.sx, p.sy)
        // the tail: four bars, swaying, streaming back while he rides
        for (k in 3 downTo 0) {
            val bx = sin(clock * 3.2f - k * 0.9f) * (U * 0.1f * (k + 1)) + TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (U * 0.7f) * glitch + p.tailShift * (k + 1)
            val y = BOTTOM + 0.12f * U + k * 0.3f * U
            val w = TAIL_W[k]
            paint.color = SHADE; c.drawRoundRect(bx - w / 2f + 0.5f, y + 0.6f, bx + w / 2f + 0.5f, y + 2.6f, 1f, 1f, paint)
            paint.color = WHITE; c.drawRoundRect(bx - w / 2f, y, bx + w / 2f, y + 2f, 1f, 1f, paint)
        }
        for (i in 0 until 4) {
            val j = sin(clock * 61f + i * 7.3f) * (U * 0.8f) * glitch
            c.save()
            c.clipRect(-30f, BANDS[i], 30f, BANDS[i + 1])
            c.translate(j, 0f)
            c.clipPath(body)
            paint.color = SHADE; c.drawRect(-20f, -20f, 20f, 20f, paint)
            paint.color = WHITE; c.drawPath(lit, paint)
            paint.color = GROOVE
            for (y in GROOVES) c.drawRect(-20f, y, 20f, y + 0.6f, paint)
            paint.color = 0xCCFFFFFF.toInt(); c.drawOval(-7.8f, -7.8f, -2.6f, -4.7f, paint)
            c.restore()
        }
        // eyes: dark capsules with a glint and a blink now and then, or spinning spirals; a small mouth
        val j2 = sin(clock * 61f + 2 * 7.3f) * (U * 0.8f) * glitch
        val blink = if ((clock + 1f) % 3.9f < 0.14f) 0.15f else 1f
        val eh = EYE_H * blink
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * EYE_X + j2
            if (p.dizzy > 0.5f) {
                c.save()
                c.translate(ex, EYE_Y)
                c.rotate(clock * 690f)
                paint.color = EYE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 0.07f * U
                c.drawPath(spiral, paint)
                paint.style = Paint.Style.FILL
                c.restore()
                continue
            }
            paint.color = EYE; c.drawRoundRect(ex - EYE_W / 2f, EYE_Y - eh / 2f, ex + EYE_W / 2f, EYE_Y + eh / 2f, EYE_W / 2f, EYE_W / 2f, paint)
            if (blink > 0.5f) { paint.color = WHITE; c.drawCircle(ex - EYE_W * 0.15f, EYE_Y - eh * 0.2f, EYE_W * 0.2f, paint) }
        }
        paint.color = EYE; c.drawRoundRect(j2 - U * 0.09f, TOP + U * 1.4f, j2 + U * 0.09f, TOP + U * 1.45f, 0.6f, 0.6f, paint)
        c.restore()
        paint.alpha = 255
    }
}
