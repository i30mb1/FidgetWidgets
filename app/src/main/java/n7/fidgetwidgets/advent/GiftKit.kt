package n7.fidgetwidgets.advent

import n7.fidgetwidgets.ink.*
import kotlin.math.PI
import kotlin.random.Random

/**
 * The gifts' shapes, each drawn in a unit box (about -1..1) so it can be placed anywhere at any
 * size with [Ink.at]. Only circles, lines and boxes: the house's glossy look comes from the ball.
 */
object Kit {
    const val GOLD = 0xFFFFC94A.toInt()
    const val GOLD_DARK = 0xFFB07A18.toInt()
    const val WHITE = 0xFFF4F4F5.toInt()
    const val ICE = 0xFFDDF4FF.toInt()
    const val RED = 0xFFF2382C.toInt()
    const val RED_DARK = 0xFFA01810.toInt()
    const val GREEN = 0xFF3BA65E.toInt()
    const val GREEN_DARK = 0xFF236B3A.toInt()
    const val BLUE = 0xFF4DD9FF.toInt()
    const val YELLOW = 0xFFFFD34D.toInt()
    const val ORANGE = 0xFFFF8A1E.toInt()
    const val BROWN = 0xFF8A5A32.toInt()
    const val BROWN_DARK = 0xFF5A3A20.toInt()
    const val GINGER = 0xFFC07830.toInt()
    const val BLACK = 0xFF1A1A20.toInt()
    const val GREY = 0xFF9A9AA4.toInt()
    const val VIOLET = 0xFF9C7DFF.toInt()
    const val PINK = 0xFFFF7AB0.toInt()
    val SPARKS = intArrayOf(RED, YELLOW, BLUE, WHITE, 0xFF7CFF8A.toInt())

    fun rnd(seed: Int) = Random(seed)
    val one = k(1f)

    fun Ink.unit(x: X, y: X, s: X, deg: X? = null, body: Ink.() -> Unit) = at(x, y, deg, s, s, body)
    fun Ink.unit(x: Float, y: Float, s: Float, deg: X? = null, body: Ink.() -> Unit) = at(k(x), k(y), deg, k(s), k(s), body)

    fun Ink.snowflake(color: Int = ICE) {
        for (i in 0 until 6) {
            val a = i * PI.toFloat() / 3f
            val cx = kotlin.math.cos(a)
            val sy = kotlin.math.sin(a)
            line(k(0f), k(0f), k(cx), k(sy), 0.16f, color)
            for (b in listOf(0.5f, 0.75f)) {
                val bx = cx * b
                val by = sy * b
                val l = 0.28f * (1.2f - b)
                line(k(bx), k(by), k(bx + kotlin.math.cos(a + 0.8f) * l), k(by + kotlin.math.sin(a + 0.8f) * l), 0.12f, color)
                line(k(bx), k(by), k(bx + kotlin.math.cos(a - 0.8f) * l), k(by + kotlin.math.sin(a - 0.8f) * l), 0.12f, color)
            }
        }
        ball(0f, 0f, 0.2f, WHITE, shadow = false)
    }

    fun Ink.star(color: Int = GOLD) {
        for (i in 0 until 5) {
            val a = -PI.toFloat() / 2f + i * 2f * PI.toFloat() / 5f
            line(k(0f), k(0f), k(kotlin.math.cos(a) * 0.82f), k(kotlin.math.sin(a) * 0.82f), 0.5f, Ink.shade(color, -0.25f))
            line(k(0f), k(0f), k(kotlin.math.cos(a) * 0.78f), k(kotlin.math.sin(a) * 0.78f), 0.38f, color)
        }
        ball(0f, 0f, 0.42f, color, shadow = false)
    }

    fun Ink.mandarin() {
        ball(0f, 0.05f, 0.92f, ORANGE)
        circle(0f, -0.82f, 0.12f, BROWN_DARK)
        ball(0.32f, -0.92f, 0.26f, GREEN, shadow = false)
    }

    fun Ink.bell() {
        circle(0.15f, 0.95f, 0.5f, Ink.SHADOW)
        box(-0.95f, 0.2f, 1.9f, 0.55f, 0.25f, GOLD_DARK)
        ball(0f, 0f, 0.72f, GOLD, shadow = false)
        box(-0.9f, 0.18f, 1.8f, 0.48f, 0.22f, GOLD)
        ball(0f, 0.86f, 0.22f, GOLD_DARK, shadow = false)
        circle(0f, -0.8f, 0.14f, GOLD_DARK)
    }

