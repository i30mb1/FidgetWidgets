package n7.fidgetwidgets.lab.d

import android.content.Context
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.times
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * The planetary Kp index (NOAA SWPC): the 3-day file holds the observed 3-hour values of the past
 * week and the forecast for the next three days. From it and the user's place: can an aurora be
 * seen tonight (Kp at least what the geomagnetic latitude needs, and a dark sky: Sun below −12°).
 */
object Kp {
    private const val FORECAST = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json"
    private const val INDEX = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index.json"

    /** Downloads at most once in 50 minutes; true if something new came. Background thread only. */
    fun fetch(context: Context): Boolean {
        val p = Store.prefs(context)
        if (System.currentTimeMillis() - p.getLong("kpAt", 0L) < 50 * 60_000L) return false
        val rows = (Net.get(FORECAST)?.let { parse(it) }).takeUnless { it.isNullOrEmpty() }
            ?: Net.get(INDEX)?.let { parse(it) } ?: return false
        if (rows.isEmpty()) return false
        p.edit().putString("kpRows", rows.joinToString(";") { "${it.first / 1000}:${it.second}" }).putLong("kpAt", System.currentTimeMillis()).apply()
        return true
    }

    private val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    /** (start of the 3-hour slot, ms) → Kp; objects {"time_tag","kp"|"Kp"} or the older arrays after a header row. */
    fun parse(text: String): List<Pair<Long, Float>>? = try {
        val a = JSONArray(text)
        val out = ArrayList<Pair<Long, Float>>()
        for (i in 0 until a.length()) {
            val row = a.get(i)
            val (tag, v) = when (row) {
                is JSONObject -> row.optString("time_tag") to (row.optString("kp").ifEmpty { row.optString("Kp") }).toFloatOrNull()
                is JSONArray -> row.optString(0) to row.optString(1).toFloatOrNull()
                else -> "" to null
            }
            val at = try { synchronized(utc) { utc.parse(tag.replace(' ', 'T').take(19))?.time } } catch (_: Throwable) { null }
            if (at != null && v != null && !v.isNaN()) out += at to v
        }
        out
    } catch (t: Throwable) { null }

    fun rows(context: Context): List<Pair<Long, Float>> =
        Store.prefs(context).getString("kpRows", null)?.split(';')?.mapNotNull { r ->
            val p = r.split(':'); if (p.size < 2) null else (p[0].toLongOrNull() ?: return@mapNotNull null) * 1000 to (p[1].toFloatOrNull() ?: return@mapNotNull null)
        } ?: emptyList()

    /** Kp of the 3-hour slot holding [ms], or null. */
    fun at(rows: List<Pair<Long, Float>>, ms: Long): Float? = rows.lastOrNull { it.first <= ms && ms < it.first + 3 * 3600_000L }?.second

    /** The latest observed (or estimated) value, for the page. */
    fun now(context: Context): Float? = rows(context).let { at(it, System.currentTimeMillis()) ?: it.lastOrNull { r -> r.first <= System.currentTimeMillis() }?.second }

    /** Geomagnetic latitude, simple dipole (pole 80.7°N 72.7°W), degrees. */
    fun geomag(lat: Double, lon: Double): Double {
        val d = Math.PI / 180
        val pl = 80.7 * d; val po = -72.7 * d
        return asin(sin(lat * d) * sin(pl) + cos(lat * d) * cos(pl) * cos(lon * d - po)) / d
    }

    /** The rule of thumb: Kp needed to see an aurora at the horizon from this geomagnetic latitude. */
    fun need(gm: Double): Float {
        val t = listOf(45.0 to 9f, 48.0 to 8f, 51.0 to 7f, 54.0 to 6f, 57.0 to 5f, 60.0 to 4f, 62.0 to 3f, 65.0 to 1.5f)
        val g = kotlin.math.abs(gm)
        if (g < 45.0) return 9.5f   // never, in practice
        if (g >= 65.0) return 1.5f
        for (i in 0 until t.size - 1) {
            val (a, ka) = t[i]; val (b, kb) = t[i + 1]
            if (g <= b) return ka + ((g - a) / (b - a)).toFloat() * (kb - ka)
        }
        return 1.5f
    }

    /** An aurora that can be seen: [now] = right now, else from [from] (wall ms); [kp] the value expected. */
    class Glow(val now: Boolean, val from: Long, val kp: Float, val need: Float)

