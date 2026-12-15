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
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.clamp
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
class FerroWidget : InkProvider(FerroDef) {
    override fun onUpdate(context: Context, manager: android.appwidget.AppWidgetManager, ids: IntArray) { super.onUpdate(context, manager, ids); if (Tilt.on(context, FerroDef.key)) n7.fidgetwidgets.liquid.LiquidService.wake(context) }
    override fun onDisabled(context: Context) { super.onDisabled(context); n7.fidgetwidgets.liquid.LiquidService.rest(context) }
}

object FerroDef : InkDef("ferro", 260f, 260f, FerroWidget::class.java, 1860, 4740), Tilting, ToyHost {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 4.8f
    private const val NEED = 8
    /** So long after a tap the oil breathes, and so long it takes to come to rest. */
    private const val LIVES = 8f
    private const val FADES = 2.5f
    private const val GAP = 1.0f
    private const val FALL = 3.15f       // when the ball is back in the pool

    // ---- the look
    private const val CX = 130f
    private const val CY = 154f
    private const val RX = 108f          // the pool
    private const val FLAT = 0.56f       // seen from above at a slant
    private const val SPAN = 27f         // between spikes

    private object E { const val T = 0; const val Q = 1; const val FX = 2; const val FY = 3; const val SINCE = 4; const val ET = 5; const val GT = 6; const val GO = 7; const val LX = 8; const val LY = 9 }
    private val t = V(E.T)
    private val q = V(E.Q)
    private val fx = V(E.FX)
    private val fy = V(E.FY)
    private val since = V(E.SINCE)
    private val et = V(E.ET)
    private val gt = V(E.GT)
    private val go = V(E.GO)

    private const val Q = FIRST          // how much the oil gives in to the finger
    private const val FX = FIRST + 1     // the finger, a little behind
    private const val FY = FIRST + 2
    private const val HIT = FIRST + 3
    private const val AT = FIRST + 4     // the last tap: its ring
    private const val EAT = FIRST + 5
    private const val NEAR = FIRST + 6
    private const val CHAIN = FIRST + 7
    private const val EGG = FIRST + 8
    private const val BORN = FIRST + 9   // when Glitch came (ToyGuest)
    private const val EGGS = FIRST + 10  // 1 while the egg plays: told to the app with a tap
    private const val SLOTS = 11

    /** Where the spikes stand: a honeycomb inside the pool, the far ones first. */
    private val SPOTS: List<Pair<Float, Float>> = buildList {
        for (row in -4..4) for (n in -5..5) {
            val x = (n + if (row and 1 == 0) 0f else 0.5f) * SPAN
            val y = row * SPAN * 0.866f
            if (hypot(x, y) < RX - 15f) add(x to y)
        }
    }

