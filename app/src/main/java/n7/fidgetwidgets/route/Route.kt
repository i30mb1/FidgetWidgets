package n7.fidgetwidgets.route

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.LAST_TAP_AT
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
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
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.route.RouteGuest.guest
import kotlin.random.Random

/**
 * "The route", a memory trainer (the owner's choice of 29.11.2026: variant B, the dots look, after a
 * mock-up). A light runs over a 3×3 grid; repeat its way with taps. Every round the way is one cell
 * longer. A wrong cell ends the game: a cross on it, a dotted frame on the right one.
 * Easter egg: a way of 12 with no mistake: the grid overheats, its dots break off and fly at the
 * viewer, then gather back.
 *
 * The whole game is in the document's memory: the way (each cell from the one before it and a dice
 * seeded by the game), how long it is, how far it has been repeated.
 *
 * Glitch comes to help after two short games lost in a row (RouteGuest.kt): he walks the next way ahead of the light.
 */
class RouteWidget : InkProvider(RouteDef)
class RouteSqWidget : InkProvider(RouteSqDef)

/** The same game on a 2×2 square. It shares the app's copy of the game. */
object RouteSqDef : InkDef("routesq", 260f, 260f, RouteSqWidget::class.java, 1400, 4560) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = RouteDef.build(context, profile, if (homeScreen) touchActionId() else null, RouteDef.SQUARE)
    override fun ink(context: Context) = RouteDef.inkFor(context, RouteDef.SQUARE)
    override fun env(context: Context, t: Float) = RouteDef.env(context, t)
    override fun moving(t: Float) = RouteDef.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = RouteDef.tapAt(context, x, y, RouteDef.SQUARE)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = RouteDef.tapWith(context, x, y, extra, RouteDef.SQUARE)
    override fun samples(context: Context) = RouteDef.samples(context)
    override fun tapZones(context: Context) = RouteDef.zonesFor(RouteDef.SQUARE)
}

object RouteDef : InkDef("route", 520f, 260f, RouteWidget::class.java, 1380, 4550) {
    const val EGG_LEN = 4.2f
    /** The longest way; the way that sets the egg off; the first way. */
    private const val MAX = 15
    private const val EGG_WAY = 12
    private const val FIRST_WAY = 3
    /** The show: a pause before it, the time for each cell, and the part of that time the cell is lit. */
    private const val LEAD = 0.7f
    private const val STEP = 0.55f
    private const val LIT_FROM = 0.25f
    private const val LIT_TO = 0.9f
    /** After a tap the document needs a few frames to know the next cell: taps sooner than this are let go. */
    private const val CALM = 0.13f
    private const val PAUSE_LEN = 0.9f

    private const val BG = 0xFF0B0B0C.toInt()
    private const val SEAT = 0xFF17191C.toInt()
    private const val FG = 0xFFF1EFE9.toInt()
    private const val DIM = 0xFF8E8C86.toInt()
    private const val FAINT = 0xFF3A3D43.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val HINT = 0xFF6B6A66.toInt()

    class Lay(val wide: Boolean) {
        val w = if (wide) 520f else 260f
        val size = if (wide) 62f else 54f
        val pitch = size + 6f
        val bx = if (wide) 30f else 43f
        val by = if (wide) 31f else 46f
        val rx = 262f
        fun x(i: Int) = bx + (i % 3) * pitch
        fun y(i: Int) = by + (i / 3) * pitch
        fun cx(i: Int) = x(i) + size / 2f
        fun cy(i: Int) = y(i) + size / 2f
        /** The middle of the grid. */
        val mx = bx + pitch * 1.5f - 3f
        val my = by + pitch * 1.5f - 3f
    }
    val WIDE = Lay(true)
    val SQUARE = Lay(false)

