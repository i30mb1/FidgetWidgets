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
import n7.fidgetwidgets.ink.V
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

object DominoDef : InkDef("domino", 520f, 260f, DominoWidget::class.java, 1880, 4750) {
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

    private object E { const val T = 0; const val SINCE = 1; const val J = 2; const val PAT = 3; const val ET = 4 }
    private val since = V(E.SINCE)
    private val from = V(E.J)
    private val pattern = V(E.PAT)
    private val et = V(E.ET)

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
    private const val SLOTS = 10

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

    private fun draw(context: Context): Ink = Ink().apply {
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
                box(back, k(-WID / 2f), face, k(WID), 2.2f, col)
                at(back, k(0f), null, face, k(1f)) { image(gloss.bmp, gloss.enc, 0f, -WID / 2f, 1f, WID) }
                // pips by the tip: the part the next domino leaves in sight
                val pip = tip - s * 6f
                circle(pip, k(-6.2f), s * 2f, 0xE6FFFFFF.toInt()); circle(pip, k(6.2f), s * 2f, 0xE6FFFFFF.toInt())
                box(tip, k(-WID / 2f), c * THICK + 0.5f, k(WID), 1.6f, Ink.shade(col, 0.42f))
                box(tip + 0.6f, k(-WID / 2f + 1.6f), k(0.9f), k(WID - 3.2f), 0.45f, 0xB0FFFFFF.toInt())
            }.ops
            // the shadow a standing one throws, to the lower right
            val sh = c * 18f + 2f
            val shade = Ink().apply { line(k(0f), k(0f), sh, sh * 0.62f, 16f, 0x48000000); line(k(0f), k(0f), sh * 0.6f, sh * 0.37f, 19f, 0x30000000) }.ops
            Tile(size, step(from - (i + 0.5f)), shade, body)
        }
        fun tile(i: Int, spot: Spot, turned: Boolean) {
            at(k(spot.x), k(spot.y), k(if (turned) spot.deg + 180f else spot.deg), tiles[i].size) { ops += tiles[i].body }
        }
        val forward = tiles.map { 1f - it.ahead }
        PATTERNS.forEachIndexed { p, spots ->
            pick(pattern, p) {
                for (i in 0 until N) at(k(spots[i].x), k(spots[i].y), null, tiles[i].size) { ops += tiles[i].shade }
                // those before the pushed one fall back, each on the one before it; the rest fall on
                for (i in 0 until N) only(tiles[i].ahead) { tile(i, spots[i], true) }
                for (i in N - 1 downTo 0) only(forward[i]) { tile(i, spots[i], false) }
            }
        }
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

    // ------------------------------------------------------------------ the document

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = InkDoc.build(
        profile.withEncodedImages(), w, h, "Domino", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            set(HIT, v(T1) * step(clock - v(EGG) + (SHIFT - EGG_LEN)) * step(clock - v(AT) + (SHIFT - LONG)))
            set(AT, v(AT) + v(HIT) * (clock + SHIFT - v(AT)) - v(BACK))
            set(HX, v(HX) + v(HIT) * (v(TAPX) - v(HX)))
            set(HY, v(HY) + v(HIT) * (v(TAPY) - v(HY)))
            set(COUNT, (v(COUNT) + v(HIT)) % 400f)
            set(TOLD, v(TOLD) + step(clock - v(AT) + (SHIFT - 1.2f)) * (v(COUNT) - v(TOLD)))
            eggChain(HIT, EAT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
        },
        values = {
            val age = stored(clock - v(AT) + SHIFT + back)
            // the pattern the push met: the one before the count went up
            val met = stored((v(COUNT) + 3f) % 4f)
            val j = pushed(met, v(HX), v(HY), ::stored)
            val end = stored(androidx.compose.remote.creation.max(j, j * -1f + (N - 1f)) * RUN + (DROP + REST + GO))
            val next = stored(androidx.compose.remote.creation.clamp(0f, 1f, (age - end) * 1000f))
            // before the first push the count is 0 and the moment long ago: the first pattern stands
            arrayOf(clock, age, j, stored((met + next) % 4f), stored(clock - v(EGG) + SHIFT + back))
        },
        extra = intArrayOf(TOLD), fps = 45,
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
        if (still) return floatArrayOf(t, 0.95f, 1f, 0f, 100f)
        val age = t - at
        val met = (count + 3) % 4
        val next = age > waveEnd(j0.toFloat()) + REST + GO
        return floatArrayOf(t, age, j0.toFloat(), ((if (next) met + 1 else met) % 4).toFloat(), t - chain.eggAt)
    }
    override fun moving(t: Float) = t - at < LONG + 0.3f || chain.playing(t)

    override fun tap(context: Context, x: Float, y: Float) = tapWith(context, x, y, floatArrayOf())

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val t = now()
        if (t - at < LONG || chain.playing(t)) return
        // the home screen tells which pattern stands (the count from before this push)
        if (extra.isNotEmpty()) count = extra[0].roundToInt()
        j0 = nearest(count % 4, x, y)
        count++
        at = t
        val egg = chain.hit(t)
        if (!Toys.haptics(context, key)) return
        // a click for every domino, the two waves together
        val far = maxOf(j0, N - 1 - j0)
        val hits = List(far + 1) { Triple(it * RUN + 0.02f, 6L, (70 + 110 * it / N).coerceAtMost(200)) }.toMutableList()
        if (egg) { hits.removeAll { it.first > GIANT + 0.5f }; hits += listOf(Triple(GIANT + 0.62f, 70L, 255), Triple(GIANT + 0.8f, 20L, 120)) }
        InkWidgets.buzz(context, hits)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(since: Float, j: Float, p: Float, et: Float = 100f) = floatArrayOf(5f, since, j, p, et)
        val out = arrayListOf("стоят" to e(100f, 1f, 0f), "с краю" to e(0.95f, 1f, 0f), "из середины" to e(0.5f, 19f, 1f), "сердце" to e(0.8f, 10f, 2f), "упали" to e(2.2f, 1f, 3f), "встают" to e(waveEnd(1f) + REST + GO + 0.45f, 1f, 1f))
        for (x in listOf(1.9f, 2.2f, 3.2f, 4.1f)) out += "яйцо $x" to e(x, 1f, 0f, x)
        return out
    }
}
