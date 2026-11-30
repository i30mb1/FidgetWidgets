package n7.fidgetwidgets.real

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.abs as rabs
import androidx.compose.remote.creation.clamp as rclamp
import androidx.compose.remote.creation.floor as rfloor
import androidx.compose.remote.creation.min as rmin
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import n7.fidgetwidgets.engine.withEncodedImages

/**
 * The farm timer, 2×2 and 4×2: a papercraft meadow homestead (docs/mockups/paper-sunset). The minutes left
 * live in the pen: a sheep is one minute, a cow ten. Every minute one sheep walks out of the gate
 * and down the path; when the sheep run out a cow leaves and nine sheep run out of the barn. The
 * light follows the time left too: day, gold, dusk, night (six renders crossfaded), and the sun
 * slides down its post. Tap: start, tap: pause, tap when it is over: again.
 *
 * Everything moves by formulas from the time left, which the home screen works out from the time of
 * day: it keeps going with the app closed.
 */
class FarmWidget : InkProvider(FarmDef)
class FarmWideWidget : InkProvider(FarmWideDef)

object FarmDef : FarmArt("farm", 260f, 260f, FarmWidget::class.java, "farm", 1200, 4460)
/** The same farm on a 2:1 card: the camera a little closer, more meadow at both sides (a well, a vegetable patch). */
object FarmWideDef : FarmArt("farm_wide", 520f, 260f, FarmWideWidget::class.java, "farm_wide", 1260, 4470)

/** One size of the farm: its pictures live in assets/[folder] (docs/mockups/paper-sunset/tools/to_app.py). Both sizes share one timer ([Farm]). */
open class FarmArt(key: String, w: Float, h: Float, provider: Class<*>, private val folder: String, requestBase: Int, touchAction: Int) : InkDef(key, w, h, provider, requestBase, touchAction) {
    val MINUTES = listOf(1, 3, 5, 10, 15, 25, 45)
    private val COW_SLOTS = intArrayOf(0, 1, 2, 3, 5)
    private val SHEEP_SLOTS = intArrayOf(4, 6, 7, 8, 9, 10, 11, 12, 13)
    /** Drawing units per second an animal walks. */
    private val SPEED = 23f

    private class Pic(val bmp: Bitmap, val enc: n7.fidgetwidgets.engine.EncodedImage)
    private class Card(val x: Float, val y: Float, val w: Float, val h: Float, val fx: Float, val fy: Float, val unit: Float, val bmp: Map<Int, Pic>)
    private class Art(val states: List<Pic>, val cards: Map<String, Card>, val sun: Pic, val moon: Pic, val sunBox: FloatArray, val moonBox: FloatArray,
        val slots: List<FloatArray>, val out: List<FloatArray>, val barn: List<FloatArray>, val chimney: FloatArray, val top: FloatArray, val bottom: FloatArray, val lights: List<Int>, val sign: List<FloatArray>, val glyph: FloatArray, val hero: Map<String, Pic>)
    private var art: Art? = null

    private fun art(context: Context): Art = art ?: run {
        fun bmp(name: String): Pic {
            val bytes = context.assets.open("$folder/$name").use { it.readBytes() }
            val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            return Pic(b, n7.fidgetwidgets.engine.EncodedImage(bytes, b.width, b.height))
        }
        val j = JSONObject(context.assets.open("$folder/farm.json").bufferedReader().use { it.readText() })
        val lights = j.getJSONArray("lights").let { a -> (0 until a.length()).map { a.getInt(it) } }
        fun pts(a: JSONArray) = (0 until a.length()).map { i -> a.getJSONArray(i).let { p -> FloatArray(p.length()) { p.getDouble(it).toFloat() } } }
        fun arr(a: JSONArray) = FloatArray(a.length()) { a.getDouble(it).toFloat() }
        val cj = j.getJSONObject("cards")
        val cards = (listOf("sheepR", "sheepL", "sheepGR", "sheepGL", "cowR", "cowL", "fence", "puff", "birdA", "birdB") + "0123456789c".map { "g$it" }).associateWith { n ->
            val c = cj.getJSONObject(n)
            Card(c.getDouble("x").toFloat(), c.getDouble("y").toFloat(), c.getDouble("w").toFloat(), c.getDouble("h").toFloat(),
                c.getDouble("fx").toFloat(), c.getDouble("fy").toFloat(), c.getDouble("unit").toFloat(), lights.associateWith { v -> bmp("${n}_$v.webp") })
        }
        fun box(n: String) = cj.getJSONObject(n).let { floatArrayOf(it.getDouble("x").toFloat(), it.getDouble("y").toFloat(), it.getDouble("w").toFloat(), it.getDouble("h").toFloat()) }
        val post = j.getJSONObject("post")
        Art((0 until 6).map { bmp("state_$it.webp") }, cards, bmp("sun.webp"), bmp("moon.webp"), box("sun"), box("moon"),
            pts(j.getJSONArray("slots")), pts(j.getJSONArray("out")), pts(j.getJSONArray("barn")), arr(j.getJSONArray("chimney")),
            arr(post.getJSONArray("top")), arr(post.getJSONArray("bottom")), lights, pts(j.getJSONArray("sign")),
            j.getJSONObject("glyph").let { g -> floatArrayOf(g.getDouble("pitch").toFloat(), g.getDouble("colon").toFloat(), g.getDouble("up").toFloat()) },
            listOf("sheep", "cow").associateWith { bmp("hero_$it.webp") })
    }.also { art = it }