    private val DIGITS = listOf("01110 10001 10001 10001 10001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00010 00100 01000 11111", "01110 10001 00001 00110 00001 10001 01110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "01110 10000 11110 10001 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00001 01110")

    internal object E {
        const val T = 0; const val LEN = 1; const val BEST = 2; const val POS = 3
        const val ST = 4        // since the show of this round began
        const val ON = 5; const val FAILED = 6; const val FT = 7
        const val LASTC = 8     // the cell tapped last
        const val WANT = 9      // the cell that was wanted
        const val PAUSE = 10    // the round is done, the next has not begun
        const val ET = 11
        const val SHOWC = 12    // the cell the show is at
        const val TT = 13       // since the last tap on a cell
        // Glitch's visit (RouteGuest)
        const val GT = 14       // since he came
        const val SHOWS = 15    // the shows he has begun (then RouteGuest.LEFT / WON)
        const val WON = 16      // since you repeated his way
        const val NEXTC = 17    // the cell after the one the show is at
        const val IDLE = 18     // since anything was played
        const val SIZE = 19
    }
    private val t = V(E.T)
    private val et = V(E.ET)

    // ---- memory
    // Only what is remembered from frame to frame; the way, the wanted cell, the taps are formulas beside the memory (the
    // player's cost grows with slots squared: 111 slots were too heavy for the home screen, 30.11.2026; CLAUDE.md).
    private const val INIT = FIRST
    private const val SEED = FIRST + 1
    internal const val LEN = FIRST + 2
    internal const val POS = FIRST + 3
    internal const val GAMEON = FIRST + 4
    internal const val FAILED = FIRST + 5
    private const val FAIL_AT = FIRST + 6
    private const val START = FIRST + 7
    private const val ROUND_AT = FIRST + 8
    private const val SHOWN = FIRST + 9       // the show of this round is over
    private const val CALMED = FIRST + 10
    private const val COMPLETE = FIRST + 11
    private const val WASC = FIRST + 12
    private const val RISE = FIRST + 13       // the round was completed on this frame
    private const val PAUSE = FIRST + 14
    private const val DONE_AT = FIRST + 15
    private const val NEXT = FIRST + 16       // the next round begins on this frame
    internal const val INPUT = FIRST + 17     // taps on cells count now
    private const val ANY = FIRST + 18        // a cell was tapped (on the frame before)
    private const val GOODS = FIRST + 19      // ...and it was the right one (the same frame, so the two always agree)
    private const val BAD = FIRST + 20
    private const val TAP_AT = FIRST + 21
    private const val LASTC = FIRST + 22
    internal const val EXP = FIRST + 23       // the cell wanted now (for the drawing)
    private const val SHOWC = FIRST + 24      // the cell the show is at (for the drawing)
    private const val BESTD = FIRST + 25
    private const val EGG = FIRST + 26
    private const val EGGDONE = FIRST + 27    // the egg is not playing
    // the games lost in this document and the way length of the last: lost * 16 + length (it rides on every tap, so the app
    // learns of a mistake even when the tap reaches it before the document has worked the tap out)
    internal const val LOST = FIRST + 28
    private const val SLOTS = 29
    // only in the document of Glitch's visit
    private const val G0 = FIRST + 29         // the moment the document began
    internal const val SHOWS = FIRST + 30     // shows begun: 0..2 while he is here, then RouteGuest.LEFT or WON
    private const val WON_AT = FIRST + 31
    private const val GUEST_SLOTS = 32

    /** [x], and [gate] too when there is one (no formula at all when there is not). */
    private infix fun X.and(gate: X?): X = if (gate == null) this else this * gate
    private fun same(x: X, n: Int): X = 1f - step(abs(x - n.toFloat()) - 0.5f)
    private fun Ink.dots(pattern: String, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
        pattern.split(" ").forEachIndexed { j, row -> row.forEachIndexed { i, ch -> if (ch == '1') circle(x + i * pitch, y + j * pitch, r, color) } }
    }
    /** A number 00..99 in dot digits, its top-left dot at ([x], [y]). */
    private fun Ink.dotNumber(value: X, x: Float, y: Float, pitch: Float, color: Int) {
        val places = listOf(floor(value / 10f) % 10f, value % 10f)
        for ((place, digit) in places.withIndex()) for (n in 0..9) pick(digit, n) { dots(DIGITS[n], x + place * pitch * 6.2f, y, pitch, pitch * 0.38f, color) }
    }

    // =========================================================================================== the drawing
    /**
     * The picture for older phones: the app's copy of the game is shared by both sizes, so the show's step follows the
     * visit wherever he is; Glitch himself is drawn only in the copy he visits.
     */
    fun inkFor(context: Context, l: Lay) = draw(context, l, Visits.at(context, Visits.ROUTE, provider(l)), if (Visits.at(context, Visits.ROUTE)) RouteGuest.STEP else STEP)
    fun provider(l: Lay): Class<*> = if (l.wide) RouteWidget::class.java else RouteSqWidget::class.java

    /** [guest]: Glitch is here (RouteGuest); [stepLen]: the time for each cell of the show. */
    private fun draw(context: Context, l: Lay, guest: Boolean, stepLen: Float): Ink = Ink().apply {
        val len = V(E.LEN); val pos = V(E.POS); val st = V(E.ST); val on = V(E.ON); val failed = V(E.FAILED); val ft = V(E.FT)
        val pause = V(E.PAUSE); val tt = V(E.TT)
        val egg = window(et, 0f, EGG_LEN)
        box(0f, 0f, l.w, 260f, 0f, BG)

        // the show: which step it is at, and whether its cell is lit now
        val s = (st - LEAD) * (1f / stepLen)
        val frac = s - floor(s)
        val showing = on * step(st - LEAD) * step(len - s) * (1f - pause)
        val lit = showing * step(frac - LIT_FROM) * step(LIT_TO - frac)
        val input = on * (1f - pause) * step(s - len)

        // the egg: the grid heats (it trembles and reddens), throws its dots at the viewer, takes them back
        val heat = bump(et, 0f, 0.9f, EGG_LEN - 0.8f, EGG_LEN) * egg
        val out = smooth((et - 0.9f) / 1.1f) * (1f - smooth((et - 2.7f) / 1f)) * egg

        // ---- the grid
        at(sin(et * 67f) * 2.5f * heat * (1f - out), sin(et * 49f) * 2f * heat * (1f - out)) {
            for (i in 0 until 9) {
                box(l.x(i), l.y(i), l.size, l.size, l.size * 0.2f, SEAT)
                circle(l.cx(i), l.cy(i), 2f, FAINT)
                // the light of the show
                only(lit * same(V(E.SHOWC), i)) { box(l.x(i), l.y(i), l.size, l.size, l.size * 0.2f, RED) }
                // your tap: the cell flashes white and shrinks back
                val mine = window(tt, 0f, 0.32f) * same(V(E.LASTC), i) * (1f - failed)
                gate(mine, l.cx(i), l.cy(i)) { at(k(l.cx(i)), k(l.cy(i)), null, 1f - tt * 0.5f) { box(-l.size / 2f, -l.size / 2f, l.size, l.size, l.size * 0.2f, FG) } }
                // a mistake: a cross of dots on the cell tapped, a dotted frame blinking on the one wanted
                only(failed * same(V(E.LASTC), i)) {
                    val pop = spring(ft, 18f, 6f) * 0.3f + clamp01(ft * 10f)
                    at(k(l.cx(i)), k(l.cy(i)), null, pop) { for (n in -3..3) { circle(n * 6f, n * 6f, 2.3f, RED); circle(n * 6f, -n * 6f, 2.3f, RED) } }
                }
                only(failed * same(V(E.WANT), i) * step(sin(ft * 9f) + 0.4f)) {
                    val e = l.size / 2f - 5f
                    for (n in 0 until 6) { val d = -e + n * (2f * e / 6f)
                        circle(l.cx(i) + d, l.cy(i) - e, 1.7f, RED); circle(l.cx(i) + e, l.cy(i) + d, 1.7f, RED); circle(l.cx(i) - d, l.cy(i) + e, 1.7f, RED); circle(l.cx(i) - e, l.cy(i) - d, 1.7f, RED) }
                }
                // heating up
                only(heat * (1f - out) * step(sin(et * 23f + i * 1.9f) + et * 0.9f - 0.6f)) { box(l.x(i), l.y(i), l.size, l.size, l.size * 0.2f, 0x99B03DFF.toInt()) }
            }
        }

        // ---- the numbers: the length of the way and the best one, in dot digits
        if (l.wide) {
            dotNumber(len, l.rx, 34f, 5f, FG); words("длина", l.rx, 86f, 11f, DIM)
            dotNumber(V(E.BEST), l.rx + 110f, 34f, 5f, DIM); words("рекорд", l.rx + 110f, 86f, 11f, DIM)
            box(l.rx, 100f, 238f, 1f, 0f, 0xFF222428.toInt())
        } else {
            dotNumber(len, 20f, 12f, 3f, FG); words("длина", 62f, 32f, 10f, DIM)
            dotNumber(V(E.BEST), 204f, 12f, 3f, DIM); words("рекорд", 198f, 32f, 10f, DIM, anchor = 1f)
        }

        // ---- the row of dots: one for every cell of the way, filled as you repeat it
        val gap = if (l.wide) 14f else 12f
        val dy = if (l.wide) 172f else 246f
        for (j in 0 until MAX) {
            val x: X = if (l.wide) k(l.rx + 4f + j * gap) else (len - 1f) * (-gap / 2f) + (130f + j * gap)
            only(step(len - j - 0.5f) * (1f - egg)) {
                ring(x, k(dy), k(3.2f), 1.5f, FAINT)
                only(step(pos - j - 0.5f)) { circle(x, k(dy), k(3.4f), FG) }
            }
        }

        // ---- what to do now, in words (the wide card has room for them); Glitch's own words take their place while he is here
        val idle = (1f - on) * (1f - failed)
        val q = if (guest) guest(context, l, stepLen, LEAD) else null
        val say = q?.let { 1f - it.captions }
        val hint = q?.let { 1f - it.hints }
        if (l.wide) {
            only((showing) and say) { words("смотри", l.rx, 138f, 15f, RED, bold = true) }
            only((input * (1f - egg)) and say) { words("повтори", l.rx, 138f, 15f, FG, bold = true) }
            only((pause * (1f - egg)) and say) { words("верно", l.rx, 138f, 15f, FG, bold = true) }
            only((failed) and say) { words("мимо", l.rx, 138f, 15f, RED, bold = true) }
            only((idle) and say) { words("запомни путь", l.rx, 138f, 15f, FG, bold = true) }
            only((idle) and hint) { words("тап — старт", l.rx, 232f, 11f, HINT) }
            only((failed) and hint) { words("тап — заново", l.rx, 232f, 11f, HINT) }
            only((pause * (1f - egg)) and hint) { words("дальше длиннее", l.rx, 232f, 11f, HINT) }
            only(egg) { words("ПЕРЕГРЕВ", l.rx, 138f, 15f, RED, bold = true) }
        } else {
            only((idle) and hint) { words("тап — старт", 130f, 250f, 11f, HINT, anchor = 0f) }
        }

        // ---- the egg's dots: three from every cell, each a glossy ball growing as it comes at the viewer
        only(egg * step(out - 0.01f)) {
            val q = Random(12)
            for (i in 0 until 9) for (n in 0 until 3) {
                val a = q.nextFloat() * 6.2832f
                val far = 60f + q.nextFloat() * 150f
                val depth = 0.5f + q.nextFloat()
                val x = k(l.cx(i)) + out * (kotlin.math.cos(a) * far + (l.cx(i) - l.mx) * 0.6f) + sin(et * 3f + i + n) * 3f * out
                val y = k(l.cy(i)) + out * (kotlin.math.sin(a) * far * 0.6f + (l.cy(i) - l.my) * 0.6f)
                val r = out * depth * 15f + 2.2f
                circle(x + r * 0.18f, y + r * 0.22f, r, 0xFF4A0F12.toInt())
                circle(x, y, r, if ((i + n) % 4 == 0) FG else RED)
                circle(x - r * 0.25f, y - r * 0.28f, r * 0.5f, if ((i + n) % 4 == 0) 0xFFFFFFFF.toInt() else 0xFFFF8A8E.toInt())
                circle(x - r * 0.38f, y - r * 0.42f, r * 0.16f, 0xFFFFFFFF.toInt())
            }
        }
        // back together: a ring runs out from the grid
        val ring = (et - 3.6f) / 0.6f
        only(egg * window(ring, 0f, 1f)) { ring(k(l.mx), k(l.my), ring * 150f + 20f, 3f, FG) }
    }

    // =========================================================================================== the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = build(context, profile, if (homeScreen) touchActionId() else null, WIDE)

    /** Debug self-check (DocSim): the same ways every time. */
    @Volatile internal var testSeed: Int? = null

    /** The dice each home-screen document deals its ways with, by the widget's key (a game carried over needs it). */
    private val seeds = java.util.concurrent.ConcurrentHashMap<String, Float>()
    /** Debug self-check: Glitch's visit as if he came this many seconds ago (null: from the real visit). */
    @Volatile internal var testGuestAge: Float? = null

    fun build(context: Context, profile: Profile, touch: Int?, l: Lay): ByteArray {
        val best = Routes.best(context).toFloat()
        val key = keyOf(l)
        val guest = Visits.at(context, Visits.ROUTE, provider(l))
        val stepLen = if (guest) RouteGuest.STEP else STEP
        // the game Glitch helped with goes on in the document after him (a new document starts with an empty memory)
        val carry = if (!guest && touch != null) Routes.takeCarry(context, key) else null
        // every document deals its own ways
        val seed0 = testSeed?.toFloat() ?: carry?.first ?: Random.nextInt(1, 900).toFloat()
        if (touch != null) { seeds[key] = seed0; Routes.setLostSeen(context, key, 0) }
        val firstLen = (carry?.second ?: FIRST_WAY).toFloat()
        val carried = if (carry != null) 1f else 0f
        // a document sent again in the middle of a visit takes it up where it is (no second flight in)
        val age = testGuestAge ?: ((System.currentTimeMillis() - Visits.sinceMs(context)) / 1000f).coerceIn(0f, 30f)
        if (guest && touch != null) Routes.watchIdle(context)
        var nextc: RFloat? = null
        return InkDoc.build(
            // Glitch's pictures go in as their own bytes (Ink.image with enc needs it)
            if (guest) profile.withEncodedImages() else profile, l.w, 260f, if (l.wide) "Route" else "RouteSq", if (guest) GUEST_SLOTS else SLOTS, draw(context, l, guest, stepLen), BG, touch,
            update = {
                with(c) {
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun cl(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x)
                    fun not(slot: Int) = v(slot) * -1f + 1f
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    fun sum(slots: List<Int>): RFloat { var s = v(slots[0]); for (i in 1 until slots.size) s = s + v(slots[i]); return s }
                    fun weighed(base: Int, cells: IntRange): RFloat { var s = v(base + cells.first) * cells.first.toFloat(); for (i in cells.first + 1..cells.last) s = s + v(base + i) * i.toFloat(); return s }
                    /** A value worked out from the memory, kept beside it (a formula of its own, 32 items at most). */
                    fun d(x: RFloat): RFloat = rf(x.toFloat())
                    fun total(xs: List<RFloat>): RFloat { var t = xs[0]; for (k in 1 until xs.size) t = t + xs[k]; return t }
                    fun weighed(xs: List<RFloat>, cells: IntRange): RFloat { var t = xs[cells.first] * cells.first.toFloat(); for (k in cells.first + 1..cells.last) t = t + xs[k] * k.toFloat(); return t }
                    set(INIT, eq(v(WARM), 2f))
                    // ---- the way: the first cell by the dice, each next one some other cell than the one before
                    val seedx = d(v(SEED) + seed0)
                    val path = ArrayList<RFloat>()
                    path += d(rfloor(d(rand(seedx, 1.3f)) * 8.999f))
                    for (j in 1 until MAX) path += d((path[j - 1] + rfloor(d(rand(seedx, j * 3.7f + 2f)) * 7.999f) + 1f) % 9f)
                    // ---- a tap starts a game when none is on (not at once after a mistake, so the mistake is seen)
                    if (!guest) {
                        set(START, v(T1) * not(GAMEON) * step(since(FAIL_AT) - 0.8f))
                        set(SEED, (v(SEED) + v(START)) % 1000f)
                    } else {
                        // with Glitch here he starts the shows himself (the first once he has flown in, the second a moment
                        // after a mistake, on the same way); your taps start games again once he is leaving
                        val failed = d(since(FAIL_AT))
                        val gt = d(since(G0) + age)
                        val ready = d(step(v(WARM) - 3f) * not(GAMEON) * step(gt - RouteGuest.FIRST))
                        val auto = d(ready * step(failed - RouteGuest.AGAIN) * step(v(SHOWS) * -1f + 1.5f))
                        val gone = d(step(v(SHOWS) - 2.5f))
                        val mine = d(v(T1) * not(GAMEON) * step(failed - 0.8f) * gone)
                        set(START, (auto + mine) * not(START))
                        set(SEED, (v(SEED) + v(START) * gone) % 1000f)
                        mark(G0, v(INIT))
                        // the shows: one more on each start of his; a mistake in the second, he gives up; repeated, he is glad
                        val more = d(v(START) * step(v(SHOWS) * -1f + 1.5f))
                        val quit = d(v(BAD) * eq(v(SHOWS), 2f))
                        val win = d(v(RISE) * step(v(SHOWS) * -1f + 2.5f))
                        set(SHOWS, rmax(v(SHOWS) + more + quit, win * RouteGuest.WON.toFloat()))
                        mark(WON_AT, win)
                    }
                    set(GAMEON, cl(v(GAMEON) + v(START) + v(INIT) * carried) * not(BAD))
                    set(FAILED, cl(v(FAILED) + v(BAD)) * not(START))
                    set(LEN, rmin((v(LEN) + v(NEXT)) * not(START) + v(START) * FIRST_WAY.toFloat() + v(INIT) * firstLen, rf(MAX.toFloat())))
                    mark(ROUND_AT, cl(v(NEXT) + v(START) + v(INIT) * carried))
                    // ---- the show, then your turn
                    // (not on the frame a game starts: the round's start is marked on that same frame, so the show would read
                    // the old one, long ago, and taps would count for a frame before the show; found by RouteGuestSim)
                    set(SHOWN, d(step(since(ROUND_AT) - v(LEN) * stepLen - LEAD)) * not(START) * not(INIT))
                    set(CALMED, step(since(TAP_AT) - CALM))
                    set(COMPLETE, v(GAMEON) * step(v(POS) - v(LEN) + 0.5f))
                    set(INPUT, v(GAMEON) * not(PAUSE) * not(COMPLETE) * v(SHOWN) * v(CALMED))
                    // the cell wanted now
                    val exp = d(total((0 until MAX).chunked(5).map { part -> d(total(part.map { d(eq(v(POS), it.toFloat()) * path[it]) })) }))
                    set(EXP, exp)
                    // the tap: on which cell, and was it the one
                    val hit = List(9) { i -> d(v(T1) * d(inBox(l.cx(i), l.cy(i), l.pitch / 2f, l.pitch / 2f)) * v(INPUT)) }
                    val good = List(9) { i -> d(hit[i] * eq(exp, i.toFloat())) }
                    val any = d(total(hit))
                    set(ANY, any)
                    set(GOODS, total(good))
                    set(BAD, cl(v(ANY) - v(GOODS)))
                    set(POS, (v(POS) + v(GOODS)) * not(NEXT) * not(START))
                    mark(TAP_AT, v(ANY))
                    mark(FAIL_AT, v(BAD))
                    set(LASTC, v(LASTC) * (any * -1f + 1f) + d(weighed(hit, 0..4)) + d(weighed(hit, 5..8)))
                    // ---- the round is done: a breath, then the next, one cell longer
                    set(RISE, v(COMPLETE) * not(WASC)); set(WASC, v(COMPLETE))
                    set(PAUSE, cl(v(PAUSE) + v(RISE)) * not(NEXT) * not(START))
                    mark(DONE_AT, v(RISE))
                    set(EGGDONE, step(since(EGG) - EGG_LEN))
                    // (with Glitch: not until he has had his joy and is gone)
                    set(NEXT, if (!guest) v(PAUSE) * step(since(DONE_AT) - PAUSE_LEN) * v(EGGDONE) * not(NEXT)
                        else v(PAUSE) * step(since(DONE_AT) - PAUSE_LEN) * v(EGGDONE) * not(NEXT) * d(step(since(WON_AT) - RouteGuest.STAY)))
                    set(BESTD, rmax(v(BESTD), v(RISE) * v(LEN)))
                    set(LOST, v(LOST) + v(BAD) * (v(LEN) + 16f - v(LOST) % 16f))
                    mark(EGG, v(RISE) * eq(v(LEN), EGG_WAY.toFloat()))
                    // ---- the cell the show is at
                    val sidx = d(rfloor((since(ROUND_AT) - LEAD) / stepLen))
                    set(SHOWC, total((0 until MAX).chunked(5).map { part -> d(total(part.map { d(eq(sidx, it.toFloat()) * path[it]) })) }))
                    // the cell after it, for Glitch's flight from cell to cell (a formula beside the memory, not a slot)
                    if (guest) nextc = d(total((1 until MAX).chunked(5).map { part -> d(total(part.map { d(eq(sidx, it - 1f) * path[it]) })) }))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val game = arrayOf(clock, v(LEN), stored(androidx.compose.remote.creation.max(v(BESTD), rf(best))), v(POS), since(ROUND_AT), v(GAMEON), v(FAILED), since(FAIL_AT),
                        v(LASTC), v(EXP), v(PAUSE), since(EGG), v(SHOWC), since(TAP_AT))
                    if (!guest) game else {
                        fun rmin(a: RFloat, b: RFloat) = androidx.compose.remote.creation.min(a, b)
                        val gt = stored(clock + (SHIFT + age) - v(G0) + back)
                        // nothing played: since he came, since the last tap anywhere on the card, since the round began
                        val idle = stored(rmin(rmin(gt, clock - v(LAST_TAP_AT) + back), since(ROUND_AT)))
                        game + arrayOf(gt, v(SHOWS), since(WON_AT), stored(nextc!!), idle)
                    }
                }
            },
            // what a tap brings back to the app: the best way, and how the game stood (to tell a right cell from a mistake)
            extra = intArrayOf(BESTD, INPUT, LEN, POS, EXP, SEED, LOST, LASTC, InkDoc.CLK, TAP_AT) + (if (guest) intArrayOf(SHOWS) else IntArray(0)),
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private val path = IntArray(MAX)
    private var len = FIRST_WAY
    private var pos = 0
    private var on = false
    private var failed = false
    private var pause = false
    private var roundAt = -100f
    private var failAt = -100f
    private var doneAt = -100f
    private var tapAt = -100f
    private var eggAt = -100f
    private var lastC = 0
    private val dice = Random(System.nanoTime())
    /** The show's step of the round on now (slower while Glitch walks it). */
    private var stepLen = STEP
    // Glitch's visit, as the document keeps it (RouteGuest): which visit (its start, ms), when he came, the shows, the win
    private var visit = -1L
    private var arriveAt = -100f
    private var shows = 0
    private var wonAt = -100f
    private var playAt = -100f

    /** Debug self-check: the app's clock (null: the real one); nothing is sent, buzzed or called meanwhile. */
    @Volatile internal var testNow: Float? = null
    private fun clockNow() = testNow ?: now()
    /** Debug self-check: the app's copy back to a board with no game and no visit. */
    internal fun testReset() { on = false; failed = false; pause = false; pos = 0; len = FIRST_WAY; visit = -1L; shows = 0; stepLen = STEP
        roundAt = -100f; failAt = -100f; doneAt = -100f; tapAt = -100f; eggAt = -100f; wonAt = -100f; arriveAt = -100f; playAt = -100f }

    private fun deal() { path[0] = dice.nextInt(9); for (j in 1 until MAX) path[j] = (path[j - 1] + 1 + dice.nextInt(8)) % 9 }
    private fun showEnds() = roundAt + LEAD + len * stepLen
    private fun idle(now: Float) = minOf(now - arriveAt, now - playAt, now - roundAt)
    /** He is here and has not given up, been thanked, or got bored. */
    private fun present(now: Float) = visit >= 0L && shows <= RouteGuest.SHOWS && idle(now) < RouteGuest.IDLE

    private fun sync(context: Context, now: Float) {
        val visiting = Visits.at(context, Visits.ROUTE)
        val since = Visits.sinceMs(context)
        if (visiting && visit != since) {
            // he has come: a fresh board, as in his document
            visit = since; shows = 0; wonAt = -100f; on = false; failed = false; pause = false; failAt = -100f; tapAt = -100f
            val age = if (testNow != null) 0f else ((System.currentTimeMillis() - since) / 1000f).coerceIn(0f, 30f)
            arriveAt = now - age; playAt = arriveAt
            pumpFrames(context)
            if (testNow == null) Routes.watchIdle(context)
        } else if (!visiting && visit >= 0L) visit = -1L
        // he starts the shows himself: the first once he has flown in, the second (the same way) a moment after a mistake
        if (present(now) && !on && shows < RouteGuest.SHOWS && now - arriveAt >= RouteGuest.FIRST && now - failAt >= RouteGuest.AGAIN) {
            if (shows == 0) deal()
            shows++; len = FIRST_WAY; pos = 0; on = true; failed = false; pause = false; roundAt = now; stepLen = RouteGuest.STEP
        }
        if (on && pause && now - doneAt >= PAUSE_LEN && now - eggAt >= EGG_LEN && now - wonAt >= RouteGuest.STAY) {
            len = minOf(len + 1, MAX); pos = 0; pause = false; roundAt = now; stepLen = if (visiting) RouteGuest.STEP else STEP
        }
    }

    override fun ink(context: Context) = inkFor(context, WIDE)
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        val sidx = kotlin.math.floor((t - roundAt - LEAD) / stepLen).toInt()
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.LEN] = len.toFloat(); it[E.BEST] = Routes.best(context).toFloat(); it[E.POS] = pos.toFloat(); it[E.ST] = t - roundAt
            it[E.ON] = if (on) 1f else 0f; it[E.FAILED] = if (failed) 1f else 0f; it[E.FT] = t - failAt; it[E.LASTC] = lastC.toFloat()
            it[E.WANT] = path[pos.coerceIn(0, MAX - 1)].toFloat(); it[E.PAUSE] = if (pause) 1f else 0f; it[E.ET] = t - eggAt
            it[E.SHOWC] = path[sidx.coerceIn(0, MAX - 1)].toFloat(); it[E.TT] = t - tapAt
            it[E.GT] = t - arriveAt; it[E.SHOWS] = shows.toFloat(); it[E.WON] = t - wonAt; it[E.NEXTC] = path[(sidx + 1).coerceIn(0, MAX - 1)].toFloat(); it[E.IDLE] = idle(t)
        }
    }
    public override fun moving(t: Float) = (on && (t < showEnds() + 0.2f || pause)) || t - tapAt < 0.4f || t - failAt < 1.5f || t - eggAt < EGG_LEN ||
        (visit >= 0L && (t - arriveAt < RouteGuest.FIRST + 0.5f || t - wonAt < RouteGuest.STAY + 0.3f || t - failAt < RouteGuest.SIGH + RouteGuest.OFF + 0.3f))

