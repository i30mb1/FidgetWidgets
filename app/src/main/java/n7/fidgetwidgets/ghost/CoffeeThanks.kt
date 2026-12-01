package n7.fidgetwidgets.ghost

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import kotlin.math.PI
import kotlin.math.sin

/**
 * The thank-you for the coffee (Supporter, the owner 01.12.2026): Glitch, in his look, flies once across the app's
 * screen with a steaming cup, says "спасибо за кофе!" and leaves a trail of golden sparks. The purchase always happens in
 * the app, so this plays on the app's own window: no permission to draw over other apps is needed. It takes no touches
 * and removes itself after [LEN] seconds.
 */
object CoffeeThanks {
    private const val LEN = 4.2f

    fun play(activity: Activity) {
        val root = activity.window?.decorView as? ViewGroup ?: return
        val view = Flight(activity, Ghosts.style(activity))
        root.addView(view, ViewGroup.LayoutParams(-1, -1))
        view.postDelayed({ root.removeView(view) }, (LEN * 1000).toLong() + 100)
    }

    private class Flight(activity: Activity, style: Int) : View(activity) {
        private val look = GhostArt.look(style)
        private val eye = Ghosts.eye(style)
        private val begin = SystemClock.uptimeMillis()
        private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val density = resources.displayMetrics.density

        init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

        override fun onDraw(c: Canvas) {
            val t = (SystemClock.uptimeMillis() - begin) / 1000f
            if (t > LEN) return
            val w = width.toFloat(); val h = height.toFloat()
            val s = minOf(w, h) / 360f * 1.25f          // drawing units to pixels: he is about a third of the screen wide
            // the path: in from the lower left, a loop of joy in the middle, out at the upper right
            val k = t / LEN
            val x = -90f * s + k * (w + 180f * s) + sin(k * PI.toFloat() * 2f) * 30f * s
            val y = h * (0.62f - k * 0.3f) + sin(k * PI.toFloat() * 3f) * 40f * s
            val lean = -8f + sin(t * 3f) * 4f

            // golden sparks left behind
            for (i in 0 until 18) {
                val age = (t * 6f - i * 0.33f)
                if (age < 0f) continue
                val kk = ((t - i * 0.055f) / LEN).coerceAtLeast(0f)
                val sx = -90f * s + kk * (w + 180f * s) + sin(kk * PI.toFloat() * 2f) * 30f * s - 60f * s
                val sy = h * (0.62f - kk * 0.3f) + sin(kk * PI.toFloat() * 3f) * 40f * s + 90f * s
                val r = (1f - i / 18f) * 5f * s * (0.6f + 0.4f * sin(t * 20f + i))
                p.color = if (i % 3 == 0) 0xFFC46BFF.toInt() else 0xFFFFD25A.toInt()
                c.drawCircle(sx, sy, r, p)
            }

            c.save()
            c.translate(x, y); c.rotate(lean); c.scale(s, s)
            // tail, then body slices (sprites are in drawing units, the body's top centre at 0, 0)
            for (kk in 3 downTo 0) {
                val b = look.bars[0][kk]
                val bx = 0.14f * GhostArt.U * listOf(0f, 1f, -0.4f, 1.6f)[kk] + sin(t * 3.2f - kk * 0.9f) * GhostArt.U * 0.1f * (kk + 1) - 10f * (kk + 1)
                val by = GhostArt.HB * GhostArt.U + 0.12f * GhostArt.U + kk * 0.3f * GhostArt.U
                c.drawBitmap(b.bmp, null, RectF(bx - b.w / 2f, by - GhostArt.PAD, bx + b.w / 2f, by - GhostArt.PAD + b.h), p)
            }
            for (sl in look.slices[0]) c.drawBitmap(sl.bmp, null, RectF(-GhostArt.BODY_W / 2f, sl.y0, GhostArt.BODY_W / 2f, sl.y0 + sl.h), p)
            // happy eyes (two arcs) and an open smile
            val u = GhostArt.U
            p.style = Paint.Style.STROKE; p.strokeWidth = u * 0.08f; p.strokeCap = Paint.Cap.ROUND; p.color = eye
            for (side in listOf(-1f, 1f)) c.drawArc(RectF(side * u * 0.38f - u * 0.14f, u * 0.98f, side * u * 0.38f + u * 0.14f, u * 1.22f), 200f, 140f, false, p)
            p.style = Paint.Style.FILL
            c.drawArc(RectF(-u * 0.13f, u * 1.3f, u * 0.13f, u * 1.52f), 0f, 180f, true, p)
            // the cup, held at his side
            cup(c, u * 0.95f, u * 1.2f, u * 0.55f, t)
            c.restore()

            // "спасибо за кофе!" over him in the middle of the flight
            val say = ((k - 0.25f) / 0.1f).coerceIn(0f, 1f) * ((0.8f - k) / 0.1f).coerceIn(0f, 1f)
            if (say > 0f) {
                p.textSize = 18f * density; p.isFakeBoldText = true
                val text = "спасибо за кофе!"
                val tw = p.measureText(text)
                val bx = x - tw / 2f; val by = y - 30f * s
                p.color = 0xF2FFFFFF.toInt(); p.alpha = (say * 242).toInt()
                c.drawRoundRect(RectF(bx - 14f * density, by - 24f * density, bx + tw + 14f * density, by + 10f * density), 17f * density, 17f * density, p)
                p.color = 0xFF10131C.toInt(); p.alpha = (say * 255).toInt()
                c.drawText(text, bx, by, p)
                p.alpha = 255
            }
            postInvalidateOnAnimation()
        }

        /** A white cup with a gold rim and rising steam; ([x], [y]) is its middle. */
        private fun cup(c: Canvas, x: Float, y: Float, size: Float, t: Float) {
            val body = Path().apply {
                moveTo(x - size * 0.5f, y - size * 0.35f); lineTo(x + size * 0.5f, y - size * 0.35f)
                lineTo(x + size * 0.42f, y + size * 0.3f); quadTo(x, y + size * 0.48f, x - size * 0.42f, y + size * 0.3f); close()
            }
            p.style = Paint.Style.FILL; p.color = 0xFFF6F2EA.toInt(); c.drawPath(body, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.1f; p.color = 0xFFF6F2EA.toInt()
            c.drawArc(RectF(x + size * 0.36f, y - size * 0.2f, x + size * 0.72f, y + size * 0.16f), -90f, 180f, false, p)
            p.strokeWidth = size * 0.07f; p.color = 0xFFFFD25A.toInt()
            c.drawLine(x - size * 0.5f, y - size * 0.35f, x + size * 0.5f, y - size * 0.35f, p)
            p.strokeWidth = size * 0.06f; p.color = 0xB3FFFFFF.toInt()
            for (i in 0 until 2) {
                val sx = x - size * 0.15f + i * size * 0.3f
                val steam = Path().apply {
                    moveTo(sx, y - size * 0.5f)
                    cubicTo(sx + sin(t * 4f + i) * size * 0.2f, y - size * 0.75f, sx - sin(t * 4f + i) * size * 0.2f, y - size * 0.95f, sx, y - size * 1.2f)
                }
                c.drawPath(steam, p)
            }
            p.style = Paint.Style.FILL
        }
    }
}