    /** 1 when [x] is (about) [n]. */
    private fun eq(x: X, n: Float): X = 1f - step(abs(x - n) - 0.5f)

    private fun draw(context: Context): Ink = Ink().apply {
        val a = art(context)
        // stopped (before the start, paused, over): the whole farm holds still, so a glance tells it from running
        // V(2): 1 while it runs (the document's own state: a tap starts and pauses it without a new document)
        val runs = V(2)
        val left = V(1)
        val total = Farm.minutes(context)
        // V(3): seconds since the time ran out (0 unless it ran out while running). Then the finale: day breaks, the
        // clock rolls back up to the whole time, and the herd gallops back from in front of the glass into the pen;
        // after FIN seconds it is the stopped farm at the start, ready for a new run (the app resets it to match)
        val fin = V(3)
        val ended = step(fin - 0.001f)
        val after = step(fin - FIN)
        val dawn = smooth((fin - 0.2f) / 1.8f)
        val lx = left + ended * dawn * (total * 60f)
        val t: X = V(0) * (runs + ended * (1f - after))
        val running = Farm.running(context)
        val done = Farm.elapsed(context) >= total * 60f
        // the light: h from the minutes left (bent so short times get room), six renders crossfaded
        val s = lx / 60f
        val h = pow(clamp01(s / 60f), k(0.6f))
        val f = (1f - h) * 5f
        val i0 = floor(f)
        val fr = f - i0
        for (st in 0 until 6) gate(eq(i0, st.toFloat()), w / 2f, h0) { image(a.states[st].bmp, a.states[st].enc, 0f, 0f, w, h0 * 2f) }
        for (st in 1 until 6) gate(eq(i0, st - 1f), w / 2f, h0) { image(a.states[st].bmp, a.states[st].enc, 0f, 0f, w, h0 * 2f, fr) }
        // the cards come in four lights; each takes the one nearest the scene's
        val near = floor(f + 0.5f)
        val lightOn = a.lights.associateWith { v ->
            val mine = (0..5).filter { n -> a.lights.minByOrNull { kotlin.math.abs(it - n) } == v }
            step(near - mine.first() + 0.5f) * (1f - step(near - mine.last() - 0.5f))
        }
        fun card(name: String, x: X, y: X, sc: X = k(1f), deg: X? = null) {
            val c = a.cards.getValue(name)
            at(x, y, deg, sc, sc) { for ((v, b) in c.bmp) gate(lightOn.getValue(v), 0f, 0f) { image(b.bmp, b.enc, c.x - c.fx, c.y - c.fy, c.w, c.h) } }
        }
        fun shadow(x: X, y: X, r: Float) = at(x + 1f, y + 0.5f, null, k(1f), k(0.32f)) { circle(0f, 0f, r, 0x33281E24) }
        // smoke from the chimney
        val puff = a.cards.getValue("puff")
        for (j in 0..2) {
            val ph = (t / 4.2f + j / 3f) % 1f
            val size = (ph * 0.9f + 0.45f) * smooth(ph / 0.08f) * (1f - smooth((ph - 0.75f) / 0.25f))
            card("puff", k(puff.fx) + ph * 7f + sin(ph * 8f + j.toFloat()) * 2f, k(puff.fy) - ph * 29f, size, sin(ph * 5f + j.toFloat()) * 10f)
        }
        // the sun slides down its post, the moon comes out at the end
        at((a.bottom[0] - a.top[0]) * (1f - h), (a.bottom[1] - a.top[1]) * (1f - h)) { gate(step(h - 0.02f), a.top[0], a.top[1]) { image(a.sun.bmp, a.sun.enc, a.sunBox[0], a.sunBox[1], a.sunBox[2], a.sunBox[3]) } }
        gate(1f - step(h - 0.04f), a.top[0], a.top[1]) { image(a.moon.bmp, a.moon.enc, a.moonBox[0], a.moonBox[1], a.moonBox[2], a.moonBox[3]) }
        // the minutes: m whole minutes left; cows the tens, sheep the ones
        val m = floor(s)
        val cows = floor(m / 10f)
        val r = m - cows * 10f
        val since = (m + 1f) * 60f - left                       // seconds since the last whole minute went
        val fresh = step(total.toFloat() - m - 0.5f) * runs              // running, and a minute has gone since the start: someone may be on the move
        val nine = eq(r, 9f)
        fun along(path: List<FloatArray>, p: X): Triple<X, X, X> {
            val lens = path.zipWithNext { u, v -> kotlin.math.hypot(v[0] - u[0], v[1] - u[1]) }
            val all = lens.sum()
            var x: X = k(path[0][0]); var y: X = k(path[0][1]); var u: X = k(path[0][2]); var acc = 0f
            for (i in lens.indices) {
                val q = clamp01((p * all - acc) / lens[i])
                x += q * (path[i + 1][0] - path[i][0]); y += q * (path[i + 1][1] - path[i][1]); u += q * (path[i + 1][2] - path[i][2])
                acc += lens[i]
            }
            return Triple(x, y, u)
        }
        fun len(path: List<FloatArray>) = path.zipWithNext { u, v -> kotlin.math.hypot(v[0] - u[0], v[1] - u[1]) }.sum()
        val ref = a.cards.getValue("sheepR").unit
        fun animal(kind: String, slot: Int, idx: Int, here: X, enter: X?, order: Int = 0) {
            val sl = a.slots[slot]
            val inPath = listOf(a.barn[0], a.barn[1], sl)
            val comes: X? = enter?.let { it * (1f - step(since - (order * 0.35f + len(inPath) / SPEED))) }
            val face = if (slot % 2 == 0) "R" else "L"
            // standing in the pen (and grazing now and then)
            val graze = if (kind == "sheep") step(sin(t * 0.35f + idx * 1.9f)) else k(0f)
            val idle = if (comes != null) here * (1f - comes) else here
            gate(idle, sl[0], sl[1]) {
                shadow(k(sl[0]), k(sl[1]), if (kind == "cow") 9f else 7f)
                val sway = sin(t * 0.8f + idx.toFloat()) * 1.2f
                if (kind == "sheep") { gate(1f - graze, sl[0], sl[1]) { card("sheep$face", k(sl[0]), k(sl[1]), k(sl[2] / ref), sway) }; gate(graze, sl[0], sl[1]) { card("sheepG$face", k(sl[0]), k(sl[1]), k(sl[2] / ref), sway) } }
                else card("cow$face", k(sl[0]), k(sl[1]), k(sl[2] / ref), sway)
            }
            // running out of the barn to its place
            if (comes != null) {
                val p = clamp01((since - order * 0.35f) * (SPEED / len(inPath)))
                val (x, y, u) = along(inPath, p)
                val hop = abs(sin(t * 11f + idx.toFloat())) * -2.6f
                gate(comes * step(p - 0.001f), sl[0], sl[1]) { shadow(x, y, 7f); card("${kind}R", x, y + hop, u / ref, sin(t * 11f) * 3f) }
            }
        }
        /** The one that walks out of the gate and down the path: animal number [which] of [slots] (from 1), while [on]. */
        fun walker(kind: String, slots: IntArray, which: X, on: X) {
            var x: X = k(0f); var y: X = k(0f); var u: X = k(0f)
            slots.forEachIndexed { i, sl -> val e = eq(which, (i + 1).toFloat()); val q = a.slots[sl]; x += e * q[0]; y += e * q[1]; u += e * q[2] }
            val first = slots.map { kotlin.math.hypot(a.out[0][0] - a.slots[it][0], a.out[0][1] - a.slots[it][1]) }.average().toFloat()
            val lens = listOf(first) + a.out.zipWithNext { p0, p1 -> kotlin.math.hypot(p1[0] - p0[0], p1[1] - p0[1]) }
            val all = lens.sum()
            val p = clamp01(since * (SPEED / all))
            val q0 = clamp01(p * (all / lens[0]))
            var px = x + q0 * (k(a.out[0][0]) - x); var py = y + q0 * (k(a.out[0][1]) - y); var pu = u + q0 * (k(a.out[0][2]) - u)
            var acc = lens[0]
            for (i in 1 until lens.size) {
                val q = clamp01((p * all - acc) / lens[i])
                px += q * (a.out[i][0] - a.out[i - 1][0]); py += q * (a.out[i][1] - a.out[i - 1][1]); pu += q * (a.out[i][2] - a.out[i - 1][2])
                acc += lens[i]
            }
            val hop = abs(sin(t * 11f)) * -2.6f
            gate(on * (1f - step(p - 0.999f)), w / 2f, h0) { shadow(px, py, if (kind == "cow") 9f else 7f); card("${kind}R", px, py + hop, pu / ref, sin(t * 11f) * 3f) }
        }
        // the finale's runners: the whole time's cows, then its sheep, one after another
        val herd = (0 until minOf(total / 10, COW_SLOTS.size)).map { "cow" to COW_SLOTS[it] } +
            (0 until minOf(total % 10, SHEEP_SLOTS.size)).map { "sheep" to SHEEP_SLOTS[it] }
        val gap = minOf(0.34f, 2.2f / maxOf(1, herd.size))
        fun startOf(j: Int) = j * gap
        fun landed(slot: Int): X = herd.indexOfFirst { it.second == slot }.let { j -> if (j < 0) k(0f) else step(fin - startOf(j) - RUN) }
        COW_SLOTS.forEachIndexed { i, slot ->
            val c = (i + 1).toFloat()
            animal("cow", slot, i, step(cows - c + 0.5f) * (1f - ended) + ended * landed(slot), null)
        }
        SHEEP_SLOTS.forEachIndexed { i, slot ->
            val jj = (i + 1).toFloat()
            animal("sheep", slot, i + 5, step(r - jj + 0.5f) * (1f - ended) + ended * landed(slot), nine * fresh, i)
        }
        val fence = a.cards.getValue("fence")
        card("fence", k(fence.fx), k(fence.fy))
        walker("sheep", SHEEP_SLOTS, r + 1f, fresh * (1f - nine))
        walker("cow", COW_SLOTS, cows + 1f, fresh * nine)
        // birds by day
        val day = step(h - 0.3f)
        for (j in 0..1) {
            val bx = (t * 13f + j * w * 0.6f) % (w + 100f) - 50f
            val by = 37f + j * 17f + sin(t * 0.9f + j * 2f) * 4f
            val flap = step(sin(t * 9f + j.toFloat()))
            gate(day * flap, w / 2f, 60f) { card("birdA", bx, by) }
            gate(day * (1f - flap), w / 2f, 60f) { card("birdB", bx, by) }
        }
        // fireflies at night
        val dark = 1f - step(h - 0.15f)
        for (j in 0 until (w / 21f).toInt()) {
            val fx = (j * 47.3f) % (w - 24f) + 12f
            val fy = 140f + (j * 31.7f) % 100f
            val blink = step(sin(t * 1.7f + j * 2.3f) - 0.2f)
            gate(dark * blink, fx, fy) {
                circle(k(fx) + sin(t * 0.4f + j.toFloat()) * 9f, k(fy) + sin(t * 0.55f + j * 2f) * 6f, k(3.4f), 0x44E8FF90)
                circle(k(fx) + sin(t * 0.4f + j.toFloat()) * 9f, k(fy) + sin(t * 0.55f + j * 2f) * 6f, k(1.4f), 0xEEF4FFB0.toInt())
            }
        }
        // the time on the farm's signboard, in cut-card numerals rendered in the scene's own light (glyph cards g0..g9,
        // gc a dot): each of the four places shows the one card of its digit
        val cx = a.sign.sumOf { it[0].toDouble() }.toFloat() / 4f
        val (pitch, colon, up) = a.glyph
        val gy = a.cards.getValue("g0").fy
        // whole seconds rounded up, as a countdown reads: 00:01 until the very end, 00:00 the moment the finale starts
        val shown = 0f - floor(0f - lx + 0.02f)
        val mm = floor(shown / 60f)
        val ss = shown - mm * 60f
        val digits = listOf(floor(mm / 10f), mm - floor(mm / 10f) * 10f, floor(ss / 10f), ss - floor(ss / 10f) * 10f)
        val half = pitch * 2f + colon / 2f
        digits.forEachIndexed { i, d ->
            val x = cx - half + pitch * (i + 0.5f) + (if (i >= 2) colon else 0f)
            for (n in 0..9) only(eq(d, n.toFloat())) { card("g$n", k(x), k(gy)) }
        }
        card("gc", k(cx), k(gy))
        card("gc", k(cx), k(gy - up))
        // the herd comes back: each one from right in front of the glass (huge, feet below the edge) into its slot,
        // galloping, a trail of glossy dust behind it, a puff where it lands
        herd.forEachIndexed { j, (kind, slot) ->
            val sl = a.slots[slot]
            val start = startOf(j)
            val big = if (kind == "cow") 8f else 7f
            val qx = w * (0.18f + 0.64f * ((j * 0.618f) % 1f))
            val qy = h0 * 2f + 34f
            val s0 = sl[2] / ref
            val hero = a.hero.getValue(kind)
            val hw = a.cards.getValue("${kind}R").w * 0.92f
            val hh = hw * hero.bmp.height / hero.bmp.width
            fun place(p: X): Triple<X, X, X> {
                val u = pow(1f - p, k(2f))
                return Triple(u * (qx - sl[0]) + sl[0], u * (qy - sl[1]) + sl[1], (u * (big - 1f) + 1f) * s0)
            }
            val p = clamp01((fin - start) / RUN)
            val on = ended * step(fin - start) * (1f - step(p - 0.999f))
            gate(on, sl[0], sl[1]) {
                for (q in 3 downTo 1) {
                    val (dx, dy, dsc) = place(clamp01(p - q * 0.07f))
                    val rr = dsc * (1.8f + q * 1.2f)
                    for (side in listOf(-1f, 1f)) gate(step(p - q * 0.07f), sl[0], sl[1]) {
                        // two clouds of dust kicked up either side, swelling and thinning as they fall behind
                        val ox = dx + rr * side * (0.9f + q * 0.25f)
                        val oy = dy - rr * 0.35f
                        circle(ox + rr * 0.16f, oy + rr * 0.2f, rr, 0x30503A2A)
                        circle(ox, oy, rr, (0x8C - q * 0x18 shl 24) or 0xCDB892)
                        circle(ox - rr * 0.3f, oy - rr * 0.32f, rr * 0.45f, 0x50FFF4DC)
                        circle(ox - rr * 0.38f, oy - rr * 0.42f, rr * 0.12f, 0xA0FFFFFF.toInt())
                    }
                }
                val (px, py, sc) = place(p)
                at(px + 1f, py + 0.5f, null, sc, sc * 0.32f) { circle(0f, 0f, 7f, 0x40281E24) }
                val hop = abs(sin(p * 15.7f)) * -3.4f * sc
                at(px, py + hop, sin(p * 31.4f) * 5f, sc, sc) { image(hero.bmp, hero.enc, -hw / 2f, -hh * 0.97f, hw, hh) }
            }
            val lp = clamp01((fin - start - RUN) / 0.45f)
            gate(ended * step(lp - 0.001f) * (1f - step(lp - 0.999f)), sl[0], sl[1]) {
                ring(k(sl[0]), k(sl[1] - 2f), (lp * 9f + 3f) * s0, 1.6f, 0x99F4E6C8.toInt())
            }
        }
        // stopped: a dim veil and a big paper play button; the hint only before the first start (not on a pause)
        gate((1f - runs) * (1f - ended * (1f - after)), w / 2f, h0) {
            box(0f, 0f, w, h0 * 2f, 0f, 0x4A0C0A14)
            val bx = w / 2f
            val by = h0 - 8f
            circle(bx + 3f, by + 4f, 31f, 0x55140C10)
            circle(bx, by, 31f, 0xF2F7ECD2.toInt())
            ring(k(bx), k(by), k(31f), 2.2f, 0x993B2A22.toInt())
            for (i in 0..13) {        // a filled triangle, drawn as rows of a thick line
                val yy = -13f + i * 2f
                val half = 13f - kotlin.math.abs(yy)
                line(k(bx - 8f), k(by + yy), k(bx - 8f + 24f * half / 13f), k(by + yy * 0.98f), 2.6f, 0xFF3B2A22.toInt())
            }
            // the hint only until the first tap on this document, and only if it had not been started (V(3): tapped)
            val fresh = Farm.elapsed(context) <= 0f || done
            if (fresh) gate(k(1f), bx, by + 55f) {
                val hint = "↑↓ минуты  ·  тап — запуск"
                box(bx - 124f, by + 40f, 248f, 30f, 10f, 0x99000000.toInt())
                words(hint, bx, by + 55f, 18f, 0xFFFBF3E2.toInt(), anchor = 0f)
            }
        }
    }

