package n7.fidgetwidgets.toys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.random.Random

/**
 * A coin with a temper, 2×2: ask, tap, it flies up flipping and lands on YES or NO; now and then
 * it lands on its edge. It counts the tosses quietly (no score on the face: the owner found it cluttered, 30.11.2026). Easter egg: ten tosses in a row: it rolls away on its
 * edge off one side and comes rolling back from the other, in sunglasses.
 */
class CoinWidget : InkProvider(CoinDef)

object CoinDef : InkDef("coin", 260f, 260f, CoinWidget::class.java, 940, 4330) {
    const val EGG_LEN = 4.6f
    private const val FLY = 1.2f
    private const val NEED = 10
    private const val GAP = 4f

    private object E { const val T = 0; const val TT = 1; const val RES = 2; const val YES = 3; const val NO = 4; const val EDGE = 5; const val ET = 6; const val SIZE = 7 }
    private val t = V(E.T)
    private val tt = V(E.TT)
    private val res = V(E.RES)
    private val et = V(E.ET)

    private const val HIT = FIRST
    private const val RND = FIRST + 1
    private const val NEW = FIRST + 2
    private const val RES = FIRST + 3
    private const val TOSS_AT = FIRST + 4
    private const val YES = FIRST + 5
    private const val NO = FIRST + 6
    private const val EDGE = FIRST + 7
    /** How often the coin stays on its edge. */
    private const val ON_EDGE = 0.01f
    private const val AT = FIRST + 8
    private const val NEAR = FIRST + 9
    private const val CHAIN = FIRST + 10
    private const val EGG = FIRST + 11
    private const val SLOTS = 12