    fun Ink.penguin() {
        ball(0f, 0.15f, 0.85f, BLACK)
        circle(0f, 0.28f, 0.6f, WHITE)
        ball(0f, -0.62f, 0.5f, BLACK, shadow = false)
        circle(-0.18f, -0.68f, 0.13f, WHITE)
        circle(0.18f, -0.68f, 0.13f, WHITE)
        circle(-0.16f, -0.66f, 0.06f, BLACK)
        circle(0.2f, -0.66f, 0.06f, BLACK)
        ball(0f, -0.5f, 0.12f, ORANGE, shadow = false)
        circle(-0.3f, 1f, 0.16f, ORANGE)
        circle(0.3f, 1f, 0.16f, ORANGE)
    }

    fun Ink.candle(flicker: X) {
        box(-0.38f, -0.35f, 0.76f, 1.35f, 0.12f, RED_DARK)
        box(-0.34f, -0.35f, 0.6f, 1.3f, 0.12f, RED)
        box(-0.24f, -0.25f, 0.1f, 1.0f, 0.05f, 0x55FFFFFF)
        line(k(0f), k(-0.35f), k(0f), k(-0.5f), 0.07f, BLACK)
        glow(sin(flicker * 11f) * 0.04f, k(-0.72f) + sin(flicker * 7f) * 0.03f, k(0.2f) + sin(flicker * 13f) * 0.02f, YELLOW)
    }

    fun Ink.mitten() {
        ball(-0.72f, 0.05f, 0.36f, RED, shadow = false)
        ball(0f, -0.1f, 0.78f, RED)
        box(-0.75f, 0.55f, 1.5f, 0.45f, 0.2f, WHITE)
        circle(-0.4f, 0.75f, 0.06f, 0xFFDADAE0.toInt())
        circle(0f, 0.75f, 0.06f, 0xFFDADAE0.toInt())
        circle(0.4f, 0.75f, 0.06f, 0xFFDADAE0.toInt())
    }

    fun Ink.ginger(arm: X = k(0f)) {
        line(k(-0.45f), k(0.3f), k(-0.5f), k(0.95f), 0.34f, GINGER)
        line(k(0.45f), k(0.3f), k(0.5f), k(0.95f), 0.34f, GINGER)
        line(k(0f), k(-0.1f), k(-0.85f), k(-0.15f) - arm, 0.32f, GINGER)
        line(k(0f), k(-0.1f), k(0.85f), k(-0.15f) + arm, 0.32f, GINGER)
        ball(0f, 0.15f, 0.55f, GINGER, shadow = false)
        ball(0f, -0.62f, 0.4f, GINGER, shadow = false)
        circle(-0.13f, -0.66f, 0.06f, BLACK)
        circle(0.13f, -0.66f, 0.06f, BLACK)
        line(k(-0.14f), k(-0.5f), k(0.14f), k(-0.5f), 0.05f, WHITE)
        circle(0f, 0f, 0.07f, RED)
        circle(0f, 0.25f, 0.07f, 0xFF7CFF8A.toInt())
    }

    fun Ink.snowman() {
        ball(0f, 0.52f, 0.5f, WHITE)
        ball(0f, -0.05f, 0.38f, WHITE, shadow = false)
        ball(0f, -0.55f, 0.28f, WHITE, shadow = false)
        line(k(0f), k(-0.52f), k(0.32f), k(-0.48f), 0.1f, ORANGE)
        circle(-0.1f, -0.62f, 0.04f, BLACK)
        circle(0.1f, -0.62f, 0.04f, BLACK)
        box(-0.26f, -0.98f, 0.52f, 0.2f, 0.04f, BLACK)
        box(-0.38f, -0.8f, 0.76f, 0.07f, 0.03f, BLACK)
        circle(0f, -0.05f, 0.05f, BLACK)
        circle(0f, 0.12f, 0.05f, BLACK)
    }

