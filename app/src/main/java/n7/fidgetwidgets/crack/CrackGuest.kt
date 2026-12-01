package n7.fidgetwidgets.crack

import n7.fidgetwidgets.crack.CrackGeo.C
import n7.fidgetwidgets.crack.CrackGeo.SIZE
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Glitch visiting «Трещины» (the board of 01.12.2026: «подглядывает в трещину, потом зашивает её»). Left alone for three
 * minutes, the widget gets a visit (ghost/Visits.kt, [n7.fidgetwidgets.ghost.Visits.CRACK]):
 *  1. two knocks from inside: he takes the newest crack, or, on a clean sheet, knocks a small one of his own;
 *  2. only his eyes show through a jagged gap in the crack, wandering and blinking (his white body seen through it);
 *  3. a tap near him (or nobody for [PEEK_MAX] seconds): he squeezes out, his bands scattering, and the gap closes behind him;
 *  4. he flies once round the crack, leaving ultraviolet scanline stitches, and the crack closes sector by sector behind
 *     him: it is gone (taken out of the model when the visit began, so the others stay);
 *  5. he bows and flies home past the nearer edge.
 * Taps elsewhere crack the sheet as usual. A break or an easter egg during the visit sends him away at once (he is never
 * there during an egg). The times here are seconds of the visit (since [n7.fidgetwidgets.ghost.Visits.sinceMs]); the
 * document ([CrackGuestDoc]) and the classic picture ([CrackGuestArt]) play the same keys.
 */
object CrackGuest {
    // ---- the visit, in seconds since it began
    const val KNOCK1 = 0.5f
    const val KNOCK2 = 1.1f
    /** His eyes are in the gap from here on. */
    const val PEEK0 = 1.7f
    /** Nobody tapped near him: he comes out himself (the owner: «не тапнули минуту — выходит сам»). */
    const val PEEK_MAX = 60f

    // ---- after he starts to come out, in seconds since then
    const val SQUEEZE0 = 0.15f
    const val SQUEEZE1 = 1.25f
    const val ORBIT0 = 1.55f
    const val ORBIT1 = 4.95f
    const val BOW0 = 5.35f
    const val BOW1 = 6.15f
    const val LEAVE1 = 7.2f
    /** The visit is over this long after he came out. */
    const val END = LEAVE1 + 0.2f

    /** A tap within this (card units, either way) of the crack's point while he peeks calls him out. */
    const val NEAR = 40f
    /** The orbit round the crack. */
    const val RX = 46f
    const val RY = 38f
    /** His size: the dome's radius in card units. */
    const val UNIT = 14f
    /** Angular sectors the crack closes in, one after another behind him. */
    const val SECTORS = 12
    /** Stitches he leaves round the orbit, and how much of the orbit each one lasts. */
    const val STITCHES = 28
    const val STITCH_LIFE = 0.28f

    /** The crack he sews: where its point is, which pattern (the hit slot's), or [OWN] for the small one he knocks himself. */
    class Spot(val x: Float, val y: Float, val pattern: Int) {
        /** The centre of his orbit: the crack's point, kept far enough from the card's edges for him to fit. */
        val ox: Float get() = x.coerceIn(RX + UNIT + 4f, SIZE - RX - UNIT - 4f)
        val oy: Float get() = y.coerceIn(RY + UNIT * 1.3f + 6f, SIZE - RY - UNIT * 2f - 6f)
        /** He leaves past the nearer side. */
        val dir: Float get() = if (ox >= C) 1f else -1f
        val own: Boolean get() = pattern == OWN

        fun encode() = "$x,$y,$pattern"

        companion object {
            fun decode(s: String?): Spot? {
                val p = s?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return null
                return if (p.size == 3) Spot(p[0], p[1], p[2].toInt()) else null
            }
        }
    }
    const val OWN = -1

    /** Where he knocks his own crack on a clean sheet ([seed]: any number that changes from visit to visit). */
    fun ownSpot(material: Int, seed: Long): Spot {
        val spots = if (material == CrackModel.PLATE) PLATE_SPOTS else SPOTS
        val s = spots[((seed % spots.size + spots.size) % spots.size).toInt()]
        return Spot(s[0], s[1], OWN)
    }
    private val SPOTS = listOf(floatArrayOf(150f, 150f), floatArrayOf(112f, 162f), floatArrayOf(164f, 118f), floatArrayOf(126f, 138f))
    private val PLATE_SPOTS = listOf(floatArrayOf(146f, 142f), floatArrayOf(118f, 150f), floatArrayOf(150f, 120f), floatArrayOf(128f, 132f))

    /** The visit begins: he takes the newest crack out of [model] (it is his to sew), or knocks one of his own. */
    fun pick(model: CrackModel, t: Float, seed: Long): Spot {
        val n = model.hits.size
        val hit = model.takeLast(t) ?: return ownSpot(model.material, seed)
        return Spot(hit.x, hit.y, n - 1)
    }

