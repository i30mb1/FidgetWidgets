package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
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
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.window
import kotlin.math.hypot

/**
 * Magnetic liquid, 2×2: a pool of black oil that breathes. Shiny spikes rise under the finger and follow it; every tap
 * sends a ring of spikes out over the pool. Easter egg: eight taps one after another and the oil gathers into a perfect
 * ball, rises, bristles like a sea urchin, and falls back with the biggest ring of all.
 */
class FerroWidget : InkProvider(FerroDef)

object FerroDef : InkDef("ferro", 260f, 260f, FerroWidget::class.java, 1860, 4740) {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 4.8f
    private const val NEED = 8
    private const val GAP = 1.0f
    private const val FALL = 3.15f       // when the ball is back in the pool

    // ---- the look
    private const val CX = 130f
    private const val CY = 154f
    private const val RX = 108f          // the pool
    private const val FLAT = 0.56f       // seen from above at a slant
    private const val SPAN = 27f         // between spikes

    private object E { const val T = 0; const val Q = 1; const val FX = 2; const val FY = 3; const val SINCE = 4; const val ET = 5 }
    private val t = V(E.T)
    private val q = V(E.Q)
    private val fx = V(E.FX)
    private val fy = V(E.FY)
    private val since = V(E.SINCE)
    private val et = V(E.ET)

    private const val Q = FIRST          // how much the oil gives in to the finger
    private const val FX = FIRST + 1     // the finger, a little behind
    private const val FY = FIRST + 2
    private const val HIT = FIRST + 3
    private const val AT = FIRST + 4     // the last tap: its ring
    private const val EAT = FIRST + 5
    private const val NEAR = FIRST + 6
    private const val CHAIN = FIRST + 7
    private const val EGG = FIRST + 8
    private const val SLOTS = 9

    /** Where the spikes stand: a honeycomb inside the pool, the far ones first. */
    private val SPOTS: List<Pair<Float, Float>> = buildList {
        for (row in -4..4) for (n in -5..5) {
            val x = (n + if (row and 1 == 0) 0f else 0.5f) * SPAN
            val y = row * SPAN * 0.866f
            if (hypot(x, y) < RX - 15f) add(x to y)
        }
    }

    private fun draw(context: Context): Ink = Ink().apply {
        fun a(n: String) = Shiny.of(context, "ferro/$n")
        box(0f, 0f, w, h, 0f, BG)
        val egg = window(et, 0f, EGG_LEN)
        val up = smooth((et - 0.45f) / 0.75f) * egg * (1f - easeIn((et - 2.7f) / (FALL - 2.7f)))       // the ball's way up and down, 0..1
        val out = window(et, 0.45f, FALL)                                                               // the ball is out of the pool
        val splash = et - FALL
        // ---- the dish
        at(k(CX), k(CY + 7f), null, k(1f), k(FLAT + 0.03f)) {
            circle(0f, 14f, 124f, 0x70000000)
            circle(0f, 6f, 121f, 0xFF1B1B20.toInt()); circle(0f, 0f, 121f, 0xFF4A4A56.toInt()); circle(0f, 1.6f, 118.5f, 0xFF232329.toInt()); circle(0f, 5f, 114f, 0xFF19191D.toInt())
        }
        // ---- the oil: it shrinks while the ball is out, and rocks after the splash
        val less = up * -0.16f + 1f
        at(k(CX), k(CY), null, less + spring(splash, 19f, 5f) * 0.05f * egg, less + spring(splash, 19f, 5f) * -0.05f * egg) { shiny(a("pool"), 0f, 0f, RX * 2f + 4f, (RX * 2f + 4f) * FLAT) }
        // ---- the spikes
        val calm = 1f - smooth(et / 0.4f) * step(FALL - et) * egg                                       // they sink while the egg plays
        val ringAt = lerp(since, splash, step(splash) * egg)                                            // the splash's ring comes after the tap's
        val ringR = ringAt * 165f
        val ringH = clamp01(1f - ringAt * 0.85f) * step(ringAt) * (step(splash) * egg * 0.55f + 0.62f)
        val midX = lerp(fx, k(CX), step(splash) * egg) - CX
        val midY = (lerp(fy, k(CY), step(splash) * egg) - CY) * (1f / FLAT)
        val breath = sin(t * 1.25f) * 0.03f + 0.15f
        val p = a("spike")
        for ((i, s) in SPOTS.withIndex()) {
            val (x, y) = s
            val rim = 1f - (hypot(x, y) / RX).let { it * it * it }
            val dx = midX - x
            val dy = midY - y
            val d2 = dx * dx + dy * dy
            val d: X = pow(d2 + 1f, k(0.5f))
            // under the finger: a hill of spikes, the highest right there
            val near = clamp01(1f - d2 * (1f / (66f * 66f)))
            val wave = clamp01(1f - n7.fidgetwidgets.ink.abs(d - ringR) * (1f / 24f))
            val rest = breath * (0.5f + rim * 0.9f) + sin(t * 1.9f + (x * 0.045f + y * 0.03f)) * (0.05f * rim)
            val tall = (rest + near * near * q * (0.55f + rim * 0.4f) + wave * wave * ringH * (0.45f + rim * 0.5f)) * calm
            // taller ones are a little thinner; those further out lean out, as the field does
            at(k(CX + x), k(CY + y * FLAT + 5f), k(x * 0.17f), k(1f) - tall * 0.14f, tall) { image(p.bmp, p.enc, -22f, -110f, 44f, 112f) }
        }
        // ---- the egg: a ball of oil
        only(out) {
            val by = lerp(k(CY - 6f), k(96f), up)
            val r = smooth((et - 0.45f) / 0.5f) * 30f + 6f
            // its shadow on the pool, and the thread of oil it pulls up
            at(k(CX), k(CY), null, k(1f), k(FLAT)) { circle(k(0f), k(0f), r * 0.9f, 0x90000000.toInt()) }
            val thread = clamp01(1f - (et - 0.75f) * 2.6f)
            at(k(CX), k(CY - 2f), null, thread * 1.2f, (k(CY) - by) * (1f / 94f)) { image(p.bmp, p.enc, -19f, -94f, 38f, 96f) }
            // the spikes all round it, in and out twice
            val bristle = bump(et, 1.35f, 1.6f, 1.95f, 2.1f) + bump(et, 2.1f, 2.28f, 2.5f, 2.7f) * 0.75f
            at(k(CX), by, et * 55f) {
                for (j in 0 until 14) at(0f, 0f, k(j * 360f / 14f)) { at(k(0f), r * -0.80f, null, k(0.62f), bristle * (if (j % 2 == 0) 0.62f else 0.46f)) { image(p.bmp, p.enc, -19f, -94f, 38f, 96f) } }
            }
            at(k(CX), by, null, r * (sin(et * 9f) * 0.02f + 2f), r * (sin(et * 9f) * -0.02f + 2f)) { shiny(a("ball"), 0f, 0f, 1f) }
        }
        // drops thrown up by the splash
        only(window(splash, 0f, 0.75f)) {
            for (j in 0 until 9) {
                val an = (j - 4) * 0.21f
                val u = splash
                at(u * (kotlin.math.sin(an) * 190f) + CX, u * (kotlin.math.cos(an) * -270f - (j % 3) * 30f) + u * u * 520f + (CY - 8f), null, easeOut(u * 8f) * (if (j % 2 == 0) 1f else 0.65f)) { shiny(a("ball"), 0f, 0f, 22f) }
            }
        }
    }

