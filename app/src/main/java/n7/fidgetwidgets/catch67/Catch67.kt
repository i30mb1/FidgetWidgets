package n7.fidgetwidgets.catch67

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.PI
import kotlin.random.Random

/**
 * Catch 6-7, 4×2: a board of two big digits flips to a new number a few times a second; when it
 * shows 67, slap it before it flips again. A catch: the streak grows, the board flips faster, the
 * mascot cheers. A slap at any other number, or a 67 that got away: the streak is gone. A small
 * new prize on the shelf every day, and an easter egg at seven in a row.
 *
 * All of the game lives in the document's memory (which number is on, when it flipped, the streak),
 * so it plays on a home screen with the app closed; the app keeps its own copy for older phones.
 */
class Catch67Widget : InkProvider(Catch67Def)
class Catch67SqWidget : InkProvider(Catch67SqDef)

/** The same game on a 2×2 square: the board fills it, the lamps above; it shares the picture set and the app's copy of the game. */
object Catch67SqDef : InkDef("catch67sq", 260f, 260f, Catch67SqWidget::class.java, 1300, 4510) {
    override val daily = true
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = Catch67Def.build(context, profile, if (homeScreen) touchActionId() else null, true)
    override fun ink(context: Context) = Catch67Def.inkFor(context, true)
    override fun env(context: Context, t: Float) = Catch67Def.env(context, t)
    override fun moving(t: Float) = Catch67Def.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = Catch67Def.tapAt(context, x, y, true)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = Catch67Def.tapWith(context, x, y, extra)
    override fun samples(context: Context) = Catch67Def.samples(context)
    override fun tapZones(context: Context) = Catch67Def.zonesFor(context, true)
}

object Catch67Def : InkDef("catch67", 520f, 260f, Catch67Widget::class.java, 1280, 4500) {
    const val DAILY = 8
    const val EGG_LEN = 4.5f
    const val EGG_STREAK = 7
    /** The board stays on one number this long with no streak, and at least this long with a long one. */
    private const val SLOW = 0.8f
    private const val FAST = 0.34f
    private const val QUICKER = 0.045f
    private const val CHANCE = 0.2f
    private const val FLIP = 0.11f
    private val DAYS = listOf("balloon", "ticket", "cup", "bell", "dice", "star", "bear", "crown")

    private object E {
        const val T = 0; const val SEC = 1; const val NUM = 2; const val FLIP = 3; const val STREAK = 4; const val BEST = 5
        const val OK = 6; const val BAD = 7; const val ET = 8; const val POKE = 9
        const val DAY = 10
        const val SIZE = DAY + Catch67Def.DAILY
    }
    private val t = V(E.T)
    private val sec = V(E.SEC)
    private val et = V(E.ET)

    private const val TICK_AT = FIRST      // when the board last flipped
    private const val DUE = FIRST + 1      // 1 on the frame it flips
    private const val N = FIRST + 2        // how many flips so far (feeds the dice)
    private const val R1 = FIRST + 3       // this flip's dice: is it 67, is it a look-alike
    private const val R2 = FIRST + 4
    private const val OTHER = FIRST + 5    // the number if it is not 67
    private const val NUM = FIRST + 6      // what the board shows
    private const val IS67 = FIRST + 7
    private const val CAUGHT = FIRST + 8   // this 67 is already caught
    private const val HB = FIRST + 9       // a tap on the board
    private const val GOT = FIRST + 10     // a catch
    private const val LOST = FIRST + 11    // a wrong slap, or a 67 that got away while a streak was on
    private const val STREAK = FIRST + 12
    private const val BEST = FIRST + 13
    private const val PERIOD = FIRST + 14
    private const val OK_AT = FIRST + 15
    private const val BAD_AT = FIRST + 16
    private const val EGG = FIRST + 17
    private const val HM = FIRST + 18      // a tap on the mascot
    private const val POKE_AT = FIRST + 19
    private const val D0 = FIRST + 20
    private const val LOOK = D0 + 2 * DAILY       // this flip is a look-alike
    private const val ALIKE = LOOK + 1            // which look-alike
    private const val SIX = LOOK + 2              // this flip is 67
    private const val SLOTS = 23 + 2 * DAILY

