package n7.fidgetwidgets.lab.d

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.K
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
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
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI

/**
 * 08 «МКС над тобой», 4×2: the sky dome over the user, the next visible ISS pass drawn on it as a
 * dotted arc, worked out on the phone (SGP4 from CelesTrak's TLE, once a day). During the pass the
 * document moves the station along the arc by itself (the arc's points and times are in it); the
 * right side says when, from where to where, how long and how high. Egg: a tap in the minute of
 * the highest point: the ISS turns to the viewer, unfolds its panels over the whole widget, waves
 * them and flies back leaving a glowing trail.
 */
class IssWidget : FeedProvider(IssDef, IssFeed)

object IssFeed : Feed(IssDef, 9448) {
    private const val URL = "https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=TLE"

    override fun fetch(context: Context): Boolean {
        val kp = try { Kp.fetch(context) } catch (t: Throwable) { false }
        return fetchTle(context) || kp
    }

    private fun fetchTle(context: Context): Boolean {
        val p = Store.prefs(context)
        if (System.currentTimeMillis() - p.getLong("tleAt", 0L) < 20 * 3600_000L) return false
        val text = Net.get(URL) ?: return false
        val lines = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val l1 = lines.firstOrNull { it.startsWith("1 ") } ?: return false
        val l2 = lines.firstOrNull { it.startsWith("2 ") } ?: return false
        try { Sgp4(l1, l2) } catch (t: Throwable) { return false }
        p.edit().putString("tle1", l1).putString("tle2", l2).putLong("tleAt", System.currentTimeMillis()).apply()
        IssDef.forget()
        return true
    }

    /** Wakes up before the next pass (so that the document holds it), after it, and at least every 25 minutes (the ground track). */
    override fun next(context: Context): Long {
        val now = System.currentTimeMillis()
        var at = now + 25 * 60_000L
        val pass = IssDef.nextPass(context, now)
        if (pass != null) {
            val soon = pass.rise - 22 * 60_000L
            at = if (soon > now) minOf(at, soon) else minOf(at, pass.set + 15_000L)
        }
        return at
    }
}

object IssDef : InkDef("lab_iss", 540f, 260f, IssWidget::class.java, 9400, 9497) {
    const val EGG_LEN = 4.5f
    /** The pass shown at this speed in the page's preview (about 20 s for the whole pass). */
    private const val PREVIEW_LEN = 20f

    private const val CX = 170f
    private const val CY = 188f
    private const val RX = 150f
    private const val RY = 158f
    private val CT = kotlin.math.cos(0.26).toFloat()
    private val SN = kotlin.math.sin(0.26).toFloat()
    private const val PX = 352f      // the right panel
    private const val GX0 = 352f
    private const val GX1 = 526f
    private const val GY = 214f
    private const val TRACK_STEP = 240   // seconds between ground-track points
    private const val TRACK_N = 26

    private val SUN = Pal.rgb(255f, 236f, 204f)
    private val GOLD = 0xFFC9A24A.toInt()
    private val GOLD_L = 0xFFF3D98C.toInt()
    private val METAL = 0xFF9A9890.toInt()

    private object E { const val T = 0; const val P = 1; const val ET = 2; const val G = 3; const val MT = 4; const val R = 5; const val SIZE = 6 }
    private val t = V(E.T)
    private val pT = V(E.P)
    private val et = V(E.ET)
    private val gT = V(E.G)
    private val mt = V(E.MT)
    private val since = V(E.R)

    private const val START = FIRST
    private const val TAPAT = FIRST + 1
    private const val HIT = FIRST + 2
    private const val EGG = FIRST + 3
    private const val PT = FIRST + 4
    private const val FREE = FIRST + 5
    private const val SLOTS = 6

    private val DIRS = listOf("севера", "северо-востока", "востока", "юго-востока", "юга", "юго-запада", "запада", "северо-запада")
    private val DIRS2 = listOf("север", "северо-восток", "восток", "юго-восток", "юг", "юго-запад", "запад", "северо-запад")
    private val WEEKF = listOf("воскресенье", "понедельник", "вторник", "среду", "четверг", "пятницу", "субботу")

    val previewPass = Preview()
    val previewEgg = Preview()
    val previewGlow = Preview()

