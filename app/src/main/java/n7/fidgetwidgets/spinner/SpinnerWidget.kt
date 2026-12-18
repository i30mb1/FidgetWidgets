package n7.fidgetwidgets.spinner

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
import n7.fidgetwidgets.engine.DocClock
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.Visits
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Fidget spinner.
 * Android 16+: a document the finger turns directly; the launcher does the coasting and the
 * haptic ticks, the app is not involved.
 * Older: widgets only report taps, so a tap adds speed and the app pushes frames and plays the
 * ticks until the spinner stops.
 * Glitch rides it when it is bored ([SpinnerRide]): the document plays the whole ride itself; the app only follows it
 * by the touches it hears of (to know when he leaves) and sends him home.
 */
class SpinnerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context, force = true)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SPIN) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) return
        Visits.touch(context, Visits.SPINNER)
        guest(context)?.let { return classicTap(context, it) }
        val motion = kick(context)
        // Draw the spin frame by frame. A newer tap takes over from this loop.
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "spinner") {
            try {
                while (generation.get() == mine) {
                    val age = motion.age()
                    pushBitmap(context, motion.angleAt(age))
                    if (age >= motion.duration) break
                    Thread.sleep(FRAME_MS)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SpinnerWidget"
        const val ACTION_SPIN = "n7.fidgetwidgets.spinner.SPIN"
        private const val FRAME_MS = 33L
        /** The classic picture of the ride: a minute long, so fewer frames than a spin. */
        private const val RIDE_FRAME_MS = 50L
        private const val BITMAP = 420
        private const val TICK_MS = 9L
        private val generation = AtomicInteger()
        private val handler = Handler(Looper.getMainLooper())
        private val LEAVE = Any()
        /** The settings of the last ride document sent, while it may still stand on the home screen (null: none). */
        @Volatile private var rideDoc: String? = null
        /** When (wall-clock ms) Glitch's part in that document is over: blown out of it, or climbed off and gone. */
        @Volatile private var rideEnds = Long.MAX_VALUE
        @Volatile private var rideLoop = false

        private fun component(context: Context) = ComponentName(context, SpinnerWidget::class.java)

        /** Classic variant's tap: speeds the spinner up and plays its ticks. */
        fun kick(context: Context): Spinner.Motion {
            val motion = Spinner.kick(context)
            if (Spinner.haptics(context)) tick(context, motion)
            return motion
        }

        // ---------------------------------------------------------------- Glitch's ride

        /** Seconds into Glitch's ride, or null when he is not on this spinner (or was blown off it already). */
        private fun guest(context: Context): Float? {
            if (!Visits.at(context, Visits.SPINNER, SpinnerWidget::class.java)) return null
            val since = Visits.sinceMs(context)
            if (Spinner.flungAt(context, since) > 0f) return null
            return ((System.currentTimeMillis() - Visits.startMs(context)) / 1000f).coerceAtLeast(0f)
        }

        private fun leaveAt(context: Context) = SpinnerRide.leaveAt(Spinner.touchedAt(context, Visits.sinceMs(context)))

        /**
         * He goes home when the document has him climb off ([SpinnerRide.IDLE] after the last touch): looked at again
         * then, as a touch meanwhile keeps him longer. Returns false when he is already gone home.
         */
        private fun plan(context: Context, gt: Float): Boolean {
            val app = context.applicationContext
            val leave = leaveAt(context)
            val end = leave + SpinnerRide.LEAVE_LEN
            rideEnds = Visits.startMs(context) + (end * 1000).toLong()
            handler.removeCallbacksAndMessages(LEAVE)
            if (Visits.waiting(context)) return true        // nobody has seen him yet: the alarm sends him home when it is time
            when {
                gt >= end -> { Visits.comeHome(context); return false }
                gt >= leave -> Visits.comeHomeLater(context, ((end - gt) * 1000).toLong() + 300L, Visits.SPINNER)
                else -> handler.postAtTime({ guest(app)?.let { plan(app, it) } }, LEAVE, SystemClock.uptimeMillis() + ((leave - gt) * 1000).toLong() + 50L)
            }
            return true
        }

        /** A fast spin blew him off at [gt]: home once he is out of the widget. */
        private fun fling(context: Context, gt: Float, seat: Float, dir: Float) {
            Spinner.setFlung(context, Visits.sinceMs(context), gt, seat, dir)
            handler.removeCallbacksAndMessages(LEAVE)
            rideEnds = System.currentTimeMillis() + (SpinnerRide.FLY_LEN * 1000).toLong()
            Log.i(TAG, "Glitch blown off at $gt s")
            Visits.comeHomeLater(context, (SpinnerRide.FLY_LEN * 1000).toLong() + 200L, Visits.SPINNER)
        }

        /** Any touch of the spinner: noted for his visits; while he rides, he stays [SpinnerRide.IDLE] longer. */
        private fun touched(context: Context) {
            Visits.touch(context, Visits.SPINNER)
            val gt = guest(context) ?: return
            if (!SpinnerRide.riding(gt, leaveAt(context), 0f)) return
            Spinner.setTouchedAt(context, Visits.sinceMs(context), gt)
            plan(context, gt)
        }

        /** Where the classic ride has the spinner at [gt] of the visit that began at [start] (elapsed ms): angle, speed. */
        private fun classicSpin(context: Context, start: Long, gt: Float, leave: Float): Pair<Float, Float> {
            val m = Spinner.motion(context)
            // a tap during the visit took over from the ride
            if (m.startedAt >= start) return m.angleAt(m.age()) to m.speedAt(m.age())
            val base = m.angleAt(m.duration)
            return base + SpinnerRide.rideAngle(gt, leave) to SpinnerRide.rideSpeed(gt, leave)
        }

        /** The classic variant's ride: the app turns the spinner and draws him, frame by frame, until he is gone. */
        private fun classicRide(context: Context, gt0: Float) {
            val app = context.applicationContext
            val mine = generation.incrementAndGet()
            val start = SystemClock.elapsedRealtime() - (gt0 * 1000).toLong()
            val since = Visits.sinceMs(context)
            val blades = Spinner.blades(context)
            val m0 = Spinner.motion(app)
            val add = SpinnerRide.seatAdd(if (m0.startedAt >= start) 0f else m0.angleAt(m0.duration), blades)
            rideLoop = true
            thread(name = "spinner-ride") {
                try {
                    while (generation.get() == mine) {
                        val gt = (SystemClock.elapsedRealtime() - start) / 1000f
                        val leave = SpinnerRide.leaveAt(Spinner.touchedAt(app, since))
                        val (angle, speed) = classicSpin(app, start, gt, leave)
                        var flungAt = Spinner.flungAt(app, since)
                        if (flungAt <= 0f && SpinnerRide.flings(speed, gt, leave, 0f)) { fling(app, gt, angle + add, 1f); flungAt = gt }
                        val pose = SpinnerRide.pose(gt, angle + add, speed, leave, flungAt, Spinner.flingSeat(app, since), Spinner.flingDir(app, since))
                        pushBitmap(app, angle, pose, gt)
                        val kicked = Spinner.motion(app).startedAt >= start
                        if (pose.alpha < 0.01f && gt > SpinnerRide.ARRIVE && (!kicked || speed < Spinner.STOP_SPEED)) {
                            // the spinner stays where the ride left it
                            if (!kicked) Spinner.spin(app, angle, 0f)
                            break
                        }
                        Thread.sleep(RIDE_FRAME_MS)
                    }
                } finally {
                    rideLoop = false
                }
            }
        }

        /** A classic tap during his ride: it kicks the spinner from where the ride has it (fast enough to blow him off). */
        private fun classicTap(context: Context, gt: Float) {
            touched(context)
            val start = SystemClock.elapsedRealtime() - (gt * 1000).toLong()
            val (angle, speed) = classicSpin(context, start, gt, leaveAt(context))
            val motion = Spinner.kickFrom(context, angle, speed)
            if (Spinner.haptics(context)) tick(context, motion)
            if (!rideLoop) classicRide(context, gt)
        }

        // ---------------------------------------------------------------- sending

        /** Re-delivers the widget in the variant this phone uses ([force]: always a new document, as for a new copy). */
        fun refresh(context: Context, force: Boolean = false) {
            val guest = guest(context)
            if (guest != null && !plan(context, guest)) return
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val blades = Spinner.blades(context)
                    val haptics = Spinner.haptics(context)
                    val skin = Spinner.skin(context)
                    val key = "$blades/$haptics/${skin.name}/${DocClock.testHour}"
                    if (!force && guest == null && rideDoc == key && System.currentTimeMillis() >= rideEnds - 300L) {
                        // He has left the ride's document (blown off or climbed off): it stays, as a new one would stop
                        // a coasting spinner dead.
                        rideDoc = null
                        return
                    }
                    val offset = Spinner.rest(context)
                    val ride = guest?.let { SpinnerScene.Guest(it, Spinner.touchedAt(context, Visits.sinceMs(context)), SpinnerRide.seatAdd(offset, blades)) }
                    val bytes = SpinnerScene.document(WidgetEngine.profile(), blades, haptics, homeScreen = true, offset = offset, guest = ride, skin = skin)
                    // Wrapped in a layout with an empty list, so the launcher lets the widget keep
                    // vertical swipes instead of opening the notification shade.
                    val views = RemoteViews(context.packageName, skin.frame)
                    views.removeAllViews(R.id.gesture_content)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    // The document's grab action lands here (see TapHapticService).
                    document.setOnClickPendingIntent(
                        SpinnerScene.RELEASE_ACTION,
                        PendingIntent.getForegroundService(
                            context, 79,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_SPINNER_RELEASE),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        ),
                    )
                    document.setOnClickPendingIntent(
                        SpinnerScene.GRAB_ACTION,
                        PendingIntent.getForegroundService(
                            context, 78,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_SPINNER),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        ),
                    )
                    views.addView(R.id.gesture_content, document)
                    AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
                    rideDoc = if (ride != null) key else null
                    Spinner.setDocOffset(context, offset)
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            if (guest != null) return classicRide(context, guest)
            val motion = Spinner.motion(context)
            pushBitmap(context, motion.angleAt(motion.age()))
        }

        private fun pushBitmap(context: Context, angle: Float, ghost: SpinnerRide.Pose? = null, clock: Float = 0f) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, SpinnerScene.render(BITMAP, angle, Spinner.blades(context), ghost, clock, Spinner.skin(context)))
            views.setOnClickPendingIntent(
                R.id.image,
                PendingIntent.getBroadcast(
                    context, 0,
                    Intent(context, SpinnerWidget::class.java).setAction(ACTION_SPIN),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        /** A finger took hold of the spinner on the home screen: one firm little click. */
        fun grab(context: Context) {
            touched(context)
            if (!Spinner.haptics(context)) return
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            // A finger stops the spinner: the ticks of the last coast stop too.
            vibrator.cancel()
            vibrator.vibrate(VibrationEffect.createOneShot(GRAB_MS, GRAB_STRENGTH))
        }

        /**
         * The finger let go of the home-screen spinner at [speed] degrees a second, standing at
         * [angle]. Plays a tick for every blade that will pass the top while it coasts, worked out
         * with the document's own friction, so the ticks match what is on screen.
         * [flung]: in Glitch's ride, the visit's second the document blew him off (0: not): then he goes home.
         */
        fun released(context: Context, speed: Float, angle: Float, flung: Float = 0f) {
            val gt = guest(context)
            if (gt != null && SpinnerRide.flungOnRelease(flung, speed, gt, leaveAt(context))) fling(context, gt, 0f, if (speed < 0f) -1f else 1f)
            else touched(context)
            Visits.touch(context, Visits.SPINNER)
            // the angle is counted from where the document started; the next document starts where this coast ends
            val a0 = angle + Spinner.docOffset(context)
            Spinner.setRest(context, a0 + SpinnerRide.coast(speed).second)
            if (!Spinner.haptics(context)) return
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val step = 360f / Spinner.blades(context)
            val dt = 1f / 120f
            var v = speed.coerceIn(-SpinnerScene.MAX_SPEED, SpinnerScene.MAX_SPEED)
            var a = a0
            var blade = kotlin.math.floor(a / step)
            var t = 0f
            val times = ArrayList<Float>()
            val speeds = ArrayList<Float>()
            while (kotlin.math.abs(v) > 1f && t < 30f && times.size < 400) {
                // The same coasting as the document: a share of speed lost each frame, plus a little dry friction.
                a += v * dt
                v = v * (1f - SpinnerScene.FRICTION * dt) - (v * 0.05f).coerceIn(-1f, 1f) * dt * SpinnerScene.DRY_FRICTION
                t += dt
                val now = kotlin.math.floor(a / step)
                if (now != blade) {
                    blade = now
                    if (times.isEmpty() || t - times.last() >= 0.03f) {
                        times += t
                        speeds += kotlin.math.abs(v)
                    }
                }
            }
            vibrator.cancel()
            if (times.isEmpty()) return
            val timings = LongArray(times.size * 2)
            val strengths = IntArray(times.size * 2)
            var clock = 0L
            times.forEachIndexed { i, sec ->
                val at = (sec * 1000).toLong()
                timings[i * 2] = (at - clock).coerceAtLeast(0)
                timings[i * 2 + 1] = TICK_MS
                strengths[i * 2 + 1] = (60 + 195 * speeds[i] / SpinnerScene.MAX_SPEED).toInt().coerceIn(40, 255)
                clock = at + TICK_MS
            }
            vibrator.vibrate(VibrationEffect.createWaveform(timings, strengths, -1))
        }

        private const val GRAB_MS = 12L
        private const val GRAB_STRENGTH = 170

        /** One vibration pattern for the whole spin: a short tick for every blade passing the top. */
        private fun tick(context: Context, motion: Spinner.Motion) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val times = Spinner.ticks(motion, Spinner.blades(context))
            if (times.isEmpty()) return
            val timings = LongArray(times.size * 2)
            val strengths = IntArray(times.size * 2)
            var clock = 0L
            times.forEachIndexed { index, seconds ->
                val at = (seconds * 1000).toLong()
                timings[index * 2] = (at - clock).coerceAtLeast(0)
                timings[index * 2 + 1] = TICK_MS
                // Faster spin, stronger tick.
                strengths[index * 2 + 1] = (60 + 195 * motion.speedAt(seconds) / 3600f).toInt().coerceIn(40, 255)
                clock = at + TICK_MS
            }
            vibrator.cancel()
            vibrator.vibrate(VibrationEffect.createWaveform(timings, strengths, -1))
        }
    }
}