    /** Half the height (the drawing's own [h] is hidden inside draw by the light's h). */
    private val h0: Float get() = this.h / 2f

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val totalSecs = Farm.minutes(context) * 60f
        val running = Farm.running(context)
        val run0 = if (running) 1f else 0f
        val left0 = (totalSecs - Farm.elapsed(context)).coerceAtLeast(0f)
        // the home screen counts down by itself from the time of day (continuous seconds within the hour, so the animals walk smoothly)
        val now = Calendar.getInstance()
        val nowSec = now.get(Calendar.HOUR_OF_DAY) * 3600 + now.get(Calendar.MINUTE) * 60 + now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f
        val end0 = nowSec + left0
        val top = TOP_RUNG.toFloat()
        val n0 = if (left0 <= 0f) -1f else rungOf(left0).toFloat()
        // time is up (n0 = -1): not swiped stays 0:00, so a tap starts the whole time again; one rung up is 5 s
        val low = if (n0 < 0f) 0f else -n0
        fun f(i: Int) = InkDoc.FIRST + i
        // Start and pause are the app's: a tap sends a new document (light: the pictures go in as their own WebP bytes).
        // A switch kept in the document's memory flickered on the Nothing launcher (28.11.2026: the memory seemed to run
        // twice), so the memory only follows a swipe while it is stopped: the rung of the ladder the finger has reached.
        // A formula may be at most 32 items long, hence the small steps (each one frame behind the one before).
        return InkDoc.build(profile.withEncodedImages(), w, h, "Farm", SLOTS, draw(context), 0xFF9FB874.toInt(), if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun s(i: Int) = v(f(i))
                    set(f(DAY), rfloor(rf(RemoteContext.FLOAT_TIME_IN_HR)) * 3600f + clock)
                    // across midnight the second of the day starts again from 0: a difference far below 0 is the next day (the timer is at most an hour)
                    if (running) { val d = rf((s(DAY) * -1f + end0).toFloat()); set(f(LN), max(d + rclamp(0f, 1f, (d * -1f - 43200f) * 1000f) * 86400f, rf(0f))) }
                    else {
                        val dy = rf(Rc.Touch.POSITION_Y) - v(InkDoc.LAST_Y)
                        set(f(DYF), rclamp(0f, 1f, (rabs(dy) * -1f + SWIPE_JUMP) * 1000f) * dy)
                        set(f(D), rclamp(low, top - n0, s(D) + s(DYF) * (-1f / SWIPE_STEP)))
                        // the rung, in seconds: 5 (n + 1) up to 55 s; 60 + 10 (n - 11) up to 2:00; 180 + 60 (n - 18) after
                        val steps = rfloor(s(D) + 0.5f)
                        set(f(NN), rclamp(0f, top, steps + n0))
                        val nn = s(NN)
                        set(f(A5), (nn + 1f) * 5f)
                        set(f(B10), (nn - 11f) * 10f + 60f)
                        set(f(C60), (nn - 18f) * 60f + 180f)
                        set(f(IB), rclamp(0f, 1f, (nn - 10.5f) * 1000f))
                        set(f(IC), rclamp(0f, 1f, (nn - 17.5f) * 1000f))
                        set(f(RS), s(A5) + s(IB) * (s(B10) - s(A5)) + s(IC) * (s(C60) - s(B10)))
                        // not swiped yet: exactly what was left (a pause keeps its seconds)
                        set(f(MV), rclamp(0f, 1f, (rabs(steps) - 0.5f) * 1000f))
                        set(f(LN), s(MV) * s(RS) + (s(MV) * -1f + 1f) * left0)
                    }
                }
            },
            values = {
                with(c) {
                    // the first frames show what the app sent, not the memory's starting zeros (and the same after the home
                    // screen starts the memory over): the steps need a few frames to fill
                    val warm = stored(rclamp(0f, 1f, (v(InkDoc.WARM) - 9f) * 1000f))
                    val day = rfloor(rf(RemoteContext.FLOAT_TIME_IN_HR)) * 3600f + clock
                    val sent = if (running) stored(max(day * -1f + end0, rf(0f))) else rf(left0)
                    val left = stored(warm * v(f(LN)) + (warm * -1f + 1f) * sent)
                    // running right up to 0:00, the frame the finale begins (no half second of a stopped look in between)
                    val runs = stored(rclamp(0f, 1f, left * 1000f) * run0)
                    val fin = if (running) stored(max((day * -1f + end0) * -1f, rf(0f))) else rf(0f)
                    arrayOf(clock, left, runs, fin)
                }
            },
            cover = true, extra = intArrayOf(f(LN)), fps = 30)   // a calm paper scene: 30 frames a second are plenty and keep the home screen light
    }

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float): FloatArray {
        val over = Farm.elapsed(context) - Farm.minutes(context) * 60f
        val running = Farm.running(context)
        return floatArrayOf(t, (-over).coerceAtLeast(0f), if (running && over < 0f) 1f else 0f, if (running) over.coerceAtLeast(0f) else 0f)
    }
    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        val t = now()
        return listOf("25:00" to floatArrayOf(t, 1500f, 0f, 0f), "уходит" to floatArrayOf(t, 1438f, 1f, 1f), "корова" to floatArrayOf(t, 1196f, 1f, 1f), "сумерки" to floatArrayOf(t, 150f, 1f, 1f), "ночь" to floatArrayOf(t, 0f, 0f, 0f),
            "финал 0.3" to floatArrayOf(t, 0f, 0f, 0.3f), "0.7" to floatArrayOf(t, 0f, 0f, 0.7f), "1.2" to floatArrayOf(t, 0f, 0f, 1.2f),
            "1.8" to floatArrayOf(t, 0f, 0f, 1.8f), "2.6" to floatArrayOf(t, 0f, 0f, 2.6f), "3.4" to floatArrayOf(t, 0f, 0f, 3.4f), "после" to floatArrayOf(t, 0f, 0f, 6f))
    }

    /** Pixels of swipe per minute, and the largest move in one frame that is still the same finger. */
    private val SWIPE_STEP = 32f
    /** The finale: seconds one runner takes from the glass to its slot, and the whole show. */
    private val RUN = 1.3f
    private val FIN = 4.6f
    private val SWIPE_JUMP = 120f
    // the document's memory (after InkDoc.FIRST): the swipe while stopped
    private val D = 0; private val DYF = 1; private val NN = 2; private val A5 = 3; private val B10 = 4; private val C60 = 5
    private val IB = 6; private val IC = 7; private val RS = 8; private val MV = 9; private val LN = 10; private val DAY = 11
    private val SLOTS = 12
    /** The ladder a swipe walks: rung n's time in seconds (5 s steps under a minute, 10 s up to two, then minutes up to 59). */
    private fun rung(n: Int): Float = when {
        n <= 10 -> (n + 1) * 5f
        n <= 17 -> 60f + (n - 11) * 10f
        else -> 180f + (n - 18) * 60f
    }
    private val TOP_RUNG = 18 + 56                      // 59:00
    /** The rung nearest [secs]. */
    private fun rungOf(secs: Float): Int = (0..TOP_RUNG).minByOrNull { kotlin.math.abs(rung(it) - secs) } ?: 0

    override val wrap: Int = n7.fidgetwidgets.R.layout.widget_gesture_paper

    /**
     * A home-screen tap; [extra] holds the seconds the widget showed (a swipe while stopped may have changed them).
     * Running: pause there. Stopped: go on from there (from the start once it is over). Then the new document at once.
     */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val left = extra.getOrElse(0) { 0f }
        if (Farm.running(context)) Farm.pauseAt(context, left)       // a pause keeps the chosen minutes
        else { if (left < 0.5f) Farm.reset(context) else Farm.setLeft(context, left); Farm.start(context) }
        if (Real.haptics(context, "farm")) InkWidgets.buzz(context, listOf(Triple(0f, 12L, 140), Triple(0.12f, 8L, 70)))
        FarmDef.refresh(context); FarmWideDef.refresh(context)   // one timer, both sizes
    }

    override fun tap(context: Context, x: Float, y: Float) {
        if (Farm.elapsed(context) >= Farm.minutes(context) * 60f) Farm.reset(context)
        if (Farm.running(context)) Farm.pause(context) else Farm.start(context)
        if (Real.haptics(context, "farm")) InkWidgets.buzz(context, listOf(Triple(0f, 12L, 140), Triple(0.12f, 8L, 70)))
        FarmDef.refresh(context); FarmWideDef.refresh(context)   // one timer, both sizes
    }
}