    // =========================================================================================== the art (assets/catch67/<style>, docs/mockups/catch67-contract.md)
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float, val n: Map<String, Float>) {
        operator fun get(key: String) = n[key] ?: 0f
    }
    private class Art(val p: Map<String, Pic>, val big: List<Pic>, val digits: List<Pic>, val days: List<Pic>, val box: Map<String, Map<String, Float>>, val ink: Int, val accent: Int, val square: Map<String, Map<String, Float>>?, val bgSq: Pic?) { operator fun get(name: String) = p[name] }
    val STYLES = listOf("paper", "nothing")
    private val arts = HashMap<String, Art?>()

    private fun art(context: Context): Art? {
        val dir = "catch67/" + STYLES[Catches.style(context)]
        if (arts.containsKey(dir)) return arts[dir]
        val art = try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val u = w / m.getDouble("frame").toFloat()
            fun nums(o: JSONObject?) = o?.keys()?.asSequence()?.toList()?.associateWith { o.getDouble(it).toFloat() * u } ?: emptyMap()
            fun pic(file: String, o: JSONObject?): Pic {
                val bytes = context.assets.open("$dir/$file.webp").use { it.readBytes() }
                val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val n = nums(o)
                return Pic(b, EncodedImage(bytes, b.width, b.height), n["w"] ?: w, n["h"] ?: h, n)
            }
            val mascot = m.getJSONObject("mascot")
            val parts = HashMap<String, Pic>()
            parts["bg"] = pic("bg", null)
            for (name in listOf("glow", "flash_ok", "flash_bad", "coin")) parts[name] = pic(name, m.getJSONObject(name))
            parts["m_body"] = pic("m_body", mascot.getJSONObject("body"))
            for (name in listOf("m_head", "m_head_joy", "m_head_sad")) parts[name] = pic(name, mascot.getJSONObject("head"))
            parts["m_arm_a"] = pic("m_arm_a", mascot.getJSONObject("arm_a"))
            parts["m_arm_b"] = pic("m_arm_b", mascot.getJSONObject("arm_b"))
            for (name in listOf("lamp_on", "lamp_off")) parts[name] = pic(name, m.getJSONObject("lamps"))
            for (name in listOf("confetti_a", "confetti_b", "confetti_c")) parts[name] = pic(name, m.getJSONObject("confetti"))
            val days = m.getJSONObject("days")
            Art(parts, (0..9).map { pic("big_$it", m.getJSONObject("board")) }, (0..9).map { pic("digit_$it", m.getJSONObject("clock")) }, DAYS.map { pic("day_$it", days.getJSONObject(it)) },
                listOf("board", "lamps", "best", "ledge", "clock").associateWith { nums(m.getJSONObject(it)) },
                android.graphics.Color.parseColor(m.getString("ink")), android.graphics.Color.parseColor(m.getString("accent")),
                m.optJSONObject("square")?.let { q -> q.keys().asSequence().toList().associateWith { nums(q.getJSONObject(it)) } },
                try { pic("bg_sq", null) } catch (e: Exception) { null })
        } catch (e: Exception) { android.util.Log.w("Catch67", "no art in $dir, drawing plainly: $e"); null }
        arts[dir] = art
        return art
    }

    private fun Ink.pic(p: Pic, x: Float, y: Float, alpha: X? = null) = image(p.bmp, p.enc, x, y, p.w, p.h, alpha)
    /**
     * A whole number made of the set's own small digits (never plain type): its right end at [right], its
     * baseline at [base], the digits [size] of their drawn size. Leading zeros are not shown.
     */
    private fun Ink.count(a: Art, value: X, places: Int, right: Float, base: Float, size: Float, pad: Boolean = false) {
        val c = a.box["clock"] ?: return
        val dw = (c["w"] ?: 0f) * size; val dh = (c["h"] ?: 0f) * size; val step = dw + (c["gap"] ?: 0f) * size
        var tens = 1f
        for (place in 0 until places) {
            val digit = floor(value / tens) % 10f
            val x = right - dw - place * step
            val shown = if (place == 0 || pad) k(1f) else step(value - tens + 0.5f)
            for (n in 0..9) only(shown * (1f - step(abs(digit - n.toFloat()) - 0.5f))) { image(a.digits[n].bmp, a.digits[n].enc, x, base - dh * 0.86f, dw, dh) }
            tens *= 10f
        }
    }

    private fun Ink.turn(p: Pic?, deg: X?, dx: X = k(0f), dy: X = k(0f)) { if (p != null) at(dx + p["x"], dy + p["y"], deg) { pic(p, -p["px"], -p["py"]) } }

    /**
     * How far each group (board, lamps, best, ledge, mascot) is moved for the square widget. With the
     * set's own square layout (`square` in meta.json) each goes where the art puts it; without one the
     * wide scene is simply slid so that the board is in the middle, and what does not fit is left out.
     */
    private fun offs(a: Art?, sq: Boolean): Map<String, FloatArray> {
        val keys = listOf("board", "lamps", "best", "ledge", "mascot")
        if (!sq) return keys.associateWith { floatArrayOf(0f, 0f) }
        val slide = 130f - (a?.box?.get("board")?.get("x") ?: 130f)
        val q = a?.square
        return keys.associateWith { key ->
            val to = q?.get(key)
            when {
                to == null -> if (q == null && (key == "board" || key == "lamps")) floatArrayOf(slide, 0f) else floatArrayOf(9999f, 0f)
                key == "mascot" -> floatArrayOf(to["dx"] ?: 0f, to["dy"] ?: 0f)
                else -> floatArrayOf((to["x"] ?: 0f) - (a.box[key]?.get("x") ?: 0f), (to["y"] ?: 0f) - (a.box[key]?.get("y") ?: 0f))
            }
        }
    }
    private fun moved(z: FloatArray, by: FloatArray) = floatArrayOf(z[0] + by[0], z[1] + by[1], z[2], z[3])

    /** Where the board is (centre, half sizes), the mascot, and a prize on the shelf. */
    private fun board(a: Art?): FloatArray {
        val b = a?.box?.get("board") ?: return floatArrayOf(190f, 130f, 130f, 80f)
        return floatArrayOf(b["x"] ?: 190f, b["y"] ?: 130f, (b["w"] ?: 90f) + 6f, (b["h"] ?: 120f) / 2f + 6f)
    }
    private fun mascot(a: Art?): FloatArray {
        val b = a?.get("m_body") ?: return floatArrayOf(-999f, -999f, 1f, 1f)
        val hd = a["m_head"]
        val top = (hd?.let { it["y"] - it["py"] } ?: b["y"])
        return floatArrayOf(b["x"] + b.w / 2f, (top + b["y"] + b.h) / 2f, b.w / 2f + 6f, (b["y"] + b.h - top) / 2f + 4f)
    }
    private fun prize(a: Art?, i: Int): FloatArray {
        val s = a?.box?.get("ledge") ?: return floatArrayOf(-999f, -999f, 1f, 1f)
        val d = a.days[i]
        return floatArrayOf((s["x"] ?: 0f) + i * (s["step"] ?: 0f), (s["y"] ?: 0f) - d.h / 2f, d.w / 2f + 3f, d.h / 2f + 8f)
    }

    // =========================================================================================== the drawing
    fun inkFor(context: Context, sq: Boolean) = draw(context, sq)

    private fun draw(context: Context, sq: Boolean = false): Ink = Ink().apply {
        val a = art(context)
        val o = offs(a, sq)
        val lw = if (sq) 260f else w
        val prizes = Catches.things(context)
        val num = V(E.NUM); val flip = V(E.FLIP); val streak = V(E.STREAK); val best = V(E.BEST)
        val ok = V(E.OK); val bad = V(E.BAD); val poke = V(E.POKE)
        val is67 = 1f - step(abs(num - 67f) - 0.5f)
        val tens = floor(num / 10f)
        val ones = num % 10f
        val egg = window(et, 0f, EGG_LEN)
        val bz = board(a)
        // the flip: the card squashes to a line and opens again
        val open = easeOut(flip / FLIP) * 0.9f + 0.1f
        val joy = window(ok, 0f, 1.3f)
        val sad = window(bad, 0f, 1.3f) * (1f - joy)

        if (a == null) {
            box(0f, 0f, w, h, 0f, 0xFF1B1D22.toInt())
            number(num, 2, true, k(lw / 2f - 70f), k(170f), 130f, 0xFFF4F4F5.toInt(), anchor = 0f, weight = 700)
            words("подряд", 30f, 40f, 16f, 0xFF8A8A93.toInt())
            number(streak, 1, false, k(96f), k(40f), 16f, 0xFFF4F4F5.toInt())
            return@apply
        }
        val sqBg = if (sq) a.bgSq else null
        if (sqBg != null) image(sqBg.bmp, sqBg.enc, 0f, 0f, 260f, 260f) else a["bg"]?.let { pic(it, if (sq) o.getValue("board")[0] else 0f, 0f) }
        at(o.getValue("board")[0], o.getValue("board")[1]) {
        // 67 is on: the board glows and trembles
        a["glow"]?.let { g -> only(is67) { pic(g, g["x"], g["y"], sin(t * 22f) * 0.15f + 0.85f) } }
        val b = a.box["board"] ?: emptyMap()
        val bw = b["w"] ?: 90f; val bh = b["h"] ?: 120f; val gap = b["gap"] ?: 0f
        val shake = is67 * sin(t * 47f) * 1.5f + spring(bad, 40f, 6f) * 7f
        val punch = spring(ok, 22f, 5f) * 0.18f
        for (place in 0 until 2) {
            val x = bz[0] + (place - 0.5f) * (bw + gap)
            val digit = if (place == 0) tens else ones
            for (n in 0..9) only(1f - step(abs(digit - n.toFloat()) - 0.5f)) {
                at(k(x) + shake, k(bz[1]), null, punch + 1f, open * (punch + 1f)) { pic(a.big[n], -bw / 2f, -bh / 2f) }
            }
        }
        a["flash_ok"]?.let { f -> gate(window(ok, 0f, 0.45f), bz[0], bz[1]) { at(k(bz[0]), k(bz[1]), ok * 120f, easeOut(ok / 0.3f) * 0.9f + 0.2f) { pic(f, -f.w / 2f, -f.h / 2f, 1f - smooth(ok / 0.45f)) } } }
        a["flash_bad"]?.let { f -> gate(window(bad, 0f, 0.7f), bz[0], bz[1]) { at(k(bz[0]), k(bz[1]), spring(bad, 30f, 6f) * 20f, spring(bad, 18f, 5f) * 0.4f + 1f) { pic(f, -f.w / 2f, -f.h / 2f, 1f - smooth((bad - 0.4f) / 0.3f)) } } }

        }
        at(o.getValue("lamps")[0], o.getValue("lamps")[1]) {
        // the streak: five lamps, and past five a number
        a.box["lamps"]?.let { c ->
            val on = a["lamp_on"]; val off = a["lamp_off"]
            if (on != null && off != null) for (i in 0 until 5) {
                val x = (c["x"] ?: 0f) + i * (c["step"] ?: 0f); val y = c["y"] ?: 0f
                pic(off, x, y)
                gate(step(streak - i - 0.5f), x + on.w / 2f, y + on.h / 2f) { at(k(x + on.w / 2f), k(y + on.h / 2f), null, sin(t * 6f + i) * 0.06f + 1f) { pic(on, -on.w / 2f, -on.h / 2f) } }
            }
            val lx = (c["x"] ?: 0f) + 5f * (c["step"] ?: 0f) + 6f
            // the streak as a number too, on the dark sign of the wide scene
            if (!sq) a.box["clock"]?.let { s -> count(a, streak, 2, (s["x"] ?: 0f) + ((s["w"] ?: 0f) * 2f + (s["gap"] ?: 0f)) / 2f, (s["y"] ?: 0f) + (s["h"] ?: 0f) * 0.36f, 1f, pad = true) }
        }
        }
        at(o.getValue("best")[0], o.getValue("best")[1]) {
        a.box["best"]?.let { c -> count(a, best, 3, (c["x"] ?: 0f) + 2f, (c["y"] ?: 0f) + 2f, 0.72f) }

        }
        at(o.getValue("ledge")[0], o.getValue("ledge")[1]) {
        // the prizes: one more every day; each hops when tapped
        for (i in 0 until prizes) {
            val z = prize(a, i); val d = a.days[i]; val s = V(E.DAY + i)
            at(k(z[0]), k(z[1] + d.h / 2f) - sin(clamp01(s / 0.45f) * PI.toFloat()) * 12f, spring(s, 16f, 4f) * 14f) { pic(d, -d.w / 2f, -d.h) }
        }

        }
        at(o.getValue("mascot")[0], o.getValue("mascot")[1]) {
        // the mascot: watches the board; cheers, despairs, wriggles when poked
        val hop = sin(clamp01(ok / 0.4f) * PI.toFloat()) * -14f + egg * abs(sin(et * 9f)) * -10f
        val droop = sad * 4f
        val up = joy * (1f - smooth((ok - 1f) / 0.3f)) + egg
        a["m_body"]?.let { bd -> at(k(bd["x"] + bd.w / 2f), hop + (bd["y"] + bd.h), spring(poke, 18f, 4f) * 6f, k(1f), sin(t * 2.2f) * 0.012f + 1f) { pic(bd, -bd.w / 2f, -bd.h) } }
        turn(a["m_arm_a"], up * 150f + sin(t * 14f) * up * 12f + spring(poke, 20f, 4f) * 30f, dy = hop + droop)
        turn(a["m_arm_b"], up * -150f - sin(t * 14f + 1f) * up * 12f - spring(poke, 20f, 4f) * 30f, dy = hop + droop)
        val tilt = sin(t * 1.1f) * 3f + spring(poke, 16f, 4f) * 14f
        only((1f - joy) * (1f - sad) * (1f - egg)) { turn(a["m_head"], tilt, dy = hop) }
        only(clamp01(joy + egg)) { turn(a["m_head_joy"], tilt + sin(t * 12f) * 4f, dy = hop) }
        only(sad * (1f - egg)) { turn(a["m_head_sad"], sin(bad * 18f) * 5f * (1f - smooth(bad)) + 6f, dy = hop + droop) }

        }
        at(o.getValue("board")[0], o.getValue("board")[1]) {
        // a catch: confetti from the board
        gate(window(ok, 0f, 1.2f), bz[0], bz[1]) {
            val q = Random(5)
            for (i in 0 until 14) {
                val ang = q.nextFloat() * 2f * PI.toFloat(); val far = 50f + q.nextFloat() * 110f
                val p = a[listOf("confetti_a", "confetti_b", "confetti_c")[i % 3]] ?: continue
                at(k(bz[0]) + easeOut(ok / 0.9f) * far * kotlin.math.cos(ang), k(bz[1]) + easeOut(ok / 0.9f) * far * kotlin.math.sin(ang) * 0.7f + ok * ok * 60f, ok * (300f + i * 50f)) { pic(p, -p.w / 2f, -p.h / 2f, 1f - smooth((ok - 0.8f) / 0.4f)) }
            }
        }

        }
        // the egg, seven in a row: 67 tokens pour out of the board and fly at you
        val ex = o.getValue("board")[0]; val ey = o.getValue("board")[1]
        gate(egg, lw / 2f, h / 2f) {
            val q = Random(67)
            a["coin"]?.let { coin ->
                for (i in 0 until 22) {
                    val born = q.nextFloat() * 1.6f
                    val ang = -PI.toFloat() / 2f + (q.nextFloat() - 0.5f) * 2.4f
                    val z = q.nextFloat()
                    val life = et - born
                    val d = life * (90f + z * 120f)
                    val near = (life * (0.6f + z * 2.6f) + 0.6f) * (1f - smooth((life - 2.2f) / 0.6f))
                    gate(step(life) * step(2.8f - life), bz[0], bz[1]) {
                        at(k(bz[0] + ex) + d * kotlin.math.cos(ang), k(bz[1] + ey) + d * kotlin.math.sin(ang) + life * life * 95f, life * (200f + i * 31f), near, near * (abs(sin(life * (5f + z * 4f))) * 0.85f + 0.15f)) { pic(coin, -coin.w / 2f, -coin.h / 2f) }
                    }
                }
            }
            at(k(lw / 2f), k(if (sq) 36f else 52f), sin(et * 16f) * 3f * (1f - smooth(et)), (spring(et, 10f, 3f) * 0.4f + 1f) * (if (sq) 0.62f else 1f)) {
                for ((ox, oy) in listOf(-2.5f to 0f, 2.5f to 0f, 0f to -2.5f, 0f to 2.5f, -2f to -2f, 2f to 2f, -2f to 2f, 2f to -2f)) words("СИКС-СЕВЕН!", ox, oy, 38f, 0xFFFFF4DC.toInt(), anchor = 0f, bold = true)
                words("СИКС-СЕВЕН!", 0f, 0f, 38f, a.accent, anchor = 0f, bold = true)
            }
        }
    }

    // =========================================================================================== the document
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = build(context, profile, if (homeScreen) touchActionId() else null, false)

    fun build(context: Context, profile: Profile, touch: Int?, sq: Boolean): ByteArray {
        val a = art(context)
        val o = offs(a, sq)
        val bz = moved(board(a), o.getValue("board")); val mz = moved(mascot(a), o.getValue("mascot"))
        val prizes = Catches.things(context)
        val bestSoFar = Catches.best(context).toFloat()
        return InkDoc.build(
            profile.withEncodedImages(), if (sq) 260f else w, h, if (sq) "Catch67Sq" else "Catch67", SLOTS, draw(context, sq), 0xFF1B1D22.toInt(), touch,
            update = {
                with(c) {
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    // the board flips when its time is up; the longer the streak, the sooner
                    set(PERIOD, rmax(v(STREAK) * -QUICKER + SLOW, rf(FAST)))
                    // one frame only (TICK_AT moves a frame late): held for two, it flipped twice and burnt the streak after every catch
                    set(DUE, step(clock + SHIFT - v(TICK_AT) - v(PERIOD)) * (v(DUE) * -1f + 1f))
                    mark(TICK_AT, v(DUE))
                    set(N, (v(N) + v(DUE)) % 5000f)
                    // the dice for the coming flip
                    set(R1, rand(v(N), 1f))
                    set(R2, rand(v(N), 7f))
                    // not 67: now and then a look-alike (66, 76, 77), else anything
                    set(LOOK, step(v(R1) * -1f + 0.45f))
                    set(SIX, step(v(R1) * -1f + CHANCE))
                    set(ALIKE, step(v(R2) - 0.33f) * 10f + step(v(R2) - 0.66f) + 66f)
                    set(OTHER, v(LOOK) * v(ALIKE) + (v(LOOK) * -1f + 1f) * rfloor(v(R2) * 100f))
                    set(NUM, v(DUE) * (v(SIX) * 67f + (v(SIX) * -1f + 1f) * v(OTHER)) + (v(DUE) * -1f + 1f) * v(NUM))
                    set(IS67, eq(v(NUM), 67f))
                    set(HB, v(T1) * inBox(bz[0], bz[1], bz[2], bz[3]))
                    set(GOT, v(HB) * v(IS67) * (v(CAUGHT) * -1f + 1f))
                    set(CAUGHT, (v(CAUGHT) + v(GOT)) * (v(DUE) * -1f + 1f))
                    // lost: a slap at the wrong number, or a 67 that flipped away uncaught while a streak was on
                    set(LOST, androidx.compose.remote.creation.clamp(0f, 1f, v(HB) * (v(IS67) * -1f + 1f) + v(DUE) * v(IS67) * (v(CAUGHT) * -1f + 1f) * step(v(STREAK) - 0.5f)))
                    set(STREAK, (v(STREAK) + v(GOT)) * (v(LOST) * -1f + 1f))
                    set(BEST, rmax(rmax(v(BEST), v(STREAK)), rf(bestSoFar)))
                    mark(OK_AT, v(GOT)); mark(BAD_AT, v(LOST))
                    mark(EGG, v(GOT) * eq(v(STREAK), EGG_STREAK - 1f))
                    set(HM, v(T1) * inBox(mz[0], mz[1], mz[2], mz[3]))
                    mark(POKE_AT, v(HM))
                    for (i in 0 until DAILY) {
                        val z = moved(prize(a, i), o.getValue("ledge"))
                        set(D0 + i * 2, if (i < prizes) v(T1) * inBox(z[0], z[1], z[2], z[3]) else rf(0f))
                        mark(D0 + i * 2 + 1, v(D0 + i * 2))
                    }
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    arrayOf(clock, secOfDay, v(NUM), since(TICK_AT), v(STREAK), v(BEST), since(OK_AT), since(BAD_AT), since(EGG), since(POKE_AT)) + Array(DAILY) { since(D0 + it * 2 + 1) }
                }
            },
            cover = true, extra = intArrayOf(BEST), fps = 60,
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private var tickAt = -100f
    private var n = 0
    private var num = 42
    private var caught = false
    private var streak = 0
    private var okAt = -100f
    private var badAt = -100f
    private var eggAt = -100f
    private var pokeAt = -100f
    private var lastTap = -100f
    private val thingAt = FloatArray(DAILY) { -100f }
    private val dice = Random(System.nanoTime())
    private fun secNow() = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 3600f + it.get(Calendar.MINUTE) * 60f + it.get(Calendar.SECOND) }

    /** Brings the board up to [now]: it only runs for a while after the last tap, an untouched picture stands still. */
    private fun sync(context: Context, now: Float) {
        if (now - lastTap > 25f) return
        var guard = 0
        while (now - tickAt > kotlin.math.max(FAST, SLOW - streak * QUICKER) && guard++ < 4) {
            if (num == 67 && !caught && streak > 0) { streak = 0; badAt = now }
            tickAt = if (now - tickAt > 3f) now else tickAt + kotlin.math.max(FAST, SLOW - streak * QUICKER)
            n++; caught = false
            val r = dice.nextFloat()
            num = if (r < CHANCE) 67 else if (r < 0.45f) listOf(66, 76, 77)[dice.nextInt(3)] else dice.nextInt(100)
        }
    }

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.SEC] = secNow(); it[E.NUM] = num.toFloat(); it[E.FLIP] = t - tickAt; it[E.STREAK] = streak.toFloat(); it[E.BEST] = Catches.best(context).toFloat()
            it[E.OK] = t - okAt; it[E.BAD] = t - badAt; it[E.ET] = t - eggAt; it[E.POKE] = t - pokeAt
            for (i in 0 until DAILY) it[E.DAY + i] = t - thingAt[i]
        }
    }
    override fun moving(t: Float) = t - lastTap < 25f

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, false)

    /**
     * Older phones: the whole card (any tap wakes the board), the mascot, the board, and each prize on
     * the shelf, in the order [tapAt] lets them win (the later lies on top).
     */
    fun zonesFor(context: Context, sq: Boolean): List<n7.fidgetwidgets.ink.TapZone> {
        val a = art(context)
        val o = offs(a, sq)
        return listOf(n7.fidgetwidgets.ink.TapZone.whole(if (sq) 260f else 520f, 260f),
            n7.fidgetwidgets.ink.TapZone.box(moved(mascot(a), o.getValue("mascot"))),
            n7.fidgetwidgets.ink.TapZone.box(moved(board(a), o.getValue("board")))) +
            (0 until Catches.things(context)).map { n7.fidgetwidgets.ink.TapZone.box(moved(prize(a, it), o.getValue("ledge"))) }
    }
    override fun tapZones(context: Context) = zonesFor(context, false)

    fun tapAt(context: Context, x: Float, y: Float, sq: Boolean) {
        val now = now()
        val a = art(context)
        val o = offs(a, sq)
        val haptics = Catches.haptics(context)
        fun hit(z: FloatArray) = kotlin.math.abs(x - z[0]) < z[2] && kotlin.math.abs(y - z[1]) < z[3]
        sync(context, now)
        lastTap = now
        val thing = (0 until Catches.things(context)).firstOrNull { hit(moved(prize(a, it), o.getValue("ledge"))) }
        when {
            thing != null -> { thingAt[thing] = now; if (haptics) InkWidgets.click(context, 150) }
            hit(moved(board(a), o.getValue("board"))) -> if (num == 67 && !caught) {
                caught = true; streak++; okAt = now
                if (streak > Catches.best(context)) Catches.setBest(context, streak)
                if (streak == EGG_STREAK) { eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 60L, 255), Triple(0.15f, 60L, 255), Triple(0.3f, 400L, 120))) }
                else if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 30L, 255), Triple(0.09f, 30L, 180)))
            } else if (num != 67) { streak = 0; badAt = now; if (haptics) InkWidgets.click(context, 255) }
            hit(moved(mascot(a), o.getValue("mascot"))) -> { pokeAt = now; if (haptics) InkWidgets.click(context, 140) }
        }
    }

    /** From the home screen: the document plays the game itself and tells its record with every tap. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val best = extra.getOrElse(0) { 0f }.toInt()
        if (best > Catches.best(context)) Catches.setBest(context, best)
        if (Catches.haptics(context)) InkWidgets.click(context, 170)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.SEC] = 9f * 3600f + 41f * 60f; it[E.NUM] = 42f; it[E.FLIP] = 0.4f; it[E.STREAK] = 0f; it[E.BEST] = 12f
            it[E.OK] = 100f; it[E.BAD] = 100f; it[E.ET] = 100f; it[E.POKE] = 100f
            for (i in 0 until DAILY) it[E.DAY + i] = 100f
            body(it)
        }
        val out = arrayListOf("ждём 42" to e(), "переворот" to e { it[E.NUM] = 76f; it[E.FLIP] = 0.03f }, "67!" to e { it[E.NUM] = 67f; it[E.STREAK] = 2f },
            "поймал" to e { it[E.NUM] = 67f; it[E.STREAK] = 3f; it[E.OK] = 0.15f }, "радость" to e { it[E.NUM] = 67f; it[E.STREAK] = 3f; it[E.OK] = 0.6f },
            "мимо" to e { it[E.NUM] = 66f; it[E.BAD] = 0.15f }, "горе" to e { it[E.NUM] = 31f; it[E.BAD] = 0.7f },
            "серия 9" to e { it[E.NUM] = 8f; it[E.STREAK] = 9f }, "тык лис и призы" to e { it[E.POKE] = 0.2f; for (i in 0 until DAILY) it[E.DAY + i] = 0.2f })
        for (s in listOf(0.5f, 1.2f, 2.2f, 3.4f)) out += "яйцо $s" to e { it[E.NUM] = 67f; it[E.STREAK] = 7f; it[E.ET] = s; it[E.OK] = s }
        return out
    }
}

object Catches {
    private fun prefs(context: Context) = context.getSharedPreferences("catch67", Context.MODE_PRIVATE)
    /** Which look: an index into [Catch67Def.STYLES]. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, Catch67Def.STYLES.size - 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    fun best(context: Context) = prefs(context).getInt("best", 0)
    fun setBest(context: Context, value: Int) = prefs(context).edit().putInt("best", value).apply()
    fun forcedDay(context: Context) = if (n7.fidgetwidgets.engine.WidgetEngine.debug(context)) prefs(context).getInt("day", 0) else 0
    fun setDay(context: Context, value: Int) = prefs(context).edit().putInt("day", value).apply()
    fun day(context: Context): Int {
        val p = prefs(context)
        val forced = p.getInt("day", 0)
        if (forced > 0) return forced
        val today = java.time.LocalDate.now().toEpochDay()
        if (!p.contains("born")) p.edit().putLong("born", today).apply()
        return (today - p.getLong("born", today)).toInt() + 1
    }
    /** How many prizes stand on the shelf: the first comes on day 2. */
    fun things(context: Context) = (day(context) - 1).coerceIn(0, Catch67Def.DAILY)
}
