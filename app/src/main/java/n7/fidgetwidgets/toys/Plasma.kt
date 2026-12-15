package n7.fidgetwidgets.toys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.ScreenFx
import n7.fidgetwidgets.engine.WidgetSpot
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.EVTC
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * A plasma ball, 2×2: lightning wanders inside the glass and gathers under the finger, follows it, and lets go a moment
 * after. Easter egg: play with it for five seconds on end and it glows white-hot and trembles; touch it then and the lightning breaks out of the glass (over
 * the whole screen where "over other apps" is allowed), the ball goes dark and lights up again like an old neon tube.
 */
class PlasmaWidget : InkProvider(PlasmaDef)

object PlasmaDef : InkDef("plasma", 260f, 260f, PlasmaWidget::class.java, 1820, 4720), ToyHost {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 3.9f
    /** The bolts break out this long after the egg began. */
    const val BREAK = 0.35f
    /** Heat a second of play gives, and a second of rest takes. */
    private const val HEATS = 0.2f
    private const val COOLS = 0.35f
    /** Hot (above 1) it waits for a touch, cooling this slowly; past [MOST] it blows by itself. */
    private const val WAITS = 0.07f
    private const val MOST = 1.6f
    private const val CX = 130f
    private const val CY = 118f
    private const val R = 98f
    private const val ARCS = 7
    private const val PTS = 8

    private object E { const val T = 0; const val Q = 1; const val FX = 2; const val FY = 3; const val HEAT = 4; const val ET = 5; const val GT = 6; const val GO = 7 }
    private val t = V(E.T)
    private val q = V(E.Q)
    private val fx = V(E.FX)
    private val fy = V(E.FY)
    private val heat = V(E.HEAT)
    private val et = V(E.ET)
    private val gt = V(E.GT)
    private val go = V(E.GO)

    private const val Q = FIRST          // how much the lightning gives in to the finger, 0..1
    private const val FX = FIRST + 1     // the finger, a little behind
    private const val FY = FIRST + 2
    private const val HEAT = FIRST + 3
    private const val EGG = FIRST + 4
    private const val BORN = FIRST + 5   // when Glitch came (ToyGuest)
    private const val SLOTS = 6

    private val INSIDE = intArrayOf(0xFFB34DFF.toInt(), 0xFFFF5FD0.toInt(), 0xFF8F5BFF.toInt(), 0xFFD457FF.toInt(), 0xFFFF6FB8.toInt(), 0xFF7C5CFF.toInt(), 0xFFC24DFF.toInt())
    private val OUTSIDE = intArrayOf(0xFFB34DFF.toInt(), 0xFFFF5FD0.toInt(), 0xFF7C5CFF.toInt())

    /** A bolt: its glow, its body or its white heart ([pass] 0..2) along the same points. */
    private fun Ink.bolt(p: List<Pair<X, X>>, color: Int, pass: Int, thick: Float = 1f) {
        val (width, col) = when (pass) {
            0 -> 9f * thick to ((color and 0xFFFFFF) or 0x1E000000)
            1 -> 4f * thick to ((color and 0xFFFFFF) or 0x70000000)
            else -> 1.3f * thick to 0xFFFDF4FF.toInt()
        }
        for (i in 1 until p.size) line(p[i - 1].first, p[i - 1].second, p[i].first, p[i].second, width, col)
    }

