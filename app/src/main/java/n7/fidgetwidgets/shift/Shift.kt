package n7.fidgetwidgets.shift

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.PI
import kotlin.random.Random

/**
 * The shift, 4×2: a countdown that is of use. In working hours: how long until work ends, and a
 * little person at a desk whose pile of papers goes down. The rest of the time: how long until work
 * begins, and the same person on a sofa. Things to tap in each scene (the person, the mug, the
 * monitor, the pile; the cat, the TV, the popcorn), a shelf that gets a new thing every day, and an
 * easter egg: pester the person five times in a row.
 *
 * The document knows the time of day itself; what day it is (a working one or not, how far the next
 * is) the app works out and bakes in, so the widget is sent again after midnight.
 */
class ShiftWidget : InkProvider(ShiftDef)

object ShiftDef : InkDef("shift", 520f, 260f, ShiftWidget::class.java, 1260, 4490) {
    const val DAILY = 8
    const val EGG_LEN = 4f
    private const val NEED = 5
    private const val GAP = 1.5f
    private const val DAY = 86400f
    private val DAYS = listOf("plant", "duck", "frame", "cactus", "trophy", "globe", "robot", "rocket")

    private object E {
        const val T = 0; const val SEC = 1; const val P = 2; const val A = 3; const val B = 4; const val C = 5; const val ET = 6
        const val DAY = 7   // since each shelf thing was tapped
        const val SIZE = DAY + ShiftDef.DAILY
    }
    private val t = V(E.T)
    private val sec = V(E.SEC)
    private val et = V(E.ET)

    private const val SECS = FIRST
    private const val WORK = FIRST + 1
    /** Hits in the work scene: the person, the mug, the monitor, the pile; then the same four of the rest scene. */
    private const val HITS = FIRST + 2
    private const val P_AT = FIRST + 10
    private const val A_AT = FIRST + 11
    private const val B_AT = FIRST + 12
    private const val C_AT = FIRST + 13
    private const val PEST = FIRST + 14
    private const val E_AT = FIRST + 15
    private const val E_NEAR = FIRST + 16
    private const val E_CHAIN = FIRST + 17
    private const val EGG = FIRST + 18
    private const val D0 = FIRST + 19
    private const val REST = D0 + 2 * DAILY
    private const val SLOTS = 20 + 2 * DAILY

    /** What the app knows and the document does not: the hours, and what kind of day today is. */
    class Plan(val start: Float, val end: Float, val workToday: Boolean, val nextGap: Float, val prevGap: Float, val force: Int) {
        fun working(sec: Float) = if (force != 0) force == 1 else workToday && sec >= start && sec < end
        fun left(sec: Float) = if (workToday && sec < start) start - sec else if (workToday && sec < end) end - sec else DAY - sec + nextGap
    }

