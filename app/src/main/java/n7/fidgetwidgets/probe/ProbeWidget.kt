package n7.fidgetwidgets.probe

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.WidgetEngine

/** TEMPORARY: puts the corridor speed probe on the home screen, see [ProbeScene]. */
class ProbeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    private fun refresh(context: Context) {
        val component = ComponentName(context, ProbeWidget::class.java)
        if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
            try {
                val bytes = ProbeScene.document(WidgetEngine.profile())
                val views = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                AppWidgetManager.getInstance(context).updateAppWidget(component, views)
                return
            } catch (t: Throwable) {
                Log.e("ProbeWidget", "probe document failed", t)
            }
        }
        val views = RemoteViews(context.packageName, R.layout.widget_classic)
        views.setImageViewBitmap(R.id.image, ProbeScene.picture(480))
        AppWidgetManager.getInstance(context).updateAppWidget(component, views)
    }
}
