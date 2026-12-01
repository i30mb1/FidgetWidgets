package n7.fidgetwidgets.lab

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.WidgetEngine

/** DEBUG ONLY: the engine lab widget, see [LabScene]. */
class LabWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        LabCommand.full(context, 1f)
}

/**
 * adb shell am broadcast -n n7.fidgetwidgets/.lab.LabCommand --es cmd pin
 *   cmd = pin | full | update | partial, --ef value 42, --ez nested true (inside widget_gesture)
 */
class LabCommand : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val value = intent.getFloatExtra("value", 1f)
        nested = intent.getBooleanExtra("nested", nested)
        try {
            when (intent.getStringExtra("cmd")) {
                // --es provider n7.fidgetwidgets.lab.e.FogWidget pins any widget of this app (the app must be on screen)
                // --es entry <catalog id>: the same request as the widget page's «Добавить на экран», with its picture
                "pin" -> if (intent.hasExtra("entry")) n7.fidgetwidgets.Catalog.entries.first { it.id == intent.getStringExtra("entry") }
                    .let { e -> n7.fidgetwidgets.PickerPictures.pin(context, e, e.sizes[intent.getIntExtra("size", 0)]) }
                else AppWidgetManager.getInstance(context).requestPinAppWidget(
                    ComponentName(context.packageName, intent.getStringExtra("provider") ?: LabWidget::class.java.name), null, null,
                )
                "full" -> full(context, value)
                // -Plab only: «Одуванчик» hears a blow of strength --ef value (0..100), without the microphone
                "blow" -> Class.forName("n7.fidgetwidgets.lab.c.Dandelions").let { c ->
                    c.getMethod("blown", Context::class.java, Float::class.javaPrimitiveType).invoke(c.getField("INSTANCE").get(null), context, value)
                }
                "update" -> send(context, LabScene.update(WidgetEngine.profile(), value), partial = false)
                "partial" -> send(context, LabScene.update(WidgetEngine.profile(), value), partial = true)
            }
            Log.i(TAG, "done ${intent.getStringExtra("cmd")} value=$value nested=$nested id=${LabScene.lastValueId}")
        } catch (t: Throwable) {
            Log.e(TAG, "failed", t)
        }
    }

    companion object {
        const val TAG = "LabWidget"
        var nested = false

        fun full(context: Context, value: Float) =
            send(context, LabScene.document(WidgetEngine.profile(), value), partial = false)

        private fun send(context: Context, bytes: ByteArray, partial: Boolean) {
            val doc = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
            val views = if (nested) {
                // A stable child: on reapply the launcher may keep the same player and hand it
                // the new document instead of building a fresh one.
                RemoteViews(context.packageName, R.layout.widget_gesture).apply {
                    addStableView(R.id.gesture_content, doc, 1)
                }
            } else doc
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, LabWidget::class.java))
            Log.i(TAG, "send ${bytes.size} bytes partial=$partial to ${ids.toList()}")
            if (partial) manager.partiallyUpdateAppWidget(ids, views) else manager.updateAppWidget(ids, views)
        }
    }
}
