package n7.fidgetwidgets.lab.b

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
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
import n7.fidgetwidgets.ink.easeOut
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
import n7.fidgetwidgets.lab.b.Dots.dotNumber
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * 04 «Плёнка на двоих» (trial, 29.11.2026): one 12×5 bubble sheet shared with a friend; your pops white,
 * the friend's red, the score in dot digits.
 *
 * As in the bubble wrap, your pops live in the document's memory (60 bits in three numbers), so a pop is
 * instant; the tap also reaches the app (with the document's time of it) for the click and the app's copy.
 * The friend's pops come through [Friends.link] as pops still to come: the app sends a new document (never
 * within 2 s of your last tap) holding the sheet as it is plus the friend's next pops by their moments; a
 * red ring closes on each bubble just before. Whoever is first keeps the bubble.
 * Egg: the sheet is finished: it folds into a paper plane that flies at the viewer and away, the friend's red
 * plane comes back from the depth, and a new sheet unfolds.
 */
class DuoWidget : InkProvider(DuoDef) {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        Friends.arm(context, DuoWidget::class.java, DuoDef.ALARM, 3f, 6f)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Friends.disarm(context, DuoWidget::class.java, DuoDef.ALARM)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Friends.ACTION_AWAKE) {
            if (InkWidgets.placed(context, DuoWidget::class.java)) {
                Friends.link.awake(context, "duo")
                Friends.arm(context, DuoWidget::class.java, DuoDef.ALARM, 3f, 6f)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

object DuoDef : InkDef("lab_duo", 520f, 260f, DuoWidget::class.java, 9216, 9299) {
    const val ALARM = 9280
    const val CELLS = 60
    private const val COLS = 12
    private const val ROWS = 5
    private const val X0 = 16f
    private const val PX = (504f - 16f) / COLS
    private const val Y0 = 50f
    private const val PY = (248f - 50f) / ROWS
    private const val BR = 15.5f
    private const val SCX = 260f
    private const val SCY = 149f
    private const val LEAD = 0.42f
    private const val MAX_PLAN = 16
    private const val EGG_RESET = 5.45f
    private const val EGG_LEN = 5.9f
    private const val EGG_HIT = 1.63f
    private const val QUIET = 2f

    private fun bx(i: Int) = X0 + PX * (i % COLS + 0.5f)
    private fun by(i: Int) = Y0 + PY * (i / COLS + 0.5f)

    private val PAPL = 0xFFE9E6DF.toInt()
    private val PAPM = 0xFFB4B1A9.toInt()
    private val PAPD = 0xFF77756F.toInt()

    /** What a document starts from: who owns each bubble, the friend's pops to come, a shown egg; times from the document's start. */
    class Plan(val owner: IntArray, val pops: List<Pair<Int, Float>>, val demo: Float?)

    // ---- env slots
    private const val D_T = 0
    private const val D_E = 1
    private const val D_S = 2
    private const val D_MINE = D_S + CELLS
    private const val D_FR = D_MINE + 1
    private const val D_LI = D_FR + 1
    private const val D_LA = D_LI + 1
    private const val D_ET = D_LA + 1
    private const val D_SIZE = D_ET + 1

    // ---- memory slots
    private fun g(n: Int) = FIRST + n          // your pops, 20 bits in each of three
    private const val START = FIRST + 3
    private const val NOW = FIRST + 4
    private const val INIT = FIRST + 5
    private const val RST = FIRST + 6          // 1 once this document's sheet was finished and a new one began
    private const val RSTP = FIRST + 7         // the moment of that
    private const val EGG = FIRST + 8
    private const val EGGED = FIRST + 9
    private const val LI = FIRST + 10          // your last pop: which, when
    private const val LA = FIRST + 11
    private const val SLOTS = 12

    // =========================================================================================== the drawing

    private fun Ink.bubble(x: Float, y: Float, glint: X?) {
        circle(x + 2f, y + 3f, BR, 0x8C000000.toInt())
        circle(x, y, BR, Dots.SEAT)
        ring(k(x), k(y), k(BR), 1f, Dots.LINE)
        circle(x - BR * 0.22f, y - BR * 0.28f, BR * 0.62f, 0x10F1EFE9)
        if (glint != null) circle(k(x - BR * 0.38f), k(y - BR * 0.42f), glint, 0xE6F1EFE9.toInt())
        else circle(x - BR * 0.38f, y - BR * 0.42f, BR * 0.14f, 0xB3F1EFE9.toInt())
    }

    private fun Ink.popped(x: Float, y: Float, color: Int) {
        circle(x, y, BR * 0.8f, Dots.OPEN)
        for (n in 0 until 10) { val a = n * 0.62832f; circle(x + kotlin.math.cos(a) * 9f, y + kotlin.math.sin(a) * 9f, 1.35f, color) }
        circle(x, y, 2f, Dots.alpha(color, 0.25f))
    }

    /** A paper plane in a three-quarter view, nose to the right: each face a fan of thick strokes from the nose. */
    private fun Ink.plane(far: Int, keel: Int, near: Int, edge: Int) {
        val n = 62f to -4f
        val b = -58f to -2f
        fun fan(p: Pair<Float, Float>, q: Pair<Float, Float>, width: Float, color: Int, dx: Float = 0f, dy: Float = 0f) {
            for (s in 0..8) {
                val f = s / 8f
                line(k(n.first + dx), k(n.second + dy), k(p.first + (q.first - p.first) * f + dx), k(p.second + (q.second - p.second) * f + dy), width, color)
            }
        }
        val lw = -50f to -44f
        val rw = -62f to 30f
        val kb = -48f to 16f
        // the shadow, cast down and to the right
        fan(b, lw, 6.5f, 0xFF050506.toInt(), 9f, 14f); fan(b, kb, 4f, 0xFF050506.toInt(), 9f, 14f); fan(b, rw, 5f, 0xFF050506.toInt(), 9f, 14f)
        fan(b, lw, 6.5f, far)
        fan(b, kb, 4f, keel)
        fan(b, rw, 5f, near)
        line(k(n.first), k(n.second), k(b.first), k(b.second), 1.2f, edge)
        line(k(n.first), k(n.second), k(rw.first), k(rw.second), 1f, 0x66FFFFFF)
        // the light on the near wing, and the glint at the nose
        line(k(30f), k(2f), k(-30f), k(14f), 3f, 0x26FFFFFF)
        circle(n.first, n.second, 6f, 0x40FFFFFF)
        circle(n.first, n.second, 2.4f, Ink.GLINT)
    }

    private fun draw(plan: Plan): Ink = Ink().apply {
        val t = V(D_T)
        val e = V(D_E)
        val et = V(D_ET)
        box(0f, 0f, 520f, 260f, 0f, Dots.CARD)

        // ---- the score
        words("ты", 16f, 24f, 11f, Dots.DIM)
        dotNumber(V(D_MINE), 2, 36f, 15f, 2.4f, Dots.FG)
        words("друг", 504f, 24f, 11f, Dots.DIM, anchor = 1f)
        val fx = 504f - 34f - Dots.width(2, 2.4f)
        dotNumber(V(D_FR), 2, fx, 15f, 2.4f, Dots.RED)
        if (plan.pops.isNotEmpty()) {
            val from = plan.pops.minOf { it.second } - LEAD - 0.4f
            val to = plan.pops.maxOf { it.second }
            only(window(e, from, to)) { circle(k(fx - 9f), k(24f), (sin(t * 12f) * 0.5f + 0.5f) * 1.6f + 0.8f, Dots.RED) }
        }
        // one dot per bubble: the share of the sheet
        for (i in 0 until CELLS) {
            val x = 170f + i * 3.05f
            val s = V(D_S + i)
            pick(s, 0) { circle(x, 24f, 0.8f, Dots.FAINT) }
            pick(s, 1) { circle(x, 24f, 1.15f, Dots.FG) }
            pick(s, 2) { circle(x, 24f, 1.15f, Dots.RED) }
        }

        // ---- the sheet (it folds away in the egg)
        val fold = smooth(et * (1f / 0.6f)) * (1f - step(et - EGG_RESET))
        val sy = 1f - fold * 0.95f
        val sx = 1f - smooth((et - 0.25f) * 2f) * (1f - step(et - EGG_RESET)) * 0.45f
        val t14 = t * 1.4f
        only(1f - window(et, 0.8f, EGG_RESET)) {
            at(k(SCX), k(SCY), null, sx, sy) {
                for (i in 0 until CELLS) {
                    val x = bx(i) - SCX
                    val y = by(i) - SCY
                    val s = V(D_S + i)
                    val sh = sin(t14 - (bx(i) * 0.012f + by(i) * 0.02f)) * 0.5f + 0.5f
                    pick(s, 0) { bubble(x, y, (sh * sh * 0.7f + 0.35f) * (BR * 0.16f)) }
                    pick(s, 1) { popped(x, y, Dots.FG) }
                    pick(s, 2) { popped(x, y, Dots.RED) }
                }
                // the friend's finger on its way: a red ring closes on the bubble, then it pops in a red spray
                for ((cell, tf) in plan.pops) {
                    val x = bx(cell) - SCX
                    val y = by(cell) - SCY
                    val s = V(D_S + cell)
                    only(window(e, tf - LEAD, tf)) {
                        pick(s, 0) {
                            val ck = clamp01(1f - (tf - e) * (1f / LEAD))
                            ring(k(x), k(y), (1f - ck * ck) * 9f + (BR + 1f), 1.6f, Dots.alpha(Dots.RED, 0.85f))
                        }
                    }
                    val a = e - tf
                    only(window(a, 0f, 0.45f)) {
                        pick(s, 2) {
                            val d = easeOut(a * (1f / 0.45f))
                            val r = (1f - a * (1f / 0.45f)) * 1.8f + 0.3f
                            for (p in 0 until 6) {
                                val an = p * 1.047f + cell
                                val v = 22f + (p * 29 % 17)
                                circle(d * (kotlin.math.cos(an) * v) + x, d * (kotlin.math.sin(an) * v) + (y - 4f) + a * a * 40f, r, Dots.RED)
                            }
                        }
                    }
                }
                // your last pop: it squashes flat and sprays
                val li = V(D_LI)
                val la = V(D_LA)
                val row = floor((li + 0.5f) * (1f / COLS))
                val col = li - row * COLS.toFloat()
                only(window(la, 0f, 0.45f)) {
                    at(col * PX + (X0 + PX / 2f - SCX), row * PY + (Y0 + PY / 2f - SCY)) {
                        only(window(la, 0f, 0.12f)) {
                            val q = la * (1f / 0.12f)
                            at(k(0f), k(0f), null, q * 0.35f + 1f, 1f - q * 0.55f) { circle(0f, 0f, BR, Dots.SEAT); circle(-BR * 0.38f, -BR * 0.42f, BR * 0.14f, Dots.FG) }
                        }
                        val d = easeOut(la * (1f / 0.45f))
                        val r = (1f - la * (1f / 0.45f)) * 1.8f + 0.3f
                        for (p in 0 until 7) {
                            val an = p * 0.8976f + 0.3f
                            val v = 20f + (p * 31 % 19)
                            circle(d * (kotlin.math.cos(an) * v), d * (kotlin.math.sin(an) * v) - 4f + la * la * 40f, r, Dots.FG)
                        }
                    }
                }
            }
        }

        // ---- the egg
        only(window(et, 0f, EGG_LEN)) {
            // the crease
            only(window(et, 0.15f, 0.7f)) { line(k(SCX - 240f), k(SCY), k(SCX + 240f), k(SCY), 1.5f, Dots.alpha(Dots.FG, 0.6f)) }
            // your plane: folds up out of the sheet, takes off at the viewer, swoops away to the right — to the friend
            val ap = et - 0.6f
            val kk = clamp01((et - 1f) * (1f / 1.4f))
            val grow = easeOut(ap * (1f / 0.4f)) * 0.7f + 0.3f + spring(ap, 14f, 5f) * 0.08f
            val s = grow * (smooth(kk * (1f / 0.45f)) * 2.4f + 1f) * (1f - smooth((kk - 0.45f) * (1f / 0.55f)) * 0.95f)
            val px = kk * 40f + kk * kk * kk * 300f + SCX
            val py = 140f - kk * 30f - kk * kk * 140f
            // a dotted trail behind it
            only(window(et, 1.05f, 2.5f)) {
                for (j in 1..6) {
                    val kj = clamp01((et - 1f - j * 0.07f) * (1f / 1.4f))
                    val sj = smooth(kj * (1f / 0.45f)) * 2.4f + 1f
                    circle(kj * 40f + kj * kj * kj * 300f + (SCX - 50f), 146f - kj * 30f - kj * kj * 140f, sj * ((7 - j) * 0.45f), Dots.alpha(Dots.FG, 0.7f))
                }
            }
            only(window(et, 0.6f, 2.4f)) { at(px, py, kk * -30f - 8f, s) { plane(PAPM, PAPD, PAPL, Dots.alpha(Dots.FG, 0.5f)) } }
            only(window(et, 1f, 1.4f)) { ring(k(SCX), k(140f), (et - 1f) * 400f + 30f, 2f, Dots.alpha(Dots.FG, 0.5f)) }
            // the friend's plane comes back from the depth, hovers, and folds into the new sheet
            val ar = easeOut((et - 2.6f) * 1f)
            val sr = (ar * 0.95f + 0.05f) * (1f - smooth((et - 4.4f) * (1f / 0.6f)) * 0.98f)
            only(window(et, 2.6f, 5.0f)) {
                at(ar * 120f + 140f, ar * 70f + 70f + sin(et * 5f) * 3f, (1f - ar) * 25f - 8f, sr) {
                    plane(Dots.mix(PAPM, Dots.RED, 0.3f), Dots.mix(PAPD, Dots.RED, 0.35f), Dots.mix(PAPL, Dots.RED, 0.22f), Dots.RED)
                }
            }
            // the new sheet unfolds, bubbles whole again
            only(window(et, 4.4f, EGG_RESET + 0.05f)) {
                val uy = smooth((et - 4.4f) * (1f / 0.6f)) * 0.95f + 0.05f + spring(et - 5f, 18f, 6f) * 0.06f
                val ux = smooth((et - 4.6f) * 2f) * 0.45f + 0.55f
                at(k(SCX), k(SCY), null, ux, uy) { for (i in 0 until CELLS) bubble(bx(i) - SCX, by(i) - SCY, null) }
            }
        }
    }

    // =========================================================================================== the document

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        load(context)
        val plan = synchronized(this) { if (homeScreen) { rebase(); current() } else current() }
        return build(profile, plan, if (homeScreen) touchActionId() else null)
    }

    private fun build(profile: Profile, plan: Plan, touch: Int?): ByteArray {
        val owner = plan.owner
        val due = HashMap<Int, Float>().apply { for ((c, tf) in plan.pops) if (owner[c] == 0) put(c, tf) }
        val n1 = owner.count { it == 1 }.toFloat()
        val n2 = owner.count { it == 2 }.toFloat()
        var bits: List<RFloat> = emptyList()
        var fr: List<RFloat?> = emptyList()
        var nrv: RFloat? = null
        var mineSum: RFloat? = null
        var frSum: RFloat? = null
        val demo = plan.demo
        return InkDoc.build(
            profile, 520f, 260f, "Duo", SLOTS, draw(plan), Dots.CARD, touch,
            update = {
                with(c) {
                    fun cl(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x)
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun st(x: RFloat): RFloat = rf(x.toFloat())
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    fun sumOf(xs: List<RFloat>): RFloat = xs.chunked(12).map { part -> var a = part[0]; for (q in 1 until part.size) a = a + part[q]; st(a) }.let { ps -> var a = ps[0]; for (q in 1 until ps.size) a = a + ps[q]; st(a) }

                    set(INIT, eq(v(WARM), 2f))
                    mark(START, v(INIT))
                    set(NOW, (clock + SHIFT - v(START)) * step(v(WARM) - 2.5f))
                    val now = v(NOW)
                    val nr = st(v(RST) * -1f + 1f)
                    nrv = nr
                    val b = List(CELLS) { i -> var p = 1f; repeat(i % 20) { p *= 2f }; st(rfloor(v(g(i / 20)) * (1f / p)) % 2f) }
                    val f = List(CELLS) { i -> due[i]?.let { tf -> st(step(now - tf) * nr * (b[i] * -1f + 1f)) } }
                    bits = b; fr = f
                    // a bubble already taken: yours, the friend's, or baked into this document (until a new sheet begins)
                    val taken = List(CELLS) { i -> if (owner[i] != 0) st(b[i] + nr) else f[i]?.let { st(b[i] + it) } ?: b[i] }

                    // ---- the tap: which bubble
                    val col = st(rfloor((v(TAPX) - X0) * (1f / PX)))
                    val row = st(rfloor((v(TAPY) - Y0) * (1f / PY)))
                    // two stored halves: one formula holds at most 32 items
                    val inCol = st(step(col + 0.5f) * step(col * -1f + (COLS - 0.5f)))
                    val inRow = st(step(row + 0.5f) * step(row * -1f + (ROWS - 0.5f)))
                    val inside = st(inCol * inRow)
                    val tc = st(row * COLS.toFloat() + col)
                    val egg = st(since(EGG))
                    val calm = st(step((if (demo != null) rmin(egg, now - demo) else egg) - (EGG_LEN - 0.4f)))
                    val busy = st(cl(sumOf(List(CELLS) { i -> st(eq(tc, i.toFloat()) * taken[i]) })))
                    val hit = st(v(T1) * inside * calm * (busy * -1f + 1f))
                    for (n in 0 until 3) {
                        val inG = st(step(tc - (20f * n - 0.5f)) * step(tc * -1f + (20f * n + 19.5f)))
                        set(g(n), (v(g(n)) + hit * inG * androidx.compose.remote.creation.pow(rf(2f), tc - 20f * n)) * (v(RSTP) * -1f + 1f))
                    }
                    set(LI, v(LI) + hit * (tc - v(LI)))
                    mark(LA, hit)

                    // ---- the sheet finished: the egg, then a new sheet
                    val mine = st(sumOf(b) + nr * n1)
                    val frs = st(sumOf(f.filterNotNull().ifEmpty { listOf(rf(0f)) }) + nr * n2)
                    mineSum = mine; frSum = frs
                    val eggNow = st(eq(mine + frs, CELLS.toFloat()) * (v(EGGED) * -1f + 1f) * step(egg - 6.5f))
                    mark(EGG, eggNow)
                    set(EGGED, cl(v(EGGED) + eggNow) * (v(RSTP) * -1f + 1f))
                    set(RSTP, v(EGGED) * step(egg - EGG_RESET))
                    set(RST, cl(v(RST) + v(RSTP)))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val started = stored(androidx.compose.remote.creation.clamp(0f, 1f, (v(WARM) - 2.5f) * 1000f))
                    val e = stored(since(START) * started)
                    val et = if (demo != null) stored(androidx.compose.remote.creation.min(since(EGG), e - demo + (started * -1f + 1f) * 1000f)) else since(EGG)
                    val s = Array(CELLS) { i ->
                        when (owner[i]) {
                            1 -> stored(nrv!! + bits[i])
                            2 -> stored(nrv!! * 2f + bits[i])
                            else -> fr[i]?.let { stored(bits[i] + it * 2f) } ?: bits[i]
                        }
                    }
                    arrayOf(clock, e) + s + arrayOf(mineSum!!, frSum!!, v(LI), since(LA), et)
                }
            },
            extra = intArrayOf(NOW), fps = 30,
        )
    }

    // =========================================================================================== the app's copy

    private val main = Handler(Looper.getMainLooper())
    private var loaded = false
    private var sheet = 0
    private val owner = IntArray(CELLS)
    /** The friend's pops in the document now on the home screen, by its time. */
    private var plan: List<Pair<Int, Float>> = emptyList()
    @Volatile private var pushedAt = now()
    /** In the home screen's document: when its egg began (a finished sheet) and when a shown one does. */
    private var eggAt: Float? = null
    private var demoAt: Float? = null
    private var reset = false
    private val myPops = ArrayList<Pop>()
    @Volatile private var lastTap = -100f
    private var lastPopApp = -100f
    private var lastPopCell = 0
    private var app: Context? = null
    private var inkOf: Pair<Any, Ink>? = null
    private val frames = AtomicInteger()

    private fun prefs(context: Context) = context.getSharedPreferences("lab_duo", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, on: Boolean) = prefs(context).edit().putBoolean("haptics", on).apply()
    fun sheetId(context: Context): Int { load(context); return sheet }

    private fun load(context: Context) = synchronized(this) {
        if (loaded) return@synchronized
        loaded = true
        app = context.applicationContext
        val p = prefs(context)
        sheet = p.getInt("sheet", 0)
        p.getString("owner", null)?.forEachIndexed { i, ch -> if (i < CELLS) owner[i] = ch - '0' }
    }

    private fun save() {
        val c = app ?: return
        prefs(c).edit().putInt("sheet", sheet).putString("owner", owner.joinToString("")).apply()
    }

    /** Brings the copy up to the document's time [d]: the friend's pops due by then, the egg, the new sheet. */
    private fun advance(d: Float) {
        for ((cell, tf) in plan.sortedBy { it.second }) {
            if (tf > d) break
            if (owner[cell] == 0 && (eggAt == null || reset)) { owner[cell] = 2; finished(tf) }
        }
        val at = eggAt
        if (at != null && !reset && d >= at + EGG_RESET) {
            reset = true
            owner.fill(0)
            plan = emptyList()
            app?.let { Friends.link.send(it, FriendEvent.SheetDone(sheet)) }
            sheet++
            save()
        }
    }

    private fun finished(at: Float) {
        if (owner.any { it == 0 } || (eggAt != null && !reset)) return
        eggAt = at; reset = false
        save()
        val c = app ?: return
        val inS = at + EGG_HIT - (now() - pushedAt)
        if (inS > -0.2f && haptics(c) && Dots.awake(c)) InkWidgets.buzz(c, listOf(Triple(maxOf(0f, inS - 1f), 20L, 90), Triple(maxOf(0f, inS), 45L, 255)), alarm = true)
        // the copy turns over to the new sheet on its own, even with no tap
        main.postDelayed({ synchronized(this) { advance(now() - pushedAt) } }, ((at + EGG_RESET + 0.2f - (now() - pushedAt)) * 1000).toLong().coerceAtLeast(0L))
    }

    private fun playingEgg(d: Float) = eggAt?.let { d - it in 0f..EGG_LEN } == true || demoAt?.let { d - it in 0f..EGG_LEN } == true

    /** A new document starts now: everything moves to its clock. */
    private fun rebase() {
        val d = now() - pushedAt
        advance(d)
        plan = plan.filter { it.second > d && owner[it.first] == 0 }.map { it.first to it.second - d }
        eggAt = eggAt?.let { it - d }?.takeIf { it > -EGG_LEN }
        if (eggAt == null) reset = false
        demoAt = demoAt?.let { it - d }?.takeIf { it > -EGG_LEN }
        pushedAt = now()
    }

    /** The sheet as the home screen's document has it now, in a document that starts now. */
    private fun current(): Plan {
        val d = now() - pushedAt
        return Plan(owner.copyOf(), plan.filter { it.second > d }.map { it.first to it.second - d }, demoAt?.let { it - d }?.takeIf { it > -EGG_LEN })
    }

    private fun push(context: Context) {
        refresh(context)
        if (!(WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36)) {
            val end = (plan.maxOfOrNull { it.second } ?: 0f).coerceAtLeast(demoAt?.plus(EGG_LEN) ?: 0f) + 1f
            animate(context, end)
        }
    }

    private fun animate(context: Context, seconds: Float) {
        val mine = frames.incrementAndGet()
        val until = now() + seconds
        thread(name = "lab_duo") {
            while (frames.get() == mine && now() < until) { pushFrame(context); Thread.sleep(80) }
            if (frames.get() == mine) pushFrame(context, 2f)
        }
    }

    /** The friend's pops (or a finished sheet) from the link. */
    fun fromFriend(context: Context, event: FriendEvent) {
        load(context)
        when (event) {
            is FriendEvent.SheetDone -> {}
            is FriendEvent.Pops -> {
                if (event.sheet != sheet || event.pops.isEmpty()) return
                val d = now() - pushedAt
                // a new document would drop a tap in flight: never within 2 s of the last one, nor during an egg
                if (now() - lastTap < QUIET || playingEgg(d)) { main.postDelayed({ fromFriend(context, event) }, 700); return }
                synchronized(this) {
                    rebase()
                    val wall = System.currentTimeMillis()
                    val first = event.pops.minOf { it.at }
                    // the first comes no sooner than a second from now (its red ring must be seen)
                    val shift = maxOf(0L, wall + 1000L - first)
                    val incoming = event.pops.filter { owner[it.cell] == 0 }.map { it.cell to (it.at + shift - wall) / 1000f }
                    plan = (plan + incoming).distinctBy { it.first }.sortedBy { it.second }.take(MAX_PLAN)
                    inkOf = null
                }
                push(context)
            }
            is FriendEvent.Knock -> {}
        }
    }

    /** The egg, shown by itself from the page: the sheet is left as it is. */
    fun egg(context: Context) {
        load(context)
        synchronized(this) { rebase(); demoAt = 0.5f; inkOf = null }
        push(context)
        if (haptics(context)) InkWidgets.buzz(context, listOf(Triple(0.5f + EGG_HIT - 1f, 20L, 90), Triple(0.5f + EGG_HIT, 45L, 255)), alarm = true)
    }

    /** Starts a fresh sheet (the page's button). */
    fun fresh(context: Context) {
        load(context)
        synchronized(this) {
            Friends.link.send(context, FriendEvent.SheetDone(sheet))
            sheet++; owner.fill(0); plan = emptyList(); eggAt = null; reset = false; demoAt = null; pushedAt = now(); inkOf = null
            save()
        }
        push(context)
    }

    private val sendPops = Runnable {
        val c = app ?: return@Runnable
        val pops = synchronized(this) { myPops.toList().also { myPops.clear() } }
        if (pops.isNotEmpty()) Friends.link.send(c, FriendEvent.Pops(sheet, pops))
    }

    private fun popAt(context: Context, cell: Int, d: Float) {
        app = context.applicationContext
        lastTap = now()
        val popped = synchronized(this) {
            advance(d)
            if (playingEgg(d) || cell !in 0 until CELLS || owner[cell] != 0) false
            else {
                owner[cell] = 1; lastPopApp = now(); lastPopCell = cell
                myPops += Pop(cell, System.currentTimeMillis())
                save()
                true
            }
        }
        if (popped) {
            if (haptics(context)) InkWidgets.click(context, 160)
            synchronized(this) { finished(d) }
        }
        main.removeCallbacks(sendPops)
        main.postDelayed(sendPops, 1500)
    }

    private fun cellOf(x: Float, y: Float): Int {
        val col = kotlin.math.floor((x - X0) / PX).toInt()
        val row = kotlin.math.floor((y - Y0) / PY).toInt()
        return if (col in 0 until COLS && row in 0 until ROWS) row * COLS + col else -1
    }

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        load(context)
        val d = extra.firstOrNull()?.takeIf { it in 0f..100000f } ?: (now() - pushedAt)
        popAt(context, cellOf(x, y), d)
    }

