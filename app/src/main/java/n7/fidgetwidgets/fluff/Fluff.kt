package n7.fidgetwidgets.fluff

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.abs as rabs
import androidx.compose.remote.creation.clamp as rclamp
import androidx.compose.remote.creation.floor as rfloor
import androidx.compose.remote.creation.max as rmax
import androidx.compose.remote.creation.min as rmin
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ghost.ghostSay
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.WARM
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
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.random.Random

/**
 * The fluff vacuum, 4×2: poplar fluff drifts down and lies in drifts ([COLS] heaps whose heights the
 * document remembers and lets grow, also while nobody looks); a tap sends the little robot there, and
 * what its nozzle passes over is sucked in.
 *
 * Finds (the owner's variant A, 30.11.2026): one thing at a time is buried in a small drift of its own
 * whose fluff stirs — a coin, a key, a button, a sock, rarely a golden cone. Only the robot you steer
 * digs it out (on its own round it goes past); the find flies up onto the shelf, which counts the day
 * (the week's best day under it).
 *
 * Glitch (a visit, when the drifts have grown above half and you come to clean): he hides in the find's
 * drift, only his eyes show; the robot digs him out, he jumps up all fluffy, shakes it off in a fan of
 * fluff and flies home.
 *
 * Easter eggs: the tank fills up, the robot swells and sneezes the lot out at you; and, new, every
 * drift cleaned away at once: the robot puffs up like a balloon, floats off over the top and comes down
 * slowly under a parachute of fluff.
 */
class FluffWidget : InkProvider(FluffDef)

object FluffDef : InkDef("fluff", 520f, 260f, FluffWidget::class.java, 1220, 4470) {
    const val COLS = 13
    private const val STEP = 520f / COLS
    private const val GROUND = 204f
    /** A heap is at most this high; it grows this much a second; the nozzle takes this much a second. */
    private const val MAX = 46f
    private const val GROW = 0.08f
    private const val SUCK = 70f
    /** How fast the robot drives, how far ahead of its middle the nozzle is, how wide it reaches. */
    private const val SPEED = 170f
    private const val NOZ = 36f
    private const val REACH = 26f
    /** The tank holds this much fluff; one point is this much. */
    private const val CAP = 600f
    private const val POINT = 10f
    const val EGG_LEN = 4f
    private const val POP = 1.1f
    /** A find lies this deep when it is buried; its drift grows to at most [DEEP]. */
    private const val BURY = 16f
    private const val DEEP = 24f
    /** All drifts together under this, with you steering: the balloon. */
    private const val CLEAN = 15f
    const val BAL_LEN = 5.2f
    /** Glitch digging out: how long he takes to shake off and fly home. */
    const val POP_LEN = 3.2f
    /** Finds: coin, key, button, sock, golden cone. */
    const val KINDS = 5
    /** Steering counts for this long after a tap. */
    private const val MANUAL = 4f

    private object E {
        const val T = 0; const val RX = 1; const val DIR = 2; const val WK = 3; const val COUNT = 4; const val ET = 5; const val H = 6; const val SEC = H + COLS
        const val FN = SEC + 1; const val FD = SEC + 2; const val FA = SEC + 3; const val KIND = SEC + 4; const val CA = SEC + 5; const val CB = SEC + 6; const val GD = SEC + 7; const val BT = SEC + 8
        const val SIZE = SEC + 9
    }
    private val t = V(E.T)
    private val rx = V(E.RX)
    private val dir = V(E.DIR)
    private val wk = V(E.WK)
    private val count = V(E.COUNT)
    private val et = V(E.ET)

    private const val RX = FIRST
    private const val TX = FIRST + 1
    private const val DIR = FIRST + 2
    private const val NOZX = FIRST + 3
    private const val VDT = FIRST + 4
    private const val SDT = FIRST + 5
    private const val GDT = FIRST + 6
    private const val INIT = FIRST + 7
    private const val SUM = FIRST + 8
    private const val PSUM = FIRST + 9
    private const val WK = FIRST + 10
    private const val COUNT = FIRST + 11
    private const val LVL = FIRST + 12
    private const val EGG = FIRST + 13
    private const val H = FIRST + 14
    /** The robot works by itself: when the last tap was, whether you are steering now (a tap less than [MANUAL] ago), and where its round takes it. */
    private const val TAP_AT = FIRST + 14 + COLS
    private const val MAN = TAP_AT + 1
    private const val ROUND = TAP_AT + 2
    /** The find: which one it is (its number picks the place and the kind), where, what, how deep, the frame it comes out. */
    private const val FN = TAP_AT + 3
    private const val FX = TAP_AT + 4
    private const val KIND = TAP_AT + 5
    private const val NEARF = TAP_AT + 6
    private const val FD = TAP_AT + 7
    private const val FOUND = TAP_AT + 8
    /** [FOUND], a frame later, for a thing (not Glitch): it goes on the shelf. */
    private const val GOT = TAP_AT + 9
    private const val FAT = TAP_AT + 10
    /** Today's shelf, packed: coins + keys·100 + buttons·10000, and socks + cones·100. */
    private const val CA = TAP_AT + 11
    private const val CB = TAP_AT + 12
    /** Yesterday turns into today: the day of the year, and whether last frame's is still today. */
    private const val DAY = TAP_AT + 13
    private const val SAME = TAP_AT + 14
    /** Glitch dug out: the find's number after him (0: still hidden). */
    private const val GD = TAP_AT + 15
    private const val BAL = TAP_AT + 16
    private const val SLOTS = 14 + COLS + 17

    /** What lies there when the widget is new. */
    private val start = FloatArray(COLS) { 14f + Random(it * 31 + 5).nextFloat() * 26f }
    private fun colX(i: Int) = (i + 0.5f) * STEP

