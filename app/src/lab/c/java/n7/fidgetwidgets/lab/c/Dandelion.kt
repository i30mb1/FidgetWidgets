package n7.fidgetwidgets.lab.c

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.DotFont
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

/**
 * 05 «Одуванчик», 2×2. A ball of seeds turning slowly. Tap, then blow into the phone: the seeds fly
 * off, more and further the harder you blow; one seed grows back every 30 s, so the ball shows how
 * long ago it was blown. Egg: one strong blow at a nearly full ball: the seeds whirl into the time
 * HH:MM, hold, and fall like snow; the ball grows back by itself.
 *
 * Every state is a document of its own (idle, «слушаю», the blow, the egg): the app knows what was
 * heard, the document plays it. A tap goes straight to [LabSensorService], which may record the
 * microphone for 3 s because its start came from a widget tap.
 */
class DandelionWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Dandelions.push(context)
    override fun onDisabled(context: Context) = DandelionDef.stopAlarms(context)
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == InkWidgets.ACTION_MINUTE) {
            if (InkWidgets.placed(context, DandelionWidget::class.java) && !Dandelions.busy()) Dandelions.push(context)
            return
        }
        super.onReceive(context, intent)
    }
}

object DandelionDef : InkDef("lab_dandelion", 260f, 260f, DandelionWidget::class.java, 9300, 9396) {
    val touch get() = touchActionId()

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray =
        LabDoc.build(profile, w, h, "Dandelion", Dandelions.ink(context), Dots.CARD, if (homeScreen) touch else null)

    override fun ink(context: Context): Ink = Dandelions.ink(context)
    override fun env(context: Context, t: Float) = LabDoc.env(t, Dandelions.shownAt)
    override fun moving(t: Float) = Dandelions.busy()

    /** Only reached if the generic tap path was used (the debug self-check sends the plain document): ask the service anyway. */
    override fun tap(context: Context, x: Float, y: Float) = Dandelions.startListening(context)

    override fun samples(context: Context): List<Pair<String, FloatArray>> =
        listOf(0f, 0.4f, 1.5f, 2.5f, 4f, 6f, 8f).map { "e=$it" to floatArrayOf(10f + it, it) }
}

object Dandelions {
    const val N = 96
    private const val GROW_SEC = 30
    private const val CX = 130f
    private const val CY = 104f
    private const val R = 58f
    /** Degrees a second the ball turns. */
    private const val SPIN = 3f
    const val ACTION = "n7.fidgetwidgets.lab.c.BLOW"
    private const val REQUEST = 9392
    private const val TAG = "LabDandelion"

    enum class Stage { IDLE, NOMIC, LISTEN, BLOW, EGG }

    // ---- the ball: seeds on a sphere, leaning toward the viewer a little
    private val gx = FloatArray(N)
    private val gy = FloatArray(N)
    private val gz = FloatArray(N)
    private val order: List<Int>

    init {
        val tl = 0.28f
        for (i in 0 until N) {
            val y = 1f - 2f * (i + 0.5f) / N
            val r = kotlin.math.sqrt(1f - y * y)
            val ph = i * 2.39996f
            val x = kotlin.math.cos(ph) * r
            val z = kotlin.math.sin(ph) * r
            gx[i] = x
            gy[i] = y * kotlin.math.cos(tl) - z * kotlin.math.sin(tl)
            gz[i] = y * kotlin.math.sin(tl) + z * kotlin.math.cos(tl)
        }
        order = (0 until N).sortedBy { gz[it] }
    }

    @Volatile var stage = Stage.IDLE
        private set
    /** When the drawing now shown was made (the app's clock, s). */
    @Volatile var shownAt = 0f
        private set
    private var theta0 = 0f
    private var busyUntil = 0f
    private var strength = 0f
    private var cached: Ink? = null

    private class Fly(val x: Float, val y: Float, val vx: Float, val vy: Float, val a0: Float, val va: Float, val ph: Float, val f: Float)
    private var flying: List<Fly> = emptyList()