    fun Ink.cane() {
        val pts = ArrayList<Pair<Float, Float>>()
        pts += 0.25f to 1f
        pts += 0.25f to -0.3f
        for (i in 1..6) { val a = i / 6f * PI.toFloat(); pts += (-0.15f + kotlin.math.cos(a) * 0.4f) to (-0.3f - kotlin.math.sin(a) * 0.4f) }
        for (i in 0 until pts.size - 1) line(k(pts[i].first + 0.06f), k(pts[i].second + 0.08f), k(pts[i + 1].first + 0.06f), k(pts[i + 1].second + 0.08f), 0.36f, Ink.SHADOW)
        for (i in 0 until pts.size - 1) line(k(pts[i].first), k(pts[i].second), k(pts[i + 1].first), k(pts[i + 1].second), 0.32f, WHITE)
        // red stripes: short pieces along the cane
        for (i in 0 until pts.size - 1) {
            val (ax, ay) = pts[i]
            val (bx, by) = pts[i + 1]
            val n = if (i == 0) 4 else 1
            for (j in 0 until n) {
                val u0 = (j + 0.2f) / n
                val u1 = (j + 0.6f) / n
                line(k(ax + (bx - ax) * u0), k(ay + (by - ay) * u0), k(ax + (bx - ax) * u1), k(ay + (by - ay) * u1), 0.3f, RED)
            }
        }
        line(k(0.18f), k(0.85f), k(0.18f), k(-0.25f), 0.06f, 0x88FFFFFF.toInt())
    }

    fun Ink.jar(t: X) {
        box(-0.6f, -0.45f, 1.2f, 1.45f, 0.25f, 0x553A6A9A)
        circle(sin(t * 1.3f) * 0.2f, k(0.2f), k(0.45f), 0x667CFF8A)
        circle(sin(t * 1.1f + 2f) * 0.25f, k(0.45f), k(0.35f), 0x669C7DFF.toInt())
        box(-0.5f, -0.4f, 0.12f, 1.2f, 0.06f, 0x44FFFFFF)
        box(-0.68f, -0.7f, 1.36f, 0.3f, 0.08f, GREY)
        box(-0.68f, -0.7f, 1.36f, 0.08f, 0.04f, 0xFFC9C9D1.toInt())
    }

    fun Ink.skate() {
        box(-0.55f, -0.85f, 0.8f, 1.15f, 0.25f, WHITE)
        box(-0.55f, 0.05f, 1.25f, 0.42f, 0.2f, WHITE)
        circle(-0.15f, -0.5f, 0.05f, GREY)
        circle(-0.15f, -0.25f, 0.05f, GREY)
        line(k(-0.7f), k(0.68f), k(0.75f), k(0.68f), 0.12f, 0xFFC9C9D1.toInt())
        line(k(0.75f), k(0.68f), k(0.9f), k(0.5f), 0.12f, 0xFFC9C9D1.toInt())
        line(k(-0.4f), k(0.47f), k(-0.4f), k(0.68f), 0.1f, GREY)
        line(k(0.45f), k(0.47f), k(0.45f), k(0.68f), 0.1f, GREY)
    }

    fun Ink.hat(pom: X = k(0f)) {
        for (i in 0..7) { val u = i / 7f; ball(-0.35f + u * 0.95f, 0.35f - u * 1.05f, 0.62f - u * 0.5f, RED, shadow = i == 0) }
        box(-0.85f, 0.32f, 1.7f, 0.45f, 0.22f, WHITE)
        ball(k(0.62f), k(-0.78f) + pom, k(0.22f), WHITE, shadow = false)
    }

    fun Ink.deer(nose: X) {
        line(k(-0.3f), k(-0.5f), k(-0.75f), k(-1.05f), 0.12f, BROWN_DARK)
        line(k(-0.55f), k(-0.8f), k(-0.95f), k(-0.75f), 0.1f, BROWN_DARK)
        line(k(0.3f), k(-0.5f), k(0.75f), k(-1.05f), 0.12f, BROWN_DARK)
        line(k(0.55f), k(-0.8f), k(0.95f), k(-0.75f), 0.1f, BROWN_DARK)
        ball(0f, -0.1f, 0.6f, BROWN)
        ball(-0.62f, -0.35f, 0.18f, BROWN, shadow = false)
        ball(0.62f, -0.35f, 0.18f, BROWN, shadow = false)
        ball(0f, 0.3f, 0.36f, 0xFFC8956A.toInt(), shadow = false)
        circle(-0.2f, -0.25f, 0.07f, BLACK)
        circle(0.2f, -0.25f, 0.07f, BLACK)
        glow(k(0f), k(0.35f), k(0.17f) * (nose * 0.3f + 1f), RED)
    }

