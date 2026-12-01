package n7.fidgetwidgets.sick

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.liquid.LiquidService

/**
 * "Seasick", 2×2. It needs the accelerometer and memory between frames, so on every phone it is
 * drawn by [LiquidService]. A tap gives the face a shake (and wakes the service if it slept).
 */
class SickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    /** Taken off the home screen: its place, for throwing up over the whole screen, is forgotten. */
    override fun onDeleted(context: Context, ids: IntArray) { for (id in ids) n7.fidgetwidgets.engine.WidgetSpot.forget(context, "sick$id") }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) =
        n7.fidgetwidgets.engine.WidgetSpot.forget(context, "sick$id")

    override fun onDisabled(context: Context) {
        if (!LiquidService.needed(context)) context.stopService(Intent(context, LiquidService::class.java))
    }

    companion object {
        private const val TAG = "SickWidget"
        const val FRAME = 300

        fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, SickWidget::class.java))

        /** Shows a resting face in every copy and, when allowed, wakes the service that animates them. */
        fun refresh(context: Context, start: Boolean = true) {
            val ids = ids(context)
            if (ids.isEmpty()) return
            if (start && !LiquidService.running) {
                try {
                    context.startForegroundService(Intent(context, LiquidService::class.java))
                } catch (t: Exception) {
                    Log.i(TAG, "service not started from here: ${t.javaClass.simpleName}")
                }
            }
            val still = SickScene().render(FRAME, Seasick(Seasick.hero(context)))
            for (id in ids) push(context, id, still)
        }

        fun push(context: Context, id: Int, bitmap: Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, bitmap)
            views.setOnClickPendingIntent(
                R.id.image,
                PendingIntent.getForegroundService(
                    context, 1000 + id,
                    Intent(context, LiquidService::class.java)
                        .setAction(LiquidService.ACTION_POKE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                    // mutable: only then does the home screen's fill-in reach us, with where the widget sits (ScreenFx); the intent is explicit
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(id, views)
        }
    }
}
