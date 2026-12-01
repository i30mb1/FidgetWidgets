package n7.fidgetwidgets.ghost

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.MotionEvent
import n7.fidgetwidgets.engine.ScreenFx
import n7.fidgetwidgets.engine.WidgetSpot
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.sin
import n7.fidgetwidgets.ink.sin

/**
 * Glitch's digital sick (the owner, 01.12.2026): every third time «Укачало» throws up, Glitch at home on his clock can't
 * take it either. He looks round ("ой…"), squeezes, and out of his
 * mouth: his own glowing bars, that stack up on the floor of his card and are sucked back in (board variant A). Where the
 * full-screen moments are allowed ([ScreenFx]) it also comes out of his widget onto the glass ([Splash]).
 * The widget part is drawn by the ghost's own document from its first moments ([Ink.ghostVomit], `V(E.ST)`).
 */
object GhostVomit {
    /** How long the widget part lasts, s. */
    const val LEN = 4.4f
    /** Every this many times the sick widget throws up. */
    const val EVERY = 3

    private fun prefs(context: Context) = context.getSharedPreferences("ghost_vomit", Context.MODE_PRIVATE)

    /** A ghost document made now plays his sick from its first moment. */
    fun vomiting(context: Context) = System.currentTimeMillis() - prefs(context).getLong("at", 0L) < 1_500L