    fun Ink.present(lid: X = k(0f), lidDeg: X = k(0f)) {
        circle(0.12f, 0.95f, 0.55f, Ink.SHADOW)
        box(-0.82f, -0.35f, 1.64f, 1.25f, 0.08f, GREEN_DARK)
        box(-0.75f, -0.35f, 1.3f, 1.2f, 0.08f, GREEN)
        box(-0.16f, -0.35f, 0.32f, 1.25f, 0.04f, RED)
        at(k(0f), k(-0.45f) - lid, lidDeg) {
            box(-0.95f, -0.2f, 1.9f, 0.4f, 0.08f, 0xFF58D088.toInt())
            box(-0.16f, -0.2f, 0.32f, 0.4f, 0.04f, RED)
            ball(-0.25f, -0.38f, 0.22f, RED, shadow = false)
            ball(0.25f, -0.38f, 0.22f, RED, shadow = false)
        }
    }

    fun Ink.cocoa(t: X) {
        line(sin(t * 2f) * 0.1f - 0.15f, k(-0.55f), sin(t * 2f + 1f) * 0.12f - 0.05f, k(-1f), 0.08f, 0x66FFFFFF)
        line(sin(t * 2f + 2f) * 0.1f + 0.15f, k(-0.55f), sin(t * 2f + 3f) * 0.12f + 0.2f, k(-0.95f), 0.08f, 0x66FFFFFF)
        ring(k(0.62f), k(0.15f), k(0.28f), 0.14f, RED_DARK)
        box(-0.62f, -0.45f, 1.2f, 1.3f, 0.22f, RED_DARK)
        box(-0.58f, -0.45f, 1.06f, 1.25f, 0.22f, RED)
        box(-0.55f, -0.48f, 1.1f, 0.18f, 0.09f, 0xFF5A3018.toInt())
        ball(-0.15f, -0.5f, 0.16f, WHITE, shadow = false)
        ball(0.18f, -0.52f, 0.14f, 0xFFFFE0F0.toInt(), shadow = false)
        box(-0.48f, -0.3f, 0.1f, 0.95f, 0.05f, 0x44FFFFFF)
    }

    fun Ink.globe(t: X) {
        box(-0.72f, 0.62f, 1.44f, 0.4f, 0.12f, BROWN)
        circle(0f, -0.1f, 0.82f, 0x443A6A9A)
        box(-0.25f, 0.05f, 0.5f, 0.4f, 0.04f, 0xFFC07040.toInt())
        line(k(-0.32f), k(0.08f), k(0f), k(-0.22f), 0.12f, RED)
        line(k(0.32f), k(0.08f), k(0f), k(-0.22f), 0.12f, RED)
        circle(0f, 0.25f, 0.08f, YELLOW)
        for (i in 0 until 6) circle(sin(t * 0.7f + i * 1.7f) * 0.5f, (t * 0.2f + i * 0.31f) % 1.2f - 0.7f, k(0.04f), WHITE)
        circle(-0.35f, -0.5f, 0.12f, 0x88FFFFFF.toInt())
        circle(-0.48f, -0.32f, 0.05f, 0xCCFFFFFF.toInt())
    }

    fun Ink.sparkler(t: X) {
        line(k(-0.7f), k(0.95f), k(0.35f), k(-0.4f), 0.08f, GREY)
        for (i in 0 until 7) {
            val a = t * 9f + i * 0.9f
            line(k(0.35f), k(-0.4f), sin(a) * 0.45f + 0.35f, cos(a) * 0.45f - 0.4f, 0.05f, YELLOW)
        }
        glow(k(0.35f), k(-0.4f), k(0.13f), YELLOW)
    }

    fun Ink.sled() {
        line(k(-0.9f), k(0.55f), k(0.8f), k(0.55f), 0.1f, GREY)
        line(k(0.8f), k(0.55f), k(0.95f), k(0.3f), 0.1f, GREY)
        line(k(-0.55f), k(0.55f), k(-0.5f), k(0.15f), 0.1f, GREY)
        line(k(0.45f), k(0.55f), k(0.5f), k(0.15f), 0.1f, GREY)
        box(-0.85f, -0.05f, 1.7f, 0.28f, 0.1f, RED_DARK)
        box(-0.85f, -0.1f, 1.7f, 0.22f, 0.1f, RED)
        box(-0.75f, -0.08f, 1.0f, 0.06f, 0.03f, 0x55FFFFFF)
    }