/** The farm timer's own time: how many minutes, and how much of it has run. */
object Farm {
    private fun prefs(context: Context) = context.getSharedPreferences("farm", Context.MODE_PRIVATE)
    fun minutes(context: Context) = prefs(context).getInt("minutes", 25)
    fun setMinutes(context: Context, value: Int) { prefs(context).edit().putInt("minutes", value).apply(); reset(context) }
    fun running(context: Context) = prefs(context).getLong("start", 0L) > 0L
    fun elapsed(context: Context): Float {
        val p = prefs(context)
        val start = p.getLong("start", 0L)
        return p.getFloat("acc", 0f) + if (start > 0L) (System.currentTimeMillis() - start) / 1000f else 0f
    }
    fun start(context: Context) { prefs(context).edit().putLong("start", System.currentTimeMillis()).apply(); alarm(context) }
    fun pause(context: Context) { prefs(context).edit().putFloat("acc", elapsed(context)).putLong("start", 0L).apply(); alarm(context) }
    fun reset(context: Context) { prefs(context).edit().putFloat("acc", 0f).putLong("start", 0L).apply(); alarm(context) }
    /** Paused with [secs] left of the chosen minutes (the setting stays). Nothing left: over, the next tap starts afresh. */
    fun pauseAt(context: Context, secs: Float) {
        val total = minutes(context) * 60f
        prefs(context).edit().putFloat("acc", (total - secs).coerceIn(0f, total)).putLong("start", 0L).apply()
        alarm(context)
    }

