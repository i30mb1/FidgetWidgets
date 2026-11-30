package n7.fidgetwidgets.lab.c

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.DotFont
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 07 «Градусник телефона», 2×2. The battery's temperature as a column of dots and a dot figure, and
 * the phone's mood. Hot (above 40 °C) the dots sag, melt and drip; the drips pile at the foot and stay;
 * cool again, the pile freezes. A tap reads it at once and shows the day's highest. Egg: the phone
 * was hot (42° and up) and is now cool (34° or less): frost grows from the edges, cracks, and falls
 * off as glitter, the pile with it.
 *
 * Sent every minute (and on a tap) as a new document. A new document forgets what it drew, so the
 * app keeps the pile (each drop's place) and every document draws it again, plus the drops of the
 * coming minute, each landing on its own place in the pile.
 */
class ThermoWidget : InkProvider(ThermoDef) {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Thermo.update(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == InkWidgets.ACTION_MINUTE) {
            if (InkWidgets.placed(context, ThermoWidget::class.java)) Thermo.update(context) else ThermoDef.stopAlarms(context)
            return
        }
        super.onReceive(context, intent)
    }
}

object ThermoDef : InkDef("lab_thermo", 260f, 260f, ThermoWidget::class.java, 9330, 9398) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray =
        LabDoc.build(profile, w, h, "Thermo", ink(context), Dots.CARD, if (homeScreen) touchActionId() else null)

    override fun ink(context: Context): Ink = Thermo.ink(context)
    override fun env(context: Context, t: Float) = LabDoc.env(t, Thermo.shownAt)
    override fun minutely(context: Context) = true
    override fun moving(t: Float) = t - Thermo.shownAt < 5f
    override fun tap(context: Context, x: Float, y: Float) { Thermo.update(context, tapped = true); InkWidgets.click(context, 170) }

    override fun samples(context: Context): List<Pair<String, FloatArray>> =
        listOf(0f, 0.3f, 2f, 2.2f, 3f, 10f, 40f).map { "e=$it" to floatArrayOf(10f + it, it) }
}

object Thermo {
    private const val TAG = "LabThermo"
    private const val ROWS = 18
    private const val RP = 9f
    private val COLX = floatArrayOf(40f, 52f)
    private const val BOT = 188f
    private const val BULBX = 46f
    private const val BULBY = 213f
    private const val FLOOR = 250f
    private const val DX = 104f
    private const val DY = 58f
    private const val DP = 7f
    private const val MAX_BLOBS = 80
    const val EGG_LEN = 4.6f
    private const val EGG_CLIMAX = 2.0f
    private const val EGG_SHATTER = 2.35f

    @Volatile var shownAt = 0f
        private set
    private var cached: Ink? = null
    private var temp = 31f
    private var tapped = false
    private var eggNow = false

    /** A drop of the coming minute: from (x, y0), let go at [at] s, lands at [land] s on the pile at [yl]. */
    private class Drip(val x: Float, val y0: Float, val r: Float, val at: Float, val hang: Float, val land: Float, val yl: Float, val col: Int)
    private var drips: List<Drip> = emptyList()

    private fun prefs(context: Context) = context.getSharedPreferences("lab_thermo", Context.MODE_PRIVATE)