    /** Older phones: a tap cell (a quarter by a quarter) pops the whole bubble nearest its middle. */
    override fun tap(context: Context, x: Float, y: Float) {
        load(context)
        val cell = synchronized(this) {
            (0 until CELLS).filter { owner[it] == 0 && kotlin.math.abs(bx(it) - x) <= 65f && kotlin.math.abs(by(it) - y) <= 32.5f }
                .minByOrNull { kotlin.math.hypot(bx(it) - x, by(it) - y) } ?: -1
        }
        popAt(context, cell, now() - pushedAt)
    }

    override fun ink(context: Context): Ink {
        load(context)
        val key = synchronized(this) { plan to demoAt }
        inkOf?.let { if (it.first == key) return it.second }
        return draw(Plan(IntArray(CELLS), plan, demoAt)).also { inkOf = key to it }
    }

    override fun env(context: Context, t: Float): FloatArray = synchronized(this) {
        load(context)
        val d = t - pushedAt
        if (!still) advance(d)
        FloatArray(D_SIZE).also {
            it[D_T] = t; it[D_E] = d
            for (i in 0 until CELLS) it[D_S + i] = owner[i].toFloat()
            it[D_MINE] = owner.count { o -> o == 1 }.toFloat(); it[D_FR] = owner.count { o -> o == 2 }.toFloat()
            it[D_LI] = lastPopCell.toFloat(); it[D_LA] = t - lastPopApp
            val eggs = listOfNotNull(eggAt?.let { a -> d - a }, demoAt?.let { a -> d - a }).filter { a -> a >= 0f }
            it[D_ET] = eggs.minOrNull() ?: 100f
        }
    }

    override fun moving(t: Float) = t - lastPopApp < 0.6f || playingEgg(t - pushedAt)

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        val base = env(context, now())
        fun e(body: (FloatArray) -> Unit) = base.copyOf().also { it[D_LA] = 100f; it[D_ET] = 100f; body(it) }
        return listOf("сейчас" to e {}, "лопнул" to e { it[D_LA] = 0.06f }) +
            listOf(0.3f, 0.9f, 1.6f, 2.2f, 3.2f, 4.8f, 5.3f).map { s -> "яйцо $s" to e { it[D_ET] = s } }
    }
}
