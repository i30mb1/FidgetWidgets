package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Newton's cradle, 2×2: five chrome balls. Tap the first, the second or the middle one (from either side): that many fly
 * off; more taps swing it higher. The whole swing is one formula of the time since it began, so it costs the home screen
 * next to nothing. Easter egg: seven quick taps swing it to its limit, a thread snaps and the ball flies into the glass.
 */
class NewtonWidget : InkProvider(NewtonDef)

object NewtonDef : InkDef("newton", 260f, 260f, NewtonWidget::class.java, 1800, 4710), ToyHost {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 4.7f
    private const val NEED = 7
    private const val GAP = 1.1f

    // ---- the swing
    private const val PERIOD = 1.16f
    private const val OM = (2.0 * PI / PERIOD).toFloat()
    /** Degrees a tap adds, and the most it swings. */
    private const val ADD = 8f
    private const val MAX = 22f
    /** How fast the swing dies, 1/s. */
    private const val LOSS = 0.13f
    /** Below this many degrees it counts as standing: the next tap starts afresh. */
    private const val CALM = 1.3f

    // ---- the look
    private const val R = 16f
    private const val STEP = 32f
    private const val TOP = 42f
    private const val LEN = 116f
    private const val FLOOR = 204f

    private object E { const val T = 0; const val PT = 1; const val AMP = 2; const val N = 3; const val DIR = 4; const val ET = 5; const val GT = 6; const val GO = 7 }
    private val t = V(E.T)
    private val pt = V(E.PT)
    private val amp = V(E.AMP)
    private val n = V(E.N)
    private val dir = V(E.DIR)
    private val et = V(E.ET)
    private val gt = V(E.GT)
    private val go = V(E.GO)

    private const val HIT = FIRST
    private const val PH = FIRST + 1      // when the swing began (its phase is counted from here)
    private const val A1 = FIRST + 2      // the swing's size when the last tap came
    private const val AT = FIRST + 3      // when that was
    private const val AMP = FIRST + 4     // the swing's size now
    private const val N = FIRST + 5       // how many balls fly
    private const val NN = FIRST + 6      // ...and how many will, from the next click on
    private const val DIR = FIRST + 7     // +1: the left ones went first, -1: the right ones
    private const val PS = FIRST + 8      // the last frame's phase: its sign changes at every click
    private const val EAT = FIRST + 9
    private const val NEAR = FIRST + 10
    private const val CHAIN = FIRST + 11
    private const val EGG = FIRST + 12
    private const val BORN = FIRST + 13    // when Glitch came (ToyGuest)
    private const val EGGS = FIRST + 14  // 1 while the egg plays: told to the app with a tap
    private const val SLOTS = 15

