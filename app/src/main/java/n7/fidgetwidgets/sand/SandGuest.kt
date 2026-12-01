package n7.fidgetwidgets.sand

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import n7.fidgetwidgets.liquid.MatterStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Glitch visiting the sand (the owner, 01.12.2026). The ultraviolet grain is always in the sand; when it ends up buried,
 * he comes (the service asks every [SandTreasure.CALL_MS]), digs right over it, following it if a tilt moves it, and
 * once it lies on top or his pit is one grain short of it, he takes it («нашёл!») and flies home with it ([done]).
 * [SandTreasure.AGAIN_MS] later a new one falls in from the top.
 *
 * He looks like part of the scene (the owner: «должен выглядеть как часть сцены»): made of the grid's own dots, moving
 * in whole cells like the water's fish; ultraviolet in the Clean style, white in the others, only his edge bright in
 * the Outline one; eyes are empty cells, and sand lying in front of him hides him. Board: claude.ai/artifact/1nn7f5P4vWRq73iCD5DrDx.
 */
class SandGuest(private val random: Random = Random.Default) {
    private enum class Phase { START, FLY, DIG, SEEN, GOT, LEAVE, GONE }
    private var phase = Phase.START
    private var t = 0f
    private var clock = 0f
    /** Centre column and the row just under his tail, in cells. */
    private var x = 0f
    private var y = 0f
    private var fromX = 0f
    private var fromY = 0f
    /** The column of the grain now: he digs there. */
    private var col = 0
    /** The column he stands over while digging (follows [col] a cell at a time). */
    private var digX = 0f
    private var throwIn = 0f
    private var rot = 0f
    private var glitch = 0f
    private var alpha = 1f
    private var hop = 0f
    private var happy = false
    private var holding = false
    private var say = ""
    private var sayUntil = 0f

    private class Grain(var x: Float, var y: Float, var vx: Float, var vy: Float, val v: Int)
    private val flying = ArrayList<Grain>()

    /** For the self-check: what he is doing. */
    val state get() = "$phase col=$col x=$x"

    /** He has flown home: the visit is over. */
    val done get() = phase == Phase.GONE

    private fun surf(g: SandGrid, col: Int): Int {
        val c = col.coerceIn(0, g.cols - 1)
        for (r in 0 until g.rows) if (g.cells[r * g.cols + c] != 0) return r
        return g.rows
    }

    private fun speak(text: String, seconds: Float) { say = text; sayUntil = clock + seconds }

    private fun smooth(u: Float) = u * u * (3f - 2f * u)

    private fun leave(text: String) { phase = Phase.LEAVE; t = 0f; hop = 0f; rot = 0f; speak(text, 1f) }

    /** One frame: [p] the grid's pitch, ([gx], [gy]) gravity on the screen, [dt] seconds. */
    fun step(g: SandGrid, p: Float, gx: Float, gy: Float, dt: Float) {
        clock += dt; t += dt
        val m = SandTreasure.find(g)
        if (m >= 0) col = m % g.cols
        // it lies on top (a tilt brought it up), or his pit over it is one grain short of it: he reaches in
        val reach = phase == Phase.DIG && m >= 0 && surf(g, col) >= m / g.cols - 1 && abs(digX - col) < 1.5f
        if ((phase == Phase.FLY || phase == Phase.DIG) && m >= 0 && (reach || g.exposed(col, m / g.cols, gx, gy))) {
            phase = Phase.SEEN; t = 0f; fromX = x; fromY = y; rot = 0f; speak("вот она!", 1.2f)
        }
        when (phase) {
            Phase.START -> {
                x = g.cols * 0.5f; y = -4f; fromX = x; fromY = y; t = 0f
                phase = if (m >= 0) Phase.FLY else Phase.GONE      // nothing to dig for
            }
            Phase.FLY -> {
                if (m < 0) return leave("пусто")
                val u = min(1f, t / 0.9f); val e = smooth(u)
                x = fromX + (col - fromX) * e
                y = fromY + (surf(g, col) + 8f / p - fromY) * e - sin(u * PI.toFloat()) * 5f
                if (u >= 1f) { phase = Phase.DIG; t = 0f; throwIn = 0f; digX = col.toFloat(); speak("где же…", 1.8f) }
            }
            Phase.DIG -> {
                if (m < 0) return leave("пусто")
                digX += (col - digX).coerceIn(-dt * 8f, dt * 8f)     // a tilt moved it: he follows
                x = digX + sin(t * 14f) * 0.25f
                rot = sin(t * 14f) * 0.12f
                val dig = digX.roundToInt()
                y += (surf(g, dig) + 16f / p - y) * min(1f, dt * 5f)
                throwIn -= dt
                if (throwIn <= 0f) {
                    throwIn = 0.09f
                    val c2 = (dig + (if (random.nextBoolean()) 0 else if (random.nextBoolean()) -1 else 1)).coerceIn(0, g.cols - 1)
                    val r = surf(g, c2)
                    if (r < g.rows && g.cells[r * g.cols + c2] != SandGrid.MARK) {
                        val v = g.cells[r * g.cols + c2]
                        g.cells[r * g.cols + c2] = 0
                        val side = if (c2 < dig || (c2 == dig && random.nextBoolean())) -1f else 1f
                        flying += Grain(c2 * p + p / 2f, r * p, side * (110f + random.nextFloat() * 90f), -120f - random.nextFloat() * 60f, v)
                    }
                }
                if (t > 6f && clock >= sayUntil + 2f) speak(if (random.nextBoolean()) "глубоко…" else "где же…", 1.4f)
            }
            Phase.SEEN -> {
                if (m < 0) return leave("эх")
                val u = min(1f, t / 0.6f); val e = smooth(u)
                x = fromX + (col - fromX) * e
                y = fromY + (m / g.cols + 0.4f - fromY) * e - sin(u * PI.toFloat()) * 3f
                if (u >= 1f) { g.cells[m] = 0; holding = true; phase = Phase.GOT; t = 0f; happy = true; speak("нашёл!", 2.4f) }
            }
            Phase.GOT -> {
                y += (surf(g, x.roundToInt()) - y) * min(1f, dt * 6f)
                hop = abs(sin(t * 6f)) * 1.6f
                if (t > 2.6f) leave("моя!")
            }
            Phase.LEAVE -> {
                y -= dt * 22f; glitch = min(1f, t); alpha = max(0f, 1f - t / 1.1f)
                if (t > 1.2f) phase = Phase.GONE
            }
            Phase.GONE -> Unit
        }
        // thrown grains fall back onto the sand
        val it = flying.iterator()
        while (it.hasNext()) {
            val q = it.next()
            q.vx += gx * 600f * dt; q.vy += gy * 600f * dt
            q.x += q.vx * dt; q.y += q.vy * dt
            if (q.x < 0f || q.x > g.cols * p - 0.01f) { q.x = q.x.coerceIn(0f, g.cols * p - 0.01f); q.vx = -q.vx * 0.4f }
            val c = (q.x / p).toInt().coerceIn(0, g.cols - 1)
            if (q.y >= surf(g, c) * p) { it.remove(); land(g, c, q.v) }
        }
    }