    /** [guest]: Glitch bathes in the oil. [tilts]: the oil runs to the phone's lower side (only the pictures of the service, [sensed]). */
    private fun draw(context: Context, guest: Boolean = ToyGuest.here(context, this), tilts: Boolean = false): Ink = Ink().apply {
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
        at(if (tilts) V(E.LX) * 7f + CX else k(CX), if (tilts) V(E.LY) * 4f + CY else k(CY), null, less + spring(splash, 19f, 5f) * 0.05f * egg, less + spring(splash, 19f, 5f) * -0.05f * egg) { shiny(a("pool"), 0f, 0f, RX * 2f + 4f, (RX * 2f + 4f) * FLAT) }
        // ---- the spikes
        val calm = 1f - smooth(et / 0.4f) * step(FALL - et) * egg                                       // they sink while the egg plays
        val ringAt = lerp(since, splash, step(splash) * egg)                                            // the splash's ring comes after the tap's
        val ringR = ringAt * 165f
        val ringH = clamp01(1f - ringAt * 0.85f) * step(ringAt) * (step(splash) * egg * 0.55f + 0.62f)
        val midX = lerp(fx, k(CX), step(splash) * egg) - CX
        val midY = (lerp(fy, k(CY), step(splash) * egg) - CY) * (1f / FLAT)
        // it breathes for a while after a touch, then comes to rest (and the document sleeps)
        val alive = if (guest) k(1f) else n7.fidgetwidgets.ink.max(clamp01((LIVES + FADES - since) * (1f / FADES)), clamp01(q * 4f))
        val breath = sin(t * 1.25f) * 0.03f * alive + 0.15f
        val p = a("spike")
        for ((i, s) in SPOTS.withIndex()) {
            val (x, y) = s
            // he stands in the middle: the far spikes behind him, the near ones before
            if (guest && i > 0 && y > 0f && SPOTS[i - 1].second <= 0f) bather(ringR, splash)
            val rim = 1f - (hypot(x, y) / RX).let { it * it * it }
            val dx = midX - x
            val dy = midY - y
            val d2 = dx * dx + dy * dy
            val d: X = pow(d2 + 1f, k(0.5f))
            // under the finger: a hill of spikes, the highest right there
            val near = clamp01(1f - d2 * (1f / (66f * 66f)))
            val wave = clamp01(1f - n7.fidgetwidgets.ink.abs(d - ringR) * (1f / 24f))
            val rest = breath * (0.5f + rim * 0.9f) + sin(t * 1.9f + (x * 0.045f + y * 0.03f)) * (0.05f * rim) * alive
            val tall = (rest + near * near * q * (0.55f + rim * 0.4f) + wave * wave * ringH * (0.45f + rim * 0.5f)) * calm
            // taller ones are a little thinner; those further out lean out, as the field does
            // (the phone tilted: the whole field leans and runs to the lower side)
            at(if (tilts) V(E.LX) * (6f * rim) + (CX + x) else k(CX + x), if (tilts) V(E.LY) * (4f * rim) + (CY + y * FLAT + 5f) else k(CY + y * FLAT + 5f), if (tilts) V(E.LX) * 26f + x * 0.17f else k(x * 0.17f), k(1f) - tall * 0.14f, tall) { image(p.bmp, p.enc, -22f, -110f, 44f, 112f) }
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
            // the ball is him: his face on it, screwed up while it bristles
            if (guest) at(k(CX), by, sin(et * 5f) * 7f, r * (1f / 46f)) { at(0f, -GhostArt.U * 1.12f) { toyFace(GhostArt.OIL, t, gy = k(-0.3f), squeeze = step(bristle - 0.45f), mouth = bristle) } }
        }
        if (guest) {
            // out of the splash, up and away
            val f = splash - 0.05f
            only(window(f, 0f, 1.1f)) {
                at(sin(f * 5f) * 16f + CX, easeOut(f / 0.4f) * -70f + (CY - 20f) - easeIn((f - 0.45f) / 0.6f) * 240f, easeOut(f / 0.6f) * 360f) {
                    toyGhost(GhostArt.OIL, k(0f), k(-40f), easeOut(f / 0.3f) * 0.3f + 0.4f, t, glitch = clamp01(1f - f * 2f) * 0.5f, mouth = k(1f), gy = k(-0.5f))
                }
            }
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

    /**
     * Glitch rises out of the pool, black as the oil, its bottom edge running into it; his eyes follow the finger; the ring of a
     * tap tosses him up as it passes; then the oil takes him for the egg's ball.
     */
    private fun Ink.bather(ringR: X, splash: X) {
        val up = easeOut(gt / 0.8f) * (1f - smooth(go / 0.8f)) * (1f - smooth(et / 0.35f) * window(et, -1f, 90f))
        val dx = fx - CX
        val dy = (fy - (CY + 4f)) * (1f / FLAT)
        // the ring has come to him this long ago: thrown up and back
        val u = (ringR - pow(dx * dx + dy * dy + 1f, k(0.5f))) * (1f / 165f) * (1f / 0.6f)
        val air = clamp01(u * (1f - u) * 4f) * step(2f - since)
        val dip = spring((u - 1f) * 0.6f, 16f, 5f) * step(2f - since)
        val y = k(CY + 4f) - air * 52f
        val hx = sin(t * 0.8f) * 3f + CX + air * clamp(dx * -0.35f, -22f, 22f)
        only(step(up - 0.01f)) {
            // the oil drawn up round his foot
            at(hx, k(CY + 5f), null, up * (1f - air * 0.45f), k(FLAT)) { circle(0f, 0f, 35f, 0xFF17151C.toInt()); circle(0f, 1.5f, 31f, 0xFF0B0A0E.toInt()); ring(k(0f), k(0f), sin(t * 1.6f) * 1.5f + 39f, 1.1f, 0x50B79CE8) }
            val s = 0.5f
            val tall = up * s * (sin(t * 1.6f) * 0.03f + 1f - dip * 0.28f)
            at(hx, y, air * clamp(dx * -0.3f, -18f, 18f)) {
                toyGhost(GhostArt.OIL, k(0f), tall * -(GhostArt.HB * GhostArt.U), k(s) + dip * 0.12f, t, sy = tall, glitch = air * 0.25f + clamp01(go * 2f) * 0.2f, gx = clamp(dx * 0.02f, -1f, 1f) * q, gy = clamp(dy * 0.014f, -1f, 1f) * q,
                    squeeze = step(dip - 0.3f), mouth = air, tail = clamp01(air * 2.2f))
            }
        }
    }

    override val wrap: Int = n7.fidgetwidgets.R.layout.widget_gesture

    /** The document that sleeps counts its time from when it was opened: a fresh one every night keeps that small ([InkDoc.build]). */
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Ferro", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            // a formula kept beside the memory: those in it hold 32 items at most
            fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
            val dt = d(clamp(0f, 0.05f, clock - v(CLK)))
            val over = d(step(clock - v(EGG) + (SHIFT - EGG_LEN)))
            val warm = d(step(v(WARM) - 6f))
            with(ToyGuest) { arrival(BORN) }
            set(EGGS, over * -1f + 1f)
            // the finger is told only when it moves: the spikes stay up a while after
            val play = d(step(v(EVT_AT) + 0.9f - clock) * warm)
            set(Q, v(Q) + (play * over - v(Q)) * clamp(0f, 1f, dt * (play * 8f + 3f)))
            val pull = d(clamp(0f, 1f, dt * 14f + step(v(Q) * -1f + 0.06f)) * play)
            set(FX, v(FX) + (v(TAPX) - v(FX)) * pull)
            set(FY, v(FY) + (v(TAPY) - v(FY)) * pull)
            // a little sooner than the app (0.25 s): were it later, the app would count eight quick taps, and send Glitch home, before the egg came
            set(HIT, v(T1) * over * step(clock - v(AT) + (SHIFT - 0.2f)))
            set(AT, v(AT) + v(HIT) * (clock + SHIFT - v(AT)) - v(BACK))
            eggChain(HIT, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
        },
        values = { arrayOf(clock, v(Q), v(FX), v(FY), stored(clock - v(AT) + SHIFT + back), stored(clock - v(EGG) + SHIFT + back)) + with(ToyGuest) { times(BORN) } },
        extra = intArrayOf(EGGS), fps = 30,
        busy = if (ToyGuest.here(context, this)) null else { { androidx.compose.remote.creation.max(androidx.compose.remote.creation.max(step(v(Q) - 0.003f), step(v(AT) - (SHIFT - LIVES - FADES) - clock)), v(EGGS)) } },
    )

    // ---- the app's copy
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var lastTap = -100f
    private var x0 = CX
    private var y0 = CY

    // ---- with the phone (the service draws): a magnet runs to the lower side, quick at first, and the oil after it
    private var lx = 0f
    private var ly = 0f
    private var vx = 0f
    private var vy = 0f
    /** Where the phone usually is: what counts is how it is turned from there, so the oil comes to rest however it is held. */
    private var midX = 0f
    private var midY = 7f
    private var pull = 0f
    private var time = 0f
    private var rested = false
    private var live = false

    override fun playsItself(context: Context) = !Tilt.on(context, key)

    override fun level() { lx = 0f; ly = 0f; vx = 0f; vy = 0f; pull = 0f; live = false }

    override fun sensed(context: Context, ax: Float, ay: Float, dt: Float): Boolean {
        val t = now()
        if (!live) { live = true; midX = ax; midY = ay; time = t }
        val slow = (dt * 0.12f).coerceAtMost(1f)
        midX += (ax - midX) * slow; midY += (ay - midY) * slow
        // left edge down: to the left; the top lifted: down to the viewer
        val toX = ((ax - midX) / -4.5f).coerceIn(-1.2f, 1.2f)
        val toY = ((ay - midY) / 4.5f).coerceIn(-1.2f, 1.2f)
        vx += ((toX - lx) * 70f - vx * 8f) * dt; vy += ((toY - ly) * 70f - vy * 8f) * dt
        lx = (lx + vx * dt).coerceIn(-1.4f, 1.4f); ly = (ly + vy * dt).coerceIn(-1.4f, 1.4f)
        val want = ((hypot(lx, ly) - 0.10f) * 2.2f).coerceIn(0f, 1f)
        pull += (want - pull) * (dt * 7f).coerceAtMost(1f)
        // a jerk: a ring from the middle
        if (hypot(vx, vy) > 6.5f && t - lastTap > 0.8f && !chain.playing(t)) { lastTap = t; x0 = CX; y0 = CY; shaken = t }
        val guest = ToyGuest.here(context, this)
        val busy = guest || moving(t) || pull > 0.02f || kotlin.math.abs(vx) + kotlin.math.abs(vy) > 0.05f
        // at rest the oil stops breathing too, and nothing is sent
        if (busy) time += dt
        if (busy || !rested) pushFrame(context, 1.8f)
        rested = !busy
        return busy
    }
    private var shaken = -100f

    private var liveInk: Pair<Boolean, Ink>? = null
    /** With the phone's tilt it is asked for 25 times a second: made again only when Glitch comes or goes. */
    override fun ink(context: Context): Ink {
        if (!live) return draw(context)
        val guest = ToyGuest.here(context, this)
        return (liveInk?.takeIf { it.first == guest } ?: (guest to draw(context, guest, tilts = true)).also { liveInk = it }).second
    }
    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: the spikes up
        if (still) return floatArrayOf(1f, 0.95f, 122f, 168f, 100f, 100f).guest() + floatArrayOf(0f, 0f)
        val age = t - lastTap
        val press = if (chain.playing(t)) 0f else (age / 0.18f).coerceIn(0f, 1f) * (1f - ((age - 0.9f) / 0.6f).coerceIn(0f, 1f))
        val guest = ToyGuest.env(this, t, live)
        if (!live) return floatArrayOf(t, press, x0, y0, age, t - chain.eggAt) + guest + floatArrayOf(0f, 0f)
        // the finger's hill while it is there, else the one that runs with the phone
        val own = if (chain.playing(t) || t - shaken < 1.5f) 0f else press
        val run = if (chain.playing(t)) 0f else pull
        val q = maxOf(own, run)
        val k = if (q <= 0f) 0f else own / (own + run).coerceAtLeast(0.001f)
        val px = CX + (lx * 78f).coerceIn(-84f, 84f)
        val py = CY + (ly * 44f).coerceIn(-46f, 46f)
        return floatArrayOf(time, q, x0 * k + px * (1 - k), y0 * k + py * (1 - k), age, t - chain.eggAt) + guest + floatArrayOf(lx.coerceIn(-1f, 1f), ly.coerceIn(-1f, 1f))
    }
    override fun moving(t: Float) = t - lastTap < 2f || chain.playing(t)

