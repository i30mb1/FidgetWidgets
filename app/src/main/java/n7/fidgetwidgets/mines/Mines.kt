package n7.fidgetwidgets.mines

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.TapZone
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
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
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.ghostSay
import kotlin.random.Random

/**
 * Minesweeper without flags (the owner's choice of 29.11.2026: variant B, the dots look, after a
 * mock-up). A tap opens a cell, empty regions open by themselves, the game is won when every cell
 * without a mine is open. The first cell is always safe (and so are its neighbours). 4×2: a 7×5
 * field with six mines; 2×2: 5×5 with four. Easter egg: three wins in a row: the mines come up out
 * of the field at the viewer, are defused one by one and crumble into dots.
 *
 * The whole game is in the document's memory. A document cannot shuffle, so the mines are dealt by
 * the app: each document carries eight layouts with an empty 3×3 spot in the middle; a game picks one
 * by the dice, maybe mirrors it, and slides it (round the edges) so the empty spot lands under the
 * first tap. A new game does not send a new document (that would wipe the memory and lose a tap);
 * the wins in a row and the best time ride along with every tap, so a new document carries them on.
 */
class MinesWidget : InkProvider(MinesDef)
class MinesSqWidget : InkProvider(MinesSqDef)

/** The 2×2 size: a smaller field. It has its own game in the app's copy. */
object MinesSqDef : InkDef("minessq", 260f, 260f, MinesSqWidget::class.java, 1440, 4580) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = MinesDef.build(context, profile, if (homeScreen) touchActionId() else null, MinesDef.SQUARE)
    override fun ink(context: Context) = MinesDef.inkFor(MinesDef.SQUARE, context)
    override fun env(context: Context, t: Float) = MinesDef.envFor(context, t, MinesDef.SQUARE)
    override fun moving(t: Float) = MinesDef.movingFor(t, MinesDef.SQUARE)
    override fun tap(context: Context, x: Float, y: Float) = MinesDef.tapAt(context, x, y, MinesDef.SQUARE)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = MinesDef.tapFrom(context, extra, MinesDef.SQUARE)
    override fun samples(context: Context) = MinesDef.samplesFor(MinesDef.SQUARE)
    override fun tapZones(context: Context) = MinesDef.zonesFor(MinesDef.SQUARE)
}

object MinesDef : InkDef("mines", 520f, 260f, MinesWidget::class.java, 1420, 4570) {
    const val EGG_LEN = 4.4f
    private const val EGG_WINS = 3
    /** How many layouts a document carries. */
    private const val VARIANTS = 8
    private const val MAXN = 35
    private const val MAXM = 6

    private const val BG = 0xFF0B0B0C.toInt()
    private const val SEAT = 0xFF17191C.toInt()
    private const val OPENED = 0xFF101113.toInt()
    private const val FG = 0xFFF1EFE9.toInt()
    private const val DIM = 0xFF8E8C86.toInt()
    private const val FAINT = 0xFF3A3D43.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val HINT = 0xFF6B6A66.toInt()

    class Lay(val wide: Boolean) {
        val w = if (wide) 520f else 260f
        val cols = if (wide) 7 else 5
        val rows = 5
        val n = cols * rows
        val mines = if (wide) 6 else 4
        val size = 38f
        val pitch = 42f
        val bx = if (wide) 22f else 27f
        val by = if (wide) 27f else 40f
        val rx = 332f
        /** The middle of the empty spot every layout has. */
        val zx = cols / 2
        val zy = rows / 2
        fun x(i: Int) = bx + (i % cols) * pitch
        fun y(i: Int) = by + (i / cols) * pitch
        fun cx(i: Int) = x(i) + size / 2f
        fun cy(i: Int) = y(i) + size / 2f
        fun around(i: Int): List<Int> {
            val x = i % cols; val y = i / cols
            return (-1..1).flatMap { dy -> (-1..1).map { dx -> x + dx to y + dy } }.filter { (a, b) -> (a != x || b != y) && a in 0 until cols && b in 0 until rows }.map { (a, b) -> b * cols + a }
        }
        val key get() = if (wide) "wide" else "sq"
    }
    val WIDE = Lay(true)
    val SQUARE = Lay(false)