    fun Ink.cone() {
        for (row in 0 until 5) {
            val n = 4 - row / 2
            val w = 0.75f - row * 0.1f
            for (i in 0 until n) {
                val x = -w + (i + 0.5f) * (2 * w / n)
                ball(x, -0.7f + row * 0.38f, 0.26f - row * 0.015f, if ((row + i) % 2 == 0) BROWN else 0xFF9A6A3A.toInt(), shadow = row == 4)
            }
        }
        line(k(0f), k(-0.95f), k(0.05f), k(-1.15f), 0.1f, BROWN_DARK)
    }

    fun Ink.ornament(color: Int = RED) {
        line(k(0f), k(-1.05f), k(0f), k(-0.8f), 0.06f, GREY)
        box(-0.2f, -0.92f, 0.4f, 0.18f, 0.05f, GOLD)
        ball(0f, 0.05f, 0.82f, color)
        line(k(-0.7f), k(0.05f), k(0.7f), k(0.05f), 0.1f, 0x66FFFFFF)
    }

    fun Ink.icicle() {
        for (i in 0..6) { val u = i / 6f; circle(0.08f * u, -0.9f + u * 1.7f, 0.42f * (1 - u) + 0.06f, 0xCCBDE6FF.toInt()) }
        box(-0.5f, -1.05f, 1f, 0.2f, 0.08f, WHITE)
        circle(-0.12f, -0.55f, 0.07f, 0xCCFFFFFF.toInt())
        ball(0.1f, 0.95f, 0.1f, 0xFFBDE6FF.toInt(), shadow = false)
    }

    fun Ink.garland(t: X) {
        for (i in 0 until 8) {
            val u0 = i / 8f
            val u1 = (i + 1) / 8f
            line(k(-1f + u0 * 2f), k(-0.4f + kotlin.math.sin(u0 * PI.toFloat()) * 0.5f), k(-1f + u1 * 2f), k(-0.4f + kotlin.math.sin(u1 * PI.toFloat()) * 0.5f), 0.06f, 0xFF3A3A42.toInt())
        }
        for (i in 0 until 4) {
            val u = (i + 0.5f) / 4f
            val on = step(sin(t * 4f - i * 1.3f))
            val y = -0.2f + kotlin.math.sin(u * PI.toFloat()) * 0.5f
            gate(on, -1f + u * 2f, y) { glow(k(-1f + u * 2f), k(y), k(0.2f), SPARKS[i]) }
            gate(1f - on, -1f + u * 2f, y) { ball(-1f + u * 2f, y, 0.2f, Ink.shade(SPARKS[i], -0.5f), shadow = false) }
        }
    }

    fun Ink.stocking() {
        box(-0.4f, -0.6f, 0.75f, 1.2f, 0.15f, RED)
        ball(0.15f, 0.55f, 0.5f, RED, shadow = false)
        box(-0.5f, -0.95f, 0.95f, 0.42f, 0.2f, WHITE)
        circle(0.0f, 0.15f, 0.08f, 0xFF7CFF8A.toInt())
        circle(0.15f, -0.25f, 0.08f, YELLOW)
    }

    fun Ink.cuckoo(t: X) {
        line(k(0f), k(0.6f), sin(t * 3f) * 0.35f, k(1.05f), 0.06f, GOLD_DARK)
        ball(sin(t * 3f) * 0.35f, k(1.05f), k(0.12f), GOLD, shadow = false)
        box(-0.65f, -0.5f, 1.3f, 1.15f, 0.08f, BROWN)
        line(k(-0.85f), k(-0.35f), k(0f), k(-1.05f), 0.2f, BROWN_DARK)
        line(k(0.85f), k(-0.35f), k(0f), k(-1.05f), 0.2f, BROWN_DARK)
        circle(0f, 0.1f, 0.42f, WHITE)
        at(k(0f), k(0.1f), t * 30f) { line(k(0f), k(0f), k(0f), k(-0.3f), 0.07f, BLACK) }
        at(k(0f), k(0.1f), t * 2.5f) { line(k(0f), k(0f), k(0.22f), k(0f), 0.08f, BLACK) }
        box(-0.15f, -0.68f, 0.3f, 0.25f, 0.05f, BLACK)
    }