    // ---- data

    private class Cache(val key: String, val at: Long, val passes: List<Pass>, val sat: Sgp4)
    @Volatile private var cache: Cache? = null

    fun forget() { cache = null }
    fun placeChanged(context: Context) { forget(); refresh(context) }

    private fun sat(context: Context): Sgp4? {
        val p = Store.prefs(context)
        val l1 = p.getString("tle1", null) ?: return null
        val l2 = p.getString("tle2", null) ?: return null
        return try { Sgp4(l1, l2) } catch (t: Throwable) { null }
    }

    /** Passes over the next 3 days (worked out at most once an hour, or when the place or the TLE changes). */
    private fun passes(context: Context, now: Long): Pair<Sgp4, List<Pass>>? = synchronized(this) {
        val lat = Place.lat(context)
        val lon = Place.lon(context)
        val key = "$lat;$lon;" + Store.prefs(context).getString("tle1", "")
        cache?.let { if (it.key == key && now - it.at < 3600_000L) return it.sat to it.passes }
        val sat = sat(context) ?: return null
        val list = Pass.find(sat, lat, lon, now - 20 * 60_000L, 3)
        cache = Cache(key, now, list, sat)
        return sat to list
    }

    /** The next visible pass that has not ended yet. */
    fun nextPass(context: Context, now: Long): Pass? = passes(context, now)?.second?.firstOrNull { it.visible && it.set > now }

    /** What one document shows: built at [built] (wall ms). */
    private class Plan(val built: Long, val pass: Pass?, val haveTle: Boolean, val animated: Boolean, val track: List<FloatArray>, val path: List<FloatArray>, val you: FloatArray, val glow: Kp.Glow?)

    private fun plan(context: Context, preview: Boolean, glowPreview: Boolean = false): Plan {
        val now = System.currentTimeMillis()
        val got = passes(context, now)
        val pass = got?.second?.firstOrNull { it.visible && it.set > now }
        val lat = Place.lat(context)
        val lon = Place.lon(context)
        val gw = GX1 - GX0
        fun gx(lo: Double) = GX0 + (((lo - lon + 540.0) % 360.0) / 360.0).toFloat() * gw
        fun gy(la: Double) = GY - (la / 52.0).toFloat() * 14f
        val track = ArrayList<FloatArray>()
        val path = ArrayList<FloatArray>()
        got?.first?.let { sat ->
            for (i in 0 until TRACK_N) Pass.subPoint(sat, now + i * TRACK_STEP * 1000L)?.let { track += floatArrayOf(gx(it[1]), gy(it[0]), 1f) }
            for (i in 0 until 48) Pass.subPoint(sat, now + i * 120_000L)?.let { path += floatArrayOf(gx(it[1]), gy(it[0])) }
            // a segment that wraps round the map's edge is not drawn as a streak across it
            for (i in track.indices) {
                val wrapsNext = i + 1 < track.size && kotlin.math.abs(track[i + 1][0] - track[i][0]) > gw / 2f
                val wrapsPrev = i > 0 && kotlin.math.abs(track[i][0] - track[i - 1][0]) > gw / 2f
                if (wrapsNext || wrapsPrev) track[i][2] = 0f
            }
        }
        val animated = pass != null && (preview || pass.rise - now < 28 * 60_000L)
        val need = Kp.need(Kp.geomag(lat, lon))
        val glow = if (glowPreview) Kp.Glow(true, now, maxOf(need, 7f).coerceAtMost(9f), need) else try { Kp.glow(context, lat, lon, now) } catch (t: Throwable) { null }
        return Plan(now, pass, got != null, animated, track, path, floatArrayOf(GX0 + gw / 2f, gy(lat)), glow)
    }

    // ---- geometry

    /** (alt, az) degrees → the oblique half-dome (the viewer faces north, a little from above). */
    private fun proj(alt: Double, az: Double): FloatArray {
        val a = alt * PI / 180; val z = az * PI / 180; val ca = kotlin.math.cos(a)
        val e = ca * kotlin.math.sin(z); val n = ca * kotlin.math.cos(z); val u = kotlin.math.sin(a)
        return floatArrayOf(CX + RX * e.toFloat(), CY - RY * (u.toFloat() * CT + n.toFloat() * SN), n.toFloat())
    }