    /** When he comes out ([outAt]: the visit's second a tap called him, null if none yet). */
    fun out(outAt: Float?) = outAt ?: PEEK_MAX
    fun peeking(gt: Float, outAt: Float?) = gt < out(outAt)
    fun near(spot: Spot, x: Float, y: Float) = max(kotlin.math.abs(x - spot.x), kotlin.math.abs(y - spot.y)) < NEAR
    /** A tap at ([x], [y]) at second [gt] calls him out: he is still peeking and it is near him. */
    fun calls(spot: Spot, x: Float, y: Float, gt: Float, outAt: Float?) = peeking(gt, outAt) && near(spot, x, y)
    /** The second he comes out after a tap at [gt] (not before his eyes are there). */
    fun outFor(gt: Float) = max(gt, PEEK0)
    /** Seconds of the visit when it is over. */
    fun over(outAt: Float?) = out(outAt) + END

    /** A channel: values at moments, eased between them (the same in the document, see [CrackGuestDoc]). */
    class Track(vararg val pts: Pair<Float, Float>) {
        fun at(t: Float): Float {
            if (t <= pts[0].first) return pts[0].second
            for (i in 1 until pts.size) if (t <= pts[i].first) {
                val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
                val u = ((t - a) / (b - a)).coerceIn(0f, 1f)
                return va + (vb - va) * u * u * (3f - 2f * u)
            }
            return pts.last().second
        }
    }

    // ---- channels over the time since he started to come out
    /** Up out of the crack to the top of his orbit. */
    val RISE = Track(SQUEEZE0 to 0f, SQUEEZE1 to 1f)
    /** The gap he squeezes through opens (and the dark hole behind him closes). */
    val OPEN = Track(SQUEEZE0 to 0f, SQUEEZE1 to 1f)
    val LEAVE = Track(BOW1 + 0.05f to 0f, LEAVE1 to 1f)
    val GLITCH = Track(0f to 0f, SQUEEZE0 to 0.9f, SQUEEZE1 - 0.1f to 0.7f, ORBIT0 to 0f, BOW1 to 0f, BOW1 + 0.3f to 0.35f)
    val TILT = Track(BOW0 to 0f, BOW0 + 0.4f to 16f, BOW1 to 0f, BOW1 + 0.25f to -14f)
    val JOY = Track(BOW0 to 0f, BOW0 + 0.1f to 1f, BOW1 - 0.1f to 1f, BOW1 to 0f)
    /** Over the visit's own time: a flicker as his eyes first come up into the gap. */
    val APPEAR_GLITCH = Track(PEEK0 - 0.5f to 0f, PEEK0 - 0.35f to 0.7f, PEEK0 to 0f)

    /** The two knocks from inside: a ring at the crack's point, 0..1 over each, 0 otherwise. */
    fun knock(gt: Float, at: Float): Float = ((gt - at) / 0.4f).let { if (it in 0f..1f) it else 0f }

    /** The orbit's progress 0..1 at [o] seconds after he came out. */
    fun orbit(o: Float) = ((o - ORBIT0) / (ORBIT1 - ORBIT0)).coerceIn(0f, 1f)
    /** The same, not held at the ends: the stitches fade by it. */
    fun orbitFree(o: Float) = (o - ORBIT0) / (ORBIT1 - ORBIT0)
    /** How closed sector [b] is at orbit progress [p]: 0 open .. 1 sewn (it closes just after he passed it). */
    fun sewn(p: Float, b: Int) = ((p * SECTORS - b - 0.2f) / 0.8f).coerceIn(0f, 1f)
    /** The sector of a point at ([x], [y]) from the crack's point: clockwise from straight up, as he flies. */
    fun sector(x: Float, y: Float): Int {
        val a = (atan2(y, x) + PI / 2 + 4 * PI) % (2 * PI)
        return (a / (2 * PI / SECTORS)).toInt().coerceIn(0, SECTORS - 1)
    }
    /** Stitch [i]: where on the orbit it is (0..1) and how long it shows (0..1, 0 = gone or not yet). */
    fun stitchAt(i: Int) = (i + 0.5f) / STITCHES
    fun stitch(q: Float, i: Int): Float {
        val d = q - stitchAt(i)
        return if (d < 0f) 0f else (1f - d / STITCH_LIFE).coerceIn(0f, 1f)
    }

    /** Glitch at a moment: where his body's centre is, how he looks, how open the gap is. */
    class Pose(
        val x: Float, val y: Float, val tilt: Float, val glitch: Float, val joy: Float, val look: Float,
        /** He is in the scene at all (not before his eyes come up, not after a break). */
        val shown: Float,
        /** The gap he is seen through, as a scale of its peeking size (huge once he is out). */
        val clip: Float,
        /** The dark hole of the gap behind him: its scale. */
        val hole: Float,
        /** His shadow on the sheet: only when out. */
        val shadow: Float,
    )

