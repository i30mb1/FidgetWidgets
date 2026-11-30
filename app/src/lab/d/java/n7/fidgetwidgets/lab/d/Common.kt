package n7.fidgetwidgets.lab.d

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.floor
import n7.fidgetwidgets.engine.DotFont
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.X
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** The palette «Точки» of the live mock-ups (docs/mockups/live/harness.js). */
object Pal {
    const val CARD = 0xFF0B0B0C.toInt()
    const val SEAT = 0xFF17191C.toInt()
    const val OPEN = 0xFF101113.toInt()
    const val LINE = 0xFF222428.toInt()
    const val FG = 0xFFF1EFE9.toInt()
    const val DIM = 0xFF8E8C86.toInt()
    const val FAINT = 0xFF3A3D43.toInt()
    const val RED = 0xFFFF3B41.toInt()

    fun alpha(color: Int, a: Float): Int = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (color and 0xFFFFFF)
    fun rgb(r: Float, g: Float, b: Float, a: Float = 1f): Int =
        ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
}

/** Dot-matrix text from the project's 5×7 font, drawn as round dots (constant: no formulas). Returns the width. */
fun Ink.dotText(text: String, x: Float, y: Float, pitch: Float, color: Int): Float {
    var cx = x
    for (ch in text) {
        val rows = DotFont.rowsOf(ch)
        rows.forEachIndexed { r, row -> row.forEachIndexed { c, bit -> if (bit == '1') circle(cx + c * pitch + pitch / 2f, y + r * pitch + pitch / 2f, pitch * 0.36f, color) } }
        cx += (rows[0].length + 1) * pitch
    }
    return cx - x - pitch
}

/** One dot digit whose value is a number that moves: one glyph of ten is drawn (the player compares, no formulas). */
fun Ink.dotDigit(value: X, x: Float, y: Float, pitch: Float, color: Int) {
    for (d in 0..9) pick(value, d) { dotText(d.toString(), x, y, pitch, color) }
}

/** Russian plurals: 1 минута, 2 минуты, 5 минут. */
fun plural(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10
    val m100 = n % 100
    return if (m10 == 1 && m100 != 11) one else if (m10 in 2..4 && m100 !in 12..14) few else many
}

/** `a mod h`, never below 0, inside the document. */
fun RemoteComposeContextAndroid.modr(a: RFloat, h: Float): RFloat = a - floor(a / h) * h

/** Small shared storage of part d (cached feeds, the place, settings). */
object Store {
    fun prefs(context: Context) = context.getSharedPreferences("lab_d", Context.MODE_PRIVATE)
}

/** Public feeds only: a plain GET, nothing about the user goes out (no place, no ids). Never on the main thread. */
object Net {
    fun get(url: String): String? {
        check(Looper.myLooper() != Looper.getMainLooper()) { "network on the main thread" }
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 10000
            c.setRequestProperty("User-Agent", "FidgetWidgets/1.0")
            c.instanceFollowRedirects = true
            try {
                if (c.responseCode != 200) { Log.w("LabD", "$url: HTTP ${c.responseCode}"); null }
                else c.inputStream.bufferedReader().use { it.readText() }
            } finally { c.disconnect() }
        } catch (t: Throwable) { Log.w("LabD", "$url: ${t.javaClass.simpleName} ${t.message}"); null }
    }
}

/**
 * Where the user is, roughly: asked once from the widget's page (coarse location), read once from
 * the phone, rounded to 0.01° and kept only on the phone. Moscow until then.
 */
object Place {
    const val DEF_LAT = 55.75
    const val DEF_LON = 37.62

    fun lat(context: Context): Double = Store.prefs(context).getFloat("lat", DEF_LAT.toFloat()).toDouble()
    fun lon(context: Context): Double = Store.prefs(context).getFloat("lon", DEF_LON.toFloat()).toDouble()
    fun own(context: Context): Boolean = Store.prefs(context).getBoolean("own", false)

    fun label(context: Context): String =
        if (own(context)) "Твоё место (примерно): %.2f°, %.2f°. Хранится только на телефоне, никуда не отправляется".format(lat(context), lon(context)).replace('.', ',')
        else "Пока считаю для Москвы (55,75°, 37,62°) — это место по умолчанию. Нажми «Определить место», чтобы считать для тебя. Место никуда не отправляется"

