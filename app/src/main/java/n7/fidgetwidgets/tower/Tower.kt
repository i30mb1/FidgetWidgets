package n7.fidgetwidgets.tower

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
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
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ghost.ghostSay
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import org.json.JSONObject
import kotlin.random.Random

/**
 * "The tower" (the owner's choice of 29.11.2026, after a mock-up; the only voxel widget he kept). A
 * red slab rides to and fro above a tower of slabs. A tap drops it: what hangs over is cut off, so
 * the next slab is narrower; a slab dropped beside the tower ends the game. Each floor the slab goes
 * faster. A drop right on the edge keeps the width. Easter egg: 20 floors: the tower bursts into
 * cubes that fly at the viewer and come back together.
 *
 * The slabs are voxel pictures with real light (docs/mockups/voxel/tower_sprites.py): one for every
 * width, moved by formulas. The game is in the document's memory: the seven floors in sight (where
 * each begins, how wide it is) move down a floor with every drop.
 */
class TowerWidget : InkProvider(TowerDef)
class TowerSqWidget : InkProvider(TowerSqDef)

/** The same game on a 2×2 square. It shares the app's copy of the game. */
object TowerSqDef : InkDef("towersq", 260f, 260f, TowerSqWidget::class.java, 1480, 4600) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = TowerDef.build(context, profile, if (homeScreen) touchActionId() else null, false)
    override fun ink(context: Context) = TowerDef.inkFor(context, false)
    override fun env(context: Context, t: Float) = TowerDef.env(context, t)
    override fun moving(t: Float) = TowerDef.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = TowerDef.tap(context, x, y)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = TowerDef.tapWith(context, x, y, extra)
    override fun samples(context: Context) = TowerDef.samples(context)
}

object TowerDef : InkDef("tower", 520f, 260f, TowerWidget::class.java, 1460, 4590) {
    const val EGG_LEN = 4.2f
    private const val EGG_FLOORS = 20
    /** The floors in sight; the width of a whole slab, in cubes; how far the riding slab swings each way; how high it rides above the top. */
    private const val SEEN = 7
    private const val FULL = 14
    private const val SWING = 11f
    private const val HOVER = 9f
    /** How fast it swings (radians a second): at first, more with every floor, at most. */
    private const val SPEED = 1.7f
    private const val FASTER = 0.07f
    private const val TOP_SPEED = 4.6f
    /** A drop this close to the edge (in cubes) is a perfect one: nothing is cut off. */
    private const val EXACT = 0.6f
    private const val CALM = 0.15f

    private const val BG = 0xFF0B0B0C.toInt()
    private const val FG = 0xFFF1EFE9.toInt()
    private const val DIM = 0xFF8E8C86.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val HINT = 0xFF6B6A66.toInt()

    private val DIGITS = listOf("01110 10001 10001 10001 10001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00010 00100 01000 11111", "01110 10001 00001 00110 00001 10001 01110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "01110 10000 11110 10001 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00001 01110")

    // ---- the pictures
    private class Pic(val bmp: Bitmap, val enc: EncodedImage)
    private class Art(val slabs: Map<String, List<Pic>>, val cubes: Map<String, Pic>, val w: Float, val h: Float, val stepX: Float, val stepY: Float, val rise: Float,
        val topX: Float, val topY: Float, val cubeW: Float, val cubeH: Float)
    private var art: Art? = null
    private fun art(context: Context): Art = art ?: run {
        fun pic(name: String): Pic { val bytes = context.assets.open("tower/$name.webp").use { it.readBytes() }; val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size); return Pic(b, EncodedImage(bytes, b.width, b.height)) }
        val m = JSONObject(context.assets.open("tower/meta.json").bufferedReader().use { it.readText() })
        fun f(key: String) = m.getDouble(key).toFloat()
        val tones = listOf("light", "mid", "red")
        Art(tones.associateWith { tone -> (1..FULL).map { pic("slab_${tone}_$it") } }, tones.associateWith { pic("cube_$it") }, f("w"), f("h"), f("stepX"), f("stepY"), f("rise"), f("topX"), f("topY"),
            m.getJSONObject("cube").getDouble("w").toFloat(), m.getJSONObject("cube").getDouble("h").toFloat())
    }.also { art = it }