    private fun dirIdx(az: Double) = (Math.round(((az % 360 + 360) % 360) / 45.0) % 8).toInt()

    private fun hhmm(ms: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    private fun dayWord(ms: Long, now: Long): Pair<Int, String> {
        val a = Calendar.getInstance().apply { timeInMillis = now }
        val b = Calendar.getInstance().apply { timeInMillis = ms }
        val days = ((b.apply { set(Calendar.HOUR_OF_DAY, 12) }.timeInMillis - a.apply { set(Calendar.HOUR_OF_DAY, 12) }.timeInMillis + 43200_000L) / 86400_000L).toInt()
        return days to when (days) { 0 -> "сегодня"; 1 -> "завтра"; else -> "в " + WEEKF[Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK) - 1] }
    }

    // ---- the drawing

    private fun draw(context: Context, plan: Plan): Ink = Ink().apply {
        val pass = plan.pass
        val dur = pass?.let { (it.set - it.rise) / 1000f } ?: 300f
        val a = pass?.let { (it.visFrom - it.rise) / 1000f } ?: 0f
        val b = pass?.let { (it.visTo - it.rise) / 1000f } ?: 0f
        val eggOn = window(et, 0f, EGG_LEN)
        val inPass = if (plan.animated) window(pT, 0f, dur) else k(0f)
        val visNow = if (plan.animated) window(pT, a, b) else k(0f)
        val after = if (plan.animated) step(pT - dur) else k(0f)

        // the card warms up while the station can be seen
        only(visNow) { box(0f, 0f, w, h, 0f, Pal.alpha(SUN, 0.05f)) }

        // ---- a real aurora tonight: a curtain rises over the north of the dome
        plan.glow?.takeIf { it.now }?.let { g -> with(Kp) { curtain(g.kp, g.need, t, since) { alt, az -> proj(alt, az) } } }

        // ---- dome
        for (alt in 0..60 step 30) {
            var az = 0.0
            while (az < 360.0) { val q = proj(alt.toDouble(), az); circle(q[0], q[1], 1.05f, if (q[2] < -0.2f) Pal.alpha(Pal.FAINT, 0.45f) else Pal.FAINT); az += if (alt == 0) 5.0 else 7.5 }
        }
        for (m in 0 until 360 step 30) for (a2 in 6 until 90 step 6) { val q = proj(a2.toDouble(), m.toDouble()); circle(q[0], q[1], 1.05f, if (q[2] < -0.2f) Pal.alpha(Pal.FAINT, 0.45f) else Pal.FAINT) }
        proj(90.0, 0.0).let { circle(it[0], it[1], 1.05f, Pal.FAINT) }
        var prev: FloatArray? = null
        for (az in 90..270 step 5) { val q = proj(0.0, az.toDouble()); prev?.let { line(k(it[0]), k(it[1]), k(q[0]), k(q[1]), 1f, Pal.LINE) }; prev = q }
        for ((name, az) in listOf("С" to 0, "В" to 90, "Ю" to 180, "З" to 270)) {
            val q = proj(0.0, az.toDouble())
            words(name, q[0] + (if (az == 90) 9f else if (az == 270) -9f else 0f), q[1] + (if (az == 0) -9f else 9f), 11f, Pal.DIM, anchor = 0f)
        }
        val glow = plan.glow
        if (glow == null) words(if (Place.own(context)) "твоё небо" else "небо Москвы", 18f, 20f, 11f, Pal.FAINT)
        else {
            val kpTxt = "Kp " + Math.round(glow.kp)
            if (glow.now) {
                words("сейчас может быть видно сияние · $kpTxt", 18f, 20f, 12f, 0xFF7FE0A8.toInt())
                words("смотри на север, низко над горизонтом", 18f, 35f, 11f, Pal.DIM)
            } else {
                val c = Calendar.getInstance().apply { timeInMillis = glow.from }
                val hr = c.get(Calendar.HOUR_OF_DAY)
                val word = if (hr in 17..23 && dayWord(glow.from, plan.built).first == 0) "вечером" else "ночью"
                words("$word может быть видно сияние · $kpTxt", 18f, 20f, 12f, 0xFF7FE0A8.toInt())
                words("после " + hhmm(glow.from) + " смотри на север", 18f, 35f, 11f, Pal.DIM)
            }
        }

        if (pass != null) {
            // ---- the predicted arc: the part in Earth's shadow (or a light sky) fainter
            val n = pass.t.size
            val pts = Array(n) { proj(pass.el[it], pass.az[it]) }
            for (i in 0 until n) {
                val p = pts[i]
                if (!pass.vis[i]) circle(p[0], p[1], 1.1f, Pal.alpha(Pal.FAINT, 0.7f))
                else {
                    gate(1f - inPass, p[0], p[1]) { circle(p[0], p[1], 1.5f, Pal.alpha(Pal.DIM, 0.6f)) }
                    gate(inPass, p[0], p[1]) { circle(p[0], p[1], 1.5f, Pal.alpha(SUN, 0.45f)) }
                }
            }
            val st = pts[pass.vis.indexOfFirst { it }.coerceAtLeast(0)]
            val en = pts[pass.vis.indexOfLast { it }.coerceAtLeast(0)]
            line(k(st[0] - 3.5f), k(st[1]), k(st[0] + 3.5f), k(st[1]), 1.2f, Pal.DIM)
            line(k(st[0]), k(st[1] - 3.5f), k(st[0]), k(st[1] + 3.5f), 1.2f, Pal.DIM)
            ring(k(en[0]), k(en[1]), k(3.2f), 1f, Pal.FAINT)

            if (plan.animated) {
                // ---- the station: moved along the arc by the document (hats over every other sample)
                val m = (n - 1) / 2
                val u = clamp01(pT / dur) * m.toFloat()
                var sx: X = k(0f); var sy: X = k(0f); var light: X = k(0f)
                for (j in 0..m) {
                    val i = j * 2
                    val hat = clamp01(1f - abs(u - j.toFloat()))
                    sx = sx + hat * pts[i][0]; sy = sy + hat * pts[i][1]
                    if (pass.vis[i]) light = light + hat
                }
                val edges = clamp01(pT / 5f) * clamp01((dur - pT) / 5f)
                val lit = light * edges * (1f - eggOn)
                // the passed part of the arc lights up behind it
                for (i in 0 until n step 2) if (pass.vis[i]) gate(step(u - i / 2f) * inPass * (1f - eggOn), pts[i][0], pts[i][1]) { circle(pts[i][0], pts[i][1], 1.9f, Pal.alpha(SUN, 0.55f)) }
                circle(sx, sy, lit * 11f, Pal.alpha(SUN, 0.12f))
                circle(sx, sy, lit * 6f, Pal.alpha(SUN, 0.25f))
                circle(sx, sy, lit * 3.1f, 0xFFFFFAF0.toInt())
                circle(sx, sy, inPass * (1f - light) * 1.6f * (1f - eggOn), Pal.FAINT)
                egg(sx * inPass + (1f - inPass) * proj(70.0, 20.0)[0], sy * inPass + (1f - inPass) * proj(70.0, 20.0)[1])
            } else egg(k(proj(70.0, 20.0)[0]), k(proj(70.0, 20.0)[1]))
        } else egg(k(proj(70.0, 20.0)[0]), k(proj(70.0, 20.0)[1]))

        // ---- right panel
        gate(1f - eggOn, 440f, 100f) {
            val before = if (plan.animated) (1f - inPass) * (1f - after) else k(1f)
            only(before) { panelBefore(plan) }
            if (pass != null && plan.animated) {
                only(visNow) { panelVisible(pass, dur, b) }
                only(inPass * (1f - visNow)) {
                    words(if (pass.darkIsShadow) "ушла в тень Земли" else "небо ещё светлое", PX, 36f, 13f, Pal.DIM)
                    dotText(hhmm(pass.visFrom), PX, 50f, 3f, Pal.DIM)
                    words(if (pass.darkIsShadow) "погасла посреди неба —" else "станцию не разглядеть —", PX, 96f, 12f, Pal.DIM)
                    words("так и бывает", PX, 111f, 12f, Pal.DIM)
                }
                only(after) {
                    words("ушла за горизонт", PX, 36f, 13f, Pal.DIM)
                    words("следующий пролёт", PX, 96f, 12f, Pal.DIM)
                    words("сейчас посчитаю", PX, 111f, 12f, Pal.DIM)
                }
            }
            // ---- mini ground track: the station always moves, seen or not
            for (p in plan.path) circle(p[0], p[1], 0.9f, Pal.FAINT)
            ring(k(plan.you[0]), k(plan.you[1]), k(4f), 1f, Pal.DIM)
            words("ты", plan.you[0], plan.you[1] + 13f, 10f, Pal.FAINT, anchor = 0f)
            words("орбита · 92 мин", GX0, 247f, 10f, Pal.FAINT)
            if (plan.track.size >= 2) {
                val ug = clamp(gT / TRACK_STEP.toFloat(), 0f, (plan.track.size - 1).toFloat())
                var gx: X = k(0f); var gy: X = k(0f); var gv: X = k(0f)
                plan.track.forEachIndexed { i, p ->
                    val hat = clamp01(1f - abs(ug - i.toFloat()))
                    gx = gx + hat * p[0]; gy = gy + hat * p[1]; if (p[2] > 0f) gv = gv + hat
                }
                circle(gx, gy, gv * 2.3f, if (pass != null && plan.animated) SUN else Pal.FG)
            }
        }

        // ---- a tap: what the station is up to
        gate(bump(mt, 0f, 0.15f, 1.8f, 2.2f) * (1f - eggOn), 18f, 27f) {
            box(14f, 14f, 262f, 24f, 8f, Pal.SEAT)
            val away = if (plan.animated) 1f - inPass else k(1f)
            only(away) { words(if (pass == null) "летает, но пролёты днём — не видно" else "не над тобой · летит 7,7 км/с", 24f, 26f, 12f, Pal.FG) }
            if (plan.animated) {
                only(visNow) { words("освещена Солнцем, а у тебя темно", 24f, 26f, 12f, Pal.FG) }
                only(inPass * (1f - visNow)) { words("в тени Земли — не видно", 24f, 26f, 12f, Pal.FG) }
            }
        }
    }

