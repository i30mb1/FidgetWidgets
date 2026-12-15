package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.EVTC
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * A jelly on a plate, 2×2: poke it and it sways and shivers, pull it down and it squashes and springs back; something is
 * stuck inside and sways a moment behind. The body is a ray-traced picture cut into slices, each leaned by a formula, so
 * it bends. Easter egg: ten quick pokes and it swells up, bursts into drops, and they gather into a jelly of another
 * colour with another thing inside.
 */
class JellyWidget : InkProvider(JellyDef)

object JellyDef : InkDef("jelly", 260f, 260f, JellyWidget::class.java, 1840, 4730) {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 3.6f
    private const val NEED = 10
    private const val GAP = 0.9f
    private const val POP = 0.95f        // when it bursts
    private const val GATHER = 1.75f     // when the drops are back together
    private const val N = 16             // slices (docs/mockups/new5/sprites.py)
    private val COLORS = listOf("violet", "pink", "lime", "orange")

    // ---- the springs: lean (1 = the top 46 units aside) and squash (1 = flat)
    private const val K1 = 235f
    private const val D1 = 2.5f
    private const val K2 = 420f
    private const val D2 = 5.2f
    private const val POKE = 5.6f

    // ---- the look
    private const val CX = 130f
    private const val FOOT = 203f        // where the body stands
    private const val BW = 196f          // the picture's width in units
    private const val BH = 157f          // ...and the body's height

    private object E { const val T = 0; const val LEAN = 1; const val SQ = 2; const val LAG = 3; const val COL = 4; const val ET = 5 }
    private val t = V(E.T)
    private val lean = V(E.LEAN)
    private val sq = V(E.SQ)
    private val lag = V(E.LAG)
    private val col = V(E.COL)
    private val et = V(E.ET)

    private const val POKED = FIRST      // 1 on the frame of a poke (not while the finger pulls)
    private const val PRESS = FIRST + 1  // 1 on the frame a finger comes down
    private const val HX = FIRST + 2     // where it came down
    private const val HY = FIRST + 3
    private const val LEAN = FIRST + 4
    private const val VL = FIRST + 5
    private const val SQ = FIRST + 6
    private const val VS = FIRST + 7
    private const val LAG = FIRST + 8
    private const val EAT = FIRST + 9
    private const val NEAR = FIRST + 10
    private const val CHAIN = FIRST + 11
    private const val EGG = FIRST + 12
    private const val ARM = FIRST + 13   // 1 until the egg's burst has changed the colour
    private const val COL = FIRST + 14
    private const val PX = FIRST + 15    // the finger a frame ago: a jump is another finger, not a pull
    private const val PY = FIRST + 16
    private const val SLOTS = 17