    private object E {
        const val T = 0; const val SCORE = 1; const val BEST = 2; const val OVER = 3
        const val DT = 4        // since the last drop
        const val OT = 5        // since the game ended
        const val MX = 6        // where the riding slab begins
        const val FALLX = 7     // where the slab that missed began
        const val ET = 8
        const val PT = 9        // since the last perfect drop
        const val X = 10        // SEEN: where each floor begins, from the top one down
        const val W = X + SEEN  // SEEN: how wide each is
        const val SIZE = W + SEEN
    }
    private val t = V(E.T)
    private val et = V(E.ET)

    // ---- memory
    private const val INIT = FIRST
    private const val DT = FIRST + 1
    private const val RESET = FIRST + 2
    private const val PH = FIRST + 3
    private const val MXS = FIRST + 4
    private const val NX0 = FIRST + 5         // where the slab would begin if dropped now, how much of it would stay, the same in whole cubes
    private const val NW = FIRST + 6
    private const val NWR = FIRST + 7
    private const val PERF = FIRST + 8
    private const val CALMED = FIRST + 9
    private const val PLAYING = FIRST + 10
    private const val DROP = FIRST + 11
    private const val LAND = FIRST + 12
    private const val MISS = FIRST + 13
    private const val SCORE = FIRST + 14
    private const val OVER = FIRST + 15
    private const val OVER_AT = FIRST + 16
    private const val DROP_AT = FIRST + 17
    private const val NEWG = FIRST + 18
    private const val FALLX = FIRST + 19
    private const val BESTD = FIRST + 20
    private const val EGG = FIRST + 21
    private const val EGGDONE = FIRST + 22
    private const val PERF_AT = FIRST + 23
    private const val AGAIN = FIRST + 24      // the slab starts its ride anew (a drop, a new game)
    private const val FX = FIRST + 25         // SEEN
    private const val FW = FX + SEEN          // SEEN
    private const val GAMES = FW + SEEN       // games begun in this document (a game's number, for Glitch's visits)
    private const val SLOTS = 26 + SEEN * 2

    private fun same(x: X, n: Int): X = 1f - step(abs(x - n.toFloat()) - 0.5f)
    private fun Ink.dots(pattern: String, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
        pattern.split(" ").forEachIndexed { j, row -> row.forEachIndexed { i, ch -> if (ch == '1') circle(x + i * pitch, y + j * pitch, r, color) } }
    }
    private fun Ink.dotNumber(value: X, places: Int, x: Float, y: Float, pitch: Float, color: Int) {
        for (place in 0 until places) {
            var div = 1f; repeat(places - 1 - place) { div *= 10f }
            val digit = floor(value / div) % 10f
            for (n in 0..9) pick(digit, n) { dots(DIGITS[n], x + place * pitch * 6.2f, y, pitch, pitch * 0.38f, color) }
        }
    }

    // =========================================================================================== the drawing
    fun inkFor(context: Context, wide: Boolean) = draw(context, wide)

