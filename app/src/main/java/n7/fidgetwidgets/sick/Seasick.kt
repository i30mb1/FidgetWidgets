package n7.fidgetwidgets.sick

import android.content.Context
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * "Seasick": a dot face that gets sick when the phone is shaken, and when it cannot take any
 * more, throws up. The face lives on a 22 x 22 dot grid (ported from docs/mockups/seasick);
 * the sick itself flies at the viewer and splats on the glass, in design units of the 260 x 260 card.
 */
class Seasick(val hero: Int) {
    // ---- the face: a loose part hanging on a spring, and how sick it is
    var x = 0f; private set
    var y = 0f; private set
    private var vx = 0f
    private var vy = 0f
    /** 0 = fine, 1 = cannot take any more. */
    var sick = 0f; private set
    var time = 0f; private set

    // ---- the sick
    /** Seconds since throwing up began, or negative when not throwing up. */
    private var since = -1f
    private var cooldown = 0f
    /** Set on the frame throwing up starts. */
    var startedNow = false; private set

    // ---- what happened on this step, for the haptics (see SickHaptics)
    /** A heave began: the body throws something up. */
    var heavedNow = false; private set
    /** Gobs that hit the glass on this step. */
    var splatsNow = 0; private set
    /** The size of the biggest of them. */
    var splatSize = 0f; private set
    /** The face just got worse: 1 = queasy, 2 = really bad. */
    var worseNow = 0; private set
    private var lastState = 0

    /** A gob flying out of the mouth towards the glass: it grows as it comes closer. */
    class Gob(val fromX: Float, val fromY: Float, val toX: Float, val toY: Float, val flight: Float, val r: Float, val chunk: Boolean) {
        var t = 0f
        /** 0 at the mouth, 1 on the glass. */
        val z get() = (t / flight).coerceIn(0f, 1f)
        val x get() = fromX + (toX - fromX) * z
        val y get() = fromY + (toY - fromY) * z
        /** Perspective: twice as close looks twice as big. */
        val radius get() = r * (0.45f + 2.6f * z * z)
    }

    /** One soft lump of a splat stuck on the glass. */
    class Blob(val dx: Float, val dy: Float, val r: Float)

    /** What a gob leaves on the glass: lumps, specks flung around it, and slowly sliding down. */
    class Stain(var x: Float, var y: Float, val blobs: List<Blob>, val chunk: Boolean) {
        var age = 0f
        var slide = 0f
        /** 1 while fresh, shrinking to 0 as it dries off. */
        var life = 1f
    }

    /** A run of liquid creeping down the glass from a stain. */
    class Drip(val stain: Stain, val dx: Float, var length: Float, val width: Float, var speed: Float)

    val gobs = ArrayList<Gob>()
    val stains = ArrayList<Stain>()
    val drips = ArrayList<Drip>()
    /** Shudder of the picture when a gob hits the glass, 0..1. */
    var jolt = 0f; private set
    private var heaveDone = -1
    private val random = Random(hero * 31 + 7)

    val vomiting get() = since >= 0f && since < VOMIT_TIME
    val busy get() = vomiting || gobs.isNotEmpty() || stains.isNotEmpty() || jolt > 0.01f

    /** [pushX], [pushY]: how hard the phone is being moved right now, about -1..1 each. */
    fun step(pushX: Float, pushY: Float, dt: Float) {
        startedNow = false
        heavedNow = false
        splatsNow = 0
        splatSize = 0f
        worseNow = 0
        val k = dt / 4
        repeat(4) {
            // The loose part hangs on a spring and lags behind the push.
            vx += ((pushX * 3 - x) * 110 - vx * 5.5f) * k
            vy += ((pushY * 3 - y) * 110 - vy * 5.5f) * k
            x += vx * k
            y += vy * k
        }
        val shake = sqrt(vx * vx + vy * vy)
        time += dt
        cooldown = max(0f, cooldown - dt)
        if (vomiting) {
            sick = 1f
        } else {
            sick = (sick + (shake * 0.05f - 0.09f) * dt).coerceIn(0f, 1f)
            if (sick >= 1f && cooldown <= 0f) {
                since = 0f
                startedNow = true
            }
        }
        if (since >= 0f) {
            since += dt
            if (since >= VOMIT_TIME) {
                since = -1f
                sick = 0.72f
                cooldown = 4f
            }
        }
        stepSick(dt)
        val now = state
        if (now > lastState && !vomiting) worseNow = now
        lastState = now
    }