    private fun draw(context: Context): Ink = Ink().apply {
        fun a(n: String) = Shiny.of(context, "jelly/$n")
        box(0f, 0f, w, h, 0f, BG)
        val egg = window(et, 0f, EGG_LEN)
        val up = clamp01(et / POP) * egg * step(POP - et)
        val burst = window(et, POP, GATHER)
        // swelling: a quicker and quicker shiver, then the whole thing grows
        val size = up * up * 0.24f + 1f + sin(et * 46f) * up * 0.035f
        val which = floor(col + 0.5f) % COLORS.size.toFloat()
        // ---- the plate
        at(k(CX), k(FOOT + 10f), null, k(1f), k(0.27f)) {
            circle(0f, 12f, 112f, 0x70000000)
            circle(0f, 5f, 108f, 0xFF33333B.toInt()); circle(0f, 0f, 108f, 0xFFD9D9E3.toInt()); circle(0f, 1.5f, 103f, 0xFFB7B7C6.toInt()); circle(0f, 4f, 84f, 0xFF9A9AAD.toInt())
        }
        // the jelly's own light and shadow on the plate
        val tints = intArrayOf(0xFFA63DFF.toInt(), 0xFFFF3D88.toInt(), 0xFF6BD41E.toInt(), 0xFFFF8A1E.toInt())
        for (c in COLORS.indices) pick(which, c) {
            only(1f - burst) {
                at(lean * 8f + (CX + 6f), k(FOOT + 7f), null, sq * 0.35f + 1f, k(0.27f)) {
                    circle(0f, 0f, 92f, (tints[c] and 0xFFFFFF) or 0x40000000); circle(0f, 0f, 82f, (Ink.shade(tints[c], -0.55f) and 0xFFFFFF) or 0x80000000.toInt())
                }
            }
        }
        // ---- the body, slice by slice: the higher, the further it leans; the lagging lean bends the middle
        val tall = (1f - sq) * size
        val sliceH = BH / N
        val fat = sq * 0.62f + (size - 1f) + 1f
        val px = BW / 420f
        only(1f - burst) {
            // where each seam is, from the foot up: its shift aside
            // (a flat one cannot lean as far as a tall one)
            val bend = lag - lean
            val off = List(N + 1) { i ->
                val z = i / N.toFloat()
                lean * (46f * z.pow(1.45f)) + bend * (30f * sin(PI.toFloat() * z))
            }
            val scaleY = tall
            for (i in 0 until N) {
                val z = (i + 0.5f) / N
                // a squashed jelly bulges in the middle
                val wide = fat + sq * (0.16f * sin(PI.toFloat() * z) - 0.02f)
                at(off[i] * tall + CX, k(FOOT) - tall * (sliceH * i)) {
                    // leaned: a turn, a skew and the turn back make the skew aside the drawing does not have
                    at(0f, 0f, k(90f)) {
                        skew((off[i + 1] - off[i]) * (1f / sliceH))
                        at(k(0f), k(0f), k(-90f), wide, scaleY) {
                            for (c in COLORS.indices) pick(which, c) {
                                val p = a("${COLORS[c]}_$i")
                                // it laps a little over the next one
                                val hh = p.bmp.height * px
                                image(p.bmp, p.enc, -BW / 2f, -hh * (BH / (21 * N * px)), BW, hh * (BH / (21 * N * px)))
                            }
                        }
                    }
                }
            }
            // ---- the thing inside: behind the sway, in the middle of it
            at(lean * 17f + (lag - lean) * 52f + CX, k(FOOT) - tall * 62f, lag * 26f + sin(t * 0.9f) * 2f, fat * 0.5f + 0.5f, tall * 0.5f + 0.5f) {
                for (c in COLORS.indices) pick(which, c) { shiny(a("item_${COLORS[c]}"), 0f, 0f, 62f) }
            }
        }
        // ---- the egg: drops fly apart, slow down in the air, and come back as another colour
        only(burst) {
            val u = (et - POP) / (GATHER - POP)
            val away = easeOut(u * 1.9f) * (1f - smooth((u - 0.52f) / 0.48f))
            val rnd = kotlin.random.Random(11)
            for (i in 0 until 15) {
                val an = i * 2.39996f
                val d = 46f + 68f * (i % 5) / 4f + rnd.nextFloat() * 16f
                val r = 11f + rnd.nextFloat() * 17f
                at(away * (cos(an) * d) + CX, away * (sin(an) * d) + (FOOT - 72f) - away * 16f, null, sin(u * 11f + i * 1.7f) * 0.14f * away + (1.75f - away * 0.75f), sin(u * 11f + (i * 1.7f + 1.6f)) * 0.14f * away + (1.75f - away * 0.75f)) {
                    for (c in COLORS.indices) pick(which, c) { shiny(a("drop_${COLORS[c]}"), 0f, 0f, r * 2f) }
                }
            }
            for (c in COLORS.indices) pick(which, c) { at(k(CX), k(FOOT - 72f), null, away * -0.15f + 0.9f) { shiny(a("item_${COLORS[c]}"), 0f, 0f, 62f) } }
        }
        val ringU = clamp01((et - POP) / 0.4f)
        only(window(et, POP, POP + 0.4f)) { ring(k(CX), k(FOOT - 72f), ringU * 120f + 40f, 3f, 0x80FFFFFF.toInt()); ring(k(CX), k(FOOT - 72f), max(ringU * 150f, 0f) + 24f, 1.6f, 0x50FFFFFF) }
    }