    private fun draw(context: Context, wide: Boolean): Ink = Ink().apply {
        val a = art(context)
        val lw = if (wide) 520f else 260f
        val score = V(E.SCORE); val over = V(E.OVER); val dt = V(E.DT); val ot = V(E.OT); val pt = V(E.PT)
        val egg = window(et, 0f, EGG_LEN)
        val out = smooth((et - 0.3f) / 1.1f) * (1f - smooth((et - 2.8f) / 1f)) * egg
        box(0f, 0f, lw, 260f, 0f, BG)

        // the middle of the top floor's top face
        val cx = 130f
        val ty = if (wide) 122f else 132f
        /** A slab of the width [w] (a number of cubes, chosen among the pictures) beginning at the cube [x0], with its top face's row at [y]. */
        fun slab(tone: String, w: X, x0: X, y: X, on: X) {
            // the picture is chosen by the width itself, not by a formula for each width: the document holds only so many formulas
            only(on) {
                at(x0 * a.stepX + (cx - a.topX), x0 * a.stepY + y - a.topY) {
                    for (n in 1..FULL) pick(w, n) { val p = a.slabs.getValue(tone)[n - 1]; image(p.bmp, p.enc, 0f, 0f, a.w, a.h) }
                }
            }
        }
        // after a drop everything settles a floor down, and the dropped slab comes down from where it rode
        val settle = (1f - smooth(dt / 0.2f)) * a.rise
        val fall = (1f - smooth(dt / 0.1f)) * HOVER
        val odd = score % 2f
        val even = 1f - odd
        // in the egg the tower shrinks away while its cubes are in the air
        at(k(cx), k(ty + 50f), null, 1f - out) {
            at(-cx, -(ty + 50f)) {
                for (i in SEEN - 1 downTo 0) {
                    val y = (if (i == 0) k(ty) - fall else k(ty + i * a.rise)) - settle
                    // two tones, floor about: which one a floor has stays with it as it goes down
                    slab("light", V(E.W + i), V(E.X + i), y, if (i % 2 == 0) even else odd)
                    slab("mid", V(E.W + i), V(E.X + i), y, if (i % 2 == 0) odd else even)
                }
            }
        }
        // the slab that rides, waiting for the tap
        val ride = k(ty - a.rise - HOVER)
        slab("red", V(E.W), V(E.MX), ride, (1f - over) * step(dt - 0.12f) * (1f - egg))
        // the one that missed falls past the tower
        slab("red", V(E.W), V(E.FALLX), ride + ot * ot * 520f, over * step(1.2f - ot))
        // a perfect drop: a ring runs out from the top
        only(window(pt, 0f, 0.4f)) { ring(k(cx), k(ty), pt * 220f + 16f, 2.5f, FG) }

        // ---- the numbers: the floors built and the best tower
        if (wide) {
            val rx = 344f
            only(1f - over) { dotNumber(score, 3, rx, 34f, 5f, FG) }
            only(over) { dotNumber(score, 3, rx, 34f, 5f, RED) }
            words("этажи", rx, 86f, 11f, DIM)
            box(rx, 100f, 156f, 1f, 0f, 0xFF222428.toInt())
            dotNumber(V(E.BEST), 3, rx, 118f, 3f, DIM); words("рекорд", rx + 62f, 138f, 11f, DIM)
            only((1f - over) * (1f - step(score - 0.5f))) { words("тап — уронить плиту", rx, 232f, 11f, HINT) }
            only(over) { words("мимо", rx, 190f, 15f, RED, bold = true) }
            only(over * step(ot - 0.8f)) { words("тап — заново", rx, 232f, 11f, HINT) }
            only(egg) { words("ДВАДЦАТЬ", rx, 190f, 15f, FG, bold = true) }
        } else {
            only(1f - over) { dotNumber(score, 3, 20f, 12f, 3f, FG) }
            only(over) { dotNumber(score, 3, 20f, 12f, 3f, RED) }
            dotNumber(V(E.BEST), 3, 186f, 12f, 3f, DIM)
        }

        // ---- the egg: the tower's cubes fly at the viewer, turning and growing, and come back
        only(egg * step(out - 0.01f)) {
            val q = Random(20)
            for (n in 0 until 26) {
                val ang = q.nextFloat() * 6.2832f
                val far = 50f + q.nextFloat() * 130f
                val depth = 0.5f + q.nextFloat() * 1.3f
                val home = ty + q.nextFloat() * 100f
                val tone = if (n % 5 == 0) "red" else if (n % 2 == 0) "light" else "mid"
                val p = a.cubes.getValue(tone)
                val turn = (if (n % 2 == 0) 1f else -1f) * (120f + q.nextFloat() * 200f)
                at(k(cx) + out * kotlin.math.cos(ang) * far, k(home) + out * (kotlin.math.sin(ang) * far * 0.7f - 30f), out * turn, out * depth + 0.25f) {
                    image(p.bmp, p.enc, -a.cubeW / 2f, -a.cubeH / 2f, a.cubeW, a.cubeH)
                }
            }
        }
        val back = (et - 3.7f) / 0.5f
        only(egg * window(back, 0f, 1f)) { ring(k(cx), k(ty + 40f), back * 170f + 20f, 3f, FG) }

        // ---- Glitch visiting (ghost/Visits.kt): he rides the slab and calls the moment; hops on a good drop
        if (n7.fidgetwidgets.ghost.Visits.at(context, n7.fidgetwidgets.ghost.Visits.TOWER, if (wide) TowerWidget::class.java else TowerSqWidget::class.java)) {
            val s = if (wide) 0.3f else 0.26f
            val gh = 2.95f * 52f * s
            val bob = sin(t * 2.4f) * 2f
            // the middle of a slab's top face: [x0] its first cube, [w] its width, [y] its row
            fun topX(x0: X, w: X) = (x0 + w / 2f) * a.stepX + cx
            fun topY(x0: X, w: X, y: X) = (x0 + w / 2f) * a.stepY + y
            val calm = (1f - over) * (1f - egg)
            // riding, a moment after each drop; on the tower just after it (hopping, higher for a perfect one)
            only(calm * step(dt - 0.6f)) {
                val mx = V(E.MX); val w0 = V(E.W)
                miniGhost(context, topX(mx, w0), topY(mx, w0, ride) - gh + bob, s, t, k(0f))
                // the slab is right over the tower: "now!"
                only(step(EXACT * 1.6f - abs(mx - V(E.X)))) { at(topX(mx, w0) - 6f, topY(mx, w0, ride) - gh - 14f) { ghostSay("сейчас!") } }
            }
            only(calm * (1f - step(dt - 0.6f))) {
                val hop = sin(clamp01(dt / 0.6f) * 3.1416f) * (k(18f) + (1f - step(pt - 0.7f)) * 16f)
                miniGhost(context, topX(V(E.X), V(E.W)), topY(V(E.X), V(E.W), k(ty)) - gh - hop, s, t, k(0f))
                only(1f - step(pt - 0.7f)) { at(topX(V(E.X), V(E.W)) - 6f, topY(V(E.X), V(E.W), k(ty)) - gh - hop - 14f) { ghostSay("ровно!") } }
            }
            // a miss: he sits on the top floor, glum, his lines a little loose
            only(over * (1f - egg)) {
                miniGhost(context, topX(V(E.X), V(E.W)), topY(V(E.X), V(E.W), k(ty)) - gh + 4f, s, t, (1f - smooth(ot / 0.8f)) * 0.6f)
                only(window(ot, 0.3f, 2.4f)) { at(topX(V(E.X), V(E.W)) - 6f, topY(V(E.X), V(E.W), k(ty)) - gh - 10f) { ghostSay("ничего, ещё раз!") } }
            }
        }
    }