    private fun Ink.panelBefore(plan: Plan) {
        val pass = plan.pass
        if (pass == null) {
            if (!plan.haveTle) {
                words("нет данных о станции", PX, 36f, 13f, Pal.DIM)
                dotText("--:--", PX, 50f, 3f, Pal.FAINT)
                words("нужен интернет —", PX, 96f, 12f, Pal.DIM)
                words("обновлю сам", PX, 111f, 12f, Pal.DIM)
            } else {
                words("3 дня не видно", PX, 36f, 13f, Pal.DIM)
                dotText("--:--", PX, 50f, 3f, Pal.FAINT)
                words("пролёты днём", PX, 96f, 12f, Pal.DIM)
                words("или слишком низко", PX, 111f, 12f, Pal.DIM)
            }
            return
        }
        val (days, day) = dayWord(pass.visFrom, plan.built)
        val mins = maxOf(1, Math.round((pass.visTo - pass.visFrom) / 60000.0).toInt())
        var y = 96f
        if (days <= 1) words("видно $day в", PX, 36f, 13f, Pal.DIM)
        else words("следующий видимый —", PX, 36f, 13f, Pal.DIM)
        dotText(hhmm(pass.visFrom), PX, 50f, 3f, Pal.FG)
        if (days > 1) { words(day, PX, y, 13f, Pal.FG); y += 15f }
        words("с " + DIRS[dirIdx(pass.azFrom)], PX, y, 13f, Pal.FG); y += 15f
        words("на " + DIRS2[dirIdx(pass.azTo)], PX, y, 13f, Pal.FG); y += 15f
        words("$mins " + plural(mins, "минута", "минуты", "минут") + " · выс. ${pass.maxEl}°", PX, y, 12f, Pal.DIM); y += 15f
        if (days <= 1) {
            val wait = (pass.visFrom - plan.built) / 1000
            val txt = if (wait > 5400) "через ${Math.round(wait / 3600.0)} ч" else "через ${maxOf(1, ((wait + 59) / 60).toInt())} мин"
            words(txt, PX, y, 12f, Pal.DIM)
        }
    }

