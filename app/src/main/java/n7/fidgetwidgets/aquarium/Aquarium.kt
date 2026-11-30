package n7.fidgetwidgets.aquarium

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
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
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
import kotlin.math.PI

/**
 * The aquarium is a water tracker (the owner's choice of 29.11.2026). A tap on the water asks
 * "+1 glass?"; a tap on the question counts the glass (a stray touch counts nothing). The water
 * stands as high as the day's glasses against the goal, the fish come one by one as it rises, and at
 * midnight the tank is empty again. The count is drawn with the set's own digits.
 * Still alive under the finger: a fish (it bolts), the chest (it opens), the snail (it hides), a plant
 * (it shakes), the lamp (a switch). Easter egg: the chest five times in a row: something huge swims
 * up behind and one giant eye looks in. Two sizes: 4×2 and 2×2 (the middle of the same tank).
 */
class AquariumWidget : InkProvider(AquariumDef) { override fun onDisabled(context: Context) = n7.fidgetwidgets.liquid.LiquidService.rest(context) }
class AquariumSqWidget : InkProvider(AquariumSqDef) { override fun onDisabled(context: Context) = n7.fidgetwidgets.liquid.LiquidService.rest(context) }

/** The 2×2 size: a square window onto the same tank. */
object AquariumSqDef : InkDef("aquariumsq", 260f, 260f, AquariumSqWidget::class.java, 1360, 4540) {
    override val daily = true
    override fun playsItself(context: Context) = !Tank.tilt(context)
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = AquariumDef.build(context, profile, if (homeScreen) touchActionId() else null, AquariumDef.SQUARE, key)
    override fun ink(context: Context) = AquariumDef.inkFor(context, AquariumDef.SQUARE)
    override fun env(context: Context, t: Float) = AquariumDef.envFor(context, t, AquariumDef.SQUARE)
    override fun moving(t: Float) = AquariumDef.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = AquariumDef.tapAt(context, x, y, AquariumDef.SQUARE)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = AquariumDef.tapFrom(context, x, y, extra, AquariumDef.SQUARE, key)
    override fun samples(context: Context) = AquariumDef.samples(context)
    override fun tapZones(context: Context) = AquariumDef.zonesFor(context, AquariumDef.SQUARE)
    override fun zoneTapped(context: Context, id: Int, x: Float, y: Float) = AquariumDef.act(context, id, AquariumDef.SQUARE)
}

object AquariumDef : InkDef("aquarium", 520f, 260f, AquariumWidget::class.java, 1240, 4480) {
    const val FISH = 4
    /** How many things arrive day by day. */
    const val DAILY = 8
    const val EGG_LEN = 5.2f
    private const val NEED = 5
    private const val GAP = 1.5f
    /** How long a pellet lasts, how fast it sinks; how long a fish bolts; how long the night is. */
    private const val LIFE = 14f
    private const val SINK = 42f
    private const val BOLT = 0.7f
    private const val NIGHT = 15f
    /** How long the question "+1 glass?" waits for its answer. */
    const val ASK_LEN = 4f

    /** A size: how far the window is moved into the tank, how wide it is, and its middle (in the tank's units). */
    class Lay(val ox: Float, val vw: Float) { val cx = ox + vw / 2f; val sq = vw < 400f }
    val WIDE = Lay(0f, 520f)
    val SQUARE = Lay(180f, 260f)
    /** Each fish's home and roaming in this size. */
    private fun hx(l: Lay, i: Int) = if (l.sq) l.cx + (homeX[i] - 260f) * 0.42f else homeX[i]
    private fun rx(l: Lay, i: Int) = if (l.sq) roamX[i] * 0.42f else roamX[i]
    /** The glass that brings each fish: with a goal of 8, the 1st, 3rd, 5th and 7th. */
    private fun from(goal: Int, i: Int) = kotlin.math.round((2 * i + 1) * goal / 8f).toInt().coerceAtLeast(1)
    /** Where the water stands with no glasses at all. */
    private fun low(p: Place) = p.sand - 48f
    private fun lineAt(p: Place, level: Float, goal: Int) = low(p) - (level / goal).coerceIn(0f, 1f) * (low(p) - p.water)

    // each fish: where it likes to be, how far it roams, how fast (two slow waves, so it never repeats soon)
    private val homeX = floatArrayOf(150f, 330f, 250f, 400f)
    private val homeY = floatArrayOf(90f, 120f, 165f, 70f)
    private val roamX = floatArrayOf(110f, 150f, 190f, 90f)
    private val roamY = floatArrayOf(30f, 40f, 22f, 26f)
    private val waveX = floatArrayOf(0.21f, 0.15f, 0.11f, 0.27f)
    private val waveY = floatArrayOf(0.37f, 0.29f, 0.23f, 0.43f)
    private val speed = floatArrayOf(34f, 26f, 22f, 40f)

    /** Where the things are, in drawing units: from the art, or these when there is none. */
    private class Place(val water: Float, val sand: Float, val chestX: Float, val chestY: Float, val lampX: Float, val lampY: Float, val plantAX: Float, val plantAY: Float, val plantBX: Float, val plantBY: Float, chestLeft: Float) {
        /** The snail walks to the left of the chest: the middle of its walk, and how far it goes each way. */
        val snailA = ((chestLeft - 80f) / 2f).coerceAtLeast(30f)
        val snailC = 50f + snailA
    }
    private val plain = Place(22f, 216f, 390f, 200f, 440f, 16f, 90f, 170f, 480f, 180f, 364f)

    private object E {
        const val T = 0; const val FOODX = 1; const val FOODY = 2; const val FON = 3; const val EAT = 4; const val FED = 5
        const val CHEST = 6; const val SNAIL = 7; const val PA = 8; const val PB = 9; const val LAMP = 10; const val ET = 11
        const val FISH = 12   // then x, y, facing, since it bolted: for each fish
        const val SEC = FISH + 4 * AquariumDef.FISH   // seconds since midnight
        const val DAY = SEC + 1   // since each of the day-by-day things was tapped
        /** The water: the level shown (glasses, on its way to the count), the question (on, how long), since a glass was counted, the tilt of the phone. */
        const val LVL = DAY + AquariumDef.DAILY; const val ASK = LVL + 1; const val ASKT = LVL + 2; const val OKT = LVL + 3; const val TILT = LVL + 4
        const val SIZE = LVL + 5
    }
    private val t = V(E.T)
    private val et = V(E.ET)

    // ---- the memory
    private const val DT = FIRST
    private const val INIT = FIRST + 1
    private const val T2 = FIRST + 2
    private const val DROP = FIRST + 3
    private const val FOODX = FIRST + 4
    private const val FOOD_AT = FIRST + 5
    private const val EAT_AT = FIRST + 6
    private const val FON = FIRST + 7
    private const val FOODY = FIRST + 8
    private const val ATE = FIRST + 9
    private const val ATE0 = FIRST + 10
    private const val FED = FIRST + 11
    private const val SNX = FIRST + 12
    private const val HC = FIRST + 13
    private const val HS = FIRST + 14
    private const val HPA = FIRST + 15
    private const val HPB = FIRST + 16
    private const val HL = FIRST + 17
    private const val CHEST_AT = FIRST + 18
    private const val SNAIL_AT = FIRST + 19
    private const val PA_AT = FIRST + 20
    private const val PB_AT = FIRST + 21
    private const val LAMP_AT = FIRST + 22
    private const val C_AT = FIRST + 23
    private const val C_NEAR = FIRST + 24
    private const val C_CHAIN = FIRST + 25
    private const val EGG = FIRST + 26
    /** Per fish, [PER] numbers each. */
    private const val F0 = FIRST + 27
    private const val PER = 12
    private const val WX = 0; private const val WY = 1; private const val BOLTING = 2; private const val TX = 3; private const val TY = 4; private const val STEP = 5
    private const val PX = 6; private const val PY = 7; private const val FACE = 8; private const val BOLT_AT = 9; private const val HIT = 10; private const val NEAR = 11
    /** The day-by-day things: for each, whether the tap hit it and when. */
    private const val D0 = F0 + PER * FISH
    private const val T3 = D0 + 2 * DAILY
    private const val SUM_A = T3 + 1
    private const val SUM_B = T3 + 2
    /** The lamp: when it was last switched on again, and whether it is off now. */
    private const val LIT_AT = T3 + 3
    private const val NIGHT_ON = T3 + 4
    /** The glasses counted in this document, the question (when asked, when answered, open now, answered on this frame, asked on this frame), the level shown and its step, the water line. */
    private const val GL = T3 + 5
    private const val ASK_AT = T3 + 6
    private const val OK_AT = T3 + 7
    private const val ASKING = T3 + 8
    private const val HQ = T3 + 9
    private const val OPEN = T3 + 10
    private const val LVLS = T3 + 11
    private const val MOVE = T3 + 12
    private const val LINE = T3 + 13
    /** For each fish: 1 once its glass has been drunk. */
    private const val HERE = T3 + 14
    /** How far the phone leans (-1..1, like a weight on a spring) and how fast that is changing. */
    private const val LEAN = HERE + FISH
    private const val LEANV = LEAN + 1
    private const val SLOTS = 27 + PER * FISH + 2 * DAILY + 14 + FISH + 2