    /** Holds it just short of throwing up (the face that comes out over another app, [Doomscroll]). */
    fun queasy() { sick = 0.9f }

    /** A tap: a good shake of the face. */
    fun poke() {
        vx += (if (random.nextBoolean()) 1 else -1) * (18f + random.nextFloat() * 10f)
        vy += (random.nextFloat() - 0.5f) * 14f
        if (!vomiting) sick = (sick + 0.13f).coerceAtMost(1f)
    }

    /** Where the sick comes out, in design units. */
    fun mouth(): Pair<Float, Float> {
        val lean = clampInt(x * 0.5f, 1)
        return when (hero) {
            ROBOT -> cell(10.5f + lean) to cell(15f)
            EYES -> cell(10.5f) to cell(18f)
            else -> cell(10.5f) to cell(13.5f)
        }
    }

    private fun stepSick(dt: Float) {
        if (vomiting) {
            // Three heaves, each a burst of gobs thrown at the viewer.
            val heave = (since / (VOMIT_TIME / HEAVES)).toInt()
            if (heave != heaveDone && heave < HEAVES) {
                heaveDone = heave
                throwUp(heave)
            }
        } else heaveDone = -1
        jolt = max(0f, jolt - dt * 4f)

        val flying = gobs.iterator()
        while (flying.hasNext()) {
            val g = flying.next()
            g.t += dt
            if (g.t >= g.flight) {
                flying.remove()
                splat(g)
            }
        }
        val dry = !vomiting && cooldown < 1.5f
        val it = stains.iterator()
        while (it.hasNext()) {
            val st = it.next()
            st.age += dt
            // Fresh sick clings; after a moment it starts to slide, faster and faster, and dries off.
            if (st.age > 1.5f) st.slide = min(st.slide + dt * 4f, 14f)
            st.y += st.slide * dt
            if (dry) st.life -= dt / 5f
            if (st.life <= 0f || st.y > SIZE + 40f) it.remove()
        }
        val run = drips.iterator()
        while (run.hasNext()) {
            val d = run.next()
            if (d.stain !in stains) { run.remove(); continue }
            // A drip creeps in fits and starts.
            if (random.nextFloat() < dt * 1.5f) d.speed = 6f + random.nextFloat() * 26f
            d.length += d.speed * dt
        }
    }

    private fun throwUp(heave: Int) {
        heavedNow = true
        val (mx, my) = mouth()
        val count = 7 + random.nextInt(4) - heave
        repeat(count) {
            // Aimed at the viewer: they fan out from the mouth over the middle of the glass.
            // Aimed at the viewer: they land all over the middle of the glass, not just under the mouth.
            val angle = random.nextFloat() * 6.2832f
            val reach = 8f + random.nextFloat() * 80f
            gobs += Gob(
                mx + (random.nextFloat() - 0.5f) * 6f, my,
                (mx * 0.5f + 65f + kotlin.math.cos(angle) * reach * 1.2f + x * 10f).coerceIn(22f, SIZE - 22f),
                (my * 0.35f + 78f + kotlin.math.sin(angle) * reach * 0.9f).coerceIn(28f, SIZE - 30f),
                0.22f + random.nextFloat() * 0.2f + it * 0.012f,
                5f + random.nextFloat() * 4f, chunk = random.nextFloat() < 0.3f,
            )
        }
    }

    private fun splat(g: Gob) {
        val size = g.r * 2.4f
        val blobs = ArrayList<Blob>()
        blobs += Blob(0f, 0f, size)
        // A splat is lumpy: smaller lumps around the middle one...
        repeat(4 + random.nextInt(4)) {
            val a = random.nextFloat() * 6.2832f
            val d = size * (0.45f + random.nextFloat() * 0.5f)
            blobs += Blob(kotlin.math.cos(a) * d, kotlin.math.sin(a) * d, size * (0.35f + random.nextFloat() * 0.35f))
        }
        // ...and specks flung off further out.
        repeat(5 + random.nextInt(6)) {
            val a = random.nextFloat() * 6.2832f
            val d = size * (1.3f + random.nextFloat() * 1.2f)
            blobs += Blob(kotlin.math.cos(a) * d, kotlin.math.sin(a) * d, 1.2f + random.nextFloat() * 2.2f)
        }
        val stain = Stain(g.toX, g.toY, blobs, g.chunk)
        stains += stain
        if (stains.size > MAX_STAINS) stains.removeAt(0)
        repeat(if (random.nextFloat() < 0.7f) 1 + random.nextInt(2) else 0) {
            drips += Drip(stain, (random.nextFloat() - 0.5f) * size * 1.2f, size * 0.6f, 2.2f + random.nextFloat() * 2.2f, 10f)
        }
        jolt = 1f
        splatsNow++
        splatSize = max(splatSize, g.r)
    }