    private fun Ink.panelVisible(pass: Pass, dur: Float, b: Float) {
        words("видно сейчас", PX, 36f, 13f, Pal.alpha(SUN, 0.95f))
        // time left, m:ss in dot digits, worked out by the document
        val left = clamp(floor(k(b) - pT + 0.999f), 0f, 599f)
        val mm = floor(left / 60f)
        val ss = left - mm * 60f
        val s10 = floor(ss / 10f)
        val s1 = ss - s10 * 10f
        dotDigit(mm, PX, 50f, 3f, SUN)
        dotText(":", PX + 18f, 50f, 3f, SUN)
        dotDigit(s10, PX + 36f, 50f, 3f, SUN)
        dotDigit(s1, PX + 54f, 50f, 3f, SUN)
        // where to look: the direction of the arc's piece the station is on
        val n = pass.t.size
        val u = clamp01(pT / dur) * (n - 1).toFloat()
        var i = 0
        while (i < n) {
            val d = dirIdx(pass.az[i])
            var j = i
            while (j + 1 < n && dirIdx(pass.az[j + 1]) == d) j++
            only(window(u, i - 0.5f, j + 0.5f)) { words("смотри на " + DIRS2[d], PX, 96f, 13f, Pal.FG) }
            i = j + 1
        }
        words("— сейчас", PX, 111f, 13f, Pal.FG)
        words("яркая ровная точка,", PX, 134f, 12f, Pal.DIM)
        words("не мигает", PX, 149f, 12f, Pal.DIM)
    }