    private var eggTold = false
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        eggTold = extra.isNotEmpty() && extra[0] > 0.5f
        try { tap(context, x, y) } finally { eggTold = false }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        ToyGuest.touch(context, this)
        if (Tilt.on(context, key)) n7.fidgetwidgets.liquid.LiquidService.wake(context)
        val t = now()
        if (chain.playing(t) || t - lastTap < 0.25f) return
        x0 = x; y0 = y; lastTap = t
        shaken = -100f
        val egg = chain.hit(t) || (eggTold && chain.told(t))
        if (egg) ToyGuest.farewell(context, this, EGG_LEN + 0.1f)
        if (!Toys.haptics(context, key)) return
        if (egg) InkWidgets.buzz(context, listOf(Triple(0f, 20L, 160), Triple(0.5f, 30L, 70), Triple(0.65f, 30L, 90), Triple(0.8f, 30L, 110), Triple(1.5f, 12L, 230), Triple(2.2f, 12L, 200), Triple(FALL, 50L, 255), Triple(FALL + 0.15f, 20L, 130), Triple(FALL + 0.3f, 14L, 80)))
        // the ring running out: a purr that fades
        else InkWidgets.buzz(context, listOf(Triple(0f, 14L, 190)) + List(8) { Triple(0.06f + it * 0.045f, 8L, 110 - it * 11) })
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> {
        fun e(t: Float, q: Float = 0f, x: Float = 130f, y: Float = 165f, since: Float = 100f, et: Float = 100f, gt: Float = 100f, go: Float = -1f) = floatArrayOf(t, q, x, y, since, et).guest(gt, go) + floatArrayOf(0f, 0f)
        return listOf("всплывает" to e(2f, gt = 0.2f), "купается" to e(2f), "палец слева" to e(3f, 1f, 60f, 150f), "подбросило" to e(4f, 0.4f, 70f, 170f, 0.6f), "плюх" to e(4.4f, 0f, 70f, 170f, 1.05f), "рядом" to e(5f, 1f, 130f, 200f),
            "шар" to e(6f, et = 1.2f), "ёж" to e(6.4f, et = 1.8f), "плюх" to e(7f, et = 3.35f), "вылетел" to e(7.4f, et = 3.6f), "улетает" to e(7.8f, et = 3.95f), "уходит" to e(8f, go = 0.4f))
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(q: Float = 0f, x: Float = 130f, y: Float = 165f, since: Float = 100f, et: Float = 100f) = floatArrayOf(2f, q, x, y, since, et).guest() + floatArrayOf(0f, 0f)
        val out = arrayListOf("покой" to e(), "палец" to e(1f), "палец слева" to e(1f, 70f, 150f), "кольцо" to e(0.2f, since = 0.3f), "кольцо" to e(0f, since = 0.5f))
        for (x in listOf(0.7f, 1.2f, 1.8f, 3.3f, 3.6f)) out += "яйцо $x" to e(et = x)
        return out
    }
}