    private val DIGITS = listOf("01110 10001 10001 10001 10001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00010 00100 01000 11111", "01110 10001 00001 00110 00001 10001 01110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "01110 10000 11110 10001 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00001 01110")

    /** What a cell shows: 0 closed; 1 open and empty, 2.. open with a number (2 is "1"); a mine shown after a loss, the one that blew, a mine left untouched by the winner. */
    private const val SHOWN_MINE = 20f
    private const val BLOWN = 21f
    private const val SPARED = 22f

    private object E {
        const val T = 0
        const val TIME = 1      // seconds of this game
        const val LEFT = 2      // safe cells still closed
        const val BEST = 3
        const val STATE = 4     // 0 waits for the first tap, 1 on, 2 lost, 3 won
        const val ET = 5
        const val OT = 6        // since the game ended
        const val CODE = 7      // MAXN: what each cell shows
        const val MINES = CODE + MAXN   // MAXM: the cell of each mine (for the egg: they come up in turns by their number)
        const val SIZE = MINES + MAXM
    }
    private val t = V(E.T)
    private val et = V(E.ET)

    // ---- memory
    // Only what has to be remembered lives here. The player works the whole memory through once for every number in it
    // (ParticlesLoop.paint), so the cost grows as the square of their count: with nine numbers a cell a frame took 300 ms.
    // Everything that follows from the memory (where the mines are, the numbers, the sums) is a plain formula before the loop.
    private const val INIT = FIRST
    private const val GAME = FIRST + 1
    private const val STARTED = FIRST + 2
    private const val FC = FIRST + 3          // the first cell of the game
    private const val START_AT = FIRST + 4
    private const val WIN = FIRST + 5
    private const val LOSE = FIRST + 6
    private const val OVER = FIRST + 7
    private const val WAS = FIRST + 8
    private const val ENDED = FIRST + 9
    private const val END_AT = FIRST + 10
    private const val CANNEW = FIRST + 11
    private const val NEWG = FIRST + 12
    private const val ROW = FIRST + 13
    private const val EGG = FIRST + 14
    private const val EGGDONE = FIRST + 15
    private const val BESTD = FIRST + 16
    private const val TOOK = FIRST + 17       // the seconds the game took, kept at its end
    private const val W1 = FIRST + 18         // the win, one and two frames on
    private const val W2 = FIRST + 19
    private const val CAND = FIRST + 20       // the best time if this win counts
    // which cells are open, a bit per cell: 23 cells to a number (a float holds whole numbers exactly up to 2^24). A slot per
    // cell (35 of them) made the memory too heavy for the home screen (30.11.2026: CLAUDE.md, "ячеек памяти — как можно меньше").
    private const val MASK = FIRST + 21       // MASKS numbers
    private const val BITS = 23
    private const val MASKS = (MAXN + BITS - 1) / BITS
    private const val SLOTS = (MASK - FIRST) + MASKS

    private fun same(x: X, n: Int): X = 1f - step(abs(x - n.toFloat()) - 0.5f)
    private fun Ink.dots(pattern: String, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
        pattern.split(" ").forEachIndexed { j, row -> row.forEachIndexed { i, ch -> if (ch == '1') circle(x + i * pitch, y + j * pitch, r, color) } }
    }
    /** A number in dot digits ([places] of them, with leading noughts), its top-left dot at ([x], [y]). */
    private fun Ink.dotNumber(value: X, places: Int, x: Float, y: Float, pitch: Float, color: Int) {
        for (place in 0 until places) {
            var div = 1f; repeat(places - 1 - place) { div *= 10f }
            val digit = floor(value / div) % 10f
            for (n in 0..9) pick(digit, n) { dots(DIGITS[n], x + place * pitch * 6.2f, y, pitch, pitch * 0.38f, color) }
        }
    }
    private fun Ink.mine(x: Float, y: Float, color: Int) {
        circle(x, y, 5f, color)
        for (n in 0 until 8) { val a = n * 0.7854f; circle(x + kotlin.math.cos(a) * 10.5f, y + kotlin.math.sin(a) * 10.5f, 1.8f, color) }
    }

    // =========================================================================================== the drawing
    fun inkFor(l: Lay, context: Context? = null) = draw(l, context)

    private fun draw(l: Lay, context: Context? = null): Ink = Ink().apply {
        val state = V(E.STATE); val ot = V(E.OT)
        val lost = same(state, 2); val won = same(state, 3); val idle = same(state, 0)
        val egg = window(et, 0f, EGG_LEN)
        box(0f, 0f, l.w, 260f, 0f, BG)

        // ---- the field (it jolts when a mine blows). What a cell shows is chosen by its number itself: no formula for each cell
        // (with one for every cell and every state the document had 28 000 formulas and the player gave up on them)
        val blast = window(ot, 0f, 0.5f)
        val blastR = ot * 150f + 10f
        val calm = 1f - egg
        at(sin(ot * 60f) * 4f * lost * window(ot, 0f, 0.35f), sin(ot * 47f) * 3f * lost * window(ot, 0f, 0.35f)) {
            for (i in 0 until l.n) {
                val code = V(E.CODE + i)
                val x = l.x(i); val y = l.y(i)
                box(x, y, l.size, l.size, l.size * 0.2f, SEAT)
                pick(code, 0) { circle(l.cx(i), l.cy(i), 1.8f, FAINT) }
                for (n in 0..6) pick(code, n + 1) {
                    box(x, y, l.size, l.size, l.size * 0.2f, OPENED)
                    if (n > 0) dots(DIGITS[n], l.cx(i) - 6f, l.cy(i) - 9f, 3f, 1.15f, if (n == 1) FG else if (n == 2) DIM else RED)
                }
                pick(code, SHOWN_MINE.toInt()) { mine(l.cx(i), l.cy(i), RED) }
                pick(code, BLOWN.toInt()) {
                    box(x, y, l.size, l.size, l.size * 0.2f, RED); mine(l.cx(i), l.cy(i), BG)
                    // the blast: a ring runs out
                    only(blast) { at(l.cx(i), l.cy(i)) { ring(k(0f), k(0f), blastR, 3f, RED) } }
                }
                // a mine the winner left alone: a dotted ring; in the egg it comes up instead
                pick(code, SPARED.toInt()) { only(calm) { for (n in 0 until 10) { val a = n * 0.6283f; circle(l.cx(i) + kotlin.math.cos(a) * 11f, l.cy(i) + kotlin.math.sin(a) * 11f, 1.3f, FG) } } }
            }
        }

        // ---- the numbers: the seconds, what is left to open, the best time
        val time = V(E.TIME)
        if (l.wide) {
            only(1f - lost) { dotNumber(time, 3, l.rx, 34f, 5f, FG) }
            only(lost) { dotNumber(time, 3, l.rx, 34f, 5f, RED) }
            words("секунды", l.rx, 86f, 11f, DIM)
            box(l.rx, 100f, 168f, 1f, 0f, 0xFF222428.toInt())
            dotNumber(V(E.LEFT), 2, l.rx, 118f, 3f, DIM); words("осталось", l.rx + 44f, 138f, 11f, DIM)
            dotNumber(V(E.BEST), 3, l.rx, 158f, 3f, DIM); words("рекорд", l.rx + 62f, 178f, 11f, DIM)
            only(idle) { words("тапни любую клетку", l.rx, 232f, 11f, HINT) }
            only(lost) { words("бум", l.rx, 214f, 15f, RED, bold = true) }
            only(won * (1f - egg)) { words("чисто", l.rx, 214f, 15f, FG, bold = true) }
            only(egg) { words("РАЗМИНИРОВАНО", l.rx, 214f, 15f, FG, bold = true) }
            only((lost + won) * (1f - egg) * step(ot - 0.8f)) { words("тап — новое поле", l.rx, 236f, 11f, HINT) }
        } else {
            only(1f - lost) { dotNumber(time, 3, 27f, 10f, 3f, FG) }
            only(lost) { dotNumber(time, 3, 27f, 10f, 3f, RED) }
            // when the game is over the count of cells left means nothing: the way to a new field takes its place
            only(1f - lost - won) { dotNumber(V(E.LEFT), 2, 198f, 10f, 3f, DIM); words("осталось", 192f, 30f, 10f, DIM, anchor = 1f) }
            only(lost) { words("бум", 92f, 29f, 15f, RED, bold = true) }
            only(won) { words("чисто", 92f, 29f, 15f, FG, bold = true) }
            only((lost + won) * (1f - egg) * step(ot - 0.8f)) { words("тап — новое поле", 233f, 29f, 10f, HINT, anchor = 1f) }
        }

        // ---- the egg: the spared mines come up at the viewer in three even turns (by the mine's number, two at a time on the
        // wide field), each is defused (a white flash) and crumbles into dots that fall. One set of formulas for each turn.
        only(egg) {
            for (turn in 0 until 3) {
                val u = et - 0.5f - turn * 0.55f
                val started = step(u)
                val rise = smooth(u / 0.7f)
                val gone = step(u - 1.1f)
                val whole = 1f - gone
                val r = rise * 15f + 5f
                val sx = sin(u * 9f) * 2f * rise
                val sy = rise * -16f
                val f = (u - 1.1f) / 0.35f
                val flash = window(f, 0f, 1f)
                val flashR = f * 34f + 12f
                val flashDot = (1f - f) * 20f
                val fall = u - 1.1f
                val falling = gone * step(2f - fall)
                val bits = (0 until 6).map { n -> val a = n * 1.05f + turn; Triple(fall * (kotlin.math.cos(a) * 46f), fall * (kotlin.math.sin(a) * 30f) + fall * fall * 90f - 16f, (1f - fall / 2f) * 3.2f) }
                for (mk in 0 until l.mines) if (mk % 3 == turn) {
                    val cell = V(E.MINES + mk)
                    val row = floor((cell + 0.5f) * (1f / l.cols))
                    val col = cell - row * l.cols.toFloat()
                    at(col * l.pitch + (l.bx + l.size / 2f), row * l.pitch + (l.by + l.size / 2f)) {
                        only(started * whole) {
                            circle(sx + r * 0.2f, sy + r * 0.25f, r, 0xFF4A0F12.toInt())
                            circle(sx, sy, r, RED)
                            circle(sx - r * 0.25f, sy - r * 0.28f, r * 0.5f, 0xFFFF8A8E.toInt())
                            circle(sx - r * 0.38f, sy - r * 0.42f, r * 0.16f, 0xFFFFFFFF.toInt())
                        }
                        only(flash) { ring(sx, sy, flashR, 3f, FG); circle(sx, sy, flashDot, FG) }
                        only(falling) { bits.forEachIndexed { n, (bx, by, br) -> circle(bx, by, br, if (n % 3 == 0) RED else FG) } }
                    }
                }
            }
        }

        // ---- Glitch visiting (ghost/Visits.kt): he drifts over the field; once a game, a second after the first tap, he
        // hangs over a mine and is scared into lines ("тут мина!"): the one hint. "ой!" on a loss, a hop and "ура!" on a win.
        val v = n7.fidgetwidgets.ghost.Visits
        if (context != null && v.at(context, v.MINES, if (l.wide) MinesWidget::class.java else MinesSqWidget::class.java)) {
            val s = if (l.wide) 0.3f else 0.27f
            val gh = 2.95f * 52f * s
            val time = V(E.TIME)
            val on = same(state, 1)
            // drifting over the field
            val wx = sin(t * 0.37f) * 0.5f + 0.5f
            val wy = sin(t * 0.53f + 1f) * 0.5f + 0.5f
            // (below the top row, so his bubble stays on the card)
            val fx = k(l.bx + l.size / 2f) + wx * ((l.cols - 1) * l.pitch)
            val fy = k(l.by + l.size / 2f + l.pitch) + wy * ((l.rows - 2) * l.pitch)
            // the hint: over the first mine, for a moment early in the game
            val m0 = V(E.MINES)
            val mcol = m0 % l.cols.toFloat()
            val mx = k(l.bx + l.size / 2f) + mcol * l.pitch
            val my = k(l.by + l.size / 2f) + floor(m0 / l.cols.toFloat()) * l.pitch
            // he hangs beside the mine (to its right, or left at the last column), level with it
            val side = 1f - step(mcol - (l.cols - 1.5f)) * 2f
            val hint = on * window(time, 1f, 3.2f)
            val go = smooth((time - 1f) / 0.5f) * (1f - smooth((time - 2.8f) / 0.4f)) * on
            val gx = fx + (mx + side * (l.pitch * 0.9f) - fx) * go
            val gy = fy + (my - fy) * go
            val hop = won * (sin(t * 9f) * -6f - 6f)
            miniGhost(context, gx, gy - gh * 0.55f + sin(t * 2f) * 2f + hop, s, t, hint * (1f - smooth((time - 1.4f) / 1.2f)) * 0.8f + lost * (1f - smooth(ot / 0.8f)) * 0.7f)
            only(hint) { box(mx - l.size / 2f, my - l.size / 2f, k(l.size), k(l.size), l.size * 0.2f, 0x66B03DFF) }
            at(gx - 6f, gy - gh * 0.55f - 16f + hop) {
                only(hint) { ghostSay("тут мина!") }
                only(lost * step(2.5f - ot)) { ghostSay("ой!") }
                only(won) { ghostSay("ура!") }
            }
        }
    }

    // =========================================================================================== the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = build(context, profile, if (homeScreen) touchActionId() else null, WIDE)

    /** A layout: [l].mines different cells, none in the 3×3 spot in the middle. */
    private fun layout(l: Lay, dice: Random): List<Int> =
        (0 until l.n).filter { kotlin.math.abs(it % l.cols - l.zx) > 1 || kotlin.math.abs(it / l.cols - l.zy) > 1 }.shuffled(dice).take(l.mines)

    /** Debug self-check (DocSim): the same mines every time. */
    @Volatile internal var testSeed: Long? = null
    internal const val WIN_SLOT = FIRST + 5
    internal const val LOSE_SLOT = FIRST + 6
    /** Debug self-check (DocSim): which cells are open, read from the memory ([read] gives a slot's value). */
    internal fun opened(read: (Int) -> Float, l: Lay): List<Boolean> = List(l.n) { (read(MASK + it / BITS).toInt() shr (it % BITS)) and 1 == 1 }

    fun build(context: Context, profile: Profile, touch: Int?, l: Lay): ByteArray {
        val best = Mines.best(context, l.key).toFloat()
        val row0 = Mines.row(context, l.key).coerceIn(0, EGG_WINS - 1).toFloat()
        val dice = Random(testSeed ?: System.nanoTime())
        val layouts = List(VARIANTS) { layout(l, dice) }
        val seed0 = dice.nextInt(1, 900).toFloat()
        val n = l.n; val m = l.mines; val cols = l.cols.toFloat(); val rows = l.rows.toFloat()
        // formulas worked out before the memory's turn, from the memory as the last frame left it; the drawing reads some of them too
        var mineAt: List<RFloat> = emptyList()
        var mineCells: List<RFloat> = emptyList()
        var numAt: List<RFloat> = emptyList()
        var openSum: RFloat? = null
        var openAt: List<RFloat> = emptyList()
        var startedBefore: RFloat? = null
        return InkDoc.build(
            profile.withEncodedImages(), l.w, 260f, if (l.wide) "Mines" else "MinesSq", SLOTS, draw(l, context), BG, touch,
            update = {
                with(c) {
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun rabs(x: RFloat) = androidx.compose.remote.creation.abs(x)
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun cl(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x)
                    fun not(slot: Int) = v(slot) * -1f + 1f
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    /** A formula of its own, worked out once a frame before the memory. */
                    fun st(x: RFloat): RFloat = rf(x.toFloat())
                    fun sumOf(xs: List<RFloat>): RFloat { var a = xs[0]; for (k in 1 until xs.size) a = a + xs[k]; return a }
                    set(INIT, eq(v(WARM), 2f))
                    // each cell's "open" taken out of its number
                    val opened0 = List(n) { i -> st(androidx.compose.remote.creation.floor(v(MASK + i / BITS) / (1 shl (i % BITS)).toFloat()) % 2f) }
                    openAt = opened0

                    // ---- the tap: which cell
                    val col = st(rfloor((v(InkDoc.TAPX) - (l.bx + l.size / 2f - l.pitch / 2f)) / l.pitch))
                    val row = st(rfloor((v(InkDoc.TAPY) - (l.by + l.size / 2f - l.pitch / 2f)) / l.pitch))
                    val inCols = st(step(col + 0.5f) * step(col * -1f + (cols - 0.5f)))
                    val inside = st(inCols * step(row + 0.5f) * step(row * -1f + (rows - 0.5f)))
                    val hit = st(v(T1) * inside * not(OVER) * not(WIN) * not(LOSE))
                    val tc = st(row * cols + col)
                    val first = st(hit * not(STARTED))
                    val started = st(v(STARTED))
                    startedBefore = started
                    set(STARTED, cl(v(STARTED) + hit) * not(NEWG))
                    set(FC, v(FC) + first * (tc - v(FC)))
                    mark(START_AT, first)

                    // ---- the mines: a layout by the dice, mirrored or not, slid so that its empty spot is under the first tap
                    val seed = st(v(GAME) + seed0)
                    val variant = st(rfloor(rand(seed, 1.7f) * (VARIANTS - 0.001f)))
                    val mirX = st(step(rand(seed, 4.1f) - 0.5f))
                    val mirY = st(step(rand(seed, 7.3f) - 0.5f))
                    val pick = List(VARIANTS) { st(eq(variant, it.toFloat())) }
                    val ox = st(v(FC) % cols)
                    val oy = st(rfloor(v(FC) / cols))
                    val mineCell = List(m) { k ->
                        val bx = st(sumOf(pick.mapIndexed { j, pk -> pk * (layouts[j][k] % l.cols).toFloat() }))
                        val by = st(sumOf(pick.mapIndexed { j, pk -> pk * (layouts[j][k] / l.cols).toFloat() }))
                        val x = st((bx + mirX * (bx * -2f + (cols - 1f)) + ox + (cols - l.zx)) % cols)
                        val y = st((by + mirY * (by * -2f + (rows - 1f)) + oy + (rows - l.zy)) % rows)
                        st(y * cols + x)
                    }
                    // the tap went into a mine (never on the first tap: the mines are not laid yet)
                    val blow = st(hit * started * cl(sumOf(mineCell.map { st(eq(it - tc, 0f)) })))

                    // ---- every cell: is a mine here, how many around; an open empty cell opens its neighbours (a ring a frame)
                    val mine = List(n) { i ->
                        var far = rabs(mineCell[0] - i.toFloat())
                        for (k in 1 until m) far = far * rabs(mineCell[k] - i.toFloat())
                        val f = st(far)
                        st(cl(f) * -1f + 1f)
                    }
                    val num = List(n) { i -> st(sumOf(l.around(i).map { mine[it] })) }
                    val empty = List(n) { i -> st(opened0[i] * eq(num[i], 0f) * (mine[i] * -1f + 1f)) }
                    val go = st(started * not(LOSE))
                    val keep = st(not(NEWG))
                    val now = List(n) { i ->
                        val flood = st(cl(sumOf(l.around(i).map { empty[it] })))
                        st(cl(opened0[i] + hit * st(eq(tc, i.toFloat())) + flood * go) * keep)
                    }
                    // packed back, a few cells to a formula (32 items at most each)
                    for (k in 0 until MASKS) {
                        val mine0 = (k * BITS until minOf(n, (k + 1) * BITS)).toList()
                        if (mine0.isEmpty()) { set(MASK + k, rf(0f)); continue }
                        set(MASK + k, sumOf(mine0.chunked(6).map { part -> st(sumOf(part.map { now[it] * (1 shl (it % BITS)).toFloat() })) }))
                    }
                    mineAt = mine; numAt = num; mineCells = mineCell

                    // ---- how it stands, how it ends
                    val opened = st(sumOf((0 until n).chunked(12).map { part -> st(sumOf(part.map { opened0[it] })) }))
                    openSum = opened
                    set(LOSE, cl(v(LOSE) + blow) * keep)
                    set(WIN, started * eq(opened, (n - m).toFloat()) * not(LOSE))
                    set(OVER, cl(v(WIN) + v(LOSE)))
                    set(ENDED, v(OVER) * not(WAS)); set(WAS, v(OVER))
                    mark(END_AT, v(ENDED))
                    set(TOOK, v(TOOK) + v(ENDED) * (rmin(since(START_AT), rf(999f)) - v(TOOK)))
                    // the best time (0: none yet)
                    set(W1, v(ENDED) * v(WIN)); set(W2, v(W1))      // the win, one and two frames on: by then the time it took is known
                    set(CAND, rmin(v(BESTD) + eq(v(BESTD), 0f) * 9999f, androidx.compose.remote.creation.max(rfloor(v(TOOK)), rf(1f))))   // at least a second: 0 means "no record yet"
                    set(BESTD, v(BESTD) + v(INIT) * best + v(W2) * (v(CAND) - v(BESTD)))
                    // three wins in a row: the egg, and the count starts again (a new document starts from the app's count)
                    val eggNow = st(v(ENDED) * v(WIN) * eq(v(ROW), EGG_WINS - 1f))
                    set(ROW, (v(ROW) + v(ENDED) * v(WIN)) * (v(ENDED) * v(LOSE) * -1f + 1f) * (eggNow * -1f + 1f) + v(INIT) * row0)
                    mark(EGG, eggNow)
                    set(EGGDONE, step(since(EGG) - EGG_LEN))
                    // a tap after the end: a new field
                    set(CANNEW, v(OVER) * step(since(END_AT) - 0.8f) * v(EGGDONE))
                    set(NEWG, v(T1) * v(CANNEW))
                    set(GAME, (v(GAME) + v(NEWG)) % 1000f)
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val running = stored(v(STARTED) * (v(OVER) * -1f + 1f))
                    arrayOf(clock,
                        stored(androidx.compose.remote.creation.floor(androidx.compose.remote.creation.min(running * since(START_AT) + v(OVER) * v(TOOK), rf(999f)))),
                        stored(openSum!! * -1f + (n - m).toFloat() + v(LOSE)),
                        v(BESTD),
                        stored(v(STARTED) * (v(OVER) * -1f + 1f) + v(LOSE) * 2f + v(WIN) * 3f),
                        since(EGG), since(END_AT)) + Array(MAXN) { i ->
                            if (i >= n) rf(0f) else {
                                // on the frame of the first tap the mines are still where the last game left them: the cell shows open and empty for that frame
                                val isMine = stored(mineAt[i] * startedBefore!!)
                                stored(openAt[i] * (isMine * -1f + 1f) * (numAt[i] * startedBefore!! + 1f) + isMine * (v(LOSE) * (openAt[i] + SHOWN_MINE) + v(WIN) * SPARED))
                            }
                        } + Array(MAXM) { k -> if (k < m) mineCells[k] else rf(0f) }
                }
            },
            // the best, the wins in a row, and how the game stands (for Glitch's visits)
            extra = intArrayOf(BESTD, ROW, WIN_SLOT, LOSE_SLOT, GAME), fps = 30,
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private class Game(val l: Lay) {
        val mine = BooleanArray(l.n)
        val open = BooleanArray(l.n)
        var started = false
        var state = 0
        var startAt = 0f
        var endAt = -100f
        var took = 0f
        var row = 0
        var eggAt = -100f
        fun num(i: Int) = l.around(i).count { mine[it] }
        fun reset() { mine.fill(false); open.fill(false); started = false; state = 0 }
        fun flood(i: Int) {
            val todo = ArrayDeque(listOf(i))
            while (todo.isNotEmpty()) {
                val c = todo.removeFirst()
                if (open[c]) continue
                open[c] = true
                if (!mine[c] && num(c) == 0) todo += l.around(c).filter { !open[it] }
            }
        }
    }
    private val games = mapOf(true to Game(WIDE), false to Game(SQUARE))
    private val dice = Random(System.nanoTime())

    override fun ink(context: Context) = draw(WIDE, context)
    override fun env(context: Context, t: Float) = envFor(context, t, WIDE)
    fun envFor(context: Context, t: Float, l: Lay): FloatArray {
        val g = games.getValue(l.wide)
        return FloatArray(E.SIZE).also {
            it[E.T] = t
            it[E.TIME] = kotlin.math.floor(if (g.state == 1) t - g.startAt else if (g.state >= 2) g.took else 0f).coerceAtMost(999f)
            it[E.LEFT] = (l.n - l.mines - (0 until l.n).count { c -> g.open[c] && !g.mine[c] }).toFloat()
            it[E.BEST] = Mines.best(context, l.key).toFloat(); it[E.STATE] = g.state.toFloat(); it[E.ET] = t - g.eggAt; it[E.OT] = t - g.endAt
            (0 until l.n).filter { c -> g.mine[c] }.forEachIndexed { k, c -> it[E.MINES + k] = c.toFloat() }
            for (i in 0 until l.n) it[E.CODE + i] = when {
                g.mine[i] && g.state == 2 -> if (g.open[i]) BLOWN else SHOWN_MINE
                g.mine[i] && g.state == 3 -> SPARED
                g.open[i] -> 1f + g.num(i)
                else -> 0f
            }
        }
    }
    public override fun moving(t: Float) = movingFor(t, WIDE)
    fun movingFor(t: Float, l: Lay) = games.getValue(l.wide).let { it.state == 1 || t - it.endAt < 1f || t - it.eggAt < EGG_LEN }

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, WIDE)

    /** Older phones: every cell of the field, each a full pitch (no gaps), over the whole card (after a game: a tap anywhere is a new field). */
    fun zonesFor(l: Lay): List<TapZone> = listOf(TapZone.whole(l.w, 260f)) +
        (0 until l.n).map { TapZone(l.cx(it) - l.pitch / 2f, l.cy(it) - l.pitch / 2f, l.pitch, l.pitch) }
    override fun tapZones(context: Context) = zonesFor(WIDE)

    fun tapAt(context: Context, x: Float, y: Float, l: Lay) {
        val now = now()
        val g = games.getValue(l.wide)
        val haptics = Mines.haptics(context)
        if (g.state >= 2) { if (now - g.endAt < 0.8f || now - g.eggAt < EGG_LEN) return; g.reset(); if (haptics) InkWidgets.click(context, 100); return }
        val cell = (0 until l.n).firstOrNull { kotlin.math.abs(x - l.cx(it)) < l.pitch / 2f && kotlin.math.abs(y - l.cy(it)) < l.pitch / 2f } ?: return
        if (g.open[cell]) return
        if (!g.started) {
            // the mines go anywhere but under the first tap and next to it
            val free = (0 until l.n).filter { it != cell && it !in l.around(cell) }.shuffled(dice).take(l.mines)
            for (i in free) g.mine[i] = true
            g.started = true; g.state = 1; g.startAt = now
        }
        if (g.mine[cell]) {
            g.open[cell] = true; g.state = 2; g.endAt = now; g.took = now - g.startAt; g.row = 0
            if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 60L, 255), Triple(0.1f, 120L, 160)))
            return
        }
        g.flood(cell)
        if (haptics) InkWidgets.click(context, 150)
        if ((0 until l.n).all { g.open[it] || g.mine[it] }) {
            g.state = 3; g.endAt = now; g.took = now - g.startAt; g.row++
            val secs = g.took.toInt().coerceAtLeast(1)
            val best = Mines.best(context, l.key)
            if (best == 0 || secs < best) Mines.setBest(context, l.key, secs)
            if (g.row == EGG_WINS) { g.row = 0; g.eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0.5f, 30L, 120), Triple(1.6f, 40L, 255), Triple(2.4f, 40L, 255))) }
        }
    }

    /** From the home screen: the document plays by itself and sends along its best time and its wins in a row (kept for the next document). */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = tapFrom(context, extra, WIDE)

    fun tapFrom(context: Context, extra: FloatArray, l: Lay) {
        val best = extra.getOrElse(0) { 0f }.toInt()
        val had = Mines.best(context, l.key)
        if (best > 0 && (had == 0 || best < had)) Mines.setBest(context, l.key, best)
        extra.getOrNull(1)?.let { Mines.setRow(context, l.key, kotlin.math.round(it).toInt()) }
        if (Mines.haptics(context)) InkWidgets.click(context, 150)
        // Glitch's visits (ghost/Visits.kt): two blasts in a row bring him; a cleared field sends him home
        if (extra.size >= 5) {
            val v = n7.fidgetwidgets.ghost.Visits
            val won = extra[2] > 0.5f; val lost = extra[3] > 0.5f
            v.touch(context, v.MINES)
            if (won || lost) {
                val run = v.result(context, extra[4].toInt(), lost, v.MINES)
                if (v.at(context, v.MINES)) { if (won) v.comeHomeLater(context, 1500L) }
                else if (run >= 2) v.want(context, v.MINES)
            }
        }
    }

    override fun samples(context: Context) = samplesFor(WIDE)
    fun samplesFor(l: Lay): List<Pair<String, FloatArray>> {
        fun e(field: List<String>, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.ET] = 100f; it[E.OT] = 100f; it[E.BEST] = 41f
            field.forEachIndexed { r, row -> row.take(l.cols).forEachIndexed { c, ch ->
                it[E.CODE + r * l.cols + c] = when (ch) { '#' -> 0f; '.' -> 1f; '*' -> SHOWN_MINE; 'X' -> BLOWN; 'o' -> SPARED; else -> 1f + (ch - '0') }
            } }
            var k = 0
            field.forEachIndexed { r, row -> row.take(l.cols).forEachIndexed { c, ch -> if (ch in "*Xo" && k < MAXM) it[E.MINES + k++] = (r * l.cols + c).toFloat() } }
            body(it)
        }
        val start = List(5) { "#######" }
        val mid = if (l.wide) listOf("..1####", "..12###", "...1###", "111122#", "#######") else listOf("..1##", "..12#", "...1#", "1111#", "#####")
        val boom = if (l.wide) listOf("..1*###", "..12#*#", "...1X##", "111122#", "#*##*#*") else listOf("..1*#", "..12#", "...1X", "1111#", "#*#*#")
        val won = if (l.wide) listOf("..1o211", "..12o2o", "...1122", "1111221", "1o11o2o") else listOf("..1o1", "..122", "...1o", "11111", "1o11o")
        val out = arrayListOf("начало" to e(start) { it[E.LEFT] = (l.n - l.mines).toFloat() }, "игра" to e(mid) { it[E.STATE] = 1f; it[E.TIME] = 17f; it[E.LEFT] = 12f },
            "взрыв 0.2" to e(boom) { it[E.STATE] = 2f; it[E.TIME] = 23f; it[E.LEFT] = 9f; it[E.OT] = 0.2f }, "взрыв" to e(boom) { it[E.STATE] = 2f; it[E.TIME] = 23f; it[E.LEFT] = 9f },
            "победа" to e(won) { it[E.STATE] = 3f; it[E.TIME] = 38f; it[E.BEST] = 38f },
            // (with Glitch visiting: his hint over the first mine, a second into the game)
            "подсказка" to e(mid) { it[E.STATE] = 1f; it[E.TIME] = 2.0f; it[E.LEFT] = 12f; it[E.MINES] = 11f })
        for (s in listOf(0.9f, 1.6f, 2.2f, 3f, 3.8f)) out += "яйцо $s" to e(won) { it[E.STATE] = 3f; it[E.TIME] = 38f; it[E.BEST] = 38f; it[E.ET] = s }
        return out
    }
}

object Mines {
    private fun prefs(context: Context) = context.getSharedPreferences("mines", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** The best time of a size ("wide", "sq"), seconds; 0: none yet. */
    fun best(context: Context, size: String) = prefs(context).getInt("best_$size", 0)
    fun setBest(context: Context, size: String, value: Int) = prefs(context).edit().putInt("best_$size", value).apply()
    /** The home screen's wins in a row of a size, as its document last told: a new document goes on from it. */
    fun row(context: Context, size: String) = prefs(context).getInt("row_$size", 0)
    fun setRow(context: Context, size: String, value: Int) = prefs(context).edit().putInt("row_$size", value).apply()
}