    /** After a reboot: the alarm at the end of a running timer is set again. */
    fun restoreAlarm(context: Context) = alarm(context)

    /** Stopped, with [secs] left (the minutes rounded up, the rest counted as already run). */
    fun setLeft(context: Context, secs: Float) {
        val m = kotlin.math.ceil(secs / 60f).toInt().coerceIn(1, 60)
        prefs(context).edit().putInt("minutes", m).putFloat("acc", m * 60f - secs).putLong("start", 0L).apply()
        alarm(context)
    }

    private fun alarmIntent(context: Context) = android.app.PendingIntent.getBroadcast(
        context, 911, android.content.Intent(context, FarmAlarm::class.java),
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
    )

    /** Running: the alarm at the end (the widget counts down by itself, the app only buzzes). Stopped: none. */
    private fun alarm(context: Context) {
        val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val left = minutes(context) * 60f - elapsed(context)
        if (running(context) && left > 0f) alarms.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
            android.os.SystemClock.elapsedRealtime() + (left * 1000).toLong(), alarmIntent(context))
        else alarms.cancel(alarmIntent(context))
    }
}

/** The farm's time is up: a long buzz, about two and a half seconds, growing. */
class FarmAlarm : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        if (!Farm.running(context) || Farm.elapsed(context) < Farm.minutes(context) * 60f - 2f) return
        Farm.reset(context)
        val pending = goAsync()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            FarmDef.refresh(context); FarmWideDef.refresh(context); pending.finish()
        }, 5200L)
        if (!Real.haptics(context, "farm")) return
        val hits = ArrayList<Triple<Float, Long, Int>>()
        for (i in 0 until 12) hits += Triple(i * 0.16f, 110L, 110 + i * 12)     // a quickening drum roll
        hits += Triple(2.0f, 600L, 255)                                         // and one long, strong buzz
        InkWidgets.buzz(context, hits, alarm = true)
    }
}
