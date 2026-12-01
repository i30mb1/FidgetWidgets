package n7.fidgetwidgets.liquid

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.sand.SandScene
import kotlin.math.roundToInt

/**
 * The "Water and sand" widget, 2×2 by default; [LiquidWideWidget] is its 4×2 size. What is
 * inside (water or sand) is one setting for all copies.
 *
 * Water on Android 16+ is a document the launcher plays by itself. Sand everywhere, and water
 * on older phones, are drawn by [LiquidService]: grains need memory a document cannot hold. Every copy on the home screen gets as many dot columns as its own shape allows.
 */
open class LiquidWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    override fun onDisabled(context: Context) {
        if (!LiquidService.needed(context)) context.stopService(Intent(context, LiquidService::class.java))
    }

    /** One copy on the home screen: its shape (width / height) and what it is filled with. */
    class Copy(val id: Int, val aspect: Float, val sand: Boolean, val cols: Int, val provider: Class<*> = LiquidWidget::class.java) {
        val frameWidth get() = (FRAME_HEIGHT * aspect).roundToInt()
    }

    private class Kind(val provider: Class<*>, val aspect: Float)

    companion object {
        private const val TAG = "LiquidWidget"
        const val IDLE_LABEL = "НАЖМИ — ОЖИВЁТ"
        const val ASPECT_SQUARE = 1f
        const val ASPECT_WIDE = 544f / 260f
        const val FRAME_HEIGHT = 300

        private val kinds = listOf(
            Kind(LiquidWidget::class.java, ASPECT_SQUARE),
            Kind(LiquidWideWidget::class.java, ASPECT_WIDE),
        )

        fun copies(context: Context): List<Copy> {
            val manager = AppWidgetManager.getInstance(context)
            val sand = MatterSettings.isSand(context)
            val style = MatterStyle.load(context)
            return kinds.flatMap { kind ->
                manager.getAppWidgetIds(ComponentName(context, kind.provider)).map { id ->
                    val options = manager.getAppWidgetOptions(id)
                    // Portrait size of the cell area the launcher gave this copy.
                    val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                    (if (w > 0 && h > 0) w.toFloat() / h else kind.aspect).let { aspect -> Copy(id, aspect, sand, style.columns(aspect), kind.provider) }
                }
            }
        }

        /**
         * True when the launcher plays this copy by itself and the service must leave it alone. Never for now: water is
         * moved by tilt, and on the home screen the launcher's player does not pass the tilt on (the water stood still,
         * the owner, 30.11.2026; docs/remote-compose-state.md, «Датчики»). The service draws both fillings until it does.
         */
        @Suppress("UNUSED_PARAMETER")
        fun playsItself(context: Context, copy: Copy) = false

        /**
         * Re-delivers every copy: a document where the launcher can play it, a still frame elsewhere.
         * With [start], also wakes the service for the copies it draws; Android allows that only
         * while the app is on screen, so from the background the copy waits for a tap.
         */
        fun refresh(context: Context, start: Boolean = true) {
            val manager = AppWidgetManager.getInstance(context)
            val all = copies(context)
            if (!LiquidService.needed(context)) context.stopService(Intent(context, LiquidService::class.java))
            else if (all.any { !playsItself(context, it) }) if (start && !LiquidService.running) {
                try {
                    context.startForegroundService(Intent(context, LiquidService::class.java))
                } catch (t: Exception) {
                    Log.i(TAG, "service not started from here: ${t.javaClass.simpleName}")
                }
            }
            for (copy in all) {
                if (playsItself(context, copy)) {
                    try {
                        val bytes = LiquidScene.document(WidgetEngine.profile(), copy.cols, LiquidScene.Look.load(context))
                        manager.updateAppWidget(copy.id, RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build()))
                        continue
                    } catch (t: Throwable) {
                        Log.e(TAG, "remote compose variant failed, showing a still frame", t)
                    }
                }
                if (!LiquidService.running) {
                    val still = if (copy.sand) {
                        SandScene.picture(copy.frameWidth, FRAME_HEIGHT, copy.cols, SandScene.Look.load(context), IDLE_LABEL)
                    } else {
                        LiquidScene.picture(copy.frameWidth, FRAME_HEIGHT, copy.cols, LiquidScene.Look.load(context), IDLE_LABEL)
                    }
                    push(context, copy, still)
                }
            }
        }

        /** Shows [bitmap] in one copy; a tap on it starts or stops the service. */
        fun push(context: Context, copy: Copy, bitmap: Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, bitmap)
            views.setOnClickPendingIntent(
                R.id.image,
                PendingIntent.getForegroundService(
                    context, 0,
                    Intent(context, LiquidService::class.java).setAction(LiquidService.ACTION_TOGGLE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(copy.id, views)
        }
    }
}

/** The same widget offered to the launcher as 4×2. */
class LiquidWideWidget : LiquidWidget()