    // =========================================================================================== the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = build(context, profile, if (homeScreen) touchActionId() else null, true)

    fun build(context: Context, profile: Profile, touch: Int?, wide: Boolean): ByteArray {
        val best = Towers.best(context).toFloat()
        return InkDoc.build(
            profile.withEncodedImages(), if (wide) 520f else 260f, 260f, if (wide) "Tower" else "TowerSq", SLOTS, draw(context, wide), BG, touch,
            update = {
                with(c) {
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun rmin(x: RFloat, y: RFloat) = androidx.compose.remote.creation.min(x, y)
                    fun rabs(x: RFloat) = androidx.compose.remote.creation.abs(x)
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun rsin(x: RFloat) = androidx.compose.remote.creation.sin(x)
                    fun cl(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x)
                    fun not(slot: Int) = v(slot) * -1f + 1f
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    set(INIT, eq(v(WARM), 2f))
                    set(DT, androidx.compose.remote.creation.clamp(0f, 0.05f, clock - v(CLK)))
                    set(RESET, cl(v(INIT) + v(NEWG)))
                    // ---- the slab rides: faster with every floor; after a drop it starts again from the far left
                    set(EGGDONE, step(since(EGG) - EGG_LEN))
                    set(PLAYING, not(OVER) * v(EGGDONE))
                    set(AGAIN, cl(v(LAND) + v(RESET)))
                    set(PH, (v(PH) + v(DT) * v(PLAYING) * rmin(v(SCORE) * FASTER + SPEED, rf(TOP_SPEED))) * not(AGAIN) + v(AGAIN) * -1.5708f)
                    set(MXS, rsin(v(PH)) * SWING + (FULL / 2f) - v(FW) / 2f)
                    // ---- what a drop would leave: the part over the top floor
                    set(NX0, rmax(v(MXS), v(FX)))
                    set(NW, rmin(v(MXS), v(FX)) + v(FW) - rmax(v(MXS), v(FX)))
                    set(NWR, rmax(rfloor(v(NW) + 0.5f), rf(1f)))
                    set(PERF, step(rabs(v(MXS) - v(FX)) * -1f + EXACT))
                    // ---- the tap
                    set(CALMED, step(since(DROP_AT) - CALM))
                    set(DROP, v(T1) * v(PLAYING) * v(CALMED))
                    mark(DROP_AT, v(DROP))
                    set(LAND, v(DROP) * step(v(NW) - 0.5f))
                    set(MISS, v(DROP) * (step(v(NW) - 0.5f) * -1f + 1f))
                    // every floor in sight takes the place of the one above; the top one is what is left of the slab (all of it, when dropped right on the edge)
                    for (i in SEEN - 1 downTo 1) {
                        set(FX + i, (v(FX + i) + v(LAND) * (v(FX + i - 1) - v(FX + i))) * not(RESET))
                        set(FW + i, (v(FW + i) + v(LAND) * (v(FW + i - 1) - v(FW + i))) * not(RESET) + v(RESET) * FULL.toFloat())
                    }
                    set(FX, (v(FX) + v(LAND) * not(PERF) * (v(NX0) - v(FX))) * not(RESET))
                    set(FW, (v(FW) + v(LAND) * not(PERF) * (v(NWR) - v(FW))) * not(RESET) + v(RESET) * FULL.toFloat())
                    set(SCORE, (v(SCORE) + v(LAND)) * not(RESET))
                    mark(PERF_AT, v(LAND) * v(PERF))
                    // ---- a miss ends the game; a tap a moment later starts a new one
                    set(OVER, cl(v(OVER) + v(MISS)) * not(RESET))
                    mark(OVER_AT, v(MISS))
                    set(FALLX, v(FALLX) + v(MISS) * (v(MXS) - v(FALLX)))
                    set(NEWG, v(T1) * v(OVER) * step(since(OVER_AT) - 0.8f))
                    set(BESTD, rmax(rmax(v(BESTD), v(SCORE)), rf(best)))
                    mark(EGG, v(LAND) * eq(v(SCORE), EGG_FLOORS - 1f))
                    set(GAMES, (v(GAMES) + v(NEWG)) % 1000f)
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    arrayOf(clock, v(SCORE), v(BESTD), v(OVER), since(DROP_AT), since(OVER_AT), v(MXS), v(FALLX), since(EGG), since(PERF_AT)) +
                        Array(SEEN) { v(FX + it) } + Array(SEEN) { v(FW + it) }
                }
            },
            // the best, and how the game stands (for Glitch's visits)
            cover = true, extra = intArrayOf(BESTD, SCORE, OVER, GAMES),
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private val fx = FloatArray(SEEN)
    private val fw = FloatArray(SEEN) { FULL.toFloat() }
    private var score = 0
    private var over = false
    private var phase = -1.5708f
    private var last = -1f
    private var dropAt = -100f
    private var overAt = -100f
    private var perfAt = -100f
    private var eggAt = -100f
    private var fallX = 0f

    private fun speed() = minOf(SPEED + score * FASTER, TOP_SPEED)
    private fun mx() = kotlin.math.sin(phase) * SWING + FULL / 2f - fw[0] / 2f
    private fun sync(now: Float) {
        if (last >= 0f && !over && now - eggAt >= EGG_LEN) phase += (now - last).coerceIn(0f, 0.2f) * speed()
        last = now
    }

    override fun ink(context: Context) = draw(context, true)
    public override fun env(context: Context, t: Float): FloatArray {
        sync(t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.SCORE] = score.toFloat(); it[E.BEST] = maxOf(Towers.best(context), score).toFloat(); it[E.OVER] = if (over) 1f else 0f
            it[E.DT] = t - dropAt; it[E.OT] = t - overAt; it[E.MX] = mx(); it[E.FALLX] = fallX; it[E.ET] = t - eggAt; it[E.PT] = t - perfAt
            for (i in 0 until SEEN) { it[E.X + i] = fx[i]; it[E.W + i] = fw[i] }
        }
    }
    // the slab rides all the time: on older phones the picture is only sent while something was just tapped
    public override fun moving(t: Float) = t - dropAt < 4f || t - overAt < 1.3f || t - eggAt < EGG_LEN

    public override fun tap(context: Context, x: Float, y: Float) {
        val now = now()
        val haptics = Towers.haptics(context)
        sync(now)
        if (over) {
            if (now - overAt < 0.8f) return
            fx.fill(0f); fw.fill(FULL.toFloat()); score = 0; over = false; phase = -1.5708f; dropAt = now
            return
        }
        if (now - eggAt < EGG_LEN || now - dropAt < CALM) return
        val m = mx()
        val left = maxOf(m, fx[0]); val stays = minOf(m, fx[0]) + fw[0] - left
        dropAt = now
        if (stays < 0.5f) {
            over = true; overAt = now; fallX = m
            if (score > Towers.best(context)) Towers.setBest(context, score)
            if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 255), Triple(0.3f, 60L, 120)))
            return
        }
        val exact = kotlin.math.abs(m - fx[0]) < EXACT
        for (i in SEEN - 1 downTo 1) { fx[i] = fx[i - 1]; fw[i] = fw[i - 1] }
        if (!exact) { fx[0] = left; fw[0] = maxOf(kotlin.math.floor(stays + 0.5f), 1f) } else perfAt = now
        score++; phase = -1.5708f
        if (score > Towers.best(context)) Towers.setBest(context, score)
        if (score == EGG_FLOORS) { eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 300L, 80), Triple(0.3f, 60L, 255), Triple(3.7f, 40L, 200))) }
        else if (haptics) InkWidgets.click(context, if (exact) 255 else 150)
    }

    /** From the home screen: the document plays by itself and sends along the best tower built in it. */
    public override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val best = extra.getOrElse(0) { 0f }.toInt()
        val before = Towers.best(context)
        if (best > before) Towers.setBest(context, best)
        if (Towers.haptics(context)) InkWidgets.click(context, 150)
        if (extra.size >= 4) visits(context, extra[1].toInt(), extra[2] > 0.5f, extra[3].toInt(), before)
    }

    /**
     * Glitch's visits (ghost/Visits.kt): three weak games in a row (under five floors) bring him; he goes home once a game
     * reaches ten floors or beats the record. Counted on the tap after a game ([over]), once per game ([game]).
     */
    private fun visits(context: Context, score: Int, over: Boolean, game: Int, bestBefore: Int) {
        val v = n7.fidgetwidgets.ghost.Visits
        v.touch(context, v.TOWER)
        if (!over) return
        val weak = score < 5
        val run = v.result(context, game, weak, v.TOWER)
        if (v.at(context, v.TOWER)) { if (score >= 10 || (score > bestBefore && score > 0)) v.comeHomeLater(context, 1500L) }
        else if (run >= 3) v.want(context, v.TOWER)
    }

    public override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(floors: List<Pair<Float, Float>>, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.BEST] = 17f; it[E.DT] = 100f; it[E.OT] = 100f; it[E.ET] = 100f; it[E.PT] = 100f; it[E.MX] = -6f
            for (i in 0 until SEEN) { val f = floors.getOrElse(i) { 0f to FULL.toFloat() }; it[E.X + i] = f.first; it[E.W + i] = f.second }
            body(it)
        }
        val mid = listOf(5f to 5f, 4f to 6f, 3f to 7f, 3f to 8f, 2f to 9f, 2f to 10f, 1f to 11f)
        val out = arrayListOf("начало" to e(emptyList()), "едет" to e(emptyList()) { it[E.MX] = 5f; it[E.SCORE] = 1f },
            "упала 0.05" to e(listOf(2f to 12f)) { it[E.SCORE] = 2f; it[E.DT] = 0.05f }, "игра" to e(mid) { it[E.SCORE] = 9f; it[E.MX] = 9f },
            "точно" to e(mid) { it[E.SCORE] = 10f; it[E.PT] = 0.15f; it[E.DT] = 0.15f }, "мимо 0.3" to e(mid) { it[E.SCORE] = 9f; it[E.OVER] = 1f; it[E.OT] = 0.3f; it[E.FALLX] = 11f },
            "мимо" to e(mid) { it[E.SCORE] = 9f; it[E.OVER] = 1f; it[E.FALLX] = 11f }, "узкая" to e(listOf(6f to 1f, 6f to 2f, 5f to 3f, 5f to 4f, 4f to 6f)) { it[E.SCORE] = 31f; it[E.MX] = 3f })
        for (s in listOf(0.6f, 1.4f, 2.4f, 3.3f, 3.9f)) out += "яйцо $s" to e(mid) { it[E.SCORE] = 20f; it[E.BEST] = 20f; it[E.ET] = s }
        return out
    }
}

object Towers {
    private fun prefs(context: Context) = context.getSharedPreferences("tower", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** The tallest tower ever built, in floors. */
    fun best(context: Context) = prefs(context).getInt("best", 0)
    fun setBest(context: Context, value: Int) = prefs(context).edit().putInt("best", value).apply()
}