    /** Older phones: Glitch moves without taps, so while he is here the copy he visits gets frames of its own. */
    private val pump = java.util.concurrent.atomic.AtomicInteger()
    private fun pumpFrames(context: Context) {
        if (testNow != null) return
        val app = context.applicationContext
        val def: InkDef = if (Visits.host(app, Visits.ROUTE) == RouteWidget::class.java) this else RouteSqDef
        if (def.documented(app)) return
        val mine = pump.incrementAndGet()
        kotlin.concurrent.thread(name = "route-guest") {
            while (pump.get() == mine && Visits.at(app, Visits.ROUTE)) {
                try { def.pushFrame(app) } catch (t: Throwable) { android.util.Log.w("Route", "guest frame", t) }
                // smooth while something moves; while he only waits (bobbing, blinking) a few frames a second do
                Thread.sleep(if (moving(now())) 70L else 220L)
            }
        }
    }

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, WIDE)

    /** Older phones: the nine cells, each a full pitch, over the whole card (a tap anywhere starts a game). */
    fun zonesFor(l: Lay): List<n7.fidgetwidgets.ink.TapZone> = listOf(n7.fidgetwidgets.ink.TapZone.whole(l.w, 260f)) +
        (0 until 9).map { n7.fidgetwidgets.ink.TapZone(l.cx(it) - l.pitch / 2f, l.cy(it) - l.pitch / 2f, l.pitch, l.pitch) }
    override fun tapZones(context: Context) = zonesFor(WIDE)

    private fun cellAt(l: Lay, x: Float, y: Float) = (0 until 9).firstOrNull { kotlin.math.abs(x - l.cx(it)) < l.pitch / 2f && kotlin.math.abs(y - l.cy(it)) < l.pitch / 2f }
    fun keyOf(l: Lay): String = if (l.wide) key else RouteSqDef.key

    fun tapAt(context: Context, x: Float, y: Float, l: Lay) {
        val now = clockNow()
        val test = testNow != null
        val haptics = Routes.haptics(context) && !test
        sync(context, now)
        playAt = now
        if (!test) { Visits.touch(context, Visits.ROUTE); Routes.played(context) }
        if (!on) {
            if (now - failAt < 0.8f) return
            if (present(now)) return       // he starts the shows himself
            deal(); len = FIRST_WAY; pos = 0; on = true; failed = false; pause = false; roundAt = now
            stepLen = if (Visits.at(context, Visits.ROUTE)) RouteGuest.STEP else STEP
            if (haptics) InkWidgets.click(context, 120)
            return
        }
        if (pause || now < showEnds()) return
        val cell = cellAt(l, x, y) ?: return
        lastC = cell; tapAt = now
        val guest = present(now) && shows in 1..RouteGuest.SHOWS
        val right = cell == path[pos]
        if (!test) judge(context, right, right && pos + 1 >= len, len, if (guest) shows else -1)
        if (right) {
            pos++
            if (haptics) InkWidgets.click(context, 150)
            if (pos >= len) {
                pause = true; doneAt = now
                if (guest) { shows = RouteGuest.WON; wonAt = now }
                if (len > Routes.best(context) && !test) Routes.setBest(context, len)
                if (len == EGG_WAY) { eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 900L, 60), Triple(0.9f, 60L, 255), Triple(3.6f, 40L, 200))) }
            }
        } else {
            on = false; failed = true; failAt = now
            if (guest && shows >= RouteGuest.SHOWS) shows = RouteGuest.LEFT
            if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 255), Triple(0.12f, 40L, 255)))
        }
    }

    /**
     * From the home screen: the document plays by itself and sends along the best way done in it, and how the game stands
     * (RouteTap): so the app learns of games lost (towards calling Glitch) and, while he is here, of his way repeated.
     */
    fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray, l: Lay) {
        val best = extra.getOrElse(RouteTap.BEST) { 0f }.toInt()
        if (best > Routes.best(context)) Routes.setBest(context, best)
        if (Routes.haptics(context)) InkWidgets.click(context, 150)
        Visits.touch(context, Visits.ROUTE)
        Routes.played(context)
        val key = keyOf(l)
        val v = RouteTap.read(extra, cellAt(l, x, y), Routes.lostSeen(context, key), SHIFT)
        if (v.seen != Routes.lostSeen(context, key)) Routes.setLostSeen(context, key, v.seen)
        if (v.shows >= 1 && Visits.at(context, Visits.ROUTE)) {
            if (v.won && v.shows != RouteGuest.LEFT) {
                // the game goes on in the next document (sent when he goes home) from the next round, on the same way
                val len = extra[RouteTap.LEN].toInt()
                if (len > Routes.best(context)) Routes.setBest(context, len)
                seeds[key]?.let { Routes.carry(context, key, it + extra[RouteTap.SEED], minOf(len + 1, MAX)) }
            }
            judge(context, !v.gaveUp, v.won && v.shows != RouteGuest.LEFT, -1, v.shows)
        } else if (v.failedLen >= 0) judge(context, false, false, v.failedLen, -1)
    }
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = tapWith(context, x, y, extra, WIDE)

    /**
     * A tap on a cell judged ([shows]: the shows of his visit, -1 without him). With Glitch: repeated, he flies home glad;
     * a mistake after his second show, he gives up. Without him: a short game lost counts towards calling him (RouteHelp).
     */
    private fun judge(context: Context, right: Boolean, completes: Boolean, len: Int, shows: Int) {
        if (shows >= 1 && Visits.at(context, Visits.ROUTE)) {
            if (completes) { Routes.clearMistakes(context); Visits.comeHomeLater(context, RouteGuest.FAREWELL_MS, Visits.ROUTE) }
            else if (!right && shows >= RouteGuest.SHOWS) Visits.comeHomeLater(context, RouteGuest.GIVE_UP_MS, Visits.ROUTE)
            return
        }
        if (!right && Routes.mistake(context, len)) Visits.want(context, Visits.ROUTE)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.LEN] = 5f; it[E.BEST] = 9f; it[E.ST] = 100f; it[E.FT] = 100f; it[E.ET] = 100f; it[E.TT] = 100f
            body(it)
        }
        val out = arrayListOf("ждёт старта" to e { it[E.LEN] = 3f },
            "показ" to e { it[E.ON] = 1f; it[E.ST] = LEAD + STEP * 2.5f; it[E.SHOWC] = 4f },
            "повтор" to e { it[E.ON] = 1f; it[E.POS] = 2f; it[E.LASTC] = 1f; it[E.TT] = 0.08f },
            "ошибка" to e { it[E.FAILED] = 1f; it[E.POS] = 3f; it[E.LASTC] = 6f; it[E.WANT] = 2f; it[E.FT] = 0.7f },
            "верно" to e { it[E.ON] = 1f; it[E.PAUSE] = 1f; it[E.LEN] = 10f; it[E.POS] = 10f; it[E.BEST] = 10f },
            "путь 15" to e { it[E.ON] = 1f; it[E.LEN] = 15f; it[E.POS] = 7f })
        for (s in listOf(0.5f, 1.4f, 2.2f, 3.2f, 3.9f)) out += "яйцо $s" to e { it[E.ON] = 1f; it[E.PAUSE] = 1f; it[E.LEN] = 12f; it[E.POS] = 12f; it[E.BEST] = 12f; it[E.ET] = s }
        return out
    }
}

