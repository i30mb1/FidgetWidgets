package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.sick.Seasick
import n7.fidgetwidgets.sick.SickScene
import n7.fidgetwidgets.sick.SickSplash
import java.io.File

/**
 * Design board only (`AdventCheck --es guest sickmock`): three ways Glitch could visit «Укачало», drawn over the real
 * widget (SickScene) and the real full-screen sick (SickSplash): A brings a paper bag, B gets seasick too, C mops the
 * screen. Nothing of this is in the app yet; files/sick_guest_mock.png.
 */
object SickGuestMock {
    private const val F = 360

    fun run(context: Context) {
        val scene = SickScene()
        // the face at a few moments: queasy, throwing up, after
        fun sim(pokes: Int, steps: Int): Seasick {
            val s = Seasick(Seasick.FACE)
            repeat(pokes) { s.poke(); repeat(6) { s.step(0f, 0f, 1f / 60f) } }
            repeat(steps) { s.step(0f, 0f, 1f / 60f) }
            return s
        }
        val queasy = scene.render(F, sim(6, 10))
        val throwing = scene.render(F, sim(9, 50))
        val after = scene.render(F, sim(9, 260))

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 18f }
        val gap = 10; val lh = 26
        val sheet = Bitmap.createBitmap(3 * (F + gap), 3 * (F + lh + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF2A2A2E.toInt())
        fun cell(row: Int, col: Int, label: String, draw: (Canvas) -> Unit) {
            val b = Bitmap.createBitmap(F, F, Bitmap.Config.ARGB_8888)
            draw(Canvas(b))
            val x = col * (F + gap); val y = row * (F + lh + gap)
            cv.drawBitmap(b, x.toFloat(), (y + lh).toFloat(), null)
            cv.drawText(label, x + 4f, y + 19f, text)
        }

        // ---- A: the paper bag
        cell(0, 0, "A. зелёный — летит с пакетиком") { c -> c.drawBitmap(queasy, 0f, 0f, null); ghost(context, c, 290f, 70f, 0.9f); bag(c, 255f, 150f, 0.8f, -20f) }
        cell(0, 1, "A. держит пакет у рта") { c -> c.drawBitmap(throwing, 0f, 0f, null); bag(c, 180f, 205f, 1.25f, 0f); ghost(context, c, 268f, 112f, 0.9f) }
        cell(0, 2, "A. гладит: «ну-ну, всё»") { c -> c.drawBitmap(after, 0f, 0f, null); ghost(context, c, 195f, 34f, 0.9f); bag(c, 300f, 285f, 0.9f, 10f, full = true); say(c, "ну-ну, всё", 150f, 40f) }

        // ---- B: seasick too
        cell(1, 0, "B. смотрит — и его мутит") { c -> c.drawBitmap(queasy, 0f, 0f, null); ghost(context, c, 290f, 80f, 0.9f, green = 0.5f) }
        cell(1, 1, "B. его рвёт строчками") { c -> c.drawBitmap(throwing, 0f, 0f, null); ghost(context, c, 290f, 80f, 0.9f, green = 1f, dizzy = true); lines(c, 262f, 148f) }
        cell(1, 2, "B. оба без сил") { c -> c.drawBitmap(after, 0f, 0f, null); ghost(context, c, 292f, 236f, 0.9f, green = 0.7f, dizzy = true, lying = true); say(c, "ууух…", 300f, 220f) }

        // ---- C: the mop, over the real full-screen sick
        val dm = context.resources.displayMetrics
        val pw = dm.widthPixels; val ph = dm.heightPixels
        val spot = Rect(pw / 4, ph * 2 / 5, pw * 3 / 4, ph * 2 / 5 + pw / 2)
        val splash = SickSplash(spot, 130f, 130f, 4242)
        fun screen(t: Float, wipe: Float, gx: Float, gy: Float, mop: Boolean, label: String, col: Int) = cell(2, col, label) { c ->
            val full = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
            val fc = Canvas(full)
            // a home screen under it: a calm gradient and the widget's own card
            fc.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, ph.toFloat(), 0xFF2B3550.toInt(), 0xFF141824.toInt(), android.graphics.Shader.TileMode.CLAMP) })
            fc.drawBitmap(after, null, spot, null)
            splash.draw(fc, t, pw, ph)
            // the part he has wiped: the home screen again
            if (wipe > 0f) {
                fc.save(); fc.clipRect(0f, 0f, pw * wipe, ph.toFloat())
                fc.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, ph.toFloat(), 0xFF2B3550.toInt(), 0xFF141824.toInt(), android.graphics.Shader.TileMode.CLAMP) })
                fc.drawBitmap(after, null, spot, null); fc.restore()
            }
            // the square around the widget
            val side = (pw * 0.9f).toInt(); val cx = spot.centerX(); val cy = spot.centerY()
            val crop = Rect(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2)
            c.drawBitmap(full, crop, Rect(0, 0, F, F), null)
            if (mop) { ghost(context, c, gx, gy, 0.9f); mop(c, gx - 10f, gy + 70f) }
        }
        screen(2.6f, 0f, 330f, 40f, false, "C. рвота на весь экран", 0)
        screen(2.6f, 0.35f, 150f, 120f, true, "C. летит со шваброй и трёт", 1)
        screen(2.6f, 0.75f, 280f, 150f, true, "C. почти чисто: «блестит!»", 2)

        val out = File(context.getExternalFilesDir(null), "sick_guest_mock.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("AdventCheck", "sick guest mock: ${out.absolutePath}")
    }

    /** Glitch at (x, y) = his head's top centre, drawn by the app's own miniGhost; [green] tints him seasick. */
    private fun ghost(context: Context, c: Canvas, x: Float, y: Float, s: Float, green: Float = 0f, dizzy: Boolean = false, lying: Boolean = false) {
        val ink = Ink().apply { miniGhost(context, k(60f), k(10f), s, k(1.3f), k(0f)) }
        val b = InkWidgets.picture(ink, FloatArray(4), 120f, 120f, 1f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (green > 0f) p.colorFilter = PorterDuffColorFilter(Color.argb((150 * green).toInt(), 120, 200, 60), PorterDuff.Mode.SRC_ATOP)
        c.save(); c.translate(x - 60f, y - 10f)
        if (lying) c.rotate(-80f, 60f, 60f)
        c.drawBitmap(b, null, RectF(0f, 0f, 120f, 120f), p)
        if (dizzy) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0xFF1A1A1A.toInt() }
            for (ex in listOf(51f, 69f)) for (r in listOf(2.5f, 5f)) c.drawArc(RectF(ex - r, 36f - r, ex + r, 36f + r), r * 40f, 270f, false, sp)
        }
        c.restore()
    }

    private fun bag(c: Canvas, x: Float, y: Float, s: Float, deg: Float, full: Boolean = false) {
        c.save(); c.translate(x, y); c.rotate(deg); c.scale(s, s)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0x55000000; c.drawRoundRect(RectF(-20f, -24f, 26f, 32f), 6f, 6f, p)
        val body = Path().apply { moveTo(-24f, -26f); lineTo(24f, -26f); lineTo(if (full) 30f else 22f, 30f); lineTo(if (full) -30f else -22f, 30f); close() }
        p.color = 0xFFD7B27A.toInt(); c.drawPath(body, p)
        p.color = 0xFFC49A5E.toInt(); c.drawRect(-24f, -26f, 24f, -18f, p)
        p.color = 0xFFE8C996.toInt(); c.drawRect(-24f, -26f, -14f, 30f, p)
        if (full) { p.color = 0xFFB9D85A.toInt(); c.drawCircle(0f, -27f, 6f, p) }
        c.restore()
    }

    private fun mop(c: Canvas, x: Float, y: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFB07A3E.toInt(); p.strokeWidth = 6f; p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x + 30f, y - 40f, x - 10f, y + 40f, p)
        p.color = 0xFFEDEDED.toInt(); p.strokeWidth = 4f
        for (i in -5..5) c.drawLine(x - 10f, y + 40f, x - 10f + i * 4f, y + 66f + (i % 2) * 4f, p)
        p.color = 0x553FA6E0; c.drawCircle(x - 18f, y + 72f, 14f, p)
    }

    /** Glitch's own sick: short ultraviolet and green bars flying out. */
    private fun lines(c: Canvas, x: Float, y: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = intArrayOf(0xFFB03DFF.toInt(), 0xFFB9D85A.toInt(), 0xFFFFFFFF.toInt())
        for (i in 0 until 9) {
            p.color = colors[i % 3]
            val d = i * 13f
            c.drawRoundRect(RectF(x - d - 16f, y + (i % 3) * 8f + d * 0.25f, x - d, y + (i % 3) * 8f + d * 0.25f + 4f), 2f, 2f, p)
        }
    }

    private fun say(c: Canvas, text: String, rightX: Float, y: Float) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; color = 0xFF111111.toInt(); isFakeBoldText = true }
        val w = tp.measureText(text) + 20f
        c.drawRoundRect(RectF(rightX - w, y - 16f, rightX, y + 10f), 13f, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2F1EFE9.toInt() })
        c.drawText(text, rightX - w + 10f, y + 2f, tp)
    }
}