    /** The egg: the ISS turns to the viewer from ([ox], [oy]), unfolds its panels over the widget, waves them, and flies back. */
    private fun Ink.egg(ox: X, oy: X) {
        val e = et
        val w1 = window(e, 0f, 1.1f)
        val w2 = window(e, 1.1f, 3.2f)
        val w3 = window(e, 3.2f, EGG_LEN)
        val a1 = clamp01(e / 1.1f)
        val eo1 = easeOut(a1)
        val cm = a1 - 1f
        val back1 = cm * cm * cm * 2.9f + cm * cm * 1.9f + 1f
        val b3 = smooth((e - 3.2f) / 1.3f)
        val arc3 = sin(b3 * PI.toFloat())
        val sc = w1 * (back1 * 0.98f + 0.02f) + w2 * (spring(e - 1.1f, 18f, 3f) * 0.05f + 1f) + w3 * (1f - b3 * 0.985f)
        val x = w1 * (ox + (270f - ox) * eo1) + w2 * 270f + w3 * (270f + (ox - 270f) * b3 + arc3 * 60f)
        val y = w1 * (oy + (130f - oy) * eo1) + w2 * (sin((e - 1.1f) * 3f) * 4f + 130f) + w3 * (130f + (oy - 130f) * b3 - arc3 * 40f)
        val roll = (w1 * (1f - eo1) * 1.6f + w2 * sin((e - 1.1f) * 2.4f) * 0.05f - w3 * b3 * 1.2f) * 57.3f
        val yaw = cos(w1 * (1f - eo1) * 1.35f + w3 * b3 * 1.2f)
        val wave = w2 * clamp01((e - 1.1f) / 0.4f) * 0.9f + w3 * (1f - b3) * 0.9f

        // the glowing trail it leaves on the way back
        for (j in 1..6) {
            val ej = e - j * 0.11f
            val bj = smooth((ej - 3.2f) / 1.3f)
            val aj = sin(bj * PI.toFloat())
            val tx = 270f + (ox - 270f) * bj + aj * 60f
            val ty = 130f + (oy - 130f) * bj - aj * 40f
            circle(tx, ty, window(ej, 3.25f, EGG_LEN) * (5.5f - j * 0.6f), Pal.alpha(SUN, 0.35f - j * 0.04f))
        }
        // the glow it comes out of, and the flash as the panels open
        circle(x, y, w1 * (1f - a1) * (sc * 30f + 8f), Pal.alpha(SUN, 0.25f))
        only(window(e, 1.1f, 1.24f)) { box(0f, 0f, w, h, 0f, Pal.alpha(0xFFFFFAF0.toInt(), 0.22f)) }
        only(window(e, 1.24f, 1.42f)) { box(0f, 0f, w, h, 0f, Pal.alpha(0xFFFFFAF0.toInt(), 0.1f)) }

        gate(window(e, 0f, EGG_LEN)) {
            at(x, y, roll, sc * yaw, sc) {
                station(wave, shadow = true)
                station(wave, shadow = false)
            }
        }
    }

