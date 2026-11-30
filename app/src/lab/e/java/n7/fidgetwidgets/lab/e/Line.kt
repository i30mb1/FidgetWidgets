package n7.fidgetwidgets.lab.e

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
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
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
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
 * 13 «Одна линия» (2×2). Visit every dot with one line: tap a dot next to the line's head to extend it, tap the
 * head to step back. A dead end (the head has no free neighbour, dots are left) flashes red, shakes and starts
 * over. 3×3 → 4×4 → 5×5 with gaps; every puzzle has a Hamiltonian path (found by the app when it deals it).
 *
 * One document per puzzle: the game of that puzzle is in the document's memory (instant, no round trip), the app
 * only learns from the tap that solved it (the numbers ride along with the tap) and deals the next one, which
 * slides in. Egg: 10 solved in a row without a dead end → the solved lines become stars that fly in from the
 * viewer into a constellation, it flashes and turns round in 3D (formula perspective), then the next puzzle comes.
 */
class LineWidget : InkProvider(LineDef) {
    /** Its own push: a tap opens the drawing board ([LineDrawActivity]) instead of going to the haptics service. */
    override fun onUpdate(context: Context, manager: android.appwidget.AppWidgetManager, ids: IntArray) = LineDef.push(context)
}

object LineDef : InkDef("lab_line", 260f, 260f, LineWidget::class.java, 9532, 9599) {
    /** The line is drawn by sliding the finger: vertical drags must stay with the widget. */
    override val wrap: Int get() = n7.fidgetwidgets.R.layout.widget_gesture
    private const val CX = 130f
    private const val CY = 142f
    private const val TAU = 6.2831855f
    const val EGG_LEN = 5.2f
    private const val EGG_ROW = 10
    private const val MAXN = 5

    class Puzzle(val n: Int, val blk: BooleanArray, val start: Int, val sol: List<Int>) {
        val free = blk.count { !it }
        val pitch = minOf(70f, 186f / (n - 1))
        fun x(i: Int) = CX + (i % n - (n - 1) / 2f) * pitch
        fun y(i: Int) = CY + (i / n - (n - 1) / 2f) * pitch
        fun nb(i: Int): List<Int> {
            val r = i / n; val c = i % n
            return listOfNotNull(if (r > 0) i - n else null, if (r < n - 1) i + n else null, if (c > 0) i - 1 else null, if (c < n - 1) i + 1 else null)
        }
    }

    /** A solvable puzzle: random gaps, then a search for a path over all the other dots. */
    fun gen(n: Int, bmin: Int, bmax: Int, dice: Random): Puzzle {
        repeat(300) {
            val nn = n * n
            val blk = BooleanArray(nn)
            repeat(bmin + dice.nextInt(bmax - bmin + 1)) { blk[dice.nextInt(nn)] = true }
            val probe = Puzzle(n, blk, 0, emptyList())
            val free = (0 until nn).filter { !blk[it] }
            val ends = free.filter { f -> probe.nb(f).count { !blk[it] } == 1 }
            if (ends.size > 2 || free.isEmpty()) return@repeat
            val start = if (ends.isNotEmpty()) ends[dice.nextInt(ends.size)] else free[dice.nextInt(free.size)]
            val seen = blk.copyOf(); val path = arrayListOf(start); seen[start] = true
            var budget = 20000
            fun dfs(h: Int): Boolean {
                if (path.size == free.size) return true
                if (--budget < 0) return false
                val cand = probe.nb(h).filter { !seen[it] }.shuffled(dice).sortedBy { c -> probe.nb(c).count { !seen[it] } }
                for (c in cand) {
                    seen[c] = true; path += c
                    if (dfs(c)) return true
                    seen[c] = false; path.removeAt(path.size - 1)
                }
                return false
            }
            if (dfs(start)) return Puzzle(n, blk, start, path.toList())
        }
        val sol = (0 until n * n).map { i -> val r = i / n; r * n + if (r % 2 == 1) n - 1 - i % n else i % n }
        return Puzzle(n, BooleanArray(n * n), 0, sol)
    }

    fun level(level: Int, seed: Int, maxN: Int = MAXN): Puzzle {
        val dice = Random(seed * 7919 + level)
        return when {
            level <= 2 -> gen(3, 0, 1, dice)
            level <= 5 || maxN < 5 -> gen(4, 1, 2, dice)
            level <= 9 -> gen(5, 2, 3, dice)
            else -> gen(5, 3, 5, dice)
        }
    }