    private const val SKY = 0xFF17191E.toInt()
    private const val WHITE = 0xFFF4F4F5.toInt()
    private const val SOFT = 0xFFD9DADF.toInt()
    private const val DIM = 0xFF8A8A93.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)

    // ---- the finds: a steady "random" from the find's number, the same sum the document's memory does
    private fun rnd(x: X, salt: Float): X { val s = sin(x * 12.9898f + salt) * 43758.547f; return s - floor(s) }
    private fun fxOf(n: X): X = floor(rnd(n, 3f) * COLS.toFloat()) * STEP + STEP / 2f
    private fun kindOf(n: X): X = min(floor(rnd(n, 7f) * 4.35f), 4f)
    private fun rnd(x: Float, salt: Float): Float { val s = kotlin.math.sin(x * 12.9898f + salt) * 43758.547f; return s - kotlin.math.floor(s) }
    private fun fxOf(n: Float) = kotlin.math.floor(rnd(n, 3f) * COLS) * STEP + STEP / 2f
    private fun kindOf(n: Float) = minOf(kotlin.math.floor(rnd(n, 7f) * 4.35f), 4f).toInt()
    /** Where each kind stands on the shelf. */
    private fun shelfX(i: Int) = 34f + i * 34f
    private fun shelfX(i: X): X = i * 34f + 34f
    private const val SHELF_Y = 40f

    private const val GOLD = 0xFFE9B43C.toInt()
    private const val SILVER = 0xFFC3C8D2.toInt()
    private const val BLUE = 0xFF4FA3E0.toInt()
    private const val SOCK = 0xFFE0566B.toInt()
    private const val CONE = 0xFFFFD34D.toInt()
    private const val HOLE = 0xFF20232A.toInt()

    /** One find, glossy, about 18 across, centred on the origin. */
    private fun Ink.thing(kind: Int) {
        when (kind) {
            0 -> { ball(0f, 0f, 8f, GOLD); ring(k(0f), k(0f), k(5f), 1.3f, Ink.shade(GOLD, -0.3f)) }
            1 -> {
                box(-1f, -1.6f, 13f, 3.2f, 1.6f, Ink.shade(SILVER, -0.2f))
                box(7.5f, 1f, 2.6f, 4.5f, 0.6f, Ink.shade(SILVER, -0.2f)); box(3.5f, 1f, 2.6f, 3.4f, 0.6f, Ink.shade(SILVER, -0.2f))
                ball(-5f, 0f, 5.5f, SILVER); circle(-5f, 0f, 2f, HOLE)
                box(0f, -1.4f, 10f, 1f, 0.5f, 0xCCFFFFFF.toInt())
            }
            2 -> { ball(0f, 0f, 8f, BLUE); for ((dx, dy) in listOf(-2.4f to -2.4f, 2.4f to -2.4f, -2.4f to 2.4f, 2.4f to 2.4f)) circle(dx, dy, 1.3f, HOLE) }
            3 -> {
                box(-3f, -8f, 9f, 13f, 3f, 0x59000000); box(-5f, -10f, 9f, 13f, 3.5f, SOCK); box(-5f, -2f, 13f, 8f, 4f, SOCK)
                box(-5f, -8f, 9f, 2.4f, 0f, WHITE); box(-5f, -4.4f, 9f, 2f, 0f, WHITE)
                box(-3.5f, -9f, 2f, 9f, 1f, 0x66FFFFFF); circle(5f, 2f, 1.2f, 0xCCFFFFFF.toInt())
            }
            else -> {
                glow(k(0f), k(0f), k(6f), CONE)
                ball(0f, 4f, 5.5f, CONE); ball(0f, -1f, 6.5f, CONE); ball(0f, -6.5f, 4.5f, CONE)
                for (y in listOf(-4f, 1f, 5.5f)) line(k(-4f), k(y), k(4f), k(y), 1f, Ink.shade(CONE, -0.35f))
                spark(k(4f), k(-8f), k(1.8f), 0xFFFFFFFF.toInt())
            }
        }
    }

    // ---- the art (assets/fluff/<style>, see docs/mockups/fluff-contract.md)
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float, val n: Map<String, Float>) { operator fun get(key: String) = n[key] ?: 0f }
    private class Art(val bg: Pic, val ground: Pic, val heaps: List<Pic>, val tufts: List<Pic>, val puff: Pic, val body: Pic, val wheel: Pic, val fill: Pic, val shadow: Pic,
        val ink: Int, val dim: Int, val accent: Int)
    /** The looks, in the order of the settings: each a folder of assets/fluff. */
    val STYLES = listOf("nothing", "paper")   // clay dropped by the owner, 30.11.2026 (a stored 1 or 2 now means paper)
    private val arts = HashMap<String, Art?>()

    private fun art(context: Context): Art? {
        val dir = "fluff/" + STYLES[Fluffs.style(context)]
        if (arts.containsKey(dir)) return arts[dir]
        val art = try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val u = w / m.getDouble("frame").toFloat()
            // sizes and points come from meta, in the art's pixels (the packed picture itself is smaller)
            fun pic(name: String, o: JSONObject?): Pic {
                val bytes = context.assets.open("$dir/$name.webp").use { it.readBytes() }
                val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val n = o?.keys()?.asSequence()?.toList()?.associateWith { o.getDouble(it).toFloat() * u } ?: emptyMap()
                return Pic(b, EncodedImage(bytes, b.width, b.height), n["w"] ?: w, n["h"] ?: h, n)
            }
            fun color(key: String, default: String) = android.graphics.Color.parseColor(m.optString(key, default))
            val robot = m.getJSONObject("robot")
            Art(pic("bg", null), pic("ground", m.getJSONObject("ground")),
                listOf("heap_a", "heap_b").map { pic(it, m.getJSONObject("heaps").getJSONObject(it)) },
                listOf("tuft_a", "tuft_b", "tuft_c").map { pic(it, m.getJSONObject("tufts").getJSONObject(it)) },
                pic("puff", m.getJSONObject("puff")), pic("body", robot.getJSONObject("body")), pic("wheel", robot.getJSONObject("wheel")),
                pic("fill", robot.getJSONObject("fill")), pic("robot_shadow", robot.getJSONObject("shadow")),
                color("ink", "#F4F4F5"), color("dim", "#8A8A93"), color("accent", "#B03DFF"))
        } catch (e: Exception) { android.util.Log.w("Fluff", "no art in $dir, drawing plainly: $e"); null }
        arts[dir] = art
        return art
    }

    private fun Ink.pic(p: Pic, x: Float, y: Float, alpha: X? = null) = image(p.bmp, p.enc, x, y, p.w, p.h, alpha)
    /** Glitch visiting takes this world's look: paper in the paper style, 3D (glossy) in the 3D one (the owner, 30.11.2026). */
    private fun Ink.ghostHere(context: Context, x: X, y: X, s: Float, t: X, glitch: X, alpha: X? = null) =
        miniGhost(context, x, y, s, t, glitch, alpha, if (STYLES[Fluffs.style(context)] == "paper") n7.fidgetwidgets.ghost.GhostArt.PAPER else n7.fidgetwidgets.ghost.GhostArt.GLOSS)
    private fun eqX(a: X, b: X): X = clamp01(1f - abs(a - b) * 2f)

    /** [week]: the best day of the week so far (the shelf's record); [guest]: Glitch is visiting and hides in the find's drift. */
    private fun draw(context: Context, week: Float, guest: Boolean): Ink = Ink().apply {
        val a = art(context)
        val showClock = Fluffs.clock(context) && !still
        val egg = window(et, 0f, EGG_LEN)
        val fn = V(E.FN)
        val fd = V(E.FD)
        val fa = V(E.FA)
        val gd = V(E.GD)
        val bt = V(E.BT)
        val bal = window(bt, 0f, BAL_LEN)
        val fx = fxOf(fn)
        // Glitch: still hidden in the find's drift / dug out a moment ago (the last find was him)
        val hidden = if (guest) eqX(gd, k(0f)) else k(0f)
        val popping = if (guest) eqX(gd, fn) * window(fa, 0f, POP_LEN) else k(0f)
        // where the nozzle's mouth is
        val nozX = rx + dir * (if (a != null) a.body["nozX"] - a.body["feetX"] else NOZ)
        val nozY = if (a != null) GROUND + a.body["nozY"] - a.body["feetY"] else GROUND - 6f
        if (a != null) pic(a.bg, 0f, 0f)
        else {
            box(0f, 0f, w, h, 0f, SKY)
            for (i in 0 until 5) { circle(60f + i * 105f, 120f - (i % 2) * 14f, 44f, 0xFF20242B.toInt()); box(56f + i * 105f, 120f, 8f, 90f, 0f, 0xFF20242B.toInt()) }
        }

        // ---- fluff in the air: it drifts down, and what comes near the working nozzle is pulled in
        val r = Random(11)
        for (i in 0 until 16) {
            val fall = 14f + r.nextFloat() * 16f
            val px = k(r.nextFloat() * w) + sin(t * (0.5f + r.nextFloat()) + i * 1.3f) * 14f
            val py = (t * fall + r.nextFloat() * 240f) % 240f - 20f
            val dx = nozX - px
            val dy = k(nozY) - py
            val pull = clamp01(1f - pow(dx * dx + dy * dy + 1f, k(0.5f)) / 80f) * wk
            val size = 2.5f + r.nextFloat() * 2.5f
            if (a != null) { val p = a.tufts[i % a.tufts.size]; at(px + dx * pull, py + dy * pull, t * (20f + i * 3f), (1f - pull) * (0.6f + size * 0.12f)) { pic(p, -p.w / 2f, -p.h / 2f) } }
            else circle(px + dx * pull, py + dy * pull, (1f - pull) * size, if (i % 3 == 0) SOFT else WHITE)
        }

        // ---- the drifts, each sinking into the ground as it is sucked away
        for (i in 0 until COLS) {
            val hgt = V(E.H + i)
            if (a != null) { val p = a.heaps[i % a.heaps.size]; at(k(colX(i)), k(GROUND + 3f) - hgt) { pic(p, -p["tx"], -p["ty"]) } }
            else {
                circle(k(colX(i)), k(GROUND + 30f) - hgt, k(32f), WHITE)
                circle(k(colX(i) - 12f), k(GROUND + 26f) - hgt * 0.8f, k(24f), SOFT)
            }
        }

        // ---- the find's own drift: Glitch's eyes peek over it while he hides; its fluff stirs; a glint now and then
        val mound = max(fd * 1.1f, hidden * 30f) * (1f - popping)
        gate(hidden * (1f - popping), 0f, 0f) {
            ghostHere(context, fx, k(GROUND - 46f) + sin(t * 1.4f) * 2f, 0.42f, t, k(0f))
        }
        if (a != null) { val p = a.heaps[1]; at(fx, k(GROUND + 3f) - mound, null, k(0.62f)) { pic(p, -p["tx"], -p["ty"]) } }
        else circle(fx, k(GROUND + 24f) - mound, k(22f), WHITE)
        gate(step(fd - 1f) * (1f - hidden), 0f, 0f) {
            for (i in 0 until 3) {
                val wx = fx + (i - 1f) * 9f + sin(t * 7f + i * 2.1f) * 3f
                val wy = k(GROUND - 2f) - mound + sin(t * 11f + i * 1.7f) * 3f
                if (a != null) { val p = a.tufts[i]; at(wx, wy, sin(t * 9f + i) * 40f, k(0.45f)) { pic(p, -p.w / 2f, -p.h / 2f) } }
                else circle(wx, wy, k(3f), WHITE)
            }
            val blink = window((t * 0.6f + 0.3f) % 1f, 0f, 0.12f)
            spark(fx + 6f, k(GROUND + 2f) - mound * 0.6f, blink * 2.6f, 0xFFFFFFFF.toInt())
        }

        if (a != null) image(a.ground.bmp, a.ground.enc, 0f, a.ground["y"], w, a.ground["h"])
        else {
            box(0f, GROUND, w, h - GROUND, 0f, 0xFF0F1013.toInt())
            line(k(0f), k(GROUND), k(w), k(GROUND), 2f, 0xFF2C2F36.toInt())
        }

        // ---- what goes up the nozzle
        for (i in 0 until 6) {
            val p = (t * 2.2f + i / 6f) % 1f
            val sx = nozX + dir * ((1f - p) * 26f) + sin(p * 9f + i) * 3f
            val sy = k(nozY) - sin(p * PI.toFloat()) * 10f + (1f - p) * 4f
            if (a != null) { val q = a.tufts[i % a.tufts.size]; at(sx, sy, t * 200f, (1f - p) * wk) { pic(q, -q.w / 2f, -q.h / 2f) } }
            else circle(sx, sy, (1f - p) * 4f * wk, WHITE)
        }

        // ---- the robot: it swells before the sneeze, and the sneeze throws it back head over heels;
        // the balloon puffs it up, floats it off over the top and brings it down under a parachute of fluff
        val since = et - POP
        val swell = smooth(et / POP) * (1f - step(since)) * egg
        val thrown = step(since) * egg
        val roll = smooth(since / 0.9f) * thrown
        val hop = sin(clamp01(since / 0.9f) * PI.toFloat()) * thrown
        val fill = (count % CAP) / CAP
        val up = step(2.0f - bt) * bal
        val down = step(bt - 2.0f) * bal
        val puffed = smooth(bt / 0.8f) * up
        val lift = (easeIn((bt - 0.8f) / 1.2f) * 300f) * up + (1f - smooth((bt - 2.1f) / 2.5f)) * 220f * down
        val land = spring(bt - 4.6f, 14f, 5f) * bal
        val sway = sin(bt * 3f) * 10f * down * (1f - step(bt - 4.6f))
        val turn = roll * -360f + sin(t * 30f) * swell * 3f + sway
        val size = swell * 0.45f + puffed * 0.55f + 1f + wk * sin(t * 40f) * 0.015f
        val bodyTop = if (a != null) a.body["feetY"] else 42f
        if (a != null) {
            val b = a.body
            at(rx, k(GROUND + 1f), null, (k(1f) - hop * 0.4f) * (1f - clamp01(lift / 160f))) { pic(a.shadow, -a.shadow.w / 2f, -a.shadow.h / 2f) }
            at(rx - dir * roll * 40f, k(GROUND) - hop * 46f - lift, null, dir * (land * 0.12f + 1f), k(1f) - land * 0.12f) {
                // it turns and swells about its middle
                val cx = b.w / 2f - b["feetX"]
                val cy = b.h / 2f - b["feetY"]
                at(k(cx), k(cy), turn, size) {
                    val ox = -b.w / 2f
                    val oy = -b.h / 2f
                    pic(b, ox, oy)
                    at(k(ox + a.fill["ax"]), k(oy + a.fill["ay"]), null, k(1f), fill + swell * (1f - fill)) { pic(a.fill, -a.fill.w / 2f, -a.fill.h) }
                    val spin = rx * (360f / (PI.toFloat() * a.wheel.h))
                    at(k(ox + a.wheel["ax"]), k(oy + a.wheel["ay"]), spin) { pic(a.wheel, -a.wheel.w / 2f, -a.wheel.h / 2f) }
                    at(k(ox + a.wheel["bx"]), k(oy + a.wheel["by"]), spin) { pic(a.wheel, -a.wheel.w / 2f, -a.wheel.h / 2f) }
                }
            }
        } else at(rx - dir * roll * 40f, k(GROUND) - hop * 46f - lift, null, dir, k(1f)) {
            at(k(0f), k(-24f), turn, size) {
                box(-30f, -18f, 56f, 36f, 14f, WHITE)
                box(-26f, -14f, 20f, 28f, 6f, 0xFF2A2D33.toInt())
                box(k(-24f), k(12f) - fill * 24f, k(16f), fill * 24f, 4f, SOFT)
                circle(14f, -4f, 6f, 0xFF17191E.toInt())
                circle(k(15.5f), k(-5.5f), k(2f) + wk * 1f, RED)
                line(k(24f), k(8f), k(NOZ), k(18f), 7f, DIM)
            }
            circle(-18f, -5f, 6f, DIM)
            circle(14f, -5f, 6f, DIM)
        }
        // the parachute of fluff over it on the way down
        gate(down * (1f - step(bt - 4.7f)), 0f, 0f) {
            at(rx, k(GROUND - bodyTop - 6f) - lift, sway) {
                val cw = 46f
                for (s in listOf(-1f, 1f)) line(k(s * 8f), k(0f), k(s * cw * 0.9f), k(-34f), 1.2f, 0xCCF4F4F5.toInt())
                line(k(0f), k(0f), k(0f), k(-38f), 1.2f, 0xCCF4F4F5.toInt())
                for (i in 0 until 7) {
                    val ang = PI.toFloat() * (i / 6f)
                    val px = -kotlin.math.cos(ang) * cw
                    val py = -40f - kotlin.math.sin(ang) * 22f
                    if (a != null) at(k(px), k(py) + sin(t * 5f + i) * 1.5f, t * 30f + i * 50f, k(30f / a.puff.w)) { pic(a.puff, -a.puff.w / 2f, -a.puff.h / 2f) }
                    else circle(k(px), k(py), k(14f), if (i % 2 == 0) WHITE else SOFT)
                }
            }
        }
        gate(bal * window(bt, 0.6f, 2.8f), w / 2f, 84f) {
            at(k(w / 2f), k(84f), null, spring(bt - 0.6f, 10f, 3f) * 0.4f + 1f) { words("ЧИСТО!", 0f, 0f, 34f, RED, anchor = 0f, bold = true) }
        }

        // ---- the egg: the sneeze, fluff flying at you
        gate(thrown, w / 2f, h / 2f) {
            val q = Random(5)
            for (i in 0 until 22) {
                val ang = q.nextFloat() * 2f * PI.toFloat()
                val z = q.nextFloat()
                val d = easeOut(since / 1.8f) * (50f + z * 230f)
                val fade = 1f - smooth((since - 1.9f) / 0.9f)
                val x = rx + d * kotlin.math.cos(ang)
                val y = k(GROUND - 30f) + d * kotlin.math.sin(ang) * 0.7f
                val grow = (since * z * 5f + 1f) * (3f + z * 5f) * fade
                if (a != null) at(x, y, since * (60f + i * 9f), grow * (2f / a.puff.w)) { pic(a.puff, -a.puff.w / 2f, -a.puff.h / 2f) }
                else circle(x, y, grow, if (i % 4 == 0) SOFT else WHITE)
            }
            at(k(w / 2f), k(84f), null, spring(since, 10f, 3f) * 0.4f + 1f) { words("АПЧХИ!", 0f, 0f, 34f, RED, anchor = 0f, bold = true) }
        }

        // ---- Glitch dug out: up he jumps all fluffy, shakes it off in a fan of fluff and flies home
        if (guest) gate(popping, 0f, 0f) {
            val jump = easeOut(fa / 0.45f) * 62f
            val away = easeIn((fa - 1.7f) / 1.4f)
            val shake = sin(fa * 46f) * 5f * window(fa, 0.6f, 1.5f)
            val gx = fx + shake + away * 240f
            val gy = k(GROUND - 46f) - jump - away * 170f + sin(fa * 6f) * 2f
            ghostHere(context, gx, gy, 0.42f, t, k(0f))
            // the fluff on him: a coat at first, flung off in a fan as he shakes
            val q = Random(9)
            for (i in 0 until 12) {
                val ang = q.nextFloat() * 2f * PI.toFloat()
                val rr = 10f + q.nextFloat() * 12f
                val fling = easeOut((fa - 0.6f) / 0.9f) * (40f + q.nextFloat() * 60f)
                val fade = 1f - smooth((fa - 1.3f) / 0.5f)
                val px = gx + (fling + rr) * kotlin.math.cos(ang)
                val py = gy + 22f + (fling * 0.7f + rr) * kotlin.math.sin(ang)
                if (a != null) { val p = a.tufts[i % a.tufts.size]; at(px, py, fa * 90f + i * 30f, fade * (0.75f + (i % 3) * 0.15f)) { pic(p, -p.w / 2f, -p.h / 2f) } }
                else circle(px, py, fade * 6f, WHITE)
            }
            gate(window(fa, 0.5f, 1.9f), 0f, 0f) { at(gx - 4f, gy - 12f) { ghostSay("нашёл меня!") } }
        }

        // ---- the time of day (a widget should also be of use)
        if (showClock) {
            val sec = V(E.SEC)
            val hh = floor(sec / 3600f)
            val mm = floor(sec / 60f) % 60f
            number(hh, 2, true, k(w / 2f - 5f), k(46f), 30f, a?.ink ?: WHITE, anchor = 1f, weight = 500)
            words(":", w / 2f, 46f - 2f, 30f, a?.ink ?: WHITE, anchor = 0f)
            number(mm, 2, true, k(w / 2f + 5f), k(46f), 30f, a?.ink ?: WHITE, anchor = -1f, weight = 500)
        }

        // ---- the shelf: today's finds, each kind with its count (not found yet today: a dim place)
        val ca = V(E.CA)
        val cb = V(E.CB)
        val counts = listOf(ca % 100f, floor(ca / 100f) % 100f, floor(ca / 10000f), cb % 100f, floor(cb / 100f))
        val last = kindOf(fn - 1f)
        val landed = (1f - popping) * step(fa - 0.9f) * step(1.6f - fa)
        box(18f, SHELF_Y + 11f, 6f + KINDS * 34f, 3f, 1.5f, (a?.dim ?: DIM) and 0xFFFFFF or 0x99000000.toInt())
        for (i in 0 until KINDS) {
            val c = counts[i]
            circle(shelfX(i), SHELF_Y, 8.5f, 0x22FFFFFF)
            // the one just found bounces as it lands
            val bounce = spring(fa - 0.9f, 16f, 6f) * landed * eqX(last, k(i.toFloat())) * 0.5f + 1f
            only(step(c - 0.5f)) { at(k(shelfX(i)), k(SHELF_Y), null, bounce) { thing(i) } }
            only(step(c - 1.5f)) { number(c, 2, false, k(shelfX(i) + 11f), k(SHELF_Y + 9f), 10f, a?.ink ?: WHITE, anchor = 1f, weight = 600) }
        }
        val today = counts.reduce { s, c -> s + c }
        words("рекорд недели", 20f, SHELF_Y + 28f, 10f, a?.dim ?: DIM)
        number(max(today, week), 3, false, k(92f), k(SHELF_Y + 28f), 10f, a?.ink ?: WHITE, weight = 600)

        // ---- a find on its way: it pops out of the drift and flies up onto its place on the shelf
        gate((1f - popping) * window(fa, 0f, 0.95f), 0f, 0f) {
            val fromX = fxOf(fn - 1f)
            val p = easeOut(fa / 0.9f)
            val x = fromX + (shelfX(last) - fromX) * p
            val y = k(GROUND - 12f) + (SHELF_Y - (GROUND - 12f)) * p - sin(p * PI.toFloat()) * 60f
            val s = spring(fa, 12f, 4f) * 0.5f + 1.6f - p * 0.6f
            for (i in 0 until KINDS) pick(last, i) { at(x, y, (1f - p) * 360f, s) { thing(i) } }
            // a puff of fluff where it came out
            for (i in 0 until 5) {
                val ang = PI.toFloat() * (0.15f + i * 0.175f)
                val d = easeOut(fa / 0.5f) * 24f
                circle(fromX - kotlin.math.cos(ang) * 1f * d, k(GROUND - 6f) - d * kotlin.math.sin(ang), (1f - smooth(fa / 0.6f)) * 5f, WHITE)
            }
        }
    }

    override fun minutely(context: Context) = Fluffs.clock(context)

    private fun guest(context: Context) = Visits.at(context, Visits.FLUFF, FluffWidget::class.java)

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        if (homeScreen) Fluffs.bank(context)
        val guest = guest(context)
        val shelf = Fluffs.finds(context)
        val baseA = shelf[0] + shelf[1] * 100f + shelf[2] * 10000f
        val baseB = shelf[3] + shelf[4] * 100f
        val seed = (System.currentTimeMillis() / 1000L % 997L).toFloat()
        return InkDoc.build(
            profile.withEncodedImages(), w, h, "Fluff vacuum", SLOTS, draw(context, Fluffs.weekBest(context).toFloat(), guest), SKY, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    val dt = clock - v(CLK)
                    // the first frame of a new document lays the fluff out and puts the robot in its place
                    set(INIT, eq(v(WARM), 2f))
                    set(VDT, rclamp(0f, 0.05f, dt) * SPEED)
                    set(SDT, rclamp(0f, 0.05f, dt) * SUCK)
                    // fluff also falls while nobody looks: the time away counts (up to an hour)
                    set(GDT, rclamp(0f, 3600f, dt) * GROW)
                    // left alone for a few seconds, the robot goes on its round from end to end and back, cleaning as it goes; a tap still calls it
                    set(TAP_AT, v(TAP_AT) + v(T1) * (clock + SHIFT - v(TAP_AT)) - v(BACK))
                    set(MAN, step(v(TAP_AT) + (MANUAL - SHIFT) - clock))
                    set(ROUND, androidx.compose.remote.creation.sin(clock * 0.11f) * (w / 2f - 40f) + w / 2f)
                    // "on its round" worked out now, from this frame's last tap: from memory it is a frame late and wiped the first tap's target
                    val roaming = rf((step(clock + SHIFT - v(TAP_AT) - MANUAL) * (v(T1) * -1f + 1f)).toFloat())
                    set(TX, v(TX) + v(T1) * (rclamp(30f, w - 30f, v(TAPX)) - v(TX)) + roaming * (v(ROUND) - v(TX)) + v(INIT) * 150f)
                    set(RX, v(RX) + rmax(rmin(v(TX) - v(RX), v(VDT)), v(VDT) * -1f) + v(INIT) * 150f)
                    set(DIR, v(DIR) + step(rabs(v(TX) - v(RX)) - 2f) * (rclamp(-1f, 1f, (v(TX) - v(RX)) * 1000f) - v(DIR)) + v(INIT))
                    set(NOZX, v(RX) + v(DIR) * NOZ)
                    for (i in 0 until COLS) {
                        val near = step(rabs(v(NOZX) - colX(i)) * -1f + REACH)
                        set(H + i, rclamp(0f, MAX, v(H + i) + v(GDT) + v(INIT) * start[i] - near * v(SDT)))
                    }
                    var sum = v(H)
                    for (i in 1 until COLS) sum = sum + v(H + i)
                    set(SUM, sum)
                    set(PSUM, v(SUM))
                    // what the heaps lost since the last frame went into the tank
                    set(COUNT, v(COUNT) + rmax(v(PSUM) - v(SUM), rf(0f)))
                    set(WK, v(WK) + (step(v(PSUM) - v(SUM) - 0.01f) - v(WK)) * 0.25f)
                    set(LVL, rfloor(v(COUNT) / CAP))
                    set(EGG, v(EGG) + step(rfloor(v(COUNT) / CAP) - v(LVL) - 0.5f) * (clock + SHIFT - v(EGG)) - v(BACK))

                    // ---- the find: its number picks its place and kind; only the robot you steer digs it out
                    set(FX, rfloor(rand(v(FN), 3f) * COLS.toFloat()) * STEP + STEP / 2f)
                    set(KIND, rmin(rfloor(rand(v(FN), 7f) * 4.35f), rf(4f)))
                    set(NEARF, step(rabs(v(NOZX) - v(FX)) * -1f + REACH) * v(MAN))
                    set(FD, rclamp(0f, DEEP, v(FD) + v(GDT) - v(NEARF) * v(SDT)) + (v(FOUND) + v(INIT)) * BURY)
                    // out: its drift is gone (once: the next frame buries the next one); not in the first frames, while the memory settles
                    set(FOUND, step(rmin(v(FD) * -1f + 1f, v(WARM) - 9f)) * (v(FOUND) * -1f + 1f))
                    set(FN, v(FN) + v(FOUND) + v(INIT) * seed)
                    set(FAT, v(FAT) + v(FOUND) * (clock + SHIFT - v(FAT)) - v(BACK))
                    if (guest) {
                        // while Glitch hides, the find is him: he is not put on the shelf
                        set(GD, v(GD) + v(FOUND) * eq(v(GD), 0f) * (v(FN) + 1f))
                        set(GOT, v(FOUND) * (eq(v(GD), 0f) * -1f + 1f))
                    } else set(GOT, v(FOUND))
                    // the shelf, packed: a coin adds 1, a key 100, a button 10000 (1 - 4801.5k + 4900.5k² at k = 0, 1, 2); a sock 1, a cone 100
                    val today = rf(RemoteContext.FLOAT_DAY_OF_YEAR)
                    set(DAY, today)
                    set(SAME, rclamp(0f, 1f, rabs(v(DAY) - today) * -2f + 1f))
                    set(CA, v(CA) * v(SAME) + v(INIT) * baseA + v(GOT) * ((v(KIND) * 4900.5f - 4801.5f) * v(KIND) + 1f) * rclamp(0f, 1f, v(KIND) * -1f + 3f))
                    set(CB, v(CB) * v(SAME) + v(INIT) * baseB + v(GOT) * (v(KIND) * 99f - 296f) * rclamp(0f, 1f, v(KIND) - 2f))
                    // the balloon: every drift cleaned away at once, with you steering (and not again for a while)
                    set(BAL, v(BAL) + step(rmin(rmin(v(SUM) * -1f + CLEAN, v(MAN) - 0.5f), clock + SHIFT - v(BAL) - 15f)) * (clock + SHIFT - v(BAL)) - v(BACK))
                }
            },
            values = {
                with(c) {
                    arrayOf(clock, v(RX), v(DIR), v(WK), v(COUNT), stored(clock + SHIFT - v(EGG) + back)) + Array(COLS) { v(H + it) } +
                        arrayOf(secOfDay, v(FN), v(FD), stored(clock + SHIFT - v(FAT) + back), v(KIND), v(CA), v(CB), v(GD), stored(clock + SHIFT - v(BAL) + back))
                }
            },
            cover = true, extra = intArrayOf(COUNT, SUM, GD, CA, CB),
        )
    }

    // ---- the app's own copy: the picture on older phones
    private val heaps = start.copyOf()
    private var robot = 150f
    private var target = 150f
    private var facing = 1f
    private var working = 0f
    private var collected = 0f
    private var eggAt = -1000f
    private var last = -1f
    private var tapAt = -1000f
    private var findNo = (System.currentTimeMillis() / 1000L % 997L).toFloat()
    private var depth = BURY
    private var foundAt = -1000f
    private var glitchOut = 0f
    private var balloonAt = -1000f
    private var shelf: IntArray? = null

    private fun sync(context: Context, now: Float) {
        if (last < 0f) last = now
        val got = shelf ?: Fluffs.finds(context).also { shelf = it }
        val guest = guest(context)
        var x = last
        val grown = ((now - x).coerceIn(0f, 3600f) - (now - x).coerceIn(0f, 2f)) * GROW
        for (i in 0 until COLS) heaps[i] = (heaps[i] + grown).coerceAtMost(MAX)
        depth = (depth + grown).coerceAtMost(DEEP)
        x = maxOf(x, now - 2f)
        var changed = false
        while (x < now) {
            val dt = minOf(1f / 30f, now - x)
            x += dt
            val go = (target - robot).coerceIn(-SPEED * dt, SPEED * dt)
            if (kotlin.math.abs(target - robot) > 2f) facing = if (target > robot) 1f else -1f
            robot += go
            var took = 0f
            val nozzle = robot + facing * NOZ
            for (i in 0 until COLS) {
                val before = heaps[i]
                heaps[i] = (before + GROW * dt - (if (kotlin.math.abs(nozzle - colX(i)) < REACH) SUCK * dt else 0f)).coerceIn(0f, MAX)
                took += (before - heaps[i]).coerceAtLeast(0f)
            }
            working += ((if (took > 0.0003f) 1f else 0f) - working) * 0.4f
            if (floor((collected + took) / CAP) > floor(collected / CAP)) {
                eggAt = x
                if (Fluffs.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 900L, 50), Triple(POP, 60L, 255), Triple(POP + 0.9f, 20L, 140)))
            }
            collected += took
            // the find: only while you steer
            val manual = x - tapAt < MANUAL
            depth = (depth + GROW * dt - (if (manual && kotlin.math.abs(nozzle - fxOf(findNo)) < REACH) SUCK * dt else 0f)).coerceIn(0f, DEEP)
            if (depth < 1f) {
                if (guest && glitchOut == 0f) glitchOut = findNo + 1f
                else got[kindOf(findNo)]++
                findNo += 1f; foundAt = x; depth = BURY; changed = true
                if (Fluffs.haptics(context)) InkWidgets.click(context, 200)
            }
            if (manual && heaps.sum() < CLEAN && x - balloonAt > BAL_LEN + 10f) {
                balloonAt = x
                if (Fluffs.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 200), Triple(0.8f, 60L, 255), Triple(4.6f, 30L, 160)))
            }
        }
        if (changed) Fluffs.setFinds(context, got)
        last = now
    }
    private fun floor(x: Float) = kotlin.math.floor(x)

    override fun ink(context: Context) = draw(context, Fluffs.weekBest(context).toFloat(), guest(context))
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        val got = shelf ?: IntArray(KINDS)
        return FloatArray(E.SIZE).also {
            it[E.SEC] = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 3600f + it.get(java.util.Calendar.MINUTE) * 60f }
            it[E.T] = t; it[E.RX] = robot; it[E.DIR] = facing; it[E.WK] = working; it[E.COUNT] = collected; it[E.ET] = t - eggAt
            for (i in 0 until COLS) it[E.H + i] = heaps[i]
            it[E.FN] = findNo; it[E.FD] = depth; it[E.FA] = t - foundAt; it[E.KIND] = kindOf(findNo).toFloat()
            it[E.CA] = got[0] + got[1] * 100f + got[2] * 10000f; it[E.CB] = got[3] + got[4] * 100f
            it[E.GD] = glitchOut; it[E.BT] = t - balloonAt
        }
    }
    override fun moving(t: Float) = kotlin.math.abs(target - robot) > 1f || working > 0.05f || t - eggAt < EGG_LEN || t - foundAt < POP_LEN || t - balloonAt < BAL_LEN

    override fun tap(context: Context, x: Float, y: Float) {
        sync(context, now())
        target = x.coerceIn(30f, w - 30f)
        tapAt = now()
        visits(context, heaps.sum(), glitchOut > 0f)
        if (Fluffs.haptics(context)) InkWidgets.click(context, 150)
    }

    /** From the home screen: the document keeps the game and sends along how much it has collected, the drifts, Glitch and the shelf. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        Fluffs.seen(context, extra.getOrElse(0) { 0f } / POINT)
        val ca = extra.getOrElse(3) { -1f }
        val cb = extra.getOrElse(4) { -1f }
        if (ca >= 0f && cb >= 0f) {
            val a = ca.toInt(); val b = cb.toInt()
            Fluffs.setFinds(context, intArrayOf(a % 100, a / 100 % 100, a / 10000, b % 100, b / 100))
        }
        visits(context, extra.getOrElse(1) { 0f }, extra.getOrElse(2) { 0f } > 0f)
        if (Fluffs.haptics(context)) InkWidgets.click(context, 150)
    }

    /** Glitch comes to hide when the drifts have grown above half and you are cleaning; dug out, he goes home. */
    private fun visits(context: Context, drifts: Float, dugOut: Boolean) {
        val v = Visits
        v.touch(context, v.FLUFF)
        if (v.at(context, v.FLUFF)) { if (dugOut) v.comeHomeLater(context, (POP_LEN * 1000f).toLong() + 300L) }
        else if (drifts > COLS * MAX / 2f) v.want(context, v.FLUFF)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(rx: Float, dir: Float, wk: Float, count: Float, cut: Int = 0, et: Float = 100f, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.SEC] = 9f * 3600f + 41f * 60f
            it[E.T] = 10f + rx * 0.01f; it[E.RX] = rx; it[E.DIR] = dir; it[E.WK] = wk; it[E.COUNT] = count; it[E.ET] = et
            for (i in 0 until COLS) it[E.H + i] = if (i < cut) 0f else start[i]
            it[E.FN] = 12f; it[E.FD] = BURY; it[E.FA] = 100f; it[E.KIND] = kindOf(12f).toFloat(); it[E.CA] = 0f; it[E.CB] = 0f; it[E.GD] = 0f; it[E.BT] = 100f
            body(it)
        }
        val shelfFull: (FloatArray) -> Unit = { it[E.CA] = 3f + 1 * 100f + 2 * 10000f; it[E.CB] = 1f + 1 * 100f }
        val out = arrayListOf("новый" to e(150f, 1f, 0f, 0f), "сосёт" to e(210f, 1f, 1f, 120f, 5), "влево" to e(330f, -1f, 1f, 300f, 9), "чисто" to e(460f, 1f, 0f, 560f, 13))
        out += "завалило" to e(150f, 1f, 0f, 0f).also { for (i in 0 until COLS) it[E.H + i] = MAX }
        for (x in listOf(0.5f, 1.8f, 3.6f)) out += "яйцо $x" to e(300f, 1f, 0f, 610f, 8, x)
        // a find: it stirs, comes out and flies to the shelf
        out += "находка" to e(150f, 1f, 0f, 0f) { it[E.FD] = 8f; shelfFull(it) }
        for (fa in listOf(0.15f, 0.45f, 0.8f, 1.05f)) out += "на полку $fa" to e(200f, 1f, 1f, 50f, 4) { it[E.FN] = 13f; it[E.FA] = fa; it[E.FD] = BURY; shelfFull(it) }
        // the balloon
        for (bt in listOf(0.5f, 1.4f, 2.6f, 3.8f, 4.7f)) out += "шар $bt" to e(260f, 1f, 0f, 200f, 13) { it[E.BT] = bt; shelfFull(it) }
        // Glitch (drawn when he is visiting): hidden, then dug out
        out += "глитч прячется" to e(120f, 1f, 0f, 0f) { it[E.GD] = 0f }
        for (fa in listOf(0.3f, 0.9f, 1.6f, 2.4f)) out += "глитч $fa" to e(200f, 1f, 1f, 50f, 4) { it[E.FN] = 13f; it[E.GD] = 13f; it[E.FA] = fa }
        return out
    }
}