    /** The station, 470 wide, at the origin: truss, eight golden wings that tilt with [wave], the modules in the middle. */
    private fun Ink.station(wave: X, shadow: Boolean) {
        val l = 470f; val ph = 150f; val pw = 34f
        val dx = if (shadow) 7f else 0f
        val dy = if (shadow) 9f else 0f
        val sh = Ink.SHADOW
        line(k(-l / 2 + dx), k(dy), k(l / 2 + dx), k(dy), 5f, if (shadow) sh else METAL)
        val cols = floatArrayOf(-0.46f, -0.33f, 0.33f, 0.46f)
        for (c in 0 until 4) for (s in listOf(-1, 1)) {
            val i = c * 2 + (s + 1) / 2
            val ph0 = t * 5.2f + i * 0.9f
            val sinT = sin(ph0)
            val fl = cos(wave * sinT)
            val hh = abs(fl) * (ph * 0.65f) + ph * 0.35f
            val px = cols[c] * l - pw / 2f + dx
            val top: X = if (s < 0) (hh * -1f) + (dy - 5f) else k(dy + 5f)
            if (shadow) { box(k(px), top, k(pw), hh, 0f, sh); continue }
            box(k(px), top, k(pw), hh, 1.5f, GOLD)
            for (r in listOf(2, 4)) line(k(px), top + hh * (r / 6f), k(px + pw), top + hh * (r / 6f), 1.1f, 0x8C281C08.toInt())
            line(k(px + pw / 2f), top, k(px + pw / 2f), top + hh, 1.1f, 0x8C281C08.toInt())
            val hy = top + hh * ((sinT * 0.5f + 0.5f) * 0.3f + 0.25f)
            box(k(px), hy, k(pw), hh * 0.18f, 0f, Pal.alpha(GOLD_L, 0.35f))
            circle(k(px + pw * 0.3f), hy + hh * 0.05f, k(2.2f), Ink.GLINT)
        }
        if (shadow) { box(-60f + dx, dy - 10f, 120f, 20f, 3f, sh); return }
        box(-60f, -9f, 120f, 18f, 4f, METAL)
        box(-10f, -34f, 20f, 68f, 4f, METAL)
        box(-60f, -8f, 120f, 4f, 2f, 0x59FFFFFF)
        circle(-38f, -6f, 2f, Ink.GLINT)
    }

    // ---- the document

    private fun secOfHour(ms: Long): Float {
        val local = ms + TimeZone.getDefault().getOffset(ms)
        return ((local / 1000L) % 3600L).toFloat() + (local % 1000L) / 1000f
    }

    /** Seconds since the pass rose, inside the document. */
    private fun RemoteComposeContextAndroid.passTime(plan: Plan, preview: Boolean, clock: RFloat, start: RFloat): RFloat {
        val pass = plan.pass
        if (!plan.animated || pass == null) return rf(-100000f)
        val dur = (pass.set - pass.rise) / 1000f
        if (preview) return (clock - start - 1f) * (dur / PREVIEW_LEN)
        val h = InkDoc.HOUR
        return modr(clock - secOfHour(pass.rise) + h / 2f, h) - h / 2f
    }

