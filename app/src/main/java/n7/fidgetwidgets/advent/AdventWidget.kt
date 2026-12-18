package n7.fidgetwidgets.advent

import n7.fidgetwidgets.ink.*
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * The advent calendar, 4×2: the New Year countdown and a door for every day of December, each
 * with its own gift and easter egg ([Gifts]). Android 16+: the document counts, opens the door and
 * plays the egg itself ([AdventScene]); the app keeps which door was opened, plays the feel and
 * sends a new document after midnight. Older: the same picture drawn by the app ([Ink.toCanvas]).
 * [AdventSqWidget] is the same calendar, 2×2 ([Spec.square]); today's door is one for both.
 */
open class AdventWidget : AppWidgetProvider() {
    private val square get() = this is AdventSqWidget

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onDisabled(context: Context) { if (!placed(context, !square)) n7.fidgetwidgets.ink.InkWidgets.cancel(context, AdventWidget::class.java, 87, ACTION_MIDNIGHT) }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MIDNIGHT -> { if (placed(context, false) || placed(context, true)) refresh(context); return }
            ACTION_TAP -> {}
            else -> return super.onReceive(context, intent)
        }
        val cell = intent.getIntExtra(EXTRA_CELL, -1)
        if (cell !in 0 until 16) return
        // Older phones: the picture's right half is today's door (in the small one: all but the roof and the left edge).
        val spec = spec(context, square)
        val x = (cell % 4 + 0.5f) * AdventArt.W / 4f
        if (if (square) cell < 4 || cell % 4 == 0 else x < AdventArt.GX - 10f) return
        if (spec.gift == null) return
        act(context, spec)
        animate(context, square)
    }

    companion object {
        private const val TAG = "AdventWidget"
        const val ACTION_TAP = "n7.fidgetwidgets.advent.TAP"
        const val ACTION_MIDNIGHT = "n7.fidgetwidgets.advent.MIDNIGHT"
        private const val EXTRA_CELL = "cell"
        private val generation = AtomicInteger()
        private var pokes = ArrayList<Float>()
        private var eggAt = -100f
        private var openAt = -100f
        private var hitAt = -100f

        private val CELLS = intArrayOf(
            R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6, R.id.c7,
            R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13, R.id.c14, R.id.c15,
        )

        private fun provider(square: Boolean) = if (square) AdventSqWidget::class.java else AdventWidget::class.java
        private fun component(context: Context, square: Boolean) = ComponentName(context, provider(square))
        private fun placed(context: Context, square: Boolean) = n7.fidgetwidgets.ink.InkWidgets.placed(context, provider(square))
        private fun now() = SystemClock.elapsedRealtime() / 1000f

        /** Today, as the widget sees it. */
        fun spec(context: Context, square: Boolean = false): Spec {
            val cal = Calendar.getInstance()
            val test = Advent.testDay(context)
            val s = Spec.of(cal, Advent.opened(context, cal, test), test, square)
            Gifts.nextYear = cal.get(Calendar.YEAR) + 1
            PaperAdvent.load(context, s.day, square)
            return s
        }

        fun refresh(context: Context) {
            scheduleMidnight(context)
            for (square in listOf(false, true)) if (placed(context, square)) send(context, square)
        }

        private fun send(context: Context, square: Boolean) {
            val spec = spec(context, square)
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    val bytes = AdventScene.document(WidgetEngine.profile(), spec, Advent.haptics(context), homeScreen = true)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    document.setOnClickPendingIntent(
                        AdventScene.TOUCH_ACTION,
                        PendingIntent.getForegroundService(
                            context, if (square) 88 else 86,
                            Intent(context, TapHapticService::class.java).setAction(if (square) TapHapticService.ACTION_ADVENT_SQ else TapHapticService.ACTION_ADVENT),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        ),
                    )
                    AppWidgetManager.getInstance(context).updateAppWidget(component(context, square), document)
                    Log.i(TAG, "document ${bytes.size} bytes, square $square, day ${spec.day}, opened ${spec.opened}")
                    return
                } catch (t: Throwable) {
                    Log.e(TAG, "remote compose variant failed, falling back to classic", t)
                }
            }
            openAt = if (spec.opened) -100f else 1e7f
            push(context, picture(context, spec, now()), square)
        }

        /** After midnight a new day (and a new gift) begins: the widget is sent again. */
        private fun scheduleMidnight(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val next = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 5); set(Calendar.MILLISECOND, 0)
            }
            val intent = PendingIntent.getBroadcast(
                context, 87, Intent(context, AdventWidget::class.java).setAction(ACTION_MIDNIGHT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarms.setAndAllowWhileIdle(AlarmManager.RTC, next.timeInMillis, intent)
        }

        private val regular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private val light: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)

        /** The classic picture at time [t] (seconds, the app's clock). */
        fun picture(context: Context, spec: Spec, t: Float, scale: Float = 2f): Bitmap {
            val bmp = Bitmap.createBitmap((spec.w * scale).toInt(), (AdventArt.H * scale).toInt(), Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            cv.scale(scale, scale)
            val cal = Calendar.getInstance()
            val left = 86399 - (cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND))
            val env = FloatArray(Env.SIZE)
            env[Env.ET] = t - eggAt
            env[Env.T] = t
            env[Env.DAYS] = AdventArt.daysLeft(cal).toFloat()
            env[Env.HH] = (left / 3600).toFloat()
            env[Env.MM] = (left % 3600 / 60).toFloat()
            env[Env.SS] = (left % 60).toFloat()
            env[Env.OT] = t - openAt
            env[Env.HT] = t - hitAt
            val ink = Ink().also { AdventArt.draw(it, spec) }
            ink.toCanvas(cv, env, regular, light)
            return bmp
        }

        private fun push(context: Context, bitmap: Bitmap, square: Boolean) {
            val views = RemoteViews(context.packageName, R.layout.widget_crack)
            views.setImageViewBitmap(R.id.image, bitmap)
            CELLS.forEachIndexed { index, cell ->
                views.setOnClickPendingIntent(
                    cell,
                    PendingIntent.getBroadcast(
                        context, 700 + index,
                        Intent(context, provider(square)).setAction(ACTION_TAP).putExtra(EXTRA_CELL, index),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            AppWidgetManager.getInstance(context).updateAppWidget(component(context, square), views)
        }

        /** Older phones: frames while the door opens, the gift hops or the egg plays. */
        private fun animate(context: Context, square: Boolean) {
            val mine = generation.incrementAndGet()
            thread(name = "advent") {
                val spec = spec(context, square)
                val until = maxOf(openAt + 0.8f, hitAt + 0.6f, eggAt + (spec.gift?.len ?: 0f))
                while (generation.get() == mine && now() < until) {
                    push(context, picture(context, spec, now(), scale = 1.5f), square)
                    Thread.sleep(70)
                }
                if (generation.get() == mine) push(context, picture(context, spec, now()), square)
            }
        }

        fun preview(context: Context, square: Boolean = false): Bitmap = picture(context, spec(context, square), 3f)

        /** The other size, after the door was opened in this one ([openAt] stays: this one is still opening). */
        private fun show(context: Context, square: Boolean) {
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) send(context, square)
            else push(context, picture(context, spec(context, square), openAt + 5f), square)
        }

        /** A tap on today's door: open it, or poke the gift (five quick pokes: its egg). */
        private fun act(context: Context, spec: Spec) {
            val gift = spec.gift ?: return
            val t = now()
            val haptics = Advent.haptics(context)
            if (!spec.opened) {     // the door is closed by the saved state (openAt lives in memory only: after the process was killed the opening was never saved)
                openAt = t
                Advent.setOpened(context, Calendar.getInstance(), Advent.testDay(context))
                if (placed(context, !spec.square)) thread(name = "advent-other") { show(context, !spec.square) }   // the door is open in the other size too
                if (haptics) buzz(context, listOf(Triple(0f, 14L, 180), Triple(0.25f, 10L, 90)))
                return
            }
            if (t - openAt < 0.4f) return
            hitAt = t
            pokes = ArrayList(pokes.filter { t - it < AdventScene.POKE_GAP * AdventScene.POKES })
            if (pokes.isNotEmpty() && t - pokes.last() > AdventScene.POKE_GAP) pokes.clear()
            pokes += t
            if (pokes.size >= AdventScene.POKES && t - eggAt > gift.len + 1f) {
                pokes.clear()
                eggAt = t
                if (haptics) buzz(context, gift.buzz)
            } else if (haptics) buzz(context, listOf(Triple(0f, 12L, 150)))
        }

        /**
         * The home-screen document says it was touched at ([x], [y]) pixels of [bounds], the widget's place on the screen (the
         * sizes in its options are for both ways the phone is held, and taken for one another they put the door elsewhere: the
         * opening was not saved, and the hourly update shut the door again, 18.12.2026).
         */
        fun touched(context: Context, x: Float, y: Float, square: Boolean, bounds: android.graphics.Rect?) {
            val manager = AppWidgetManager.getInstance(context)
            val id = manager.getAppWidgetIds(component(context, square)).firstOrNull() ?: return
            val options = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            val known = bounds != null && !bounds.isEmpty
            val w = if (known) bounds!!.width().toFloat() else options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) * density
            val h = if (known) bounds!!.height().toFloat() else options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) * density
            if (w <= 0f || h <= 0f) return
            val spec = spec(context, square)
            // the paper page covers the widget, the plain drawing fits inside it (AdventScene's `cover`)
            val s = if (PaperAdvent.art(square) != null) maxOf(w / spec.w, h / AdventArt.H) else minOf(w / spec.w, h / AdventArt.H)
            val cx = (x - (w - s * spec.w) / 2f) / s
            val cy = (y - (h - s * AdventArt.H) / 2f) / s
            Log.i(TAG, "touch $x,$y -> $cx,$cy, day ${spec.day}")
            // the first tap on a fresh document comes without its place, as 0;0: most likely it is the door, the one thing here to tap
            val placeless = x == 0f && y == 0f && spec.day in 1..31
            if (placeless || AdventArt.onDoor(spec, cx, cy)) {
                if (openAt > 1e6f && spec.opened) openAt = -100f
                act(context, spec)
            } else if (Advent.haptics(context)) buzz(context, listOf(Triple(0f, 10L, 110)))   // off the door the page shakes: a light click with it
        }

        private fun buzz(context: Context, hits: List<Triple<Float, Long, Int>>) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val timings = ArrayList<Long>()
            val amps = ArrayList<Int>()
            var clock = 0L
            for ((at, ms, amp) in hits.sortedBy { it.first }) {
                val start = (at * 1000).toLong()
                if (start > clock) { timings += start - clock; amps += 0 }
                timings += ms; amps += amp
                clock = maxOf(clock, start) + ms
            }
            vibrator.vibrate(VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1))
        }
    }
}

/** The calendar in 2×2. */
class AdventSqWidget : AdventWidget()

/** The calendar's own settings and which door was opened. */
object Advent {
    private fun prefs(context: Context) = context.getSharedPreferences("advent", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()

    /** 1..31: show that day of December instead of today (to look at every gift); 0: today. */
    fun testDay(context: Context) = if (n7.fidgetwidgets.engine.WidgetEngine.debug(context)) prefs(context).getInt("test_day", 0) else 0
    fun setTestDay(context: Context, value: Int) = prefs(context).edit().putInt("test_day", value).apply()

    private fun key(cal: Calendar, test: Int) = if (test in 1..31) "test-$test" else "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    fun opened(context: Context, cal: Calendar, test: Int) = prefs(context).getString("opened", "") == key(cal, test)
    fun setOpened(context: Context, cal: Calendar, test: Int) = prefs(context).edit().putString("opened", key(cal, test)).apply()
}