    private fun land(g: SandGrid, col: Int, v: Int) {
        val r = surf(g, col) - 1
        if (r >= 0) g.cells[r * g.cols + col] = v
    }

    /** The visit ends early (he was called away): the thrown grains land; a grain he holds goes with him. */
    fun release(g: SandGrid, p: Float) {
        for (q in flying) land(g, (q.x / p).toInt().coerceIn(0, g.cols - 1), q.v)
        flying.clear()
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); textSize = 11.5f; color = 0xFFC9C9D2.toInt() }

    /**
     * Draws him, the grains he throws and the found grain into [c], already at the grid's corner in design units.
     * [grainColor] gives the colour of a grain's value in the current look.
     */
    fun draw(c: Canvas, g: SandGrid, style: MatterStyle, grainColor: (Int) -> Int) {
        val p = style.pitch
        val dot = style.full
        // the halo of the odd grain while he looks for it
        val m = SandTreasure.find(g)
        if (m >= 0 && phase != Phase.LEAVE && phase != Phase.GONE) {
            paint.color = 0x47B03DFF
            c.drawCircle((m % g.cols) * p + p / 2f, (m / g.cols) * p + p / 2f, dot * 2.1f + sin(clock * 6f) * 0.6f, paint)
        }
        for (q in flying) { paint.color = grainColor(q.v); c.drawCircle(q.x, q.y, dot, paint) }
        if (phase == Phase.GONE) return

        val uc = if (style == MatterStyle.DENSE) 4 else 3
        val br = (1.6f * uc).roundToInt()
        val tr = br + 5
        val bot = (y - hop).roundToInt() - 1
        val cx = x.roundToInt()
        val top = bot - tr + 1
        val cy = top + (tr - 1) / 2f
        val cs = cos(rot); val sn = sin(rot)
        val blink = (clock + 1f) % 3.9f < 0.14f
        val eL = if (uc == 4) br - 3 else br - 2
        val eU = eL - 1
        val bs = IntArray(br) { j -> (sin(clock * 61f + j * 7.3f) * 0.8f * uc * glitch).roundToInt() }
        val ts = IntArray(3) { k -> (sin(clock * 3.2f - k * 0.9f) * 0.16f * (k + 1) * uc + TAIL_X[k] * uc + sin(clock * 61f + k * 5.1f) * 0.7f * uc * glitch).roundToInt() }

        fun inside(lx: Float, j: Int): Int {
            if (j < 0 || j >= tr) return 0
            if (j < br) {
                val yy = (j + 0.5f) / br * 1.75f
                val hw = (if (yy < 1f) sqrt(max(0f, 1f - (1f - yy) * (1f - yy))) else 1f - (yy - 1f) / 1.75f * 0.06f) * uc * 1.25f
                val xx = lx - bs[j]
                if (abs(xx) > hw - 0.2f) return 0
                val ex = abs(xx.roundToInt())
                if (ex == 2) { if (happy) { if (j == eU) return 0 } else if (j == eL || (j == eU && !blink)) return 0 }
                if (happy && j == eL + 1 && xx.roundToInt() == 0) return 0
                return 1
            }
            val q = j - br
            if (q % 2 != 0) return 0
            return if (abs(lx - ts[q / 2]) <= TAIL_W[q / 2] * uc * 1.25f - 0.2f) 2 else 0
        }
        fun row(col: Int, r: Int): Int { val dx = col - cx; val dy = r - cy; return (-dx * sn + dy * cs + (tr - 1) / 2f).roundToInt() }
        fun at(col: Int, r: Int): Int { val dx = col - cx; val dy = r - cy; return inside(dx * cs + dy * sn, row(col, r)) }

        val tones = when (style) { MatterStyle.CLEAN -> UV; MatterStyle.DENSE -> WARM; MatterStyle.LINE -> WHITE }
        val reach = (tr / 2f + uc + 2).toInt() + 1
        val a = (alpha * 255).roundToInt().coerceIn(0, 255)
        for (r in cy.roundToInt() - reach..cy.roundToInt() + reach) for (col in cx - reach..cx + reach) {
            if (col < 0 || col >= g.cols || r >= g.rows) continue
            if (r >= 0 && g.cells[r * g.cols + col] != 0) continue
            val v = at(col, r)
            if (v == 0) continue
            val j = row(col, r)
            var radius = dot
            paint.color = if (style == MatterStyle.LINE && at(col - 1, r) != 0 && at(col + 1, r) != 0 && at(col, r - 1) != 0 && at(col, r + 1) != 0) {
                radius = 1.3f; 0xFF5A5A64.toInt()
            } else tones[if (v == 1) (if (j <= 1) 0 else if (j < br * 0.6f) 1 else 2) else intArrayOf(2, 3, 4)[(j - br) / 2]]
            paint.alpha = a
            c.drawCircle(col * p + p / 2f, r * p + p / 2f, radius, paint)
        }
        paint.alpha = 255
        val headX = cx * p + p / 2f
        val headY = top * p
        if (holding) {     // the grain over his head, going home with him
            paint.color = 0x5AB03DFF
            paint.alpha = (0x5A * alpha).roundToInt()
            c.drawCircle(headX, headY - p * 1.1f, 8f + sin(clock * 8f) * 1.5f, paint)
            paint.color = n7.fidgetwidgets.ui.Ds.ACCENT
            paint.alpha = a
            c.drawCircle(headX, headY - p * 1.1f, dot * 1.4f, paint)
            paint.alpha = 255
        }
        if (say.isNotEmpty() && clock < sayUntil) {
            val w = words.measureText(say)
            val above = if (holding) headY - p * 1.1f - dot * 1.4f - 9f else headY - 7f    // over the grain he holds
            val high = above < 6f
            words.textAlign = if (high) Paint.Align.LEFT else Paint.Align.CENTER
            val tx = if (high) min(headX + p * 6f, g.cols * p - w) else headX.coerceIn(w / 2f, g.cols * p - w / 2f)
            c.drawText(say, tx, if (high) headY + p * 3f else above, words)
        }
    }

    companion object {
        private val TAIL_X = floatArrayOf(0f, 0.14f, -0.08f)
        private val TAIL_W = floatArrayOf(0.92f, 0.64f, 0.36f)
        private val UV = intArrayOf(0xFFE6C2FF.toInt(), 0xFFCB78FF.toInt(), 0xFFB03DFF.toInt(), 0xFF8E2EE0.toInt(), 0xFF6E22B3.toInt())
        private val WARM = intArrayOf(0xFFFFFFFF.toInt(), 0xFFF8F4EE.toInt(), 0xFFEEE7DC.toInt(), 0xFFDED4C5.toInt(), 0xFFCBC0AE.toInt())
        private val WHITE = IntArray(5) { 0xFFFFFFFF.toInt() }
    }
}

/**
 * The ultraviolet grain of the sand (the owner, 01.12.2026): always there; buried, it calls Glitch every [CALL_MS];
 * when he has taken it, a new one falls in from the top after [AGAIN_MS].
 */
object SandTreasure {
    const val CALL_MS = 3 * 60_000L
    const val AGAIN_MS = 20_000L

    fun find(g: SandGrid): Int = g.cells.indexOfFirst { it == SandGrid.MARK }

    /** It lies under sand (gravity ([gx], [gy])). */
    fun buried(g: SandGrid, gx: Float, gy: Float): Boolean {
        val m = find(g)
        return m >= 0 && !g.exposed(m % g.cols, m / g.cols, gx, gy)
    }

    /** A new one at the top of a random free column, to fall down with the sand. False when there was no room. */
    fun drop(g: SandGrid, random: Random = Random.Default): Boolean {
        if (find(g) >= 0) return true
        repeat(12) {
            val col = (g.cols * (0.15f + random.nextFloat() * 0.7f)).toInt()
            if (g.cells[col] == 0) { g.cells[col] = SandGrid.MARK; return true }
        }
        return false
    }
}