object Routes {
    private fun prefs(context: Context) = context.getSharedPreferences("route", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** The longest way ever repeated. */
    fun best(context: Context) = prefs(context).getInt("best", 0)
    fun setBest(context: Context, value: Int) = prefs(context).edit().putInt("best", value).apply()

    /** A game lost at way length [len]: true when that calls Glitch (RouteHelp; the run starts again then). */
    fun mistake(context: Context, len: Int): Boolean {
        val run = RouteHelp.next(prefs(context).getInt("mistakes", 0), len)
        val calls = RouteHelp.calls(run)
        prefs(context).edit().putInt("mistakes", if (calls) 0 else run).apply()
        return calls
    }
    fun clearMistakes(context: Context) = prefs(context).edit().putInt("mistakes", 0).apply()
    /** The games lost in the document now on the widget [key] that are counted already (0 with every new document). */
    fun lostSeen(context: Context, key: String) = prefs(context).getInt("lostSeen_$key", 0)
    fun setLostSeen(context: Context, key: String, value: Int) = prefs(context).edit().putInt("lostSeen_$key", value).apply()

    /** The last tap on the game (ms): a minute without one ends Glitch's visit. */
    fun played(context: Context) = prefs(context).edit().putLong("playedAt", System.currentTimeMillis()).apply()

    private val main by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val IDLE_TOKEN = Any()
    /**
     * While Glitch is here: sends him home once nothing has been played for [RouteGuest.IDLE_MS] (the document shows him
     * flying off a little before). The app may be gone meanwhile; then the visits' alarm brings him back (Visits.SHORT).
     */
    fun watchIdle(context: Context) {
        val app = context.applicationContext
        main.removeCallbacksAndMessages(IDLE_TOKEN)
        fun since() = maxOf(prefs(app).getLong("playedAt", 0L), Visits.sinceMs(app))
        val wait = (since() + RouteGuest.IDLE_MS - System.currentTimeMillis()).coerceAtLeast(1_000L)
        main.postAtTime({
            if (Visits.at(app, Visits.ROUTE)) {
                if (System.currentTimeMillis() - since() >= RouteGuest.IDLE_MS) Visits.comeHome(app) else watchIdle(app)
            }
        }, IDLE_TOKEN, android.os.SystemClock.uptimeMillis() + wait)
    }

    /**
     * The game Glitch helped with, carried over into the next document of the widget [key] (its dice and the next way's
     * length), for a few seconds: he goes home right after the win, and his going sends the widget a new document.
     */
    fun carry(context: Context, key: String, seed: Float, len: Int) = prefs(context).edit()
        .putFloat("carrySeed_$key", seed).putInt("carryLen_$key", len).putLong("carryAt_$key", System.currentTimeMillis()).apply()
    fun takeCarry(context: Context, key: String): Pair<Float, Int>? {
        val p = prefs(context)
        val at = p.getLong("carryAt_$key", 0L)
        if (System.currentTimeMillis() - at > 20_000L) return null
        p.edit().remove("carryAt_$key").apply()
        return p.getFloat("carrySeed_$key", 1f) to p.getInt("carryLen_$key", 4)
    }
}