    // ---- memory
    private const val ORD = FIRST                  // MAXN²: each dot's place on the line (0: not on it)
    private const val LEN = FIRST + 25
    private const val SOLVED = FIRST + 26
    private const val SOLVED_AT = FIRST + 27
    private const val DEAD = FIRST + 28
    private const val DEAD_AT = FIRST + 29
    private const val RESETS = FIRST + 30
    private const val INIT = FIRST + 31
    private const val START_AT = FIRST + 32
    private const val HEADT = FIRST + 33
    private const val NUDGE_AT = FIRST + 34
    private const val LASTC = FIRST + 35          // the dot under the finger last frame (-1: none): a drag enters a dot when it changes
    private const val PEND = FIRST + 36           // a tap on the head waits to see whether it starts a drag before it steps back
    private const val PENDAT = FIRST + 37
    private const val SLOTS = 38

    private object E {
        const val T = 0; const val ST = 1; const val SOLVED = 2; const val SA = 3; const val DEAD = 4; const val DA = 5
        const val LEN = 6; const val HT = 7; const val NA = 8; const val ET = 9; const val ORD = 10
        const val SIZE = ORD + 25
    }

    val store = Store("line")
    @Volatile var demo = false

    // ============================================================================ the drawing
    private fun same(x: X, n: Float): X = 1f - step(xabs(x - n) - 0.5f)
    private fun xabs(x: X): X = n7.fidgetwidgets.ink.abs(x)