    /** 0 = fine, 1 = queasy, 2 = really bad (or throwing up). */
    val state get() = if (vomiting || sick >= 0.7f) 2 else if (sick >= 0.34f) 1 else 0

    // ---------------------------------------------------------------- the face on the dot grid

    /** Cell codes: 0 empty, 1 white, 2 grey, 3 red, 4 dim. */
    fun grid(): IntArray = when (hero) {
        ROBOT -> drawRobot()
        EYES -> drawEyes()
        else -> drawFace()
    }

    private fun put(g: IntArray, px: Float, py: Float, c: Int) {
        val cx = floor(px + 0.5f).toInt()
        val cy = floor(py + 0.5f).toInt()
        if (cx in 0 until N && cy in 0 until N) g[cy * N + cx] = c
    }

    private fun put(g: IntArray, px: Int, py: Int, c: Int) = put(g, px.toFloat(), py.toFloat(), c)

    private fun box(g: IntArray, x0: Int, y0: Int, w: Int, h: Int, c: Int) {
        for (yy in 0 until h) for (xx in 0 until w) put(g, x0 + xx, y0 + yy, c)
    }

    private fun meter(g: IntArray) {
        val lit = Math.round(sick * 10)
        for (i in 0 until 10) put(g, 2 + i * 2, 20, if (i < lit) (if (lit >= 7) 3 else 1) else 4)
    }

    private fun clampInt(v: Float, lim: Int) = Math.round(v).coerceIn(-lim, lim)

    private fun drawFace(): IntArray {
        val g = IntArray(N * N)
        val s = state
        val dx = clampInt(x, 2)
        val dy = clampInt(y, 1)
        intArrayOf(6, 13).forEachIndexed { n, e ->
            val ex = e + dx
            val ey = 5 + dy
            when (s) {
                0 -> box(g, ex, ey, 3, 3, 1)
                1 -> {
                    put(g, ex, ey, 1); put(g, ex + 2, ey, 1); put(g, ex + 1, ey + 1, 1); put(g, ex, ey + 2, 1); put(g, ex + 2, ey + 2, 1)
                }
                else -> {
                    // A ring with a gap that runs round it: the eye spins.
                    val gap = floor(time * 9 + n * 4).toInt() % 8
                    RING.forEachIndexed { k, p -> if (k != gap) put(g, ex + p[0], ey + p[1], 1) }
                }
            }
        }
        when (s) {
            0 -> {
                put(g, 6, 11, 1); put(g, 7, 12, 1)
                for (i in 8..13) put(g, i, 13, 1)
                put(g, 14, 12, 1); put(g, 15, 11, 1)
            }
            1 -> for (i in 6..15) put(g, i.toFloat(), 12f + Math.round(sin(i * 1.3f + time * 7)), 1)
            else -> {
                for (i in 8..13) { put(g, i, 11, 1); put(g, i, 14, 1) }
                put(g, 7, 12, 1); put(g, 7, 13, 1); put(g, 14, 12, 1); put(g, 14, 13, 1)
            }
        }
        meter(g)
        return g
    }

