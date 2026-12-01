package n7.fidgetwidgets.water

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.TapZone
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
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
import java.io.ByteArrayOutputStream

/**
 * Water, the new tracker that takes the old aquarium's place (the owner, 30.11.2026: the aquarium was scary and unclear;
 * very simple, useful, varied, interactive). One meaning: a glass drunk, a tap. A big number, a row of dots that fill
 * with water. A tap on the last full dot takes the glass back (a mistake). Glitch looks in for a moment on every glass
 * (a short line, then off), and visits on a condition (ghost/Visits.kt): three hours without water in the daytime he sits
 * on the card, sad, until a glass. The count starts again at midnight; days in a row with the goal are kept.
 * Easter egg: the goal's glass: the dots roll together into one big drop, it bounces and bursts into rings on the water.
 */
class WaterWidget : InkProvider(WaterDef)
class WaterSqWidget : InkProvider(WaterSqDef)

object WaterDef : WaterKind("water", 520f, WaterWidget::class.java, 1560, 4630)
object WaterSqDef : WaterKind("watersq", 260f, WaterSqWidget::class.java, 1580, 4640)

private const val BG = 0xFF0B0B0C.toInt()
private const val FG = 0xFFF1EFE9.toInt()
private const val DIM = 0xFF8E8C86.toInt()
private const val AQUA = 0xFF57C7FF.toInt()
private const val UV = n7.fidgetwidgets.ui.Ds.ACCENT
const val EGG_LEN = 3.6f
private const val LOOK = 2.6f      // how long Glitch looks in on a glass

// ---- the drawing's numbers
private object E { const val T = 0; const val N = 1; const val SA = 2; const val DIR = 3; const val ET = 4; const val ADDED = 5; const val FT = 6; const val BS = 7; const val SIZE = 8 }

// ---- the document's memory (a handful: CLAUDE.md, "ячеек памяти — как можно меньше")
private const val INIT = FIRST
internal const val N = FIRST + 1          // glasses today
private const val AT = FIRST + 2          // when the count last changed
private const val DIR = FIRST + 3         // +1 a glass added, -1 taken back
private const val EGG = FIRST + 4
private const val ADDED = FIRST + 5       // a glass was added since this document began (for the thirsty visit)
private const val FULL_AT = FIRST + 6     // a tap after the goal (the dots shake)
private const val BORN = FIRST + 7        // when this document began (he flies in at once when called from the game)
private const val SLOTS = 8

open class WaterKind(key: String, wd: Float, provider: Class<*>, requestBase: Int, touchAction: Int) : InkDef(key, wd, 260f, provider, requestBase, touchAction) {
    private val wide = wd > 300f
    private val t = V(E.T); private val n = V(E.N); private val sa = V(E.SA); private val dir = V(E.DIR); private val et = V(E.ET); private val added = V(E.ADDED)

    override val daily = true

    /** Where dot [i] sits, and its radius. */
    private fun dotX(i: Int) = if (wide) 56f + i * 58.3f else 44f + (i % 4) * 57f
    private fun dotY(i: Int) = if (wide) 206f else if (i < 4) 168f else 222f
    private val dotR = if (wide) 21f else 19f