    fun plan(context: Context): Plan {
        val start = Shifts.start(context) * 3600f
        val end = Shifts.end(context) * 3600f
        val mode = Shifts.days(context)
        fun works(c: Calendar) = when (c.get(Calendar.DAY_OF_WEEK)) { Calendar.SUNDAY -> mode == 2; Calendar.SATURDAY -> mode >= 1; else -> true }
        val today = Calendar.getInstance()
        var ahead = 1
        while (ahead < 8 && !works((today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, ahead) })) ahead++
        var back = 1
        while (back < 8 && !works((today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) })) back++
        return Plan(start, end, works(today), (ahead - 1) * DAY + start, (back - 1) * DAY + (DAY - end), Shifts.force(context))
    }

    // =========================================================================================== the art (assets/shift/<style>, docs/mockups/shift-contract.md)
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float, val n: Map<String, Float>) {
        operator fun get(key: String) = n[key] ?: 0f
        /** The middle of where it is drawn (for a part with a pivot: about its pivot). */
        val cx get() = if (n.containsKey("px")) this["x"] - this["px"] + w / 2f else this["x"] + w / 2f
        val cy get() = if (n.containsKey("py")) this["y"] - this["py"] + h / 2f else this["y"] + h / 2f
    }
    private class Art(val p: Map<String, Pic>, val digits: List<Pic>, val days: List<Pic>, val box: Map<String, Map<String, Float>>) { operator fun get(name: String) = p[name] }
    val STYLES = listOf("paper", "nothing")
    private val arts = HashMap<String, Art?>()

    private fun art(context: Context): Art? {
        val dir = "shift/" + STYLES[Shifts.style(context)]
        if (arts.containsKey(dir)) return arts[dir]
        val art = try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val u = w / m.getDouble("frame").toFloat()
            fun nums(o: JSONObject?) = o?.keys()?.asSequence()?.toList()?.associateWith { o.getDouble(it).toFloat() * u } ?: emptyMap()
            fun pic(file: String, o: JSONObject?): Pic {
                val bytes = context.assets.open("$dir/$file.webp").use { it.readBytes() }
                val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val n = nums(o)
                return Pic(b, EncodedImage(bytes, b.width, b.height), n["w"] ?: w, n["h"] ?: h, n)
            }
            val work = m.getJSONObject("work")
            val rest = m.getJSONObject("rest")
            val parts = HashMap<String, Pic>()
            for (name in listOf("bg_work", "bg_rest")) parts[name] = pic(name, null)
            for (name in listOf("cap_work", "cap_rest", "cap_free")) parts[name] = pic(name, m.getJSONObject("caption"))
            for (name in listOf("pip_on", "pip_off")) parts[name] = pic(name, m.getJSONObject("pips"))
            parts["colon"] = pic("colon", m.getJSONObject("clock"))
            for (key in listOf("body", "head", "arm_a", "arm_b")) parts["w_$key"] = pic("w_$key", work.getJSONObject(key))
            for (key in listOf("desk", "monitor", "mug", "steam", "sheet")) parts[key] = pic(key, work.getJSONObject(key))
            for (file in listOf("screen_a", "screen_b")) parts[file] = pic(file, work.getJSONObject("screen"))
            for (key in listOf("body", "head", "leg")) parts["r_$key"] = pic("r_$key", rest.getJSONObject(key))
            for (key in listOf("cat_body", "cat_tail", "tv", "bowl", "corn", "zzz", "feather", "heart")) parts[key] = pic(key, rest.getJSONObject(key))
            for (file in listOf("tv_a", "tv_b")) parts[file] = pic(file, rest.getJSONObject("tv_screen"))
            val days = m.getJSONObject("days")
            Art(parts, (0..9).map { pic("digit_$it", m.getJSONObject("clock")) }, DAYS.map { pic("day_$it", days.getJSONObject(it)) },
                listOf("clock", "caption", "pips", "shelf").associateWith { nums(m.getJSONObject(it)) })
        } catch (e: Exception) { android.util.Log.w("Shift", "no art in $dir, drawing plainly: $e"); null }
        arts[dir] = art
        return art
    }

    private fun Ink.pic(p: Pic, x: Float, y: Float, alpha: X? = null) = image(p.bmp, p.enc, x, y, p.w, p.h, alpha)
    /** A part where the art puts it. */
    private fun Ink.put(p: Pic?) { if (p != null) pic(p, p["x"], p["y"]) }
    /** A part turned about its pivot (and moved, and scaled). */
    private fun Ink.turn(p: Pic?, deg: X?, dx: X = k(0f), dy: X = k(0f), scale: X = k(1f)) { if (p != null) at(dx + p["x"], dy + p["y"], deg, scale) { pic(p, -p["px"], -p["py"]) } }

    /** Tap boxes (centre x, centre y, half width, half height): the person, the first thing, the second, the third; work then rest. */
    private fun zones(a: Art?): List<FloatArray> {
        fun box(p: Pic?, grow: Float = 6f) = if (p == null) floatArrayOf(-999f, -999f, 1f, 1f) else floatArrayOf(p.cx, p.cy, p.w / 2f + grow, p.h / 2f + grow)
        if (a == null) return List(8) { box(null) }
        return listOf(box(a["w_body"], 10f), box(a["mug"], 10f), box(a["monitor"]), a["sheet"].let { s -> if (s == null) box(null) else floatArrayOf(s["x"] + s.w / 2f, s["y"] - s["rise"] * 5f, s.w / 2f + 8f, s["rise"] * 7f + 12f) },
            box(a["r_body"], 4f), box(a["cat_body"], 10f), box(a["tv"]), box(a["bowl"], 10f))
    }
    private fun shelf(a: Art?, i: Int): FloatArray {
        val s = a?.box?.get("shelf") ?: return floatArrayOf(-999f, -999f, 1f, 1f)
        val d = a.days[i]
        return floatArrayOf((s["x"] ?: 0f) + i * (s["step"] ?: 0f), (s["y"] ?: 0f) - d.h / 2f, d.w / 2f + 4f, d.h / 2f + 8f)
    }

    // =========================================================================================== the drawing
    private fun draw(context: Context): Ink = Ink().apply {
        val a = art(context)
        val plan = plan(context)
        val things = Shifts.things(context)
        // ---- what the clock says: are we at work, how long is left, how much of the stretch is behind
        val today = if (plan.workToday) 1f else 0f
        val inWork = if (plan.force != 0) k(if (plan.force == 1) 1f else 0f) else step(sec - plan.start + 0.5f) * step(plan.end - sec) * today
        val before = step(plan.start - sec) * today
        val after = 1f - step(sec - plan.start + 0.5f) * step(plan.end - sec) * today - before
        val left = step(sec - plan.start + 0.5f) * step(plan.end - sec) * today * (plan.end - sec) + before * (plan.start - sec) + after * (DAY + plan.nextGap - sec)
        val since = if (plan.workToday) -plan.end else plan.prevGap
        val done = clamp01(step(sec - plan.start + 0.5f) * step(plan.end - sec) * today * ((sec - plan.start) / (plan.end - plan.start)) +
            before * ((sec + plan.prevGap) / (plan.prevGap + plan.start)) + after * ((sec + since) / (DAY + since + plan.nextGap)))
        val pt = V(E.P); val at1 = V(E.A); val bt = V(E.B); val ct = V(E.C)
        val egg = window(et, 0f, EGG_LEN)

        if (a == null) {
            box(0f, 0f, w, h, 0f, 0xFF1B1D22.toInt())
            words("осталось", 40f, 70f, 20f, 0xFF8A8A93.toInt())
            number(floor(left / 3600f), 2, true, k(40f), k(150f), 64f, 0xFFF4F4F5.toInt())
            number(floor(left / 60f) % 60f, 2, true, k(150f), k(150f), 64f, 0xFFF4F4F5.toInt())
            number(left % 60f, 2, true, k(260f), k(150f), 64f, 0xFF8A8A93.toInt())
            return@apply
        }

        fun shelfThings() {
            for (i in 0 until things) {
                val z = shelf(a, i)
                val d = a.days[i]
                val s = V(E.DAY + i)
                at(k(z[0]), k(z[1] + d.h / 2f) - sin(clamp01(s / 0.45f) * PI.toFloat()) * 12f, spring(s, 16f, 4f) * 14f) { pic(d, -d.w / 2f, -d.h) }
            }
        }

        // ---- at work
        only(inWork) {
            put(a["bg_work"])
            shelfThings()
            put(a["monitor"])
            val off = window(bt, 0f, 2.6f)
            a["screen_a"]?.let { s -> pic(s, s["x"], s["y"], 1f - off + sin(t * 23f) * 0.04f) }
            a["screen_b"]?.let { s -> only(off) { pic(s, s["x"], s["y"]) } }
            // the person: types away; poked, looks up and types like mad
            val poked = window(pt, 0f, 1.4f)
            val rage = egg * step(et - 0.5f)
            put(a["w_body"])
            turn(a["w_arm_a"], sin(t * 17f) * (3f + poked * 7f) + rage * 150f)
            turn(a["w_arm_b"], sin(t * 19f + 1f) * (3f + poked * 7f) - rage * 150f)
            turn(a["w_head"], sin(t * 1.3f) * 3f + spring(pt, 14f, 4f) * 12f + rage * sin(et * 30f) * 6f)
            put(a["desk"])
            // the mug hops; steam rises from it
            a["mug"]?.let { m ->
                turn(m, spring(at1, 16f, 4f) * 10f, dy = sin(clamp01(at1 / 0.4f) * PI.toFloat()) * -10f)
                a["steam"]?.let { st -> for (i in 0 until 3) { val up = (t * 0.35f + i / 3f) % 1f; at(k(m["x"]) + sin(t * 1.5f + i * 2f) * 3f, k(m["y"] - m.h) - up * 26f, sin(t + i) * 10f, 0.6f + up * 0.6f) { pic(st, -st.w / 2f, -st.h / 2f, (1f - up) * 0.8f) } } }
            }
            // the pile: the less of the day is left, the lower; a poke sends the top sheet flying
            a["sheet"]?.let { s ->
                for (i in 0 until 12) gate(step((1f - done) * 12f - i + 0.5f), s["x"] + s.w / 2f, s["y"]) { pic(s, s["x"] + (if (i % 2 == 0) 0f else 1.5f), s["y"] - i * s["rise"]) }
                gate(window(ct, 0f, 1.2f), s["x"], s["y"]) { at(k(s["x"] + s.w / 2f) + ct * 90f, k(s["y"] - 40f) - sin(ct * 2.6f) * 50f, ct * 400f, 1f - ct * 0.4f) { pic(s, -s.w / 2f, -s.h / 2f, 1f - smooth((ct - 0.8f) / 0.4f)) } }
            }
        }

        // ---- at rest
        only(1f - inWork) {
            put(a["bg_rest"])
            shelfThings()
            // the cat: its tail sways; stroked, it whips and a heart goes up
            turn(a["cat_tail"], sin(t * 2f) * 12f + spring(at1, 13f, 3f) * 40f)
            put(a["cat_body"])
            a["heart"]?.let { hrt -> a["cat_body"]?.let { c -> gate(window(at1, 0f, 1.1f), c.cx, c.cy) { at(k(c.cx), k(c["y"]) - at1 * 30f, null, spring(at1, 12f, 4f) * 0.5f + clamp01(at1 * 6f)) { pic(hrt, -hrt.w / 2f, -hrt.h / 2f, 1f - smooth((at1 - 0.7f) / 0.4f)) } } } }
            val jolt = spring(pt, 15f, 4f)
            a["r_body"]?.let { b -> at(k(b["x"] + b.w / 2f), k(b["y"] + b.h) - jolt * 5f, null, k(1f), sin(t * 1.1f) * 0.012f + 1f) { pic(b, -b.w / 2f, -b.h) } }
            turn(a["r_leg"], sin(t * 1.2f) * 9f + jolt * 30f)
            turn(a["r_head"], sin(t * 0.8f) * 3f + jolt * 12f)
            // asleep at night
            val asleep = step(sec - 23f * 3600f) + step(6.5f * 3600f - sec)
            a["zzz"]?.let { z -> a["r_head"]?.let { hd -> gate(asleep, hd["x"], hd["y"]) { for (i in 0 until 3) { val up = (t * 0.3f + i / 3f) % 1f; at(k(hd["x"]) + up * 18f + sin(t * 2f + i) * 3f, k(hd["y"] - 20f) - up * 40f, null, 0.5f + up * 0.8f) { pic(z, -z.w / 2f, -z.h / 2f, 1f - up) } } } } }
            put(a["tv"])
            val flick = window(bt, 0f, 0.5f)
            val which = step(sin(t * 0.7f) + flick * sin(bt * 40f) * 3f)
            a["tv_a"]?.let { s -> only(which) { pic(s, s["x"], s["y"]) } }
            a["tv_b"]?.let { s -> only(1f - which) { pic(s, s["x"], s["y"]) } }
            // the bowl hops and popcorn jumps out
            a["bowl"]?.let { b ->
                turn(b, spring(ct, 16f, 4f) * 8f, dy = sin(clamp01(ct / 0.4f) * PI.toFloat()) * -8f)
                a["corn"]?.let { c -> gate(window(ct, 0f, 1f), b["x"], b["y"]) { for (i in 0 until 7) { val side = (i - 3) * 9f; at(k(b["x"]) + ct * side * 1.6f, k(b["y"] - b.h) - sin(clamp01(ct) * PI.toFloat()) * (30f + i * 5f), ct * (300f + i * 60f)) { pic(c, -c.w / 2f, -c.h / 2f) } } } }
            }
        }

        // ---- the countdown: a tag that says what is counted, the digits (each bobbing by itself), ten pips
        a.box["caption"]?.let { c ->
            val x = c["x"] ?: 0f; val y = c["y"] ?: 0f
            val free = if (plan.workToday || plan.force != 0) 0f else 1f
            at(k(x), k(y) + sin(t * 0.9f) * 1.2f, sin(t * 0.7f) * 1.2f) {
                a["cap_work"]?.let { p -> only(inWork) { pic(p, 0f, 0f) } }
                a["cap_rest"]?.let { p -> only((1f - inWork) * (1f - free)) { pic(p, 0f, 0f) } }
                a["cap_free"]?.let { p -> only((1f - inWork) * free) { pic(p, 0f, 0f) } }
            }
        }
        a.box["clock"]?.let { c ->
            val hh = floor(left / 3600f)
            val mm = floor(left / 60f) % 60f
            val ss = left % 60f
            val places = listOf(floor(hh / 10f), hh % 10f, floor(mm / 10f), mm % 10f, floor(ss / 10f), ss % 10f)
            val dw = c["w"] ?: 0f; val dh = c["h"] ?: 0f; val cw = c["colonW"] ?: 0f; val gap = c["gap"] ?: 0f
            var x = (c["x"] ?: 130f) - (dw * 6f + cw * 2f + gap * 7f) / 2f
            val cy = c["y"] ?: 130f
            for (place in 0 until 6) {
                if (place == 2 || place == 4) { a["colon"]?.let { col -> at(k(x + cw / 2f), k(cy), null, sin(t * 3.14f) * 0.05f + 1f) { image(col.bmp, col.enc, -cw / 2f, -dh / 2f, cw, dh) } }; x += cw + gap }
                val bob = k(cy) + sin(t * 1.3f + place * 1.1f) * 1.6f
                val lean = sin(t * 0.9f + place * 1.7f) * 2f
                for (n in 0..9) only(1f - step(abs(places[place] - n.toFloat()) - 0.5f)) { at(k(x + dw / 2f), bob, lean) { image(a.digits[n].bmp, a.digits[n].enc, -dw / 2f, -dh / 2f, dw, dh) } }
                x += dw + gap
            }
        }
        a.box["pips"]?.let { c ->
            val on = a["pip_on"]; val off = a["pip_off"]
            if (on != null && off != null) for (i in 0 until 10) {
                val x = (c["x"] ?: 0f) + i * (c["step"] ?: 0f)
                val y = c["y"] ?: 0f
                pic(off, x, y)
                gate(step(done * 10f - i - 0.5f), x + on.w / 2f, y + on.h / 2f) { pic(on, x, y) }
            }
        }

        // ---- the egg: enough! papers (or feathers) all over, flying at you
        gate(egg * step(et - 0.5f), w / 2f, h / 2f) {
            val q = Random(9)
            val flying = et - 0.5f
            val body = a["w_body"]
            val ox = (body?.cx ?: 380f); val oy = (body?.cy ?: 150f)
            for (i in 0 until 20) {
                val ang = q.nextFloat() * 2f * PI.toFloat()
                val z = q.nextFloat()
                val d = easeOut(flying / 1.8f) * (60f + z * 240f)
                val fade = 1f - smooth((flying - 2.4f) / 0.9f)
                at(k(ox) + d * kotlin.math.cos(ang), k(oy) + d * kotlin.math.sin(ang) * 0.6f + flying * flying * 14f, flying * (200f + i * 37f), (flying * z * 2.2f + 1f) * fade) {
                    a["sheet"]?.let { s -> only(inWork) { pic(s, -s.w / 2f, -s.h / 2f) } }
                    a["feather"]?.let { f -> only(1f - inWork) { at(k(0f), k(0f), null, k(1.6f)) { pic(f, -f.w / 2f, -f.h / 2f) } } }
                }
            }
            at(k(w * 0.7f), k(70f), sin(flying * 20f) * 3f * (1f - smooth(flying)), spring(flying, 10f, 3f) * 0.4f + 1f) {
                only(inWork) { for ((ox, oy) in listOf(-2.5f to 0f, 2.5f to 0f, 0f to -2.5f, 0f to 2.5f, -2f to -2f, 2f to 2f, -2f to 2f, 2f to -2f)) words("ХВАТИТ!", ox, oy, 38f, 0xFFFFF4DC.toInt(), anchor = 0f, bold = true); words("ХВАТИТ!", 0f, 0f, 38f, 0xFFC8321E.toInt(), anchor = 0f, bold = true) }
                only(1f - inWork) { for ((ox, oy) in listOf(-2.5f to 0f, 2.5f to 0f, 0f to -2.5f, 0f to 2.5f, -2f to -2f, 2f to 2f, -2f to 2f, 2f to -2f)) words("ОТСТАНЬ!", ox, oy, 38f, 0xFFFFF4DC.toInt(), anchor = 0f, bold = true); words("ОТСТАНЬ!", 0f, 0f, 38f, 0xFFC8321E.toInt(), anchor = 0f, bold = true) }
            }
        }
    }

    // =========================================================================================== the document
    override val daily = true
    override fun minutely(context: Context) = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val a = art(context)
        val plan = plan(context)
        val zones = zones(a)
        val things = Shifts.things(context)
        return InkDoc.build(
            profile.withEncodedImages(), w, h, "Shift", SLOTS, draw(context), 0xFF1B1D22.toInt(), if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun rfloor(x: RFloat) = androidx.compose.remote.creation.floor(x)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    // the time of day, and whether it is working time now
                    set(SECS, rfloor(rf(RemoteContext.FLOAT_TIME_IN_HR)) * 3600f + (rfloor(rf(RemoteContext.FLOAT_TIME_IN_MIN)) % 60f) * 60f)
                    set(WORK, when (plan.force) { 1 -> rf(1f); 2 -> rf(0f); else -> if (plan.workToday) step(v(SECS) - plan.start + 30f) * step(v(SECS) * -1f + plan.end) else rf(0f) })
                    set(REST, v(WORK) * -1f + 1f)
                    // what the tap landed on: four things of the scene that is on
                    for (i in 0 until 8) {
                        val z = zones[i]
                        val on = if (i < 4) v(WORK) else v(REST)
                        set(HITS + i, v(T1) * on * inBox(z[0], z[1], z[2], z[3]))
                    }
                    set(PEST, v(HITS) + v(HITS + 4))
                    mark(P_AT, v(PEST)); mark(A_AT, v(HITS + 1) + v(HITS + 5)); mark(B_AT, v(HITS + 2) + v(HITS + 6)); mark(C_AT, v(HITS + 3) + v(HITS + 7))
                    eggChain(PEST, E_AT, E_NEAR, E_CHAIN, EGG, NEED, GAP, EGG_LEN)
                    for (i in 0 until DAILY) {
                        val z = shelf(a, i)
                        set(D0 + i * 2, if (i < things) v(T1) * inBox(z[0], z[1], z[2], z[3]) else rf(0f))
                        mark(D0 + i * 2 + 1, v(D0 + i * 2))
                    }
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    arrayOf(clock, secOfDay, since(P_AT), since(A_AT), since(B_AT), since(C_AT), since(EGG)) + Array(DAILY) { since(D0 + it * 2 + 1) }
                }
            },
            cover = true, fps = 30,
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private var pAt = -100f
    private var aAt = -100f
    private var bAt = -100f
    private var cAt = -100f
    private val thingAt = FloatArray(DAILY) { -100f }
    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private fun secNow() = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 3600f + it.get(Calendar.MINUTE) * 60f + it.get(Calendar.SECOND) }

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float) = FloatArray(E.SIZE).also {
        it[E.T] = t; it[E.SEC] = secNow(); it[E.P] = t - pAt; it[E.A] = t - aAt; it[E.B] = t - bAt; it[E.C] = t - cAt; it[E.ET] = t - chain.eggAt
        for (i in 0 until DAILY) it[E.DAY + i] = t - thingAt[i]
    }
    override fun moving(t: Float) = t - pAt < 1.5f || t - aAt < 1.2f || t - bAt < 2.7f || t - cAt < 1.3f || chain.playing(t) || thingAt.any { t - it < 1f }

    /** Older phones: the four things of the scene on now (the person on top of them, as [tap] lets it win), and the shelf over all. */
    override fun tapZones(context: Context): List<n7.fidgetwidgets.ink.TapZone> {
        val a = art(context)
        val from = if (plan(context).working(secNow())) 0 else 4
        val boxes = zones(a)
        return (3 downTo 0).map { n7.fidgetwidgets.ink.TapZone.box(boxes[from + it]) } +
            (0 until Shifts.things(context)).map { n7.fidgetwidgets.ink.TapZone.box(shelf(a, it)) }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        val now = now()
        val a = art(context)
        val haptics = Shifts.haptics(context)
        fun hit(z: FloatArray) = kotlin.math.abs(x - z[0]) < z[2] && kotlin.math.abs(y - z[1]) < z[3]
        val thing = (0 until Shifts.things(context)).firstOrNull { hit(shelf(a, it)) }
        if (thing != null) { thingAt[thing] = now; if (haptics) InkWidgets.click(context, 150); return }
        val zones = zones(a)
        val from = if (plan(context).working(secNow())) 0 else 4
        when ((0 until 4).firstOrNull { hit(zones[from + it]) }) {
            0 -> { pAt = now; if (chain.hit(now)) { if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 400L, 60), Triple(0.5f, 90L, 255))) } else if (haptics) InkWidgets.click(context, 170) }
            1 -> { aAt = now; if (haptics) InkWidgets.click(context, 120) }
            2 -> { bAt = now; if (haptics) InkWidgets.click(context, 200) }
            3 -> { cAt = now; if (haptics) InkWidgets.click(context, 140) }
            else -> {}
        }
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(hour: Float, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f; it[E.SEC] = hour * 3600f + 11f; it[E.P] = 100f; it[E.A] = 100f; it[E.B] = 100f; it[E.C] = 100f; it[E.ET] = 100f
            for (i in 0 until DAILY) it[E.DAY + i] = 100f
            body(it)
        }
        val out = arrayListOf("утро 8" to e(8f), "работа 10" to e(10f), "работа 17" to e(17.5f), "тык" to e(12f) { it[E.P] = 0.2f; it[E.A] = 0.2f; it[E.B] = 0.5f; it[E.C] = 0.3f },
            "вечер 20" to e(20f), "вечер тык" to e(21f) { it[E.P] = 0.2f; it[E.A] = 0.3f; it[E.B] = 0.2f; it[E.C] = 0.3f }, "ночь 2" to e(2f), "полка" to e(13f) { for (i in 0 until DAILY) it[E.DAY + i] = 0.2f })
        for (s in listOf(0.8f, 1.6f, 2.8f)) { out += "яйцо $s" to e(11f) { it[E.ET] = s }; out += "яйцо дома $s" to e(21f) { it[E.ET] = s } }
        return out
    }
}

