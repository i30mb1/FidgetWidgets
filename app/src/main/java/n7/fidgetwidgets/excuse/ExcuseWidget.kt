package n7.fidgetwidgets.excuse

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.WidgetEngine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * "Excuse generator" as a dot-matrix board. A tap picks a new phrase.
 * Android 16+: the launcher animates the change itself. Older: the app pushes ~20 frames.
 */
class ExcuseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        show(context, ExcuseState.load(context), animate = false)
        // Alarms do not survive a reboot; the system calls onUpdate after one.
        scheduleAuto(context)
    }

    override fun onDisabled(context: Context) = cancelAuto(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_AUTO) {
            // Nobody is watching: change the phrase without the animation.
            if (ExcuseSettings.auto(context)) show(context, ExcuseState.spin(context), animate = false)
            return
        }
        if (intent.action != ACTION_SPIN) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) {
            show(context, ExcuseState.spin(context), animate = true)
            return
        }
        if (!animating.compareAndSet(false, true)) return
        val state = ExcuseState.spin(context)
        val pending = goAsync()
        thread(name = "excuse-wipe") {
            try {
                val start = SystemClock.uptimeMillis()
                while (true) {
                    val seconds = (SystemClock.uptimeMillis() - start) / 1000f
                    pushBitmap(context, state, seconds)
                    if (seconds >= ExcuseScene.TOTAL_TIME) break
                    Thread.sleep(FRAME_MS)
                }
            } finally {
                animating.set(false)
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ExcuseWidget"
        const val ACTION_SPIN = "n7.fidgetwidgets.excuse.SPIN"
        const val ACTION_AUTO = "n7.fidgetwidgets.excuse.AUTO"
        private const val FRAME_MS = 45L
        private const val BITMAP_W = 1024
        private const val BITMAP_H = 490
        private val animating = AtomicBoolean(false)

        private fun component(context: Context) = ComponentName(context, ExcuseWidget::class.java)

        private fun spinIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ExcuseWidget::class.java).setAction(ACTION_SPIN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun autoIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, ExcuseWidget::class.java).setAction(ACTION_AUTO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Turns the hourly new excuse on or off to match the setting. Does not wake the phone. */
        fun scheduleAuto(context: Context) {
            val placed = AppWidgetManager.getInstance(context).getAppWidgetIds(component(context)).isNotEmpty()
            if (!ExcuseSettings.auto(context) || !placed) return cancelAuto(context)
            context.getSystemService(AlarmManager::class.java).setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_HOUR,
                AlarmManager.INTERVAL_HOUR,
                autoIntent(context),
            )
        }

        private fun cancelAuto(context: Context) =
            context.getSystemService(AlarmManager::class.java).cancel(autoIntent(context))

        /** Re-delivers the widget in the variant this phone uses. */
        fun refresh(context: Context) = show(context, ExcuseState.load(context), animate = false)

        private fun show(context: Context, state: ExcuseState, animate: Boolean) {
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = ExcuseScene.document(WidgetEngine.profile(), state, animate)
                    val views = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    views.setOnClickPendingIntent(ExcuseScene.CLICK_ID, spinIntent(context))
                    AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            pushBitmap(context, state, ExcuseScene.TOTAL_TIME)
        }

        private fun pushBitmap(context: Context, state: ExcuseState, seconds: Float) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, ExcuseScene.render(BITMAP_W, BITMAP_H, state, seconds))
            views.setOnClickPendingIntent(R.id.image, spinIntent(context))
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }
    }
}
