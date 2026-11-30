package n7.fidgetwidgets.pet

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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * The pet's yard, 4×2: the voxel cat with a bowl, a ball of yarn, a cushion, a lamp, a plant and
 * (if switched on) an alarm clock. Tap the bowl to feed, the yarn to play, the cat to pet.
 * Android 16+: the document plays every reaction itself ([YardScene]); the app keeps the needs,
 * plays the feel, and re-delivers the widget when the mood changes (half-hourly, see pet_yard_info).
 * Older: the picture with a 4 × 4 grid of taps; the app shows the reaction frame by frame.
 */
class YardWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAP) return super.onReceive(context, intent)
        // The picture with tap cells is what older phones get, and what newer ones fall back to when
        // the document cannot be built: its taps work either way.
        val cell = intent.getIntExtra(EXTRA_CELL, -1)
        if (cell !in 0 until 16) return
        // The cell's middle, in document units.
        val x = (cell % 4 + 0.5f) * YardScene.W / 4f
        val y = (cell / 4 + 0.5f) * YardScene.H / 4f
        val event = act(context, x, y)
        val set = YardFrames.load(context)
        val night = PetLife.mood(context) == PetLife.Mood.SLEEP
        val (name, fps, len) = when (event) {
            Event.EAT -> Triple("eat", 4f, YardScene.EAT_LEN)
            Event.PLAY -> Triple("play", 5f, YardScene.PLAY_LEN)
            Event.EGG -> Triple("egg", 3.5f, YardScene.EGG_LEN)
            Event.PET -> Triple(if (night) "sleeppet" else "pet", 6f, YardScene.PET_LEN)
            Event.BELLY -> Triple("belly", 5f, YardScene.BELLY_LEN)
            Event.RING -> Triple("startle", 5f, YardScene.RING_LEN)
            Event.LAMP -> Triple("lamp", 1f, 3f)
            Event.BUTTERFLY -> Triple("butterfly", 5f, YardScene.FLY_LEN)
            Event.NAP -> Triple("nap", 1.5f, 4f)
            Event.NONE -> return
        }
        val clip = set.frames(name, night, Yard.clock(context))
        if (clip.isEmpty()) return
        val mine = generation.incrementAndGet()
        val pending = goAsync()
        thread(name = "yard") {
            try {
                val start = SystemClock.elapsedRealtime()
                while (generation.get() == mine) {
                    val t = (SystemClock.elapsedRealtime() - start) / 1000f
                    if (t > len) break
                    val loop = name == "pet" || name == "sleeppet" || name == "belly" || name == "nap"
                    val k = (t * fps).toInt().let { if (loop) it % clip.size else minOf(it, clip.size - 1) }
                    val shake = if (name == "startle") YardFrames.SHAKE.getOrElse(k) { 0 } else 0
                    push(context, YardFrames.scene(context, PetLife.mood(context), Yard.clock(context), clip[k], shake))
                    Thread.sleep((1000 / fps).toLong())
                }
                if (generation.get() == mine) push(context, YardFrames.scene(context, PetLife.mood(context), Yard.clock(context)))
            } finally {
                pending.finish()
            }
        }
    }

    enum class Event { NONE, PET, EAT, PLAY, EGG, BELLY, RING, LAMP, BUTTERFLY, NAP }

    companion object {
        private const val TAG = "YardWidget"
        const val ACTION_TAP = "n7.fidgetwidgets.yard.TAP"
        private const val EXTRA_CELL = "cell"
        private val generation = AtomicInteger()
        private var lastStroke = 0f
        private var chain = 0
        private var eggAt = -100f
        @Volatile var moodChanged = false

        private val CELLS = intArrayOf(
            R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6, R.id.c7,
            R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13, R.id.c14, R.id.c15,
        )

        private fun component(context: Context) = ComponentName(context, YardWidget::class.java)
        private fun now() = SystemClock.elapsedRealtime() / 1000f

        fun refresh(context: Context) {
            val mood = PetLife.mood(context)
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = YardScene.document(
                        WidgetEngine.profile(), YardFrames.load(context), mood, PetLife.want(context), Yard.clock(context), PetLife.haptics(context),
                        YardFrames.budget(context), homeScreen = true,
                    )
                    // Only taps here, so no gesture wrapper: the scene fills the whole widget, and the
                    // launcher's long press works anywhere on it.
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    document.setOnClickPendingIntent(
                        YardScene.TOUCH_ACTION,
                        PendingIntent.getForegroundService(
                            context, 85,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_YARD),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        ),
                    )
                    AppWidgetManager.getInstance(context).updateAppWidget(component(context), document)
                    Log.i(TAG, "document ${bytes.size} bytes, mood $mood")
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            push(context, YardFrames.scene(context, mood, Yard.clock(context)))
        }

        private fun push(context: Context, bitmap: Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_crack)
            views.setImageViewBitmap(R.id.image, bitmap)
            CELLS.forEachIndexed { index, cell ->
                views.setOnClickPendingIntent(
                    cell,
                    PendingIntent.getBroadcast(
                        context, 600 + index,
                        Intent(context, YardWidget::class.java).setAction(ACTION_TAP).putExtra(EXTRA_CELL, index),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        fun preview(context: Context): Bitmap = YardFrames.scene(context, PetLife.mood(context), Yard.clock(context))

        /** A tap at ([x], [y]) document units: whatever thing is there does its thing. */
        private fun act(context: Context, x: Float, y: Float): Event {
            val before = PetLife.mood(context)
            val night = before == PetLife.Mood.SLEEP
            val zone = YardScene.zoneAt(x, y, Yard.clock(context))
            val event = when {
                zone == 0 -> Event.NONE
                night -> if (zone == YardScene.HEAD.id || zone == YardScene.BELLY.id || zone == YardScene.CUSHION.id) { PetLife.pet(context); Event.PET } else Event.NONE
                zone == YardScene.BOWL.id -> if (PetLife.feed(context)) Event.EAT else Event.NONE
                zone == YardScene.YARN.id -> { PetLife.play(context); Event.PLAY }
                zone == YardScene.CLOCK.id -> Event.RING
                zone == YardScene.LAMP.id -> Event.LAMP
                zone == YardScene.BUSH.id -> { PetLife.play(context); Event.BUTTERFLY }
                zone == YardScene.CUSHION.id -> Event.NAP
                zone == YardScene.BELLY.id -> { PetLife.play(context); Event.BELLY }
                else -> {
                    PetLife.pet(context)
                    val t = now()
                    chain = if (t - lastStroke < YardScene.STROKE_GAP) chain + 1 else 1
                    lastStroke = t
                    if (chain >= YardScene.EGG_STROKES && t - eggAt > 6f) { chain = 0; eggAt = t; Event.EGG } else Event.PET
                }
            }
            if (PetLife.haptics(context)) feel(context, event)
            // The document shows every reaction itself: it is sent again only when the mood really
            // changes (hungry to fed and so on), since a new document cuts what is playing and loses
            // the next tap while it loads.
            if (PetLife.mood(context) != before) moodChanged = true
            return event
        }

        /** The home-screen document says it was touched at ([x], [y]) pixels. */
        fun touched(context: Context, x: Float, y: Float) {
            val manager = AppWidgetManager.getInstance(context)
            val id = manager.getAppWidgetIds(component(context)).firstOrNull() ?: return
            val options = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) * density
            val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) * density
            if (w <= 0f || h <= 0f) return
            val s = minOf(w / YardScene.W, h / YardScene.H)
            val cx = (x - (w - s * YardScene.W) / 2f) / s
            val cy = (y - (h - s * YardScene.H) / 2f) / s
            val event = act(context, cx, cy)
            Log.i(TAG, "touch $x,$y -> $cx,$cy -> $event")
        }

        private fun feel(context: Context, event: Event) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val timings = ArrayList<Long>()
            val amps = ArrayList<Int>()
            fun pulse(on: Long, amp: Int, off: Long) { timings += on; amps += amp; timings += off; amps += 0 }
            when (event) {
                Event.NONE -> return
                // A purr: soft pulses swelling and fading.
                Event.PET -> for (i in 0 until 16) pulse(16, (55 + 35 * kotlin.math.sin(i / 15f * Math.PI).toFloat()).toInt(), 24)
                // Crunching.
                Event.EAT -> { pulse(10, 150, 140); pulse(10, 120, 160); pulse(10, 140, 150); pulse(10, 110, 0) }
                // The paw bats the yarn, it rolls off with a soft rumble.
                Event.PLAY -> { pulse(14, 200, 300); for (i in 0 until 6) pulse(8, 70 - i * 8, 40) }
                // The alarm: a buzzing rattle.
                Event.RING -> for (i in 0 until 10) pulse(30, 200, 25)
                Event.LAMP -> pulse(12, 160, 0)
                // A butterfly: tiny flutters.
                Event.BUTTERFLY -> for (i in 0 until 8) pulse(6, 60, 70)
                // Paws batting at the finger.
                Event.BELLY -> for (i in 0 until 5) pulse(10, 150, 110)
                // A nap: a long, low purr.
                Event.NAP -> for (i in 0 until 24) pulse(18, 45, 30)
                Event.EGG -> {
                    for (i in 0 until 10) pulse(14, 60 + i * 15, 36)
                    pulse(60, 255, 300)
                    for (i in 0 until 8) pulse(10, 90, 60)
                }
            }
            vibrator.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1))
        }
    }
}

/** The yard's own settings (the needs are the pet's, see [PetLife]). */
object Yard {
    private fun prefs(context: Context) = context.getSharedPreferences("yard", Context.MODE_PRIVATE)
    fun clock(context: Context) = prefs(context).getBoolean("clock", true)
    fun setClock(context: Context, value: Boolean) = prefs(context).edit().putBoolean("clock", value).apply()
}