    fun Ink.rocket() {
        line(k(-0.35f), k(0.45f), k(-0.65f), k(0.95f), 0.22f, RED)
        line(k(0.35f), k(0.45f), k(0.65f), k(0.95f), 0.22f, RED)
        box(-0.38f, -0.5f, 0.76f, 1.35f, 0.3f, WHITE)
        ball(0f, -0.62f, 0.38f, RED, shadow = false)
        ball(0f, 0.05f, 0.2f, BLUE, shadow = false)
        box(-0.25f, 0.82f, 0.5f, 0.14f, 0.05f, GREY)
    }

    fun Ink.drum() {
        circle(0.1f, 0.85f, 0.75f, Ink.SHADOW)
        box(-0.82f, -0.35f, 1.64f, 1.1f, 0.1f, RED)
        for (i in 0 until 4) { val x = -0.8f + i * 0.53f; line(k(x), k(-0.3f), k(x + 0.27f), k(0.7f), 0.08f, GOLD); line(k(x + 0.27f), k(0.7f), k(x + 0.53f), k(-0.3f), 0.08f, GOLD) }
        at(0f, -0.35f, null, k(1f), k(0.32f)) { circle(0f, 0f, 0.82f, 0xFFE8E2D6.toInt()); ring(k(0f), k(0f), k(0.82f), 0.12f, GOLD) }
        line(k(-0.6f), k(-0.9f), k(-0.1f), k(-0.4f), 0.1f, BROWN)
        line(k(0.6f), k(-0.9f), k(0.15f), k(-0.45f), 0.1f, BROWN)
    }

    fun Ink.spinTop(t: X) {
        line(k(0f), k(-0.95f), k(0f), k(-0.5f), 0.14f, GREY)
        ball(0f, 0f, 0.7f, BLUE)
        ring(k(0f), k(0f), k(0.45f), 0.12f, RED)
        ring(k(0f), k(0f), k(0.22f), 0.1f, YELLOW)
        line(k(0f), k(0.65f), k(0f), k(0.98f), 0.12f, GREY)
        at(k(0f), k(0f), t * 400f) { circle(0.35f, 0f, 0.08f, 0xAAFFFFFF.toInt()) }
    }

    fun Ink.tree(t: X) {
        box(-0.12f, 0.75f, 0.24f, 0.25f, 0.04f, BROWN_DARK)
        val pos = listOf(0f to -0.55f, -0.2f to -0.2f, 0.2f to -0.2f, -0.4f to 0.2f, 0f to 0.15f, 0.4f to 0.2f, -0.55f to 0.6f, -0.18f to 0.55f, 0.18f to 0.55f, 0.55f to 0.6f)
        pos.forEachIndexed { i, (x, y) -> ball(x, y, 0.3f, if (i % 2 == 0) GREEN else 0xFF2E8A4E.toInt(), shadow = i >= 6) }
        listOf(-0.25f to 0f, 0.3f to 0.35f, -0.3f to 0.45f, 0.1f to -0.3f).forEachIndexed { i, (x, y) -> spark(k(x), k(y), k(0.1f), SPARKS[i]) }
        unit(k(0f), k(-0.9f), k(0.3f), t * 40f) { star() }
    }

    fun Ink.lantern(t: X) {
        glow(k(0f), k(0.65f), k(0.18f) + sin(t * 9f) * 0.02f, YELLOW)
        box(-0.55f, -0.85f, 1.1f, 1.45f, 0.3f, 0xFFFF9A3C.toInt())
        box(-0.45f, -0.75f, 0.9f, 1.25f, 0.25f, 0xFFFFC070.toInt())
        box(-0.35f, -0.65f, 0.15f, 1.0f, 0.07f, 0x55FFFFFF)
    }

    fun Ink.champagne() {
        box(-0.32f, -0.15f, 0.64f, 1.15f, 0.22f, 0xFF1E4A2E.toInt())
        box(-0.15f, -0.75f, 0.3f, 0.7f, 0.08f, 0xFF1E4A2E.toInt())
        box(-0.18f, -0.95f, 0.36f, 0.4f, 0.08f, GOLD)
        box(-0.28f, 0.2f, 0.56f, 0.4f, 0.06f, 0xFFF0E6C8.toInt())
        box(-0.24f, -0.1f, 0.08f, 0.95f, 0.04f, 0x44FFFFFF)
    }
}
