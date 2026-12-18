package n7.fidgetwidgets.advent

import n7.fidgetwidgets.ink.*
import n7.fidgetwidgets.advent.Kit.BLACK
import n7.fidgetwidgets.advent.Kit.BLUE
import n7.fidgetwidgets.advent.Kit.BROWN
import n7.fidgetwidgets.advent.Kit.GINGER
import n7.fidgetwidgets.advent.Kit.GOLD
import n7.fidgetwidgets.advent.Kit.GREEN
import n7.fidgetwidgets.advent.Kit.GREY
import n7.fidgetwidgets.advent.Kit.ICE
import n7.fidgetwidgets.advent.Kit.ORANGE
import n7.fidgetwidgets.advent.Kit.RED
import n7.fidgetwidgets.advent.Kit.SPARKS
import n7.fidgetwidgets.advent.Kit.VIOLET
import n7.fidgetwidgets.advent.Kit.WHITE
import n7.fidgetwidgets.advent.Kit.YELLOW
import n7.fidgetwidgets.advent.Kit.bell
import n7.fidgetwidgets.advent.Kit.candle
import n7.fidgetwidgets.advent.Kit.cane
import n7.fidgetwidgets.advent.Kit.champagne
import n7.fidgetwidgets.advent.Kit.cocoa
import n7.fidgetwidgets.advent.Kit.cone
import n7.fidgetwidgets.advent.Kit.cuckoo
import n7.fidgetwidgets.advent.Kit.deer
import n7.fidgetwidgets.advent.Kit.drum
import n7.fidgetwidgets.advent.Kit.garland
import n7.fidgetwidgets.advent.Kit.ginger
import n7.fidgetwidgets.advent.Kit.globe
import n7.fidgetwidgets.advent.Kit.hat
import n7.fidgetwidgets.advent.Kit.icicle
import n7.fidgetwidgets.advent.Kit.jar
import n7.fidgetwidgets.advent.Kit.lantern
import n7.fidgetwidgets.advent.Kit.mandarin
import n7.fidgetwidgets.advent.Kit.mitten
import n7.fidgetwidgets.advent.Kit.ornament
import n7.fidgetwidgets.advent.Kit.penguin
import n7.fidgetwidgets.advent.Kit.present
import n7.fidgetwidgets.advent.Kit.rnd
import n7.fidgetwidgets.advent.Kit.rocket
import n7.fidgetwidgets.advent.Kit.skate
import n7.fidgetwidgets.advent.Kit.sled
import n7.fidgetwidgets.advent.Kit.snowflake
import n7.fidgetwidgets.advent.Kit.snowman
import n7.fidgetwidgets.advent.Kit.sparkler
import n7.fidgetwidgets.advent.Kit.spinTop
import n7.fidgetwidgets.advent.Kit.star
import n7.fidgetwidgets.advent.Kit.stocking
import n7.fidgetwidgets.advent.Kit.tree
import n7.fidgetwidgets.advent.Kit.unit
import kotlin.math.PI

/**
 * The 31 gifts of December and their easter eggs (atlas board 21). Each egg is its own event,
 * drawn live in glossy 2.5D over the whole widget, 4-6 seconds, and the widget comes back by itself.
 */
object Gifts {
    private val width = ThreadLocal<Float>()
    /** Draws [body] for a page [w] wide: the eggs are placed by it (520 the calendar, 260 the small one). */
    fun <T> on(w: Float, body: () -> T): T { width.set(w); try { return body() } finally { width.remove() } }
    private val W: Float get() = width.get() ?: AdventArt.W
    /** Sideways places and swings written for the wide page, on this one. */
    private val M: Float get() = W / AdventArt.W
    private const val H = AdventArt.H
    private val CX: Float get() = W / 2f
    private const val CY = H / 2f
    private const val TAU = (2 * PI).toFloat()

    private val BEATS = listOf(0.5f, 0.85f, 1.2f, 1.45f, 1.7f, 1.95f, 2.2f, 2.8f)

    /** The year the countdown runs to: the sparkler writes it. Set before drawing. */
    var nextYear = 2027

    /** 0..1 over [a]..[b]. */
    private fun u(et: X, a: Float, b: Float) = clamp01((et - a) / (b - a))
    private fun from(a: Float, b: Float, uu: X) = lerp(a, b, uu)

    /** The usual entrance: from the door to (x, y) growing to [size] over 0..[time]; and back in at the end. */
    private class Path(et: X, gx: Float, gy: Float, x: Float, y: Float, val size: Float, time: Float, len: Float) {
        val out = easeOut(et / time) * (1f - smooth((et - (len - 0.5f)) / 0.45f))
        val x = from(gx, x, out)
        val y = from(gy, y, out)
        val s = from(9f, size, out)
    }

    fun Ink.fireworks(et: X, seed: Int) {
        val shells = listOf(floatArrayOf(0.2f, 120f * M, 80f), floatArrayOf(0.55f, 400f * M, 70f), floatArrayOf(0.9f, 260f * M, 60f), floatArrayOf(1.25f, 80f * M, 90f), floatArrayOf(1.6f, 450f * M, 95f))
        val r = rnd(seed)
        shells.forEachIndexed { k, sh ->
            val t = et - sh[0]
            val fly = 0.5f
            // the rocket climbing, with its trail
            gate(window(t, 0f, fly)) {
                val uu = easeOut(t / fly)
                for (j in 0 until 4) spark(k(sh[1]), from(H + 10f, sh[2], easeOut((t - j * 0.04f) / fly)), k(2.6f - j * 0.4f), 0xFFFFE2B0.toInt())
            }
            val b = t - fly
            gate(window(b, 0f, 0.15f), sh[1], sh[2]) { circle(k(sh[1]), k(sh[2]), b * 260f + 20f, 0x99FFFFFF.toInt()) }
            gate(window(b, 0f, 1.4f)) {
                for (i in 0 until 18) {
                    val a = i / 18f * TAU + k
                    val z = r.nextFloat()
                    val sp = 60f + z * 70f
                    val d = easeOut(b / 0.9f) * sp * (b * z * 2f + 1f)
                    spark(d * kotlin.math.cos(a) + sh[1], d * kotlin.math.sin(a) + b * b * 30f + sh[2], (k(2f + z * 2.2f)) * (b * z * 2f + 1f) * (1f - clamp01(b / 1.4f) * 0.6f), SPARKS[k % SPARKS.size])
                }
            }
        }
        // the last one: a big ball of sparks that comes at you, and a flash
        val f = et - 2.4f
        gate(window(f, 0f, 1.4f)) {
            val uu = easeOut(f / 1.1f)
            for (q in 0 until 28) {
                val a = q / 28f * TAU
                val z = r.nextFloat()
                val d = uu * (120f + z * 150f)
                spark(d * kotlin.math.cos(a) + CX, d * (0.8f * kotlin.math.sin(a)) + CY, (uu * (2f + z * 3f) + 1f) * (2.4f + z * 2f) * (1f - clamp01(f / 1.4f) * 0.5f), SPARKS[q % 4])
            }
        }
        gate(window(f, 0.9f, 1.3f), CX, CY) { box(0f, 0f, W, H, 0f, 0xBBFFFFFF.toInt()) }
    }