    private class Pt(val seed: Int, val tx: Float, val ty: Float, val digit: Boolean, val wx: Float, val wy: Float, val fall: Float)
    private var eggPts: List<Pt> = emptyList()

    private val handler = Handler(Looper.getMainLooper())
    private val random = Random(System.nanoTime())

    fun angleAt(t: Float) = (t * SPIN) % 360f

    fun busy(): Boolean = InkDef.now() < busyUntil

    fun micGranted(context: Context) = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ---- the seeds' state: when each comes back (wall clock, ms; at or before now = on the ball)
    private fun prefs(context: Context) = context.getSharedPreferences("lab_dandelion", Context.MODE_PRIVATE)
    private fun due(context: Context): LongArray {
        val raw = prefs(context).getString("due", null) ?: return LongArray(N)
        val parts = raw.split(',')
        return LongArray(N) { parts.getOrNull(it)?.toLongOrNull() ?: 0L }
    }
    private fun saveDue(context: Context, due: LongArray) = prefs(context).edit().putString("due", due.joinToString(",")).apply()

    fun ink(context: Context): Ink = cached ?: synchronized(this) { cached ?: make(context.applicationContext).also { cached = it } }

    /** Shows [s] now: a new drawing, sent to the home screen (and played on the widget's page). */
    fun show(context: Context, s: Stage, length: Float = 0f) {
        val ctx = context.applicationContext
        stage = s
        val now = InkDef.now()
        busyUntil = now + length
        synchronized(this) {
            theta0 = angleAt(now)
            shownAt = now
            cached = make(ctx)
        }
        send(ctx)
    }

    fun push(context: Context) {
        if (busy()) return
        show(context, Stage.IDLE)
    }

    private val frames = Runnable { classicFrame() }
    private var frameContext: Context? = null

    private fun send(context: Context) {
        if (!LabPush.placed(context, DandelionWidget::class.java)) return
        if (LabPush.remote(context)) {
            try {
                val bytes = DandelionDef.document(context, WidgetEngine.profile(), homeScreen = true)
                LabPush.document(context, DandelionWidget::class.java, bytes, DandelionDef.touch, ACTION, REQUEST)
                Log.i(TAG, "$stage: document ${bytes.size} bytes")
            } catch (t: Throwable) {
                Log.e(TAG, "document failed, picture instead", t)
                picture(context)
            }
        } else {
            picture(context)
            // older phones: the app plays the animation as pictures while it lasts
            frameContext = context
            handler.removeCallbacks(frames)
            if (busy()) handler.postDelayed(frames, 70)
        }
        // the ball grows back by time: send it again every minute while it is not full
        if (due(context).any { it > System.currentTimeMillis() }) InkWidgets.atNextMinute(context, DandelionWidget::class.java, 9361)
    }

    private fun picture(context: Context, scale: Float = 1.6f) =
        LabPush.picture(context, DandelionWidget::class.java, DandelionDef.picture(context, scale), ACTION, REQUEST)

    private fun classicFrame() {
        val c = frameContext ?: return
        picture(c, 1.3f)
        if (busy()) handler.postDelayed(frames, 70) else picture(c)
    }

    /** A tap on the widget's page (or the generic tap path): the service listens. */
    fun startListening(context: Context) {
        try {
            context.startForegroundService(Intent(context, LabSensorService::class.java).setAction(ACTION))
        } catch (t: Exception) {
            Log.w(TAG, "service not started: ${t.javaClass.simpleName}")
        }
    }