    @Volatile private var lastPlan: Plan? = null

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val pp = !homeScreen && previewPass.take()
        val pe = !homeScreen && previewEgg.take()
        val pg = !homeScreen && previewGlow.take()
        val plan = plan(context, pp, pg)
        if (homeScreen) lastPlan = plan
        val pass = plan.pass
        val peak = pass?.let { (it.t[it.peak] - it.rise) / 1000f } ?: 0f
        val peakOk = pass != null && pass.vis[pass.peak]
        val hour = InkDoc.HOUR
        return InkDoc.build(
            profile, w, h, "МКС над тобой", SLOTS, draw(context, plan), Pal.CARD, if (homeScreen) touchActionId() else null,
            update = {
                val mem = this
                set(START, c.run { v(START) + (mem.step(v(WARM) - 0.5f) * -1f + 1f) * (clock - v(START)) - v(BACK) })
                set(TAPAT, c.run { v(TAPAT) + v(T1) * (clock + SHIFT - v(TAPAT)) - v(BACK) })
                // the pass time in a slot of its own (a frame late): written twice into one formula it would be too long
                set(PT, c.passTime(plan, pp, clock, v(START)))
                val p = v(PT)
                val inPeak = if (peakOk && plan.animated) c.run { mem.step(p - (peak - 30f)) * mem.step((p - (peak + 30f)) * -1f) } else c.rf(0f)
                set(FREE, c.run { mem.step(clock - v(EGG) + (SHIFT - EGG_LEN - 3f)) })
                set(HIT, c.run { v(T1) * inPeak * v(FREE) })
                set(EGG, c.run { v(EGG) + v(HIT) * (clock + SHIFT - v(EGG)) - v(BACK) })
            },
            values = {
                with(c) {
                    val p = passTime(plan, pp, clock, v(START))
                    val g = if (pp) clock - v(START) else modr(clock - secOfHour(plan.built) + hour / 2f, hour) - hour / 2f
                    val egg = if (pe) clock - v(START) - 0.8f else clock - v(EGG) + SHIFT
                    arrayOf(clock, stored(p), stored(egg), stored(g), stored(clock - v(TAPAT) + SHIFT), stored(clock - v(START)))
                }
            },
        )
    }

    // ---- older phones and the app's side of a tap

    @Volatile private var eggAt = -100f
    @Volatile private var tapAt = -100f

    override fun ink(context: Context) = draw(context, plan(context, false).also { lastPlan = it })

    override fun env(context: Context, t: Float): FloatArray {
        val plan = lastPlan ?: plan(context, false).also { lastPlan = it }
        val now = System.currentTimeMillis()
        return FloatArray(E.SIZE).also {
            it[E.T] = t
            it[E.P] = plan.pass?.let { p -> (now - p.rise) / 1000f } ?: -100000f
            it[E.ET] = if (still) 100f else t - eggAt
            it[E.G] = (now - plan.built) / 1000f
            it[E.MT] = if (still) 100f else t - tapAt
            it[E.R] = 100f
        }
    }

    override fun minutely(context: Context): Boolean {
        val p = nextPass(context, System.currentTimeMillis()) ?: return false
        return p.rise - System.currentTimeMillis() < 40 * 60_000L
    }

    override fun moving(t: Float) = t - eggAt < EGG_LEN + 0.3f || t - tapAt < 2.3f

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        tapAt = t
        val pass = lastPlan?.pass
        val ms = System.currentTimeMillis()
        val atPeak = pass != null && pass.vis[pass.peak] && kotlin.math.abs(ms - pass.t[pass.peak]) <= 30_000L
        if (atPeak && t - eggAt > EGG_LEN + 3f) {
            eggAt = t
            InkWidgets.buzz(context, listOf(Triple(0f, 12L, 120), Triple(1.1f, 40L, 255), Triple(1.2f, 20L, 120)))
        } else InkWidgets.click(context)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        val plan = plan(context, false).also { lastPlan = it }
        val dur = plan.pass?.let { (it.set - it.rise) / 1000f } ?: 300f
        fun e(p: Float, et: Float = 100f, mt: Float = 100f) = FloatArray(E.SIZE).also { it[E.T] = 10f; it[E.P] = p; it[E.ET] = et; it[E.G] = 300f; it[E.MT] = mt; it[E.R] = 100f }
        val out = arrayListOf("до пролёта" to e(-600f), "касание" to e(-600f, mt = 1f), "начало" to e(dur * 0.1f), "середина" to e(dur * 0.5f), "конец" to e(dur * 0.9f))
        for (x in listOf(0.5f, 1.0f, 1.6f, 2.6f, 3.6f, 4.3f)) out += "яйцо $x" to e(dur * 0.5f, x)
        return out
    }
}
