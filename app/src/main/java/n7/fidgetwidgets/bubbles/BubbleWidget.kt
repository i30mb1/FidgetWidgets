package n7.fidgetwidgets.bubbles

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
import n7.fidgetwidgets.ghost.Visits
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
        Visits.touch(context, Visits.BUBBLES)
        val index = intent.getIntExtra(EXTRA_INDEX, -1)
        val size = Bubbles.pop(context, index)
        if (size > 0f) guestPopped(context, index)
        if (size > 0f && Bubbles.haptics(context)) click(context, Bubbles.all[index])
        animate(context, goAsync())
    }

    companion object {
        private const val TAG = "BubbleWidget"
        const val ACTION_POP = "n7.fidgetwidgets.bubbles.POP"
        private const val EXTRA_INDEX = "index"
        private const val FRAME_MS = 33L
        private const val SIT_FRAME_MS = 66L
        /** How long a tap's broadcast is held open while its frames are drawn. */
        private const val HOLD_MS = 8_000L
        private const val BITMAP_W = 816
        private const val BITMAP_H = 390
        private val generation = AtomicInteger()

        private val CELLS = intArrayOf(
            R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6, R.id.b7,
            R.id.b8, R.id.b9, R.id.b10, R.id.b11, R.id.b12, R.id.b13, R.id.b14, R.id.b15,
            R.id.b16, R.id.b17, R.id.b18, R.id.b19, R.id.b20, R.id.b21, R.id.b22, R.id.b23,
        )

        private fun component(context: Context) = ComponentName(context, BubbleWidget::class.java)

        /** Glitch's visit now on: when it began, his bubble, seconds into it, when he was freed (0 = not yet). */
        private class Guest(val since: Long, val index: Int, val gt: Float, val freed: Float) {
            val over get() = BubbleGuestMotion.over(gt, freed)
        }

        /** The visit, while he is here (in this copy); null when he is not. */
        private fun guest(context: Context): Guest? {
            if (!Visits.at(context, Visits.BUBBLES, BubbleWidget::class.java)) return null
            val since = Visits.sinceMs(context)
            val gt = ((System.currentTimeMillis() - Visits.startMs(context)) / 1000f).coerceAtLeast(0f)
            return Guest(since, BubbleGuest.index(context, since), gt, BubbleGuest.freed(context, since))
        }

        /** A bubble was popped: his frees him (he tumbles out, shakes off and flies home). */
        private fun guestPopped(context: Context, index: Int) {
            val g = guest(context) ?: return
            if (!BubbleGuestMotion.frees(index, g.index, g.gt, g.freed)) return
            Log.i(TAG, "Glitch's bubble $index popped at ${g.gt} s: he leaves")
            BubbleGuest.free(context, g.since, g.gt)
            Visits.comeHomeLater(context, FAREWELL_MS, Visits.BUBBLES)
        }

        /** The farewell: the burst, the tumble, shaking off, out past the edge. */
        private val FAREWELL_MS = (BubbleGuestMotion.LEAVE * 1000).toLong() + 400L

        /** Re-delivers the widget in the variant this phone uses. */
        fun refresh(context: Context) {
            val guest = guest(context)
            if (guest != null && guest.over) return Visits.comeHome(context)    // sends this widget again, without him
            // home once he is past the edge (sooner if his bubble is popped: guestPopped)
            guest?.let { Visits.comeHomeLater(context, (BubbleGuestMotion.left(it.gt, it.freed) * 1000).toLong() + 400L, Visits.BUBBLES) }
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = BubbleScene.document(
                        WidgetEngine.profile(), Bubbles.haptics(context), homeScreen = true,
                        guest = guest?.let { BubbleScene.Guest(it.index, it.gt, it.freed) }, count = Bubbles.count(context),
                    )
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
            // the classic variant plays the visit frame by frame
            if (guest != null) animate(context, null) else pushBitmap(context, Bubbles.ages(context), null)
        }

        /**
         * Classic variant: draws until every bubble is at rest and Glitch's visit is over. A newer tap takes over from
         * this loop. [pending]: the tap's broadcast, let go after a few seconds (a visit runs much longer than a
         * broadcast may stay open).
         */
        private fun animate(context: Context, pending: PendingResult?) {
            val mine = generation.incrementAndGet()
            thread(name = "bubbles") {
                var open = pending
                val start = SystemClock.elapsedRealtime()
                try {
                    var before = Bubbles.ages(context)
                    while (generation.get() == mine) {
                        var g = guest(context)?.takeIf { !it.over }
                        if (g != null && g.freed <= 0f && g.gt >= BubbleGuestMotion.SELF) {
                            // nobody found him: he pops it from inside himself, and it counts
                            Bubbles.pop(context, g.index)
                            BubbleGuest.free(context, g.since, BubbleGuestMotion.SELF)
                            Visits.comeHomeLater(context, FAREWELL_MS, Visits.BUBBLES)
                            g = guest(context)
                        }
                        val ages = Bubbles.ages(context)
                        pushBitmap(context, ages, g?.let { BubbleScene.Visit(it.index, it.gt, it.freed, SystemClock.elapsedRealtime() / 1000f) })
                        // A bubble that has just finished growing back: a whisper of a tick.
                        val grown = Bubbles.REGROW + Bubbles.GROW
                        if (Bubbles.haptics(context) && ages.indices.any { before[it] < grown && ages[it] >= grown }) whisper(context)
                        before = ages
                        if (g == null && ages.none { it < Bubbles.REGROW + Bubbles.GROW }) break
                        // Between the pop and the regrowth nothing changes: sleep through it. With Glitch here something
                        // always moves: smoothly while he flies, a little slower while he sits in his bubble.
                        val wait = when {
                            g != null -> if (g.gt < BubbleGuestMotion.IN + 1f || g.freed > 0f || ages.any { Bubbles.moving(it) }) FRAME_MS else SIT_FRAME_MS
                            ages.any { Bubbles.moving(it) } -> FRAME_MS
                            else -> ages.filter { it < Bubbles.REGROW }.minOfOrNull { ((Bubbles.REGROW - it) * 1000).toLong() }?.coerceAtLeast(FRAME_MS) ?: FRAME_MS
                        }
                        if (open != null && SystemClock.elapsedRealtime() - start > HOLD_MS) { open.finish(); open = null }
                        Thread.sleep(wait)
                    }
                } finally {
                    open?.finish()
                }
            }
        }

        private fun pushBitmap(context: Context, ages: FloatArray, visit: BubbleScene.Visit?) {
            val views = RemoteViews(context.packageName, R.layout.widget_bubbles)
            views.setImageViewBitmap(R.id.image, BubbleScene.render(BITMAP_W, BITMAP_H, ages, Bubbles.count(context), visit))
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
            Visits.touch(context, Visits.BUBBLES)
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
            if (popped > 0f) guestPopped(context, index)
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