object Shifts {
    private fun prefs(context: Context) = context.getSharedPreferences("shift", Context.MODE_PRIVATE)
    /** Which look: an index into [ShiftDef.STYLES]. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, ShiftDef.STYLES.size - 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    /** Work begins and ends at these hours. */
    fun start(context: Context) = prefs(context).getInt("start", 9)
    fun end(context: Context) = prefs(context).getInt("end", 18).coerceAtLeast(start(context) + 1)
    fun setHours(context: Context, start: Int, end: Int) = prefs(context).edit().putInt("start", start).putInt("end", end).apply()
    /** 0: Monday to Friday, 1: Monday to Saturday, 2: every day. */
    fun days(context: Context) = prefs(context).getInt("days", 0)
    fun setDays(context: Context, value: Int) = prefs(context).edit().putInt("days", value).apply()
    /** For checking: 0 by the clock, 1 always at work, 2 always at rest. */
    fun force(context: Context) = if (n7.fidgetwidgets.engine.WidgetEngine.debug(context)) prefs(context).getInt("force", 0) else 0
    fun setForce(context: Context, value: Int) = prefs(context).edit().putInt("force", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    fun forcedDay(context: Context) = if (n7.fidgetwidgets.engine.WidgetEngine.debug(context)) prefs(context).getInt("day", 0) else 0
    fun setDay(context: Context, value: Int) = prefs(context).edit().putInt("day", value).apply()
    fun day(context: Context): Int {
        val p = prefs(context)
        val forced = p.getInt("day", 0)
        if (forced > 0) return forced
        val today = java.time.LocalDate.now().toEpochDay()
        if (!p.contains("born")) p.edit().putLong("born", today).apply()
        return (today - p.getLong("born", today)).toInt() + 1
    }
    /** How many things stand on the shelf: the first comes on day 2. */
    fun things(context: Context) = (day(context) - 1).coerceIn(0, ShiftDef.DAILY)
}
