package n7.fidgetwidgets.crack

import android.graphics.Path
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The shapes of the "Трещины" widget, in units of a 260 x 260 card: crack patterns around a
 * point of impact at (0, 0), the triangles glass breaks into, the floes of the ice. Every pattern
 * comes from a fixed seed, so the document, the classic picture and the tests draw the same thing.
 */
object CrackGeo {
    const val SIZE = 260f
    const val C = SIZE / 2f

    /** One straight piece of a crack; [d0] and [d1] are how far along the crack it starts and ends. */
    class Seg(val ax: Float, val ay: Float, val bx: Float, val by: Float, val d0: Float, val d1: Float, val main: Boolean)

    /** A light-catching face of a glass web: a triangle from the point of impact. */
    class Facet(val pts: FloatArray, val blue: Boolean)

    class Crack(val segs: List<Seg>, val facets: List<Facet>, val dust: List<FloatArray>) {
        val maxD: Float = segs.maxOfOrNull { it.d1 } ?: 1f
    }

    /** A spider web: rays out of the point, and rings joining neighbouring rays. */
    fun web(seed: Int): Crack {
        val r = Random(seed)
        val n = 7 + r.nextInt(4)
        val a0 = r.nextFloat() * 6.283f
        val rays = ArrayList<Pair<List<FloatArray>, List<Float>>>()
        val segs = ArrayList<Seg>()
        for (i in 0 until n) {
            var ang = a0 + i * 6.283f / n + (r.nextFloat() - 0.5f) * 0.5f
            val len = 34f + r.nextFloat() * 62f
            var x = 0f
            var y = 0f
            var d = 0f
            val pts = arrayListOf(floatArrayOf(0f, 0f))
            val ds = arrayListOf(0f)
            for (k in 1..6) {
                ang += (r.nextFloat() - 0.5f) * 0.32f
                val st = len / 6f * (0.6f + r.nextFloat() * 0.8f)
                val nx = x + cos(ang) * st
                val ny = y + sin(ang) * st
                segs += Seg(x, y, nx, ny, d, d + st, true)
                d += st
                x = nx
                y = ny
                pts += floatArrayOf(x, y)
                ds += d
            }
            rays += pts to ds
        }
        for (j in 1..3) for (i in 0 until n) {
            if (r.nextFloat() < 0.25f + j * 0.1f) continue
            val p = rays[i].first[j]
            val q = rays[(i + 1) % n].first[j]
            val mx = (p[0] + q[0]) / 2f * 0.88f
            val my = (p[1] + q[1]) / 2f * 0.88f
            val d0 = max(rays[i].second[j], rays[(i + 1) % n].second[j])
            segs += Seg(p[0], p[1], mx, my, d0, d0 + 6f, false)
            segs += Seg(mx, my, q[0], q[1], d0 + 6f, d0 + 12f, false)
        }
        val facets = ArrayList<Facet>()
        for (i in 0 until n) {
            if (r.nextFloat() < 0.45f) continue
            val jj = 2 + r.nextInt(2)
            val p = rays[i].first[jj]
            val q = rays[(i + 1) % n].first[jj]
            facets += Facet(floatArrayOf(0f, 0f, p[0], p[1], q[0], q[1]), r.nextFloat() < 0.35f)
        }
        val dust = List(7) {
            val a = r.nextFloat() * 6.283f
            val d = r.nextFloat() * 7f
            floatArrayOf(cos(a) * d, sin(a) * d, 0.5f + r.nextFloat() * 1.1f)
        }
        return Crack(segs, facets, dust)
    }

    class BranchStyle(val step: Float, val wob: Float, val branchP: Float, val mains: IntRange, val len: Float, val depth: Int)

    val ICE = BranchStyle(step = 7f, wob = 0.55f, branchP = 0.18f, mains = 3..4, len = 95f, depth = 2)
    val PLATE = BranchStyle(step = 7f, wob = 0.9f, branchP = 0.12f, mains = 2..3, len = 64f, depth = 1)

    /** A branching crack: a few main cracks that throw off side branches. */
    fun branches(seed: Int, o: BranchStyle): Crack {
        val r = Random(seed)
        val segs = ArrayList<Seg>()
        fun grow(px0: Float, py0: Float, ang0: Float, len: Float, d0: Float, depth: Int) {
            var px = px0
            var py = py0
            var ang = ang0
            var d = d0
            val n = max(2, (len / o.step).roundToInt())
            for (i in 0 until n) {
                ang += (r.nextFloat() - 0.5f) * o.wob
                val st = o.step * (0.7f + r.nextFloat() * 0.6f)
                val nx = px + cos(ang) * st
                val ny = py + sin(ang) * st
                segs += Seg(px, py, nx, ny, d, d + st, depth == o.depth)
                d += st
                px = nx
                py = ny
                if (depth > 0 && r.nextFloat() < o.branchP) {
                    grow(px, py, ang + (if (r.nextFloat() < 0.5f) -1f else 1f) * (0.45f + r.nextFloat() * 0.6f), len * (0.3f + r.nextFloat() * 0.35f), d, depth - 1)
                }
            }
        }
        val m = o.mains.first + r.nextInt(o.mains.last - o.mains.first + 1)
        val a0 = r.nextFloat() * 6.283f
        for (k in 0 until m) grow(0f, 0f, a0 + k * 6.283f / m + (r.nextFloat() - 0.5f) * 0.8f, o.len * (0.6f + r.nextFloat() * 0.6f), 0f, o.depth)
        val dust = List(8) {
            val a = r.nextFloat() * 6.283f
            val d = 3f + r.nextFloat() * 6f
            floatArrayOf(cos(a) * d, sin(a) * d, 0.6f + r.nextFloat())
        }
        return Crack(segs, emptyList(), dust)
    }