    // ---------------------------------------------------------------- the pictures: a dot at seven levels of water, digits
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float)
    private val pics = HashMap<String, Pic>()
    private fun encode(b: Bitmap, sc: Float): Pic {
        val out = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
        return Pic(b, EncodedImage(out.toByteArray(), b.width, b.height), b.width / sc, b.height / sc)
    }

    /** A dot filled to [level] of 6, with a little wave on its water and a glint. */
    private fun dot(level: Int): Pic = synchronized(pics) { pics.getOrPut("dot$level$dotR") {
        val sc = 3f; val r = dotR; val pad = 4f; val s = (2 * (r + pad) * sc).toInt()
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val cv = Canvas(b); cv.scale(sc, sc); cv.translate(r + pad, r + pad)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF17181B.toInt(); cv.drawCircle(0f, 0f, r, p)
        if (level > 0) {
            cv.save(); val clip = Path().apply { addCircle(0f, 0f, r - 2f, Path.Direction.CW) }; cv.clipPath(clip)
            val top = r - 2 * r * level / 6f
            p.shader = LinearGradient(0f, r, 0f, -r, UV, AQUA, Shader.TileMode.CLAMP)
            val water = Path().apply { moveTo(-r, r); var x = -r; while (x <= r) { lineTo(x, top + if (level < 6) kotlin.math.sin(x * 0.35f) * 1.6f else 0f); x += 1f }; lineTo(r, r); close() }
            cv.drawPath(water, p); p.shader = null
            p.color = 0x55FFFFFF; cv.drawCircle(-r * 0.35f, -r * 0.38f, r * 0.2f, p)
            cv.restore()
        }
        if (level == 6) { p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x80C98BFF.toInt(); cv.drawCircle(0f, 0f, r, p) }
        encode(b, sc)
    } }

    /** A digit in the app's monospace, [size] tall. */
    private fun digit(d: Int, size: Float): Pic = synchronized(pics) { pics.getOrPut("d$d$size") {
        val sc = 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textSize = size * sc; color = FG; textAlign = Paint.Align.CENTER }
        val w = paint.measureText("0"); val fm = paint.fontMetrics
        val b = Bitmap.createBitmap(w.toInt() + 4, (fm.descent - fm.ascent).toInt() + 4, Bitmap.Config.ARGB_8888)
        Canvas(b).drawText(d.toString(), b.width / 2f, -fm.ascent + 2f, paint)
        encode(b, sc)
    } }

    /** A short text in the app's monospace as a picture (it can then move with a formula). */
    private fun label(text: String, size: Float, color: Int = DIM): Pic = synchronized(pics) { pics.getOrPut("l$text$size$color") {
        val sc = 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textSize = size * sc; this.color = color }
        val fm = paint.fontMetrics
        val b = Bitmap.createBitmap(paint.measureText(text).toInt() + 4, (fm.descent - fm.ascent).toInt() + 4, Bitmap.Config.ARGB_8888)
        Canvas(b).drawText(text, 2f, -fm.ascent + 2f, paint)
        encode(b, sc)
    } }

    private fun Ink.pic(p: Pic, x: X, y: X, alpha: X? = null) = at(x, y) { image(p.bmp, p.enc, 0f, 0f, p.w, p.h, alpha) }

    // ---------------------------------------------------------------- the drawing
    private fun draw(context: Context): Ink = Ink().apply {
        val goal = Water.goal(context)
        val streak = Water.streak(context)
        val thirsty = Visits.at(context, Visits.WATER, provider)
        val w = this@WaterKind.w
        box(0f, 0f, w, 260f, 0f, BG)
        val egg = window(et, 0f, EGG_LEN)

        // ---- the number: glasses today, "/ goal" beside it
        val size = if (wide) 92f else 70f
        val nx = if (wide) 36f else 24f
        val ny = if (wide) 30f else 20f
        val tens = floor(n / 10f); val ones = n % 10f
        val pop = k(1f) + spring(sa, 18f, 6f) * 0.12f
        val d0 = digit(0, size)
        // one digit, or two; "/ goal" follows the last digit
        val two = step(tens - 0.5f)
        at(k(nx), k(ny + d0.h * 0.7f), null, pop) {
            for (dd in 1..2) pick(tens, dd) { pic(digit(dd, size), k(0f), k(-d0.h * 0.7f)) }
            for (dd in 0..9) pick(ones, dd) { pic(digit(dd, size), two * (d0.w * 0.92f), k(-d0.h * 0.7f)) }
        }
        val of = label("/ $goal", size * 0.34f)
        pic(of, k(nx + d0.w * 1.02f) + two * (d0.w * 0.92f), k(ny + d0.h * 0.72f - of.h * 0.78f))
        val sub = if (wide) "стаканов воды за день" else "стаканов"
        only(1f - step(n - (goal - 0.5f))) { words(sub, nx + 2f, ny + d0.h + 16f, if (wide) 14f else 12f, DIM) }
        only(step(n - (goal - 0.5f))) { words("норма — есть", nx + 2f, ny + d0.h + 16f, if (wide) 14f else 12f, UV, bold = true) }
        if (streak >= 2) words(if (wide) "$streak ${days(streak)} подряд" else "$streak дн.", w - 24f, if (wide) 46f else 34f, 12f, DIM, anchor = 1f)

        // ---- the dots: each fills when its glass comes; the newest one fills over half a second and pops
        val fresh = smooth(sa / 0.5f) * step(dir) + (1f - step(dir))
        for (i in 0 until goal.coerceAtMost(8)) {
            // the dots roll together for the egg (and come back)
            val roll = smooth(et / 0.6f) * (1f - smooth((et - 2.9f) / 0.6f)) * egg
            val cx = (if (wide) w / 2f else 130f)
            val shake = sin(V(E.FT) * 40f + i.toFloat()) * 4f * (1f - smooth(V(E.FT) / 0.5f))
            val x = k(dotX(i)) + roll * (cx - dotX(i)) + shake
            val y = k(dotY(i)) + roll * ((if (wide) 150f else 150f) - dotY(i))
            val newest = 1f - step(abs(n - 1f - i.toFloat()) - 0.5f)
            val level = clamp01(n - i.toFloat()) * (1f - newest * (1f - fresh))
            val lv = floor(level * 6f + 0.5f)
            val s = k(1f) + newest * spring(sa, 16f, 5f) * 0.25f * step(dir)
            at(x, y, null, s * (1f - smooth((et - 0.55f) / 0.15f) * egg)) {
                for (lvl in 0..6) pick(lv, lvl) { val p = dot(lvl); pic(p, k(-p.w / 2f), k(-p.h / 2f)) }
            }
            // a few drops jump out of the newest dot
            only(newest * step(dir) * window(sa, 0f, 0.7f)) {
                for (d in 0 until 4) {
                    val a = (d - 1.5f) * 0.6f
                    circle(x + sa * (sin(k(a)) * 70f), y - dotR - sa * 90f + sa * sa * 160f, (1f - sa / 0.7f) * 3f, AQUA)
                }
            }
        }

        // ---- the egg: one big drop, a bounce, rings on the water
        gate(egg, w / 2f, 150f) {
            val cx = if (wide) w / 2f else 130f
            val grow = smooth((et - 0.55f) / 0.25f) * (1f - smooth((et - 1.9f) / 0.1f))
            val bounce = spring(et - 0.8f, 9f, 3f) * 40f * step(et - 0.8f)
            // the big drop: the full dot's own picture, blown up (the same glossy water)
            val full = dot(6)
            at(k(cx), k(150f) - bounce, null, grow * 2.4f, grow * (2.4f - 0.25f) + spring(et - 0.8f, 9f, 3f) * 0.3f) { pic(full, k(-full.w / 2f), k(-full.h / 2f)) }
            for (rr in 0 until 4) {
                val p = clamp01((et - 1.9f - rr * 0.18f) / 1.0f)
                only(window(p, 0.001f, 0.999f)) { ring(k(cx), k(150f), p * (if (wide) 260f else 150f) + 10f, 2f, AQUA) }
            }
            for (d in 0 until 10) {
                val a = d * 0.63f; val p = clamp01((et - 1.9f) / 0.9f)
                circle(k(cx) + p * (kotlin.math.cos(a) * 120f), k(150f) + p * (kotlin.math.sin(a) * 70f) + p * p * 60f, (1f - p) * 4f, AQUA)
            }
        }

        // ---- Glitch looks in on a glass: flies in from the right to the newest dot, says a line, flies off
        // there is one Glitch: while he visits another widget he does not look in here
        // (only when his own widget is on the screen: without it he shows up nowhere)
        val free = Visits.lives(context) && (Visits.away(context).isEmpty() || Visits.at(context, Visits.WATER, provider))
        // called from the game: this document's first moments are his look-in (the glass was counted before it came)
        val called = Visits.called(context)
        val sa = if (called) V(E.BS) else this@WaterKind.sa
        val look = (if (called) k(1f) else step(dir)) * window(sa, 0f, LOOK) * (1f - egg) * (if (free) 1f else 0f)
        gate(look + (if (thirsty) 1f - added else k(0f)), w - 60f, 60f) {
            val inK = smooth(sa / 0.5f); val outK = smooth((sa - LOOK + 0.6f) / 0.6f)
            val gx = k(w - 64f) + (1f - inK) * 140f + outK * 140f
            val gy = k(if (wide) 62f else 70f) + sin(t * 1.7f) * 3f
            // thirsty: he sits in the corner until the first glass, then thanks and flies off with the look
            val sit = if (thirsty) (1f - added) else k(0f)
            val x = sit * (w - 64f) + (1f - sit) * gx
            miniGhost(context, x, gy, 0.42f, t, (1f - inK) * 0.6f * (1f - sit) + outK * 0.6f)
            val lines = listOf("буль!", "глоток засчитан", "вкусно", "так держать", "ещё по одной?")
            at(x - 6f, gy - 18f) {
                if (thirsty) only(sit) { bubble("попей водички…") }
                only((1f - sit) * window(sa, 0.3f, LOOK - 0.4f)) {
                    if (thirsty) bubble("спасибо!")
                    else for (c in 1..goal) pick(n, c) {
                        val left = goal - c
                        bubble(when { c >= goal -> "ура, норма!"; left == 1 -> "последний остался!"; c % 2 == 1 -> "ещё $left до нормы"; else -> lines[c % lines.size] })
                    }
                }
            }
        }
    }

    private fun Ink.bubble(text: String) {
        val wdt = text.length * 6.6f + 18f
        box(-wdt + 26f, -15f, wdt, 24f, 12f, 0xF2F1EFE9.toInt())
        words(text, -wdt / 2f + 26f, 2f, 12f, 0xFF111111.toInt(), anchor = 0f, bold = true)
    }

    /** Debug self-check (DocSim): where dot [i] is. */
    internal fun dotAt(i: Int) = floatArrayOf(dotX(i), dotY(i))

    private fun days(n: Int) = if (n % 10 == 1 && n % 100 != 11) "день" else if (n % 10 in 2..4 && n % 100 !in 12..14) "дня" else "дней"

    // ---------------------------------------------------------------- the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val start = Water.count(context).toFloat()
        val goal = Water.goal(context).toFloat()
        return InkDoc.build(profile.withEncodedImages(), w, 260f, if (wide) "Water" else "WaterSq", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun d(x: RFloat): RFloat = rf(x.toFloat())
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(InkDoc.BACK))
                    set(INIT, eq(v(WARM), 2f))
                    mark(BORN, v(INIT))
                    // a tap on the last full dot takes that glass back; any other tap is a glass
                    // (a formula beside the memory holds 32 items at most: the box test and the count test each get their own)
                    fun onDot(i: Int) = d(d(inBox(dotX(i), dotY(i), dotR + 6f, dotR + 6f)) * d(eq(v(N), i + 1f)))
                    var onLast: RFloat = onDot(0)
                    for (i in 1 until 8) onLast = d(onLast + onDot(i))
                    val back = d(v(T1) * onLast)
                    // the goal is the most: past it a tap only shakes the dots (the owner: 15 of 8 made no sense, 30.11)
                    val add = d(v(T1) * (onLast * -1f + 1f) * step(v(N) * -1f + (goal - 0.5f)))
                    mark(FULL_AT, d(v(T1) * (onLast * -1f + 1f) * step(v(N) - (goal - 0.5f))))
                    set(N, v(N) + add - back + v(INIT) * (rf(start) - v(N)))
                    mark(AT, d(add + back))
                    set(DIR, v(DIR) + d(add + back) * (add - back - v(DIR)))
                    mark(EGG, d(add * eq(v(N), goal - 1f)))
                    set(ADDED, androidx.compose.remote.creation.clamp(0f, 1f, v(ADDED) + add) * (v(INIT) * -1f + 1f))
                }
            },
            values = {
                with(c) {
                    arrayOf(clock, v(N), stored(clock + SHIFT - v(AT) + back), v(DIR), stored(clock + SHIFT - v(EGG) + back), v(ADDED), stored(clock + SHIFT - v(FULL_AT) + back), stored(clock + SHIFT - v(BORN) + back))
                }
            },
            fps = 30, extra = intArrayOf(N),
        )
    }

    // ---------------------------------------------------------------- the app's side: the count, the feel, older phones
    private var at = -100f; private var dirNow = 1f; private var eggAt = -100f; private var addedNow = 0f

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float) = FloatArray(E.SIZE).also {
        it[E.T] = t; it[E.N] = Water.count(context).toFloat(); it[E.SA] = t - at; it[E.DIR] = dirNow; it[E.ET] = t - eggAt; it[E.ADDED] = addedNow; it[E.FT] = 100f; it[E.BS] = 100f
    }
    override fun moving(t: Float) = t - at < LOOK + 0.2f || t - eggAt < EGG_LEN

    override fun tapZones(context: Context) = listOf(TapZone.whole(w, 260f))

    /** Older phones: the tap itself. */
    override fun tap(context: Context, x: Float, y: Float) {
        val n0 = Water.count(context)
        val onLast = n0 in 1..8 && kotlin.math.abs(x - dotX(n0 - 1)) < dotR + 6f && kotlin.math.abs(y - dotY(n0 - 1)) < dotR + 6f
        val n1 = if (onLast) n0 - 1 else (n0 + 1).coerceAtMost(Water.goal(context))
        at = now(); dirNow = if (onLast) -1f else 1f; if (!onLast) addedNow = 1f
        if (!onLast && n1 == Water.goal(context)) eggAt = now()
        counted(context, n0, n1)
    }

    /** The home screen: the document counted; this keeps the app's count and gives the tap its feel. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        if (extra.isEmpty()) return
        val n0 = Water.count(context)
        // the extra is the count as the tap found it; the document has just changed it the same way the tap above would
        val before = extra[0].toInt()
        val onLast = before in 1..8 && kotlin.math.abs(x - dotX(before - 1)) < dotR + 6f && kotlin.math.abs(y - dotY(before - 1)) < dotR + 6f
        val n1 = if (onLast) before - 1 else (before + 1).coerceAtMost(Water.goal(context))
        counted(context, n0, n1)
    }

    private fun counted(context: Context, n0: Int, n1: Int) {
        Water.setCount(context, n1)
        if (Water.haptics(context)) InkWidgets.click(context, if (n1 > n0) 150 else 90)
        if (n1 > n0) {
            // he leaves the game for the water if he is there; else he looks in from home
            if (!Visits.summon(context)) Visits.peek(context)
            // he came to the water thirsty: a glass and he thanks you and goes home
            if (Visits.at(context, Visits.WATER)) Visits.comeHomeLater(context, (LOOK * 1000).toLong(), Visits.WATER)
            if (n1 == Water.goal(context)) {
                if (Water.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0.55f, 60L, 200), Triple(1.9f, 120L, 255)))
                // the days in a row are counted; the widget is sent again once the egg is over
                Water.goalReached(context)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ WaterDef.refresh(context); WaterSqDef.refresh(context) }, (EGG_LEN * 1000).toLong() + 500L)
            }
        }
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(n: Int, sa: Float = 100f, dir: Float = 1f, et: Float = 100f, added: Float = 1f) = FloatArray(E.SIZE).also {
            it[E.T] = 10f; it[E.N] = n.toFloat(); it[E.SA] = sa; it[E.DIR] = dir; it[E.ET] = et; it[E.ADDED] = added; it[E.FT] = 100f; it[E.BS] = 100f
        }
        val out = arrayListOf("0" to e(0), "3" to e(3), "наливается 0.2" to e(3, sa = 0.2f), "Глитч 1.2" to e(4, sa = 1.2f), "убрал" to e(3, sa = 0.2f, dir = -1f), "норма" to e(8))
        for (x in listOf(0.4f, 0.9f, 1.3f, 2.1f, 2.6f, 3.3f)) out += "капля $x" to e(8, et = x)
        return out
    }
}

/** The water count and its settings, kept by the app. */
object Water {
    private fun prefs(context: Context) = context.getSharedPreferences("water", Context.MODE_PRIVATE)
    private fun today() = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())

    /** Glasses today (0 after midnight). */
    fun count(context: Context): Int { val p = prefs(context); return if (p.getString("day", "") == today()) p.getInt("count", 0).coerceAtMost(goal(context)) else 0 }
    fun setCount(context: Context, n: Int) {
        val p = prefs(context)
        p.edit().putString("day", today()).putInt("count", n).apply { if (n > count(context)) putLong("drankAt", System.currentTimeMillis()) }.apply()
    }
    fun drankAt(context: Context) = prefs(context).getLong("drankAt", 0L)

    val GOALS = listOf(6, 8, 10)
    fun goal(context: Context) = prefs(context).getInt("goal", 8)
    fun setGoal(context: Context, g: Int) = prefs(context).edit().putInt("goal", g).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, v: Boolean) = prefs(context).edit().putBoolean("haptics", v).apply()

    /** Days in a row the goal was reached (today counts once it is reached). */
    fun streak(context: Context): Int {
        val p = prefs(context); val last = p.getString("goalDay", "") ?: ""
        val yesterday = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(System.currentTimeMillis() - 86_400_000L))
        return if (last == today() || last == yesterday) p.getInt("streak", 0) else 0
    }
    fun goalReached(context: Context) {
        val p = prefs(context); if (p.getString("goalDay", "") == today()) return
        p.edit().putInt("streak", streak(context) + 1).putString("goalDay", today()).apply()
    }
}
