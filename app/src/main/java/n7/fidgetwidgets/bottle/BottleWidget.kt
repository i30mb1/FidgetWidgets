package n7.fidgetwidgets.bottle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.Visits
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.max

/**
 * Bottle flip, 2×2.
 * Android 16+: a document that takes the throw and plays the flight and landing by itself; when
 * the finger lets go it tells the app the throw, and the app plays the landing's haptics.
 * Older phones: a tap throws (strength from the running meter) and the app draws the frames.
 * Three misses in a row call Glitch, who sits inside as the water and stands the next throws ([BottleGuest]).
 */
class BottleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAP) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) return
        Visits.touch(context, Visits.BOTTLE)
        val now = SystemClock.elapsedRealtime()
        if (now < busyUntil) return
        val wall = System.currentTimeMillis()
        val visit = guest(context)
        if (visit != null && !visit.open(wall)) return      // Glitch is getting in or out: the bottle waits
        // With Glitch inside the throw is his: he turns it from inside and it stands.
        val forced = visit?.helping(wall) == true
        val level = Bottle.level(context)
        val plain = BottlePhysics.flick(30f + meterAt(now) * 390f, 0f, level)
        val throwing = if (forced) BottlePhysics.Throw(plain.up, BottleGuest.forcedSpin(plain.up), level) else plain
        val outcome = if (forced) BottlePhysics.Outcome.STAND else throwing.outcome
        val settle = settleOf(outcome)
        busyUntil = now + ((throwing.flight + settle) * 1000).toLong()
        if (Bottle.haptics(context)) land(context, throwing, outcome, 0f)
        val before = Bottle.streak(context)
        counted(context, outcome, forced, wall, throwing.flight, egg = false)
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "bottle") {
            try {
                val start = SystemClock.elapsedRealtime()
                while (generation.get() == mine) {
                    val t = (SystemClock.elapsedRealtime() - start) / 1000f
                    val (lift, angle) = pose(throwing, t, outcome)
                    val landed = t >= throwing.flight
                    val verdict = if (landed && t < throwing.flight + 1.1f) words(outcome) else ("" to 0)
                    val streak = if (landed) Bottle.streak(context) else before
                    // Glitch, while he visits: sloshing in the flight, cheering after it, and then (his last throw) climbing out
                    val v = guest(context)
                    val wallNow = System.currentTimeMillis()
                    val frame = v?.frame(wallNow, if (landed) -1f else t / throwing.flight, if (landed) t - throwing.flight else -1f)
                    push(context, BottleScene.render(BITMAP, lift, angle, streak, Bottle.best(context), verdict.first, verdict.second, null, throwing.level, frame))
                    if (t > throwing.flight + settle && v?.moving(wallNow) != true) break
                    Thread.sleep(FRAME_MS)
                }
                pushIdle(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BottleWidget"
        const val ACTION_TAP = "n7.fidgetwidgets.bottle.TAP"
        private const val FRAME_MS = 33L
        private const val BITMAP = 420
        private val generation = AtomicInteger()
        @Volatile private var busyUntil = 0L

        private fun component(context: Context) = ComponentName(context, BottleWidget::class.java)

        /** The classic meter runs on the clock: 0..1 and back, like the document's. */
        private fun meterAt(now: Long) = (kotlin.math.sin(now / 1000f * 1.7f - Math.PI.toFloat() / 2f) + 1f) / 2f

        // ---------------------------------------------------------------- Glitch's visit (BottleGuest)
        private val main = Handler(Looper.getMainLooper())
        @Volatile private var idleCheck: Runnable? = null

        /** Glitch's visit when he is here (in this widget), or null. */
        fun guest(context: Context): BottleGuest.Visit? {
            if (!Visits.at(context, Visits.BOTTLE, BottleWidget::class.java)) return null
            return Bottle.visit(context, Visits.sinceMs(context))
        }

        /**
         * A throw is counted (both variants, at the moment it leaves the hand): the streak, the misses that call Glitch
         * (once it has landed and settled, so the new document does not cut its fall), and his visit.
         */
        private fun counted(context: Context, outcome: BottlePhysics.Outcome, forced: Boolean, launch: Long, flight: Float, egg: Boolean) {
            val app = context.applicationContext
            Bottle.record(context, outcome)
            val land = launch + (flight * 1000).toLong()
            if (Bottle.miss(context, outcome)) {
                val wait = land + (BottlePhysics.SETTLE_FAIL * 1000).toLong() + 200L - System.currentTimeMillis()
                main.postDelayed({ Visits.want(app, Visits.BOTTLE) }, max(0L, wait))
            }
            val v = guest(context) ?: return
            val next = v.thrown(launch, flight, forced, egg)
            Bottle.saveVisit(context, next)
            Log.i(TAG, "glitch: throw ${if (forced) "stood by him" else "of your own"}, helped ${next.helped}, out ${next.out}")
            if (next.out != 0L && v.out == 0L) {
                // his last throw: he cheers, climbs out and flies home (the document plays it by itself, the classic thread draws it)
                Visits.comeHomeLater(app, next.out + (BottleGuest.EXIT * 1000).toLong() + 400L - System.currentTimeMillis(), Visits.BOTTLE)
            } else watch(app)
        }

        /** A minute without a throw: he climbs out himself (the document by its own clock; the app sends him home after). */
        private fun watch(context: Context) {
            val app = context.applicationContext
            idleCheck?.let(main::removeCallbacks)
            val v = guest(app) ?: return
            if (v.out != 0L) return
            val check = object : Runnable {
                override fun run() {
                    val now = guest(app) ?: return
                    if (now.since != v.since || now.out != 0L) return
                    val end = now.idleEnd()
                    if (System.currentTimeMillis() < end - 50L) { main.postDelayed(this, end - System.currentTimeMillis()); return }
                    Bottle.saveVisit(app, now.copy(out = end))
                    Log.i(TAG, "glitch: a minute without a throw, he climbs out")
                    Visits.comeHomeLater(app, end + (BottleGuest.EXIT * 1000).toLong() + 400L - System.currentTimeMillis(), Visits.BOTTLE)
                    if (!remote(app)) playGuest(app)
                }
            }
            idleCheck = check
            main.postDelayed(check, max(0L, v.idleEnd() - System.currentTimeMillis()))
        }

        /** Classic: frames while he arrives or leaves (no throw in the air). */
        private fun playGuest(context: Context) {
            val mine = generation.incrementAndGet()
            thread(name = "bottle-guest") {
                while (generation.get() == mine) {
                    val v = guest(context) ?: break
                    val now = System.currentTimeMillis()
                    push(context, idlePicture(context, v.frame(now)))
                    if (!v.moving(now)) break
                    Thread.sleep(FRAME_MS)
                }
                if (generation.get() == mine) pushIdle(context)
            }
        }

        private fun remote(context: Context) = WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36

        private fun settleOf(o: BottlePhysics.Outcome) = when (o) {
            BottlePhysics.Outcome.STAND -> BottlePhysics.SETTLE_OK
            BottlePhysics.Outcome.CAP -> BottlePhysics.SETTLE_CAP
            BottlePhysics.Outcome.FALL -> BottlePhysics.SETTLE_FAIL
        }

        fun refresh(context: Context) {
            val visit = guest(context)
            if (visit != null) watch(context)
            if (remote(context)) {
                try {
                    val bytes = BottleScene.document(
                        WidgetEngine.profile(), Bottle.mode(context), Bottle.level(context), Bottle.haptics(context), homeScreen = true,
                        guest = visit?.spec(System.currentTimeMillis()), streak = Bottle.streak(context), best = Bottle.best(context),
                    )
                    val views = RemoteViews(context.packageName, R.layout.widget_gesture)
                    views.removeAllViews(R.id.gesture_content)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    // The throw lands here (see TapHapticService): the app plays the landing.
                    document.setOnClickPendingIntent(
                        BottleScene.THROW_ACTION,
                        PendingIntent.getForegroundService(
                            context, 90,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_BOTTLE),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        ),
                    )
                    views.addView(R.id.gesture_content, document)
                    AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            if (visit != null && visit.moving(System.currentTimeMillis())) playGuest(context) else pushIdle(context)
        }

        private fun idlePicture(context: Context, frame: BottleGuest.Frame?) =
            BottleScene.render(BITMAP, 0f, 0f, Bottle.streak(context), Bottle.best(context), "", 0, meterAt(SystemClock.elapsedRealtime()), Bottle.level(context), frame)

        private fun pushIdle(context: Context) = push(context, idlePicture(context, guest(context)?.frame(System.currentTimeMillis())))

        private fun push(context: Context, bitmap: android.graphics.Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, bitmap)
            views.setOnClickPendingIntent(
                R.id.image,
                PendingIntent.getBroadcast(
                    context, 0, Intent(context, BottleWidget::class.java).setAction(ACTION_TAP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        /** Height above the table and angle of a throw [t] seconds after it left the hand ([outcome]: Glitch may have stood it). */
        fun pose(th: BottlePhysics.Throw, t: Float, outcome: BottlePhysics.Outcome = th.outcome): Pair<Float, Float> {
            if (t < th.flight) {
                val lift = th.up * t - BottlePhysics.G / 2f * t * t
                return lift to th.spin / BottlePhysics.DAMP * (1f - exp(-BottlePhysics.DAMP * t))
            }
            val tau = t - th.flight
            val a = BottlePhysics.wrap(th.landAngle)
            val wob = exp(-6f * tau) * kotlin.math.cos(18f * tau)
            val dir = if (a >= 0f) 1f else -1f
            return when (outcome) {
                BottlePhysics.Outcome.STAND -> 0f to a * wob
                BottlePhysics.Outcome.CAP -> 0f to dir * 180f + (a - dir * 180f) * wob
                BottlePhysics.Outcome.FALL -> {
                    val k = (tau / 0.32f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
                    -7f * k to a + (dir * 90f - a) * k
                }
            }
        }

        private fun words(o: BottlePhysics.Outcome) = when (o) {
            BottlePhysics.Outcome.STAND -> "СТОИТ!" to BottleScene.VERDICT_STAND
            BottlePhysics.Outcome.CAP -> "НА КРЫШКУ!" to BottleScene.VERDICT_CAP
            BottlePhysics.Outcome.FALL -> "МИМО" to BottleScene.VERDICT_FALL
        }

        /**
         * The home-screen document says a bottle was thrown ([up], [spin]) [age] seconds ago (negative:
         * it is about to be). Counts it, plays the landing at the moment it lands, and the egg's rumble
         * on every seventh in a row. An up speed of 0: the touch threw nothing (no flick, the bottle
         * busy, Glitch getting in or out). A spin with [BottleGuest.FORCED] on top: Glitch stood it.
         */
        fun thrown(context: Context, up: Float, spin: Float, age: Float) {
            Visits.touch(context, Visits.BOTTLE)
            if (up < BottlePhysics.MIN_UP - 1f) return
            val forced = spin >= BottleGuest.FORCED * 0.5f
            val th = BottlePhysics.Throw(up, if (forced) spin - BottleGuest.FORCED else spin, Bottle.level(context))
            val outcome = if (forced) BottlePhysics.Outcome.STAND else th.outcome
            val before = Bottle.streak(context)
            val every = BottleScene.EGG_EVERY.toInt()
            val after = Bottle.next(before, outcome)
            val tenth = after / every > before / every
            counted(context, outcome, forced, System.currentTimeMillis() - (age * 1000).toLong(), th.flight, tenth)
            if (Bottle.haptics(context)) land(context, th, outcome, age, tenth)
        }

        /** One waveform: silence until the landing, then the landing's own feel (and the egg after it). */
        private fun land(context: Context, th: BottlePhysics.Throw, outcome: BottlePhysics.Outcome, age: Float, egg: Boolean = false) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val delay = max(0L, ((th.flight - age) * 1000).toLong())
            val timings = ArrayList<Long>()
            val strengths = ArrayList<Int>()
            fun add(ms: Long, amp: Int) { timings += ms; strengths += amp }
            add(delay, 0)
            when (outcome) {
                // A full, dull thud and a soft after-knock as it settles.
                BottlePhysics.Outcome.STAND -> { add(28, 210); add(70, 0); add(14, 90) }
                // A sharp knock and a little ring.
                BottlePhysics.Outcome.CAP -> { add(10, 255); add(40, 0); add(8, 160); add(50, 0); add(6, 90) }
                // A thud, then the slap of it falling on its side.
                BottlePhysics.Outcome.FALL -> { add(22, 170); add(250, 0); add(36, 230); add(60, 0); add(12, 80) }
            }
            if (egg) {
                // The egg starts at the landing: a fizzing shake, the pop of the cap, then a wet slap
                // for each gob that hits the glass.
                var clock = 0f
                fun at(t: Float, ms: Long, amp: Int) {
                    val gap = ((t - clock) * 1000).toLong()
                    if (gap > 0) add(gap, 0)
                    add(ms, amp)
                    clock = t + ms / 1000f
                }
                var t = 0f
                while (t < Geyser.POP - 0.06f) { at(t, 18, 60 + (t / Geyser.POP * 100).toInt()); t += 0.06f }
                at(Geyser.POP, 22, 255)
                for (hit in Geyser.impacts.sorted()) if (hit > clock + 0.02f) at(hit, 14, 170)
            }
            vibrator.cancel()
            vibrator.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), strengths.toIntArray(), -1))
        }
    }
}

/**
 * What the bottle flip remembers: settings; the streak (every throw, both variants: a new document starts from it);
 * the misses in a row that call Glitch; and his visit.
 */
object Bottle {
    private const val PREFS = "bottle"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun mode(context: Context) = prefs(context).getInt("mode", BottleScene.FLICK).coerceIn(0, BottleScene.MODES.lastIndex)
    fun setMode(context: Context, value: Int) = prefs(context).edit().putInt("mode", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun level(context: Context): BottlePhysics.Level =
        BottlePhysics.Level.entries[prefs(context).getInt("level", BottlePhysics.Level.NORMAL.ordinal).coerceIn(0, BottlePhysics.Level.entries.lastIndex)]
    fun setLevel(context: Context, value: Int) = prefs(context).edit().putInt("level", value).apply()
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    fun streak(context: Context) = prefs(context).getInt("streak", 0)
    fun best(context: Context) = prefs(context).getInt("best", 0)
    /** The streak after one more throw. */
    fun next(streak: Int, outcome: BottlePhysics.Outcome) = when (outcome) {
        BottlePhysics.Outcome.STAND -> streak + 1
        BottlePhysics.Outcome.CAP -> streak + 3
        BottlePhysics.Outcome.FALL -> 0
    }
    fun record(context: Context, outcome: BottlePhysics.Outcome) {
        val streak = next(streak(context), outcome)
        prefs(context).edit().putInt("streak", streak).putInt("best", maxOf(best(context), streak)).apply()
    }

    /** Counts a miss (or ends a run of them); true when this one is the third in a row: time to call Glitch. */
    fun miss(context: Context, outcome: BottlePhysics.Outcome): Boolean {
        val (keep, call) = BottleGuest.Rules.miss(prefs(context).getInt("misses", 0), outcome)
        prefs(context).edit().putInt("misses", keep).apply()
        return call
    }

    /** Glitch's visit that began at [since] (Visits.sinceMs); a new visit starts with nothing done. */
    fun visit(context: Context, since: Long): BottleGuest.Visit {
        val p = prefs(context)
        if (p.getLong("g_since", -1L) != since) return BottleGuest.Visit(since).also { saveVisit(context, it) }
        return BottleGuest.Visit(since, p.getInt("g_helped", 0), p.getLong("g_last", 0L), p.getLong("g_out", 0L))
    }
    fun saveVisit(context: Context, v: BottleGuest.Visit) = prefs(context).edit()
        .putLong("g_since", v.since).putInt("g_helped", v.helped).putLong("g_last", v.last).putLong("g_out", v.out).apply()
}