    /** What was heard, 0..100: the seeds fly, or the egg plays. Returns how long it plays, s. */
    fun blown(context: Context, str: Float): Float {
        strength = str
        val due = due(context)
        val nowMs = System.currentTimeMillis()
        val present = (0 until N).filter { due[it] <= nowMs }
        // 98: only a hard blow right into the microphone; at 90 an ordinary blow at a full head played the egg instead of the seeds flying
        if (str >= 98f && present.size >= 0.9f * N) { egg(context); return EGG_LEN }
        val share = Math.pow(((str - 8f) / 85f).coerceIn(0f, 1f).toDouble(), 1.3).toFloat()
        var count = Math.round(present.size * share)
        if (str > 8f && present.isNotEmpty()) count = maxOf(1, count)
        val th = angleAt(InkDef.now()) * PI.toFloat() / 180f
        val ct = kotlin.math.cos(th)
        val st = kotlin.math.sin(th)
        fun sx(i: Int) = gx[i] * ct - gy[i] * st
        fun sy(i: Int) = gx[i] * st + gy[i] * ct
        // the side the breath reaches first goes first
        val gone = present.sortedByDescending { gz[it] + 0.5f * sx(it) + random.nextFloat() * 0.6f }.take(count)
        var queue = maxOf(nowMs, due.maxOrNull() ?: 0L)
        val fly = ArrayList<Fly>()
        for (i in gone) {
            queue += GROW_SEC * 1000L
            due[i] = queue
            val xs = sx(i)
            val ys = sy(i)
            val dx = xs + 0.9f
            val dy = ys - 0.45f
            val l = hypot(dx, dy).coerceAtLeast(0.01f)
            val sp = (35f + 3.2f * str) * (0.55f + random.nextFloat() * 0.6f)
            fly += Fly(CX + R * xs, CY + R * ys, dx / l * sp, dy / l * sp, atan2(ys, xs) * 57.29578f,
                (random.nextFloat() * 8f - 4f) * 57.29578f, random.nextFloat() * 6.28f, (gz[i] + 1f) / 2f)
        }
        saveDue(context, due)
        flying = fly
        show(context, Stage.BLOW, BLOW_LEN)
        return BLOW_LEN
    }

    const val BLOW_LEN = 4.5f
    const val EGG_LEN = 8.5f
    /** The egg's high point, s after it starts: one click then. */
    const val EGG_CLIMAX = 1.75f
    private const val EGG_WHIRL = 1.2f
    private const val EGG_SNOW = 4.6f
    private const val EGG_BACK = 6.8f