    private fun drawRobot(): IntArray {
        val g = IntArray(N * N)
        val s = state
        val lean = clampInt(x * 0.5f, 1)
        box(g, 5 + lean, 7, 12, 11, 2)
        for (p in arrayOf(intArrayOf(5, 7), intArrayOf(16, 7), intArrayOf(5, 17), intArrayOf(16, 17))) put(g, p[0] + lean, p[1], 0)
        // Antenna: a stalk that bends with the spring, a red ball on its tip.
        val bend = (x * 0.45f).coerceIn(-1.1f, 1.1f)
        for (i in 1..4) {
            val ax = 10.5f + lean + bend * (i * i) / 6f
            put(g, floor(ax), (7 - i).toFloat(), 1)
            put(g, floor(ax) + 1, (7 - i).toFloat(), 1)
        }
        box(g, floor(10.5f + lean + bend * 25f / 6f).toInt(), 1, 2, 2, 3)
        // Eyes are unlit cells in the lit head.
        for (ex in intArrayOf(8 + lean, 13 + lean)) {
            val ey = 10
            when (s) {
                0 -> box(g, ex, ey, 2, 2, 0)
                1 -> { put(g, ex, ey, 0); put(g, ex + 1, ey + 1, 0); put(g, ex - 1, ey + 1, 0); put(g, ex + 2, ey, 0) }
                else -> {
                    put(g, ex - 1, ey - 1, 0); put(g, ex + 2, ey - 1, 0); put(g, ex, ey, 0); put(g, ex + 1, ey, 0)
                    put(g, ex - 1, ey + 2, 0); put(g, ex + 2, ey + 2, 0); put(g, ex, ey + 1, 0); put(g, ex + 1, ey + 1, 0)
                }
            }
        }
        when (s) {
            0 -> for (i in 9..12) put(g, i + lean, 14, 0)
            1 -> for (i in 8..13) put(g, i + lean, 14 + ((i + floor(time * 8).toInt()) % 2), 0)
            else -> box(g, 9 + lean, 13, 4, 3, 0)
        }
        meter(g)
        return g
    }

    private fun drawEyes(): IntArray {
        val g = IntArray(N * N)
        val s = state
        val lid = when (s) { 0 -> 0; 1 -> 2; else -> 4 }
        arrayOf(floatArrayOf(5.5f, 9.5f), floatArrayOf(15.5f, 9.5f)).forEachIndexed { n, c ->
            for (yy in 0 until N) for (xx in 0 until N) {
                val d = (xx - c[0]) * (xx - c[0]) + (yy - c[1]) * (yy - c[1])
                if (d <= 20 && yy >= 5 + lid) put(g, xx, yy, 1)
            }
            val px: Float
            val py: Float
            if (s == 2) {
                px = kotlin.math.cos(time * 7 + n) * 2
                py = sin(time * 7 + n) * 2 + 1
            } else {
                px = x.coerceIn(-2f, 2f)
                py = y.coerceIn(-2f, 2f) + if (s == 1) 1 else 0
            }
            box(g, Math.round(c[0] + px - 0.5f), Math.round(c[1] + py - 0.5f), 2, 2, 0)
        }
        if (s == 2) {
            // The lower lids go red, and a small mouth opens for what is coming.
            for (i in 3..8) { put(g, i, 15, 3); put(g, i + 10, 15, 3) }
            for (i in 9..12) { put(g, i, 17, 1); put(g, i, 19, 1) }
            put(g, 8, 18, 1); put(g, 13, 18, 1)
        }
        meter(g)
        return g
    }

    companion object {
        const val N = 22
        const val SIZE = 260f
        const val MARGIN = 20f
        const val PITCH = 10f
        const val VOMIT_TIME = 2.4f
        const val HEAVES = 3
        const val MAX_STAINS = 40

        const val FACE = 0
        const val ROBOT = 1
        const val EYES = 2
        val HEROES = listOf("Лицо", "Робот", "Глаза")

        private val RING = arrayOf(
            intArrayOf(0, 0), intArrayOf(1, 0), intArrayOf(2, 0), intArrayOf(2, 1),
            intArrayOf(2, 2), intArrayOf(1, 2), intArrayOf(0, 2), intArrayOf(0, 1),
        )

        /** Centre of dot [index] in design units. */
        fun cell(index: Float) = MARGIN + index * PITCH + PITCH / 2f

        private const val PREFS = "seasick"
        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun hero(context: Context) = prefs(context).getInt("hero", FACE).coerceIn(0, HEROES.lastIndex)
        fun setHero(context: Context, value: Int) = prefs(context).edit().putInt("hero", value).apply()
        fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
        fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
        /** The colour it throws up in: a place in [SickInk.ALL]. */
        fun ink(context: Context) = prefs(context).getInt("ink", 0).coerceIn(0, SickInk.ALL.lastIndex)
        fun setInk(context: Context, value: Int) = prefs(context).edit().putInt("ink", value).apply()
        /** Shaking the phone makes the widget sick always; off (the default): only after a tap, until it throws up once. */
        fun shakeAlways(context: Context) = prefs(context).getBoolean("shake_always", false)
        fun setShakeAlways(context: Context, value: Boolean) = prefs(context).edit().putBoolean("shake_always", value).apply()

    }
}