    /** [guest]: Glitch sits in the middle instead of the metal core, and the lightning comes out of him. */
    private fun draw(context: Context, guest: Boolean = ToyGuest.here(context, this)): Ink = Ink().apply {
        fun a(n: String) = Shiny.of(context, "plasma/$n")
        box(0f, 0f, w, h, 0f, BG)
        val egg = window(et, 0f, EGG_LEN)
        val hot = clamp01((heat - 0.92f) * 8f) * (1f - egg)
        val over = (easeIn(et / BREAK) * 0.5f + 0.5f) * egg * step(BREAK - et) + hot * (sin(t * 15f) * 0.07f + 0.43f)                              // it builds up
        val dark = window(et, 1.25f, 2.5f)                                                  // blown
        val relight = step(et - 2.5f) * egg                                                   // neon: flickers, then holds
        val lit = (1f - dark) * (1f - relight * step(3.2f - et) * step(sin(et * 41f) + sin(et * 17f) * 0.7f))
        val shake = sin(t * 83f) * (over * 2.6f + window(et, BREAK, 0.8f) * 3.5f)

        // the light it throws on the card, and the stand
        shiny(a("glow"), CX, CY + 6f, 380f, 340f, lit * (sin(t * 2.1f) * 0.05f + 0.32f + q * 0.10f + over * 0.4f))
        box(98f, 205f, 64f, 20f, 8f, 0xFF24242C.toInt()); box(82f, 217f, 96f, 22f, 9f, 0xFF32323C.toInt())
        box(88f, 218f, 84f, 1.8f, 0.9f, 0xFF9A68D0.toInt()); box(102f, 206f, 56f, 1.4f, 0.7f, 0xFF6B4A8C.toInt())
        at(shake, shake * -0.6f) {
            shiny(a("back"), CX, CY, R * 2f + 2f, alpha = lit * 0.75f + 0.25f)
            line(k(CX), k(CY + 12f), k(CX), k(CY + R - 4f), 5f, 0xFF17101F.toInt())
            line(k(CX - 1.2f), k(CY + 14f), k(CX - 1.2f), k(CY + R - 8f), 0.9f, 0x80A06BE0.toInt())
            // ---- the lightning: where the finger is, kept inside the glass
            val dx = fx - CX
            val dy = fy - CY
            val fit = min(pow(dx * dx + dy * dy + 1f, k(-0.5f)) * (R * 0.965f), 1f)
            val gx = dx * fit
            val gy = dy * fit
            val bolts = List(ARCS) { j ->
                val ang = sin(t * (0.31f + j * 0.023f) + j * 2.1f) * 0.55f + sin(t * 0.83f + j * 1.3f) * 0.22f + t * 0.11f + j * 2f * PI.toFloat() / ARCS
                val ix = cos(ang) * (R * 0.965f)
                val iy = sin(ang) * (R * 0.965f)
                // most of them go to the finger, two only lean its way
                val give = q * (if (j < 5) 1f else 0.35f)
                val fan = (j - 2) * 4.5f / R
                val ex = ix + (gx + sin(t * 9f + j * 2f) * 3f + gy * fan - ix) * give
                val ey = iy + (gy + cos(t * 8f + j * 3f) * 3f - gx * fan - iy) * give
                List(PTS + 1) { i ->
                    val u = i / PTS.toFloat()
                    if (i == 0) k(CX) to k(CY) else if (i == PTS) (ex + CX) to (ey + CY) else {
                        val env = sin(PI.toFloat() * u).let { if (it > 0.5f) 0.5f + (it - 0.5f) * 0.5f else it }
                        val bend = (j % 3 - 1) * 0.16f
                        // a slow sway, a quick shiver and a nervous jag
                        val n = sin(t * 2.3f + (u * 4.6f + j * 2.7f)) * (env * 0.20f) + sin(t * 13f + (i * 2.6f + j)) * (env * 0.085f) + sin(t * 31f + (i * 4.4f + j * 3f)) * (env * 0.045f) + env * bend
                        (ex * u - ey * n + CX) to (ey * u + ex * n + CY)
                    }
                }
            }
            only(lit) {
                for (pass in 0..2) for (j in 0 until ARCS) bolt(bolts[j], INSIDE[j], pass, if (j < 5) 1f else 0.8f)
                // where they touch the glass
                for (j in 0 until ARCS) at(bolts[j][PTS].first, bolts[j][PTS].second, null, sin(t * 17f + j * 2f) * 0.18f + 0.8f) { shiny(a("hot"), 0f, 0f, 26f) }
                at(gx + CX, gy + CY, null, q * (sin(t * 23f) * 0.12f + 1f)) { shiny(a("glow"), 0f, 0f, 104f); shiny(a("hot"), 0f, 0f, 52f) }
                at(k(CX), k(CY), null, sin(t * 11f) * 0.05f + 1f + over * 2.2f + heat * 0.25f) { shiny(a("glow"), 0f, 0f, 96f); if (!guest) shiny(a("hot"), 0f, 0f, 60f) }
            }
            if (guest) charged(over, dx, dy)
            only(if (guest) ToyGuest.gone(et, BREAK, go) else k(1f)) { shiny(a("core"), CX, CY, 25f) }
            shiny(a("glass"), CX, CY, R * 2f + 2f)
        }
        // ---- the egg: the lightning breaks out
        only(window(et, BREAK, 1.25f)) {
            val rnd = Random(5)
            val outs = List(8) { j ->
                val an = (j + 0.5f) * 2f * PI.toFloat() / 8f + rnd.nextFloat() * 0.3f
                val ca = cos(an)
                val sa = sin(an)
                List(7) { i ->
                    val d = 30f + i * 26f
                    if (i == 0) k(CX + ca * d) to k(CY + sa * d) else {
                        val n = sin(t * 37f + (i * 2.4f + j * 1.9f)) * (4f + i * 1.3f) + sin(t * 61f + (i * 5.1f + j)) * 5f
                        (n * -sa + (CX + ca * d)) to (n * ca + (CY + sa * d))
                    }
                }
            }
            for (pass in 0..2) outs.forEachIndexed { j, p -> bolt(p, OUTSIDE[j % OUTSIDE.size], pass, 1.5f) }
            shiny(a("hot"), CX, CY, 300f)
        }
        only(window(et, BREAK, BREAK + 0.07f)) { box(-60f, -60f, w + 120f, h + 120f, 0f, 0xD0FFF2FF.toInt()) }
        only(window(et, BREAK + 0.22f, BREAK + 0.28f)) { box(-60f, -60f, w + 120f, h + 120f, 0f, 0x70F0D0FF) }
        if (guest) {
            // blown out of the glass with the lightning: past the viewer and away
            val f = et - BREAK
            only(window(f, 0f, 1.15f)) {
                at(k(CX) + sin(f * 5f) * 26f, k(CY) - f * f * 170f + f * 40f, easeOut(f / 0.8f) * 360f) {
                    toyGhost(GhostArt.NEON, k(0f), easeOut(f / 0.6f) * -50f - 18f, easeOut(f / 0.6f) * 0.85f + 0.38f, t, glitch = clamp01(0.5f - f) * 0.5f, hair = clamp01(0.9f - f) * 0.6f, squeeze = step(0.45f - f), mouth = k(1f))
                }
            }
        }
        // burnt out: a wisp of smoke
        only(window(et, 1.25f, 3.3f)) {
            for (i in 0 until 6) {
                val age = et - 1.25f - i * 0.16f
                at(sin(age * 3f + i) * 7f + CX, max(age, 0f) * -46f + (CY - 14f), null, bump(age, 0f, 0.35f, 0.6f, 1.2f)) { circle(0f, 0f, 9f + i, 0x20BDB4CC) }
            }
        }
    }