    /** The battery's temperature, °C, from the sticky battery broadcast (no receiver needed). */
    fun read(context: Context): Float? {
        val sticky = try { context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) } catch (t: Exception) { null }
        val tenths = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        return if (tenths == Int.MIN_VALUE) null else tenths / 10f
    }

    fun ink(context: Context): Ink = cached ?: synchronized(this) { cached ?: run { read(context)?.let { temp = it }; make(context.applicationContext) }.also { cached = it } }

    /** The pile: each drop that fell, (x, r, warm 0/1). */
    private fun blobs(context: Context): MutableList<Triple<Float, Float, Int>> =
        prefs(context).getString("blobs", "")!!.split(';').mapNotNull { s ->
            val p = s.split(','); if (p.size < 3) null else Triple(p[0].toFloatOrNull() ?: return@mapNotNull null, p[1].toFloatOrNull() ?: 2f, p[2].toIntOrNull() ?: 1)
        }.toMutableList()

    private fun saveBlobs(context: Context, list: List<Triple<Float, Float, Int>>) =
        prefs(context).edit().putString("blobs", list.takeLast(MAX_BLOBS).joinToString(";") { "${it.first},${it.second},${it.third}" }).apply()

    /** Where each drop of the pile lies: it settles on those before it (columns 5 units wide, as in the mock-up). */
    private fun pileY(list: List<Triple<Float, Float, Int>>, extra: List<Pair<Float, Float>> = emptyList()): FloatArray {
        val h = FloatArray(52)
        val all = list.map { it.first to it.second } + extra
        val out = FloatArray(all.size)
        all.forEachIndexed { i, (x, r) ->
            val b = (x / 5f).toInt().coerceIn(0, 51)
            out[i] = FLOOR - h[b]
            if (h[b] < 30f) {
                h[b] += r * 0.9f
                for (n in intArrayOf(b - 1, b + 1)) if (n in 0..51 && h[b] - h[n] > 5f) { h[n] += r * 0.4f; h[b] -= r * 0.3f }
            }
        }
        return out
    }

    /** Reads the temperature, counts the drops that have landed, decides on the egg, draws and sends; then the next minute. */
    fun update(context: Context, tapped: Boolean = false, forceEgg: Boolean = false) {
        val ctx = context.applicationContext
        val now = InkDef.now()
        val p = prefs(ctx)
        // the drops of the last document that have landed join the pile
        val pile = blobs(ctx)
        val since = now - shownAt
        for (d in drips) if (d.land <= since) pile += Triple(d.x, d.r, if (d.col == Dots.ICE) 0 else 1)
        drips = emptyList()
        temp = read(ctx) ?: p.getFloat("t", 31f)
        val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
        var max = if (p.getInt("day", -1) == day) p.getFloat("max", temp) else temp
        if (temp > max) max = temp
        var wasHot = p.getBoolean("hot", false)
        if (temp >= 42f) wasHot = true
        var egg = forceEgg
        if (wasHot && temp <= 34f) { egg = true; wasHot = false }
        eggNow = egg
        this.tapped = tapped
        p.edit().putFloat("t", temp).putFloat("max", max).putInt("day", day).putBoolean("hot", wasHot).apply()
        // the drops of the coming minute
        val hot = ((temp - 40f) / 8f).coerceIn(0f, 1f)
        if (hot > 0f && !egg) {
            val rnd = Random(System.currentTimeMillis())
            val n = (hot * 20f).toInt().coerceIn(1, 20)
            val col = heat(temp)
            val digits = digitDots(Math.round(temp).toString())
            val planned = ArrayList<Pair<Float, Float>>()
            val src = ArrayList<Triple<Float, Float, Float>>()
            repeat(n) {
                val r = 1.8f + rnd.nextFloat()
                if (rnd.nextFloat() < 0.6f && digits.isNotEmpty()) { val d = digits[rnd.nextInt(digits.size)]; src += Triple(d.x, d.y + 3f, r) }
                else src += Triple((if (rnd.nextBoolean()) 30f else 62f) + rnd.nextFloat() * 4f - 2f, BOT - topRow(temp) * RP, r)
                planned += src.last().first to r
            }
            val ys = pileY(pile, planned)
            drips = src.mapIndexed { j, (x, y0, r) ->
                val at = (j + 0.5f) * 55f / n + rnd.nextFloat() * 2f
                val hang = 0.25f + rnd.nextFloat() * 0.25f
                val yl = ys[pile.size + j]
                val fall = kotlin.math.sqrt(((yl - y0 - 6f * hang) / 210f).coerceAtLeast(0f))
                Drip(x, y0, r, at, hang, at + hang + fall, yl, col)
            }
        }
        synchronized(this) {
            shownAt = now
            cached = make(ctx, pile)
        }
        // the egg takes the pile with it
        saveBlobs(ctx, if (egg) emptyList() else pile)
        ThermoDef.refresh(ctx)
        if (LabPush.remote(ctx) && InkWidgets.placed(ctx, ThermoWidget::class.java)) InkWidgets.atNextMinute(ctx, ThermoWidget::class.java, 9330 + 61)
        // the egg's one click: may come from the background (a minute alarm), so as an alarm-class buzz
        if (egg) InkWidgets.buzz(ctx, listOf(Triple(EGG_CLIMAX, 40L, 220)), alarm = true)
        Log.i(TAG, "battery $temp °C, max $max, pile ${pile.size}, drops ${drips.size}, egg $egg")
    }

    private fun topRow(t: Float) = maxOf(0, kotlin.math.ceil(((t - 20f) / 30f).coerceIn(0f, 1f) * ROWS).toInt() - 1)

    /** The heat's colour: white at 30°, red at 42°; below 30° it goes icy. */
    fun heat(t: Float): Int = if (t >= 30f) Dots.mix(Dots.FG, Dots.RED, (t - 30f) / 12f) else Dots.mix(Dots.FG, Dots.ICE, (30f - t) / 10f)

    private fun mood(t: Float) = when { t < 20f -> "холодно"; t < 32f -> "спокоен"; t < 38f -> "тёплый"; t < 45f -> "горячо"; else -> "перегрев" }

    private class DigitDot(val x: Float, val y: Float, val row: Int, val h: Float)

    private fun digitDots(txt: String): List<DigitDot> {
        val out = ArrayList<DigitDot>()
        var i = 0
        DotFont.forEachDot(txt) { col, row ->
            out += DigitDot(DX + col * DP + DP / 2f, DY + row * DP + DP / 2f, row, ((row * 7 + col * 13 + 31 * (col / 6)) % 17) / 17f)
            i++
        }
        return out
    }

    private fun make(context: Context, pile0: List<Triple<Float, Float, Int>>? = null): Ink = Ink().apply {
        val t = LabDoc.t
        val e = LabDoc.e
        val temp = temp
        val pile = pile0 ?: blobs(context)
        box(0f, 0f, 260f, 260f, 26f, Dots.CARD)
        val hot = ((temp - 40f) / 8f).coerceIn(0f, 1f)
        val col = heat(temp)
        val ice = temp < 40f
        val egg = eggNow
        // ---- the pile (in the egg it shatters with the frost)
        val ys = pileY(pile)
        val pileOn: X = if (egg) 1f - step(e - EGG_SHATTER) else k(1f)
        only(pileOn) {
            pile.forEachIndexed { i, (x, r, warm) -> blob(x, ys[i], r, if (ice || warm == 0) Dots.mix(Dots.mix(Dots.FG, Dots.RED, 0.6f), Dots.ICE, 0.85f) else Dots.mix(Dots.FG, Dots.RED, 0.6f), ice) }
            // this minute's drops, each joining the pile where it lands
            for (d in drips) gate(step(e - d.land), d.x, d.yl) { blob(d.x, d.yl, d.r, d.col, false) }
        }
        // ---- the column
        val fill = ((temp - 20f) / 30f).coerceIn(0f, 1f) * ROWS
        val top = topRow(temp)
        for (r in 0 until ROWS) for (c in 0..1) {
            val x = COLX[c]
            val y = BOT - r * RP
            val on = r < fill
            val part = (fill - r).coerceIn(0f, 1f)
            val cc = if (on) Dots.mix(Dots.FAINT, col, 0.25f + 0.75f * part) else Dots.FAINT
            if (on && r >= top - 1 && hot > 0f) {
                val k0 = if (r == top) 1f else 0.5f
                val sag = (sin(t * 1.4f + (c * 2 + r).toFloat()) * 1.5f + 1.5f) * (hot * k0)
                at(k(x), sag + y, null, k(1f), k(1f + hot * 0.5f)) { circle(0f, 0f, 3.1f, cc) }
            } else circle(x, y, 3.1f, cc)
        }
        // the bulb
        var by = -14f
        while (by <= 14f) {
            var bx = -14f
            while (bx <= 14f) { if (bx * bx + by * by <= 256f) circle(BULBX + bx, BULBY + by, 2.6f, col); bx += 7f }
            by += 7f
        }
        // a tap: a light runs up the column
        if (tapped) gate(window(e, 0f, 0.6f), BULBX, BULBY) {
            val u = smooth(e / 0.6f)
            circle(k(BULBX), u * (BOT - top * RP - BULBY) + BULBY, k(3.6f), Dots.fg(0.85f))
        }
        // ---- the figure, in dots that sag and stretch in the heat
        val txt = Math.round(temp).toString()
        val dots = digitDots(txt)
        val dc = if (temp < 25f) Dots.mix(col, Dots.ICE, 0.5f) else col
        for (d in dots) {
            if (hot > 0f) {
                val sg = (sin(t * 1.1f + d.h * 9f) * 0.4f + 0.6f) * (hot * (1f + 2.2f * d.h) * (if (d.row >= 5) 1.4f else 0.6f))
                at(k(d.x), sg + d.y, null, k(1f), k(1f + hot * 0.45f * d.h)) { circle(0f, 0f, DP * 0.36f, dc) }
            } else circle(d.x, d.y, DP * 0.36f, dc)
        }
        val wdt = DotFont.columns(txt) * DP
        // «°C»: a dot ring for the degree, then the letter
        ring(k(DX + wdt + 10f), k(DY + 5f), k(3.2f), 1.6f, dc)
        words("C", DX + wdt + 16f, DY + 22f, 22f, dc)
        words(mood(temp), DX, 140f, 15f, if (temp >= 42f) Dots.RED else Dots.FG)
        words("батарея", DX, 158f, 11f, Dots.FAINT)
        if (tapped) gate(window(e, 0f, 2.5f), DX, 176f) {
            words("макс ${Math.round(prefs(context).getFloat("max", temp))}°", DX, 176f, 12f, Dots.DIM)
        }
        // cold: a few frost glints that twinkle at the corners
        if (temp < 25f) for (i in 0 until 10) {
            val x = if (i % 2 == 0) 10f + Dots.hash(i) * 50f else 250f - Dots.hash(i) * 50f
            val y = if (i < 5) 10f + Dots.hash(i, 3) * 20f else 250f - Dots.hash(i, 3) * 20f
            gate(max(sin(t * 2.3f + i * 1.7f), 0f), x, y) { circle(x, y, 1.2f, Dots.alpha(0xEBF5FC, 0.9f)) }
        }
        // ---- the drops of the coming minute: they hang, stretch, fall
        for (d in drips) {
            gate(window(e, d.at, d.land), d.x, d.y0) {
                val u = max(e - d.at, 0f)
                val y = min(u, d.hang) * 6f + max(u - d.hang, 0f).let { it * it } * 210f + d.y0
                at(k(d.x), min(y, d.yl), null, k(0.8f), k(1.45f)) {
                    circle(0f, 0f, d.r, d.col)
                    circle(-d.r * 0.3f, -d.r * 0.4f, 0.7f, Dots.alpha(0xFFFFFF, 0.45f))
                }
            }
        }
        if (egg) frost(pile, ys)
    }

    /** A drop in the pile: a flattened bead with an offset shadow, a soft highlight, and when frozen a glint. */
    private fun Ink.blob(x: Float, y: Float, r: Float, color: Int, frozen: Boolean) {
        at(x, y, null, k(1.35f), k(0.8f)) {
            circle(1f / 1.35f, 1.5f, r, Dots.alpha(0, 0.5f))
            circle(0f, 0f, r, color)
            circle(-r * 0.3f, -r * 0.3f, r * 0.5f, Dots.alpha(0xFFFFFF, if (frozen) 0.38f else 0.18f))
            if (frozen) circle(-r * 0.5f, -r * 0.45f, 0.6f, Dots.alpha(0xFFFFFF, 0.9f))
        }
    }

    /** The egg: frost grows in from the edges, cracks from the middle with a flash, and falls off toward the viewer as glitter. */
    private fun Ink.frost(pile: List<Triple<Float, Float, Int>>, ys: FloatArray) {
        val e = LabDoc.e
        val rnd = Random(7)
        class Seg(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val b: Float, val w: Float)
        val segs = ArrayList<Seg>()
        fun grow(x0: Float, y0: Float, a0: Float, len: Float, depth: Int, t0: Float) {
            var x = x0; var y = y0; var a = a0
            val steps = Math.round(len / 6f)
            for (i in 0 until steps) {
                if (segs.size >= 420) return
                a += rnd.nextFloat() * 0.64f - 0.32f
                val nx = x + cos(a) * 6f
                val ny = y + sin(a) * 6f
                segs += Seg(x, y, nx, ny, t0 + i * 0.042f, 1.8f / (depth + 1) + 0.35f)
                if (depth < 3 && rnd.nextFloat() < 0.2f) grow(nx, ny, a + (if (rnd.nextBoolean()) -1 else 1) * (0.7f + rnd.nextFloat() * 0.4f), (steps - i) * 6f * 0.55f, depth + 1, t0 + i * 0.042f)
                x = nx; y = ny
                if (x < -4 || x > 264 || y < -4 || y > 264) return
            }
        }
        for (kk in 0 until 20) {
            val u = 0.05f + rnd.nextFloat() * 0.9f
            val (x, y, a) = when (kk % 4) {
                0 -> Triple(u * 260f, 0f, PI.toFloat() / 2f)
                1 -> Triple(260f, u * 260f, PI.toFloat())
                2 -> Triple(u * 260f, 260f, -PI.toFloat() / 2f)
                else -> Triple(0f, u * 260f, 0f)
            }
            grow(x, y, a + rnd.nextFloat() * 0.8f - 0.4f, 70f + rnd.nextFloat() * 55f, 0, rnd.nextFloat() * 0.25f)
        }
        // the frost, a tenth of a second at a time (one condition per tenth, not one per line)
        only(window(e, 0f, EGG_SHATTER)) {
            box(0f, 0f, 260f, 260f, 26f, 0x1A96B4CD)
            for (bucket in 0 until 22) {
                val from = bucket * 0.1f
                val inIt = segs.filter { it.b >= from && it.b < from + 0.1f }
                if (inIt.isEmpty()) continue
                only(step(e - from)) {
                    for (s in inIt) line(k(s.x1), k(s.y1), k(s.x2), k(s.y2), s.w, 0xCCC4DCEE.toInt())
                    for ((n, s) in inIt.withIndex()) if (n % 8 == 0) circle(s.x2, s.y2, 0.9f, 0xE6EBF5FC.toInt())
                }
            }
        }
        // the cracks and the flash
        only(window(e, EGG_CLIMAX, EGG_SHATTER)) {
            val r2 = Random(11)
            for (kk in 0 until 7) {
                var a = kk / 7f * 6.283f + r2.nextFloat() * 0.6f - 0.3f
                var cx = 130f; var cy = 130f
                repeat(9) {
                    a += r2.nextFloat() - 0.5f
                    val nx = cx + cos(a) * 18f; val ny = cy + sin(a) * 18f
                    line(k(cx), k(cy), k(nx), k(ny), 1.4f, 0xF2FFFFFF.toInt())
                    cx = nx; cy = ny
                }
            }
        }
        only(window(e, EGG_CLIMAX, 2.12f)) { box(0f, 0f, 260f, 260f, 26f, 0x59FFFFFF) }
        only(window(e, 2.12f, 2.24f)) { box(0f, 0f, 260f, 260f, 26f, 0x33FFFFFF) }
        only(window(e, 2.24f, EGG_SHATTER)) { box(0f, 0f, 260f, 260f, 26f, 0x14FFFFFF) }
        // glitter: frost bits and the frozen pile fly off, falling and coming toward the viewer
        val bits = ArrayList<FloatArray>()
        val stepN = maxOf(1, segs.size / 70)
        for (i in segs.indices step stepN) bits += floatArrayOf(segs[i].x2, segs[i].y2, rnd.nextFloat() * 70f - 35f + (segs[i].x2 - 130f) * 0.3f, -rnd.nextFloat() * 70f,
            if (rnd.nextFloat() < 0.25f) 0.8f + rnd.nextFloat() * 0.8f else rnd.nextFloat() * 0.3f, 1.6f + rnd.nextFloat() * 1.8f)
        for (i in pile.indices step maxOf(2, pile.size / 20)) bits += floatArrayOf(pile[i].first, ys[i], rnd.nextFloat() * 100f - 50f, -60f - rnd.nextFloat() * 80f, 0.2f + rnd.nextFloat() * 0.8f, 1.6f + rnd.nextFloat() * 1.4f)
        only(window(e, EGG_SHATTER, EGG_LEN)) {
            val u = max(e - EGG_SHATTER, 0f)
            val drag = (1f - n7.fidgetwidgets.ink.pow(2.7182817f, u * -0.8f)) / 0.8f
            val g = u * u * 115f
            for ((n, b) in bits.withIndex()) {
                val (x0, y0, vx, vy, vz, sz) = b.let { listOf(it[0], it[1], it[2], it[3], it[4], it[5]) }
                val x = drag * vx + x0 + u * ((x0 - 130f) * 0.5f * vz)
                val y = u * (vy + (y0 - 130f) * 0.5f * vz) + g + y0
                val sc = u * (1.8f * vz) + 1f
                at(x, y, u * (rnd.nextFloat() * 900f - 450f) + n * 37f, sc) {
                    box(-sz / 2f + 1f, -sz / 2f + 1.5f, sz, sz, 0f, Dots.alpha(0, 0.45f))
                    box(-sz / 2f, -sz / 2f, sz, sz, 0f, Dots.alpha(Dots.ICE, 0.95f))
                    box(-sz / 2f, -sz / 2f, sz * 0.5f, sz * 0.5f, 0f, Dots.alpha(0xFFFFFF, 0.4f))
                    if (n % 3 == 0) gate(max(sin(e * 18f + n.toFloat()) - 0.6f, 0f) * 2.5f, 0f, 0f) { circle(-sz * 0.2f, -sz * 0.2f, 1.1f, 0xFFFFFFFF.toInt()) }
                }
            }
        }
    }

    /** The page's «показать пасхалку». */
    fun showEgg(context: Context) = update(context, forceEgg = true)
}

private operator fun <T> List<T>.component6(): T = this[5]