    private val STARS = listOf(floatArrayOf(-82f, -44f, 14f), floatArrayOf(-52f, -62f, -24f), floatArrayOf(-22f, -38f, 32f), floatArrayOf(4f, -10f, -12f), floatArrayOf(36f, -24f, 22f),
        floatArrayOf(74f, -8f, -30f), floatArrayOf(88f, 30f, 12f), floatArrayOf(52f, 48f, -16f), floatArrayOf(16f, 32f, 26f), floatArrayOf(-30f, 54f, 0f))
    private val EDGES = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 7, 7 to 8, 8 to 3, 8 to 9)

    fun draw(pz: Puzzle, lvl: Int, egg: Boolean, slide: Boolean = true): Ink = Ink().apply {
        val n = pz.n
        val ord = { i: Int -> V(E.ORD + i) }
        val len = V(E.LEN); val dead = V(E.DEAD); val solved = V(E.SOLVED)
        val bt = V(E.ST) - (if (egg) EGG_LEN else 0f) + (if (slide) 0f else 100f)
        val oy = (1f - easeOut(bt / 0.6f)) * 260f + spring(bt - 0.45f, 12f, 7f) * -6f - easeIn((V(E.SA) - 0.5f) / 0.4f) * solved * 300f
        val shake = sin(V(E.DA) * 50f) * 4f * (1f - clamp01(V(E.DA) / 0.8f)) * dead

        dotText(lvl.toString(), 16f, 16f, 2.2f, 0.8f, Pal.DIM)
        at(shake, oy) {
            for (i in 0 until n * n) if (pz.blk[i]) circle(pz.x(i), pz.y(i), 1.6f, Pal.LINE) else {
                val pulse = sin(V(E.T) * 2f - (i / n + i % n) * 0.6f) * 0.35f + 3.8f
                only(1f - step(ord(i) - 0.5f)) { circle(k(pz.x(i)), k(pz.y(i)), pulse, Pal.DIM) }
            }
            only(same(len, 1f) * (1f - dead)) { ring(k(pz.x(pz.start)), k(pz.y(pz.start)), k(10f), 1.2f, Pal.DIM) }
            val edges = (0 until n * n).flatMap { a -> pz.nb(a).filter { it > a && !pz.blk[it] && !pz.blk[a] }.map { a to it } }
            for ((col, on) in listOf(Pal.FG to (1f - dead), Pal.RED to dead)) only(on) {
                for ((a, b) in edges) only(same(xabs(ord(a) - ord(b)), 1f) * step(ord(a) - 0.5f) * step(ord(b) - 0.5f)) {
                    line(k(pz.x(a)), k(pz.y(a)), k(pz.x(b)), k(pz.y(b)), 8f, col)
                }
                for (i in 0 until n * n) if (!pz.blk[i]) only(step(ord(i) - 0.5f)) { circle(pz.x(i), pz.y(i), 4f, col) }
                for (i in 0 until n * n) if (!pz.blk[i]) only(same(ord(i) - len, 0f) * step(ord(i) - 0.5f)) {
                    circle(k(pz.x(i)), k(pz.y(i)), spring(V(E.HT), 14f, 7f) * 3f + 6.5f, col)
                    only(1f - dead) { ring(k(pz.x(i)), k(pz.y(i)), sin(V(E.T) * 3f) * 2f + 10f + (1f - clamp01(V(E.NA) / 0.3f)) * 4f, 1.2f, Pal.a(Pal.FG, 0.35f)) }
                }
            }
            // solved: the line flashes
            only(window(V(E.SA), 0f, 0.5f) * solved) {
                for (i in 0 until n * n) if (!pz.blk[i]) circle(k(pz.x(i)), k(pz.y(i)), (1f - V(E.SA) * 2f) * 8f + 6f, Pal.a(Pal.WHITE, 0.35f))
            }
        }
        only(solved * step(V(E.SA) - 1.6f)) { words("тап — дальше", 130f, 130f, 12f, Pal.DIM, anchor = 0f) }

        if (egg) only(window(V(E.ET), 0f, EGG_LEN)) { constellation(V(E.ET), V(E.T)) }
    }

    private fun Ink.constellation(et: X, t: X) {
        val a = smooth((et - 1.6f) / 3f) * TAU
        val out = smooth((et - 4.6f) / 0.4f)
        val ca = cos(a); val sa = sin(a)
        for (i in 0 until 26) {
            val bx = (i * 97.3f) % 232f + 14f; val by = (i * 53.7f) % 220f + 20f
            circle(k(bx), k(by), (sin(t * 2f + i) * 0.5f + 0.5f) * 0.9f * (1f - out), Pal.a(0xFF8E8C86.toInt(), 0.45f))
        }
        class P(val x: X, val y: X, val s: X)
        val pts = STARS.map { p ->
            val x = ca * p[0] + sa * p[2]; val z = sa * (-p[0]) + ca * p[2]
            val sc: X = k(240f) / (z + 240f)
            val m = 1f - out
            P(x * sc * m + CX, sc * (p[1] * 1f) * m + 128f, sc * (1f - out * 0.6f))
        }
        val glow = clamp01(1f - (et - 1.6f) / 0.6f) * step(et - 1.6f) + step(et - 1.6f) * 0.35f
        // the lines of the constellation draw in once the stars have landed
        val lk = clamp01((et - 1.0f) / 0.6f)
        EDGES.forEachIndexed { i, (p, q) ->
            val ek = clamp01(lk * EDGES.size.toFloat() - i.toFloat())
            only(step(ek - 0.02f)) {
                val A = pts[p]; val B = pts[q]
                line(A.x, A.y, A.x + (B.x - A.x) * ek, A.y + (B.y - A.y) * ek, 1.4f, Pal.a(Pal.FG, 0.5f))
            }
        }
        pts.forEachIndexed { i, p ->
            val fk = easeOut((et - i * 0.05f) / 0.9f)
            val ck = smooth((et - 0.9f) / 0.6f)
            // flying in from the viewer: a big soft light shrinking onto its place
            only(1f - step(fk - 0.995f)) {
                val x = (p.x - CX) * fk + CX; val y = (p.y - 128f) * fk + 128f
                circle(x, y, (1f - fk) * 34f + 3f, Pal.a(Pal.FG, 0.10f))
                circle(x, y, (1f - fk) * 14f + 2f, Pal.a(Pal.FG, 0.5f))
            }
            only(step(ck - 0.01f)) {
                val r = (ck * 2.6f + 2f) * p.s
                circle(p.x, p.y, r * 2.6f, Pal.a(Pal.FG, 0.10f))
                circle(p.x + r * 0.35f, p.y + r * 0.45f, r, 0x80000000.toInt())
                circle(p.x, p.y, r * (glow * 0.4f + 1f), 0xFFC9C6BF.toInt())
                circle(p.x - r * 0.2f, p.y - r * 0.22f, r * 0.62f, Pal.a(Pal.FG, 0.75f))
                circle(p.x - r * 0.38f, p.y - r * 0.4f, r * 0.26f, Pal.WHITE)
            }
        }
        // climax: a flash and a ring
        only(window(et, 1.6f, 1.85f)) { box(0f, 0f, 260f, 260f, 0f, Pal.a(Pal.WHITE, 0.16f)) }
        only(window(et, 1.6f, 2.4f)) { ring(k(CX), k(128f), (et - 1.6f) * 190f + 20f, 2f, Pal.a(Pal.FG, 0.5f)) }
    }

    // ============================================================================ the document
    private fun current(context: Context, maxN: Int = MAXN) = level(store.int(context, "level", 1), store.int(context, "seed", 1), maxN)

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val egg = demo || store.int(context, "egg") == 1
        demo = false
        val slide = nextSlide; nextSlide = false
        val lvl = store.int(context, "level", 1)
        val pz = current(context)
        // the line so far, as the app knows it (drawn on the board): the document starts from it
        val path0 = path(context, pz)
        val ord0 = IntArray(pz.n * pz.n).also { a -> path0.forEachIndexed { k, c -> a[c] = k + 1 } }
        val n = pz.n; val p = pz.pitch
        val x0 = pz.x(0); val y0 = pz.y(0)
        val cells = (0 until n * n).filter { !pz.blk[it] }
        return InkDoc.build(
            profile, 260f, 260f, "Line", SLOTS, draw(pz, lvl, egg, slide), Pal.CARD, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun st(x: RFloat): RFloat = rf(x.toFloat())
                    fun cl(x: RFloat) = clamp(0f, 1f, x)
                    fun not(x: RFloat) = x * -1f + 1f
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    fun sumOf(xs: List<RFloat>): RFloat = st(xs.chunked(8).map { part -> var s = part[0]; for (q in 1 until part.size) s = s + part[q]; st(s) }.reduce { a, b -> a + b })
                    set(INIT, eq(v(WARM), 2f))
                    val init = v(INIT)
                    mark(START_AT, init)
                    val ord = { i: Int -> v(ORD + i) }
                    val len = v(LEN)
                    // the dot under the tap
                    val col = st(floor((v(TAPX) - x0) * (1f / p) + 0.5f))
                    val row = st(floor((v(TAPY) - y0) * (1f / p) + 0.5f))
                    val near = st(st(step(abs(v(TAPX) - x0 - col * p) * -1f + p * 0.40f)) * st(step(abs(v(TAPY) - y0 - row * p) * -1f + p * 0.40f)))
                    val inside = st(near * st(step(col + 0.5f) * step(col * -1f + (n - 0.5f))) * st(step(row + 0.5f) * step(row * -1f + (n - 0.5f))))
                    val tc = st(row * n.toFloat() + col)
                    val entering = st(step((since(START_AT) - (if (egg) EGG_LEN else 0f)) * -1f + 0.45f) * step(v(START_AT) - 1f))
                    val busy = st(cl(v(DEAD) + v(SOLVED) + entering))
                    // the finger is read every frame: sliding onto a dot "enters" it (so does a touch landing on one)
                    val enter = st(st(inside * not(eq(tc - v(LASTC), 0f))) * st(step(v(WARM) - 8f) * not(busy)))   // split: a formula may hold at most 32 items
                    set(LASTC, tc * inside + inside - 1f)
                    val hit = st(max(v(T1) * inside, enter) * not(busy))
                    val e = List(n * n) { i -> st(eq(tc, i.toFloat())) }
                    val h = List(n * n) { i -> st(eq(ord(i) - len, 0f) * step(ord(i) - 0.5f)) }
                    val ordAt = sumOf(cells.map { st(e[it] * ord(it)) })
                    val hc = sumOf(cells.map { st(h[it] * it.toFloat()) })
                    val hr = st(floor((hc + 0.5f) * (1f / n)))
                    val hcol = st(hc - hr * n.toFloat())
                    val adj = st(eq(abs(row - hr) + abs(col - hcol), 1f))
                    val blocked = (0 until n * n).filter { pz.blk[it] }
                    val blockedAt = if (blocked.isEmpty()) rf(0f) else sumOf(blocked.map { e[it] })
                    val add = st(hit * adj * eq(ordAt, 0f) * not(blockedAt))
                    // a step back: sliding (or tapping) onto the dot before the head, or a tap on the head that does not start a drag
                    val back = st(enter * eq(ordAt - len, -1f) * step(len - 1.5f))
                    val headTap = st(st(v(T1) * inside * eq(tc - hc, 0f)) * st(step(len - 1.5f) * step(since(HEADT) - 0.4f)) * not(busy))
                    val fire = st(v(PEND) * step(since(PENDAT) - 0.3f) * step(clock - v(EVT_AT) - 0.15f))
                    val undo = st(cl(back + fire) * not(busy))
                    mark(PENDAT, headTap)
                    val resetNow = st(v(DEAD) * step(since(DEAD_AT) - 0.8f))
                    val r = st(max(resetNow, init))
                    for (i in 0 until MAXN * MAXN) {
                        if (i >= n * n || pz.blk[i]) { set(ORD + i, rf(0f)); continue }
                        var keep = (ord(i) + add * e[i] * (len + 1f) - undo * h[i] * ord(i)) * not(r)
                        if (i == pz.start) keep = keep + resetNow
                        if (ord0[i] > 0) keep = keep + init * ord0[i].toFloat()
                        set(ORD + i, keep)
                    }
                    set(LEN, (len + add - undo) * not(r) + resetNow + init * path0.size.toFloat())
                    val solvedNow = st(add * eq(len + 1f, pz.free.toFloat()))
                    set(SOLVED, cl(v(SOLVED) + solvedNow) * not(init))
                    mark(SOLVED_AT, solvedNow)
                    // a dead end: the head has no free neighbour and dots are left
                    val freeN = cells.associateWith { i -> st(pz.nb(i).filter { !pz.blk[it] }.map { st(eq(ord(it), 0f)) }.reduce { a, b -> a + b }) }
                    val headFree = sumOf(cells.map { st(h[it] * freeN.getValue(it)) })
                    val deadNow = st(st(step(headFree * -1f + 0.5f) * step(len * -1f + (pz.free - 0.5f)) * step(len - 1.5f)) * st(not(v(DEAD)) * not(v(SOLVED)) * step(v(WARM) - 8f)) * st(not(cl(add + undo))))
                    set(DEAD, cl(v(DEAD) + deadNow) * not(resetNow) * not(init))
                    mark(DEAD_AT, deadNow)
                    set(RESETS, v(RESETS) + deadNow)
                    mark(HEADT, add)
                    set(PEND, cl(v(PEND) + headTap) * not(fire) * not(add) * eq(tc - hc, 0f))
                    mark(NUDGE_AT, hit * not(add) * not(undo))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val st = since(START_AT)
                    arrayOf(clock, st, v(SOLVED), since(SOLVED_AT), v(DEAD), since(DEAD_AT), v(LEN), since(HEADT), since(NUDGE_AT), if (egg) st else rf(100f)) +
                        Array(MAXN * MAXN) { v(ORD + it) }
                }
            },
            extra = intArrayOf(SOLVED, RESETS) + IntArray(MAXN * MAXN) { ORD + it }, fps = 60,
        )
    }

    // ============================================================================ the app's side
    // The state outlives documents and the drawing board: the puzzle (level + seed), the line so far, the dead ends in this
    // puzzle (a clean solve counts towards the egg), the clean solves in a row, and whether the next document plays the egg.
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var nextSlide = false

    private fun rc(context: Context) = n7.fidgetwidgets.engine.WidgetEngine.useRemoteCompose(context) && android.os.Build.VERSION.SDK_INT >= 36
    /** The puzzle on this phone (older phones: up to 4×4). */
    fun puzzle(context: Context) = current(context, if (rc(context)) MAXN else 4)
    fun levelOf(context: Context) = store.int(context, "level", 1)
    /** The document plays on this phone (else the classic picture). */
    fun live(context: Context) = rc(context)
    fun haptics(context: Context) = store.haptics(context)

    /** The line so far (dots in order), never empty: at least the start. */
    fun path(context: Context, pz: Puzzle): MutableList<Int> {
        val p = store.str(context, "path").split(',').mapNotNull { it.trim().toIntOrNull() }
        val ok = p.isNotEmpty() && p[0] == pz.start && p.all { it in pz.blk.indices && !pz.blk[it] } && p.distinct().size == p.size &&
            p.zipWithNext().all { (a, b) -> b in pz.nb(a) } && p.size < pz.free
        return if (ok) p.toMutableList() else mutableListOf(pz.start)
    }
    fun setPath(context: Context, path: List<Int>) = store.setStr(context, "path", path.joinToString(","))
    fun addReset(context: Context, n: Int = 1) = store.setInt(context, "resets", store.int(context, "resets") + n)

    /** Solved: the next puzzle. True when this solve completes the row, and the next document plays the egg. */
    fun advance(context: Context): Boolean {
        val clean = store.int(context, "resets") == 0
        val streak = (if (clean) store.int(context, "streak") else 0) + 1
        store.setInt(context, "level", store.int(context, "level", 1) + 1)
        store.setInt(context, "seed", Random.nextInt(1, 100000))
        store.setStr(context, "path", ""); store.setInt(context, "resets", 0)
        val egg = streak >= EGG_ROW
        if (egg) { store.setInt(context, "streak", 0); store.setInt(context, "egg", 1) } else { store.setInt(context, "streak", streak); store.setInt(context, "egg", 0) }
        return egg
    }

    /** The document's numbers that came with a tap ([extra] after x;y: solved, dead ends, each dot's place): the app takes them over. True if solved. */
    fun sync(context: Context, extra: FloatArray): Boolean {
        if (extra.size < 2) return false
        addReset(context, kotlin.math.round(extra[1]).toInt())
        if (extra[0] > 0.5f) { advance(context); return true }
        val pz = puzzle(context)
        if (extra.size >= 2 + pz.n * pz.n) {
            val line = (0 until pz.n * pz.n).filter { extra[2 + it] > 0.5f }.sortedBy { extra[2 + it] }
            if (line.isNotEmpty()) setPath(context, line)
        }
        return false
    }

    /** Sends the widget: the document (its tap opens the drawing board) or, on older phones, the picture with the same tap. */
    fun push(context: Context) {
        val manager = android.appwidget.AppWidgetManager.getInstance(context)
        val widget = android.content.ComponentName(context, LineWidget::class.java)
        val open = android.app.PendingIntent.getActivity(context, 9590,
            android.content.Intent(context, LineDrawActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE)   // mutable: the launcher adds the document's numbers and the widget's bounds
        if (rc(context)) {
            try {
                val bytes = document(context, n7.fidgetwidgets.engine.WidgetEngine.profile(), homeScreen = true)
                store.setInt(context, "egg", 0)   // played once
                val doc = android.widget.RemoteViews(android.widget.RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                doc.setOnClickPendingIntent(touchActionId(), open)
                val views = android.widget.RemoteViews(context.packageName, n7.fidgetwidgets.R.layout.widget_gesture).apply {
                    removeAllViews(n7.fidgetwidgets.R.id.gesture_content); addView(n7.fidgetwidgets.R.id.gesture_content, doc)
                }
                manager.updateAppWidget(widget, views)
                return
            } catch (t: Throwable) { android.util.Log.e("LineDef", "document failed, classic picture instead", t) }
        }
        val views = android.widget.RemoteViews(context.packageName, n7.fidgetwidgets.R.layout.widget_classic)
        views.setImageViewBitmap(n7.fidgetwidgets.R.id.image, picture(context))
        views.setOnClickPendingIntent(n7.fidgetwidgets.R.id.image, open)
        manager.updateAppWidget(widget, views)
    }

    /** Only after a general refresh sent the haptics-service version: take the document's numbers over, then send our own widget. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        nextSlide = sync(context, extra)
        if (haptics(context)) InkWidgets.click(context, 120)
        main.postDelayed({ push(context) }, if (nextSlide) 650L else 50L)
    }
    override fun tap(context: Context, x: Float, y: Float) = push(context)

    /** The board as the drawing board shows it: [st] since the puzzle came (large: no slide), [sa]/[da]/[ht] since solved / dead end / last step. */
    fun boardEnv(t: Float, path: List<Int>, st: Float, sa: Float, da: Float, ht: Float, solved: Boolean, dead: Boolean) = FloatArray(E.SIZE).also {
        it[E.T] = t; it[E.ST] = st; it[E.SA] = sa; it[E.DA] = da; it[E.HT] = ht; it[E.NA] = 100f; it[E.ET] = 100f
        it[E.SOLVED] = if (solved) 1f else 0f; it[E.DEAD] = if (dead) 1f else 0f
        it[E.LEN] = path.size.toFloat()
        path.forEachIndexed { k, c -> it[E.ORD + c] = (k + 1).toFloat() }
    }

    // ---- classic picture (older phones): the same board, still; a tap opens the drawing board too
    private var inkCache: Pair<String, Ink>? = null
    override fun ink(context: Context): Ink {
        val key = "${levelOf(context)}/${store.int(context, "seed", 1)}/${rc(context)}"
        inkCache?.let { if (it.first == key) return it.second }
        return draw(puzzle(context), levelOf(context), false, false).also { inkCache = key to it }
    }
    override fun env(context: Context, t: Float): FloatArray = boardEnv(t, path(context, puzzle(context)), 100f, 100f, 100f, 100f, false, false)
}