    override val wrap: Int = n7.fidgetwidgets.R.layout.widget_gesture

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Ferro", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            // a formula kept beside the memory: those in it hold 32 items at most
            fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
            val dt = d(clamp(0f, 0.05f, clock - v(CLK)))
            val over = d(step(clock - v(EGG) + (SHIFT - EGG_LEN)))
            val warm = d(step(v(WARM) - 6f))
            // the finger is told only when it moves: the spikes stay up a while after
            val play = d(step(v(EVT_AT) + 0.9f - clock) * warm)
            set(Q, v(Q) + (play * over - v(Q)) * clamp(0f, 1f, dt * (play * 8f + 3f)))
            val pull = d(clamp(0f, 1f, dt * 14f + step(v(Q) * -1f + 0.06f)) * play)
            set(FX, v(FX) + (v(TAPX) - v(FX)) * pull)
            set(FY, v(FY) + (v(TAPY) - v(FY)) * pull)
            set(HIT, v(T1) * over * step(clock - v(AT) + (SHIFT - 0.3f)))
            set(AT, v(AT) + v(HIT) * (clock + SHIFT - v(AT)) - v(BACK))
            eggChain(HIT, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
        },
        values = { arrayOf(clock, v(Q), v(FX), v(FY), stored(clock - v(AT) + SHIFT + back), stored(clock - v(EGG) + SHIFT + back)) },
        fps = 30,
    )

    // ---- the app's copy
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var lastTap = -100f
    private var x0 = CX
    private var y0 = CY

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: the spikes up
        if (still) return floatArrayOf(1f, 0.95f, 122f, 168f, 100f, 100f)
        val age = t - lastTap
        val pull = if (chain.playing(t)) 0f else (age / 0.18f).coerceIn(0f, 1f) * (1f - ((age - 0.9f) / 0.6f).coerceIn(0f, 1f))
        return floatArrayOf(t, pull, x0, y0, age, t - chain.eggAt)
    }
    override fun moving(t: Float) = t - lastTap < 2f || chain.playing(t)

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        if (chain.playing(t) || t - lastTap < 0.25f) return
        x0 = x; y0 = y; lastTap = t
        val egg = chain.hit(t)
        if (!Toys.haptics(context, key)) return
        if (egg) InkWidgets.buzz(context, listOf(Triple(0f, 20L, 160), Triple(0.5f, 30L, 70), Triple(0.65f, 30L, 90), Triple(0.8f, 30L, 110), Triple(1.5f, 12L, 230), Triple(2.2f, 12L, 200), Triple(FALL, 50L, 255), Triple(FALL + 0.15f, 20L, 130), Triple(FALL + 0.3f, 14L, 80)))
        // the ring running out: a purr that fades
        else InkWidgets.buzz(context, listOf(Triple(0f, 14L, 190)) + List(8) { Triple(0.06f + it * 0.045f, 8L, 110 - it * 11) })
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(q: Float = 0f, x: Float = 130f, y: Float = 165f, since: Float = 100f, et: Float = 100f) = floatArrayOf(2f, q, x, y, since, et)
        val out = arrayListOf("покой" to e(), "палец" to e(1f), "палец слева" to e(1f, 70f, 150f), "кольцо" to e(0.2f, since = 0.3f), "кольцо" to e(0f, since = 0.5f))
        for (x in listOf(0.7f, 1.2f, 1.8f, 3.3f, 3.6f)) out += "яйцо $x" to e(et = x)
        return out
    }
}
