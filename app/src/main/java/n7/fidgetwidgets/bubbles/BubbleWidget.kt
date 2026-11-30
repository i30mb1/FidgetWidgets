package n7.fidgetwidgets.bubbles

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
 * Bubble wrap, 4×2.
 * Android 16+: a document that pops under the finger and grows back by itself; the app is not
 * involved.
 * Older: every bubble is a tap target; a tap marks it popped, and the app pushes frames while
 * anything is moving.
 */
class BubbleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_POP) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) return
        val index = intent.getIntExtra(EXTRA_INDEX, -1)
        val size = Bubbles.pop(context, index)
        if (size > 0f && Bubbles.haptics(context)) click(context, Bubbles.all[index])
        // Draw until every bubble is at rest. A newer tap takes over from this loop.
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "bubbles") {
            try {
                var before = Bubbles.ages(context)
                while (generation.get() == mine) {
                    val ages = Bubbles.ages(context)
                    pushBitmap(context, ages)
                    // A bubble that has just finished growing back: a whisper of a tick.
                    val grown = Bubbles.REGROW + Bubbles.GROW
                    if (Bubbles.haptics(context) && ages.indices.any { before[it] < grown && ages[it] >= grown }) whisper(context)
                    before = ages
                    if (ages.none { it < Bubbles.REGROW + Bubbles.GROW }) break
                    // Between the pop and the regrowth nothing changes: sleep through it.
                    val wait = if (ages.any { Bubbles.moving(it) }) FRAME_MS
                    else ages.filter { it < Bubbles.REGROW }.minOf { ((Bubbles.REGROW - it) * 1000).toLong() }.coerceAtLeast(FRAME_MS)
                    Thread.sleep(wait)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BubbleWidget"
        const val ACTION_POP = "n7.fidgetwidgets.bubbles.POP"
        private const val EXTRA_INDEX = "index"
        private const val FRAME_MS = 33L
        private const val BITMAP_W = 816
        private const val BITMAP_H = 390
        private val generation = AtomicInteger()

        private val CELLS = intArrayOf(
            R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6, R.id.b7,
            R.id.b8, R.id.b9, R.id.b10, R.id.b11, R.id.b12, R.id.b13, R.id.b14, R.id.b15,
            R.id.b16, R.id.b17, R.id.b18, R.id.b19, R.id.b20, R.id.b21, R.id.b22, R.id.b23,
        )

        private fun component(context: Context) = ComponentName(context, BubbleWidget::class.java)

        /** Re-delivers the widget in the variant this phone uses. */
        fun refresh(context: Context) {
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = BubbleScene.document(WidgetEngine.profile(), Bubbles.haptics(context), homeScreen = true)
                    // Wrapped in a layout with an empty list, so the launcher leaves swipes that
                    // start on the widget to the widget.
                    val views = RemoteViews(context.packageName, R.layout.widget_gesture)
                    views.removeAllViews(R.id.gesture_content)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    // The document's touch action lands here; the launcher adds the metadata to the intent.
                    document.setOnClickPendingIntent(
                        BubbleScene.TOUCH_ACTION,
                        PendingIntent.getForegroundService(
                            context, 77,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_BUBBLES),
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
            pushBitmap(context, Bubbles.ages(context))
        }

        private fun pushBitmap(context: Context, ages: FloatArray) {
            val views = RemoteViews(context.packageName, R.layout.widget_bubbles)
            views.setImageViewBitmap(R.id.image, BubbleScene.render(BITMAP_W, BITMAP_H, ages, Bubbles.count(context)))
            CELLS.forEachIndexed { index, cell ->
                views.setOnClickPendingIntent(
                    cell,
                    PendingIntent.getBroadcast(
                        context, index,
                        Intent(context, BubbleWidget::class.java).setAction(ACTION_POP).putExtra(EXTRA_INDEX, index),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        /**
         * The home-screen document says a finger landed at ([x], [y]) pixels. Finds the bubble
         * under it the way the document does, keeps the app's own copy of which bubbles are
         * popped, and clicks for a bubble that pops.
         */
        fun touched(context: Context, x: Float, y: Float) {
            val manager = AppWidgetManager.getInstance(context)
            val id = manager.getAppWidgetIds(component(context)).firstOrNull() ?: return
            val options = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            // the document sits inside the 14dp border of widget_gesture (as for the cracks): without it the click went to the wrong bubble on the right
            val w = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) - 28) * density
            val h = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) - 28) * density
            if (w <= 0f || h <= 0f) return
            val s = minOf(w / BubbleScene.CARD_W, h / BubbleScene.CARD_H)
            val sx = (x - (w - s * BubbleScene.CARD_W) / 2f) / s - BubbleScene.SHEET_X
            val sy = (y - (h - s * BubbleScene.CARD_H) / 2f) / s - BubbleScene.SHEET_Y
            val index = Bubbles.all.indexOfFirst { b -> maxOf(kotlin.math.abs(sx - b.x), kotlin.math.abs(sy - b.y)) <= b.r + 3f }
            Log.i(TAG, "touch at $x,$y in ${w}x$h -> sheet $sx,$sy -> bubble $index")
            if (index < 0) return
            val popped = Bubbles.pop(context, index)
            Log.i(TAG, "bubble $index popped=$popped haptics=${Bubbles.haptics(context)}")
            if (popped > 0f && Bubbles.haptics(context)) click(context, Bubbles.all[index])
        }

        /** A bigger bubble clicks harder; two of one size still feel a little different. */
        private fun click(context: Context, bubble: Bubbles.Bubble) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val (primitive, scale) = when (bubble.size) {
                0 -> if (bubble.variant == 0) LOW_TICK to 0.6f else TICK to 0.35f
                1 -> if (bubble.variant == 0) TICK to 0.7f else CLICK to 0.3f
                else -> if (bubble.variant == 0) CLICK to 0.5f else CLICK to 0.7f
            }
            val played = play(vibrator, primitive, scale)
            Log.i(TAG, "click primitive=$primitive scale=$scale played=$played")
            if (!played) {
                val (ms, strength) = when (bubble.size) {
                    0 -> 6L to 70
                    1 -> 9L to 120
                    else -> 13L to 190
                }
                vibrator.vibrate(VibrationEffect.createOneShot(ms, strength + bubble.variant * 25))
            }
        }

        private fun whisper(context: Context) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (vibrator.hasVibrator()) play(vibrator, LOW_TICK, 0.25f)
        }

        private val TICK = VibrationEffect.Composition.PRIMITIVE_TICK
        private val CLICK = VibrationEffect.Composition.PRIMITIVE_CLICK
        private val LOW_TICK = if (Build.VERSION.SDK_INT >= 31) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else VibrationEffect.Composition.PRIMITIVE_TICK

        /** Plays one of the phone's finely tuned haptic primitives, if it has them. */
        private fun play(vibrator: Vibrator, primitive: Int, scale: Float): Boolean {
            if (!vibrator.areAllPrimitivesSupported(primitive)) return false
            vibrator.vibrate(VibrationEffect.startComposition().addPrimitive(primitive, scale).compose())
            return true
        }
    }
}