    /** [guest]: Glitch, chrome, hangs on the last thread instead of its ball. */
    private fun draw(context: Context, guest: Boolean = ToyGuest.here(context, this)): Ink = Ink().apply {
        val ball = Shiny.of(context, "newton/ball")
        val big = Shiny.of(context, "newton/big")
        box(0f, 0f, w, h, 0f, BG)
        // a soft light on the wall behind
        shiny(Shiny.of(context, "newton/wall"), 130f, 120f, 250f, 230f)
        val egg = window(et, 0f, EGG_LEN)
        val s = sin(pt * OM) * dir
        val left = max(s, 0f) * amp
        val right = max(s * -1f, 0f) * amp
        val sway = s * amp * 0.03f
        // the egg: the last ball swings far out, its thread snaps, a new one comes down at the end
        val far = easeOut(et / 0.42f) * egg * step(0.46f - et) * -52f
        val gone = window(et, 0.46f, 3.25f)
        val newY = (1f - easeOut((et - 3.25f) / 0.5f)) * step(et - 3.25f) * egg * -190f + spring(et - 3.7f, 17f, 5f) * egg * 5f
        // ---- the clicks: one every half period; how long since the last, 0..1 of the way to the next
        val half = pt * (2f / PERIOD)
        val since = half - floor(half)
        // Glitch on his thread: let down when he comes, pulled up when he goes
        val hung = if (guest) (1f - easeOut(gt / 0.7f)) * -200f + spring(gt - 0.7f, 15f, 4f) * 6f - easeIn(go / 0.9f) * (1f - easeOut((go - ToyGuest.OUT) / 0.6f)) * 220f else k(0f)
        val left4 = if (guest) ToyGuest.gone(et, 0.5f, go) else k(0f)
        val blow = clamp01(1f - since * 3.2f) * clamp01((amp - 3f) / 12f) * step(pt - PERIOD * 0.4f)
        val braced = step(since - 0.7f) * step(amp - 4f)
        val angles = Array(5) { i ->
            val l = step(n - (i + 0.5f)) * left
            val r = step(n - (4 - i + 0.5f)) * right
            val a: X = l - r + sway
            if (i == 4) a + far else a
        }
        // ---- the frame, behind
        val frame = 0xFF2B2B32.toInt()
        box(22f, 36f, 216f, 7f, 3.5f, frame)
        box(22f, 36f, 7f, FLOOR - 34f, 3.5f, frame); box(231f, 36f, 7f, FLOOR - 34f, 3.5f, frame)
        box(26f, 37f, 208f, 1.6f, 0.8f, 0xFF7C7C8C.toInt())
        box(23.4f, 42f, 1.6f, FLOOR - 44f, 0.8f, 0xFF8E44E0.toInt()); box(235f, 42f, 1.6f, FLOOR - 44f, 0.8f, 0xFFC2508A.toInt())
        fun balls(mirror: Boolean) {
            for (i in 0 until 5) {
                val x = 130f + (i - 2) * STEP
                val y: X = if (i == 4) newY + hung + TOP else k(TOP)
                fun one() = at(k(x), y, angles[i]) {
                    if (!mirror) {
                        line(k(-0.6f), k(0f), k(0f), k(LEN - R), 0.9f, 0xFF8E8E9C.toInt())
                        line(k(0.5f), k(0f), k(0f), k(LEN - R), 0.5f, 0xB0F4F4F5.toInt())
                    }
                    // turned back: a mirror ball swings, the room in it stays upright
                    if (i == 4 && guest) only(1f - left4) { toyGhost(GhostArt.CHROME, k(0f), k(LEN - R - 1f), k(R / GhostArt.U), t, glitch = blow * 0.5f, gx = clamp(right * 0.12f, -1f, 1f) - clamp(left * 0.1f, 0f, 0.9f), gy = k(0f),
                        squeeze = braced, mouth = clamp01(right * 0.07f - 0.1f) * (1f - braced) + blow, alpha = if (mirror) k(0.34f) else null, face = !mirror) }
                    if (i == 4 && guest) only(left4) { shiny(ball, 0f, LEN, R * 2f, alpha = if (mirror) k(0.34f) else null) }
                    else at(k(0f), k(LEN), angles[i] * -1f) { shiny(ball, 0f, 0f, R * 2f, alpha = if (mirror) k(0.34f) else null) }
                }
                if (i == 4) only(1f - gone) { one() } else one()
            }
        }
        // ---- the base: polished, the balls show in it
        box(10f, FLOOR, 240f, 26f, 8f, 0xFF2C2C36.toInt())
        at(k(0f), k(FLOOR * 2f + 2f), null, k(1f), k(-1f)) { balls(true) }
        box(10f, FLOOR + 18f, 240f, 8f, 4f, 0xFF1C1C22.toInt()); box(0f, FLOOR + 25f, w, 60f, 0f, BG)
        box(16f, FLOOR + 0.8f, 228f, 1.5f, 0.7f, 0xFF8A8A9C.toInt())
        for (i in 0 until 5) at(k(130f + (i - 2) * STEP), k(FLOOR + 5f), null, k(1f), k(0.22f)) { circle(0f, 0f, 13f, 0x50000000) }
        balls(false)
        // ---- a glint where the balls meet, at every click
        val odd = floor(half) % 2f                             // 1: those that went first have just come back
        val back = (odd * 2f - 1f) * dir
        val flash = clamp01(1f - since * 5f) * clamp01((amp - 2f) / 10f) * step(pt - PERIOD * 0.4f) * (1f - egg)
        at(back * ((n - 2.5f) * STEP) + 130f, k(TOP + LEN), null, flash) {
            circle(0f, 0f, 7f, 0x40E6C8FF); circle(0f, 0f, 3.2f, 0xD0FFFFFF.toInt())
            line(k(0f), k(-13f), k(0f), k(13f), 0.9f, 0xC0F0DCFF.toInt()); line(k(-9f), k(0f), k(9f), k(0f), 0.9f, 0xC0F0DCFF.toInt())
        }
        // ---- the egg
        // the snapped thread curls up
        only(gone) {
            at(k(130f + 2 * STEP), k(TOP), sin(t * 7f) * 12f * clamp01(1f - (et - 0.46f) * 0.5f)) {
                line(k(0f), k(0f), k(1f), k(26f), 0.9f, 0xFF8E8E9C.toInt()); line(k(1f), k(26f), k(6f), k(33f), 0.9f, 0xFF8E8E9C.toInt())
            }
        }
        // the ball: at the viewer, against the glass, down it
        val u = clamp01((et - 0.46f) / 0.62f)
        val hit = et - 1.08f
        val slide = easeIn((et - 1.65f) / 1.2f) * 330f
        val bx = lerp(k(130f + 2 * STEP + 84f), k(134f), u) + spring(hit, 30f, 7f) * 4f
        val by = lerp(k(TOP + 68f), k(122f), u) - sin(u * PI.toFloat()) * 34f + slide
        val r = lerp(k(R), k(92f), u * u) + spring(hit, 34f, 9f) * -9f
        only(window(et, 0.46f, 3.1f)) {
            at(bx + r * 0.10f, by + r * 0.16f, null, r) { circle(0f, 0f, 1.04f, 0x66000000) }
            if (guest) {
                // Glitch against the glass: flat for a moment, his eyes screwed up, then he slides down it
                val flat = clamp01(1f - hit * 2.2f) * step(hit)
                at(bx, by, (1f - u) * 200f + spring(hit, 30f, 7f) * 4f, r * (flat * 0.16f + 1.1f) / GhostArt.U, r * (1.1f - flat * 0.2f) / GhostArt.U) {
                    toyGhost(GhostArt.CHROME, k(0f), k(-GhostArt.U * 1.1f), k(1f), t, glitch = flat * 0.5f + slide * 0.0012f, squeeze = step(hit + 0.2f) * step(0.75f - hit), mouth = k(1f))
                }
            } else at(bx, by, spring(hit, 30f, 7f) * 3f, r * 2f) { shiny(big, 0f, 0f, 1f) }
        }
        // the glass rings: two thin circles run out from the blow
        for (j in 0..1) {
            val q = clamp01((hit - j * 0.09f) / 0.55f)
            only(window(hit, j * 0.09f, 0.55f + j * 0.09f)) { ring(k(134f), k(122f), q * 70f + 88f, 2.4f, if (j == 0) 0xA0F0DCFF.toInt() else 0x60B03DFF) }
        }
    }