    /**
     * Glitch as the core: he appears out of a flash, floats, follows the finger with his eyes; the touch makes his strips stand
     * on end and him screw up his eyes; hot, he trembles with the ball.
     */
    private fun Ink.charged(over: X, dx: X, dy: X) {
        val come = easeOut(gt / 0.5f)
        val off = easeIn(go / 0.9f)
        val zap = q * (sin(t * 37f) * 0.5f + 0.5f)
        only(1f - ToyGuest.gone(et, BREAK, go)) {
            // a dark room behind him, or the light of the bolts would eat his outline
            at(k(CX), k(CY), null, come * (1f - off)) { circle(0f, -4f, 19f, 0x50080410); circle(0f, -4f, 14f, 0x50080410) }
            toyGhost(GhostArt.NEON, sin(t * 0.9f) * 2f + CX, sin(t * 1.4f) * 2.4f + (CY - 23f), come * (1f - off) * 0.40f + 0.001f, t, deg = sin(t * 0.7f) * 5f + q * sin(t * 29f) * 5f,
                glitch = clamp01(1f - gt * 1.6f) + zap * 0.35f + over * 0.5f + off, hair = clamp01(q * 1.1f + over), gx = clamp(dx * 0.02f, -1f, 1f) * step(q - 0.03f), gy = clamp(dy * 0.02f, -1f, 1f) * step(q - 0.03f),
                squeeze = max(step(q - 0.45f) * step(sin(t * 5f) + 0.5f), step(over - 0.55f)), mouth = clamp01(q * 0.8f + over))
        }
    }