    /** The egg: every seed on the ball whirls into the time, holds, falls as snow; the ball grows back. */
    fun egg(context: Context) {
        val due = due(context)
        val nowMs = System.currentTimeMillis()
        // the page's button plays it at any ball: all seeds take part
        val seeds = (0 until N).toList()
        val cal = java.util.Calendar.getInstance()
        val text = "%02d:%02d".format(cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
        val p = 8f
        val glyphs = text.map { ch -> if (ch == ':') listOf("0", "0", "1", "0", "1", "0", "0") else DotFont.rowsOf(ch) }
        val cols = glyphs.sumOf { it[0].length } + glyphs.size - 1
        val x0 = CX - cols * p / 2f
        val y0 = 118f - 3.5f * p
        val targets = ArrayList<Pair<Float, Float>>()
        var cx = x0
        for (g in glyphs) {
            for (r in g.indices) for (c in g[r].indices) if (g[r][c] == '1') targets += (cx + c * p + p / 2f) to (y0 + r * p + p / 2f)
            cx += (g[0].length + 1) * p
        }
        targets.shuffle(random)
        // where each seed is when the whirl ends (the whirl turns the ball as a whole: see [make])
        val th = (angleAt(InkDef.now()) + whirlDeg(EGG_WHIRL)) * PI.toFloat() / 180f
        val kEnd = whirlScale(EGG_WHIRL)
        val ring = seeds.size - targets.size
        eggPts = seeds.mapIndexed { n, i ->
            val wx = CX + (R * gx[i] * kotlin.math.cos(th) - R * gy[i] * kotlin.math.sin(th)) * kEnd
            val wy = 118f + (R * gx[i] * kotlin.math.sin(th) + R * gy[i] * kotlin.math.cos(th)) * kEnd
            val (tx, ty, digit) = if (n < targets.size) Triple(targets[n].first, targets[n].second, true) else {
                val a = (n - targets.size).toFloat() / maxOf(1, ring) * 2f * PI.toFloat()
                Triple(CX + 116f * kotlin.math.cos(a), 118f + 80f * kotlin.math.sin(a), false)
            }
            Pt(i, tx, ty, digit, wx, wy, 0.8f + random.nextFloat() * 0.4f)
        }
        // afterwards the whole ball grows back quickly, by itself
        order.forEachIndexed { rank, i -> due[i] = nowMs + ((EGG_BACK + rank * 0.03f) * 1000f).toLong() }
        saveDue(context, due)
        show(context, Stage.EGG, EGG_LEN)
    }

    /** The page's «показать пасхалку»: the egg on the widget and on the page, a click at its high point, then idle again. */
    fun showEgg(context: Context) {
        if (busy()) return
        egg(context)
        handler.postDelayed({ InkWidgets.click(context, 220) }, (EGG_CLIMAX * 1000).toLong())
        handler.postDelayed({ push(context) }, (EGG_LEN * 1000).toLong() + 200)
    }

    private fun whirlDeg(e: Float) = e * (3f + 4f * e) * 57.29578f
    private fun whirlScale(e: Float): Float { val u = (e / EGG_WHIRL).coerceIn(0f, 1f); return 1f + kotlin.math.sin(u * PI.toFloat()) * 0.6f - (u * u * (3f - 2f * u)) * 0.3f }

    // ---- drawing

    private fun make(context: Context): Ink = Ink().apply {
        val t = LabDoc.t
        val e = LabDoc.e
        box(0f, 0f, 260f, 260f, 26f, Dots.CARD)
        val due = due(context)
        val nowMs = System.currentTimeMillis()
        val s = stage
        // the stem sways; a blow kicks it
        val kick = if (s == Stage.BLOW) spring(e, 9f, 2.5f) * (strength / 100f * 7f) else k(0f)
        val sway = sin(t * 0.7f) * 1.6f + sin(t * 1.9f) * 0.6f + kick
        val hx = sway + CX
        val hy = abs(kick) * 0.3f + CY
        val egg = s == Stage.EGG
        // the stem: a bent line from the head down to the foot
        var px: X = hx
        var py = CY + 4f
        for (j in 1..7) {
            val u = j / 7f
            val wgt = (1f - u) * (1f - u) + u * (1f - u)
            val bx = (1f - u) * (1f - u) * CX + 2f * u * (1f - u) * (CX - 4f) + u * u * (CX - 6f)
            val by = (1f - u) * (1f - u) * (CY + 4f) + 2f * u * (1f - u) * 200f + u * u * 252f
            val nx = sway * wgt + bx
            line(px, k(py), nx, k(by), 1.6f, Dots.DIM)
            px = nx; py = by
        }
        // the ball (in the egg it only comes back at the end)
        at(hx, hy, k(theta0) + e * SPIN) {
            var core = false
            for (i in order) {
                if (!core && gz[i] > 0f) { core = true; circle(0f, 0f, 3.4f, Dots.DIM) }
                if (egg) {
                    val rank = order.indexOf(i)
                    gate(grow(e - (EGG_BACK + rank * 0.03f))) { seed(i) }
                    continue
                }
                val rel = (due[i] - nowMs) / 1000f
                when {
                    rel <= 0f -> seed(i)
                    rel < 150f -> gate(grow(e - rel)) { seed(i) }
                }
            }
            if (!core) circle(0f, 0f, 3.4f, Dots.DIM)
        }
        when (s) {
            Stage.LISTEN -> listening(hx, hy)
            Stage.BLOW -> blow()
            Stage.EGG -> eggScene()
            else -> {}
        }
        // a word at the foot
        val granted = micGranted(context)
        val missing = due.count { it > nowMs }
        when {
            s == Stage.EGG -> {}
            !granted -> {
                val c = if (s == Stage.NOMIC) Dots.RED else Dots.DIM
                words("разреши микрофон", 14f, 228f, 12f, c)
                words("на странице виджета", 14f, 244f, 12f, c)
            }
            s == Stage.LISTEN -> {}
            s == Stage.BLOW && strength < 8f -> gate(window(e, 0f, 2.5f), 14f, 244f) { words("тише ветерка… дуй сильнее", 14f, 244f, 11f, Dots.DIM) }
            missing > 0 -> {
                val left = ((due.maxOrNull() ?: nowMs) - nowMs) / 60000f
                words("полный через ${maxOf(1, kotlin.math.ceil(left).toInt())} мин", 14f, 244f, 11f, Dots.FAINT)
            }
            else -> words("тапни и дуй", 14f, 244f, 11f, Dots.FAINT)
        }
        if (s == Stage.NOMIC) gate(window(e, 0f, 0.6f), CX, CY) { ring(hx, hy, k(R + 6f) + easeOut(e / 0.6f) * 14f, 2f, Dots.alpha(Dots.RED, 0.6f)) }
    }

    /** A seed grows out of the core: in, with a little overshoot. 0 before [x] reaches 0. */
    private fun grow(x: X): X = smooth(x / 0.5f) + spring(x, 14f, 5f) * 0.18f

    /** One seed on the ball, in the ball's own coordinates: a thin stalk, the fan of its parachute, the seed. */
    private fun Ink.seed(i: Int) {
        val px = R * gx[i]
        val py = R * gy[i]
        val f = (gz[i] + 1f) / 2f
        val al = 0.18f + 0.82f * f
        line(k(px * 0.18f), k(py * 0.18f), k(px), k(py), 0.6f, Dots.fg(al * 0.35f))
        val ang = atan2(gy[i], gx[i])
        val len = 3.5f + 3f * f
        for (j in 0..4) {
            val a = ang + (j - 2) * 0.42f
            line(k(px), k(py), k(px + kotlin.math.cos(a) * len), k(py + kotlin.math.sin(a) * len), 0.7f, Dots.fg(al * 0.8f))
        }
        circle(px, py, 0.9f + 1.1f * f, Dots.fg(al))
    }

    /** «слушаю»: a red ring around the ball counting down 3 s, a blinking dot and the word. */
    private fun Ink.listening(hx: X, hy: X) {
        val e = LabDoc.e
        val t = LabDoc.t
        at(hx, hy) {
            ring(k(0f), k(0f), k(R + 16f), 1f, Dots.FAINT)
            val n = 48
            for (j in 0 until n) {
                val a = -PI.toFloat() / 2f + j.toFloat() / n * 2f * PI.toFloat()
                val x = (R + 16f) * kotlin.math.cos(a)
                val y = (R + 16f) * kotlin.math.sin(a)
                gate(step(3f * (1f - j.toFloat() / n) - e), x, y) { circle(x, y, 1.7f, Dots.RED) }
            }
            gate(window(e, 0f, 0.5f)) { ring(k(0f), k(0f), k(R + 4f) + easeOut(e / 0.5f) * 12f, 1.5f, Dots.alpha(Dots.RED, 0.5f)) }
        }
        gate(window(e, 0f, 3.2f), 20f, 18f) {
            gate(sin(t * 9f) * 0.45f + 0.55f, 20f, 18f) { circle(20f, 18f, 3f, Dots.RED) }
            words("слушаю", 28f, 18f, 11f, Dots.RED)
        }
    }

    /** The seeds that went: they drift off on the breath, swaying, tumbling. */
    private fun Ink.blow() {
        val e = LabDoc.e
        val d = (1f - pow(2.7182817f, e * -0.7f)) / 0.7f
        only(step(5f - e)) {
            for (p in flying) {
                val x = d * p.vx + p.x + (sin(e * 1.7f + p.ph) - kotlin.math.sin(p.ph)) * 8f
                val y = d * p.vy + p.y - e * e * 4f + (sin(e * 2.3f + p.ph) - kotlin.math.sin(p.ph)) * 6f
                at(x, y, k(p.a0) + e * p.va) {
                    val len = 5f + 2f * p.f
                    val al = 0.4f + 0.6f * p.f
                    for (j in 0..4) {
                        val a = (j - 2) * 0.42f
                        line(k(0f), k(0f), k(kotlin.math.cos(a) * len), k(kotlin.math.sin(a) * len), 0.7f, Dots.fg(al * 0.8f))
                    }
                    circle(0f, 0f, 1.4f + p.f * 0.6f, Dots.fg(al))
                }
            }
        }
        if (strength >= 8f) gate(window(e, 0f, 2.5f), 246f, 18f) { words("сила ${strength.toInt()}", 246f, 18f, 11f, Dots.DIM, anchor = 1f) }
    }

    /** The egg: whirl (the ball as a whole, spun and breathing), then each seed springs to its dot of the time, then snow. */
    private fun Ink.eggScene() {
        val e = LabDoc.e
        // 1: the whirl
        only(1f - step(e - EGG_WHIRL)) {
            val u = clamp01(e / EGG_WHIRL)
            val sc = sin(u * PI.toFloat()) * 0.6f + 1f - smooth(e / EGG_WHIRL) * 0.3f
            val deg = e * (e * 4f + 3f) * 57.29578f + theta0
            at(k(CX), smooth(e / EGG_WHIRL) * 14f + CY, deg, sc) {
                for (p in eggPts) bead(R * gx[p.seed], R * gy[p.seed], 1.3f, 1f)
            }
        }
        // 2: to the dots, with a jelly overshoot; 3: snow
        only(step(e - EGG_WHIRL)) {
            val u = max(e - EGG_WHIRL, 0f)
            val sp = 1f - pow(2.7182817f, u * -4f) * cos(u * 9f)
            val s = max(e - EGG_SNOW, 0f)
            val fall = s * 30f + s * s * 8f
            val sway = clamp01(s * 2f) * 10f
            val w = max(e - EGG_CLIMAX, 0f)
            val wob = pow(2.7182817f, w * -3f) * sin(w * 15f) * 0.16f * step(e - EGG_CLIMAX) + 1f
            val size = (1f - smooth((e - EGG_SNOW) / 2.2f)) * wob * 2.2f
            // the flash and the shock ring at the high point
            only(window(e, EGG_CLIMAX, 1.95f)) { box(0f, 0f, 260f, 260f, 26f, 0x47FFFFFF) }
            only(window(e, 1.95f, 2.15f)) { box(0f, 0f, 260f, 260f, 26f, 0x24FFFFFF) }
            only(window(e, 2.15f, 2.4f)) { box(0f, 0f, 260f, 260f, 26f, 0x10FFFFFF) }
            only(window(e, EGG_CLIMAX, 2.4f)) {
                at(CX, 118f, null, k(1f), k(0.7f)) { ring(k(0f), k(0f), easeOut((e - EGG_CLIMAX) / 0.65f) * 170f + 20f, 2f, Dots.fg(0.6f)) }
            }
            for ((n, p) in eggPts.withIndex()) {
                val x = sp * (p.tx - p.wx) + p.wx + sin(e * 2.1f + n.toFloat()) * sway
                val y = sp * (p.ty - p.wy) + p.wy + fall * p.fall
                at(x, y, null, size) { bead(0f, 0f, if (p.digit) 1.3f else 0.8f, if (p.digit) 1f else 0.45f) }
            }
        }
    }

    /** A glossy seed: an offset shadow, the body, a soft highlight, a sharp glint, and a little fan. */
    private fun Ink.bead(x: Float, y: Float, r: Float, a: Float) {
        for (j in 0..2) {
            val ang = -PI.toFloat() / 2f + (j - 1) * 0.5f
            line(k(x), k(y), k(x + kotlin.math.cos(ang) * r * 2.6f), k(y + kotlin.math.sin(ang) * r * 2.6f), 0.5f, Dots.fg(a * 0.55f))
        }
        circle(x + r * 0.45f, y + r * 0.6f, r, Dots.alpha(0, 0.55f * a))
        circle(x, y, r, Dots.fg(a))
        circle(x - r * 0.25f, y - r * 0.25f, r * 0.6f, Dots.alpha(0xFFFFFF, 0.35f * a))
        circle(x - r * 0.38f, y - r * 0.4f, r * 0.22f, Dots.alpha(0xFFFFFF, 0.95f * a))
    }
}