    /** A triangle of a broken sheet, with how it tumbles: [spin] flips it, [rot] turns it (degrees/s). */
    class Shard(val v: FloatArray, val cx: Float, val cy: Float, val spin: Float, val rot: Float, val z: Float, val ph: Float) {
        fun path(): Path = Path().apply {
            moveTo(v[0], v[1]); lineTo(v[2], v[3]); lineTo(v[4], v[5]); close()
        }
    }

    /** Triangles over the card from a jittered [n] x [n] grid. */
    fun shards(seed: Int, n: Int): List<Shard> {
        val r = Random(seed)
        val g = Array(n + 1) { j ->
            Array(n + 1) { i ->
                var x = -6f + i * 272f / n
                var y = -6f + j * 272f / n
                if (i in 1 until n) x += (r.nextFloat() - 0.5f) * 272f / n * 0.8f
                if (j in 1 until n) y += (r.nextFloat() - 0.5f) * 272f / n * 0.8f
                floatArrayOf(x, y)
            }
        }
        val out = ArrayList<Shard>()
        for (j in 0 until n) for (i in 0 until n) {
            val a = g[j][i]
            val b = g[j][i + 1]
            val c = g[j + 1][i + 1]
            val d = g[j + 1][i]
            val tris = if (r.nextFloat() < 0.5f) listOf(arrayOf(a, b, c), arrayOf(a, c, d)) else listOf(arrayOf(a, b, d), arrayOf(b, c, d))
            for (t in tris) {
                val cx = (t[0][0] + t[1][0] + t[2][0]) / 3f
                val cy = (t[0][1] + t[1][1] + t[2][1]) / 3f
                out += Shard(
                    floatArrayOf(t[0][0], t[0][1], t[1][0], t[1][1], t[2][0], t[2][1]), cx, cy,
                    spin = (2f + r.nextFloat() * 4f) * (if (r.nextFloat() < 0.5f) -1f else 1f),
                    rot = (r.nextFloat() - 0.5f) * 230f,
                    z = 0.55f + r.nextFloat() * 0.4f,
                    ph = r.nextFloat() * 6.283f,
                )
            }
        }
        return out
    }

    /** A ragged ring of radius 1: the edge of the ice growing back. */
    fun raggedDisc(seed: Int, points: Int = 48): FloatArray {
        val r = Random(seed)
        return FloatArray(points * 2) { k ->
            val i = k / 2
            val an = i * 6.283f / points
            val rr = 0.88f + r.nextFloat() * 0.24f
            if (k % 2 == 0) cos(an) * rr else sin(an) * rr
        }
    }

    // ---- the patterns of each material: one per memory slot, so every hit looks different
    const val GLASS_HITS = 8
    const val ICE_HITS = 6
    const val PLATE_HITS = 8
    val glassWebs: List<Crack> by lazy { List(GLASS_HITS) { web(101 + it * 7) } }
    val iceCracks: List<Crack> by lazy { List(ICE_HITS) { branches(203 + it * 11, ICE) } }
    val plateVeins: List<Crack> by lazy { List(PLATE_HITS) { branches(307 + it * 13, PLATE) } }
    val glassShards: List<Shard> by lazy { shards(55, 5) }
    val iceFloes: List<Shard> by lazy { shards(77, 3) }
    val iceEdge: FloatArray by lazy { raggedDisc(9) }

    /** Static decoration: frost and air bubbles in the ice, the plate's ring of cobalt dots. */
    val frost: List<FloatArray> by lazy { Random(321).let { r -> List(70) { floatArrayOf(r.nextFloat() * SIZE, r.nextFloat() * SIZE, 0.5f + r.nextFloat() * 1.3f) } } }
    val airBubbles: List<FloatArray> by lazy { Random(77).let { r -> List(12) { floatArrayOf(20f + r.nextFloat() * 220f, 20f + r.nextFloat() * 220f, 1.5f + r.nextFloat() * 3.5f) } } }
    val ornament: List<FloatArray> = List(36) { i -> val a = i / 36f * 6.283f; floatArrayOf(C + cos(a) * 88f, C + sin(a) * 88f, if (i % 3 == 0) 2.6f else 1.4f) }

    /** Golden fireflies of the plate's egg: start x, start y, delay. */
    val fireflies: List<FloatArray> by lazy { Random(4).let { r -> List(22) { floatArrayOf(C + (r.nextFloat() - 0.5f) * 190f, C + (r.nextFloat() - 0.5f) * 170f, r.nextFloat() * 0.8f) } } }

    /** Drops of the carp's splash: angle (radians, upwards), speed, size. */
    val splash: List<FloatArray> by lazy { Random(17).let { r -> List(12) { floatArrayOf(-(0.1f + r.nextFloat() * 0.8f) * 3.1416f, 70f + r.nextFloat() * 90f, 1.2f + r.nextFloat() * 2.2f) } } }

    // ---- the carp, facing right, about 74 units nose to tail
    fun fishBody(): Path = Path().apply { moveTo(-24f, 0f); cubicTo(-14f, -13f, 12f, -13f, 22f, 0f); cubicTo(12f, 13f, -14f, 13f, -24f, 0f); close() }
    fun fishTail(): Path = Path().apply { moveTo(-31f, 0f); lineTo(-42f, -11f); lineTo(-39f, 0f); lineTo(-42f, 11f); close() }
    fun fishFin(): Path = Path().apply { moveTo(-4f, -9f); cubicTo(2f, -16f, 8f, -14f, 10f, -8f); close() }
}