    fun granted(context: Context) = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** From the page: asks for coarse location if needed, then reads it once; [done] runs on the main thread. */
    fun ask(activity: Activity, done: () -> Unit) {
        if (granted(activity)) { locate(activity, done); return }
        activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 9441)
        // the answer goes to the page's activity (not ours to change): wait for it here instead
        val h = Handler(Looper.getMainLooper())
        var tries = 0
        val poll = object : Runnable {
            override fun run() {
                if (granted(activity)) locate(activity, done)
                else if (tries++ < 120) h.postDelayed(this, 500)
            }
        }
        h.postDelayed(poll, 500)
    }

    @SuppressLint("MissingPermission")
    private fun locate(context: Context, done: () -> Unit) {
        val app = context.applicationContext
        val lm = app.getSystemService(LocationManager::class.java) ?: return done()
        val last = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.FUSED_PROVIDER)
            .mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Throwable) { null } }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 6 * 3600_000L) { save(app, last); return done() }
        try {
            lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, app.mainExecutor) { loc ->
                (loc ?: last)?.let { save(app, it) }
                done()
            }
        } catch (t: Throwable) {
            Log.w("LabD", "no location: ${t.message}")
            last?.let { save(app, it) }
            done()
        }
    }

    private fun save(context: Context, loc: Location) {
        val lat = Math.round(loc.latitude * 100) / 100.0
        val lon = Math.round(loc.longitude * 100) / 100.0
        Store.prefs(context).edit().putFloat("lat", lat.toFloat()).putFloat("lon", lon.toFloat()).putBoolean("own", true).apply()
        thread(name = "labd-place") { IssDef.placeChanged(context); QuakeDef.refresh(context) }
    }
}

/**
 * A widget fed from the internet: [kick] downloads what is stale (on its own thread) and sends the
 * widget again; an alarm ([ACTION_FEED]) wakes it to do so.
 */
open class FeedProvider(private val def: InkDef, private val feed: Feed) : InkProvider(def) {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        feed.kick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Feed.cancel(context, def.provider, feed.code)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Feed.ACTION_FEED) {
            if (!InkWidgets.placed(context, def.provider)) { Feed.cancel(context, def.provider, feed.code); return }
            val pending = goAsync()
            thread(name = "labd-feed") { try { feed.run(context, force = false) } finally { pending.finish() } }
            return
        }
        super.onReceive(context, intent)
    }
}

/** What one widget downloads and when it wakes up next. */
abstract class Feed(val def: InkDef, val code: Int) {
    /** Downloads what is stale; true if something new came. Runs on a background thread. */
    abstract fun fetch(context: Context): Boolean
    /** When to wake up next (ms, wall clock). */
    abstract fun next(context: Context): Long

    /** [then]: on the main thread once done (the widget's page lays itself out again). */
    fun kick(context: Context, then: (() -> Unit)? = null) {
        if (running.putIfAbsent(def.key, true) != null) return
        val app = context.applicationContext
        thread(name = "labd-" + def.key) {
            try { run(app, force = false) } finally { running.remove(def.key) }
            then?.let { Handler(Looper.getMainLooper()).post(it) }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun run(context: Context, force: Boolean) {
        // sent again even when nothing new came: times written in the widget ("через 3 ч", "5 ч назад") move on
        try { fetch(context); def.refresh(context) } catch (t: Throwable) { Log.w("LabD", "${def.key}: ${t.message}") }
        if (InkWidgets.placed(context, def.provider)) at(context, def.provider, code, next(context))
    }

    companion object {
        const val ACTION_FEED = "n7.fidgetwidgets.lab.d.FEED"
        private val running = ConcurrentHashMap<String, Boolean>()

        fun at(context: Context, provider: Class<*>, code: Int, whenMs: Long) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(context, code, Intent(context, provider).setAction(ACTION_FEED),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val at = maxOf(whenMs, System.currentTimeMillis() + 15_000L)
            try { alarms.setWindow(AlarmManager.RTC, at, 60_000L, pi) } catch (t: Throwable) { Log.w("LabD", "no alarm", t) }
        }

        fun cancel(context: Context, provider: Class<*>, code: Int) {
            val pi = PendingIntent.getBroadcast(context, code, Intent(context, provider).setAction(ACTION_FEED),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
            context.getSystemService(AlarmManager::class.java)?.cancel(pi)
            pi.cancel()
        }
    }
}

/** A preview asked for from the widget's page: good for one document built within a few seconds. */
class Preview {
    @Volatile private var at = 0L
    fun ask() { at = android.os.SystemClock.elapsedRealtime() }
    fun take(): Boolean { val on = android.os.SystemClock.elapsedRealtime() - at < 4000L; if (on) at = 0L; return on }
}