    override val wrap: Int = n7.fidgetwidgets.R.layout.widget_gesture

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Plasma", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            // a formula kept beside the memory: those in it hold 32 items at most
            fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
            val dt = d(clamp(0f, 0.05f, clock - v(CLK)))
            val over = d(step(clock - v(EGG) + (SHIFT - EGG_LEN)))
            val warm = d(step(v(WARM) - 6f))
            with(ToyGuest) { arrival(BORN) }
            // the finger is told only when it moves: the charge holds on for a while after
            val play = d(step(v(EVT_AT) + 1.1f - clock) * warm)
            set(Q, v(Q) + (play * over - v(Q)) * clamp(0f, 1f, dt * (play * 9f + 2.2f)))
            val pull = d(clamp(0f, 1f, dt * 16f + step(v(Q) * -1f + 0.04f)) * play)
            set(FX, v(FX) + (v(TAPX) - v(FX)) * pull)
            set(FY, v(FY) + (v(TAPY) - v(FY)) * pull)
            val on = d(step(v(EVT_AT) + 0.45f - clock) * warm)
            val hot = d(step(v(HEAT) - 1f))
            val grows = d(on * HEATS + (on - 1f) * (hot * (WAITS - COOLS) + COOLS))
            val keeps = d(max(over, step(clock * -1f + v(EGG) - (SHIFT - 0.6f))))
            set(HEAT, clamp(0f, MOST, v(HEAT) + dt * grows) * keeps)
            // (the heat stays for 0.6 s into the egg: the tap, told when the finger is up, brings it to the app)
            val press = d(v(EVTC) * step(clock - v(EVT_AT) - 0.12f) * warm)
            val blow = d(step(min(v(HEAT) - 1f, clock - v(EGG) + (SHIFT - EGG_LEN))) * max(press, step(v(HEAT) - (MOST - 0.02f))))
            set(EGG, v(EGG) + blow * (clock + SHIFT - v(EGG)) - v(BACK))
        },
        values = { arrayOf(clock, v(Q), v(FX), v(FY), v(HEAT), stored(clock - v(EGG) + SHIFT + back)) + with(ToyGuest) { times(BORN) } },
        extra = intArrayOf(HEAT), fps = 30,
    )

    // ---- the app's copy
    private var heatNow = 0f
    private var lastTap = -100f
    private var x0 = 190f
    private var y0 = 70f
    private var eggAt = -100f

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        // in the gallery it is shown at play: the lightning gathered at a point
        if (still) return floatArrayOf(4.2f, 0.9f, 186f, 62f, 0.2f, 100f).guest()
        val since = t - lastTap
        val pull = if (t - eggAt in 0f..EGG_LEN) 0f else (since / 0.15f).coerceIn(0f, 1f) * (1f - ((since - 1.1f) / 0.9f).coerceIn(0f, 1f))
        return floatArrayOf(t, pull, x0, y0, heatNow, t - eggAt) + ToyGuest.env(this, t)
    }
    override fun moving(t: Float) = t - lastTap < 3f || t - eggAt < EGG_LEN

    override fun tap(context: Context, x: Float, y: Float) = tapWith(context, x, y, floatArrayOf())

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        ToyGuest.touch(context, this)
        val t = now()
        if (t - eggAt < EGG_LEN) return
        val gap = t - lastTap
        val wasHot = heatNow >= 1f && heatNow - (gap - 0.45f).coerceAtLeast(0f) * WAITS >= 0.95f
        x0 = x; y0 = y; lastTap = t
        // what the home screen says it is; on older phones it is counted from the taps, and cools slowly once hot
        heatNow = if (extra.isNotEmpty()) extra[0] else (heatNow + gap.coerceAtMost(0.45f) * HEATS - (gap - 0.45f).coerceAtLeast(0f) * (if (heatNow >= 1f) WAITS else COOLS)).coerceIn(0f, MOST)
        val haptics = Toys.haptics(context, key)
        if (if (extra.isNotEmpty()) heatNow >= 0.95f else wasHot) {
            eggAt = t
            heatNow = 0f
            ToyGuest.farewell(context, this, EGG_LEN + 0.1f)
            val app = context.applicationContext
            WidgetSpot.of(app, key)?.let { spot ->
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ ScreenFx.show(app, kind = "plasma") { PlasmaStorm(spot) } }, (BREAK * 1000 - 60).toLong())
            }
            if (haptics) InkWidgets.buzz(context, List(4) { Triple(it * 0.08f, 10L, 70 + it * 30) } +
                listOf(Triple(BREAK, 70L, 255), Triple(0.55f, 30L, 200), Triple(0.7f, 20L, 140), Triple(2.55f, 8L, 90), Triple(2.8f, 8L, 90), Triple(3.1f, 10L, 120)))
            return
        }
        // a dry crackle
        if (!haptics) return
        val r = Random(System.nanoTime())
        var at = 0f
        InkWidgets.buzz(context, List(9) { at += 0.02f + r.nextFloat() * 0.05f; Triple(at, 4L + r.nextInt(5), 60 + r.nextInt(130)) })
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> {
        fun e(t: Float, q: Float = 0f, x: Float = 190f, y: Float = 70f, heat: Float = 0f, et: Float = 100f, gt: Float = 100f, go: Float = -1f) = floatArrayOf(t, q, x, y, heat, et).guest(gt, go)
        return listOf("появляется" to e(3f, gt = 0.15f), "парит" to e(4f), "парит" to e(6.2f), "палец" to e(5f, 1f), "палец" to e(5.4f, 1f, 70f, 170f), "отпускает" to e(7f, 0.3f, 190f, 100f), "раскалён" to e(8f, 0.6f, heat = 1.2f),
            "накал" to e(8.3f, et = 0.3f), "вылет" to e(8.5f, et = 0.5f), "вылет" to e(8.8f, et = 0.8f), "вылет" to e(9.2f, et = 1.2f), "уходит" to e(5f, go = 0.5f))
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(t: Float, q: Float = 0f, x: Float = 190f, y: Float = 70f, heat: Float = 0f, et: Float = 100f) = floatArrayOf(t, q, x, y, heat, et)
        val out = arrayListOf("покой" to e(4f), "покой" to e(9.3f), "палец" to e(5f, 1f, 190f, 60f), "палец внутри" to e(6f, 1f, 90f, 150f), "вполсилы" to e(7f, 0.5f, 60f, 60f))
        out += "раскалён" to e(8f, 0.6f, 190f, 70f, 1.2f)
        for (x in listOf(0.3f, 0.5f, 1.0f, 1.9f, 2.8f)) out += "яйцо $x" to e(10f + x, 0f, et = x)
        return out
    }
}

