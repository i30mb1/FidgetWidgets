package n7.fidgetwidgets.crack

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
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
 * "Трещины", 2×2: tap and the screen cracks under the finger. Glass, ice or a kintsugi plate.
 * Android 16+: a document that keeps every hit itself (see [CrackScene]); the app only clicks.
 * Older: a picture with a 4 × 4 grid of tap targets; the app runs [CrackModel] and pushes frames.
 * The app's copy of the cracks outlives the process, so a new document (Glitch's visit, a setting) starts with them.
 * Glitch visits a bored one: he peeks through a crack and sews it up ([CrackGuest]).
 */
class CrackWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAP) return super.onReceive(context, intent)
        if (WidgetEngine.useRemoteCompose(context)) return
        val cell = intent.getIntExtra(EXTRA_CELL, -1)
        if (cell !in 0 until 16) return
        Visits.touch(context, Visits.CRACK)
        val model = model(context)
        val now = now()
        // The middle of the cell, nudged a little each time so two hits are not identical.
        val jitter = (taps.incrementAndGet() % 5 - 2) * 3f
        val x = (cell % 4 + 0.5f) * CrackGeo.SIZE / 4f + jitter
        val y = (cell / 4 + 0.5f) * CrackGeo.SIZE / 4f - jitter
        val visit = visit(context)
        if (visit != null && !model.brokeSince(now - visit.gt) && CrackGuest.calls(visit.spot, x, y, visit.gt, visit.outAt)) {
            calledOut(context, visit)
        } else {
            val event = model.tap(x, y, now)
            keep(context, model)
            if (visit != null) afterTap(context, model, now)
            if (Crack.haptics(context)) feel(context, model.material, event)
        }
        animate(context, model, visit(context), goAsync())
    }

    /** Glitch's visit as the app keeps it: the crack he sews, when it began for the eye ([Visits.startMs]), when a tap called him out. */
    private class Visit(val spot: CrackGuest.Spot, val sinceMs: Long, val outAt: Float?) {
        /** Seconds into the visit now. */
        val gt: Float get() = ((System.currentTimeMillis() - sinceMs) / 1000f).coerceAtLeast(0f)
    }

    companion object {
        private const val TAG = "CrackWidget"
        const val ACTION_TAP = "n7.fidgetwidgets.crack.TAP"
        private const val EXTRA_CELL = "cell"
        private const val FRAME_MS = 40L
        /** While Glitch only peeks, his eyes wander slowly: fewer frames. */
        private const val PEEK_FRAME_MS = 110L
        private const val BITMAP = 480
        private val generation = AtomicInteger()
        private val taps = AtomicInteger()
        @Volatile private var current: CrackModel? = null

        private val CELLS = intArrayOf(
            R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6, R.id.c7,
            R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13, R.id.c14, R.id.c15,
        )

        private fun now() = SystemClock.elapsedRealtime() / 1000f
        private fun component(context: Context) = ComponentName(context, CrackWidget::class.java)
        private fun store(context: Context) = context.getSharedPreferences("crack_state", Context.MODE_PRIVATE)

        /** The app's copy of the rules for the chosen material, with the cracks kept from before; a new material starts clean. */
        private fun model(context: Context): CrackModel {
            val material = Crack.material(context)
            val m = current
            if (m != null && m.material == material) return m
            return CrackModel(material).also { restore(context, it); current = it }
        }

        /**
         * Keeps the cracks of [model] (x, y and when, in seconds since boot): the next process, and the next document,
         * start with them. Times from before a reboot are no good: such cracks come back as old ones.
         */
        private fun keep(context: Context, model: CrackModel) {
            val hits = model.hits.joinToString(";") { "${it.x},${it.y},${it.t}" }
            store(context).edit().putInt("material", model.material).putString("hits", hits)
                .putLong("boot", System.currentTimeMillis() - SystemClock.elapsedRealtime()).apply()
        }

        private fun restore(context: Context, model: CrackModel) {
            val p = store(context)
            if (p.getInt("material", -1) != model.material) return
            val now = now()
            val sameBoot = kotlin.math.abs(p.getLong("boot", 0L) - (System.currentTimeMillis() - SystemClock.elapsedRealtime())) < 10_000L
            val hits = (p.getString("hits", "") ?: "").split(';').mapNotNull { s ->
                val v = s.split(',').mapNotNull { it.toFloatOrNull() }
                if (v.size != 3) null else CrackModel.Hit(v[0], v[1], if (sameBoot && v[2] <= now) v[2] else now - 60f)
            }
            model.restore(hits)
        }

        /** Glitch's visit here now (null when he is not here). The visit's first look picks the crack he sews. */
        private fun visit(context: Context): Visit? {
            if (!Visits.at(context, Visits.CRACK, CrackWidget::class.java)) return null
            val since = Visits.sinceMs(context)
            val p = store(context)
            var spot = CrackGuest.Spot.decode(p.getString("guest_spot", null))
            if (p.getLong("guest_since", 0L) != since || spot == null) {
                // a new visit: he takes the newest crack (it leaves the model for good), or knocks one of his own
                val model = model(context)
                spot = CrackGuest.pick(model, now(), since / 1000L)
                keep(context, model)
                p.edit().putLong("guest_since", since).putString("guest_spot", spot.encode()).putFloat("guest_out", -1f).apply()
                Log.i(TAG, "Glitch is here: sews ${if (spot.own) "his own crack" else "crack ${spot.pattern}"} at ${spot.x},${spot.y}")
            }
            return Visit(spot, Visits.startMs(context), p.getFloat("guest_out", -1f).takeIf { it >= 0f })
        }

        /** He goes home once his visit is over (the alarm sends him anyway after 80 s, should the app be gone). */
        private fun goHomeOnTime(context: Context, visit: Visit) {
            val left = CrackGuest.over(visit.outAt) - visit.gt
            if (left <= 0f) return Visits.comeHome(context)
            Visits.comeHomeLater(context, (left * 1000).toLong() + 400L, Visits.CRACK)
        }

        /** A tap near him while he peeks: he comes out (the document plays it itself; the app only notes when). */
        private fun calledOut(context: Context, visit: Visit) {
            val out = CrackGuest.outFor(visit.gt)
            store(context).edit().putFloat("guest_out", out).apply()
            Log.i(TAG, "tapped near Glitch at ${visit.gt} s: he comes out")
            goHomeOnTime(context, Visit(visit.spot, visit.sinceMs, out))
            if (Crack.haptics(context)) context.getSystemService(Vibrator::class.java)?.takeIf { it.hasVibrator() }
                ?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 10, 70, 14), intArrayOf(0, 90, 0, 140), -1))
        }

        /** A tap that broke the sheet or started an egg during the visit sends him away (both variants stop drawing him). */
        private fun afterTap(context: Context, model: CrackModel, now: Float) {
            val busy = model.busyFor(now)
            if (busy > 0f) Visits.comeHomeLater(context, (busy * 1000).toLong() + 500L, Visits.CRACK)
        }

        /** Re-delivers the widget in the variant this phone uses. */
        fun refresh(context: Context) {
            val model = model(context)
            val now = now()
            val visit = visit(context)
            visit?.let { if (model.brokeSince(now - it.gt)) afterTap(context, model, now) else goHomeOnTime(context, it) }
            if (WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36) {
                try {
                    // A new document starts its memory from nothing: a break or an egg in flight cannot go on (the
                    // copy starts clean too); the cracks come with it.
                    val m = if (model.locked(now)) CrackModel(model.material).also { current = it; keep(context, it) } else model
                    m.restart()
                    val start = CrackScene.Start(
                        hits = m.hits.map { floatArrayOf(it.x, it.y) },
                        guest = visit?.takeIf { !m.brokeSince(now - it.gt) }?.let { CrackScene.Guest(it.spot, it.gt, it.outAt) },
                    )
                    val bytes = CrackScene.document(WidgetEngine.profile(), m.material, Crack.haptics(context), homeScreen = true, start = start)
                    // Wrapped like the other touch widgets: an empty list keeps the launcher's swipes
                    // off the widget, a free border keeps its long press (see widget_gesture.xml).
                    val views = RemoteViews(context.packageName, R.layout.widget_gesture)
                    views.removeAllViews(R.id.gesture_content)
                    val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                    document.setOnClickPendingIntent(
                        CrackScene.TOUCH_ACTION,
                        PendingIntent.getForegroundService(
                            context, 79,
                            Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_CRACK),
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
            if (visit == null) {
                generation.incrementAndGet()
                pushBitmap(context, CrackPicture.render(BITMAP, model, now))
            } else animate(context, model, visit, null)
        }

        /** The classic picture at [t], with Glitch's visit on top while he is here. */
        private fun frame(model: CrackModel, t: Float, visit: Visit?): Bitmap {
            if (visit == null) return CrackPicture.render(BITMAP, model, t)
            val gt = visit.gt
            val gone = model.brokeSince(t - gt)
            return CrackPicture.render(BITMAP, model, t) { c -> CrackGuestArt.draw(c, model.material, visit.spot, gt, visit.outAt, t, gone) }
        }

        /** Classic variant: pushes frames while the cracks move or Glitch is here. */
        private fun animate(context: Context, model: CrackModel, visit: Visit?, pending: BroadcastReceiver.PendingResult?) {
            val mine = generation.incrementAndGet()
            thread(name = "cracks") {
                try {
                    while (generation.get() == mine) {
                        val t = now()
                        pushBitmap(context, frame(model, t, visit))
                        val moving = model.moving(t)
                        val guest = visit != null && visit.gt < CrackGuest.over(visit.outAt) && !model.brokeSince(t - visit.gt)
                        if (!moving && !guest) break
                        // while he only peeks (eyes in, not coming out yet) a slower picture is enough
                        val calm = !moving && visit != null && visit.gt > CrackGuest.PEEK0 + 0.5f && visit.gt < CrackGuest.out(visit.outAt) - 0.2f
                        Thread.sleep(if (calm) PEEK_FRAME_MS else FRAME_MS)
                    }
                } finally {
                    pending?.finish()
                }
            }
        }

        private fun pushBitmap(context: Context, bitmap: Bitmap) {
            val views = RemoteViews(context.packageName, R.layout.widget_crack)
            views.setImageViewBitmap(R.id.image, bitmap)
            CELLS.forEachIndexed { index, cell ->
                views.setOnClickPendingIntent(
                    cell,
                    PendingIntent.getBroadcast(
                        context, 300 + index,
                        Intent(context, CrackWidget::class.java).setAction(ACTION_TAP).putExtra(EXTRA_CELL, index),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views)
        }

        /** The gallery's picture: a few cracks already there. */
        fun preview(context: Context, size: Int = 480): Bitmap {
            val m = CrackModel(Crack.material(context))
            listOf(90f to 100f, 165f to 150f, 120f to 190f).forEachIndexed { i, (x, y) -> m.tap(x, y, i.toFloat()) }
            return CrackPicture.render(size, m, 30f)
        }

        /**
         * The home-screen document says a finger landed at ([x], [y]) pixels. The app follows the same rules as the
         * document to know what the tap did (its copy of the cracks, Glitch coming out) and plays its haptics.
         */
        fun touched(context: Context, x: Float, y: Float) {
            Visits.touch(context, Visits.CRACK)
            val manager = AppWidgetManager.getInstance(context)
            val id = manager.getAppWidgetIds(component(context)).firstOrNull() ?: return
            val options = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            // The document sits inside the 14dp border of widget_gesture.
            val w = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) - 28) * density
            val h = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) - 28) * density
            if (w <= 0f || h <= 0f) return
            val s = minOf(w, h) / CrackGeo.SIZE
            val cx = (x - (w - s * CrackGeo.SIZE) / 2f) / s
            val cy = (y - (h - s * CrackGeo.SIZE) / 2f) / s
            val model = model(context)
            val now = now()
            val visit = visit(context)
            if (visit != null && !model.brokeSince(now - visit.gt) && CrackGuest.calls(visit.spot, cx, cy, visit.gt, visit.outAt)) return calledOut(context, visit)
            val event = model.tap(cx, cy, now)
            keep(context, model)
            if (visit != null) afterTap(context, model, now)
            Log.i(TAG, "touch $x,$y -> $cx,$cy -> $event")
            if (Crack.haptics(context)) feel(context, model.material, event)
        }

        /** Each material sounds different under the finger, and every break and egg has its own feel. */
        private fun feel(context: Context, material: Int, event: CrackModel.Event) {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (!vibrator.hasVibrator()) return
            val (timings, amps) = when (event) {
                CrackModel.Event.NONE -> return
                CrackModel.Event.CRACK -> when (material) {
                    // Glass: a sharp snap and a crackle running out.
                    CrackModel.GLASS -> longArrayOf(0, 12, 18, 5, 22, 4) to intArrayOf(0, 230, 0, 90, 0, 50)
                    // Ice: a duller crunch that creaks on.
                    CrackModel.ICE -> longArrayOf(0, 18, 40, 8, 60, 6) to intArrayOf(0, 160, 0, 70, 0, 45)
                    // The plate: a fine tick, then the gold's shimmer as it runs.
                    else -> longArrayOf(0, 8, 440, 6, 120, 6, 120, 6) to intArrayOf(0, 170, 0, 40, 0, 35, 0, 30)
                }
                CrackModel.Event.BREAK -> when (material) {
                    // The snap of the last hit, then a rolling crash as the pieces go.
                    CrackModel.GLASS -> longArrayOf(0, 12, 430, 50, 30, 40, 40, 30, 60, 20, 80, 12) to intArrayOf(0, 230, 0, 255, 0, 180, 0, 120, 0, 80, 0, 50)
                    else -> longArrayOf(0, 18, 520, 70, 60, 30, 90, 20) to intArrayOf(0, 160, 0, 220, 0, 90, 0, 50)
                }
                CrackModel.Event.EGG -> when (material) {
                    // Punched through: a bang, tinkling shards, then the buzz of the rewind.
                    CrackModel.GLASS -> longArrayOf(0, 45, 120, 8, 140, 6, 180, 6, 1500, 600, 200, 30) to intArrayOf(0, 255, 0, 90, 0, 70, 0, 50, 0, 60, 0, 180)
                    else -> return
                }
                // The carp: a splash out, and one back in.
                CrackModel.Event.FISH -> longArrayOf(0, 25, 30, 10, 1380, 40, 40, 12) to intArrayOf(0, 150, 0, 70, 0, 200, 0, 80)
            }
            // The plate's eighth vein: its flip starts once the gold has run (PLATE_WAIT), lands 2.3 s later.
            if (material == CrackModel.PLATE && event == CrackModel.Event.CRACK && current?.let { it.eggAt > now() } == true) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 8, 1690, 30, 300, 15, 300, 15, 300, 15, 1250, 60, 80, 20),
                        intArrayOf(0, 170, 0, 120, 0, 60, 0, 60, 0, 60, 0, 230, 0, 90),
                        -1,
                    ),
                )
                return
            }
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }
}

/** The widget's settings. */
object Crack {
    private fun prefs(context: Context) = context.getSharedPreferences("crack", Context.MODE_PRIVATE)
    fun material(context: Context) = prefs(context).getInt("material", CrackModel.GLASS).coerceIn(0, CrackScene.MATERIALS.lastIndex)
    fun setMaterial(context: Context, value: Int) = prefs(context).edit().putInt("material", value).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
}