    /**
     * «Укачало» has just begun to throw up ([splashShown]: over the whole screen as well, which must end first: there is
     * one full-screen window). Every [EVERY]th time, with Glitch at home, he answers in kind.
     */
    fun onSick(context: Context, splashShown: Boolean) {
        val p = prefs(context)
        val n = p.getInt("n", 0) + 1
        p.edit().putInt("n", n).apply()
        if (n % EVERY != 0) return
        val app = context.applicationContext
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ start(app) }, if (splashShown) 5_500L else 900L)
    }

    /** Debug self-check only: a document made in the next moment draws his sick, nothing is sent or shown. */
    fun pretend(context: Context, on: Boolean) = prefs(context).edit().putLong("at", if (on) System.currentTimeMillis() else 0L).apply()

    /** Now, whatever the count (also the debug `AdventCheck --es guest ghostvomitlive`). */
    fun start(context: Context) {
        if (!Visits.lives(context) || Visits.away(context).isNotEmpty() || Visits.peeking(context)) return
        prefs(context).edit().putLong("at", System.currentTimeMillis()).apply()
        android.util.Log.i("GhostVomit", "Glitch throws up too")
        kotlin.concurrent.thread(name = "ghost-vomit") { GhostDef.refresh(context); GhostWideDef.refresh(context) }
        if (Ghosts.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0.6f, 30L, 120), Triple(1.0f, 60L, 200), Triple(1.6f, 50L, 180)))
        // over the screen: out of his widget, if the home screen has told where it is (a tap on it)
        WidgetSpot.latest(context, "ghostwide", "ghost")?.let { (key, spot) ->
            ScreenFx.show(context, startAt = 0f, kind = "ghostvomit") { Splash(spot, key == "ghostwide", GhostArt.look(Ghosts.style(context)).bars[0].map { it.bmp }, (System.currentTimeMillis() % 100000).toInt()) }
        }
        // the plain document back once it is over (a later document would not play it again anyway)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            kotlin.concurrent.thread(name = "ghost-vomit-end") { GhostDef.refresh(context); GhostWideDef.refresh(context) }
        }, (LEN * 1000).toLong() + 1_200L)
    }

    /** His sick in the colours of his look: paper scraps in paper, green drops in slime, else ultraviolet, lime, cyan, white. */
    fun palette(style: Int): IntArray = when (style) {
        GhostArt.PAPER -> intArrayOf(0xFFE9DCC0.toInt(), 0xFFC9A36A.toInt(), 0xFF8E6B45.toInt(), 0xFFF6F0E2.toInt())
        GhostArt.SLIME -> intArrayOf(0xFF9BE15D.toInt(), 0xFF5BBF3A.toInt(), 0xFFD6FF8A.toInt(), 0xFF3E8F2A.toInt())
        GhostArt.GOLD -> intArrayOf(0xFFFFD45A.toInt(), 0xFFE0A526.toInt(), 0xFFFFF1B8.toInt(), 0xFFB07A1A.toInt())
        else -> intArrayOf(0xFFB03DFF.toInt(), 0xFFB9D85A.toInt(), 0xFF57E3FF.toInt(), 0xFFF4F1FF.toInt())
    }

    /** How he squeezes while it comes: a heave, then a long push (multiply his height; his width by its inverse). */
    fun squash(st: X): X = k(1f) - bump(st, 0.25f, 0.5f, 0.62f, 0.8f) * 0.12f + bump(st, 0.8f, 0.9f, 2.3f, 2.6f) * 0.05f

    /**
     * The widget part (variant A of the board, the owner 01.12.2026: "своими строчками"): his own glowing tail bars pour out
     * of his mouth in a wavy ribbon, stack up on the floor of the card a little askew, then get sucked back into him top
     * first, like a rewind. [st] seconds since the document began; ([hx], [hy]) the top of his head; [floor] where the
     * stack stands; [reach] how far out it stands (the square card is narrower); [bars] his look's tail bars.
     */
    fun Ink.ghostVomit(st: X, hx: X, hy: X, floor: Float, reach: Float, bars: List<GhostArt.Sprite>) {
        val mx = hx + 4f
        val my = hy + GhostArt.U * 1.4f
        val n = 16
        val suck = clamp01((st - 2.6f) / 0.8f)
        for (i in 0 until n) {
            val launch = 0.75f + i * 0.07f
            val q = clamp01((st - launch) / 0.55f)
            // where it lies in the stack, and how far the rewind has taken it back (the top bars first)
            val sx = mx + reach * 0.63f + (i % 3) * 4f
            val sy = floor - 6f - i * 7.5f
            val sq = clamp01(suck * 1.6f - (n - 1 - i) / n.toFloat() * 0.6f)
            val fx = mx + (sx - mx) * q + sin(q * 3.1f + i.toFloat()) * (q * -1f + 1f) * 14f
            val fy = my + 6f + (sy - my - 6f) * q - sin(q * 3.1416f) * 24f
            val x = fx + (mx - fx) * sq
            val y = fy + (my + 4f - fy) * sq
            val deg = (sin(k(i * 1.3f)) * 4f * q + (q * -1f + 1f) * sin(st * 6f + i.toFloat()) * 25f) * (sq * -1f + 1f)
            val b = bars[i % bars.size]
            val scale = (sq * -0.7f + 1f) * (reach / 150f * 0.35f + 0.65f)
            only(window(st, launch, 3.75f)) {
                at(x, y, deg, scale * 1.15f, scale * 1.4f) { image(b.bmp, b.enc, -b.w / 2f, -b.h / 2f, b.w, b.h, sq * -0.6f + 1f) }
            }
        }
        at(hx - 4f, hy - 14f) {
            only(window(st, 0.05f, 0.7f)) { ghostSay("ой…") }
            only(window(st, 3.2f, LEN)) { ghostSay("…фух, всё назад") }
        }
    }

    /**
     * Over the screen: his glowing bars come out of his widget at the viewer, each growing as it comes, and stick to the glass
     * a little askew; at the end they are sucked back into his widget, the last ones first, like a rewind. A finger knocks a
     * bar off the glass.
     */
    class Splash(private val spot: Rect, wide: Boolean, private val bars: List<android.graphics.Bitmap>, seed: Int) : ScreenFx.Scene {
        override val duration = 4.4f
        private class Bar(val go: Float, val tx: Float, val ty: Float, val len: Float, val tilt: Float, val bmp: android.graphics.Bitmap) {
            var wiped = false
        }
        private val rnd = java.util.Random(seed.toLong())
        private val mouthX = spot.centerX().toFloat() + spot.width() * (if (wide) 0.008f else 0.015f)
        private val mouthY = spot.top + spot.height() * 0.52f   // his mouth at rest: 62 + 1.4 U of the card's 260
        private var list: List<Bar>? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val rect = android.graphics.RectF()

        private fun bars(w: Int, h: Int) = list ?: List(22) { i ->
            Bar(0.9f + i * 0.05f, w * (0.1f + rnd.nextFloat() * 0.8f), h * (0.1f + rnd.nextFloat() * 0.78f), w * (0.22f + rnd.nextFloat() * 0.22f),
                (rnd.nextFloat() - 0.5f) * 24f, bars[i % bars.size])
        }.also { list = it }

        override fun draw(c: Canvas, t: Float, width: Int, height: Int) {
            val all = bars(width, height)
            for ((i, b) in all.withIndex()) {
                if (b.wiped || t < b.go) continue
                val q = ((t - b.go) / 0.45f).coerceIn(0f, 1f)
                // back into the widget at the end, the last bars first
                val back = ((t - 3.0f - (all.size - 1 - i) * 0.025f) / 0.6f).coerceIn(0f, 1f)
                val x0 = mouthX + (b.tx - mouthX) * q
                val y0 = mouthY + (b.ty - mouthY) * q - sin(q * Math.PI).toFloat() * height * 0.04f
                val x = x0 + (mouthX - x0) * back
                val y = y0 + (mouthY - y0) * back
                val len = b.len * (0.2f + 0.8f * q * q) * (1f - back * 0.9f)
                val hgt = len * b.bmp.height / b.bmp.width * 1.3f
                paint.alpha = (255 * (1f - back * 0.5f)).toInt()
                c.save(); c.translate(x, y); c.rotate(b.tilt * q * (1f - back) + (1f - q) * 30f * sin(t * 9f + i))
                rect.set(-len / 2f, -hgt / 2f, len / 2f, hgt / 2f)
                c.drawBitmap(b.bmp, null, rect, paint)
                c.restore()
            }
        }

        override fun touch(x: Float, y: Float, action: Int, t: Float) {
            if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return
            for (b in list ?: return) if (t > b.go + 0.45f && kotlin.math.abs(b.tx - x) < b.len / 2f && kotlin.math.abs(b.ty - y) < b.len * 0.12f + 24f) b.wiped = true
        }
    }
}
