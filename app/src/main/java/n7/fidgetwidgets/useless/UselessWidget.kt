package n7.fidgetwidgets.useless

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
 * The useless machine, 2×2: tap to flip the lever on, the machine flips it back off.
 * Android 16+: a document that plays every routine itself ([UselessScene]); the app only feels it.
 * Older: the app runs [UselessMotion.Model] and pushes frames while it moves.
 */
class UselessWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAP) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) return
        Visits.touch(context, Visits.USELESS)
        if (guest(context) != null) return      // Glitch is playing with it
        val event = model.tap(now())
        if (Useless.haptics(context)) feel(context, event)
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "useless") {
            try {
                while (generation.get() == mine) {
                    val t = now()
                    push(context, UselessPicture.render(BITMAP, model, t, skin = Useless.skin(context)))
                    if (!model.moving(t)) break
                    Thread.sleep(FRAME_MS)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "UselessWidget"
        const val ACTION_TAP = "n7.fidgetwidgets.useless.TAP"
        private const val FRAME_MS = 33L
        private const val BITMAP = 480
        private val generation = AtomicInteger()
        /** The app's copy of the machine: what the classic picture shows and what the haptics follow. */
        private val model = UselessMotion.Model()

        private fun now() = SystemClock.elapsedRealtime() / 1000f
        private fun component(context: Context) = ComponentName(context, UselessWidget::class.java)

        /** Seconds into Glitch's visit, or null when he is not here ([UselessGuest]). */
        private fun guest(context: Context): Float? {
            if (!Visits.at(context, Visits.USELESS, UselessWidget::class.java)) return null
            return ((System.currentTimeMillis() - Visits.startMs(context)) / 1000f).coerceAtLeast(0f)
        }

        /** He came: home once his pantomime is over (the classic variant also plays it frame by frame). */
        private fun visit(context: Context, at: Float) {
            val left = ((UselessGuest.LEN - at) * 1000).toLong()
            if (left <= 0L) return Visits.comeHome(context)
            Visits.comeHomeLater(context, left + 400L, Visits.USELESS)
        }

        fun refresh(context: Context) {
            val guest = guest(context)
            guest?.let { visit(context, it) }
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = UselessScene.document(WidgetEngine.profile(), Useless.haptics(context), homeScreen = true, guest = guest, skin = Useless.skin(context))
                    val views = RemoteViews(context.packageName, R.layout.widget_gesture)
                    views.removeAllViews(R.id.gesture_content)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    document.setOnClickPendingIntent(
                        UselessScene.TOUCH_ACTION,
                        PendingIntent.getForegroundService(
                            context, 81,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_USELESS),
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
            if (guest == null) return push(context, UselessPicture.render(BITMAP, model, now(), skin = Useless.skin(context)))
            val mine = generation.incrementAndGet()
            val start = now() - guest
            thread(name = "useless-guest") {
                while (generation.get() == mine) {
                    val t = now()
                    push(context, UselessPicture.render(BITMAP, model, t, t - start, Useless.skin(context)))
                    if (t - start > UselessGuest.LEN) break
                    Thread.sleep(FRAME_MS)
                }
            }
        }

        private fun push(context: Context, bitmap: Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_classic)
            views.setImageViewBitmap(R.id.image, bitmap)
            views.setOnClickPendingIntent(
                R.id.image,
                PendingIntent.getBroadcast(
                    context, 400,
                    Intent(context, UselessWidget::class.java).setAction(ACTION_TAP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        /** The gallery's picture: the machine at rest. */
        fun preview(context: Context, size: Int = 480): Bitmap = UselessPicture.render(size, UselessMotion.Model(), 100f, skin = Useless.skin(context))

        /** The home-screen document says it was tapped; the app follows the same rules and plays the feel. */
        fun touched(context: Context) {
            Visits.touch(context, Visits.USELESS)
            if (guest(context) != null) return      // the document takes no taps while Glitch plays with it
            val event = model.tap(now())
            if (!Useless.haptics(context)) return
            Log.i(TAG, "tap -> $event ${model.routine.name}")
            feel(context, event)
        }

        /**
         * The whole routine in one waveform: the lever's click under the finger, the hand's flick,
         * the lid's slams. The egg: the box straining, the bang, confetti, the lid landing.
         */
        private fun feel(context: Context, event: UselessMotion.Model.Event) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val hits = ArrayList<Triple<Float, Long, Int>>()   // when, how long (ms), how strong
            when (event) {
                UselessMotion.Model.Event.NONE -> return
                UselessMotion.Model.Event.ROUTINE -> {
                    val r = model.routine
                    hits += Triple(0f, 14L, 200)
                    hits += Triple(r.flick, 12L, 230)
                    r.slams.forEachIndexed { i, s -> hits += Triple(s, 26L, if (i == 0) 255 else 180) }
                }
                UselessMotion.Model.Event.EGG -> {
                    hits += Triple(0f, 14L, 200)
                    var t = 0.03f
                    while (t < 0.19f) { hits += Triple(t, 8L, 60 + (t * 600).toInt()); t += 0.035f }
                    hits += Triple(0.2f, 60L, 255)
                    for (i in 0 until 6) hits += Triple(0.32f + i * 0.09f, 6L, 70)
                    hits += Triple(3.45f, 40L, 255)
                    hits += Triple(3.58f, 14L, 120)
                }
            }
            hits.sortBy { it.first }
            val timings = ArrayList<Long>()
            val amps = ArrayList<Int>()
            var clock = 0L
            for ((at, ms, amp) in hits) {
                val start = (at * 1000).toLong()
                if (start > clock) { timings += start - clock; amps += 0 }
                timings += ms; amps += amp
                clock = maxOf(clock, start) + ms
            }
            vibrator.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1))
        }
    }
}

object Useless {
    private fun prefs(context: Context) = context.getSharedPreferences("useless", Context.MODE_PRIVATE)
    /** The box's colours: a place in [UselessSkin.ALL]. */
    fun skinIndex(context: Context) = prefs(context).getInt("skin", 0).coerceIn(0, UselessSkin.ALL.lastIndex)
    fun skin(context: Context) = UselessSkin.ALL[skinIndex(context)]
    fun setSkin(context: Context, index: Int) = prefs(context).edit().putInt("skin", index).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
}
