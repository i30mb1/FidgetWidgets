package n7.fidgetwidgets.lab.b

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * 03 «Тук-тук» (trial, 29.11.2026): a circle of dots, yours; the friend's circle is on the other phone.
 * Every tap ripples at once (the document keeps the last three taps in its memory) and reaches the app
 * (HostAction, with the document's own time of the tap) for the click. After 1.2 s of silence the app sends
 * the rhythm through [Friends.link]; the answer comes back as a new document that shakes the circle and
 * replays the friend's beats as red waves at their exact moments, while the app plays the matching clicks.
 * Egg «резонанс»: knock the friend's rhythm back right after it played (same beats, timing within 25 %):
 * two fronts collide, the circle rings like a bell, beads fly at the viewer, a glow fades over a minute.
 */
class KnockWidget : InkProvider(KnockDef) {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        Friends.arm(context, KnockWidget::class.java, KnockDef.ALARM, 2f, 5f)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Friends.disarm(context, KnockWidget::class.java, KnockDef.ALARM)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Friends.ACTION_AWAKE) {
            if (InkWidgets.placed(context, KnockWidget::class.java)) {
                Friends.link.awake(context, "knock")
                Friends.arm(context, KnockWidget::class.java, KnockDef.ALARM, 2f, 5f)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

object KnockDef : InkDef("lab_knock", 260f, 260f, KnockWidget::class.java, 9200, 9298) {
    const val ALARM = 9270
    const val MAX_BEATS = 8
    private const val CX = 130f
    private const val CY = 130f
    /** The circle's radius: a beat's place (-1..1) times this. */
    private const val R = 96f
    private const val SPEED = 240f
    private const val LIFE = 0.6f
    private const val SILENCE = 1.2f
    /** In a friend's document: the circle shudders at [ARRIVE], the beats start at [BEATS]. */
    private const val ARRIVE = 0.6f
    private const val BEATS = 1.0f
    private const val EGG_HIT = 0.7f
    private const val EGG_LEN = 4.6f

    private val RINGS = floatArrayOf(0f, 24f, 48f, 72f, 96f)
    private val COUNTS = intArrayOf(1, 8, 16, 24, 32)
    private val BASE = Dots.mix(Dots.FAINT, Dots.FG, 0.22f)
    private const val GLOW = 0xFFF4C7BD.toInt()
    private val INNER_W = Dots.mix(Dots.CARD, Dots.FG, 0.55f)
    private val INNER_R = Dots.mix(Dots.CARD, Dots.RED, 0.6f)

    /** What a document shows besides your taps; all times in seconds from the document's start. */
    class Show(val beats: List<Beat>?, val eggAt: Float?, val glowAt: Float?) {
        val end: Float get() = when {
            eggAt != null -> eggAt + EGG_LEN
            beats != null -> BEATS + beats.last().o + LIFE
            else -> 0f
        }
        fun shifted(by: Float) = Show(beats?.let { b -> b.map { Beat(it.o, it.x, it.y) } }, eggAt?.plus(by), glowAt?.plus(by)).also { it.offset = offset + by }
        /** Moves the friend's beats (for a page that starts after the home screen's document). */
        var offset = 0f
    }

    // ---- env slots (the drawing's numbers)
    private const val E_T = 0
    private const val E_E = 1
    private fun eWx(c: Int) = 2 + 3 * c
    private fun eWy(c: Int) = 3 + 3 * c
    private fun eWa(c: Int) = 4 + 3 * c
    private const val E_ST = 11
    private const val E_SIZE = 12

    // ---- memory slots
    private const val HEAD = FIRST
    private fun mx(c: Int) = FIRST + 1 + 3 * c
    private fun my(c: Int) = FIRST + 2 + 3 * c
    private fun ma(c: Int) = FIRST + 3 + 3 * c
    private const val LT = FIRST + 10
    private const val START = FIRST + 11
    private const val NOW = FIRST + 12
    private const val INIT = FIRST + 13
    private const val SLOTS = 14

    // =========================================================================================== the drawing

    /** One wave: a front of beads running out from the tap, a fainter one behind it, the tap point flashing. */
    private fun Ink.wave(age: X, color: Int, inner: Int, amp: Float) {
        val r = age * SPEED
        val size = (1f - age * (1f / LIFE)) * (3.4f * amp) + 0.4f
        circle(k(0f), k(0f), clamp01(1f - age * (1f / 0.12f)) * 10f, color)
        for (n in 0 until 20) {
            val a = n * 6.2832f / 20f
            circle(r * kotlin.math.cos(a), r * kotlin.math.sin(a), size, color)
        }
        val ri = r * 0.7f
        val si = size * 0.6f
        for (n in 0 until 14) {
            val a = (n + 0.5f) * 6.2832f / 14f
            circle(ri * kotlin.math.cos(a), ri * kotlin.math.sin(a), si, inner)
        }
    }

    /** A glossy bead: an offset shadow, the body, a sharp glint. */
    private fun Ink.bead(x: X, y: X, r: X, color: Int) {
        circle(x + r * 0.5f, y + r * 0.7f, r, Ink.SHADOW)
        circle(x, y, r, color)
        circle(x - r * 0.35f, y - r * 0.4f, r * 0.28f, Ink.GLINT)
    }

    private fun draw(show: Show): Ink = Ink().apply {
        val t = V(E_T)
        val e = V(E_E)
        box(0f, 0f, 260f, 260f, 0f, Dots.CARD)

        val beats = show.beats
        val arr = e - (ARRIVE + show.offset)
        val shake: X = if (beats != null) spring(arr, 46f, 6f) * 3.4f * window(arr, 0f, 0.8f) else k(0f)
        val ea: X? = show.eggAt?.let { e - it }
        val pe: X? = ea?.let { it - EGG_HIT }
        val glow: X = show.glowAt?.let { g -> val a = e - g; pow(2.7182817f, max(a, 0f) * (-1f / 22f)) * 0.5f * step(a) } ?: k(0f)
        var sc: X = k(1f)
        var deg: X? = null
        if (ea != null && pe != null) {
            val on = window(ea, 0f, EGG_LEN)
            sc = 1f + (clamp01(ea * (1f / EGG_HIT)) * 0.06f * (1f - step(pe)) + pow(2.7182817f, max(pe, 0f) * -2.2f) * cos(pe * 17f) * 0.16f * step(pe)) * on
            deg = spring(pe, 9f, 1.4f) * 4.6f * on
        }

        at(shake + CX, k(CY), deg, sc) {
            // the glow after the egg: a warm halo, the dots lit a little
            if (show.glowAt != null) circle(k(0f), k(0f), clamp01(glow * 2.4f) * 118f, 0x1CF4C7BD)
            // the dots breathe, ring by ring
            for (ring in RINGS.indices) {
                val r = sin(t * 1.25f - ring * 0.75f) * 0.55f + (2.9f + 0.3f * ring / 4f) + glow * 1.4f
                for (i in 0 until COUNTS[ring]) {
                    val a = i * 6.2832f / COUNTS[ring] + (if (ring % 2 == 1) 3.1416f / COUNTS[ring] else 0f)
                    circle(k(kotlin.math.cos(a) * RINGS[ring]), k(kotlin.math.sin(a) * RINGS[ring]), r, BASE)
                }
            }
            if (show.glowAt != null) only(step(glow - 0.02f)) {
                for (ring in RINGS.indices) {
                    val r = glow * 3.6f
                    for (i in 0 until COUNTS[ring]) {
                        val a = i * 6.2832f / COUNTS[ring] + (if (ring % 2 == 1) 3.1416f / COUNTS[ring] else 0f)
                        circle(k(kotlin.math.cos(a) * RINGS[ring]), k(kotlin.math.sin(a) * RINGS[ring]), r, Dots.alpha(GLOW, 0.8f))
                    }
                }
            }

            // your taps: the last three
            for (c in 0 until 3) {
                val age = V(eWa(c))
                only(window(age, 0f, LIFE)) { at(V(eWx(c)), V(eWy(c))) { wave(age, Dots.FG, INNER_W, 1f) } }
            }
            // the friend's rhythm: it comes in from the edge (the circle shudders), then each beat at its moment
            if (beats != null) {
                only(window(arr, 0f, LIFE)) { at(k(R), k(-20f)) { wave(arr, Dots.RED, INNER_R, 0.7f) } }
                for (b in beats) {
                    val age = e - (BEATS + show.offset + b.o)
                    only(window(age, 0f, LIFE)) { at(k(b.x * R), k(b.y * R)) { wave(age, Dots.RED, INNER_R, 1f) } }
                }
            }

            // waiting to send: a dotted arc fills during the silence, then the rhythm leaves as a ring
            val st = V(E_ST)
            only(window(st, 0f, SILENCE)) {
                for (j in 0 until 24) {
                    val a = -1.5708f + j * 6.2832f / 24f
                    circle(k(kotlin.math.cos(a) * 116f), k(kotlin.math.sin(a) * 116f), step(st * (1f / SILENCE) - j / 24f) * 1.4f, Dots.DIM)
                }
            }
            only(window(st, SILENCE, SILENCE + 0.5f)) { ring(k(0f), k(0f), (st - SILENCE) * 60f + 104f, 1.6f, Dots.alpha(Dots.FG, 0.55f)) }

            // the egg
            if (ea != null && pe != null) {
                // two fronts, yours and the friend's, run at each other
                only(window(ea, 0f, EGG_HIT)) {
                    val u = ea * (1f / EGG_HIT)
                    val xl = (1f - u) * -(R + 12f)
                    val xr = (1f - u) * (R + 12f)
                    for (j in 0 until 11) {
                        val y = -80f + j * 16f
                        val rr = 3.6f - kotlin.math.abs(y) / 40f
                        circle(xl, k(y), k(rr), Dots.FG)
                        circle(xr, k(y), k(rr), Dots.RED)
                    }
                }
                // the collision: a flash, interference rings from the two meeting points, shock rings
                only(window(pe, 0f, 0.35f)) { circle(k(0f), k(0f), clamp01(1f - pe * (1f / 0.35f)) * (R * 1.15f), 0x8CFFF6F0.toInt()) }
                only(window(pe, 0f, 3.6f)) {
                    for (m in 0 until 5) {
                        val rad = (pe * 52f + m * 24f) % 120f + 4f
                        ring(k(-18f), k(0f), rad, 1.6f, Dots.alpha(Dots.FG, 0.42f))
                        ring(k(18f), k(0f), rad, 1.6f, Dots.alpha(Dots.RED, 0.42f))
                    }
                }
                for (m in 0 until 3) {
                    val ra = pe - m * 0.35f
                    only(window(ra, 0f, 1.2f)) {
                        ring(k(0f), k(0f), (1f - pow(2.7182817f, max(ra, 0f) * -3f)) * 104f + 10f, 2.4f - m * 0.5f, if (m == 1) Dots.alpha(Dots.RED, 0.6f) else Dots.alpha(Dots.FG, 0.6f))
                    }
                }
                // glossy beads burst out and grow as they fly at the viewer
                only(window(pe, 0f, 1.6f)) {
                    val fly = (1f - pow(2.7182817f, max(pe, 0f) * -2.2f)) * (1f / 2.2f)
                    for (p in 0 until 24) {
                        val a = p * 2.39996f
                        val v = 70f + (p * 37 % 100) * 1.3f
                        val z = 0.6f + (p * 53 % 100) / 100f
                        val persp = pe * (z * 1.4f) + 1f
                        val d = fly * v * persp
                        bead(d * kotlin.math.cos(a), d * kotlin.math.sin(a), persp * (1f - pe * (1f / 1.6f)) * 2.2f, if (p % 2 == 0) Dots.RED else Dots.FG)
                    }
                }
            }
        }
    }

    // =========================================================================================== the document

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val show = if (homeScreen) homeShow() else pageShow()
        return InkDoc.build(
            profile, 260f, 260f, "Knock", SLOTS, draw(show), Dots.CARD, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun mark(slot: Int, hit: androidx.compose.remote.creation.RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    set(INIT, eq(v(WARM), 2f))
                    mark(START, v(INIT))
                    set(NOW, (clock + SHIFT - v(START)) * step(v(WARM) - 2.5f))
                    val tx = androidx.compose.remote.creation.clamp(-R, R, v(TAPX) - CX)
                    val ty = androidx.compose.remote.creation.clamp(-R, R, v(TAPY) - CY)
                    for (ch in 0 until 3) {
                        val hit = v(T1) * eq(v(HEAD), ch.toFloat())
                        set(mx(ch), v(mx(ch)) + hit * (tx - v(mx(ch))))
                        set(my(ch), v(my(ch)) + hit * (ty - v(my(ch))))
                        mark(ma(ch), hit)
                    }
                    set(HEAD, (v(HEAD) + v(T1)) % 3f)
                    mark(LT, v(T1))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val started = stored(androidx.compose.remote.creation.clamp(0f, 1f, (v(WARM) - 2.5f) * 1000f))
                    arrayOf(clock, stored(since(START) * started),
                        v(mx(0)), v(my(0)), since(ma(0)), v(mx(1)), v(my(1)), since(ma(1)), v(mx(2)), v(my(2)), since(ma(2)),
                        since(LT))
                }
            },
            extra = intArrayOf(NOW), fps = 60,
        )
    }

    // =========================================================================================== the app's side

    private class Tap(val docT: Float, val appT: Float, val x: Float, val y: Float)

    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    @Volatile private var show = Show(null, null, null)
    /** When the home screen's document was sent (app clock): its time 0. */
    @Volatile private var pushedAt = now()
    private val mine = ArrayList<Tap>()
    private val waves = ArrayList<Tap>()
    @Volatile private var lastTap = -100f
    private var eggCool = -100f
    private var inkOf: Pair<Show, Ink>? = null
    private val frames = AtomicInteger()

    fun haptics(context: Context) = context.getSharedPreferences("lab_knock", Context.MODE_PRIVATE).getBoolean("haptics", true)
    fun setHaptics(context: Context, on: Boolean) = context.getSharedPreferences("lab_knock", Context.MODE_PRIVATE).edit().putBoolean("haptics", on).apply()

    /** The glow of an egg carries on into the next document, at its own age. */
    private fun carried(now: Float): Float? = show.glowAt?.let { it - (now - pushedAt) }?.takeIf { it > -150f }

    private fun homeShow(): Show {
        val now = now()
        if (now - pushedAt > show.end + 1.5f) { show = Show(null, null, carried(now)); pushedAt = now }
        return show
    }

    /** The page's player starts now: it shows what the home screen shows, at the same moment. */
    private fun pageShow(): Show {
        val now = now()
        val ago = now - pushedAt
        return if (ago > show.end + 1.5f) Show(null, null, carried(now)) else show.shifted(-ago)
    }

    private fun sendNew(context: Context, s: Show) {
        show = s; pushedAt = now()
        refresh(context)
        if (!(WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36)) animate(context, s.end + 0.5f)
    }

    /** Older phones: frames while something plays. */
    private fun animate(context: Context, seconds: Float) {
        val mine = frames.incrementAndGet()
        val until = now() + seconds
        thread(name = "lab_knock") {
            while (frames.get() == mine && now() < until) { pushFrame(context); Thread.sleep(70) }
            if (frames.get() == mine) pushFrame(context, 2f)
        }
    }

    private fun feel(context: Context, hits: List<Triple<Float, Long, Int>>) {
        if (haptics(context) && Dots.awake(context)) InkWidgets.buzz(context, hits, alarm = true)
    }

    /** A rhythm from the friend: a new document replays it, the app plays its clicks. */
    fun fromFriend(context: Context, event: FriendEvent.Knock) {
        val beats = event.beats.take(MAX_BEATS)
        if (beats.isEmpty()) return
        // never in the middle of your own rhythm: it would cut it off
        if (now() - lastTap < SILENCE + 0.5f || mine.isNotEmpty() || (show.eggAt != null && now() - pushedAt < show.end)) {
            main.postDelayed({ fromFriend(context, event) }, 700)
            return
        }
        sendNew(context, Show(beats, null, carried(now())))
        feel(context, listOf(Triple(ARRIVE, 30L, 90)) + beats.map { Triple(BEATS + it.o, 14L, 230) })
    }

    /** The egg, by itself (also from the page). */
    fun egg(context: Context) {
        eggCool = now() + EGG_LEN + 5f
        sendNew(context, Show(null, 0.4f, 0.4f + EGG_HIT))
        feel(context, listOf(Triple(0.4f + EGG_HIT, 45L, 255), Triple(0.4f + EGG_HIT + 0.35f, 20L, 140), Triple(0.4f + EGG_HIT + 0.7f, 14L, 80)))
    }

    private val send = Runnable { app?.let { sendRhythm(it) } }

    private fun knocked(context: Context, x: Float, y: Float, docT: Float) {
        app = context.applicationContext
        val t = now()
        if (haptics(context)) InkWidgets.click(context, 150)
        lastTap = t
        val tap = Tap(docT, t, (x - CX).coerceIn(-R, R), (y - CY).coerceIn(-R, R))
        waves += tap; while (waves.size > 3) waves.removeAt(0)
        if (mine.size < MAX_BEATS) mine += tap
        main.removeCallbacks(send)
        main.postDelayed(send, (SILENCE * 1000).toLong())
    }

    private fun sendRhythm(context: Context) {
        if (mine.isEmpty()) return
        val taps = mine.toList(); mine.clear()
        val beats = taps.map { Beat(it.docT - taps[0].docT, it.x / R, it.y / R) }
        val heard = show.beats
        // «резонанс»: the friend's rhythm, knocked back right after it played
        if (heard != null && taps.size >= 2 && taps.size == heard.size && now() > eggCool) {
            val end = BEATS + show.offset + heard.last().o
            val first = taps[0].docT
            val same = (1 until taps.size).all { i ->
                val a = beats[i].o - beats[i - 1].o
                val b = heard[i].o - heard[i - 1].o
                kotlin.math.abs(a - b) <= maxOf(0.06f, b * 0.25f)
            }
            if (first >= end - 0.4f && first <= end + 3f && same) { egg(context); return }
        }
        Friends.link.send(context, FriendEvent.Knock(beats))
    }

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val d = extra.firstOrNull()?.takeIf { it in 0f..100000f } ?: (now() - pushedAt)
        knocked(context, x, y, d)
    }

    override fun tap(context: Context, x: Float, y: Float) = knocked(context, x, y, now() - pushedAt)

    override fun ink(context: Context): Ink {
        val s = show
        inkOf?.let { if (it.first === s) return it.second }
        return draw(s).also { inkOf = s to it }
    }

    override fun env(context: Context, t: Float): FloatArray = FloatArray(E_SIZE).also {
        it[E_T] = t
        it[E_E] = t - pushedAt
        for (c in 0 until 3) {
            val w = waves.getOrNull(waves.size - 1 - c)
            it[eWx(c)] = w?.x ?: 0f; it[eWy(c)] = w?.y ?: 0f; it[eWa(c)] = if (w == null) 100f else t - w.appT
        }
        it[E_ST] = t - lastTap
    }

    override fun moving(t: Float) = t - lastTap < SILENCE + 1f || t - pushedAt < show.end

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(body: (FloatArray) -> Unit) = FloatArray(E_SIZE).also {
            it[E_T] = 3f; it[E_E] = 30f; for (c in 0 until 3) it[eWa(c)] = 100f; it[E_ST] = 100f; body(it)
        }
        return listOf(
            "покой" to e {},
            "тап 0.1" to e { it[eWx(0)] = 30f; it[eWy(0)] = -20f; it[eWa(0)] = 0.1f; it[E_ST] = 0.1f },
            "тап 0.35" to e { it[eWx(0)] = 30f; it[eWy(0)] = -20f; it[eWa(0)] = 0.35f; it[eWx(1)] = -50f; it[eWa(1)] = 0.1f; it[E_ST] = 0.6f },
            "отправка" to e { it[E_ST] = 1.35f },
        )
    }
}
