package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dominoes, 4×2, seen from above: push any of them and the wave runs both ways from it with a patter of clicks; then
 * they are cleared away and the next pattern stands up. Where they are in the wave is a formula of one moment and of
 * which domino was pushed. Easter egg: five rounds in a row and the last domino is a giant that falls on the viewer.
 */
class DominoWidget : InkProvider(DominoDef)

object DominoDef : InkDef("domino", 520f, 260f, DominoWidget::class.java, 1880, 4750), ToyHost {
    private const val BG = 0xFF141416.toInt()
    const val EGG_LEN = 5.2f
    private const val NEED = 5
    private const val GAP = 9f
    private const val GIANT = 1.5f       // when the giant starts to fall

    // ---- the round: the wave, a rest, they go, the next ones come
    private const val N = 36
    private const val RUN = 0.046f       // from one domino to the next
    private const val DROP = 0.19f       // one domino's fall
    private const val REST = 0.7f
    private const val GO = 0.5f
    private const val COME = 0.85f

    // ---- a domino from above: width, thickness, height
    private const val WID = 26f
    private const val THICK = 5.4f
    private const val TALL = 36f

    private object E { const val T = 0; const val SINCE = 1; const val J = 2; const val PAT = 3; const val ET = 4; const val MINE = 5; const val GT = 6; const val GO = 7 }
    private val since = V(E.SINCE)
    private val from = V(E.J)
    private val pattern = V(E.PAT)
    private val et = V(E.ET)
    private val mine = V(E.MINE)
    private val gt = V(E.GT)
    private val go = V(E.GO)
    private val t = V(E.T)

    private const val HIT = FIRST
    private const val AT = FIRST + 1      // when the last push was
    private const val HX = FIRST + 2      // and where
    private const val HY = FIRST + 3
    private const val COUNT = FIRST + 4
    private const val EAT = FIRST + 5
    private const val NEAR = FIRST + 6
    private const val CHAIN = FIRST + 7
    private const val EGG = FIRST + 8
    private const val TOLD = FIRST + 9    // the count from before the push, kept a while: the tap is told to the app only when the finger is up
    // Glitch's visit (ToyGuest): when he came, his own push this frame, whose the last push was, the owner's push alone
    private const val BORN = FIRST + 10
    private const val OWN = FIRST + 11
    private const val MINE = FIRST + 12
    private const val UHIT = FIRST + 13
    private const val SLOTS = 14

    /** He holds out this long after the last round (or after he came), then pushes one himself. */
    private const val HOLDS = 7.5f
    /** Where he stands by each pattern, and the domino he pushes there. */
    private val STANDS = listOf(90f to 176f, 468f to 84f, 260f to 138f, 252f to 198f)
    private val HIS = intArrayOf(1, 1, 34, 34)

    // ------------------------------------------------------------------ the patterns

    /** A domino's place and the way the track runs there, degrees. */
    class Spot(val x: Float, val y: Float, val deg: Float)

    /** [N] places evenly along the curve [f] (0..1). */
    private fun along(f: (Float) -> Pair<Float, Float>): List<Spot> {
        val fine = List(2001) { f(it / 2000f) }
        val len = FloatArray(fine.size)
        for (i in 1 until fine.size) len[i] = len[i - 1] + hypot(fine[i].first - fine[i - 1].first, fine[i].second - fine[i - 1].second)
        return List(N) { i ->
            val want = len.last() * i / (N - 1f)
            val at = len.indexOfFirst { it >= want - 1e-3f }.coerceIn(8, fine.size - 9)
            val deg = atan2(fine[at + 8].second - fine[at - 8].second, fine[at + 8].first - fine[at - 8].first) * 180f / PI.toFloat()
            val p = fine[len.indexOfFirst { it >= want - 1e-3f }.coerceAtLeast(0)]
            Spot(p.first, p.second, deg)
        }
    }