    override val wrap: Int = n7.fidgetwidgets.R.layout.widget_gesture

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Jelly", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
            val dt = d(clamp(0f, 0.034f, clock - v(CLK)))
            val age = d(clock - v(EGG) + SHIFT)
            val over = d(step(age - EGG_LEN))
            val warm = d(step(v(WARM) - 6f))
            val mx = d(v(TAPX) - v(HX))
            val my = d(v(TAPY) - v(HY))
            val away = d(step(abs(mx) + abs(my) - 16f))
            val jump = d(step(abs(v(TAPX) - v(PX)) + abs(v(TAPY) - v(PY)) - 28f))
            set(PX, v(TAPX))
            set(PY, v(TAPY))
            set(PRESS, max(v(EVTC) * step(clock - v(EVT_AT) - 0.25f), jump) * warm)
            val press = d(v(PRESS))
            set(HX, v(HX) + press * mx)
            set(HY, v(HY) + press * my)
            set(POKED, v(T1) * (away * -1f + 1f) * over)
            // the finger pulls: the springs rest where it is; it is told only when it moves, so it counts as held a while longer
            val held = d(step(v(EVT_AT) + 0.45f - clock) * away * warm * over * (press * -1f + 1f))
            val goL = d(clamp(-1f, 1f, mx * 0.011f) * held)
            val goS = d(clamp(-0.28f, 0.46f, my * 0.0062f) * held)
            // the burst throws the new one down on the plate
            val born = d(step(age - GATHER) * step(age * -1f + (GATHER + 0.05f)))
            val side = d(step(v(TAPX) - 130f) * -2f + 1f)
            val vl = d(v(VL) + dt * ((goL - v(LEAN)) * K1 - v(VL) * D1) + v(POKED) * side * POKE)
            val vs = d((v(VS) + dt * ((goS - v(SQ)) * K2 - v(VS) * D2) + v(POKED) * 2.6f) * (born * -1f + 1f) + born * 9f)
            set(VL, vl)
            set(LEAN, clamp(-1.25f, 1.25f, v(LEAN) + dt * vl))
            set(VS, vs)
            set(SQ, clamp(-0.35f, 0.52f, v(SQ) + dt * vs))
            set(LAG, v(LAG) + (v(LEAN) - v(LAG)) * clamp(0f, 1f, dt * 13f))
            eggChain(POKED, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
            val turned = d(step(age - (POP + 0.35f)))
            set(ARM, turned * -1f + 1f)
            set(COL, (v(COL) + turned * v(ARM)) % 4f)
        },
        values = { arrayOf(clock, v(LEAN), v(SQ), v(LAG), v(COL), stored(clock - v(EGG) + SHIFT + back)) },
        fps = 45,
    )

    // ---- the app's copy: the springs are worked out here frame by frame for the picture on older phones
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var upTo = -1f
    private var sl = 0f
    private var svl = 0f
    private var ss = 0f
    private var svs = 0f
    private var slag = 0f
    private var color = 0
    private var changed = true

    override fun ink(context: Context) = draw(context)

    @Synchronized private fun run(t: Float) {
        if (upTo < 0f || t - upTo > 4f) { sl = 0f; svl = 0f; ss = 0f; svs = 0f; slag = 0f; upTo = t }
        while (upTo < t) {
            val dt = 0.012f
            svl += dt * (-sl * K1 - svl * D1); sl = (sl + dt * svl).coerceIn(-1.25f, 1.25f)
            svs += dt * (-ss * K2 - svs * D2); ss = (ss + dt * svs).coerceIn(-0.35f, 0.52f)
            slag += (sl - slag) * dt * 13f
            upTo += dt
            if (!changed && upTo - chain.eggAt > POP + 0.35f) { changed = true; color = (color + 1) % COLORS.size }
            if (chain.playing(upTo) && upTo - chain.eggAt in GATHER..(GATHER + dt)) svs = 9f
        }
    }

    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: in the middle of a sway
        if (still) return floatArrayOf(t, 0.30f, 0.04f, 0.14f, 0f, 100f)
        run(t)
        return floatArrayOf(t, sl, ss, slag, color.toFloat(), t - chain.eggAt)
    }
    override fun moving(t: Float) = chain.playing(t) || kotlin.math.abs(sl) + kotlin.math.abs(svl) * 0.1f + kotlin.math.abs(ss) > 0.02f

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        if (chain.playing(t)) return
        run(t)
        svl += (if (x > CX) -1f else 1f) * POKE; svs += 2.6f
        val egg = chain.hit(t)
        if (egg) changed = false
        if (!Toys.haptics(context, key)) return
        if (egg) InkWidgets.buzz(context, List(9) { Triple(it * 0.1f, 10L, 40 + it * 16) } + listOf(Triple(POP, 45L, 255), Triple(GATHER, 24L, 190), Triple(GATHER + 0.16f, 14L, 100), Triple(GATHER + 0.32f, 10L, 60)))
        // a soft wobble dying away with the sway
        else InkWidgets.buzz(context, List(6) { Triple(it * 0.205f, 12L, (150 * 0.66f.pow(it)).toInt()) })
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(lean: Float, sq: Float, lag: Float, c: Int = 0, et: Float = 100f) = floatArrayOf(3f, lean, sq, lag, c.toFloat(), et)
        val out = arrayListOf("покой" to e(0f, 0f, 0f), "толчок" to e(0.55f, 0.06f, 0.1f), "назад" to e(-0.5f, -0.05f, 0.15f, 1), "сплющен" to e(0f, 0.5f, 0f, 2), "вытянут" to e(0.1f, -0.22f, 0f, 3))
        for (x in listOf(0.5f, 0.9f, 1.05f, 1.3f, 1.6f)) out += "яйцо $x" to e(0f, 0f, 0f, if (x < 1.3f) 0 else 1, x)
        return out
    }
}