    fun pose(spot: Spot, gt: Float, outAt: Float?, clock: Float, gone: Boolean): Pose {
        val o = gt - out(outAt)
        val rise = RISE.at(o)
        val open = OPEN.at(o)
        val appear = smooth((gt - (PEEK0 - 0.45f)) / 0.45f)
        val a = -PI.toFloat() / 2f + orbit(o) * 2f * PI.toFloat()
        val leave = LEAVE.at(o)
        val baseX = spot.x + (spot.ox - spot.x) * rise
        val baseY = spot.y + 2f + (1f - appear) * 16f + (spot.oy - RY - spot.y - 2f) * rise
        val x = baseX + RX * cos(a) + spot.dir * 230f * leave
        val y = baseY + RY * sin(a) + RY + sin(clock * 2.2f) * (0.8f + 0.8f * rise) - 160f * leave
        val look = sin(clock * 1.3f) * (1f - rise) - cos(a) * 0.9f
        val shown = if (gone || gt < PEEK0 - 0.5f) 0f else 1f
        return Pose(
            x, y, TILT.at(o), GLITCH.at(o) + APPEAR_GLITCH.at(gt), JOY.at(o), look, shown,
            clip = 1f + 6f * open + (if (o >= SQUEEZE1) 60f else 0f),
            hole = smooth((gt - KNOCK2) / 0.3f) * (1f - open),
            shadow = rise,
        )
    }

    fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    /** The jagged gap at the crack's point he peeks through: 18 corners, around (0, 0). */
    val GAP: FloatArray = FloatArray(36) { k ->
        val i = k / 2
        val an = i * PI.toFloat() / 9f + 0.2f
        val r = (if (i % 2 == 1) 5.2f else 14.5f) * (1f + 0.15f * sin(i * 3.7f))
        if (k % 2 == 0) cos(an) * r else sin(an) * r
    }

    /** The small crack he knocks himself, in each material's look. */
    fun ownCrack(material: Int): CrackGeo.Crack = when (material) {
        CrackModel.GLASS -> ownGlass
        CrackModel.ICE -> ownIce
        else -> ownPlate
    }
    private val ownGlass by lazy { scaled(CrackGeo.web(907), 0.55f) }
    private val ownIce by lazy { scaled(CrackGeo.branches(913, CrackGeo.ICE), 0.6f) }
    private val ownPlate by lazy { scaled(CrackGeo.branches(919, CrackGeo.PLATE), 0.85f) }

    /** The crack of [spot] in [material]. */
    fun crack(material: Int, spot: Spot): CrackGeo.Crack = if (spot.own) ownCrack(material) else when (material) {
        CrackModel.GLASS -> CrackGeo.glassWebs[spot.pattern.coerceIn(0, CrackGeo.GLASS_HITS - 1)]
        CrackModel.ICE -> CrackGeo.iceCracks[spot.pattern.coerceIn(0, CrackGeo.ICE_HITS - 1)]
        else -> CrackGeo.plateVeins[spot.pattern.coerceIn(0, CrackGeo.PLATE_HITS - 1)]
    }

    private fun scaled(c: CrackGeo.Crack, k: Float) = CrackGeo.Crack(
        c.segs.map { CrackGeo.Seg(it.ax * k, it.ay * k, it.bx * k, it.by * k, it.d0 * k, it.d1 * k, it.main) },
        c.facets.map { f -> CrackGeo.Facet(FloatArray(6) { f.pts[it] * k }, f.blue) },
        c.dust.map { floatArrayOf(it[0] * k, it[1] * k, it[2]) },
    )
}

/** The pieces of a crack grouped by the sector they lie in (see [CrackGuest.sector]), so it can close one sector at a time. */
class CrackSectors(val crack: CrackGeo.Crack) {
    val segs: List<List<CrackGeo.Seg>> = List(CrackGuest.SECTORS) { b -> crack.segs.filter { CrackGuest.sector((it.ax + it.bx) / 2f, (it.ay + it.by) / 2f) == b } }
    val facets: List<List<CrackGeo.Facet>> = List(CrackGuest.SECTORS) { b ->
        crack.facets.filter { f -> CrackGuest.sector((f.pts[0] + f.pts[2] + f.pts[4]) / 3f, (f.pts[1] + f.pts[3] + f.pts[5]) / 3f) == b }
    }
    val dust: List<List<FloatArray>> = List(CrackGuest.SECTORS) { b -> crack.dust.filter { CrackGuest.sector(it[0], it[1]) == b } }
}
