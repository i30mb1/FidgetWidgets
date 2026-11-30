package n7.fidgetwidgets.route

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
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
 */
class RouteWidget : InkProvider(RouteDef)
class RouteSqWidget : InkProvider(RouteSqDef)

/** The same game on a 2×2 square. It shares the app's copy of the game. */
object RouteSqDef : InkDef("routesq", 260f, 260f, RouteSqWidget::class.java, 1400, 4560) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = RouteDef.build(context, profile, if (homeScreen) touchActionId() else null, RouteDef.SQUARE)
    override fun ink(context: Context) = RouteDef.inkFor(RouteDef.SQUARE)
    override fun env(context: Context, t: Float) = RouteDef.env(context, t)
    override fun moving(t: Float) = RouteDef.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = RouteDef.tapAt(context, x, y, RouteDef.SQUARE)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = RouteDef.tapWith(context, x, y, extra)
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

    private object E {
        const val T = 0; const val LEN = 1; const val BEST = 2; const val POS = 3
        const val ST = 4        // since the show of this round began
        const val ON = 5; const val FAILED = 6; const val FT = 7
        const val LASTC = 8     // the cell tapped last
        const val WANT = 9      // the cell that was wanted
        const val PAUSE = 10    // the round is done, the next has not begun
        const val ET = 11
        const val SHOWC = 12    // the cell the show is at
        const val TT = 13       // since the last tap on a cell
        const val SIZE = 14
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
    private const val SLOTS = 28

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
    fun inkFor(l: Lay) = draw(l)

    private fun draw(l: Lay): Ink = Ink().apply {
        val len = V(E.LEN); val pos = V(E.POS); val st = V(E.ST); val on = V(E.ON); val failed = V(E.FAILED); val ft = V(E.FT)
        val pause = V(E.PAUSE); val tt = V(E.TT)
        val egg = window(et, 0f, EGG_LEN)
        box(0f, 0f, l.w, 260f, 0f, BG)

        // the show: which step it is at, and whether its cell is lit now
        val s = (st - LEAD) / STEP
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

        // ---- what to do now, in words (the wide card has room for them)
        val idle = (1f - on) * (1f - failed)
        if (l.wide) {
            only(showing) { words("смотри", l.rx, 138f, 15f, RED, bold = true) }
            only(input * (1f - egg)) { words("повтори", l.rx, 138f, 15f, FG, bold = true) }
            only(pause * (1f - egg)) { words("верно", l.rx, 138f, 15f, FG, bold = true) }
            only(failed) { words("мимо", l.rx, 138f, 15f, RED, bold = true) }
            only(idle) { words("запомни путь", l.rx, 138f, 15f, FG, bold = true) }
            only(idle) { words("тап — старт", l.rx, 232f, 11f, HINT) }
            only(failed) { words("тап — заново", l.rx, 232f, 11f, HINT) }
            only(pause * (1f - egg)) { words("дальше длиннее", l.rx, 232f, 11f, HINT) }
            only(egg) { words("ПЕРЕГРЕВ", l.rx, 138f, 15f, RED, bold = true) }
        } else {
            only(idle) { words("тап — старт", 130f, 250f, 11f, HINT, anchor = 0f) }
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

    fun build(context: Context, profile: Profile, touch: Int?, l: Lay): ByteArray {
        val best = Routes.best(context).toFloat()
        // every document deals its own ways
        val seed0 = (testSeed ?: Random.nextInt(1, 900)).toFloat()
        return InkDoc.build(
            profile, l.w, 260f, if (l.wide) "Route" else "RouteSq", SLOTS, draw(l), BG, touch,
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
                    set(START, v(T1) * not(GAMEON) * step(since(FAIL_AT) - 0.8f))
                    set(SEED, (v(SEED) + v(START)) % 1000f)
                    set(GAMEON, cl(v(GAMEON) + v(START)) * not(BAD))
                    set(FAILED, cl(v(FAILED) + v(BAD)) * not(START))
                    set(LEN, rmin((v(LEN) + v(NEXT)) * not(START) + v(START) * FIRST_WAY.toFloat() + v(INIT) * FIRST_WAY.toFloat(), rf(MAX.toFloat())))
                    mark(ROUND_AT, cl(v(NEXT) + v(START)))
                    // ---- the show, then your turn
                    set(SHOWN, step(since(ROUND_AT) - v(LEN) * STEP - LEAD))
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
                    set(NEXT, v(PAUSE) * step(since(DONE_AT) - PAUSE_LEN) * v(EGGDONE) * not(NEXT))
                    set(BESTD, rmax(v(BESTD), v(RISE) * v(LEN)))
                    mark(EGG, v(RISE) * eq(v(LEN), EGG_WAY.toFloat()))
                    // ---- the cell the show is at
                    val sidx = d(rfloor((since(ROUND_AT) - LEAD) / STEP))
                    set(SHOWC, total((0 until MAX).chunked(5).map { part -> d(total(part.map { d(eq(sidx, it.toFloat()) * path[it]) })) }))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    arrayOf(clock, v(LEN), stored(androidx.compose.remote.creation.max(v(BESTD), rf(best))), v(POS), since(ROUND_AT), v(GAMEON), v(FAILED), since(FAIL_AT),
                        v(LASTC), v(EXP), v(PAUSE), since(EGG), v(SHOWC), since(TAP_AT))
                }
            },
            extra = intArrayOf(BESTD),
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

    private fun deal() { path[0] = dice.nextInt(9); for (j in 1 until MAX) path[j] = (path[j - 1] + 1 + dice.nextInt(8)) % 9 }
    private fun showEnds() = roundAt + LEAD + len * STEP

    private fun sync(now: Float) {
        if (on && pause && now - doneAt >= PAUSE_LEN && now - eggAt >= EGG_LEN) { len = minOf(len + 1, MAX); pos = 0; pause = false; roundAt = now }
    }

    override fun ink(context: Context) = draw(WIDE)
    override fun env(context: Context, t: Float): FloatArray {
        sync(t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.LEN] = len.toFloat(); it[E.BEST] = Routes.best(context).toFloat(); it[E.POS] = pos.toFloat(); it[E.ST] = t - roundAt
            it[E.ON] = if (on) 1f else 0f; it[E.FAILED] = if (failed) 1f else 0f; it[E.FT] = t - failAt; it[E.LASTC] = lastC.toFloat()
            it[E.WANT] = path[pos.coerceIn(0, MAX - 1)].toFloat(); it[E.PAUSE] = if (pause) 1f else 0f; it[E.ET] = t - eggAt
            it[E.SHOWC] = path[kotlin.math.floor((t - roundAt - LEAD) / STEP).toInt().coerceIn(0, MAX - 1)].toFloat(); it[E.TT] = t - tapAt
        }
    }
    public override fun moving(t: Float) = (on && (t < showEnds() + 0.2f || pause)) || t - tapAt < 0.4f || t - failAt < 1.5f || t - eggAt < EGG_LEN

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, WIDE)

    /** Older phones: the nine cells, each a full pitch, over the whole card (a tap anywhere starts a game). */
    fun zonesFor(l: Lay): List<n7.fidgetwidgets.ink.TapZone> = listOf(n7.fidgetwidgets.ink.TapZone.whole(l.w, 260f)) +
        (0 until 9).map { n7.fidgetwidgets.ink.TapZone(l.cx(it) - l.pitch / 2f, l.cy(it) - l.pitch / 2f, l.pitch, l.pitch) }
    override fun tapZones(context: Context) = zonesFor(WIDE)

    fun tapAt(context: Context, x: Float, y: Float, l: Lay) {
        val now = now()
        val haptics = Routes.haptics(context)
        sync(now)
        if (!on) {
            if (now - failAt < 0.8f) return
            deal(); len = FIRST_WAY; pos = 0; on = true; failed = false; pause = false; roundAt = now
            if (haptics) InkWidgets.click(context, 120)
            return
        }
        if (pause || now < showEnds()) return
        val cell = (0 until 9).firstOrNull { kotlin.math.abs(x - l.cx(it)) < l.pitch / 2f && kotlin.math.abs(y - l.cy(it)) < l.pitch / 2f } ?: return
        lastC = cell; tapAt = now
        if (cell == path[pos]) {
            pos++
            if (haptics) InkWidgets.click(context, 150)
            if (pos >= len) {
                pause = true; doneAt = now
                if (len > Routes.best(context)) Routes.setBest(context, len)
                if (len == EGG_WAY) { eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 900L, 60), Triple(0.9f, 60L, 255), Triple(3.6f, 40L, 200))) }
            }
        } else {
            on = false; failed = true; failAt = now
            if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 255), Triple(0.12f, 40L, 255)))
        }
    }

    /** From the home screen: the document plays by itself and sends along the best way done in it. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val best = extra.getOrElse(0) { 0f }.toInt()
        if (best > Routes.best(context)) Routes.setBest(context, best)
        if (Routes.haptics(context)) InkWidgets.click(context, 150)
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
}