/** The plasma ball's lightning over the whole screen: new jagged bolts every few hundredths of a second, dying away; they go for the finger. */
class PlasmaStorm(private val spot: Rect) : ScreenFx.Scene {
    override val duration = 2.1f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    private val colors = intArrayOf(0xFFB34DFF.toInt(), 0xFFFF5FD0.toInt(), 0xFF7C5CFF.toInt())
    private var fingerX = -1f
    private var fingerY = -1f

    override fun draw(c: Canvas, t: Float, width: Int, height: Int) {
        val u = spot.width() / 260f
        val x = spot.exactCenterX()
        val y = spot.top + spot.height() * 0.454f
        val fade = (1f - t / duration).coerceIn(0f, 1f)
        if (t < 0.06f) c.drawColor(0xB0FFF2FF.toInt()) else if (t in 0.2f..0.26f) c.drawColor(0x40E0B0FF)
        val rnd = Random((t / 0.055f).toInt() * 31 + 7)
        val count = (9 * fade).toInt() + 1
        for (b in 0 until count) {
            val an = (b + rnd.nextFloat()) * 2f * PI.toFloat() / count
            val reach = hypot(width.toFloat(), height.toFloat()) * (0.35f + rnd.nextFloat() * 0.6f)
            val chase = fingerX >= 0f && b % 2 == 0
            bolt(c, x + cos(an) * u * 60f, y + sin(an) * u * 60f, if (chase) fingerX else x + cos(an) * reach, if (chase) fingerY else y + sin(an) * reach, u, rnd, fade, colors[b % colors.size], 2)
        }
    }

    private fun bolt(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, u: Float, rnd: Random, fade: Float, color: Int, forks: Int) {
        val len = hypot(x1 - x0, y1 - y0)
        if (len < 1f) return
        val n = (len / (u * 16f)).toInt().coerceIn(4, 60)
        val px = -(y1 - y0) / len
        val py = (x1 - x0) / len
        path.rewind(); path.moveTo(x0, y0)
        var off = 0f
        var fx = x0
        var fy = y0
        val forkAt = n / 3 + rnd.nextInt(maxOf(n / 3, 1))
        for (i in 1..n) {
            off = off * 0.82f + (rnd.nextFloat() - 0.5f) * u * 26f
            val k = i / n.toFloat()
            val x = x0 + (x1 - x0) * k + px * off
            val y = y0 + (y1 - y0) * k + py * off
            path.lineTo(x, y)
            if (i == forkAt) { fx = x; fy = y }
        }
        val s = if (forks == 2) 1f else 0.6f
        val rgb = color and 0xFFFFFF
        for ((w, a, col) in listOf(Triple(22f, 0x26, rgb), Triple(10f, 0x60, rgb), Triple(3.2f, 0xFF, 0xFFF6FF))) {
            paint.strokeWidth = w * s * u * (0.4f + fade * 0.6f)
            paint.color = ((a * fade.coerceAtLeast(0.15f)).toInt().coerceIn(0, 255) shl 24) or col
            c.drawPath(path, paint)
        }
        if (forks > 0) {
            val turn = (rnd.nextFloat() - 0.5f) * 1.6f
            val dx = (x1 - x0) * 0.4f
            val dy = (y1 - y0) * 0.4f
            bolt(c, fx, fy, fx + dx * cos(turn) - dy * sin(turn), fy + dx * sin(turn) + dy * cos(turn), u, rnd, fade, color, forks - 1)
        }
    }

    override fun touch(x: Float, y: Float, action: Int, t: Float) {
        if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) fingerX = -1f else { fingerX = x; fingerY = y }
    }
}