    /** Over the next 18 hours: the first half hour with Kp enough and a dark sky (Sun below −12°). */
    fun glow(context: Context, lat: Double, lon: Double, nowMs: Long): Glow? {
        val rows = rows(context)
        if (rows.isEmpty()) return null
        val need = need(geomag(lat, lon))
        val obs = Observer(lat, lon)
        var t = nowMs
        while (t < nowMs + 18 * 3600_000L) {
            val kp = at(rows, t) ?: if (t - nowMs < 3 * 3600_000L) rows.last().second else null
            if (kp != null && kp >= need - 0.17f) {   // Kp is given in thirds: 6.67 counts as 7
                val sun = obs.elevationOf(Sgp4.toEcef(Sgp4.sun(t), t))
                if (sun < -12.0) return Glow(t - nowMs < 15 * 60_000L, t, kp, need)
            }
            t += 30 * 60_000L
        }
        return null
    }

    // ---- the curtain over the north of the ISS dome

    private val GREEN = floatArrayOf(127f, 224f, 168f)
    private val VIOLET = floatArrayOf(169f, 140f, 255f)
    private val CRIMSON = floatArrayOf(255f, 77f, 106f)
    private fun mix(a: FloatArray, b: FloatArray, k: Float) = FloatArray(3) { a[it] + (b[it] - a[it]) * k.coerceIn(0f, 1f) }

    /**
     * A small curtain of points standing on the north horizon of the dome ([base]: (alt, az) → screen point),
     * rising over [rise] (seconds since the document was shown). Cheap: 14 columns × 8 levels, about a dozen formulas a column.
     */
    fun Ink.curtain(kp: Float, need: Float, t: X, rise: X, base: (Double, Double) -> FloatArray) {
        val strong = ((kp - need) / 2f).coerceIn(0f, 1f)
        val q = (kp / 9f).coerceIn(0f, 1f)
        val fringe = mix(VIOLET, CRIMSON, (kp - 5f) / 3f)
        val ws = floatArrayOf(0.23f, -0.41f, 0.8f)
        val ct = Array(ws.size) { cos(t * ws[it]) }
        val st = Array(ws.size) { sin(t * ws[it]) }
        fun osc(phase: Float, i: Int, amp: Float): X = ct[i] * (amp * kotlin.math.sin(phase)) + st[i] * (amp * kotlin.math.cos(phase))
        val grow = smooth(rise / 3f)
        val nl = 8
        val rnd = kotlin.random.Random(11)
        for (c in 0 until 14) {
            val az = -60.0 + 120.0 * c / 13
            val p = base(1.5, az)
            val top = base(18.0 + 14.0 * strong, az)
            val full = (p[1] - top[1]).coerceAtLeast(10f)
            val sd = rnd.nextFloat() * 10f
            // the curtain is lower and thinner towards its ends, as seen low over the horizon
            val edge = (1.0 - kotlin.math.abs(az) / 75.0).toFloat().coerceIn(0.25f, 1f)
            val hh = (osc(c * 0.7f + sd, 0, 0.25f) + osc(c * 1.9f + sd * 2f, 1, 0.15f) + 0.75f) * (full * edge)
            val s = hh * grow * (1f / nl) + 0.05f
            val inv = pow(s, k(-1f))
            val deg = osc(c * 1.3f + sd, 2, 4f)
            at(k(p[0]), k(p[1]), deg, k(1f), s) {
                for (j in 0 until nl) at(k(0f), k(-j.toFloat()), null, k(1f), inv) {
                    val f = j / nl.toFloat()
                    val col = mix(GREEN, fringe, ((f - (0.7f - 0.4f * q)) * 2.5f) * (0.4f + 0.6f * strong))
                    val a = 0.85f * Math.pow((1f - f).toDouble(), 1.3).toFloat() * (if (j == 0) 0.7f else 1f)
                    val cc = Pal.rgb(col[0], col[1], col[2], a)
                    circle(-2.6f, 0f, if (j < 2) 1.5f else 1.25f, cc)
                    circle(2.6f, 0f, if (j < 2) 1.5f else 1.25f, cc)
                }
            }
        }
        // a faint glow low over the north horizon
        val n = base(4.0, 0.0)
        gate(clamp01(rise / 2f), n[0], n[1]) { at(n[0], n[1], null, k(1f), k(0.28f)) { circle(0f, 0f, 120f, Pal.rgb(127f, 224f, 168f, 0.05f)); circle(0f, 0f, 70f, Pal.rgb(127f, 224f, 168f, 0.06f)) } }
    }
}
