package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Log
import n7.fidgetwidgets.ghost.GhostWideDef
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.k
import java.io.File
import kotlin.math.sin

/**
 * Design board only (`AdventCheck --es guest ghostvomit`): every third time «Укачало» throws up, Glitch at home on his
 * clock throws up too, digitally: a stream of characters, pixels and scan lines out of his mouth that falls and piles up
 * into a pixel puddle, then crumbles into lines. Drawn over his real wide widget (the clock and card as they are, him by
 * the app's own miniGhost); files/ghost_vomit_mock.png.
 */
object GhostVomitMock {
    private const val W = 520
    private const val H = 260
    private val UV = 0xFFB03DFF.toInt()
    private val LIME = 0xFFB9D85A.toInt()
    private val CYAN = 0xFF57E3FF.toInt()
    private val WHITE = 0xFFF4F1FF.toInt()
    private val GLYPHS = listOf("0", "1", "#", "%", "@", "&", "▓", "░", "▚", "?", "!", "<", ">", "/")

    fun run(context: Context) {
        // his widget without him: his place pushed off the card, the clock and its card stay (drawn as if he were at home)
        val was = n7.fidgetwidgets.ghost.Visits.away(context)
        n7.fidgetwidgets.ghost.Visits.pretend(context, ""); n7.fidgetwidgets.ghost.Visits.anywhere = true
        val ink = try { GhostWideDef.ink(context) } finally { n7.fidgetwidgets.ghost.Visits.pretend(context, was); n7.fidgetwidgets.ghost.Visits.anywhere = false }
        val bare = GhostWideDef.samples(context).first().second.copyOf().also { e -> e[1] = -900f; for (kk in 0 until 4) e[3 + kk] = -900f }
        val back = InkWidgets.picture(ink, bare, W.toFloat(), H.toFloat(), 1f)

        val frames = listOf(
            Frame("1. «Укачало» рвёт в 3-й раз — Глитч косится", 0.0f, green = 0.15f, say = "ой…"),
            Frame("2. зеленеет, позыв", 0.35f, green = 0.6f, squash = 0.88f),
            Frame("3. цифровой блевок", 0.8f, green = 0.8f, squash = 1.06f, stream = 0.55f),
            Frame("4. ещё волна, лужа из пикселей", 1.4f, green = 0.7f, squash = 1.04f, stream = 1f, puddle = 0.6f),
            Frame("5. лужа рассыпается строчками", 2.4f, green = 0.35f, puddle = 1f, crumble = 0.6f),
            Frame("6. «это от соседа…»", 3.2f, green = 0.1f, crumble = 1f, say = "это от соседа…"),
        )
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 18f }
        val gap = 10; val lh = 26
        val sheet = Bitmap.createBitmap(2 * (W + gap), 3 * (H + lh + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF2A2A2E.toInt())
        frames.forEachIndexed { i, f ->
            val b = back.copy(Bitmap.Config.ARGB_8888, true)
            draw(context, Canvas(b), f)
            val x = (i % 2) * (W + gap); val y = (i / 2) * (H + lh + gap)
            cv.drawBitmap(b, x.toFloat(), (y + lh).toFloat(), null)
            cv.drawText(f.label, x + 4f, y + 19f, text)
        }
        val out = File(context.getExternalFilesDir(null), "ghost_vomit_mock.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("AdventCheck", "ghost vomit mock: ${out.absolutePath}")
    }

    private class Frame(val label: String, val t: Float, val green: Float = 0f, val squash: Float = 1f, val stream: Float = 0f,
                        val puddle: Float = 0f, val crumble: Float = 0f, val say: String? = null)

    private fun draw(context: Context, c: Canvas, f: Frame) {
        val gx = 300f; val gy = 50f                  // the top of his head, a little right of the middle (the clock is behind)
        val mouthX = gx; val mouthY = gy + 52f * 1.4f
        val floor = 236f
        val rnd = java.util.Random(7)
        // the puddle first (he hovers over it)
        if (f.puddle > 0f) {
            val p = Paint()
            val cells = (110 * f.puddle).toInt()
            for (i in 0 until cells) {
                val px = mouthX - 40f + rnd.nextFloat() * 200f
                val row = rnd.nextInt(4)
                val gone = f.crumble > 0f && rnd.nextFloat() < f.crumble
                if (gone) continue
                p.color = listOf(UV, LIME, CYAN, WHITE)[rnd.nextInt(4)]
                c.drawRect(px, floor - row * 8f, px + 8f, floor - row * 8f + 8f, p)
            }
            // crumbling: the puddle turns into scan lines drifting up and fading
            if (f.crumble > 0f) for (i in 0 until 7) {
                p.color = Color.argb((200 * (1f - f.crumble * 0.7f)).toInt(), 0xB0, 0x3D, 0xFF)
                val y = floor - 10f - i * 9f - f.crumble * 30f
                val w = 30f + (i * 37 % 90)
                c.drawRect(mouthX - w / 2 + sin(i * 2.1f) * 30f, y, mouthX + w / 2 + sin(i * 2.1f) * 30f, y + 3f, p)
            }
        }
        // him: his own sprite by miniGhost, tinted green as he gets sick, squashed on a heave
        val ink = Ink().apply { miniGhost(context, k(80f), k(10f), 1f, k(1.3f + f.t), k(if (f.stream > 0f) 0.25f else 0f)) }
        val g = InkWidgets.picture(ink, FloatArray(4), 160f, 170f, 1f)
        val gp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (f.green > 0f) gp.colorFilter = PorterDuffColorFilter(Color.argb((170 * f.green).toInt(), 120, 205, 60), PorterDuff.Mode.SRC_ATOP)
        c.save(); c.translate(gx - 80f, gy - 10f); c.scale(1f / f.squash, f.squash, 80f, 160f)
        c.drawBitmap(g, 0f, 0f, gp)
        c.restore()
        // the stream: glyphs and pixels out of the mouth, falling in an arc towards the floor, bigger as they come
        if (f.stream > 0f) {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
            val p = Paint()
            val n = (70 * f.stream).toInt()
            for (i in 0 until n) {
                val q = (i % 35) / 35f
                val lane = if (i < 35) 0f else 1f
                val x = mouthX + 10f + q * (110f + lane * 40f) + sin(i * 1.7f) * (6f + q * 18f)
                val y = mouthY + 2f - q * (1f - q) * 60f + q * q * (floor - mouthY + 10f) + lane * 6f
                val col = listOf(UV, LIME, CYAN, WHITE)[i % 4]
                if (i % 3 == 0) { p.color = col; c.drawRect(x, y, x + 7f + q * 9f, y + 7f + q * 9f, p) }
                else {
                    tp.color = col; tp.textSize = 16f + q * 16f
                    // a little RGB split, as his glitch does
                    tp.alpha = 120; tp.color = 0x99FF3DBE.toInt(); c.drawText(GLYPHS[i % GLYPHS.size], x - 1.5f, y, tp)
                    tp.color = col; c.drawText(GLYPHS[i % GLYPHS.size], x, y, tp)
                }
            }
            // a few scan lines torn off him
            p.color = 0x99B03DFF.toInt()
            for (i in 0 until 3) c.drawRect(gx - 60f + i * 14f, mouthY - 20f + i * 11f, gx + 40f + i * 9f, mouthY - 18f + i * 11f, p)
        }
        f.say?.let { say(c, it, gx - 20f, gy - 6f) }
    }

    private fun say(c: Canvas, text: String, rightX: Float, y: Float) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; color = 0xFF111111.toInt(); isFakeBoldText = true }
        val w = tp.measureText(text) + 20f
        c.drawRoundRect(RectF(rightX - w, y - 16f, rightX, y + 9f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2F1EFE9.toInt() })
        c.drawText(text, rightX - w + 10f, y + 2f, tp)
    }
}