    /** The document that sleeps counts its time from when it was opened: a fresh one every night keeps that small ([InkDoc.build]). */
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Newton", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            // a formula kept beside the memory: those in it hold 32 items at most
            fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
            val over = d(step(clock - v(EGG) + (SHIFT - EGG_LEN)))
            val calm = d(step(v(AMP) * -1f + CALM))
            val since = d(clock - v(AT) + SHIFT)
            val phase = d(sin((clock - v(PH)) * OM))
            set(HIT, v(T1) * over)
            set(PH, v(PH) + v(HIT) * calm * (clock - v(PH)) - v(BACK))
            set(A1, (v(A1) + v(HIT) * (min(v(AMP), MAX - ADD) - v(A1))) * over)
            set(AT, (v(AT) + v(HIT) * (clock + SHIFT - v(AT)) - v(BACK)) * over)
            set(AMP, (v(A1) + clamp(0f, 1f, since * 3.6f) * ADD) * pow(c.rf(2.7182817f), max(since, 0f) * -LOSS) * over)
            set(NN, v(NN) + v(HIT) * (abs(clamp(0f, 4f, floor((v(TAPX) - 130f) / STEP + 2.5f)) - 2f) * -1f + 3f - v(NN)))
            set(N, v(N) + max(calm, step(phase * v(PS) * -1f)) * (v(NN) - v(N)))
            set(DIR, v(DIR) + v(HIT) * calm * (step(v(TAPX) - 130f) * -2f + 1f - v(DIR)))
            set(PS, phase)
            with(ToyGuest) { arrival(BORN) }
            set(EGGS, over * -1f + 1f)
            eggChain(HIT, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
        },
        values = { arrayOf(clock, stored(clock - v(PH) + back), v(AMP), v(N), v(DIR), stored(clock - v(EGG) + SHIFT + back)) + with(ToyGuest) { times(BORN) } },
        extra = intArrayOf(EGGS), fps = 45,
        busy = if (ToyGuest.here(context, this)) null else { { max(step(v(AMP) - 0.12f), v(EGGS)) } },
    )

    // ---- the app's copy: the clicks on the home screen, and the picture on older phones
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var ph = -100f
    private var a1 = 0f
    private var at = -100f
    private var count = 1
    private var pending = 1
    private var pendingAt = -100f
    private var side = 1f

    private fun ampAt(t: Float) = if (chain.playing(t)) 0f else (a1 + min((t - at) * 3.6f, 1f) * ADD) * exp(-LOSS * max(t - at, 0f))
    private fun countAt(t: Float) = if (t >= pendingAt) pending else count

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float) =
        // the gallery's picture: caught in mid-swing
        if (still) floatArrayOf(t, PERIOD * 0.25f, 23f, 1f, 1f, 100f).guest()
        else floatArrayOf(t, t - ph, ampAt(t), countAt(t).toFloat(), side, t - chain.eggAt) + ToyGuest.env(this, t)
    /** One zone to a ball, the outer ones out to the edge. */
    override fun tapZones(context: Context) = List(5) { i ->
        val x = 130f + (i - 2) * STEP
        val from = if (i == 0) 0f else x - STEP / 2f
        n7.fidgetwidgets.ink.TapZone(from, 0f, (if (i == 4) w else x + STEP / 2f) - from, h, tx = x)
    }
    override fun moving(t: Float) = chain.playing(t) || ampAt(t) > 1f

    private var eggTold = false
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        eggTold = extra.isNotEmpty() && extra[0] > 0.5f
        try { tap(context, x, y) } finally { eggTold = false }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        ToyGuest.touch(context, this)
        val t = now()
        if (chain.playing(t)) return
        val before = ampAt(t)
        count = countAt(t)
        val idx = floor((x - 130f) / STEP + 2.5f).coerceIn(0f, 4f)
        pending = (3f - abs(idx - 2f)).toInt()
        if (before < CALM) { ph = t; side = if (x > 130f) -1f else 1f; pendingAt = t }
        else pendingAt = ph + (floor((t - ph) / (PERIOD / 2f)) + 1f) * PERIOD / 2f
        a1 = min(before, MAX - ADD); at = t
        val egg = chain.hit(t) || (eggTold && chain.told(t))
        if (egg) { a1 = 0f; at = -100f; ToyGuest.farewell(context, this, EGG_LEN + 0.1f) }
        if (!Toys.haptics(context, key)) return
        if (egg) return InkWidgets.buzz(context, listOf(Triple(0f, 12L, 150), Triple(0.46f, 14L, 220), Triple(1.08f, 60L, 255), Triple(1.2f, 20L, 120), Triple(3.7f, 12L, 160)))
        // the clicks to come, each as strong as the swing then
        val hits = ArrayList<Triple<Float, Long, Int>>()
        hits += Triple(0f, 8L, 110)
        var i = floor((t - ph) / (PERIOD / 2f)) + 1f
        while (hits.size < 16) {
            val click = ph + i * PERIOD / 2f
            val a = ampAt(click)
            if (a < 3f) break
            hits += Triple(click - t, 10L, (60 + 195 * a / MAX).toInt().coerceIn(60, 255))
            i += 1f
        }
        InkWidgets.buzz(context, hits)
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> {
        fun e(t: Float, pt: Float = 10f, amp: Float = 0f, n: Float = 1f, dir: Float = -1f, et: Float = 100f, gt: Float = 100f, go: Float = -1f) = floatArrayOf(t, pt, amp, n, dir, et).guest(gt, go)
        return listOf("спускается" to e(3f, gt = 0.25f), "висит" to e(4f), "летит" to e(5f, 0.29f, 25f), "перед ударом" to e(5.2f, 0.5f, 25f), "удар" to e(5.3f, 0.6f, 25f), "слева" to e(5.5f, 0.87f, 24f), "двое" to e(6f, 0.29f, 18f, 2f),
            "летит в стекло" to e(7f, et = 0.8f), "об стекло" to e(7.2f, et = 1.12f), "приплюснут" to e(7.4f, et = 1.5f), "сползает" to e(8.2f, et = 2.4f), "уходит" to e(9f, go = 0.6f))
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(pt: Float, amp: Float, n: Float, dir: Float = 1f, et: Float = 100f) = floatArrayOf(10f, pt, amp, n, dir, et)
        val out = arrayListOf("покой" to e(10f, 0f, 1f), "один влево" to e(0.29f, 25f, 1f), "удар" to e(0.6f, 25f, 1f), "справа" to e(0.87f, 24f, 1f), "двое" to e(0.29f, 18f, 2f))
        for (x in listOf(0.3f, 0.75f, 1.12f, 1.9f, 3.45f)) out += "яйцо $x" to e(10f, 0f, 1f, 1f, x)
        return out
    }
}