object Fluffs {
    private fun prefs(context: Context) = context.getSharedPreferences("fluff", Context.MODE_PRIVATE)
    /** Which look: an index into [FluffDef.STYLES]. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, FluffDef.STYLES.size - 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    fun clock(context: Context) = prefs(context).getBoolean("clock", true)
    fun setClock(context: Context, value: Boolean) = prefs(context).edit().putBoolean("clock", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** Points collected before the document now on screen was made. */
    fun total(context: Context) = prefs(context).getFloat("total", 0f)
    /** The document on screen has collected [points] so far: kept, so that a new document starts from the sum. */
    fun seen(context: Context, points: Float) = prefs(context).edit().putFloat("live", points).apply()
    /** Before a new document is made: what the last one collected joins the total. */
    fun bank(context: Context) { val p = prefs(context); p.edit().putFloat("total", p.getFloat("total", 0f) + p.getFloat("live", 0f)).putFloat("live", 0f).apply() }

    /** Days counted from 1970, local time. */
    private fun dayNo(): Int { val c = java.util.Calendar.getInstance(); return ((c.timeInMillis + c.get(java.util.Calendar.ZONE_OFFSET) + c.get(java.util.Calendar.DST_OFFSET)) / 86_400_000L).toInt() }
    /** Today's shelf: how many of each kind (zeros on a new day). */
    fun finds(context: Context): IntArray {
        val p = prefs(context)
        if (p.getInt("findsDay", -1) != dayNo()) return IntArray(FluffDef.KINDS)
        return (p.getString("finds", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.let { l -> IntArray(FluffDef.KINDS) { l.getOrElse(it) { 0 } } }
    }
    /** Today's shelf as the widget counts it; the day's sum also goes into the week's days. */
    fun setFinds(context: Context, counts: IntArray) {
        val day = dayNo()
        val week = days(context).filterKeys { it > day - 7 }.toMutableMap()
        week[day] = counts.sum()
        prefs(context).edit().putInt("findsDay", day).putString("finds", counts.joinToString(","))
            .putString("week", week.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
    }
    private fun days(context: Context): Map<Int, Int> = (prefs(context).getString("week", "") ?: "").split(",").mapNotNull {
        val kv = it.split(":"); if (kv.size == 2) kv[0].toIntOrNull()?.let { d -> kv[1].toIntOrNull()?.let { n -> d to n } } else null
    }.toMap()
    /** The best day of the last seven. */
    fun weekBest(context: Context): Int { val day = dayNo(); return days(context).filterKeys { it > day - 7 }.values.maxOrNull() ?: 0 }
}