    private const val BG = 0xFF141416.toInt()
    private const val LABEL = 0xFF8A8A93.toInt()
    private const val TEXT = 0xFFF4F4F5.toInt()
    private const val GOLD = 0xFFFFC94A.toInt()
    private const val GOLD_DARK = 0xFFB07A18.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)

    private fun Ink.face(word: String, color: Int) {
        ball(0f, 0f, 54f, GOLD)
        ring(k(0f), k(0f), k(44f), 3f, GOLD_DARK)
        words(word, 0f, 2f, if (word.length > 2) 30f else 36f, color, anchor = 0f, bold = true)
    }

    /** A rectangle of the art, in drawing units. */
    private class R(val x: Float, val y: Float, val w: Float, val h: Float)

    /**
     * One style's art (assets/coin/<style>): the table, the lying coin's shadow, the coin alone turning
     * about its level axis in [TURN] pictures (0: YES up, half way: NO up), the coin on its edge, sunglasses.
     */
    private class Art(val bg: Bitmap, val shadow: Bitmap, val turn: List<Bitmap>, val edge: Bitmap, val glasses: Bitmap?,
        val rTurn: R, val rShadow: R, val rEdge: R, val rGlasses: R, val px: Float, val py: Float, val ink: Int, val accent: Int, val size: Float, val lift: Float)

    private const val TURN = 24
    val STYLES = listOf("paper", "nothing")
    private val arts = arrayOfNulls<Art>(2)

    private fun art(context: Context): Art? {
        val i = Coins.style(context)
        arts[i]?.let { return it }
        val dir = "coin/" + STYLES[i]
        fun bmp(name: String): Bitmap? = try { context.assets.open("$dir/$name.webp").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        return try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val k = w / m.getDouble("frame").toFloat()
            fun r(name: String) = m.getJSONObject(name).let { R(it.getDouble("x").toFloat() * k, it.getDouble("y").toFloat() * k, it.getDouble("w").toFloat() * k, it.getDouble("h").toFloat() * k) }
            val e = m.getJSONObject("edge")
            Art(bmp("bg")!!, bmp("shadow")!!, List(TURN) { bmp("turn_%02d".format(it))!! }, bmp("edge")!!, bmp("glasses"),
                r("turn"), r("shadow"), r("edge"), if (m.has("glasses")) r("glasses") else R(0f, 0f, 1f, 1f), e.getDouble("px").toFloat() * k, e.getDouble("py").toFloat() * k,
                if (i == 0) 0xFF45312A.toInt() else 0xFF9A9AA2.toInt(), if (i == 0) 0xFFB8432F.toInt() else 0xFFB03DFF.toInt(), if (i == 0) 1f else 0.82f, if (i == 0) 54f else 40f).also { arts[i] = it }
        } catch (e: Exception) { null }
    }

    /** The coin as the art has it: the real coin turning (pictures), carried up and down by formulas. */
    private fun draw(context: Context, s: IntArray): Ink {
        val a = art(context) ?: return plain(s)
        return Ink().apply {
            image(a.bg, 0f, 0f, w, h)
            val egg = window(et, 0f, EGG_LEN)
            val flying = window(tt, 0f, FLY)
            val edge = 1f - step(abs(res - 2f) - 0.5f)
            val u = clamp01(tt / FLY)
            val air = sin(u * PI.toFloat())
            // whole turns, then half a turn more for NO, a quarter more for the edge; the picture nearest the angle shows
            val steps = (1f - step(abs(res - 1f) - 0.5f)) * (TURN / 2f) + edge * (TURN / 4f) + TURN * 4f
            val idx = n7.fidgetwidgets.ink.floor(u * steps + 0.5f) % TURN.toFloat()
            val cx = a.rTurn.x + a.rTurn.w / 2f
            val cy = a.rTurn.y + a.rTurn.h / 2f
            val standing = (1f - flying) * edge
            val last = step(et - 3.4f)
            fun coin(only: Int? = null) {
                for (i in 0 until TURN) if (only == null || only == i)
                    only(if (only != null) k(1f) else 1f - step(abs(idx - i.toFloat()) - 0.5f)) { image(a.turn[i], -a.rTurn.w / 2f, -a.rTurn.h / 2f, a.rTurn.w, a.rTurn.h) }
            }
            fun onEdge(x: X, lean: X) = at(x + a.px, k(a.py), lean) { image(a.edge, a.rEdge.x - a.px, a.rEdge.y - a.py, a.rEdge.w, a.rEdge.h) }
            // the coin and its shadow, at the style's size about the resting place
            at(k(cx * (1f - a.size)), k((cy + 24f) * (1f - a.size)), null, k(a.size)) {
            // the shadow shrinks and pales as the coin goes up
            val sx = a.rShadow.x + a.rShadow.w / 2f
            val sy = a.rShadow.y + a.rShadow.h / 2f
            gate(1f - egg * (1f - last), sx, sy) {
                at(k(sx), k(sy), null, k(1f) - air * 0.38f) { image(a.shadow, -a.rShadow.w / 2f, -a.rShadow.h / 2f, a.rShadow.w, a.rShadow.h, k(1f) - air * 0.55f - standing * 0.5f) }
            }
            gate(1f - egg, cx, cy) {
                gate(standing, cx, cy) {
                    onEdge(k(0f), sin(t * 5f) * 3f + spring(tt - FLY, 16f, 3f) * 14f)
                }
                gate(1f - standing, cx, cy) {
                    // up it goes (and nearer: it grows), down it comes, a small bounce and a squash on landing
                    val land = spring(tt - FLY, 20f, 6f)
                    at(k(cx), k(cy) - air * a.lift + land * -5f, null, k(1f) + air * 0.16f + land * 0.03f, k(1f) + air * 0.16f - land * 0.05f) { coin() }
                }
            }
            }
            gate(standing * (1f - egg), 130f, 220f) { words("РЕБРО!", w / 2f, 222f, 20f, a.accent, anchor = 0f, bold = true) }
            // ---- the egg: off it rolls on its edge, back it comes from the other side, and lies down in sunglasses
            at(k(cx * (1f - a.size)), k((cy + 24f) * (1f - a.size)), null, k(a.size)) { gate(egg) {
                val out = smooth(et / 1.3f)
                val back = smooth((et - 1.8f) / 1.5f)
                gate(window(et, 0f, 1.5f), cx, cy) { onEdge(out * 230f, sin(et * 14f) * 5f + out * 10f) }
                gate(window(et, 1.8f, 3.4f), cx, cy) { onEdge((1f - back) * -230f, sin(et * 14f) * 5f * (1f - back)) }
                gate(last, cx, cy) {
                    val pop = spring(et - 3.4f, 14f, 4f)
                    at(k(cx), k(cy) + pop * -8f, null, k(1f) + pop * 0.06f) {
                        coin(0)
                        a.glasses?.let { g ->
                            val drop = (1f - smooth((et - 3.5f) / 0.35f)) * -60f
                            at(k(0f), drop) { image(g, a.rGlasses.x - cx, a.rGlasses.y - cy, a.rGlasses.w, a.rGlasses.h, smooth((et - 3.45f) / 0.2f)) }
                        }
                    }
                }
            } }
            gate(egg * last, 130f, 240f) { words("Всё, я отдыхаю", w / 2f, 244f, 16f, a.accent, anchor = 0f) }
        }
    }

    /** The old code-drawn coin: only if the art is missing. */
    private fun plain(s: IntArray): Ink = Ink().apply {
        box(0f, 0f, w, h, 0f, BG)
        words("МОНЕТКА", 22f, 34f, 20f, LABEL)
        val egg = window(et, 0f, EGG_LEN)
        val flying = window(tt, 0f, FLY)
        val edge = 1f - step(abs(res - 2f) - 0.5f)
        // up and down, flipping; it lands on the face the result says
        val u = clamp01(tt / FLY)
        val y = k(128f) - sin(u * PI.toFloat()) * 92f
        val turns = (8f * PI.toFloat()) + (1f - step(abs(res - 1f) - 0.5f)) * PI.toFloat()
        val ang = u * turns
        val sy = abs(cos(ang)) * 0.92f + 0.08f
        val front = step(cos(ang))
        gate(1f - egg, 130f, 128f) {
            at(130f, 214f, null, k(1f) - sin(u * PI.toFloat()) * 0.5f, k(0.25f)) { circle(0f, 0f, 56f, Ink.SHADOW) }
            // on its edge: a thin coin standing, wobbling
            gate((1f - flying) * edge, 130f, 150f) {
                at(k(130f), k(150f), sin(t * 5f) * 4f) { box(-7f, -54f, 14f, 108f, 6f, GOLD_DARK); box(-4f, -52f, 5f, 104f, 3f, GOLD) }
                words("РЕБРО!", 130f, 228f, 22f, RED, anchor = 0f, bold = true)
            }
            gate(1f - (1f - flying) * edge, 130f, 128f) {
                at(k(130f), y + spring(tt - FLY, 20f, 6f) * -6f, null, k(1f), sy) {
                    gate(front, 0f, 0f) { face("ДА", 0xFF2E8A4E.toInt()) }
                    gate(1f - front, 0f, 0f) { face("НЕТ", RED) }
                }
            }
        }
        // ---- the egg: off it rolls, and back it comes in sunglasses
        gate(egg) {
            val out = smooth(et / 1.3f)
            val back = smooth((et - 1.8f) / 1.6f)
            val x = lerp(130f, 330f, out) * (1f - step(et - 1.6f)) + lerp(-80f, 130f, back) * step(et - 1.6f)
            val sc = k(1f) + step(et - 1.6f) * bump(et, 1.8f, 2.6f, 3.4f, 4.2f) * 0.3f
            at(x, k(150f), x * 3f, sc) {
                box(-10f, -56f, 20f, 112f, 8f, GOLD_DARK)
                box(-6f, -54f, 8f, 108f, 4f, GOLD)
                for (i in -2..2) line(k(-8f), k(i * 20f), k(8f), k(i * 20f), 2f, GOLD_DARK)
            }
            gate(step(et - 1.6f), 130f, 150f) {
                at(x, k(110f) + spring(et - 3.4f, 10f, 3f) * 6f, null, sc) {
                    circle(-14f, 0f, 11f, 0xFF050506.toInt()); circle(14f, 0f, 11f, 0xFF050506.toInt())
                    line(k(-4f), k(-2f), k(4f), k(-2f), 3f, 0xFF050506.toInt())
                    circle(-18f, -4f, 3f, 0x99FFFFFF.toInt()); circle(10f, -4f, 3f, 0x99FFFFFF.toInt())
                }
            }
            gate(window(et, 3.4f, 4.4f), 130f, 220f) { words("Всё, я отдыхаю", 130f, 236f, 17f, GOLD, anchor = 0f) }
        }
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray =
        InkDoc.build(
            profile, w, h, "Coin", SLOTS, draw(context, intArrayOf(0, 0, 0)), BG, if (homeScreen) touchActionId() else null,
            update = {
                set(HIT, v(T1) * step(clock - v(TOSS_AT) + (SHIFT - FLY)) * step(clock - v(EGG) + (SHIFT - EGG_LEN)))
                set(RND, rand(clock))
                // 0: yes, 1: no, 2: on its edge: one in a hundred (was one in twenty, "too often" in the feedback, 17.12.2026)
                set(NEW, (step(v(RND) - ON_EDGE) * -1f + 1f) * 2f + step(v(RND) - ON_EDGE) * step(v(RND) - (1f + ON_EDGE) / 2f))
                set(RES, v(RES) + v(HIT) * (v(NEW) - v(RES)))
                set(TOSS_AT, v(TOSS_AT) + v(HIT) * (clock + SHIFT - v(TOSS_AT)) - v(n7.fidgetwidgets.ink.InkDoc.BACK))   // back an hour with the clock, or after the hour turned no toss for up to an hour
                set(YES, v(YES) + v(HIT) * eq(v(NEW), 0f))
                set(NO, v(NO) + v(HIT) * eq(v(NEW), 1f))
                set(EDGE, v(EDGE) + v(HIT) * eq(v(NEW), 2f))
                eggChain(HIT, AT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
            },
            values = {
                // the score is the document's own (its tosses are its own random)
                arrayOf(clock, stored(clock - v(TOSS_AT) + SHIFT + back), v(RES), v(YES), v(NO), v(EDGE), stored(clock - v(EGG) + SHIFT + back))
            },
        )

    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var tossAt = -100f
    private var result = 0
    private val random = Random(System.nanoTime())

    override fun ink(context: Context) = draw(context, Coins.score(context))
    override fun env(context: Context, t: Float) = FloatArray(E.SIZE).also {
        it[E.T] = t; it[E.TT] = t - tossAt; it[E.RES] = result.toFloat(); it[E.ET] = t - chain.eggAt
    }
    override fun moving(t: Float) = t - tossAt < FLY + 0.4f || chain.playing(t)

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        if (t - tossAt < FLY || chain.playing(t)) return
        tossAt = t
        val r = random.nextFloat()
        result = if (r < ON_EDGE) 2 else if (r < (1f + ON_EDGE) / 2f) 0 else 1
        Coins.add(context, result)
        val egg = chain.hit(t)
        if (!Coins.haptics(context)) return
        if (egg) InkWidgets.buzz(context, listOf(Triple(0f, 1200L, 40), Triple(1.8f, 1500L, 40), Triple(3.4f, 40L, 200)))
        else InkWidgets.buzz(context, listOf(Triple(0f, 14L, 200), Triple(FLY, 30L, 255), Triple(FLY + 0.12f, 14L, 120)))
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(tt: Float, res: Float, et: Float = 100f) = FloatArray(E.SIZE).also { it[E.T] = 10f; it[E.TT] = tt; it[E.RES] = res; it[E.ET] = et }
        val out = arrayListOf("покой" to e(10f, 0f), "летит" to e(0.35f, 1f), "летит" to e(0.8f, 1f), "НЕТ" to e(3f, 1f), "ребро" to e(3f, 2f))
        for (x in listOf(0.6f, 1.4f, 2.2f, 3.0f, 3.8f)) out += "яйцо $x" to e(10f, 0f, x)
        return out
    }
}

object Coins {
    private fun prefs(context: Context) = context.getSharedPreferences("coin", Context.MODE_PRIVATE)
    /** 0: paper, 1: Nothing hardware. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    fun score(context: Context) = intArrayOf(prefs(context).getInt("yes", 0), prefs(context).getInt("no", 0), prefs(context).getInt("edge", 0))
    fun add(context: Context, result: Int) {
        val key = listOf("yes", "no", "edge")[result]
        prefs(context).edit().putInt(key, prefs(context).getInt(key, 0) + 1).apply()
    }
}
