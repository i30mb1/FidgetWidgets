package n7.fidgetwidgets.spinner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Fidget spinner.
 * Android 16+: a document the finger turns directly; the launcher does the coasting and the
 * haptic ticks, the app is not involved.
 * Older: widgets only report taps, so a tap adds speed and the app pushes frames and plays the
 * ticks until the spinner stops.
 */
class SpinnerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SPIN) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) return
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
        private const val BITMAP = 420
        private const val TICK_MS = 9L
        private val generation = AtomicInteger()

        private fun component(context: Context) = ComponentName(context, SpinnerWidget::class.java)

        /** Classic variant's tap: speeds the spinner up and plays its ticks. */
        fun kick(context: Context): Spinner.Motion {
            val motion = Spinner.kick(context)
            if (Spinner.haptics(context)) tick(context, motion)
            return motion
        }

        /** Re-delivers the widget in the variant this phone uses. */
        fun refresh(context: Context) {
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = SpinnerScene.document(WidgetEngine.profile(), Spinner.blades(context), Spinner.haptics(context), homeScreen = true)
                    // Wrapped in a layout with an empty list, so the launcher lets the widget keep
                    // vertical swipes instead of opening the notification shade.
                    val views = RemoteViews(context.packageName, R.layout.widget_gesture)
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
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            val motion = Spinner.motion(context)
            pushBitmap(context, motion.angleAt(motion.age()))
        }

        private fun pushBitmap(context: Context, angle: Float) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, SpinnerScene.render(BITMAP, angle, Spinner.blades(context)))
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
         */
        fun released(context: Context, speed: Float, angle: Float) {
            if (!Spinner.haptics(context)) return
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val step = 360f / Spinner.blades(context)
            val dt = 1f / 120f
            var v = speed.coerceIn(-SpinnerScene.MAX_SPEED, SpinnerScene.MAX_SPEED)
            var a = angle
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
