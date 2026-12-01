package n7.fidgetwidgets.catch67

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.ghostSay
import n7.fidgetwidgets.ghost.miniGhost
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
import n7.fidgetwidgets.ink.easeIn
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
 * Catch 6-7, 4×2: two big digits on the board flip on their own, each at its own pace. The first slap stops the left
 * one, the second the right one (the owner, 01.12.2026): 6 and then 7 is a catch. A left digit stopped on anything but
 * 6 is a miss at once. A tap anywhere on the card counts. A catch: the streak grows, the digits flip faster, the fox cheers. A miss ends the streak. A small
 * new prize on the shelf every day, and an easter egg at seven in a row.
 *
 * No tap for 20 s: the game pauses (digits freeze under a "пауза · тапни" tag, the fox dozes); the first tap only wakes it.
 *
 * Glitch (a visit, after three misses on the 7 in a row; home again after a minute nobody plays) is a marionette hanging on strings from the awning, right of the fox
 * (the owner chose it from sketches, 01.12.2026). Late for the 7 (it flipped away a moment before the tap): he glitches
 * time back, the card snaps back to 7 with interference and the tap counts. He does it 1 to 4 times, the more the worse
 * the player has done (by the best streak), then the strings pull him up and home; a catch of your own sends him home.
 *
 * All of the game lives in the document's memory (each digit, when it flipped, which are stopped, the streak), so it
 * plays on a home screen with the app closed; the app keeps its own copy for older phones.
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
    /**
     * A digit stays this long with no streak, and at least this long with a long one; the right one a little longer.
     * Faster than before (the owner, 01.12.2026: "spun weakly"); in order 0…9 was tried and rejected, the digits stay random.
     * Then 30 % slower again, the same evening (the owner: "не успеваю"; was 0.34 / 0.18 / 0.016).
     */
    const val SLOW = 0.44f
    const val FAST = 0.234f
    private const val QUICKER = 0.021f
    private const val RIGHT_K = 1.17f
    /** How often a flip lands on the wanted digit (6 on the left, 7 on the right); otherwise any digit. */
    private const val CHANCE = 0.3f
    private const val FLIP = 0.11f
    /** After a round ends, the result shows this long. */
    const val PAUSE = 1.1f
    /** Glitch rewinds a 7 that flipped away at most this long before the tap. */
    private const val LATE_WINDOW = 0.8f   // doubled by the owner, 01.12.2026
    /** A slap counts against the digit shown this much before the home screen noticed it. */
    private const val LAG = 0.05f
    /** No tap this long: the game pauses (digits freeze, "пауза · тапни"); the first tap only wakes it (the owner, 01.12.2026). */
    const val IDLE = 20f
    /** Glitch goes home when nobody has played this long (the owner: he must not hang about an empty game). */
    private const val GLITCH_IDLE_MS = 60_000L
    private val DAYS = listOf("balloon", "ticket", "cup", "bell", "dice", "star", "bear", "crown")

    /** How many times Glitch rewinds a missed 7: the worse the player's best streak, the more (1..4, the owner, 01.12.2026). */
    fun holds(best: Int) = when { best >= 6 -> 1; best >= 4 -> 2; best >= 2 -> 3; else -> 4 }
    fun holds(context: Context) = holds(Catches.best(context))

    private object E {
        const val T = 0; const val SEC = 1; const val LD = 2; const val RD = 3; const val LF = 4; const val RF = 5; const val STAGE = 6
        const val STREAK = 7; const val BEST = 8; const val OK = 9; const val BAD = 10; const val ET = 11; const val POKE = 12
        const val HERE = 13; const val LEFT = 14; const val HELD = 15; const val USED = 16; const val STOP = 17; const val PAUSED = 18
        const val DAY = 19
        const val SIZE = DAY + Catch67Def.DAILY
    }
    private val t = V(E.T)
    private val sec = V(E.SEC)
    private val et = V(E.ET)

    // the memory: each digit flips on its own (when, what it shows, what it showed before)
    const val LT = FIRST           // when the left digit last flipped
    const val LDUE = FIRST + 1     // 1 on the frame it flips
    private const val AGE = FIRST + 2     // how long before the tap the right digit last flipped (below 0: it flipped after)
    const val LV = FIRST + 3       // what it shows
    private const val LP = FIRST + 4      // what it showed before the last flip
    const val RT = FIRST + 5
    const val RDUE = FIRST + 6
    const val PAUSED = FIRST + 7   // no tap for IDLE: the digits stand still
    const val RV = FIRST + 8
    private const val RP = FIRST + 9
    const val SL = FIRST + 10      // the left digit as it was when the finger came down (counted at a slap)
    const val SR = FIRST + 11
    const val LS = FIRST + 12      // where the left digit stopped
    const val RS = FIRST + 13      // where the right one stopped (or stood, when the round ended on the left)
    const val STAGE = FIRST + 14   // 0 both flip, 1 the left stopped on 6, 2 the round is over (the result shows)
    private const val HB = FIRST + 15     // a slap on the board
    private const val LEV = FIRST + 16    // it stops the left digit
    private const val REV = FIRST + 17    // it stops the right one
    const val GOT = FIRST + 18
    const val LOST = FIRST + 19
    const val STREAK = FIRST + 20
    private const val BEST = FIRST + 21
    private const val OK_AT = FIRST + 22
    private const val BAD_AT = FIRST + 23
    private const val EGG = FIRST + 24
    private const val END_AT = FIRST + 25 // when a digit was last stopped (a round over shows its result for PAUSE)
    private const val NEW = FIRST + 26    // 1 on the frame a new round begins
    private const val HM = FIRST + 27     // a tap on the fox
    private const val POKE_AT = FIRST + 28
    private const val ONS = FIRST + 29    // a tap on the shelf: which prize and when
    private const val PZ = FIRST + 30
    private const val PZ_AT = FIRST + 31
    const val MISSES = FIRST + 32  // misses on the 7 in a row (three call Glitch: his help is for the 7)
    const val HERE = FIRST + 33    // Glitch is here: not gone, rewinds left
    const val USED = FIRST + 34    // rewinds he has spent
    private const val GONE = FIRST + 35   // a catch of your own sent him home
    private const val LEFT_AT = FIRST + 36
    private const val REW_AT = FIRST + 37 // when he last rewound a 7
    const val LATE = FIRST + 38    // the tap came late for a 7 that had just flipped away, and he is here to rewind it
    private const val OKR = FIRST + 39    // the slapped right digit was 7 / the left 6
    private const val OKL = FIRST + 40
    private const val LR = FIRST + 41     // the left digit's dice for its next flip (below 0: the 6) / the right one's
    private const val RR = FIRST + 42
    private const val LN = FIRST + 43     // the left digit's next face (from its dice) / the right one's
    private const val RN = FIRST + 44
    private const val SLOTS = 45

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

    /** Glitch visiting takes this world's look: paper in the paper style, 3D (glossy) in "Точки" (the owner, 30.11.2026). */
    private fun Ink.ghostHere(context: Context, x: X, y: X, s: Float, t: X, glitch: X, alpha: X? = null) =
        miniGhost(context, x, y, s, t, glitch, alpha, if (STYLES[Catches.style(context)] == "paper") n7.fidgetwidgets.ghost.GhostArt.PAPER else n7.fidgetwidgets.ghost.GhostArt.GLOSS)
    /** Glitch is visiting this copy (his host is the wide widget if both sizes stand). */
    private fun guest(context: Context, sq: Boolean) = n7.fidgetwidgets.ghost.Visits.at(context, n7.fidgetwidgets.ghost.Visits.CATCH, if (sq) Catch67SqWidget::class.java else Catch67Widget::class.java)

    private fun draw(context: Context, sq: Boolean = false): Ink = Ink().apply {
        val a = art(context)
        val o = offs(a, sq)
        val lw = if (sq) 260f else w
        val prizes = Catches.things(context)
        val ld = V(E.LD); val rd = V(E.RD); val streak = V(E.STREAK); val best = V(E.BEST); val stage = V(E.STAGE)
        val ok = V(E.OK); val bad = V(E.BAD); val poke = V(E.POKE)
        // a catch on show: the round is over and 6 and 7 stand
        val is67 = step(stage - 1.5f) * window(ok, 0f, PAUSE + 0.2f)
        val egg = window(et, 0f, EGG_LEN)
        val bz = board(a)
        val joy = window(ok, 0f, 1.3f)
        val sad = window(bad, 0f, 1.3f) * (1f - joy)
        val guest = guest(context, sq)
        val holdsN = holds(context)

        if (a == null) {
            box(0f, 0f, w, h, 0f, 0xFF1B1D22.toInt())
            number(ld * 10f + rd, 2, true, k(lw / 2f - 70f), k(170f), 130f, 0xFFF4F4F5.toInt(), anchor = 0f, weight = 700)
            words("подряд", 30f, 40f, 16f, 0xFF8A8A93.toInt())
            number(streak, 1, false, k(96f), k(40f), 16f, 0xFFF4F4F5.toInt())
            return@apply
        }
        val sqBg = if (sq) a.bgSq else null
        if (sqBg != null) image(sqBg.bmp, sqBg.enc, 0f, 0f, 260f, 260f) else a["bg"]?.let { pic(it, if (sq) o.getValue("board")[0] else 0f, 0f) }
        val b = a.box["board"] ?: emptyMap()
        val bw = b["w"] ?: 90f; val bh = b["h"] ?: 120f; val gap = b["gap"] ?: 0f
        at(o.getValue("board")[0], o.getValue("board")[1]) {
        // 67 caught: the board glows and trembles
        a["glow"]?.let { g -> only(is67) { pic(g, g["x"], g["y"], sin(t * 22f) * 0.15f + 0.85f) } }
        val shake = is67 * sin(t * 47f) * 1.5f + spring(bad, 40f, 6f) * 7f
        val punch = spring(ok, 22f, 5f) * 0.18f
        // the two digits, each flipping on its own: the card squashes to a line and opens again
        for (place in 0 until 2) {
            val x = bz[0] + (place - 0.5f) * (bw + gap)
            val digit = if (place == 0) ld else rd
            val open = easeOut(V(if (place == 0) E.LF else E.RF) / FLIP) * 0.9f + 0.1f
            for (n in 0..9) only(1f - step(abs(digit - n.toFloat()) - 0.5f)) {
                at(k(x) + shake, k(bz[1]), null, punch + 1f, open * (punch + 1f)) { pic(a.big[n], -bw / 2f, -bh / 2f) }
            }
        }
        // the left digit, stopped on 6, waits for the right one: a lit bar under it, breathing
        only(clamp01(stage) * (1f - step(stage - 1.5f))) {
            val lx = bz[0] - (bw + gap) / 2f
            box(k(lx - bw * 0.36f), k(bz[1] + bh / 2f + 3f), k(bw * 0.72f), k(6f), 3f, 0xFF7A3B10.toInt())
            box(k(lx - bw * 0.34f), k(bz[1] + bh / 2f + 4f), k(bw * 0.68f), k(4f), 2f, 0xFFFFC23D.toInt())
            box(k(lx - bw * 0.3f), k(bz[1] + bh / 2f + 4.4f), k(bw * 0.3f), k(1.4f), 0.7f, 0xCCFFFFFF.toInt())
        }
        // paused: the cards dim and a paper tag hangs over them, swaying
        val paused = V(E.PAUSED)
        gate(paused, bz[0], bz[1]) {
            box(k(bz[0] - bw - gap / 2f), k(bz[1] - bh / 2f), k(2f * bw + gap), k(bh), 8f, 0x991B1D22.toInt())
            at(k(bz[0]), k(bz[1]), sin(t * 1.4f) * 3f) {
                box(k(-66f), k(-17f), k(132f), k(34f), 9f, 0x55000000)
                box(k(-64f), k(-18f), k(128f), k(32f), 8f, 0xFF6B4A2E.toInt())
                box(k(-62f), k(-16f), k(124f), k(28f), 7f, 0xFFFBF3E2.toInt())
                words("пауза · тапни", 0f, 5f, 15f, 0xFF3A2416.toInt(), anchor = 0f, bold = true)
            }
        }
        a["flash_ok"]?.let { f -> gate(window(ok, 0f, 0.45f), bz[0], bz[1]) { at(k(bz[0]), k(bz[1]), ok * 120f, easeOut(ok / 0.3f) * 0.9f + 0.2f) { pic(f, -f.w / 2f, -f.h / 2f, 1f - smooth(ok / 0.45f)) } } }
        a["flash_bad"]?.let { f -> gate(window(bad, 0f, 0.7f), bz[0], bz[1]) { at(k(bz[0]), k(bz[1]), spring(bad, 30f, 6f) * 20f, spring(bad, 18f, 5f) * 0.4f + 1f) { pic(f, -f.w / 2f, -f.h / 2f, 1f - smooth((bad - 0.4f) / 0.3f)) } } }
        }
        at(o.getValue("lamps")[0], o.getValue("lamps")[1]) {
        // the streak: five lamps, and the number on the dark sign
        a.box["lamps"]?.let { c ->
            val on = a["lamp_on"]; val off = a["lamp_off"]
            if (on != null && off != null) for (i in 0 until 5) {
                val x = (c["x"] ?: 0f) + i * (c["step"] ?: 0f); val y = c["y"] ?: 0f
                pic(off, x, y)
                gate(step(streak - i - 0.5f), x + on.w / 2f, y + on.h / 2f) { at(k(x + on.w / 2f), k(y + on.h / 2f), null, sin(t * 6f + i) * 0.06f + 1f) { pic(on, -on.w / 2f, -on.h / 2f) } }
            }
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
        // the fox: watches the board; cheers, despairs, wriggles when poked
        val hop = sin(clamp01(ok / 0.4f) * PI.toFloat()) * -14f + egg * abs(sin(et * 9f)) * -10f
        val droop = sad * 4f
        val up = joy * (1f - smooth((ok - 1f) / 0.3f)) + egg
        a["m_body"]?.let { bd -> at(k(bd["x"] + bd.w / 2f), hop + (bd["y"] + bd.h), spring(poke, 18f, 4f) * 6f, k(1f), sin(t * 2.2f) * 0.012f + 1f) { pic(bd, -bd.w / 2f, -bd.h) } }
        turn(a["m_arm_a"], up * 150f + sin(t * 14f) * up * 12f + spring(poke, 20f, 4f) * 30f, dy = hop + droop)
        turn(a["m_arm_b"], up * -150f - sin(t * 14f + 1f) * up * 12f - spring(poke, 20f, 4f) * 30f, dy = hop + droop)
        val dozing = V(E.PAUSED) * (1f - joy) * (1f - sad)
        val tilt = sin(t * 1.1f) * 3f * (1f - dozing) + spring(poke, 16f, 4f) * 14f + dozing * (12f + sin(t * 0.9f) * 2f)
        only((1f - joy) * (1f - sad) * (1f - egg)) { turn(a["m_head"], tilt, dy = hop) }
        only(clamp01(joy + egg)) { turn(a["m_head_joy"], tilt + sin(t * 12f) * 4f, dy = hop) }
        only(sad * (1f - egg)) { turn(a["m_head_sad"], sin(bad * 18f) * 5f * (1f - smooth(bad)) + 6f, dy = hop + droop) }
        // dozing: z's float up from his head
        a["m_head"]?.let { hd ->
            gate(dozing, hd["x"], hd["y"] - hd["py"]) {
                for (i in 0 until 3) {
                    val rise = (t * 9f + i * 13f) % 39f
                    at(k(hd["x"] + 34f + i * 5f) + rise * 0.3f, k(hd["y"] - hd["py"] + 6f) - rise) { words("z", 0f, 0f, 11f + i * 3f, 0xEEFFFFFF.toInt(), anchor = 0f, bold = true) }
                }
            }
        }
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
        // Glitch, visiting: a paper marionette with a red bow tie hanging on strings from the awning, right of the fox (the
        // owner chose it from sketches, 01.12.2026), swaying a little, his shadow on the stage floor. Late for the 7, he
        // glitches time back: the strings jerk, "назад!", the right card snaps back to 7 under interference. The lamps over
        // his head are the rewinds left. Off home, the strings pull him up behind the awning.
        if (guest) {
            val here = V(E.HERE); val left = V(E.LEFT); val rew = V(E.HELD); val used = V(E.USED)
            val ob = o.getValue("board"); val om = o.getValue("mascot")
            val body = a["m_body"]
            val onStage = !sq && body != null && om[0] < 5000f
            val u = n7.fidgetwidgets.ghost.GhostArt.U
            val s = if (onStage) 0.42f else 0.3f
            val foxRight = if (onStage) om[0] + body!!["x"] + body.w else 0f
            val rightCard = ob[0] + bz[0] + (bw + gap) / 2f
            val gx = if (onStage) (foxRight + lw) / 2f + 4f else rightCard + bw * 0.3f
            val hang = if (onStage) 120f else ob[1] + bz[1] - bh / 2f + 4f
            val floor = if (onStage) om[1] + body!!["y"] + body.h else ob[1] + bz[1] + bh / 2f + 6f
            val barY = if (onStage) 4f else 4f
            val jerk = spring(rew, 20f, 4f)
            val away = easeIn(clamp01((left - 0.7f) / 1.1f)) * (1f - here)
            val shown = here + window(left, 0f, 2.2f) * (1f - here)
            gate(shown, gx, hang) {
                val swing = sin(t * 1.3f) * 3f + jerk * 5f
                val lift = away * (hang + 90f) + jerk * 6f
                val x = k(gx) + swing
                val y = k(hang) - lift
                // his shadow on the floor: fainter as he is pulled up
                at(k(gx) + swing * 0.5f, k(floor - 1f), null, (1f - away) * 0.8f + 0.2f, k(0.22f)) { circle(k(0f), k(0f), k(u * s * 0.9f), 0x40000000) }
                // the control bar under the awning and its four strings: two to his head, two to his hands
                val barX = k(gx) + swing * 1.6f
                val by = k(barY) - away * 30f
                val handY = y + u * s * 1.35f
                for ((bx, tx, ty) in listOf(Triple(-22f, -u * s * 0.35f, 0f), Triple(22f, u * s * 0.35f, 0f), Triple(-12f, -u * s * 1.05f, 1f), Triple(12f, u * s * 1.05f, 1f))) {
                    val endY = if (ty > 0.5f) handY else y + u * s * 0.25f
                    line(barX + bx, by, x + tx, endY, 1.3f, 0xAA2A1A10.toInt())
                }
                at(barX, by, sin(t * 1.3f) * 5f + jerk * 14f) {
                    box(k(-26f), k(-3.5f), k(52f), k(7f), 3.5f, 0xFF4A2E1E.toInt())
                    box(k(-25f), k(-2.5f), k(50f), k(5f), 2.5f, 0xFFA8703E.toInt())
                    box(k(-23f), k(-2.3f), k(46f), k(1.4f), 0.7f, 0x66FFFFFF)
                }
                // the puppet: his paper look, swaying from the bar, a tilt with the swing
                at(x, y, swing * 1.2f) {
                    ghostHere(context, k(0f), k(0f), s, t, jerk * 0.6f, 1f - smooth((left - 1.6f) / 0.5f) * (1f - here))
                    // the red bow tie, like the fox's
                    // (at the foot of his body, where the tail begins: clear of his face)
                    val ty = u * s * 1.86f
                    for (side in listOf(-1f, 1f)) at(k(side * 4f), k(ty), k(side * 18f)) {
                        box(k(-5f), k(-3.6f), k(10f), k(7.2f), 2.2f, 0xFF4A2016.toInt())
                        box(k(-4.2f), k(-2.8f), k(8.4f), k(5.6f), 1.6f, 0xFFD63A28.toInt())
                        box(k(-3.4f), k(-2.5f), k(4.6f), k(1.3f), 0.6f, 0x66FFFFFF)
                    }
                    circle(k(0f), k(ty), k(2.7f), 0xFF4A2016.toInt())
                    circle(k(0f), k(ty), k(1.9f), 0xFFF05A3C.toInt())
                    // the rewinds left: little paper lamps over his head
                    for (i in 0 until holdsN) {
                        at(k((i - (holdsN - 1) / 2f) * 11f), k(-9f)) {
                            circle(k(0f), k(0f), k(4.4f), 0xFF6B4A2E.toInt())
                            circle(k(0f), k(0f), k(3.4f), 0xFF8E7A68.toInt())
                            only(step((holdsN - i - 0.5f) - used) * here) { circle(k(0f), k(0f), k(3.4f), 0xFFFFC23D.toInt()); circle(k(-1f), k(-1.2f), k(1.1f), 0xFFFFFFFF.toInt()) }
                        }
                    }
                }
                gate(window(rew, 0f, 1.1f), gx, hang) { at(x - 40f, y - 6f - easeOut(rew / 0.3f) * 6f) { ghostSay("назад!") } }
                // off home: "67!" after a catch of your own, "пока!" when his rewinds are spent
                gate(window(left, 0f, 1.4f) * (1f - here), gx, hang) {
                    val won = window(ok, 0f, 2.6f) * (1f - window(rew, 0f, 2.6f))
                    only(won) { at(x - 34f, y + 4f) { ghostSay("67!") } }
                    only(1f - won) { at(x - 34f, y + 4f) { ghostSay("пока!") } }
                }
            }
            // the rewind on the board: the right card snaps back to 7 under interference (scanlines, colour bars, doubled 7)
            gate(window(rew, 0f, 0.9f), rightCard, ob[1] + bz[1]) {
                val fade = 1f - smooth((rew - 0.45f) / 0.45f)
                val cx = ob[0] + rightCard - ob[0]
                val cy = ob[1] + bz[1]
                for (side in listOf(-1f, 1f)) at(k(cx) + side * (6f - rew * 5f) + sin(t * 70f) * 2f, k(cy)) { pic(a.big[7], -bw / 2f, -bh / 2f, fade * 0.35f) }
                for (i in 0 until 9) box(k(cx - bw / 2f), k(cy - bh / 2f + i * bh / 9f), k(bw), k(2.2f), 0f, 0x55FFFFFF)
                for (i in 0 until 3) {
                    val yy = k(cy - bh / 2f) + (t * (220f + i * 70f) + i * 37f) % bh
                    only(fade) { box(k(cx - bw / 2f) + sin(t * 50f + i) * 4f, yy, k(bw), k(5f + i * 2f), 0f, if (i % 2 == 0) 0x77FF2A6A else 0x7730E0FF) }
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
        val streakSoFar = Catches.streakNow(context).toFloat()
        val guestNow = guest(context, sq)
        val holdsN = holds(context).toFloat()
        return InkDoc.build(
            profile.withEncodedImages(), if (sq) 260f else w, h, if (sq) "Catch67Sq" else "Catch67", SLOTS, draw(context, sq), 0xFF1B1D22.toInt(), touch,
            update = {
                with(c) {
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    val now = clock + SHIFT
                    // each digit flips when its time is up (the longer the streak, the sooner); one frame only
                    val period = rmax(v(STREAK) * -QUICKER + SLOW, rf(FAST))
                    // paused (no tap for IDLE): the digits stand still
                    set(PAUSED, step(clock - v(InkDoc.LAST_TAP_AT) - IDLE))
                    set(LDUE, step(now - v(LT) - period) * (v(LDUE) * -1f + 1f) * (v(PAUSED) * -1f + 1f))
                    set(RDUE, step(now - v(RT) - period * RIGHT_K) * (v(RDUE) * -1f + 1f) * (v(PAUSED) * -1f + 1f))
                    mark(LT, v(LDUE)); mark(RT, v(RDUE))
                    set(LP, v(LP) + v(LDUE) * (v(LV) - v(LP))); set(RP, v(RP) + v(RDUE) * (v(RV) - v(RP)))
                    // the dice (seeded by the last flip's time): below CHANCE the wanted digit, else any of 0..9; LR / RR keep
                    // floor((r - CHANCE) * 10 / (1 - CHANCE)), which is below 0 exactly when r is below CHANCE
                    fun roll(r: RFloat) = rfloor(r * (10f / (1f - CHANCE)) + (-CHANCE * 10f / (1f - CHANCE)))
                    set(LR, roll(rand(v(LT), 1f))); set(RR, roll(rand(v(RT), 7f)))
                    fun dice(any: RFloat, want: Float) = step(any * -1f - 0.5f) * (any * -1f + want) + any
                    set(LN, dice(v(LR), 6f)); set(RN, dice(v(RR), 7f))
                    // never the same digit twice in a row (the owner, 01.12.2026): a repeat moves three on
                    fun next(n: RFloat, was: RFloat) = n + eq(n - was, 0f) * ((n + 3f) % 10f - n)
                    set(LV, v(LV) + v(LDUE) * (next(v(LN), v(LV)) - v(LV)))
                    set(RV, v(RV) + v(RDUE) * (next(v(RN), v(RV)) - v(RV)))
                    // a slap: what each digit showed when the finger came down (a flip since then is undone)
                    // a tap anywhere on the card stops the next digit (the owner, 01.12.2026); a prize or the fox tapped reacts too
                    // (the tap that wakes a paused game only wakes it: PAUSED still says 1 on its frame)
                    set(HB, v(T1) * (v(PAUSED) * -1f + 1f))
                    val tapAt = v(InkDoc.LAST_TAP_AT) + (SHIFT - LAG)
                    set(SL, v(LV) + step(v(LT) - tapAt) * (v(LP) - v(LV)))
                    set(SR, v(RV) + step(v(RT) - tapAt) * (v(RP) - v(RV)))
                    // late for a 7: the right digit showed 7 until a flip at most LATE_WINDOW before the tap (no flip since)
                    if (guestNow) {
                        set(AGE, tapAt - v(RT))
                        // (AGE is a frame behind RP / RT; a flip in between makes AGE below 0 or RP no longer 7 a frame later: no rewind)
                        set(LATE, v(HERE) * eq(v(RP), 7f) * step(androidx.compose.remote.creation.abs(v(AGE) - LATE_WINDOW / 2f) * -1f + LATE_WINDOW / 2f))
                    }
                    // the first slap of a round stops the left digit, the second the right one (decided a frame later, with SL / SR)
                    set(LEV, v(HB) * eq(v(STAGE), 0f))
                    set(REV, v(HB) * eq(v(STAGE), 1f))
                    // (SL / SR hold the slapped digits a frame before LEV / REV come: OKL / OKR are ready with them)
                    set(OKL, eq(v(SL), 6f)); set(OKR, eq(v(SR), 7f))
                    val okL = v(OKL); val okR = v(OKR)
                    set(LS, v(LS) + v(LEV) * (v(SL) - v(LS)))
                    // the right digit: where it stopped (a rewound 7: 7); when the round ended on the left, it stands where it was
                    set(RS, v(RS) + v(REV) * (v(SR) + v(LATE) * (v(SR) * -1f + 7f) - v(RS)) + v(LEV) * (okL * -1f + 1f) * (v(RV) - v(RS)))
                    // a 7 on time, or one he rewinds
                    val win7 = if (guestNow) rmax(okR, v(LATE)) else okR
                    // 0 → 1 (left on 6) or 2 (left off 6); 1 → 2 (right stopped); 2 → 0 a PAUSE later
                    set(STAGE, v(STAGE) + v(LEV) * (okL * -1f + 2f) + v(REV) - v(NEW) * 2f)
                    mark(END_AT, rmax(v(LEV), v(REV)))
                    set(NEW, eq(v(STAGE), 2f) * step(now - v(END_AT) - PAUSE) * (v(NEW) * -1f + 1f))
                    set(GOT, v(REV) * win7)
                    set(LOST, v(LEV) * (okL * -1f + 1f) + v(REV) * (win7 * -1f + 1f))
                    // a new document (Glitch comes or goes) takes over the streak the old one told a moment ago (LT is 0 only
                    // on its first frames)
                    set(STREAK, rmax((v(STREAK) + v(GOT)) * (v(LOST) * -1f + 1f), eq(v(LT), 0f) * streakSoFar))
                    set(BEST, rmax(rmax(v(BEST), v(STREAK)), rf(bestSoFar)))
                    // misses on the 7 in a row (a left digit off 6 does not count: Glitch's help is for the 7)
                    set(MISSES, (v(MISSES) + v(REV) * (win7 * -1f + 1f)) * (v(GOT) * -1f + 1f))
                    mark(OK_AT, v(GOT)); mark(BAD_AT, v(LOST))
                    mark(EGG, v(GOT) * eq(v(STREAK), EGG_STREAK - 1f))
                    if (guestNow) {
                        // he is here while he has rewinds left and no catch of your own has sent him home
                        val hereNow = (v(GONE) * -1f + 1f) * step(v(USED) * -1f + (holdsN - 0.5f))
                        set(HERE, hereNow)
                        mark(LEFT_AT, v(HERE) * (hereNow * -1f + 1f))
                        set(USED, v(USED) + v(REV) * (okR * -1f + 1f) * v(LATE))
                        mark(REW_AT, v(REV) * (okR * -1f + 1f) * v(LATE))
                        set(GONE, rmax(v(GONE), v(REV) * okR))
                    }
                    set(HM, v(T1) * inBox(mz[0], mz[1], mz[2], mz[3]))
                    mark(POKE_AT, v(HM))
                    // a prize tapped: which one by where along the shelf (they stand in a row), and when
                    if (prizes > 0) {
                        val z0 = moved(prize(a, 0), o.getValue("ledge")); val zl = moved(prize(a, prizes - 1), o.getValue("ledge"))
                        val stepX = if (prizes > 1) (zl[0] - z0[0]) / (prizes - 1) else 1f
                        set(ONS, v(T1) * inBox((z0[0] + zl[0]) / 2f, z0[1], (zl[0] - z0[0]) / 2f + z0[2], z0[3]))
                        set(PZ, v(PZ) + v(ONS) * (androidx.compose.remote.creation.clamp(0f, prizes - 1f, rfloor((v(InkDoc.TAPX) - z0[0]) * (1f / stepX) + 0.5f)) - v(PZ)))
                        mark(PZ_AT, v(ONS))
                    }
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val st = v(STAGE)
                    val lStop = stored(androidx.compose.remote.creation.clamp(0f, 1f, st))
                    val over = stored(androidx.compose.remote.creation.clamp(0f, 1f, (st - 1.5f) * 1000f))
                    arrayOf(clock, secOfDay,
                        stored(lStop * (v(LS) - v(LV)) + v(LV)), stored(over * (v(RS) - v(RV)) + v(RV)),
                        stored(lStop * (since(LT) * -1f + 9f) + since(LT)), stored(over * (since(RT) * -1f + 9f) + since(RT)),
                        st, v(STREAK), v(BEST), since(OK_AT), since(BAD_AT), since(EGG), since(POKE_AT),
                        v(HERE), since(LEFT_AT), since(REW_AT), v(USED), since(END_AT), v(PAUSED)) +
                        Array(DAILY) { i -> stored(since(PZ_AT) + androidx.compose.remote.creation.clamp(0f, 1f, androidx.compose.remote.creation.abs(v(PZ) - i.toFloat()) * 1000f - 500f) * 100f) }
                }
            },
            cover = true, extra = intArrayOf(BEST, MISSES, STREAK, HERE), fps = 45,
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private var lt = -100f; private var rt = -100f
    private var lv = 4; private var rv = 2; private var rp = 2
    private var stage = 0
    private var ls = 0; private var rs = 0
    private var endAt = -100f
    private var streak = 0
    private var misses = 0
    private var okAt = -100f
    private var badAt = -100f
    private var eggAt = -100f
    private var pokeAt = -100f
    private var lastTap = -100f
    private var used = 0
    private var gone = false
    private var leftAt = -100f
    private var heldAt = -100f
    private var visitSince = -1L
    private val thingAt = FloatArray(DAILY) { -100f }
    private fun secNow() = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 3600f + it.get(Calendar.MINUTE) * 60f + it.get(Calendar.SECOND) }
    private val dice = Random(System.nanoTime())
    private fun roll(want: Int, was: Int) = (if (dice.nextFloat() < CHANCE) want else dice.nextInt(10)).let { if (it == was) (it + 3) % 10 else it }
    private fun period() = kotlin.math.max(FAST, SLOW - streak * QUICKER)
    private fun here(context: Context) = guest(context, false) && !gone && used < holds(context)

    /** Brings the board up to [now]: it only runs for a while after the last tap, an untouched picture stands still. */
    private fun sync(context: Context, now: Float) {
        // a new visit: his holds start again
        val since = n7.fidgetwidgets.ghost.Visits.sinceMs(context)
        if (since != visitSince) { visitSince = since; used = 0; gone = false }
        if (now - lastTap > 25f) return
        if (now - lt > 3f) lt = now
        if (now - rt > 3f) rt = now
        while (now - lt > period()) { lt += period(); lv = roll(6, lv) }
        while (now - rt > period() * RIGHT_K) { rt += period() * RIGHT_K; rp = rv; rv = roll(7, rv) }
        if (stage == 2 && now - endAt > PAUSE) stage = 0
    }

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.SEC] = secNow(); it[E.STAGE] = stage.toFloat(); it[E.STREAK] = streak.toFloat(); it[E.BEST] = Catches.best(context).toFloat()
            it[E.LD] = (if (stage >= 1) ls else lv).toFloat(); it[E.RD] = (if (stage == 2) rs else rv).toFloat()
            it[E.LF] = if (stage >= 1) 9f else t - lt; it[E.RF] = if (stage == 2) 9f else t - rt
            it[E.OK] = t - okAt; it[E.BAD] = t - badAt; it[E.ET] = t - eggAt; it[E.POKE] = t - pokeAt
            it[E.HERE] = if (here(context)) 1f else 0f; it[E.LEFT] = t - leftAt; it[E.HELD] = t - heldAt; it[E.USED] = used.toFloat(); it[E.STOP] = t - endAt
            it[E.PAUSED] = if (t - lastTap > IDLE) 1f else 0f
            for (i in 0 until DAILY) it[E.DAY + i] = t - thingAt[i]
        }
    }
    override fun moving(t: Float) = t - lastTap < 25f

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, false)

    /**
     * Older phones: the whole card (any tap wakes the board), the fox, the board, and each prize on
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
        val waking = now - lastTap > IDLE
        lastTap = now
        val thing = (0 until Catches.things(context)).firstOrNull { hit(moved(prize(a, it), o.getValue("ledge"))) }
        // a prize or the fox reacts; and wherever the tap lands, it stops the next digit (the owner, 01.12.2026)
        if (thing != null) thingAt[thing] = now
        if (hit(moved(mascot(a), o.getValue("mascot")))) pokeAt = now
        // a paused game: this tap only wakes it
        if (waking) { lt = now; rt = now; visits(context, misses, here(context)); return }
        when (stage) {
            0 -> { ls = lv; endAt = now
                if (lv == 6) { stage = 1; if (haptics) InkWidgets.click(context, 160) }
                else { stage = 2; rs = rv; lose(context, now, false) } }
            1 -> { endAt = now
                if (rv == 7) { rs = 7; stage = 2; win(context, now, true) }
                else if (here(context) && rp == 7 && now - rt < LATE_WINDOW) {
                    // late for the 7: Glitch rewinds it
                    used++; heldAt = now; rs = 7; stage = 2; win(context, now, false)
                    if (used >= holds(context)) leftAt = now
                } else { rs = rv; stage = 2; lose(context, now, true) } }
        }
        visits(context, misses, here(context))
    }

    private fun win(context: Context, now: Float, own: Boolean) {
        val haptics = Catches.haptics(context)
        if (own && here(context)) { gone = true; leftAt = now }
        streak++; misses = 0; okAt = now
        if (streak > Catches.best(context)) Catches.setBest(context, streak)
        if (streak == EGG_STREAK) { eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 60L, 255), Triple(0.15f, 60L, 255), Triple(0.3f, 400L, 120))) }
        else if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 30L, 255), Triple(0.09f, 30L, 180)))
    }

    /** A miss; [onSeven]: on the right digit (only those call Glitch). */
    private fun lose(context: Context, now: Float, onSeven: Boolean) {
        streak = 0; badAt = now
        if (onSeven) misses++
        if (Catches.haptics(context)) InkWidgets.click(context, 255)
    }

    /** From the home screen: the document plays the game itself and tells its record, misses in a row, streak, and whether Glitch still holds. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val best = extra.getOrElse(0) { 0f }.toInt()
        if (best > Catches.best(context)) Catches.setBest(context, best)
        Catches.setStreak(context, extra.getOrElse(2) { 0f }.toInt())
        visits(context, extra.getOrElse(1) { 0f }.toInt(), extra.getOrElse(3) { 1f } > 0.5f)
        if (Catches.haptics(context)) InkWidgets.click(context, 170)
    }

    /**
     * Three misses in a row call Glitch; once he no longer holds (a catch, or his holds spent) he flies home after his
     * farewell. (A document from before his arrival says he is not here: he is given a few seconds to arrive.)
     */
    @Volatile private var lastPlayMs = 0L
    private fun visits(context: Context, misses: Int, stillHere: Boolean) {
        val v = n7.fidgetwidgets.ghost.Visits
        v.touch(context, v.CATCH)
        // nobody plays for a minute: he goes home (checked a minute after each tap)
        lastPlayMs = System.currentTimeMillis()
        if (v.at(context, v.CATCH)) {
            val app = context.applicationContext
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (System.currentTimeMillis() - lastPlayMs >= GLITCH_IDLE_MS && v.at(app, v.CATCH)) v.comeHome(app)
            }, GLITCH_IDLE_MS + 500L)
        }
        if (v.at(context, v.CATCH)) { if (!stillHere && System.currentTimeMillis() - v.sinceMs(context) > 5000L) v.comeHomeLater(context, 2500L) }
        else if (misses >= 3) v.want(context, v.CATCH)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.SEC] = 9f * 3600f + 41f * 60f; it[E.LD] = 4f; it[E.RD] = 2f; it[E.LF] = 0.4f; it[E.RF] = 0.4f; it[E.STAGE] = 0f
            it[E.STREAK] = 0f; it[E.BEST] = 12f; it[E.OK] = 100f; it[E.BAD] = 100f; it[E.ET] = 100f; it[E.POKE] = 100f
            it[E.HERE] = 0f; it[E.LEFT] = 100f; it[E.HELD] = 100f; it[E.USED] = 0f; it[E.STOP] = 5f; it[E.PAUSED] = 0f
            for (i in 0 until DAILY) it[E.DAY + i] = 100f
            body(it)
        }
        val out = arrayListOf("листаются" to e(), "левая листает" to e { it[E.LD] = 7f; it[E.LF] = 0.03f },
            "левая 6 встала" to e { it[E.LD] = 6f; it[E.LF] = 9f; it[E.STAGE] = 1f; it[E.RD] = 3f },
            "поймал 67" to e { it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.STREAK] = 3f; it[E.OK] = 0.15f },
            "радость" to e { it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.STREAK] = 3f; it[E.OK] = 0.6f },
            "мимо слева" to e { it[E.LD] = 4f; it[E.RD] = 1f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.BAD] = 0.15f },
            "мимо справа" to e { it[E.LD] = 6f; it[E.RD] = 8f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.BAD] = 0.7f },
            "серия 5" to e { it[E.STREAK] = 5f }, "пауза" to e { it[E.PAUSED] = 1f; it[E.LD] = 3f; it[E.RD] = 8f }, "тык лис и призы" to e { it[E.POKE] = 0.2f; for (i in 0 until DAILY) it[E.DAY + i] = 0.2f },
            "Глитч ждёт" to e { it[E.HERE] = 1f; it[E.USED] = 1f },
            "Глитч, левая 6" to e { it[E.HERE] = 1f; it[E.LD] = 6f; it[E.LF] = 9f; it[E.STAGE] = 1f; it[E.RD] = 3f; it[E.USED] = 1f; it[E.T] = 31.2f },
            "Глитч: назад!" to e { it[E.HERE] = 1f; it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.USED] = 2f; it[E.HELD] = 0.15f; it[E.OK] = 0.15f; it[E.STREAK] = 1f },
            "назад, позже" to e { it[E.HERE] = 1f; it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.USED] = 2f; it[E.HELD] = 0.55f; it[E.OK] = 0.55f; it[E.STREAK] = 1f },
            "Глитч улетает 67" to e { it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.OK] = 1.2f; it[E.LEFT] = 1.2f })
        for (s in listOf(0.5f, 1.2f, 2.2f, 3.4f)) out += "яйцо $s" to e { it[E.LD] = 6f; it[E.RD] = 7f; it[E.LF] = 9f; it[E.RF] = 9f; it[E.STAGE] = 2f; it[E.STREAK] = 7f; it[E.ET] = s; it[E.OK] = s }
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
    /** The streak the home screen's document told with its last tap, for a new document sent within half a minute. */
    fun setStreak(context: Context, value: Int) = prefs(context).edit().putInt("streak", value).putLong("streakAt", System.currentTimeMillis()).apply()
    fun streakNow(context: Context) = prefs(context).let { if (System.currentTimeMillis() - it.getLong("streakAt", 0L) < 30_000L) it.getInt("streak", 0) else 0 }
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