    val all: List<Gift> = listOf(
        // 1 ---------------------------------------------------------------- snowflake: a blizzard
        Gift("Снежинка", ICE, 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f, t * 20f) { snowflake() } }, egg = { et, gx, gy, t ->
            val uu = easeOut(et / 0.8f)
            gate(1f - step(et - 1f), CX, CY) { unit(from(gx, CX, uu), from(gy, CY, uu), uu * 100f + 10f, et * 240f) { snowflake() } }
            // the blizzard whirls round the middle, faster and faster
            val on = bump(et, 0.7f, 1f, 3.3f, 4f)
            val r = rnd(11)
            gate(on) {
                for (i in 0 until 40) {
                    val a0 = r.nextFloat() * TAU
                    val d0 = 30f + r.nextFloat() * 280f
                    val z = r.nextFloat()
                    val w = (2.5f + z * 2f) * (1f - d0 / 400f)
                    val a = (et - 0.7f) * (et * 0.4f + 1f) * w + a0
                    spark(cos(a) * (d0 * (1f + z * 0.4f)) + CX, sin(a) * (d0 * 0.55f) + CY, k(1.5f + z * 3.5f), if (i % 3 == 0) WHITE else ICE)
                }
                for (i in 0 until 6) {
                    val a = et * (1.5f + i * 0.2f) + i
                    unit(cos(a) * ((90f + i * 25f) * M) + CX, sin(a) * (40f + i * 10f) + CY, k(8f + i), a * 60f) { snowflake() }
                }
            }
            // frost creeps in from the edges and melts
            val fr = bump(et, 0.9f, 2.3f, 3.4f, 4.3f)
            gate(fr) {
                val rr = rnd(4)
                for (i in 0 until 22) {
                    val e = i % 4
                    val p = rr.nextFloat()
                    val x = when (e) { 0 -> p * W; 1 -> W; 2 -> p * W; else -> 0f }
                    val y = when (e) { 0 -> 0f; 1 -> p * H; 2 -> H; else -> p * H }
                    circle(k(x), k(y), fr * (30f + rr.nextFloat() * 30f), 0x44DDF0FF)
                    val ang = kotlin.math.atan2(CY - y, CX - x) + (rr.nextFloat() - 0.5f)
                    val len = 30f + rr.nextFloat() * 40f
                    line(k(x), k(y), fr * (kotlin.math.cos(ang) * len) + x, fr * (kotlin.math.sin(ang) * len) + y, 1.4f, 0xCCF0FAFF.toInt())
                }
            }
        }, buzz = listOf(Triple(0f, 20L, 120), Triple(0.8f, 600L, 60), Triple(1.6f, 600L, 90), Triple(2.4f, 600L, 60))),

        // 2 ---------------------------------------------------------------- mandarin: peel and slices
        Gift("Мандарин", ORANGE, 4.2f, hero = { x, y, s, _ -> unit(x, y, s * 11f) { mandarin() } }, egg = { et, gx, gy, _ ->
            val p = Path(et, gx, gy, CX, CY, 46f, 0.6f, 4.2f)
            val peeled = u(et, 0.7f, 1.8f)
            // the peel unwinds in a spiral
            gate(window(et, 0.7f, 3.0f)) {
                for (i in 0 until 22) {
                    val a0 = i * 0.55f
                    val off = step(peeled - i / 22f) * (et - 0.7f - i * 0.05f) * 40f
                    val a1 = a0 + 0.55f
                    val r0 = off + 50f + i * 2f
                    line(k(CX) + kotlin.math.cos(a0) * 1f * r0, k(CY) + kotlin.math.sin(a0) * 1f * r0, k(CX) + kotlin.math.cos(a1) * 1f * r0, k(CY) + kotlin.math.sin(a1) * 1f * r0, 7f, ORANGE)
                }
            }
            // the fruit, then its slices fanning out at you and folding back
            gate(1f - window(et, 1.8f, 3.4f), CX, CY) { unit(p.x, p.y, p.s) { mandarin() } }
            val fan = bump(et, 1.8f, 2.3f, 2.9f, 3.4f)
            gate(window(et, 1.8f, 3.4f)) {
                for (i in 0 until 9) {
                    val a = i / 9f * TAU
                    val d = fan * 120f
                    val sc = fan * 1.2f + 1f
                    at(d * kotlin.math.cos(a) + CX, d * (kotlin.math.sin(a) * 0.7f) + CY, k(a * 57.3f + 90f), sc * 14f, sc * 22f) { ball(0f, 0f, 1f, 0xFFFFA040.toInt()) }
                }
                val r = rnd(3)
                for (i in 0 until 14) {
                    val a = r.nextFloat() * TAU
                    val d = fan * (140f + r.nextFloat() * 80f)
                    spark(d * kotlin.math.cos(a) + CX, d * kotlin.math.sin(a) * 0.7f + CY + fan * fan * 30f, k(2f + r.nextFloat() * 3f), 0xFFFFB050.toInt())
                }
            }
        }, buzz = listOf(Triple(0.7f, 900L, 50), Triple(1.9f, 60L, 220), Triple(3.3f, 40L, 160))),

        // 3 ---------------------------------------------------------------- bell: it rings
        Gift("Колокольчик", GOLD, 4.0f, hero = { x, y, s, t -> unit(x, y, s * 11f, sin(t * 3f) * 8f) { bell() } }, stage = { et ->
            var j: X = k(0f)
            for (d in listOf(0.3f, 1.0f, 1.7f, 2.4f)) j = j + spring(et - d, 22f, 6f) * 0.045f
            Triple(1f + j, 1f - j, k(0f))
        }, egg = { et, gx, gy, _ ->
            val p = Path(et, gx, gy, gx - 10f, gy + 80f, 34f, 0.4f, 4.0f)
            listOf(0.3f, 1.0f, 1.7f, 2.4f).forEachIndexed { n, d ->
                val t = et - d
                gate(window(t, 0f, 1.4f)) {
                    for (kk in 0 until 3) ring(p.x, p.y, (t - kk * 0.12f) * 260f + 20f, 3f - kk, 0xAAFFD34D.toInt())
                    val r = rnd(50 + n)
                    for (i in 0 until 5) {
                        val a = r.nextFloat() * TAU
                        val dd = t * (90f + r.nextFloat() * 80f)
                        val z = t * (1f + r.nextFloat() * 2f) + 1f
                        at(p.x + dd * kotlin.math.cos(a), p.y + dd * (kotlin.math.sin(a) * 0.7f) - t * 30f, null, z, z) { words(if (i % 2 == 0) "♪" else "♫", 0f, 0f, 16f, 0xFFFFE08A.toInt(), anchor = 0f) }
                    }
                }
            }
            unit(p.x, p.y, p.s, sin(et * 9f) * 35f * clamp01(et / 0.4f)) { bell() }
        }, buzz = listOf(Triple(0.3f, 50L, 255), Triple(1.0f, 50L, 255), Triple(1.7f, 50L, 255), Triple(2.4f, 70L, 255))),

        // 4 ---------------------------------------------------------------- penguin: belly slide
        Gift("Пингвин", BLACK, 4.2f, hero = { x, y, s, t -> unit(x, y, s * 10f, sin(t * 2f) * 6f) { penguin() } }, egg = { et, gx, gy, t ->
            val slide = u(et, 0.6f, 2.6f)
            val down = bump(et, 0.4f, 0.6f, 2.8f, 3.1f)
            val x = lerp(k(gx), lerp(-40f, W - 60f, smooth(slide)), clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.5f)))
            val y = lerp(k(gy), k(205f), clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.5f)))
            // the shine it leaves on the "ice"
            gate(window(et, 0.6f, 3.3f)) { for (i in 0 until 10) line(lerp(-40f, W - 60f, smooth(slide - 0.05f * (i + 1))), k(222f), lerp(-40f, W - 60f, smooth(slide - 0.05f * i)), k(222f), 3f, if (i % 2 == 0) 0x88DDF4FF.toInt() else 0x44DDF4FF) }
            unit(x, y, lerp(9f, 26f, clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.5f))), down * -90f + spring(et - 2.6f, 18f, 4f) * 40f + step(et - 2.0f) * step(2.6f - et) * (et - 2f) * 720f) { penguin() }
        }, buzz = listOf(Triple(0.6f, 1800L, 40), Triple(2.6f, 60L, 230))),

        // 5 ---------------------------------------------------------------- candle: blown out, lit again
        Gift("Свеча", RED, 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f) { candle(t) } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, CY + 10f, 44f, 0.5f, 4.4f)
            // wind streaks
            gate(window(et, 0.9f, 1.9f)) {
                val r = rnd(9)
                for (i in 0 until 9) {
                    val y = 30f + r.nextFloat() * 200f
                    val x = (et - 0.9f) * (500f + r.nextFloat() * 300f) - 100f - r.nextFloat() * 200f
                    line(x, k(y), x + 60f, k(y), 2f, 0x55FFFFFF)
                }
            }
            val lit = 1f - window(et, 1.8f, 3.2f)
            unit(p.x, p.y, p.s) {
                box(-0.38f, -0.35f, 0.76f, 1.35f, 0.12f, Kit.RED_DARK)
                box(-0.34f, -0.35f, 0.6f, 1.3f, 0.12f, RED)
                box(-0.24f, -0.25f, 0.1f, 1.0f, 0.05f, 0x55FFFFFF)
                line(k(0f), k(-0.35f), k(0f), k(-0.5f), 0.07f, BLACK)
                val bend = window(et, 0.9f, 1.9f) * u(et, 0.9f, 1.5f) * 0.3f
                gate(lit, 0f, -0.7f) { glow(bend + sin(t * 11f) * 0.04f, k(-0.72f), k(0.2f) + bump(et, 0.4f, 0.8f, 1.2f, 1.6f) * 0.15f, YELLOW) }
                // smoke draws a curl as it rises
                gate(window(et, 1.8f, 3.3f)) {
                    for (i in 0 until 10) {
                        val s0 = et - 1.8f - i * 0.08f
                        circle(sin(s0 * 5f) * 0.25f * s0, s0 * -0.9f - 0.5f, step(s0) * (k(0.06f) + s0 * 0.06f), 0x66C9C9D1)
                    }
                }
                gate(window(et, 3.2f, 3.5f), 0f, -0.7f) { circle(0f, -0.72f, 0.6f, 0xAAFFE08A.toInt()) }
            }
        }, buzz = listOf(Triple(1.8f, 40L, 150), Triple(3.2f, 50L, 230))),

        // 6 ---------------------------------------------------------------- mitten: a snowball at the glass
        Gift("Варежка", RED, 4.8f, hero = { x, y, s, _ -> unit(x, y, s * 10f, k(12f)) { mitten() } }, egg = { et, gx, gy, _ ->
            val m = easeOut(et / 0.6f)
            gate(1f - step(et - 1.1f)) { unit(from(gx, 430f * M, m), from(gy, 190f, m), m * 26f + 9f, (smooth((et - 0.4f) / 0.3f) * -50f + smooth((et - 0.75f) / 0.2f) * 80f)) { mitten() } }
            gate(window(et, 0.85f, 1.5f)) {
                val q = u(et, 0.85f, 1.5f)
                ball(lerp(430f * M, CX, q), lerp(170f, CY, q) - sin(q * 3.14f) * 60f, q * q * q * 320f + 8f, 0xFFEEF6FF.toInt())
            }
            // the glass is snowed over; a mitten wipes it clean, the rest slides off
            val wipe = u(et, 2.6f, 3.5f) * (W + 80f) - 40f
            val fall = smooth((et - 3.5f) / 1.0f)
            gate(step(et - 1.45f)) {
                val r = rnd(8)
                for (i in 0 until 40) {
                    val x = (i % 8) * 70f + r.nextFloat() * 30f
                    val y = (i / 8) * 58f + r.nextFloat() * 20f
                    gate(step(k(x) - wipe), x, y) { ball(k(x), fall * (200f + r.nextFloat() * 160f) + y, k(36f + r.nextFloat() * 14f), 0xFFE6F0FB.toInt(), shadow = false) }
                }
                gate(window(et, 2.6f, 3.6f)) { unit(wipe, sin(et * 14f) * 40f + 130f, k(46f), sin(et * 14f) * 20f + 15f) { mitten() } }
            }
        }, buzz = listOf(Triple(1.45f, 120L, 255), Triple(2.6f, 900L, 70))),

        // 7 ---------------------------------------------------------------- gingerbread man runs off
        Gift("Пряничный человечек", GINGER, 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f, sin(t * 3f) * 5f) { ginger() } }, egg = { et, gx, gy, t ->
            val run = u(et, 0.5f, 2.0f)
            val flip = u(et, 2.0f, 2.8f)
            val out = smooth((et - 2.8f) / 0.5f)
            val peek = bump(et, 3.3f, 3.6f, 3.9f, 4.2f)
            val x = lerp(lerp(k(gx), k(80f * M), clamp01(et / 0.5f)), lerp(80f * M, 300f * M, run), step(et - 0.5f)) + out * 300f - peek * 40f
            val y = lerp(k(gy), k(150f), clamp01(et / 0.5f)) - abs(sin(et * 14f)) * 18f * window(et, 0.5f, 2.0f) - sin(flip * 3.14f) * 40f
            val s = k(9f) + clamp01(et / 0.5f) * 21f + sin(flip * 3.14f) * 60f
            unit(x, y, s, flip * 360f + sin(et * 14f) * 8f * window(et, 0.5f, 2.0f) - peek * 15f) { ginger(sin(t * 12f) * 0.25f * peek) }
        }, buzz = listOf(Triple(0.5f, 1400L, 40), Triple(2.4f, 60L, 230))),

        // 8 ---------------------------------------------------------------- snowman builds himself
        Gift("Снеговик", WHITE, 4.4f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { snowman() } }, egg = { et, gx, gy, _ ->
            val back = 1f - smooth((et - 3.8f) / 0.5f)
            gate(back) {
                val drops = listOf(0.2f to 0f, 0.55f to 0f, 0.9f to 0f)
                val ys = listOf(190f, 145f, 108f)
                val rs = listOf(42f, 32f, 24f)
                for (i in 0..2) {
                    val d = drops[i].first
                    val fallY = lerp(-60f, ys[i], easeIn((et - d) / 0.35f)) - spring(et - d - 0.35f, 16f, 5f) * 10f
                    gate(step(et - d), CX, ys[i]) { ball(k(CX), fallY, k(rs[i]) * (1f - spring(et - d - 0.35f, 16f, 5f) * 0.15f), WHITE) }
                }
                gate(step(et - 1.4f)) {
                    circle(CX - 8f, 102f, 3f, BLACK); circle(CX + 8f, 102f, 3f, BLACK)
                    val nose = bump(et, 1.6f, 2.0f, 2.4f, 2.8f)
                    val ns = nose * 4f + 1f
                    at(lerp(CX + 4f, CX + 60f, nose), lerp(112f, 140f, nose), k(0f) + nose * 200f, ns, ns) { line(k(0f), k(0f), k(22f), k(3f), 7f, ORANGE) }
                    box(CX - 18f, 64f, 36f, 18f, 3f, BLACK)
                    box(CX - 27f, 80f, 54f, 6f, 3f, BLACK)
                }
            }
        }, buzz = listOf(Triple(0.55f, 40L, 200), Triple(0.9f, 40L, 200), Triple(1.25f, 40L, 200), Triple(2.4f, 40L, 160))),

        // 9 ---------------------------------------------------------------- candy cane propeller
        Gift("Леденец", RED, 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { cane() } }, egg = { et, gx, gy, _ ->
            fun px(tt: X): X { val q = clamp01((tt - 0.5f) / 2.1f); return sin(q * (TAU * 1.5f) + 0.3f) * (q * 0.7f + 0.3f) * (210f * M) + CX }
            fun py(tt: X): X { val q = clamp01((tt - 0.5f) / 2.1f); return sin(q * (TAU * 3f)) * (q * 0.7f + 0.3f) * 80f + CY - (1f - q) * 20f }
            gate(1f - step(et - 0.5f)) { unit(k(gx), k(gy), et * 10f + 10f, et * 1700f) { cane() } }
            gate(window(et, 0.5f, 2.6f)) {
                for (j in 1..16) line(px(et - j * 0.025f), py(et - j * 0.025f), px(et - (j - 1) * 0.025f), py(et - (j - 1) * 0.025f), 10f - j * 0.4f, if (j % 2 == 0) RED else WHITE)
                unit(px(et), py(et), k(24f), et * 1400f) { cane() }
            }
            gate(window(et, 2.6f, 3.0f)) { val q = easeOut((et - 2.6f) / 0.4f); unit(lerp(px(k(2.6f)), k(CX), q), lerp(py(k(2.6f)), k(CY), q), q * 60f + 24f, et * 1400f) { cane() } }
            gate(window(et, 3.0f, 3.12f), CX, CY) { box(0f, 0f, W, H, 0f, 0x99FFFFFF.toInt()) }
            gate(step(et - 3.0f)) {
                val tt = et - 3.0f
                val r = rnd(21)
                for (i in 0 until 26) {
                    val vx = (r.nextFloat() - 0.5f) * 520f
                    val vy = -200f - r.nextFloat() * 260f
                    val z = r.nextFloat()
                    val fl = H - 14f - z * 10f
                    val y = min(tt * vy + tt * tt * 700f + CY, fl)
                    if (i % 4 == 0) unit(tt * vx + CX, y, k(9f + z * 6f), tt * vx * 3f) { cane() }
                    else ball(tt * vx + CX, y, k(3f + z * 3f), listOf(RED, WHITE, Kit.GREEN)[i % 3])
                }
            }
        }, buzz = listOf(Triple(0.5f, 2000L, 50), Triple(3.0f, 80L, 255))),

        // 10 --------------------------------------------------------------- aurora out of a jar
        Gift("Северное сияние", 0xFF7CFF8A.toInt(), 4.6f, hero = { x, y, s, t -> unit(x, y, s * 10f) { jar(t) } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, 190f, 34f, 0.5f, 4.6f)
            val sky = bump(et, 0.9f, 1.8f, 3.3f, 4.0f)
            gate(sky) {
                box(k(0f), k(0f), k(W), k(H), 0f, 0x66000814)
                for (b in 0 until 3) for (i in 0 until 12) {
                    val x = i * 48f - 20f
                    val y = sin(t * 0.8f + i * 0.5f + b * 2f) * 18f + 60f + b * 26f
                    circle(k(x) + sin(t + b) * 20f, y, sky * (34f - b * 6f), if (b == 1) 0x339C7DFF else 0x337CFF8A)
                }
                val r = rnd(2)
                for (i in 0 until 14) spark(k(r.nextFloat() * W), k(r.nextFloat() * 120f), k(1f) + step(sin(t * 3f + i)) * 0.8f, WHITE)
            }
            unit(p.x, p.y, p.s) {
                box(-0.6f, -0.45f, 1.2f, 1.45f, 0.25f, 0x553A6A9A)
                circle(k(0f), k(0.2f), k(0.45f) * (1f - sky * 0.6f), 0x667CFF8A)
                box(-0.5f, -0.4f, 0.12f, 1.2f, 0.06f, 0x44FFFFFF)
                val lid = bump(et, 0.7f, 1.0f, 3.6f, 4.0f)
                at(lid * 0.5f, lid * -1.6f, lid * 40f) { box(-0.68f, -0.7f, 1.36f, 0.3f, 0.08f, GREY) }
            }
        }, buzz = listOf(Triple(0.8f, 40L, 180), Triple(1.0f, 1500L, 30))),

        // 11 --------------------------------------------------------------- skates draw a snowflake
        Gift("Коньки", WHITE, 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { skate() } }, egg = { et, gx, gy, _ ->
            val q = u(et, 0.5f, 3.3f)
            fun rx(v: Float) = kotlin.math.cos(3f * v) * kotlin.math.cos(v) * 150f * M + CX
            fun ry(v: Float) = kotlin.math.cos(3f * v) * kotlin.math.sin(v) * 100f + CY
            val trail = 1f - smooth((et - 3.6f) / 0.6f)
            gate(trail) {
                for (i in 0 until 36) {
                    val v0 = i / 36f * PI.toFloat()
                    val v1 = (i + 1) / 36f * PI.toFloat()
                    gate(step(q - i / 36f), rx(v0), ry(v0)) { line(k(rx(v0)), k(ry(v0)), k(rx(v1)), k(ry(v1)), 3f, 0xCCDDF4FF.toInt()) }
                }
            }
            val vv = q * PI.toFloat()
            val sx = lerp(k(gx), cos(vv * 3f) * cos(vv) * (150f * M) + CX, clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.6f)))
            val sy = lerp(k(gy), cos(vv * 3f) * sin(vv) * 100f + CY - 18f, clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.6f)))
            unit(sx, sy, k(9f) + clamp01(et / 0.5f) * (1f - smooth((et - 3.6f) / 0.6f)) * 15f, sin(et * 8f) * 15f) { skate() }
            gate(window(et, 3.3f, 3.8f)) { val r = rnd(6); for (i in 0 until 12) spark(k(rx(r.nextFloat() * 3.14f)), k(ry(r.nextFloat() * 3.14f)), k(2.5f), WHITE) }
        }, buzz = listOf(Triple(0.5f, 2800L, 35), Triple(3.3f, 40L, 200))),

        // 12 --------------------------------------------------------------- Santa's hat on the number
        Gift("Шапка Деда Мороза", RED, 4.0f, hero = { x, y, s, t -> unit(x, y, s * 10f) { hat(sin(t * 4f) * 0.05f) } }, egg = { et, gx, gy, _ ->
            val q = u(et, 0.2f, 0.9f)
            val back = smooth((et - 3.3f) / 0.6f)
            val x = lerp(lerp(k(gx), k(70f), easeOut(q)), k(gx), back)
            val y = lerp(lerp(k(gy), k(70f), easeOut(q)), k(gy), back) - sin(q * 3.14f) * 80f
            val s = lerp(lerp(9f, 40f, q), k(9f), back)
            unit(x, y + spring(et - 0.9f, 14f, 4f) * 8f, s, (1f - q) * 360f + spring(et - 0.9f, 14f, 4f) * 10f) { hat(spring(et - 0.9f, 10f, 1.6f) * 0.5f) }
        }, buzz = listOf(Triple(0.9f, 50L, 220), Triple(1.2f, 20L, 120), Triple(1.5f, 20L, 90))),

        // 13 --------------------------------------------------------------- Rudolph's nose: a torch in the dark
        Gift("Олень", 0xFFC8956A.toInt(), 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f) { deer(sin(t * 5f)) } }, egg = { et, gx, gy, t ->
            val dark = bump(et, 0.5f, 0.9f, 3.6f, 4.1f)
            gate(dark) { box(0f, 0f, W, H, 0f, 0xE6050508.toInt()) }
            val p = Path(et, gx, gy, 90f * M, 150f, 40f, 0.5f, 4.4f)
            // the beam sweeps over the widget
            gate(dark) {
                val a = sin((et - 0.9f) * 1.6f) * 0.7f
                for (i in 1..9) {
                    val d = i * 40f
                    circle(p.x + cos(a) * d, p.y + 14f + sin(a) * d, k(6f + i * 7f), 0x26FF6050)
                }
            }
            unit(p.x, p.y, p.s) { deer(step(sin(t * 10f)) * dark * 0.6f) }
        }, buzz = listOf(Triple(0.5f, 30L, 160), Triple(0.9f, 2600L, 25))),

        // 14 --------------------------------------------------------------- the present: light and ribbons
        Gift("Подарок", Kit.GREEN, 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { present() } }, egg = { et, gx, gy, _ ->
            val p = Path(et, gx, gy, CX, 170f, 34f, 0.6f, 4.6f)
            val open = bump(et, 0.9f, 1.05f, 3.4f, 3.8f)
            gate(open) {
                for (kk in 0 until 9) {
                    val a = -PI.toFloat() / 2f + (kk - 4) * 0.22f
                    line(p.x, p.y - 20f, p.x + kotlin.math.cos(a) * 400f, p.y + kotlin.math.sin(a) * 400f, 18f, 0x22FFE696)
                }
                for (rb in 0 until 4) {
                    val dir = if (rb % 2 == 0) 1f else -1f
                    val len = u(et, 1.0f, 2.2f) * (1f - smooth((et - 3.0f) / 0.5f))
                    for (q in 0 until 24) {
                        val t0 = q / 24f
                        val t1 = (q + 1) / 24f
                        fun pt(tq: Float) = floatArrayOf(kotlin.math.cos(dir * (tq * 9f + rb)) * tq * 260f + dir * tq * 60f, -20f - tq * 120f + kotlin.math.sin(dir * (tq * 9f + rb)) * tq * 70f)
                        val a0 = pt(t0)
                        val a1 = pt(t1)
                        gate(step(len - t0), 0f, 0f) { line(p.x + a0[0], p.y + a0[1], p.x + a1[0], p.y + a1[1], 6f, SPARKS[rb]) }
                    }
                }
            }
            val shake = window(et, 0.4f, 0.9f) * sin(et * 70f) * 4f
            val lid = easeOut((et - 0.9f) / 0.7f) * step(et - 0.9f) * (1f - smooth((et - 3.3f) / 0.5f))
            unit(p.x + shake, p.y, p.s) { present(lid * 4f, lid * 300f) }
        }, buzz = listOf(Triple(0.4f, 500L, 90), Triple(0.9f, 60L, 255), Triple(1.0f, 1200L, 30))),

        // 15 --------------------------------------------------------------- cocoa: marshmallows, a steam snowflake
        Gift("Какао", 0xFF8A4A2A.toInt(), 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f) { cocoa(t) } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, 175f, 40f, 0.5f, 4.4f)
            unit(p.x, p.y, p.s) { cocoa(t) }
            for (i in 0 until 3) {
                val d = 0.6f + i * 0.3f
                val fy = lerp(-30f, 155f, easeIn((et - d) / 0.35f))
                gate(window(et, d, d + 0.35f), CX, 155f) { ball(k(CX - 15f + i * 15f), fy, k(9f), if (i == 1) 0xFFFFE0F0.toInt() else WHITE) }
                gate(window(et, d + 0.35f, d + 0.8f)) {
                    val tt = et - d - 0.35f
                    for (j in 0 until 5) spark(k(CX - 15f + i * 15f) + (j - 2) * 30f * tt, tt * tt * 300f - tt * 140f + 155f, k(3f), 0xFF6A3A1A.toInt())
                }
            }
            // the steam curls up and becomes a snowflake that floats away
            gate(window(et, 1.6f, 2.6f)) {
                for (i in 0 until 10) {
                    val s0 = (et - 1.6f) - i * 0.05f
                    circle(sin(s0 * 6f + i) * 25f + CX, k(130f) - s0 * 90f, step(s0) * (k(5f) + s0 * 6f), 0x55FFFFFF)
                }
            }
            gate(window(et, 2.5f, 4.0f)) { unit(k(CX) + sin(et * 2f) * 20f, k(80f) - (et - 2.5f) * 60f, u(et, 2.5f, 2.8f) * 40f, et * 40f) { snowflake(WHITE) } }
        }, buzz = listOf(Triple(0.95f, 30L, 160), Triple(1.25f, 30L, 160), Triple(1.55f, 30L, 160))),

        // 16 --------------------------------------------------------------- snow globe: the widget turns upside down
        Gift("Снежный шар", 0xFF6A9ACA.toInt(), 4.4f, hero = { x, y, s, t -> unit(x, y, s * 11f) { globe(t) } }, stage = { et ->
            Triple(k(1f), k(1f), bump(et, 0.6f, 1.3f, 3.0f, 3.8f) * 180f)
        }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, CY, 50f, 0.5f, 4.4f)
            unit(p.x + window(et, 0.3f, 0.7f) * sin(et * 60f) * 5f, p.y, p.s) { globe(t * 4f) }
            gate(window(et, 1.0f, 3.9f)) {
                val r = rnd(13)
                for (i in 0 until 40) {
                    val x0 = r.nextFloat() * W
                    val sp = 40f + r.nextFloat() * 50f
                    spark(sin(t * 1.5f + i) * 10f + x0, ((et - 1f) * sp + r.nextFloat() * H) % H, k(1.5f + r.nextFloat() * 2.5f), WHITE)
                }
            }
        }, buzz = listOf(Triple(0.3f, 400L, 120), Triple(1.3f, 40L, 200), Triple(3.8f, 40L, 200))),

        // 17 --------------------------------------------------------------- sparkler writes the new year
        Gift("Бенгальский огонь", YELLOW, 4.6f, hero = { x, y, s, t -> unit(x, y, s * 10f) { sparkler(t) } }, egg = { et, gx, gy, t ->
            // the year in strokes of light, written one after another, then the sparks rain off them
            val strokes = yearStrokes(nextYear)
            val q = u(et, 0.6f, 2.8f)
            val n = strokes.size
            val burn = 1f - smooth((et - 3.4f) / 0.8f)
            gate(burn) {
                strokes.forEachIndexed { i, s ->
                    gate(step(q - i / n.toFloat()), s[0], s[1]) {
                        line(k(s[0]), k(s[1]), k(s[2]), k(s[3]), 7f, 0x55FFD34D)
                        line(k(s[0]), k(s[1]), k(s[2]), k(s[3]), 3f, 0xFFFFF2C0.toInt())
                    }
                }
            }
            // where the tip is now
            var tx: X = k(gx)
            var ty: X = k(gy)
            strokes.forEachIndexed { i, s ->
                val local = clamp01(q * n.toFloat() - i)
                val on = window(q * n.toFloat() - i, 0f, 1f)
                tx = tx + on * (lerp(s[0], s[2], local) - tx)
                ty = ty + on * (lerp(s[1], s[3], local) - ty)
            }
            gate(window(et, 0.4f, 3.0f)) {
                for (i in 0 until 8) { val a = t * 11f + i * 0.8f; line(tx, ty, tx + cos(a) * 16f, ty + sin(a) * 16f, 1.5f, YELLOW) }
                glow(tx, ty, k(5f), YELLOW)
            }
            gate(window(et, 2.8f, 4.2f)) {
                val r = rnd(17)
                for (i in 0 until 26) {
                    val s = strokes[i % n]
                    val tt = et - 2.8f - r.nextFloat() * 0.4f
                    spark(k((s[0] + s[2]) / 2f) + tt * (r.nextFloat() - 0.5f) * 40f, k((s[1] + s[3]) / 2f) + tt * tt * 160f, step(tt) * 2.2f, YELLOW)
                }
            }
        }, buzz = listOf(Triple(0.6f, 2200L, 30), Triple(2.8f, 40L, 180))),

        // 18 --------------------------------------------------------------- sled rush and a tumble
        Gift("Санки", RED, 4.2f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { sled() } }, egg = { et, gx, gy, _ ->
            val q = u(et, 0.4f, 3.2f)
            val jump = bump(et, 1.8f, 2.2f, 2.3f, 2.7f)
            val x = lerp(-60f, W + 60f, q)
            val y = lerp(60f, 215f, smooth(q)) - jump * 70f
            gate(window(et, 0.4f, 3.4f)) {
                val r = rnd(19)
                for (i in 0 until 16) {
                    val lag = i * 0.03f
                    spark(lerp(-60f, W + 60f, u(et - lag, 0.4f, 3.2f)) + (r.nextFloat() - 0.5f) * 10f, lerp(60f, 225f, smooth(u(et - lag, 0.4f, 3.2f))) - r.nextFloat() * 8f, k(2f + r.nextFloat() * 3f) * (1f - i / 16f), WHITE)
                }
                unit(x, y, k(30f), smooth((et - 1.8f) / 0.9f) * 360f + 15f) { sled() }
            }
            gate(window(et, 3.4f, 4.2f)) { unit(lerp(W + 30f, gx, u(et, 3.4f, 4.1f)), lerp(40f, gy, u(et, 3.4f, 4.1f)), lerp(30f, 9f, u(et, 3.4f, 4.1f))) { sled() } }
        }, buzz = listOf(Triple(0.4f, 1400L, 50), Triple(2.7f, 70L, 255))),

        // 19 --------------------------------------------------------------- pine cone opens like a flower
        Gift("Шишка", BROWN, 4.2f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { cone() } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, CY, 46f, 0.5f, 4.2f)
            val open = bump(et, 0.8f, 1.6f, 2.9f, 3.6f)
            gate(open) { glow(p.x, p.y, open * 30f, YELLOW) }
            for (i in 0 until 14) {
                val a = i / 14f * TAU
                val ring = if (i % 2 == 0) 0.5f else 0.85f
                at(p.x + cos(open * 0f + a) * (open * ring * 2.2f + ring * 0.35f) * p.s, p.y + sin(k(a)) * (open * ring * 2.2f + ring * 0.35f) * p.s, k(a * 57.3f) + open * 60f, p.s * 0.32f, p.s * 0.45f) { ball(0f, 0f, 1f, if (i % 2 == 0) BROWN else 0xFF9A6A3A.toInt()) }
            }
            gate(1f - open, CX, CY) { unit(p.x, p.y, p.s) { cone() } }
            gate(window(et, 1.6f, 3.4f)) {
                val r = rnd(23)
                for (i in 0 until 10) {
                    val tt = et - 1.6f - i * 0.12f
                    val vx = (r.nextFloat() - 0.5f) * 200f
                    ball(p.x + tt * vx, min(p.y + tt * tt * 500f - tt * 120f, k(H - 18f)), step(tt) * 7f, 0xFFB07840.toInt())
                }
            }
        }, buzz = listOf(Triple(0.8f, 600L, 60), Triple(1.6f, 1000L, 40))),

        // 20 --------------------------------------------------------------- ornament: a disco ball
        Gift("Ёлочный шар", RED, 4.4f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { ornament() } }, egg = { et, gx, gy, t ->
            val grow = easeOut(et / 0.7f) * (1f - smooth((et - 3.5f) / 0.7f))
            val x = lerp(k(gx), k(300f * M), grow)
            val y = lerp(k(gy), k(128f), grow)
            val r = grow * 70f + 9f
            val on = bump(et, 0.6f, 0.9f, 3.2f, 3.6f)
            gate(on) {
                box(0f, 0f, W, H, 0f, 0x8C000000.toInt())
                val rs = rnd(3)
                for (i in 0 until 22) {
                    val a = et * (1.1f + rs.nextFloat() * 0.6f) + rs.nextFloat() * TAU
                    val d = 80f + rs.nextFloat() * 260f
                    at(x + cos(a) * (d * 1.3f), y + sin(a) * (d * 0.5f), null, k(16f), k(9f)) { circle(0f, 0f, 1f, listOf(0x99FFFFFF.toInt(), 0x99FFD34D.toInt(), 0x994DD9FF.toInt(), 0x99F2382C.toInt())[i % 4]) }
                }
            }
            ball(x, y, r, 0xFFB9B9C8.toInt())
            gate(step(grow - 0.3f)) {
                for (la in -3..3) {
                    val phi = la / 4f * PI.toFloat() / 2f
                    val n = maxOf(4, (10 * kotlin.math.cos(phi)).toInt())
                    for (kk in 0 until n) {
                        val th = et * 1.8f + kk * (TAU / n)
                        val front = step(cos(th))
                        val bright = step(cos(th - 0.8f) - 0.8f)
                        gate(front) { box(x + sin(th) * (r * kotlin.math.cos(phi)) - r * 0.05f, y + r * kotlin.math.sin(phi) - r * 0.06f, r * 0.1f, r * 0.12f, 1f, 0xCCDADAE6.toInt()) }
                        gate(front * bright) { circle(x + sin(th) * (r * kotlin.math.cos(phi)), y + r * kotlin.math.sin(phi), r * 0.08f, 0xFFFFFFFF.toInt()) }
                    }
                }
            }
        }, buzz = listOf(Triple(0.6f, 2400L, 25))),

        // 21 --------------------------------------------------------------- icicle drips, breaks, grows back
        Gift("Сосулька", 0xFFBDE6FF.toInt(), 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { icicle() } }, egg = { et, gx, gy, _ ->
            val broken = window(et, 2.4f, 3.7f)
            val grow = easeOut(et / 0.6f) * (1f - smooth((et - 4.1f) / 0.4f))
            val regrow = clamp01((et - 3.7f) / 0.4f)
            gate((1f - broken) * (step(2.4f - et) + regrow), CX, 30f) {
                unit(lerp(k(gx), k(CX), grow), lerp(k(gy), k(70f), grow) + window(et, 2.0f, 2.4f) * sin(et * 80f) * 2f, lerp(9f, 46f, grow)) { icicle() }
            }
            // a drop falls into a puddle
            gate(window(et, 0.9f, 1.5f)) { ball(k(CX + 4f), lerp(118f, 230f, easeIn(u(et, 0.9f, 1.4f))), k(6f), 0xFFBDE6FF.toInt()) }
            gate(window(et, 1.4f, 2.6f)) { for (i in 0 until 3) at(CX + 4f, 232f, null, k(1f), k(0.25f)) { ring(k(0f), k(0f), (et - 1.4f - i * 0.15f) * 120f, 2f, 0x99BDE6FF.toInt()) } }
            // it breaks into shards
            gate(broken) {
                val r = rnd(29)
                for (i in 0 until 10) {
                    val tt = et - 2.4f
                    val vx = (r.nextFloat() - 0.5f) * 220f
                    at(k(CX) + tt * vx, k(70f + i * 8f) + tt * tt * 400f, tt * (r.nextFloat() * 600f)) { box(-4f, -9f, 8f, 18f, 2f, 0xCCBDE6FF.toInt()) }
                }
            }
        }, buzz = listOf(Triple(1.4f, 20L, 140), Triple(2.4f, 60L, 255))),

        // 22 --------------------------------------------------------------- garland runs round the edge
        Gift("Гирлянда", YELLOW, 4.2f, hero = { x, y, s, t -> unit(x, y, s * 12f) { garland(t) } }, egg = { et, _, _, _ ->
            val n = 30
            for (i in 0 until n) {
                val p = i / n.toFloat() * (2 * (W + H))
                val (x, y) = when {
                    p < W -> p to 10f
                    p < W + H -> (W - 10f) to (p - W)
                    p < 2 * W + H -> (W - (p - W - H)) to (H - 10f)
                    else -> 10f to (H - (p - 2 * W - H))
                }
                val pop = clamp01((et - i * 0.02f) / 0.2f) * (1f - clamp01((et - 3.4f - (n - i) * 0.015f) / 0.2f))
                val run = step(sin(et * et * 2.5f - i * 0.9f))
                gate(pop * run, x, y) { glow(k(x), k(y), k(6f), SPARKS[i % 4]) }
                gate(pop * (1f - run), x, y) { ball(x, y, 6f, Ink.shade(SPARKS[i % 4], -0.5f), shadow = false) }
            }
        }, buzz = listOf(Triple(0.1f, 600L, 50), Triple(1.5f, 1800L, 30))),

        // 23 --------------------------------------------------------------- stocking spills the month's gifts
        Gift("Носок для подарков", RED, 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f, k(-10f)) { stocking() } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX + 120f * M, 120f, 40f, 0.5f, 4.6f)
            val puff = bump(et, 0.5f, 0.8f, 0.9f, 1.1f)
            unit(p.x, p.y, p.s * (puff * 0.25f + 1f), k(-10f) + sin(et * 20f) * 5f * window(et, 0.5f, 1.1f)) { stocking() }
            val r = rnd(31)
            val minis = listOf<Ink.() -> Unit>({ mandarin() }, { ornament() }, { star() }, { bell() }, { ornament(Kit.BLUE) }, { mandarin() }, { star(YELLOW) }, { ornament(GOLD) })
            minis.forEachIndexed { i, mini ->
                val d = 1.1f + i * 0.12f
                val tt = et - d
                val vx = -80f - r.nextFloat() * 220f
                val land = 170f + r.nextFloat() * 60f
                val back = smooth((et - 3.6f) / 0.6f)
                gate(step(tt)) {
                    unit(lerp(min(tt * vx, k(0f)) * 1f + (CX + 110f * M), k(CX + 110f * M), back), lerp(min(tt * tt * 600f - tt * 260f + 100f, k(land)), k(100f), back), lerp(12f, 4f, back) * (1f + min(tt, k(0.6f)) * 1.3f), tt * 300f) { mini() }
                }
            }
        }, buzz = listOf(Triple(0.5f, 500L, 90), Triple(1.1f, 900L, 40))),

        // 24 --------------------------------------------------------------- cuckoo clock: time runs on
        Gift("Часы с кукушкой", BROWN, 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f) { cuckoo(t) } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX, CY + 10f, 48f, 0.5f, 4.4f)
            val fast = window(et, 0.5f, 3.6f)
            unit(p.x, p.y, p.s) {
                line(k(0f), k(0.6f), sin(t * 3f) * 0.35f, k(1.05f), 0.06f, Kit.GOLD_DARK)
                box(-0.65f, -0.5f, 1.3f, 1.15f, 0.08f, BROWN)
                line(k(-0.85f), k(-0.35f), k(0f), k(-1.05f), 0.2f, Kit.BROWN_DARK)
                line(k(0.85f), k(-0.35f), k(0f), k(-1.05f), 0.2f, Kit.BROWN_DARK)
                circle(0f, 0.1f, 0.42f, WHITE)
                at(k(0f), k(0.1f), t * 30f + fast * et * et * 900f) { line(k(0f), k(0f), k(0f), k(-0.3f), 0.07f, BLACK) }
                at(k(0f), k(0.1f), t * 2.5f + fast * et * et * 80f) { line(k(0f), k(0f), k(0.22f), k(0f), 0.08f, BLACK) }
                box(-0.15f, -0.68f, 0.3f, 0.25f, 0.05f, BLACK)
                // the cuckoo pops out three times
                for (c in 0 until 3) {
                    val d = 1.4f + c * 0.6f
                    val pop = bump(et, d, d + 0.12f, d + 0.35f, d + 0.5f)
                    gate(pop, 0f, -0.55f) {
                        ball(k(0f), k(-0.55f) - pop * 0.1f, k(0.16f) * (pop * 1.5f + 0.5f), YELLOW, shadow = false)
                        line(k(0.12f), k(-0.6f), k(0.3f), k(-0.62f), 0.06f, ORANGE)
                    }
                }
            }
            for (c in 0 until 3) {
                val d = 1.4f + c * 0.6f
                gate(window(et, d, d + 0.5f)) { at(p.x + 60f, p.y - 70f - c * 6f, null, u(et, d, d + 0.15f) * 1.2f + 0.3f) { words("КУ-КУ", 0f, 0f, 18f, YELLOW, anchor = 0f, bold = true) } }
            }
        }, buzz = listOf(Triple(0.5f, 900L, 40), Triple(1.4f, 40L, 200), Triple(2.0f, 40L, 200), Triple(2.6f, 40L, 200))),

        // 25 --------------------------------------------------------------- star: a comet, then fireworks
        Gift("Звезда", GOLD, 5.8f, hero = { x, y, s, t -> unit(x, y, s * 10f, t * 30f) { star() } }, egg = { et, gx, gy, _ ->
            gate(1f - step(et - 1.4f)) {
                val q = smooth(et / 1.4f)
                for (j in 0 until 10) {
                    val qj = smooth((et - j * 0.04f) / 1.4f)
                    spark(cos(qj * (TAU * 1.2f)) * (qj * 160f * M) + CX, sin(qj * (TAU * 1.2f)) * (qj * 60f) + 120f, k(5f - j * 0.4f), YELLOW)
                }
                val sx = lerp(k(gx), cos(q * (TAU * 1.2f)) * (q * 160f * M) + CX, smooth(et / 0.4f))
                val sy = lerp(k(gy), sin(q * (TAU * 1.2f)) * (q * 60f) + 120f, smooth(et / 0.4f))
                unit(sx, sy, et * 6f + 12f, et * 480f) { star() }
            }
            fireworks(et - 1.2f, 31)
        }, buzz = listOf(Triple(1.9f, 40L, 220), Triple(2.25f, 40L, 220), Triple(2.6f, 40L, 220), Triple(2.95f, 40L, 220), Triple(3.3f, 40L, 220), Triple(3.6f, 120L, 255))),

        // 26 --------------------------------------------------------------- rocket launch and a falling star
        Gift("Ракета", WHITE, 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f, k(20f)) { rocket() } }, egg = { et, gx, gy, t ->
            val go = easeIn(u(et, 1.2f, 2.0f))
            val x = lerp(k(gx), k(CX), easeOut(et / 0.5f))
            val y = lerp(k(gy), k(200f), easeOut(et / 0.5f)) - go * 360f
            val shake = window(et, 0.5f, 1.2f) * sin(et * 80f) * 2f
            gate(window(et, 0.5f, 2.6f)) {
                val r = rnd(37)
                for (i in 0 until 14) {
                    val tt = et - 0.5f - i * 0.1f
                    circle(k(CX) + (r.nextFloat() - 0.5f) * 30f * (1f + max(tt, k(0f)) * 2f), min(y + 40f + max(tt, k(0f)) * 20f, k(240f)) + i * 2f, step(tt) * (k(8f) + tt * 14f), 0x66C9C9D1)
                }
            }
            gate(1f - step(et - 2.1f)) {
                gate(step(et - 1.2f), CX, 220f) { glow(x, y + 30f, k(8f) + sin(t * 30f) * 2f, ORANGE) }
                unit(x + shake, y, lerp(9f, 30f, easeOut(et / 0.5f))) { rocket() }
            }
            // a second later it comes back as a falling star
            gate(window(et, 3.0f, 4.2f)) {
                val q = u(et, 3.0f, 4.0f)
                for (j in 0 until 10) spark(lerp(W + 20f, gx, u(et - j * 0.03f, 3.0f, 4.0f)), lerp(-20f, gy, u(et - j * 0.03f, 3.0f, 4.0f)), k(5f - j * 0.4f), YELLOW)
                unit(lerp(W + 20f, gx, q), lerp(-20f, gy, q), k(12f), et * 400f) { star() }
            }
        }, buzz = listOf(Triple(0.5f, 700L, 80), Triple(1.2f, 800L, 200), Triple(4.0f, 40L, 200))),

        // 27 --------------------------------------------------------------- drum: the count jumps to the beat
        Gift("Барабан", RED, 4.2f, hero = { x, y, s, _ -> unit(x, y, s * 10f) { drum() } }, stage = { et ->
            var j: X = k(0f)
            for ((i, d) in BEATS.withIndex()) j = j + spring(et - d, 20f, 7f) * (if (i == BEATS.size - 1) 0.12f else 0.04f)
            Triple(1f + j * 0.5f, 1f - j, k(0f))
        }, egg = { et, gx, gy, _ ->
            val p = Path(et, gx, gy, 400f * M, 175f, 40f, 0.4f, 4.2f)
            var hit: X = k(0f)
            for (d in BEATS) hit = hit + bump(et, d - 0.08f, d, d, d + 0.1f)
            unit(p.x, p.y, p.s) {
                circle(0.1f, 0.85f, 0.75f, Ink.SHADOW)
                box(-0.82f, -0.35f, 1.64f, 1.1f, 0.1f, RED)
                for (i in 0 until 4) { val x = -0.8f + i * 0.53f; line(k(x), k(-0.3f), k(x + 0.27f), k(0.7f), 0.08f, GOLD); line(k(x + 0.27f), k(0.7f), k(x + 0.53f), k(-0.3f), 0.08f, GOLD) }
                at(0f, -0.35f, null, k(1f), k(0.32f)) { circle(0f, 0f, 0.82f, 0xFFE8E2D6.toInt()); ring(k(0f), k(0f), k(0.82f), 0.12f, GOLD) }
                at(k(-0.6f), k(-0.9f), hit * 40f - 10f) { line(k(0f), k(0f), k(0.5f), k(0.5f), 0.1f, BROWN) }
                at(k(0.6f), k(-0.9f), hit * -40f + 10f) { line(k(0f), k(0f), k(-0.45f), k(0.45f), 0.1f, BROWN) }
            }
            for (d in BEATS) gate(window(et, d, d + 0.6f)) { at(p.x, p.y - 14f, null, k(1f), k(0.35f)) { ring(k(0f), k(0f), (et - d) * 200f + 30f, 3f, 0x88F2382C.toInt()) } }
        }, buzz = BEATS.mapIndexed { i, d -> Triple(d, if (i == BEATS.size - 1) 80L else 35L, 255) }),

        // 28 --------------------------------------------------------------- spinning top wanders, wobbles, falls
        Gift("Юла", BLUE, 4.4f, hero = { x, y, s, t -> unit(x, y, s * 10f) { spinTop(t) } }, egg = { et, gx, gy, t ->
            val q = u(et, 0.5f, 3.0f)
            val wob = window(et, 2.6f, 3.4f) * sin(et * 30f) * (et - 2.6f) * 40f
            val fall = smooth((et - 3.2f) / 0.3f) * 80f * step(3.9f - et)
            val x = lerp(k(gx), sin(q * 9f) * (160f * M) + CX, clamp01(et / 0.5f) * (1f - smooth((et - 3.8f) / 0.5f)))
            val y = lerp(k(gy), sin(q * 13f) * 50f + 150f, clamp01(et / 0.5f) * (1f - smooth((et - 3.8f) / 0.5f)))
            gate(window(et, 0.5f, 3.0f)) {
                for (j in 1..12) {
                    val qj = u(et - j * 0.04f, 0.5f, 3.0f)
                    spark(sin(qj * 9f) * (160f * M) + CX, sin(qj * 13f) * 50f + 170f, k(5f - j * 0.3f), SPARKS[j % 5])
                }
            }
            val sp = bump(et, 0.5f, 1.2f, 2.0f, 2.6f)
            unit(x, y, k(9f) + clamp01(et / 0.5f) * (1f - smooth((et - 3.8f) / 0.5f)) * 22f, wob + fall) { spinTop(t * 4f) }
            gate(sp) { glow(x, y, sp * 18f, WHITE) }
        }, buzz = listOf(Triple(0.5f, 2600L, 35), Triple(3.3f, 60L, 220))),

        // 29 --------------------------------------------------------------- the tree grows and dresses itself
        Gift("Ёлка", GREEN, 4.6f, hero = { x, y, s, t -> unit(x, y, s * 10f) { tree(t) } }, egg = { et, gx, gy, t ->
            val grow = easeOut(u(et, 0.2f, 1.0f)) * (1f - smooth((et - 4.0f) / 0.5f)) + spring(et - 1.0f, 12f, 4f) * 0.08f
            val x = lerp(k(gx), k(CX), grow)
            val y = lerp(k(gy), k(140f), grow)
            val s = lerp(9f, 110f, grow)
            unit(x, y, s) {
                box(-0.12f, 0.75f, 0.24f, 0.25f, 0.04f, Kit.BROWN_DARK)
                val pos = listOf(0f to -0.55f, -0.2f to -0.2f, 0.2f to -0.2f, -0.4f to 0.2f, 0f to 0.15f, 0.4f to 0.2f, -0.55f to 0.6f, -0.18f to 0.55f, 0.18f to 0.55f, 0.55f to 0.6f)
                pos.forEachIndexed { i, (bx, by) -> ball(bx, by, 0.3f, if (i % 2 == 0) GREEN else 0xFF2E8A4E.toInt(), shadow = i >= 6) }
            }
            // the decorations fly in from the edges
            val spots = listOf(-0.25f to 0f, 0.3f to 0.35f, -0.3f to 0.45f, 0.1f to -0.3f, 0.35f to -0.05f, -0.05f to 0.3f, 0.45f to 0.6f, -0.5f to 0.55f)
            val r = rnd(41)
            spots.forEachIndexed { i, (bx, by) ->
                val d = 1.2f + i * 0.12f
                val q = easeOut(u(et, d, d + 0.4f))
                val sx = if (r.nextBoolean()) -20f else W + 20f
                val sy = r.nextFloat() * H
                gate(step(et - d) * (1f - step(et - 3.9f))) { ball(lerp(k(sx), x + s * bx, q), lerp(k(sy), y + s * by, q), s * 0.08f, SPARKS[i % 5]) }
            }
            gate(step(et - 2.4f) * (1f - step(et - 3.9f))) {
                unit(x, y - s * 0.92f, s * 0.22f + bump(et, 2.4f, 2.6f, 2.7f, 3.0f) * 14f, t * 60f) { star() }
                gate(window(et, 2.4f, 2.8f), CX, 30f) { circle(x, y - s * 0.92f, (et - 2.4f) * 300f, 0x55FFE08A) }
            }
        }, buzz = listOf(Triple(0.2f, 800L, 60), Triple(1.2f, 900L, 30), Triple(2.4f, 60L, 230))),

        // 30 --------------------------------------------------------------- sky lanterns rise
        Gift("Небесный фонарик", ORANGE, 4.8f, hero = { x, y, s, t -> unit(x, y, s * 10f) { lantern(t) } }, egg = { et, gx, gy, t ->
            gate(window(et, 0f, 4.4f)) {
                box(k(0f), k(0f), k(W), k(H), 0f, 0x55000008)
                val r = rnd(43)
                for (i in 0 until 12) {
                    val x0 = r.nextFloat() * W
                    val z = 0.4f + r.nextFloat() * 0.6f
                    val d = 0.3f + r.nextFloat() * 1.4f
                    val tt = et - d
                    unit(k(x0) + sin(t * 1.2f + i) * 12f, k(H + 30f) - tt * (60f + z * 40f), step(tt) * (16f * z), sin(t * 1.5f + i) * 6f) { lantern(t) }
                }
            }
            unit(k(gx) + sin(t * 1.2f) * 6f * step(et - 0.3f), k(gy) - easeIn(u(et, 0.3f, 4.0f)) * 300f, k(9f) + u(et, 0.3f, 1.2f) * 14f) { lantern(t) }
        }, buzz = listOf(Triple(0.3f, 2500L, 20))),

        // 31 --------------------------------------------------------------- champagne: the cork at you
        Gift("Шампанское", 0xFF1E4A2E.toInt(), 4.6f, hero = { x, y, s, _ -> unit(x, y, s * 10f, k(10f)) { champagne() } }, egg = { et, gx, gy, t ->
            val p = Path(et, gx, gy, CX + 100f * M, 170f, 46f, 0.5f, 4.6f)
            val shake = window(et, 0.5f, 1.2f) * sin(et * 60f) * 8f
            unit(p.x, p.y, p.s, k(10f) + shake) { champagne() }
            // the cork comes at you, spinning
            gate(window(et, 1.2f, 2.0f)) {
                val q = u(et, 1.2f, 2.0f)
                unit(lerp(CX + 100f * M + 5f, CX - 40f, q), lerp(120f, 90f, q) - sin(q * 3.14f) * 50f, q * q * 140f + 6f, q * 900f) { box(-0.5f, -0.6f, 1f, 1.2f, 0.25f, 0xFFD8B080.toInt()) }
            }
            // a fountain of foam and bubbles
            gate(window(et, 1.2f, 4.2f)) {
                val r = rnd(47)
                for (i in 0 until 30) {
                    val d = 1.2f + r.nextFloat() * 1.6f
                    val tt = et - d
                    val vx = -40f - r.nextFloat() * 120f
                    spark(k(CX + 100f * M + 4f) + tt * vx, k(118f) + tt * tt * 260f - tt * (220f + r.nextFloat() * 100f), step(tt) * step(1.6f - tt) * (2f + r.nextFloat() * 4f), if (i % 3 == 0) GOLD else 0xFFFFF6DC.toInt())
                }
            }
        }, buzz = listOf(Triple(0.5f, 700L, 90), Triple(1.2f, 80L, 255), Triple(1.3f, 1400L, 30))),
    )

    /** The year as strokes of a seven-segment pen, for the sparkler to write: (x0, y0, x1, y1). */
    private fun yearStrokes(year: Int): List<FloatArray> {
        val segs = mapOf(
            '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc",
            '5' to "afgcd", '6' to "afgedc", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg",
        )
        val out = ArrayList<FloatArray>()
        val w = 40f
        val h = 70f
        val x0 = CX - 2 * (w + 20f) + 10f
        year.toString().forEachIndexed { i, ch ->
            val x = x0 + i * (w + 20f)
            val y = 60f
            for (s in segs[ch] ?: "") out += when (s) {
                'a' -> floatArrayOf(x, y, x + w, y)
                'b' -> floatArrayOf(x + w, y, x + w, y + h / 2)
                'c' -> floatArrayOf(x + w, y + h / 2, x + w, y + h)
                'd' -> floatArrayOf(x + w, y + h, x, y + h)
                'e' -> floatArrayOf(x, y + h, x, y + h / 2)
                'f' -> floatArrayOf(x, y + h / 2, x, y)
                else -> floatArrayOf(x, y + h / 2, x + w, y + h / 2)
            }
        }
        return out
    }
}