    private fun snailX(clock: X, p: Place): X = sin(clock * 0.02f) * p.snailA + p.snailC

    // =========================================================================================== the art
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float, val n: Map<String, Float>) { operator fun get(key: String) = n[key] ?: 0f }
    private class Art(val bg: Pic, val night: Pic, val front: Pic?, val lamp: Pic, val glow: Pic, val bodies: List<Pic>, val tails: List<Pic>, val chest: Pic, val lid: Pic,
        val snail: Pic, val shell: Pic, val plantA: Pic, val plantB: Pic, val food: Pic, val bubble: Pic, val heart: Pic, val monster: Pic, val eye: Pic,
        val ink: Int, val dim: Int, val accent: Int, val air: Int, val place: Place,
        /** What arrives day by day (daily.json), the clock's digits 0..9, its colon, and its box (w, h, colonW, x, y, gap). */
        val daily: List<Pic>, val digits: List<Pic>, val colon: Pic?, val clock: Map<String, Float>)
    private val KINDS = listOf("sitter", "prop", "crawler", "floater")
    private val kinds = HashMap<Pic, Int>()
    private fun kind(p: Pic) = kinds[p] ?: 0
    /** The looks, in the order of the settings: each a folder of assets/aquarium. */
    val STYLES = listOf("paper", "nothing")
    private val arts = HashMap<String, Art?>()

    private fun art(context: Context): Art? {
        val dir = "aquarium/" + STYLES[Tank.style(context)]
        if (arts.containsKey(dir)) return arts[dir]
        val art = try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val u = w / m.getDouble("frame").toFloat()
            fun pic(name: String, o: JSONObject?): Pic {
                val bytes = context.assets.open("$dir/$name.webp").use { it.readBytes() }
                val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val n = o?.keys()?.asSequence()?.toList()?.associateWith { o.getDouble(it).toFloat() * u } ?: emptyMap()
                return Pic(b, EncodedImage(bytes, b.width, b.height), n["w"] ?: w, n["h"] ?: h, n)
            }
            fun color(key: String, default: String) = android.graphics.Color.parseColor(m.optString(key, default))
            val fish = m.getJSONObject("fish")
            val chest = m.getJSONObject("chest")
            val snail = m.getJSONObject("snail")
            val plants = m.getJSONObject("plants")
            val base = pic("chest_base", chest.getJSONObject("base"))
            val lamp = pic("lamp", m.getJSONObject("lamp"))
            val pa = pic("plant_a", plants.getJSONObject("plant_a"))
            val pb = pic("plant_b", plants.getJSONObject("plant_b"))
            var daily = emptyList<Pic>(); var digits = emptyList<Pic>(); var colon: Pic? = null; var clockBox = emptyMap<String, Float>()
            try {
                val d = JSONObject(context.assets.open("$dir/daily.json").bufferedReader().use { it.readText() })
                val items = d.getJSONArray("items")
                daily = (0 until minOf(items.length(), DAILY)).map { i -> val o = items.getJSONObject(i); val kind = o.getString("kind"); val name = o.getString("name"); o.remove("kind"); o.remove("name"); pic("day_$name", o).also { kinds[it] = KINDS.indexOf(kind).coerceAtLeast(0) } }
                d.optJSONObject("clock")?.let { c -> digits = (0..9).map { pic("digit_$it", c) }; colon = pic("colon", c); clockBox = c.keys().asSequence().toList().associateWith { c.getDouble(it).toFloat() * u } }
            } catch (e: Exception) { android.util.Log.i("Aquarium", "no daily things in $dir: $e") }
            Art(pic("bg", null), pic("night", null), try { pic("front", null) } catch (e: Exception) { null }, lamp, pic("lamp_glow", m.getJSONObject("lamp_glow")),
                (1..FISH).map { pic("fish${it}_body", fish.getJSONObject("fish$it").getJSONObject("body")) }, (1..FISH).map { pic("fish${it}_tail", fish.getJSONObject("fish$it").getJSONObject("tail")) },
                base, pic("chest_lid", chest.getJSONObject("lid")), pic("snail_body", snail.getJSONObject("body")), pic("snail_shell", snail.getJSONObject("shell")), pa, pb,
                pic("food", m.getJSONObject("food")), pic("bubble", m.getJSONObject("bubble")), pic("heart", m.getJSONObject("heart")), pic("monster", m.getJSONObject("monster")), pic("eye", m.getJSONObject("eye")),
                color("ink", "#FFFFFF"), color("dim", "#CFE3F2"), color("accent", "#FFD24A"), color("air", if (dir.endsWith("nothing")) "#060607" else "#EFE3C3"),
                Place(m.getDouble("waterY").toFloat() * u, m.getDouble("sandY").toFloat() * u, base["x"] + base.w / 2f, base["y"] + base.h / 2f, lamp["x"] + lamp.w / 2f, lamp["y"] + lamp.h / 2f,
                    pa["x"], pa["y"] - pa.h * 0.45f, pb["x"], pb["y"] - pb.h * 0.45f, base["x"]),
                daily, digits, colon, clockBox)
        } catch (e: Exception) { android.util.Log.w("Aquarium", "no art in $dir, drawing plainly: $e"); null }
        arts[dir] = art
        return art
    }

    private fun Ink.pic(p: Pic, x: Float, y: Float, alpha: X? = null) = image(p.bmp, p.enc, x, y, p.w, p.h, alpha)

    // =========================================================================================== the drawing
    private val plainFish = intArrayOf(0xFFFF8A3D.toInt(), 0xFF4FC3F7.toInt(), 0xFFFFD54F.toInt(), 0xFFEF5350.toInt())

    private fun draw(context: Context, lay: Lay): Ink = Ink().apply { at(-lay.ox, 0f) { scene(context, lay) } }
    fun inkFor(context: Context, lay: Lay) = draw(context, lay)

    private fun Ink.scene(context: Context, lay: Lay) {
        val a = art(context)
        val showClock = false
        val p = a?.place ?: plain
        val grown = 1f
        val goal = Tank.goal(context)
        val glasses = V(E.FED)
        val level = V(E.LVL)
        val line = k(low(p)) - clamp01(level / goal.toFloat()) * (low(p) - p.water)
        val dots = STYLES[Tank.style(context)] == "nothing"
        val airColor = a?.air ?: 0xFFEFE3C3.toInt()
        /** The air above the water: a sheet with a wavy lower edge, leaning with the phone. */
        fun air(color: Int) = at(k(lay.cx), line + sin(t * 1.3f) * 1.2f, V(E.TILT) * 14f) {
            box(-460f, -460f, 920f, 460f, 0f, color)
            for (j in -11..11) circle(sin(t * 0.7f) * 8f + j * 30f, sin(t * 1.9f + j.toFloat()) * 1.5f - 3f, k(16f), color)
            if (dots) line(k(-460f), k(14f), k(460f), k(14f), 1.5f, a?.dim ?: 0xFF9A9891.toInt())
        }
        val dark = V(E.LAMP)
        val egg = window(et, 0f, EGG_LEN)
        val gloom = bump(et, 0f, 0.8f, EGG_LEN - 0.8f, EGG_LEN) * egg

        // ---- the tank
        if (a != null) {
            pic(a.bg, 0f, 0f)
            pic(a.night, 0f, 0f, clamp01(dark + gloom * 0.7f))
            // the egg: something huge goes by behind everything
            gate(egg, w / 2f, h / 2f) { at(smooth(et / EGG_LEN) * (w + a.monster.w) - a.monster.w, k(p.water + 20f) + sin(et * 1.3f) * 8f) { pic(a.monster, 0f, 0f, gloom * 0.85f) } }
            air(airColor)
            only(step(dark + gloom - 0.5f)) { air(if (dots) 0xFF000000.toInt() else 0xFF14232E.toInt()) }
            // the lamp hangs: it swings with the phone, and its light with it
            at(k(p.lampX), k(a.lamp["y"]), V(E.TILT) * 22f) {
                pic(a.glow, a.glow["x"] - p.lampX, a.glow["y"] - a.lamp["y"], 1f - clamp01(dark + gloom))
                pic(a.lamp, a.lamp["x"] - p.lampX, 0f)
            }
        } else {
            box(0f, 0f, w, h, 0f, 0xFF10324A.toInt())
            box(k(0f), k(0f), k(w), clamp01(dark + gloom * 0.7f) * h, 0f, 0xFF04101C.toInt())
            gate(egg, w / 2f, h / 2f) { at(smooth(et / EGG_LEN) * (w + 400f) - 400f, k(110f)) { box(0f, -50f, 380f, 100f, 50f, 0xFF061826.toInt()) } }
            air(airColor)
            box(0f, p.sand, w, h - p.sand, 0f, 0xFFC9B27A.toInt())
            box(p.lampX - 40f, 0f, 80f, 14f, 6f, 0xFFE8E8E8.toInt())
        }

        // ---- the plant at the back, the chest, the snail
        fun plant(sprite: Pic?, x: Float, y: Float, since: X, phase: Float, color: Int) {
            val deg = sin(t * 0.8f + phase) * 4f + spring(since, 14f, 3f) * 18f
            if (sprite != null) at(k(sprite["x"]), k(sprite["y"]), deg) { pic(sprite, -sprite["rx"], -sprite["ry"]) }
            else at(k(x), k(p.sand), deg) { for (i in -1..1) line(k(i * 8f), k(0f), k(i * 14f), k(-90f + kotlin.math.abs(i) * 20f), 7f, color) }
        }
        val here = a?.daily?.take(Tank.things(context)) ?: emptyList()
        fun thing(i: Int, d: Pic) {
            val since = V(E.DAY + i)
            val hop = sin(clamp01(since / 0.5f) * PI.toFloat()) * 18f
            when (kind(d)) {
                1 -> {
                    at(k(d["x"]), k(d["y"]), spring(since, 14f, 4f) * 8f) { pic(d, -d["px"], -d["py"]) }
                    gate(window(since, 0f, 2.2f), d["x"], d["y"]) {
                        for (j in 0 until 5) { val rise = (since * 70f + j * 29f) % 140f; at(k(d["x"]) + sin(since * 5f + j * 2f) * 5f, k(d["y"] - d.h * 0.7f) - rise, null, (1f - rise / 140f) * (1f - smooth((since - 1.5f) / 0.7f)) * 0.8f) { a?.bubble?.let { b -> pic(b, -b.w / 2f, -b.h / 2f) } } }
                    }
                }
                2 -> { val away = sin(t * 0.13f + i) * d["range"]; at(k(d["x"]) + away, k(d["y"]) - hop, spring(since, 16f, 4f) * 14f, step(cos(t * 0.13f + i)) * 2f - 1f, k(1f)) { pic(d, -d["px"], -d["py"]) } }
                3 -> at(k(d["x"]) + sin(t * 0.5f + i) * 6f, k(d["y"]) + sin(t * 0.9f + i * 1.7f) * 5f - sin(clamp01(since / 0.9f) * PI.toFloat()) * 26f, sin(t * 0.7f + i) * 4f + spring(since, 12f, 3f) * 10f) { pic(d, -d["px"], -d["py"]) }
                else -> at(k(d["x"]), k(d["y"]) - hop, spring(since, 16f, 4f) * 14f, k(1f) + spring(since - 0.5f, 20f, 8f) * 0.08f) { pic(d, -d["px"], -d["py"]) }
            }
        }
        here.forEachIndexed { i, d -> if (kind(d) == 1) thing(i, d) }
        plant(a?.plantA, p.plantAX, p.plantAY, V(E.PA), 0f, 0xFF2E9E6B.toInt())

        val ct = V(E.CHEST)
        val open = bump(ct, 0f, 0.25f, 1.7f, 2.1f) + spring(ct, 16f, 5f) * 0.15f
        if (a != null) {
            pic(a.chest, a.chest["x"], a.chest["y"])
            at(k(a.lid["ax"]), k(a.lid["ay"]), open * -70f) { pic(a.lid, -a.lid["px"], -a.lid["py"]) }
        } else {
            box(p.chestX - 26f, p.chestY - 4f, 52f, 26f, 4f, 0xFF8D5A2B.toInt())
            at(k(p.chestX - 26f), k(p.chestY - 4f), open * -70f) { box(0f, -14f, 52f, 14f, 6f, 0xFFB5793C.toInt()) }
        }
        // the chest's bubbles go up in a column
        gate(window(ct, 0f, 3f), p.chestX, p.chestY) {
            for (i in 0 until 8) {
                val rise = (ct * 80f + i * 31f) % 190f
                val fade = (1f - rise / 190f) * (1f - smooth((ct - 2.2f) / 0.8f))
                val bx = k(p.chestX) + sin(ct * 4f + i * 1.9f) * (4f + i)
                val by = k(p.chestY - 10f) - rise
                if (a != null) at(bx, by, null, fade * (0.6f + (i % 3) * 0.3f)) { pic(a.bubble, -a.bubble.w / 2f, -a.bubble.h / 2f) }
                else circle(bx, by, fade * (3f + i % 3), 0x99FFFFFF.toInt())
            }
        }

        val st = V(E.SNAIL)
        val hide = bump(st, 0f, 0.2f, 2.2f, 2.7f)
        val sx = snailX(t, p)
        val sdir = step(cos(t * 0.02f)) * 2f - 1f
        if (a != null) at(sx, k(p.sand), null, sdir, k(1f)) {
            val ox = -a.shell["bx"]
            val oy = -a.shell["by"]
            at(hide * (-a.snail.w * 0.55f), k(0f)) { pic(a.snail, ox + a.snail["ax"], oy + a.snail["ay"]) }
            at(k(0f), k(0f), spring(st, 18f, 5f) * 8f) { pic(a.shell, ox, oy) }
        } else at(sx, k(p.sand), null, sdir, k(1f)) {
            box(k(-4f), k(-6f), (1f - hide) * 22f + 2f, k(6f), 3f, 0xFFE0C097.toInt())
            circle(-4f, -11f, 10f, 0xFF9C6B3F.toInt())
        }

        here.forEachIndexed { i, d -> if (kind(d) == 0 || kind(d) == 2) thing(i, d) }

        // ---- the fish
        for (i in 0 until FISH) {
            val fx = V(E.FISH + i * 4)
            val fy = V(E.FISH + i * 4 + 1)
            val face = V(E.FISH + i * 4 + 2)
            val bt = V(E.FISH + i * 4 + 3)
            val bolting = window(bt, 0f, BOLT)
            val wag = sin(t * (7f + i) + bolting * t * 20f + i * 2f) * (20f + bolting * 14f)
            val here1 = clamp01(level - (from(goal, i) - 1f))
            val size = smooth(here1) * (1f - i * 0.04f)
            at(fx, fy + sin(t * 1.7f + i * 1.3f) * 2.5f, sin(t * 0.9f + i) * 3f, face * size, size) {
                if (a != null) {
                    val b = a.bodies[i]
                    val tl = a.tails[i]
                    at(k(tl["ax"] - b["cx"]), k(tl["ay"] - b["cy"]), wag) { pic(tl, -tl["px"], -tl["py"]) }
                    pic(b, -b["cx"], -b["cy"])
                } else {
                    at(k(-16f), k(0f), wag) { box(-14f, -8f, 14f, 16f, 4f, plainFish[i]) }
                    box(-18f, -11f + i, 38f, 22f - i * 2f, 11f, plainFish[i])
                    circle(10f, -3f, 3.5f, 0xFFFFFFFF.toInt()); circle(11f, -3f, 1.8f, 0xFF101010.toInt())
                }
            }
            // bubbles where it bolted from
            gate(window(bt, 0f, 1.3f) * step(here1 - 0.5f), 0f, 0f) {
                for (j in 0 until 4) {
                    val bx = fx - face * (22f + j * 9f) + sin(bt * 9f + j * 2f) * 3f
                    val by = fy - bt * (40f + j * 14f)
                    if (a != null) at(bx, by, null, (1f - bt / 1.3f) * (0.5f + j * 0.15f)) { pic(a.bubble, -a.bubble.w / 2f, -a.bubble.h / 2f) }
                    else circle(bx, by, (1f - bt / 1.3f) * (2.5f + j), 0x99FFFFFF.toInt())
                }
            }
        }

        here.forEachIndexed { i, d -> if (kind(d) == 3) thing(i, d) }

        // ---- the pellet, and a heart where it was eaten
        val foodX = V(E.FOODX)
        val foodY = V(E.FOODY)
        gate(V(E.FON), 0f, 0f) {
            if (a != null) at(foodX + sin(t * 3f) * 2f, foodY, t * 60f) { pic(a.food, -a.food.w / 2f, -a.food.h / 2f) }
            else circle(foodX + sin(t * 3f) * 2f, foodY, k(4f), 0xFFB5651D.toInt())
        }
        val since = V(E.EAT)
        gate(window(since, 0f, 1.1f), 0f, 0f) {
            at(foodX, foodY - since * 34f, null, spring(since, 12f, 4f) * 0.5f + clamp01(since * 6f)) {
                if (a != null) pic(a.heart, -a.heart.w / 2f, -a.heart.h / 2f, 1f - smooth((since - 0.7f) / 0.4f))
                else { circle(-3f, 0f, 4f, 0xFFFF5A7A.toInt()); circle(3f, 0f, 4f, 0xFFFF5A7A.toInt()) }
            }
        }

        plant(a?.plantB, p.plantBX, p.plantBY, V(E.PB), 2f, 0xFF3CB37B.toInt())

        // ---- the egg: the eye comes up to the glass, looks about, goes
        gate(egg, w / 2f, h / 2f) {
            val come = smooth((et - 1.4f) / 0.9f) * (1f - smooth((et - (EGG_LEN - 1.1f)) / 0.9f))
            val look = sin(et * 2.4f) * 14f * come
            at(k(lay.cx) + look, k(h / 2f) + sin(et * 1.7f) * 5f, sin(et * 1.1f) * 3f, come * 1.5f + spring(et - 2.3f, 9f, 3f) * 0.12f) {
                if (a != null) pic(a.eye, -a.eye.w / 2f, -a.eye.h / 2f)
                else { circle(0f, 0f, 70f, 0xFFF4F1E4.toInt()); circle(0f, 0f, 40f, 0xFF2E7D6B.toInt()); circle(0f, 0f, 20f, 0xFF050505.toInt()); circle(-10f, -12f, 8f, 0xFFFFFFFF.toInt()) }
            }
        }
        a?.front?.let { pic(it, 0f, 0f) }

        // ---- the time of day (a widget should also be of use)
        if (showClock && a != null && a.digits.size == 10) {
            // the clock lives in the tank: each digit a thing of its own, bobbing; the minutes' last digit swells for a moment when it changes
            val sec = V(E.SEC)
            val hh = n7.fidgetwidgets.ink.floor(sec / 3600f)
            val mm = n7.fidgetwidgets.ink.floor(sec / 60f) % 60f
            val places = listOf(n7.fidgetwidgets.ink.floor(hh / 10f), hh % 10f, n7.fidgetwidgets.ink.floor(mm / 10f), mm % 10f)
            val c = a.clock
            val dw = c["w"] ?: 0f; val dh = c["h"] ?: 0f; val cw = c["colonW"] ?: 0f; val gap = c["gap"] ?: 0f
            val total = dw * 4f + cw + gap * 4f
            var left = (c["x"] ?: w / 2f) - total / 2f
            val cy = c["y"] ?: 40f
            val fresh = step(1.5f - sec % 60f)
            for (place in 0 until 4) {
                if (place == 2) { a.colon?.let { col -> at(k(left + cw / 2f), k(cy) + sin(t * 1.1f) * 1.5f, null, sin(t * 3.14f) * 0.06f + 1f) { image(col.bmp, col.enc, -cw / 2f, -dh / 2f, cw, dh) } }; left += cw + gap }
                val bobY = k(cy) + sin(t * 1.3f + place * 1.1f) * 2.5f
                val lean = sin(t * 0.9f + place * 1.7f) * 3f
                val size = if (place == 3) fresh * 0.14f + 1f else k(1f)
                for (n in 0..9) only(1f - step(n7.fidgetwidgets.ink.abs(places[place] - n.toFloat()) - 0.5f)) { at(k(left + dw / 2f), bobY, lean, size) { image(a.digits[n].bmp, a.digits[n].enc, -dw / 2f, -dh / 2f, dw, dh) } }
                left += dw + gap
            }
        } else if (showClock) {
            val sec = V(E.SEC)
            val hh = n7.fidgetwidgets.ink.floor(sec / 3600f)
            val mm = n7.fidgetwidgets.ink.floor(sec / 60f) % 60f
            number(hh, 2, true, k(w / 2f - 5f), k(46f), 30f, a?.ink ?: 0xFFFFFFFF.toInt(), anchor = 1f, weight = 500)
            words(":", w / 2f, 46f - 2f, 30f, a?.ink ?: 0xFFFFFFFF.toInt(), anchor = 0f)
            number(mm, 2, true, k(w / 2f + 5f), k(46f), 30f, a?.ink ?: 0xFFFFFFFF.toInt(), anchor = -1f, weight = 500)
        }
        // ---- the count: glasses drunk / the goal, in the set's digits; under it a drop for every glass of the goal
        val okt = V(E.OKT)
        val cy = 50f
        val digits = a?.digits?.takeIf { it.size == 10 }
        val ink = a?.ink ?: 0xFFFFFFFF.toInt()
        if (digits != null) {
            val ratio = (a.clock["w"] ?: 28f) / (a.clock["h"] ?: 35f)
            fun digit(value: X, x: Float, hgt: Float, pop: X) {
                val dw = hgt * ratio
                for (n in 0..9) only(1f - step(n7.fidgetwidgets.ink.abs(value - n.toFloat()) - 0.5f)) {
                    at(k(x + dw / 2f), k(cy) + sin(t * 1.3f + x) * 2f, sin(t * 0.9f + x) * 3f, pop) { image(digits[n].bmp, digits[n].enc, -dw / 2f, -hgt / 2f, dw, hgt) }
                }
            }
            val big = 58f; val small = 34f
            val bw = big * ratio; val sw = small * ratio
            val pop = spring(okt, 14f, 4f) * 0.25f + 1f
            val shown = n7.fidgetwidgets.ink.min(glasses, 99f)
            digit(shown % 10f, lay.cx - 10f - bw, big, pop)
            only(step(shown - 9.5f)) { digit(n7.fidgetwidgets.ink.floor(shown / 10f), lay.cx - 10f - bw * 1.85f, big, pop) }
            line(k(lay.cx - 4f), k(cy + 20f), k(lay.cx + 6f), k(cy - 14f), 3.5f, ink)
            var gx = lay.cx + 12f
            for (ch in goal.toString()) { digit(k((ch - '0').toFloat()), gx, small, k(1f)); gx += sw * 0.85f }
            // the day's goal is reached: a tick
            only(step(glasses - goal + 0.5f)) {
                at(k(gx + 26f), k(cy + 2f), null, spring(okt, 12f, 4f) * 0.3f + 1f) {
                    circle(0f, 0f, 15f, a.accent)
                    line(k(-7f), k(0f), k(-2f), k(6f), 3.5f, 0xFF16303A.toInt()); line(k(-2f), k(6f), k(8f), k(-6f), 3.5f, 0xFF16303A.toInt())
                }
            }
        } else {
            number(glasses, 2, false, k(lay.cx - 8f), k(cy + 12f), 40f, ink, anchor = 1f, weight = 500)
            words("/ $goal", lay.cx, cy + 12f, 24f, ink)
        }
        val gap = if (goal > 10) 15f else 17f
        for (i in 0 until goal) {
            val dx = lay.cx + (i - (goal - 1) / 2f) * gap
            val dy = h - 20f
            ring(k(dx), k(dy), k(4.5f), 1.5f, a?.dim ?: 0xFFCFE3F2.toInt())
            only(step(glasses - i - 0.5f)) { circle(dx, dy, 5.5f, ink); circle(dx, dy - 6f, 2.8f, ink) }
        }

        // ---- the question: a tap on it counts the glass; the bar under it runs out
        val askt = V(E.ASKT)
        gate(V(E.ASK), lay.cx, 132f) {
            at(k(lay.cx), k(132f), null, clamp01(askt * 9f) + spring(askt, 14f, 5f) * 0.12f) {
                box(-93f, -23f, 190f, 54f, 20f, 0x44000000)
                box(-95f, -27f, 190f, 54f, 20f, 0xFFFFF6DE.toInt())
                words("+1 стакан?", -78f, 7f, 20f, 0xFF16303A.toInt(), bold = true)
                circle(64f, 0f, 18f, 0xFF2B7F96.toInt())
                line(k(57f), k(0f), k(62f), k(6f), 3.5f, 0xFFFFF6DE.toInt()); line(k(62f), k(6f), k(72f), k(-6f), 3.5f, 0xFFFFF6DE.toInt())
                box(k(-78f), k(17f), clamp01(1f - askt / ASK_LEN) * 112f, k(2.5f), 1f, 0xFF8FA9AF.toInt())
            }
        }
    }

    // =========================================================================================== the document
    override val daily = true
    /** With "the water leans with the phone" on, the app draws the tank itself: the home screen gives a document no sensors. */
    override fun playsItself(context: Context) = !Tank.tilt(context)

    /** The sizes now on the home screen. */
    fun placed(context: Context): List<InkDef> = listOf(AquariumDef, AquariumSqDef).filter {
        android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetIds(android.content.ComponentName(context, it.provider)).isNotEmpty()
    }
    /** True when the sensor service must draw the tank. */
    fun needsSensors(context: Context) = Tank.tilt(context) && placed(context).isNotEmpty()

    // the water's lean follows the phone like a weight on a spring, so it sloshes past and settles
    private var lean = 0f
    private var leanSpeed = 0f
    /** The service's tick: [ax] is the pull along the screen's width, m/s² (left edge down is positive). */
    fun sensed(context: Context, ax: Float, dt: Float, frame: Int) {
        val target = (ax / 4.5f).coerceIn(-1f, 1f)
        leanSpeed += ((target - lean) * 60f - leanSpeed * 5f) * dt
        lean = (lean + leanSpeed * dt).coerceIn(-1.4f, 1.4f)
        tilt = lean
        // every other tick is plenty for a picture
        if (frame % 2 == 0) for (def in placed(context)) def.pushFrame(context)
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = build(context, profile, if (homeScreen) touchActionId() else null, WIDE, key)

    fun build(context: Context, profile: Profile, touch: Int?, lay: Lay, key: String): ByteArray {
        val base = Tank.count(context).toFloat()
        if (touch != null) Tank.setBase(context, key, base.toInt())
        val goal = Tank.goal(context)
        val ox = lay.ox
        val p = art(context)?.place ?: plain
        val zones = zones(context)
        return InkDoc.build(
            profile.withEncodedImages(), lay.vw, h, "Aquarium", SLOTS, draw(context, lay), 0xFF10324A.toInt(), touch,
            update = {
                with(c) {
                    fun rabs(x: RFloat) = androidx.compose.remote.creation.abs(x)
                    fun rclamp(lo: Float, hi: Float, x: RFloat) = androidx.compose.remote.creation.clamp(lo, hi, x)
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun rsin(x: RFloat) = androidx.compose.remote.creation.sin(x)
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    /** The tap, in the tank's units (the square window is moved into the tank). */
                    fun tapX(): RFloat = if (ox == 0f) v(TAPX) else v(TAPX) + ox
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    set(DT, rclamp(0f, 0.05f, clock - v(CLK)))
                    set(INIT, eq(v(WARM), 2f))
                    // ---- what the tap landed on (the frame its place is known): the chest, the snail, a plant, the lamp, a fish
                    set(SNX, rsin(clock * 0.02f) * p.snailA + p.snailC)
                    set(HC, v(T1) * inBox(p.chestX - ox, p.chestY, 34f, 26f))
                    set(HS, v(T1) * step(rabs(tapX() - v(SNX)) * -1f + 24f) * step(rabs(v(TAPY) - (p.sand - 10f)) * -1f + 20f))
                    set(HPA, v(T1) * inBox(p.plantAX - ox, p.plantAY, 26f, 48f))
                    set(HPB, v(T1) * inBox(p.plantBX - ox, p.plantBY, 26f, 48f))
                    set(HL, v(T1) * inBox(p.lampX - ox, p.lampY, 50f, 22f))
                    mark(CHEST_AT, v(HC)); mark(SNAIL_AT, v(HS)); mark(PA_AT, v(HPA)); mark(PB_AT, v(HPB))
                    // the lamp: a tap puts it out, the next one lights it again
                    set(NIGHT_ON, step(v(LAMP_AT) - v(LIT_AT)))
                    mark(LAMP_AT, v(HL) * (v(NIGHT_ON) * -1f + 1f)); mark(LIT_AT, v(HL) * v(NIGHT_ON))
                    eggChain(HC, C_AT, C_NEAR, C_CHAIN, EGG, NEED, GAP, EGG_LEN)
                    // ---- the phone's lean, where the player reads the sensor (in the app; on the home screen it mostly does not): the water and the lamp follow it with a slosh
                    set(LEANV, v(LEANV) + ((rclamp(-1f, 1f, rf(androidx.compose.remote.core.RemoteContext.FLOAT_ACCELERATION_X) / 4.5f) - v(LEAN)) * 60f - v(LEANV) * 5f) * v(DT))
                    set(LEAN, rclamp(-1.4f, 1.4f, v(LEAN) + v(LEANV) * v(DT)))
                    // ---- the question: a tap on it while it is open counts a glass
                    set(ASKING, step(v(ASK_AT) - v(OK_AT)) * step(since(ASK_AT) * -1f + ASK_LEN))
                    set(HQ, v(T1) * inBox(lay.cx - ox, 132f, 96f, 30f) * v(ASKING))
                    mark(OK_AT, v(HQ))
                    set(GL, v(GL) + v(HQ))
                    // the water rises to the count; the line it stands at
                    set(MOVE, rclamp(-1f, 1f, (v(GL) + base - v(LVLS)) * 50f) * v(DT) * 1.6f)
                    set(LVLS, v(INIT) * base + (v(INIT) * -1f + 1f) * (v(LVLS) + v(MOVE)))
                    set(LINE, rclamp(0f, 1f, v(LVLS) / goal.toFloat()) * (p.water - low(p)) + low(p))
                    // ---- a tap on nothing opens the question (decided a frame later, when the hits are known)
                    set(T2, v(T1))
                    set(T3, v(T2))
                    var hits = v(HC) + v(HS) + v(HPA) + v(HPB) + v(HL) + v(HQ)
                    for (i in 0 until FISH) hits = hits + v(F0 + i * PER + HIT)
                    set(SUM_A, hits)
                    var more = v(D0)
                    for (i in 1 until DAILY) more = more + v(D0 + i * 2)
                    set(SUM_B, more)
                    for (i in 0 until DAILY) {
                        val box = zones.getOrNull(i)
                        set(D0 + i * 2, if (box == null) rf(0f) else v(T1) * inBox(box[0], box[1], box[2], box[3]))
                        mark(D0 + i * 2 + 1, v(D0 + i * 2))
                    }
                    set(OPEN, v(T3) * (rclamp(0f, 1f, v(SUM_A) + v(SUM_B)) * -1f + 1f))
                    mark(ASK_AT, v(OPEN))
                    // a counted glass drops a pellet in as a treat
                    set(DROP, v(HQ))
                    set(FOODX, v(FOODX) + v(DROP) * (v(FOODX) * -1f + lay.cx))
                    mark(FOOD_AT, v(DROP))
                    set(FON, step(v(FOOD_AT) - v(EAT_AT)) * step(since(FOOD_AT) * -1f + LIFE))
                    set(FOODY, rmin(since(FOOD_AT) * SINK + v(LINE), rf(p.sand - 6f)))
                    var near = v(F0 + NEAR)
                    for (i in 1 until FISH) near = near + v(F0 + i * PER + NEAR)
                    set(ATE, rclamp(0f, 1f, near))
                    set(ATE0, v(ATE))
                    mark(EAT_AT, v(ATE))
                    set(FED, v(FED) + v(ATE) * (v(ATE0) * -1f + 1f))
                    // ---- the fish: each steers to where it wants to be: its own slow round, the pellet, or straight ahead when startled
                    for (i in 0 until FISH) {
                        val f = F0 + i * PER
                        set(f + HIT, v(T1) * step(rabs(tapX() - v(f + PX)) * -1f + 28f) * step(rabs(v(TAPY) - v(f + PY)) * -1f + 20f))
                        mark(f + BOLT_AT, v(f + HIT))
                        set(f + BOLTING, step(since(f + BOLT_AT) * -1f + BOLT))
                        set(f + WX, rsin(clock * waveX[i] + i * 1.7f) * rx(lay, i) + hx(lay, i))
                        set(f + WY, (rsin(clock * waveY[i] + i * 2.3f) * 0.5f + 0.5f) * (v(LINE) * -1f + (p.sand - 30f)) + v(LINE) + 16f)
                        set(f + TX, rclamp(lay.ox + 30f, lay.ox + lay.vw - 30f, (v(f + BOLTING) * -1f + 1f) * (v(f + WX) + v(FON) * (v(FOODX) - v(f + WX))) + v(f + BOLTING) * (v(f + PX) + v(f + FACE) * 300f)))
                        set(f + TY, rmin(rmax(v(f + WY) + v(FON) * (v(FOODY) - v(f + WY)), v(LINE) + 16f), rf(p.sand - 14f)))
                        set(f + STEP, v(DT) * (v(FON) * 70f + v(f + BOLTING) * 260f + speed[i]))
                        set(f + PX, v(f + PX) + rmax(rmin(v(f + TX) - v(f + PX), v(f + STEP)), v(f + STEP) * -1f) + v(INIT) * hx(lay, i))
                        set(f + PY, v(f + PY) + rmax(rmin(v(f + TY) - v(f + PY), v(f + STEP) * 0.6f), v(f + STEP) * -0.6f) + v(INIT) * homeY[i])
                        set(f + FACE, v(f + FACE) + step(rabs(v(f + TX) - v(f + PX)) - 3f) * (rclamp(-1f, 1f, (v(f + TX) - v(f + PX)) * 1000f) - v(f + FACE)) + v(INIT))
                        set(f + NEAR, v(FON) * step(rabs(v(f + PX) - v(FOODX)) * -1f + 20f) * step(rabs(v(f + PY) - v(FOODY)) * -1f + 14f) * v(HERE + i))
                        set(HERE + i, step(v(GL) + (base - from(goal, i) + 0.5f)))
                    }
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    fun rclamp(lo: Float, hi: Float, x: RFloat) = androidx.compose.remote.creation.clamp(lo, hi, x)
                    arrayOf(clock, v(FOODX), v(FOODY), v(FON), since(EAT_AT), v(GL) + base, since(CHEST_AT), since(SNAIL_AT), since(PA_AT), since(PB_AT),
                        stored(v(NIGHT_ON) * rclamp(0f, 1f, since(LAMP_AT) * 2f) + (v(NIGHT_ON) * -1f + 1f) * rclamp(0f, 1f, since(LIT_AT) * -2f + 1f)), since(EGG)) +
                        Array(FISH * 4) { val f = F0 + (it / 4) * PER; when (it % 4) { 0 -> v(f + PX); 1 -> v(f + PY); 2 -> v(f + FACE); else -> since(f + BOLT_AT) } } + arrayOf(secOfDay) + Array(DAILY) { since(D0 + it * 2 + 1) } +
                        arrayOf(v(LVLS), v(ASKING), since(ASK_AT), since(OK_AT), v(LEAN))
                }
            },
            cover = true, extra = intArrayOf(GL, ASKING),
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private val x = homeX.copyOf()
    private val y = homeY.copyOf()
    private val face = FloatArray(FISH) { 1f }
    private val boltAt = FloatArray(FISH) { -100f }
    private var foodX = 0f
    private var foodAt = -100f
    private var eatAt = -99f
    private var fed = 0
    private var askAt = -100f
    private var okAt = -99f
    private var shownLevel = -1f
    /** How far the phone leans, -1..1 (from the service that reads the sensor; 0 without it). */
    @Volatile var tilt = 0f
    private fun asking(now: Float) = askAt > okAt && now - askAt < ASK_LEN
    private var chestAt = -100f
    private var snailAt = -100f
    private var paAt = -100f
    private var pbAt = -100f
    private var lampAt = -100f
    private var litAt = -99f
    private fun darkness(t: Float) = if (lampAt > litAt) ((t - lampAt) * 2f).coerceIn(0f, 1f) else (1f - (t - litAt) * 2f).coerceIn(0f, 1f)
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private val thingAt = FloatArray(DAILY) { -100f }

    /** Where a tap counts as a tap on each day-by-day thing now in the tank: centre x, centre y, half width, half height. */
    private fun zones(context: Context): List<FloatArray> = (art(context)?.daily?.take(Tank.things(context)) ?: emptyList()).map { d ->
        if (kind(d) == 3) floatArrayOf(d["x"], d["y"], d.w / 2f + 10f, d.h / 2f + 16f)
        else floatArrayOf(d["x"], d["y"] - d.h / 2f, d.w / 2f + 8f + d["range"], d.h / 2f + 8f)
    }
    private var last = -1f
    private fun foodOn(now: Float) = foodAt > eatAt && now - foodAt < LIFE
    private var foodFrom = 60f
    private fun foodY(p: Place, now: Float) = minOf(foodFrom + (now - foodAt) * SINK, p.sand - 6f)

    private fun sync(context: Context, now: Float, lay: Lay) {
        val p = art(context)?.place ?: plain
        val goal = Tank.goal(context)
        val count = Tank.count(context)
        if (shownLevel < 0f) shownLevel = count.toFloat()
        var s = if (last < 0f) now else maxOf(last, now - 3f)
        while (s < now) {
            val dt = minOf(1f / 30f, now - s)
            s += dt
            val on = foodOn(s)
            shownLevel += (count - shownLevel).coerceIn(-dt * 1.6f, dt * 1.6f)
            val line = lineAt(p, shownLevel, goal)
            for (i in 0 until FISH) {
                val bolting = s - boltAt[i] < BOLT
                val wx = kotlin.math.sin(s * waveX[i] + i * 1.7f) * rx(lay, i) + hx(lay, i)
                val wy = (kotlin.math.sin(s * waveY[i] + i * 2.3f) * 0.5f + 0.5f) * (p.sand - 30f - line) + line + 16f
                val tx = (if (bolting) x[i] + face[i] * 300f else if (on) foodX else wx).coerceIn(lay.ox + 30f, lay.ox + lay.vw - 30f)
                val ty = minOf(maxOf(if (on) foodY(p, s) else wy, line + 16f), p.sand - 14f)
                val step = dt * (speed[i] + (if (on) 70f else 0f) + (if (bolting) 260f else 0f))
                if (kotlin.math.abs(tx - x[i]) > 3f) face[i] = if (tx > x[i]) 1f else -1f
                x[i] += (tx - x[i]).coerceIn(-step, step)
                y[i] += (ty - y[i]).coerceIn(-step * 0.6f, step * 0.6f)
                if (on && count >= from(goal, i) && kotlin.math.abs(x[i] - foodX) < 20f && kotlin.math.abs(y[i] - foodY(p, s)) < 14f) {
                    eatAt = s; fed++
                    if (Tank.haptics(context)) InkWidgets.click(context, 120)
                }
            }
        }
        last = now
    }

    override fun ink(context: Context) = draw(context, WIDE)
    override fun env(context: Context, t: Float) = envFor(context, t, WIDE)
    fun envFor(context: Context, t: Float, lay: Lay): FloatArray {
        sync(context, t, lay)
        val p = art(context)?.place ?: plain
        return FloatArray(E.SIZE).also {
            it[E.SEC] = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 3600f + it.get(java.util.Calendar.MINUTE) * 60f }
            it[E.T] = t; it[E.FOODX] = foodX; it[E.FOODY] = foodY(p, t); it[E.FON] = if (foodOn(t)) 1f else 0f; it[E.EAT] = t - eatAt; it[E.FED] = Tank.count(context).toFloat()
            it[E.LVL] = shownLevel; it[E.ASK] = if (asking(t)) 1f else 0f; it[E.ASKT] = t - askAt; it[E.OKT] = t - okAt; it[E.TILT] = tilt
            for (i in 0 until DAILY) it[E.DAY + i] = t - thingAt[i]
            it[E.CHEST] = t - chestAt; it[E.SNAIL] = t - snailAt; it[E.PA] = t - paAt; it[E.PB] = t - pbAt; it[E.LAMP] = darkness(t); it[E.ET] = t - chain.eggAt
            for (i in 0 until FISH) { it[E.FISH + i * 4] = x[i]; it[E.FISH + i * 4 + 1] = y[i]; it[E.FISH + i * 4 + 2] = face[i]; it[E.FISH + i * 4 + 3] = t - boltAt[i] }
        }
    }
    public override fun moving(t: Float) = asking(t) || t - okAt < 3f || thingAt.any { t - it < 2.2f } || foodOn(t) || t - eatAt < 1.2f || t - chestAt < 3f || t - snailAt < 2.7f || t - paAt < 1.5f || t - pbAt < 1.5f || t - lampAt < 0.6f || t - litAt < 0.6f || chain.playing(t) || boltAt.any { t - it < 1.3f }

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, WIDE)

    fun tapAt(context: Context, wx: Float, ty: Float, lay: Lay) {
        if (needsSensors(context)) n7.fidgetwidgets.liquid.LiquidService.wake(context)
        val tx = wx + lay.ox
        val now = now()
        sync(context, now, lay)
        val p = art(context)?.place ?: plain
        fun box(cx: Float, cy: Float, rx: Float, ry: Float) = kotlin.math.abs(tx - cx) < rx && kotlin.math.abs(ty - cy) < ry
        val fish = (0 until FISH).firstOrNull { box(x[it], y[it], 28f, 20f) }
        val thing = zones(context).indexOfFirst { box(it[0], it[1], it[2], it[3]) }
        act(context, when {
            asking(now) && box(lay.cx, 132f, 96f, 30f) -> HIT_ASK
            thing >= 0 -> HIT_THING + thing
            box(p.chestX, p.chestY, 34f, 26f) -> HIT_CHEST
            box(kotlin.math.sin(now * 0.02f) * p.snailA + p.snailC, p.sand - 10f, 24f, 20f) -> HIT_SNAIL
            box(p.plantAX, p.plantAY, 26f, 48f) -> HIT_PA
            box(p.plantBX, p.plantBY, 26f, 48f) -> HIT_PB
            box(p.lampX, p.lampY, 50f, 22f) -> HIT_LAMP
            fish != null -> HIT_FISH + fish
            else -> HIT_NOTHING
        }, lay, synced = true)
    }

    // what a tap hit: [act] and the tap zones of older phones share these
    private const val HIT_NOTHING = 0
    private const val HIT_ASK = 1
    private const val HIT_CHEST = 2
    private const val HIT_SNAIL = 3
    private const val HIT_PA = 4
    private const val HIT_PB = 5
    private const val HIT_LAMP = 6
    private const val HIT_THING = 10
    private const val HIT_FISH = 30

    /** What a tap on [hit] does. From a tap zone the thing is known already (a fish may have swum on since the picture was drawn). */
    fun act(context: Context, hit: Int, lay: Lay, synced: Boolean = false) {
        val now = now()
        if (!synced) {
            if (needsSensors(context)) n7.fidgetwidgets.liquid.LiquidService.wake(context)
            sync(context, now, lay)
        }
        val p = art(context)?.place ?: plain
        val haptics = Tank.haptics(context)
        when {
            hit == HIT_ASK && asking(now) -> {
                okAt = now
                Tank.setCount(context, Tank.count(context) + 1)
                foodX = lay.cx; foodAt = now; foodFrom = lineAt(p, shownLevel, Tank.goal(context))
                if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 14L, 200), Triple(0.12f, 10L, 110)))
            }
            hit in HIT_THING until HIT_THING + DAILY -> { thingAt[hit - HIT_THING] = now; if (haptics) InkWidgets.click(context, 150) }
            hit == HIT_CHEST -> {
                chestAt = now
                if (chain.hit(now)) { if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 1400L, 30), Triple(2.3f, 80L, 255))) } else if (haptics) InkWidgets.click(context, 200)
            }
            hit == HIT_SNAIL -> { snailAt = now; if (haptics) InkWidgets.click(context, 90) }
            hit == HIT_PA -> { paAt = now; if (haptics) InkWidgets.click(context, 110) }
            hit == HIT_PB -> { pbAt = now; if (haptics) InkWidgets.click(context, 110) }
            hit == HIT_LAMP -> { if (lampAt > litAt) litAt = now else lampAt = now; if (haptics) InkWidgets.click(context, 255) }
            hit in HIT_FISH until HIT_FISH + FISH -> { boltAt[hit - HIT_FISH] = now; if (haptics) InkWidgets.click(context, 170) }
            // a tap on nothing (or on a question that has just run out) asks again
            else -> { askAt = now; if (haptics) InkWidgets.click(context, 110) }
        }
    }

    /**
     * Older phones: every thing [tapAt] reacts to, where the picture shows it now (window units, so
     * moved by the size's [Lay.ox]), stacked so the one [tapAt] prefers lies on top: the water under
     * all, then the fish that are in, the lamp, the plants, the snail, the chest, the day's things,
     * and the question while it is open.
     */
    fun zonesFor(context: Context, lay: Lay): List<n7.fidgetwidgets.ink.TapZone> {
        val now = now()
        sync(context, now, lay)
        val p = art(context)?.place ?: plain
        val ox = lay.ox
        fun box(cx: Float, cy: Float, rx: Float, ry: Float, id: Int) = n7.fidgetwidgets.ink.TapZone.box(cx - ox, cy, rx, ry, id)
        val goal = Tank.goal(context)
        val count = Tank.count(context)
        val out = arrayListOf(n7.fidgetwidgets.ink.TapZone.whole(lay.vw, h, HIT_NOTHING))
        for (i in 0 until FISH) if (count >= from(goal, i)) out += box(x[i], y[i], 28f, 20f, HIT_FISH + i)
        out += box(p.lampX, p.lampY, 50f, 22f, HIT_LAMP)
        out += box(p.plantBX, p.plantBY, 26f, 48f, HIT_PB)
        out += box(p.plantAX, p.plantAY, 26f, 48f, HIT_PA)
        out += box(kotlin.math.sin(now * 0.02f) * p.snailA + p.snailC, p.sand - 10f, 24f, 20f, HIT_SNAIL)
        out += box(p.chestX, p.chestY, 34f, 26f, HIT_CHEST)
        // [tapAt] takes the first thing that fits: the first lies on top
        zones(context).withIndex().reversed().forEach { (i, z) -> out += box(z[0], z[1], z[2], z[3], HIT_THING + i) }
        if (asking(now)) out += box(lay.cx, 132f, 96f, 30f, HIT_ASK)
        return out
    }
    override fun tapZones(context: Context) = zonesFor(context, WIDE)
    override fun zoneTapped(context: Context, id: Int, x: Float, y: Float) = act(context, id, WIDE)

    /** From the home screen: the document plays by itself and sends along the glasses counted in it and whether its question was open. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = tapFrom(context, x, y, extra, WIDE, key)

    fun tapFrom(context: Context, x: Float, y: Float, extra: FloatArray, lay: Lay, key: String) {
        val counted = extra.getOrElse(0) { 0f }.toInt()
        // this very tap answers the question when it was open and the tap is on it: the document counts it a frame later
        val yes = extra.getOrElse(1) { 0f } > 0.5f && kotlin.math.abs(x - lay.vw / 2f) < 96f && kotlin.math.abs(y - 132f) < 30f
        val now = Tank.base(context, key) + counted + (if (yes) 1 else 0)
        if (now != Tank.count(context)) {
            Tank.setCount(context, now)
            // the other size, if it is on the home screen too, shows the same count
            (if (lay.sq) AquariumDef else AquariumSqDef).refresh(context)
        }
        if (Tank.haptics(context)) { if (yes) InkWidgets.buzz(context, listOf(Triple(0f, 14L, 200), Triple(0.12f, 10L, 110))) else InkWidgets.click(context, 120) }
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.SEC] = 9f * 3600f + 41f * 60f
            it[E.T] = 30f; it[E.FOODX] = 300f; it[E.FOODY] = 120f; it[E.EAT] = 100f; it[E.FED] = 3f; it[E.LVL] = 3f; it[E.ASKT] = 100f; it[E.OKT] = 100f
            for (i in 0 until DAILY) it[E.DAY + i] = 100f
            it[E.CHEST] = 100f; it[E.SNAIL] = 100f; it[E.PA] = 100f; it[E.PB] = 100f; it[E.LAMP] = 0f; it[E.ET] = 100f
            for (i in 0 until FISH) { it[E.FISH + i * 4] = homeX[i]; it[E.FISH + i * 4 + 1] = homeY[i]; it[E.FISH + i * 4 + 2] = if (i % 2 == 0) 1f else -1f; it[E.FISH + i * 4 + 3] = 100f }
            body(it)
        }
        fun glasses(n: Float): (FloatArray) -> Unit = { it[E.FED] = n; it[E.LVL] = n }
        val out = arrayListOf("3 стакана" to e(), "пусто" to e(glasses(0f)), "вопрос" to e { it[E.FED] = 1f; it[E.LVL] = 1f; it[E.ASK] = 1f; it[E.ASKT] = 0.8f }, "засчитан" to e { it[E.FED] = 2f; it[E.LVL] = 1.5f; it[E.OKT] = 0.2f; it[E.FON] = 1f },
            "6" to e(glasses(6f)), "норма" to e(glasses(8f)), "наклон" to e { it[E.TILT] = 0.7f }, "12" to e(glasses(12f)), "съели" to e { it[E.EAT] = 0.4f }, "сундук" to e { it[E.CHEST] = 0.8f },
            "улитка" to e { it[E.SNAIL] = 1f }, "рыбка" to e { it[E.FISH + 3] = 0.3f }, "куст" to e { it[E.PA] = 0.15f; it[E.PB] = 0.15f }, "ночь" to e { it[E.LAMP] = 1f })
        for (s in listOf(0.6f, 1.6f, 2.4f, 3.4f, 4.6f)) out += "яйцо $s" to e { it[E.ET] = s }
        return out
    }
}

object Tank {
    private fun prefs(context: Context) = context.getSharedPreferences("aquarium", Context.MODE_PRIVATE)
    /** Which look: an index into [AquariumDef.STYLES]. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, AquariumDef.STYLES.size - 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    /** The day the tank is at: 1 on the day it was first seen; or the one forced in the settings (for checking). */
    fun day(context: Context): Int {
        val p = prefs(context)
        val forced = p.getInt("day", 0)
        if (forced > 0) return forced
        val today = java.time.LocalDate.now().toEpochDay()
        if (!p.contains("born")) p.edit().putLong("born", today).apply()
        return (today - p.getLong("born", today)).toInt() + 1
    }
    fun forcedDay(context: Context) = if (n7.fidgetwidgets.engine.WidgetEngine.debug(context)) prefs(context).getInt("day", 0) else 0
    fun setDay(context: Context, value: Int) = prefs(context).edit().putInt("day", value).apply()
    /** How many of the day-by-day things are in the tank: the first comes on day 2. */
    /** The water leans and sloshes with the phone (the app then draws the tank itself, with its service running). */
    fun tilt(context: Context) = prefs(context).getBoolean("tilt", false)
    fun setTilt(context: Context, value: Boolean) = prefs(context).edit().putBoolean("tilt", value).apply()
    fun things(context: Context) = 0   // the day-by-day things are gone (the owner: no detail that changes every day)

    /** The day's goal, in glasses. */
    val GOALS = listOf(6, 8, 10, 12)
    fun goal(context: Context) = prefs(context).getInt("goal", 8).let { if (it in GOALS) it else 8 }
    fun setGoal(context: Context, value: Int) = prefs(context).edit().putInt("goal", value).apply()
    /** Glasses drunk today: a new day starts from none. */
    fun count(context: Context): Int {
        val p = prefs(context)
        val today = java.time.LocalDate.now().toEpochDay()
        if (p.getLong("glasses_day", -1L) != today) { p.edit().putLong("glasses_day", today).putInt("glasses", 0).apply(); return 0 }
        return p.getInt("glasses", 0)
    }
    fun setCount(context: Context, value: Int) = prefs(context).edit().putLong("glasses_day", java.time.LocalDate.now().toEpochDay()).putInt("glasses", value.coerceIn(0, 99)).apply()
    /** The count the document now on the home screen (of the size [key]) was made with. */
    fun base(context: Context, key: String) = prefs(context).getInt("base_$key", 0)
    fun setBase(context: Context, key: String, value: Int) = prefs(context).edit().putInt("base_$key", value).apply()
    fun clock(context: Context) = prefs(context).getBoolean("clock", true)
    fun setClock(context: Context, value: Boolean) = prefs(context).edit().putBoolean("clock", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** Pellets eaten before the document now on screen was made. */
    fun total(context: Context) = prefs(context).getFloat("total", 0f)
    fun seen(context: Context, count: Float) = prefs(context).edit().putFloat("live", count).apply()
    fun bank(context: Context) { val p = prefs(context); p.edit().putFloat("total", p.getFloat("total", 0f) + p.getFloat("live", 0f)).putFloat("live", 0f).apply() }
}