    private val PATTERNS: List<List<Spot>> by lazy {
        val pi = PI.toFloat()
        listOf(
            // a wave
            along { u -> (44f + u * 432f) to (130f - sin(u * 2f * pi) * 80f) },
            // a spiral
            along { u -> val a = u * 2.0f * 2f * pi + 0.4f; val r = 112f - u * 70f; (260f + cos(a) * r * 1.85f) to (130f + sin(a) * r * 0.85f) },
            // a heart, from its dent round to just short of it
            along { u -> val a = (0.045f + u * 0.91f) * 2f * pi; val s = sin(a); (260f + 9.9f * 16f * s * s * s) to (119f - 7.0f * (13f * cos(a) - 5f * cos(2 * a) - 2f * cos(3 * a) - cos(4 * a))) },
            // a figure of eight left open
            along { u -> val a = (0.03f + u * 0.94f) * 2f * pi + pi / 2f; (260f + cos(a) * 208f) to (130f + sin(2f * a) * 84f) },
        )
    }
    /** Every third domino stands for its neighbours when the pushed one is looked for. */
    private val PROBES = (1 until N step 3).toList()

    /** Violet to pink to orange along the track. */
    private fun tint(i: Int): Int {
        val stops = intArrayOf(0xFF7A2BFF.toInt(), 0xFFC23BFF.toInt(), 0xFFFF3DBE.toInt(), 0xFFFF6A5A.toInt(), 0xFFFFB02E.toInt())
        val p = i / (N - 1f) * (stops.size - 1)
        val a = stops[p.toInt().coerceAtMost(stops.size - 2)]
        val b = stops[p.toInt().coerceAtMost(stops.size - 2) + 1]
        val u = p - p.toInt().coerceAtMost(stops.size - 2)
        fun ch(s: Int) = (((a shr s) and 255) * (1 - u) + ((b shr s) and 255) * u).roundToInt()
        return (255 shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    // ------------------------------------------------------------------ the drawing

    /** When the wave has run out, if domino [j] was pushed. */
    private fun waveEnd(j: Float) = maxOf(j, N - 1 - j) * RUN + DROP

    /** [guest]: Glitch, of the same plastic, stands by the row and cannot keep his hands off it. */
    private fun draw(context: Context, guest: Boolean = ToyGuest.here(context, this)): Ink = Ink().apply {
        val gloss = Shiny.of(context, "domino/gloss")
        box(0f, 0f, w, h, 0f, BG)
        val gone = since - (max(from, (N - 1f) - from) * RUN + (DROP + REST))     // counted from when they start to go
        // what each domino is at: its drawing is made once and stands in every pattern
        class Tile(val size: X, val ahead: X, val shade: List<Ink.Op>, val body: List<Ink.Op>)
        val tiles = List(N) { i ->
            val late = since - abs(from - i.toFloat()) * RUN
            val u = clamp01(late * (1f / DROP))
            // a falling domino speeds up; it comes to rest on the next one; the coming ones stand
            val stand = step(gone - GO)
            val ang = u * u * (1f - stand) * (80f * PI.toFloat() / 180f)
            val c = cos(ang)
            val s = sin(ang)
            val leave = 1f - clamp01((gone - i * 0.007f) * (1f / 0.22f))
            val come = smooth((gone - GO - i * 0.015f) * (1f / 0.28f))
            val size = max(leave, come)
            val back = c * -THICK + THICK / 2f                   // the foot of the face turned up
            val face = s * TALL                                   // how much of it is seen
            val tip = back + face
            val col = tint(i)
            val body = Ink().apply {
                // a standing one shows no face: nothing to draw there
                only(step(s - 0.004f)) {
                    box(back, k(-WID / 2f), face, k(WID), 2.2f, col)
                    at(back, k(0f), null, face, k(1f)) { image(gloss.bmp, gloss.enc, 0f, -WID / 2f, 1f, WID) }
                    // pips by the tip: the part the next domino leaves in sight
                    val pip = tip - s * 6f
                    circle(pip, k(-6.2f), s * 2f, 0xE6FFFFFF.toInt()); circle(pip, k(6.2f), s * 2f, 0xE6FFFFFF.toInt())
                }
                box(tip, k(-WID / 2f), c * THICK + 0.5f, k(WID), 1.6f, Ink.shade(col, 0.42f))
                box(tip + 0.6f, k(-WID / 2f + 1.6f), k(0.9f), k(WID - 3.2f), 0.45f, 0xB0FFFFFF.toInt())
            }.ops
            // the shadow a standing one throws, to the lower right
            val sh = c * 18f + 2f
            val shade = Ink().apply { line(k(0f), k(0f), sh, sh * 0.62f, 16f, 0x48000000); line(k(0f), k(0f), sh * 0.6f, sh * 0.37f, 19f, 0x30000000) }.ops
            Tile(size, step(from - (i + 0.5f)), shade, body)
        }
        // the pattern only says where each one stands: the row is in the document once, not once for every pattern
        val shown = List(PATTERNS.size) { n -> clamp01(1f - abs(pattern - n.toFloat()) * 2f) }
        fun placed(of: (List<Spot>) -> Float): X = PATTERNS.indices.drop(1).fold(shown[0] * of(PATTERNS[0])) { sum, n -> sum + shown[n] * of(PATTERNS[n]) }
        val xs = List(N) { i -> placed { it[i].x } }
        val ys = List(N) { i -> placed { it[i].y } }
        val turns = List(N) { i -> placed { it[i].deg } }
        fun tile(i: Int, turned: Boolean) {
            at(xs[i], ys[i], if (turned) turns[i] + 180f else turns[i], tiles[i].size) { ops += tiles[i].body }
        }
        for (i in 0 until N) at(xs[i], ys[i], null, tiles[i].size) { ops += tiles[i].shade }
        // those before the pushed one fall back, each on the one before it; the rest fall on
        for (i in 0 until N) only(tiles[i].ahead) { tile(i, true) }
        for (i in N - 1 downTo 0) only(1f - tiles[i].ahead) { tile(i, false) }
        if (guest) itching(gone)
        // ---- the egg: a giant falls on the viewer
        val g = et - GIANT
        only(window(et, GIANT, EGG_LEN - 0.35f)) {
            val fall = easeIn(g / 0.62f)
            val hit = g - 0.62f
            val off = easeIn((g - 2.05f) / 0.85f)
            val knock = spring(hit, 26f, 6f)
            // its shadow over the whole card
            at(k(260f), k(130f), null, fall) { box(-280f, -150f, 560f, 300f, 40f, 0x59000000) }
            at(k(260f) + off * 40f, off * 330f + 130f + knock * 5f, knock * 1.4f + off * 14f, fall * 0.93f + 0.07f + knock * -0.02f, (fall * 0.85f + 0.15f) * (fall * 0.93f + 0.07f)) {
                shiny(Shiny.of(context, "domino/giant"), 0f, 0f, 462f, 462f * 460f / 900f)
            }
            // the blow: rings out from under it
            for (j in 0..1) only(window(hit, j * 0.08f, 0.5f + j * 0.08f)) { ring(k(260f), k(130f), easeOut((hit - j * 0.08f) / 0.5f) * 170f + 130f, 4f - j, if (j == 0) 0x90F0DCFF.toInt() else 0x60FF3DBE) }
        }
    }

    /**
     * Glitch by the row: looks at it, at you, says he will not touch it, leans closer and closer, and pushes one. Then he looks
     * the other way: it was not him. Your own push he watches with his mouth open. The giant scares him off.
     */
    private fun Ink.itching(gone: X) {
        fun by(p: X, of: (Int) -> Float): X = (1 until 4).fold(clamp01(1f - abs(p) * 2f) * of(0)) { sum, n -> sum + clamp01(1f - abs(p - n.toFloat()) * 2f) * of(n) }
        // the pattern has just changed: on his way from the last one's place
        val moves = 1f - smooth((gone - GO) / 0.7f) * step(gone - GO)
        val going = step(gone - GO) * moves
        val prev = (pattern + 3f) % 4f
        val x0 = by(pattern) { STANDS[it].first }
        val y0 = by(pattern) { STANDS[it].second }
        val sx = x0 + (by(prev) { STANDS[it].first } - x0) * going
        val sy = y0 + (by(prev) { STANDS[it].second } - y0) * going
        // how long he has been holding out
        val held = min(since, gt)
        val lean = smooth((held - (HOLDS - 1.3f)) / 1.3f) * step(HOLDS + 0.1f - held)
        val his = mine * window(since, 0f, 4f)
        val back = his * clamp01(1f - since * 2.4f)
        val toX = by(pattern) { PATTERNS[it][HIS[it]].x - STANDS[it].first }
        val toY = by(pattern) { PATTERNS[it][HIS[it]].y - STANDS[it].second }
        val reach = max(lean * 0.45f, back * 0.75f)
        val come = easeOut(gt / 0.8f)
        val off = easeIn(go / 0.9f)
        val scared = easeIn((et - (GIANT - 0.05f)) / 0.45f) * window(et, GIANT - 0.05f, 90f)
        // glad of a wave that is not his: hops
        val hop = abs(sin(t * 9f)) * (1f - mine) * window(since, 0.1f, 1.6f) * 9f
        val x = sx + toX * reach
        val y = sy + toY * reach + sin(t * 1.5f) * 2f - (1f - come) * 240f - off * 260f - scared * 320f - hop
        only(window(et, GIANT + 0.45f, 90f) * -1f + 1f) {
            at(sx + toX * reach + 8f, sy + toY * reach + 30f, null, come * (1f - off) * (1f - scared), k(0.45f)) { circle(0f, 0f, 26f, 0x50000000); circle(0f, 0f, 18f, 0x50000000) }
            // he looks at you (4..5.6), then at the one he is after; having done it, up and away
            val shy = window(held, 3.6f, 5.4f)
            val away = his * step(since - 0.35f)
            toyGhost(GhostArt.PLASTIC, x, y - 36f, k(0.5f), t, deg = clamp(toX * 0.1f, -10f, 10f) * lean + away * sin(since * 3f) * 4f, glitch = back * 0.5f + scared * 0.6f + off * 0.3f,
                gx = clamp(toX * 0.03f, -1f, 1f) * (1f - shy) * (1f - away) + away * clamp(toX * -0.05f, -1f, 1f), gy = clamp(toY * 0.03f, -1f, 1f) * (1f - shy) * (1f - away) - away,
                mouth = max(max(window(since, 0.05f, 1.6f) * (1f - mine), away * 0.45f), max(window(et, GIANT - 0.6f, 90f), window(held, 3.9f, 4.9f) * (sin(t * 18f) * 0.5f + 0.5f))))
        }
        val quiet = (1f - window(et, -1f, 90f)) * step(go * -1f)
        val bx = clamp(x, 70f, 450f)
        val above = y - 56f + step(16f - (y - 56f)) * 118f
        toySay("я не трогаю…", bx, above, window(held, 3.7f, 5.6f) * quiet)
        toySay("это не я", bx, above, his * window(since, 0.7f, 2.6f) * quiet)
    }

    // ------------------------------------------------------------------ the document

    /** The document that sleeps counts its time from when it was opened: a fresh one every night keeps that small ([InkDoc.build]). */
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = build(context, profile, homeScreen, ToyGuest.here(context, this))

    private fun build(context: Context, profile: Profile, homeScreen: Boolean, guest: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Domino", SLOTS, draw(context, guest), BG, if (homeScreen) touchActionId() else null,
        update = {
            fun d(x: RFloat) = c.rf(x.toFloat())
            val calm = d(step(clock - v(EGG) + (SHIFT - EGG_LEN)))
            val over = d(calm * step(clock - v(AT) + (SHIFT - LONG)))
            if (guest) {
                with(ToyGuest) { arrival(BORN) }
                // he pushes one himself, unless he is on his way out
                val held = d(clock - androidx.compose.remote.creation.max(v(AT) - SHIFT, v(BORN)))
                val stays = d(step(androidx.compose.remote.creation.max(v(EVT_AT), v(BORN)) + (ToyGuest.LEAVE - 1f) - clock) * step(v(WARM) - 6f))
                val own = d(step(held - HOLDS) * stays * over * (v(HIT) * -1f + 1f))
                set(OWN, own)
                set(HIT, androidx.compose.remote.creation.max(v(T1) * over, own))
                set(UHIT, v(T1) * over * (own * -1f + 1f))
                set(MINE, v(MINE) + v(HIT) * (v(OWN) - v(MINE)))
                val met = d(v(COUNT) % 4f)
                val on = List(4) { n -> d(eq(met, n.toFloat())) }
                fun his(of: (Spot) -> Float) = d((0 until 4).map { n -> on[n] * of(PATTERNS[n][HIS[n]]) }.reduce { a, b -> a + b })
                set(HX, v(HX) + v(HIT) * (v(TAPX) + v(OWN) * (his { it.x } - v(TAPX)) - v(HX)))
                set(HY, v(HY) + v(HIT) * (v(TAPY) + v(OWN) * (his { it.y } - v(TAPY)) - v(HY)))
            } else {
                set(HIT, v(T1) * over)
                set(UHIT, v(T1) * over)
                set(HX, v(HX) + v(HIT) * (v(TAPX) - v(HX)))
                set(HY, v(HY) + v(HIT) * (v(TAPY) - v(HY)))
            }
            set(AT, v(AT) + v(HIT) * (clock + SHIFT - v(AT)) - v(BACK))
            set(COUNT, (v(COUNT) + v(HIT)) % 400f)
            set(TOLD, v(TOLD) + step(clock - v(AT) + (SHIFT - 1.2f)) * (v(COUNT) - v(TOLD)))
            eggChain(UHIT, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
        },
        values = {
            val age = stored(clock - v(AT) + SHIFT + back)
            // the pattern the push met: the one before the count went up
            val met = stored((v(COUNT) + 3f) % 4f)
            val j = pushed(met, v(HX), v(HY), ::stored)
            val end = stored(androidx.compose.remote.creation.max(j, j * -1f + (N - 1f)) * RUN + (DROP + REST + GO))
            val next = stored(androidx.compose.remote.creation.clamp(0f, 1f, (age - end) * 1000f))
            // before the first push the count is 0 and the moment long ago: the first pattern stands
            arrayOf(clock, age, j, stored((met + next) % 4f), stored(clock - v(EGG) + SHIFT + back), v(MINE)) + with(ToyGuest) { times(BORN) }
        },
        extra = intArrayOf(TOLD), fps = 45,
        busy = if (guest) null else { { androidx.compose.remote.creation.max(step(v(AT) - (SHIFT - LONG - 0.6f) - clock), step(v(EGG) - (SHIFT - EGG_LEN - 0.2f) - clock)) } },
    )

    /** The longest round (pushed at the end): a push counts again after it. */
    private val LONG = waveEnd(0f) + REST + GO + COME - 0.1f

    /** Which domino is nearest to ([x], [y]) in pattern [p]: the least of (distance, number) pairs packed into one number. */
    private fun pushed(p: RFloat, x: RFloat, y: RFloat, keep: (RFloat) -> RFloat): RFloat {
        val on = List(4) { n -> keep(androidx.compose.remote.creation.clamp(0f, 1f, androidx.compose.remote.creation.abs(p - n.toFloat()) * -2f + 1f)) }
        var best: RFloat? = null
        for (i in PROBES) {
            fun pickOf(of: (Spot) -> Float): RFloat = keep(on[0] * of(PATTERNS[0][i]) + on[1] * of(PATTERNS[1][i]) + on[2] * of(PATTERNS[2][i]) + on[3] * of(PATTERNS[3][i]))
            val dx = keep(x - pickOf { it.x })
            val dy = keep(y - pickOf { it.y })
            val packed = keep(floor((dx * dx + dy * dy) * 0.25f) * 64f + i.toFloat())
            best = best?.let { keep(min(it, packed)) } ?: packed
        }
        return keep(best!! - floor(best / 64f) * 64f)
    }

    // ------------------------------------------------------------------ the app's copy

    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var count = 0
    private var at = -100f
    private var j0 = 0

    private fun nearest(p: Int, x: Float, y: Float) = PROBES.minByOrNull { val s = PATTERNS[p][it]; hypot(s.x - x, s.y - y) } ?: 0

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: the wave half way through the first pattern
        if (still) return floatArrayOf(t, 0.95f, 1f, 0f, 100f, 0f).guest()
        val age = t - at
        val met = (count + 3) % 4
        val next = age > waveEnd(j0.toFloat()) + REST + GO
        return floatArrayOf(t, age, j0.toFloat(), ((if (next) met + 1 else met) % 4).toFloat(), t - chain.eggAt, 0f) + ToyGuest.env(this, t)
    }
    override fun moving(t: Float) = t - at < LONG + 0.3f || chain.playing(t)

    override fun tap(context: Context, x: Float, y: Float) = tapWith(context, x, y, floatArrayOf())

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        ToyGuest.touch(context, this)
        val t = now()
        if (t - at < LONG || chain.playing(t)) return
        // the home screen tells which pattern stands (the count from before this push)
        if (extra.isNotEmpty()) count = extra[0].roundToInt()
        j0 = nearest(count % 4, x, y)
        count++
        at = t
        val egg = chain.hit(t)
        if (egg) ToyGuest.farewell(context, this, EGG_LEN + 0.1f)
        if (!Toys.haptics(context, key)) return
        // a click for every domino, the two waves together
        val far = maxOf(j0, N - 1 - j0)
        val hits = List(far + 1) { Triple(it * RUN + 0.02f, 6L, (70 + 110 * it / N).coerceAtMost(200)) }.toMutableList()
        if (egg) { hits.removeAll { it.first > GIANT + 0.5f }; hits += listOf(Triple(GIANT + 0.62f, 70L, 255), Triple(GIANT + 0.8f, 20L, 120)) }
        InkWidgets.buzz(context, hits)
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> {
        fun e(since: Float, p: Float, j: Float = 1f, et: Float = 100f, mine: Float = 0f, gt: Float = 100f, go: Float = -1f, t: Float = 5f) = floatArrayOf(t, since, j, p, et, mine).guest(gt, go)
        return listOf("прилетает" to e(100f, 0f, gt = 0.4f), "смотрит" to e(100f, 0f, gt = 2f), "не трогаю" to e(100f, 0f, gt = 4.4f), "тянется" to e(100f, 0f, gt = 7.4f), "толкнул" to e(0.1f, 0f, mine = 1f), "не я" to e(1f, 0f, mine = 1f),
            "спираль" to e(4.2f, 1f, t = 6f), "сердце" to e(4.2f, 2f, 34f, t = 7f), "восьмёрка" to e(4.2f, 3f, 34f, t = 8f), "чужая волна" to e(0.6f, 2f, 20f), "испугался" to e(1.8f, 0f, et = 1.8f), "уходит" to e(100f, 1f, go = 0.6f))
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(since: Float, j: Float, p: Float, et: Float = 100f) = floatArrayOf(5f, since, j, p, et)
        val out = arrayListOf("стоят" to e(100f, 1f, 0f), "с краю" to e(0.95f, 1f, 0f), "из середины" to e(0.5f, 19f, 1f), "сердце" to e(0.8f, 10f, 2f), "упали" to e(2.2f, 1f, 3f), "встают" to e(waveEnd(1f) + REST + GO + 0.45f, 1f, 1f))
        for (x in listOf(1.9f, 2.2f, 3.2f, 4.1f)) out += "яйцо $x" to e(x, 1f, 0f, x)
        return out
    }
}
