package n7.fidgetwidgets.bottle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.exp
import kotlin.math.max

/**
 * Bottle flip, 2×2.
 * Android 16+: a document that takes the throw and plays the flight and landing by itself; when
 * the finger lets go it tells the app the throw, and the app plays the landing's haptics.
 * Older phones: a tap throws (strength from the running meter) and the app draws the frames.
 */
class BottleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAP) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) return
        val now = SystemClock.elapsedRealtime()
        if (now < busyUntil) return
        val strength = 30f + meterAt(now) * 390f
        val throwing = BottlePhysics.flick(strength, 0f, Bottle.level(context))
        busyUntil = now + ((throwing.flight + throwing.settle) * 1000).toLong()
        if (Bottle.haptics(context)) land(context, throwing, 0f)
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "bottle") {
            try {
                val start = SystemClock.elapsedRealtime()
                while (generation.get() == mine) {
                    val t = (SystemClock.elapsedRealtime() - start) / 1000f
                    val (lift, angle) = pose(throwing, t)
                    val landed = t >= throwing.flight
                    val verdict = if (landed && t < throwing.flight + 1.1f) words(throwing.outcome) else ("" to 0)
                    if (landed && t - 0.034f < throwing.flight) Bottle.record(context, throwing.outcome)
                    push(context, BottleScene.render(BITMAP, lift, angle, Bottle.streak(context), Bottle.best(context), verdict.first, verdict.second, null, throwing.level))
                    if (t > throwing.flight + throwing.settle) break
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

        fun refresh(context: Context) {
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = BottleScene.document(
                        WidgetEngine.profile(), Bottle.mode(context), Bottle.level(context), Bottle.haptics(context), homeScreen = true,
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
            pushIdle(context)
        }

        private fun pushIdle(context: Context) =
            push(context, BottleScene.render(BITMAP, 0f, 0f, Bottle.streak(context), Bottle.best(context), "", 0, meterAt(SystemClock.elapsedRealtime()), Bottle.level(context)))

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

        /** Height above the table and angle of a throw [t] seconds after it left the hand. */
        fun pose(th: BottlePhysics.Throw, t: Float): Pair<Float, Float> {
            if (t < th.flight) {
                val lift = th.up * t - BottlePhysics.G / 2f * t * t
                return lift to th.spin / BottlePhysics.DAMP * (1f - exp(-BottlePhysics.DAMP * t))
            }
            val tau = t - th.flight
            val a = BottlePhysics.wrap(th.landAngle)
            val wob = exp(-6f * tau) * kotlin.math.cos(18f * tau)
            val dir = if (a >= 0f) 1f else -1f
            return when (th.outcome) {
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
         * it is about to be). Plays the landing at the moment it lands, and the egg's rumble on
         * every seventh in a row.
         */
        fun thrown(context: Context, up: Float, spin: Float, age: Float) {
            if (up < BottlePhysics.MIN_UP - 1f || !Bottle.haptics(context)) return
            val th = BottlePhysics.Throw(up, spin, Bottle.level(context))
            val before = Bottle.streak(context)
            Bottle.record(context, th.outcome)
            val every = BottleScene.EGG_EVERY.toInt()
            val tenth = Bottle.streak(context) / every > before / every
            land(context, th, age, tenth)
        }

        /** One waveform: silence until the landing, then the landing's own feel (and the egg after it). */
        private fun land(context: Context, th: BottlePhysics.Throw, age: Float, egg: Boolean = false) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val delay = max(0L, ((th.flight - age) * 1000).toLong())
            val timings = ArrayList<Long>()
            val strengths = ArrayList<Int>()
            fun add(ms: Long, amp: Int) { timings += ms; strengths += amp }
            add(delay, 0)
            when (th.outcome) {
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

/** What the bottle flip remembers: settings and, for the haptics and the classic variant, the streak. */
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
    fun record(context: Context, outcome: BottlePhysics.Outcome) {
        val streak = when (outcome) {
            BottlePhysics.Outcome.STAND -> streak(context) + 1
            BottlePhysics.Outcome.CAP -> streak(context) + 3
            BottlePhysics.Outcome.FALL -> 0
        }
        prefs(context).edit().putInt("streak", streak).putInt("best", maxOf(best(context), streak)).apply()
    }
}
