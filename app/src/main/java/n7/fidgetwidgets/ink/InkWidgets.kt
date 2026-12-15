package n7.fidgetwidgets.ink

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.net.Uri
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.RemoteViews
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService

/**
 * What every widget drawn with [Ink] shares: sending the document (Android 16+) or the picture
 * (older phones, with a 4 × 4 grid of tap cells), turning a home-screen touch into the drawing's
 * units, and playing a feel on the phone.
 */
object InkWidgets {
    val regular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val light: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)

    private val CELLS = intArrayOf(
        R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6, R.id.c7,
        R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13, R.id.c14, R.id.c15,
    )
    const val ACTION_TAP = "n7.fidgetwidgets.ink.TAP"
    const val ACTION_MIDNIGHT = "n7.fidgetwidgets.ink.MIDNIGHT"
    const val ACTION_MINUTE = "n7.fidgetwidgets.ink.MINUTE"

    /** Whether any copy of [provider] is on the home screen: alarms for a widget that was taken off stop here. */
    fun placed(context: Context, provider: Class<*>): Boolean =
        android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetIds(android.content.ComponentName(context, provider)).isNotEmpty()

    /** Calls off an alarm set with [atNextMinute] / [atMidnight] (or any broadcast to [provider] with [action] and [requestCode]). */
    fun cancel(context: Context, provider: Class<*>, requestCode: Int, action: String) {
        val intent = android.app.PendingIntent.getBroadcast(context, requestCode, Intent(context, provider).setAction(action),
            android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE) ?: return
        context.getSystemService(android.app.AlarmManager::class.java)?.cancel(intent)
        intent.cancel()
    }

    /** Wakes [provider] at the start of the next minute, but only if the phone is awake then (a sleeping phone shows nothing anyway). */
    fun atNextMinute(context: Context, provider: Class<*>, requestCode: Int) {
        val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val next = (System.currentTimeMillis() / 60000L + 1L) * 60000L + 300L
        val intent = android.app.PendingIntent.getBroadcast(context, requestCode, Intent(context, provider).setAction(ACTION_MINUTE),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        try { alarms.setWindow(android.app.AlarmManager.RTC, next, 5000L, intent) } catch (t: Throwable) { android.util.Log.w("InkWidgets", "no minute alarm", t) }
    }

    /** Wakes [provider] a few seconds after the coming midnight (it then sends its widget again and asks for the next night). */
    fun atMidnight(context: Context, provider: Class<*>, requestCode: Int) {
        val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val next = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 7); set(java.util.Calendar.MILLISECOND, 0)
        }
        val intent = android.app.PendingIntent.getBroadcast(context, requestCode, Intent(context, provider).setAction(ACTION_MIDNIGHT),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        try { alarms.setAndAllowWhileIdle(android.app.AlarmManager.RTC, next.timeInMillis, intent) } catch (t: Throwable) { android.util.Log.w("InkWidgets", "no midnight alarm", t) }
    }
    const val EXTRA_CELL = "cell"

    /** The home screen hands taps on the document to [TapHapticService] as "ink://<key>". */
    fun pushDocument(context: Context, provider: Class<*>, key: String, bytes: ByteArray, touchAction: Int, requestCode: Int, wrap: Int? = null) {
        val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
        document.setOnClickPendingIntent(
            touchAction,
            PendingIntent.getForegroundService(
                context, requestCode,
                Intent(context, TapHapticService::class.java).setAction(TapHapticService.ACTION_INK).setData(Uri.parse("ink://$key")),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            ),
        )
        // [wrap]: a layout like widget_gesture (a tiny list, so the launcher leaves vertical swipes to the widget)
        val views = if (wrap == null) document else RemoteViews(context.packageName, wrap).apply { removeAllViews(R.id.gesture_content); addView(R.id.gesture_content, document) }
        AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, provider), views)
    }

    /** Older phones: the picture, and a tap cell over each sixteenth of it, sent back to [provider]. [card]: on a card with the border its document has. */
    fun pushPicture(context: Context, provider: Class<*>, bitmap: Bitmap, requestBase: Int, card: Boolean = false) {
        val views = RemoteViews(context.packageName, if (card) R.layout.widget_crack_card else R.layout.widget_crack)
        views.setImageViewBitmap(R.id.image, bitmap)
        CELLS.forEachIndexed { index, cell ->
            views.setOnClickPendingIntent(
                cell,
                PendingIntent.getBroadcast(
                    context, requestBase + index,
                    Intent(context, provider).setAction(ACTION_TAP).putExtra(EXTRA_CELL, index),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, provider), views)
    }

    const val ACTION_ZONE = "n7.fidgetwidgets.ink.ZONE"
    const val EXTRA_ZONE = "zone"
    const val EXTRA_X = "x"
    const val EXTRA_Y = "y"
    private val zoneTaps = java.util.concurrent.ConcurrentHashMap<String, Pair<Triple<Int, Float, Float>, PendingIntent>>()

    /**
     * Android 12-15: the picture with the widget's own [zones] over it (drawing units, the drawing is
     * [w0] × [h0]), sent to each copy of [provider] laid out for its size. The picture is drawn
     * `fitCenter`, so a zone is scaled and shifted the same way. Each size the home screen names
     * (portrait and landscape) gets its own layout, and the home screen picks the one it shows.
     * False when the sizes are not known: the caller then sends the 4 × 4 grid.
     */
    fun pushZones(context: Context, provider: Class<*>, key: String, bitmap: Bitmap, zones: List<TapZone>, w0: Float, h0: Float, requestBase: Int): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 31) return false
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, provider))
        if (ids.isEmpty()) return true
        val sized = ids.map { id -> id to sizes(context, manager.getAppWidgetOptions(id)) }
        if (sized.any { it.second.isEmpty() }) return false
        for ((id, sizes) in sized) {
            // one click intent per zone and copy, told apart by its data (the extras alone do not make a new one)
            // kept while the zone means the same, so a stream of frames (the tilting aquarium) does not ask the system for each one again
            val taps = zones.mapIndexed { i, z ->
                val uri = "inkzone://$key/$id/$i"
                val what = Triple(z.id, z.tx, z.ty)
                zoneTaps[uri]?.takeIf { it.first == what }?.second ?: PendingIntent.getBroadcast(
                    context, requestBase,
                    Intent(context, provider).setAction(ACTION_ZONE).setData(Uri.parse(uri))
                        .putExtra(EXTRA_ZONE, z.id).putExtra(EXTRA_X, z.tx).putExtra(EXTRA_Y, z.ty),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ).also { zoneTaps[uri] = what to it }
            }
            fun layout(size: android.util.SizeF) = RemoteViews(context.packageName, R.layout.widget_zones).apply {
                setImageViewBitmap(R.id.image, bitmap)
                removeAllViews(R.id.zones)
                val s = minOf(size.width / w0, size.height / h0)
                val ox = (size.width - s * w0) / 2f
                val oy = (size.height - s * h0) / 2f
                zones.forEachIndexed { i, z ->
                    // only the part inside the drawing (a hit box may stick out past its edge)
                    val x0 = z.x.coerceIn(0f, w0); val y0 = z.y.coerceIn(0f, h0)
                    val x1 = (z.x + z.w).coerceIn(0f, w0); val y1 = (z.y + z.h).coerceIn(0f, h0)
                    if (x1 - x0 < 0.5f || y1 - y0 < 0.5f) return@forEachIndexed
                    val dip = android.util.TypedValue.COMPLEX_UNIT_DIP
                    val zone = RemoteViews(context.packageName, R.layout.ink_zone)
                    zone.setViewLayoutMargin(R.id.zone, RemoteViews.MARGIN_LEFT, ox + x0 * s, dip)
                    zone.setViewLayoutMargin(R.id.zone, RemoteViews.MARGIN_TOP, oy + y0 * s, dip)
                    zone.setViewLayoutWidth(R.id.zone, (x1 - x0) * s, dip)
                    zone.setViewLayoutHeight(R.id.zone, (y1 - y0) * s, dip)
                    zone.setOnClickPendingIntent(R.id.zone, taps[i])
                    addView(R.id.zones, zone)
                }
            }
            val views = if (sizes.size == 1) layout(sizes[0]) else RemoteViews(sizes.take(16).associateWith { layout(it) })
            manager.updateAppWidget(id, views)
        }
        return true
    }

    /**
     * The sizes (dp) a copy of the widget is shown at: as the home screen lists them, or, when it does
     * not, the one for the way the phone is held now (portrait: least width × most height).
     */
    private fun sizes(context: Context, options: android.os.Bundle): List<android.util.SizeF> {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            @Suppress("DEPRECATION")
            val listed = options.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            val good = listed?.filter { it.width > 0f && it.height > 0f }?.distinct()
            if (!good.isNullOrEmpty()) return good
        }
        val portrait = context.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val w = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val h = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return if (w > 0 && h > 0) listOf(android.util.SizeF(w.toFloat(), h.toFloat())) else emptyList()
    }

    /** The middle of tap cell [cell] (0..15), in the drawing's units. */
    fun cellPoint(cell: Int, w0: Float, h0: Float) = floatArrayOf((cell % 4 + 0.5f) * w0 / 4f, (cell / 4 + 0.5f) * h0 / 4f)

    /** Draws [ink] at the moment [env] describes. */
    fun picture(ink: Ink, env: FloatArray, w0: Float, h0: Float, scale: Float = 2f): Bitmap {
        val bmp = Bitmap.createBitmap((w0 * scale).toInt(), (h0 * scale).toInt(), Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(scale, scale)
        ink.toCanvas(cv, env, regular, light)
        return bmp
    }

    /** A home-screen touch at ([x], [y]) pixels, in the drawing's units (null if the widget is not there). */
    fun docPoint(context: Context, provider: Class<*>, x: Float, y: Float, w0: Float, h0: Float): FloatArray? {
        val manager = AppWidgetManager.getInstance(context)
        val id = manager.getAppWidgetIds(ComponentName(context, provider)).firstOrNull() ?: return null
        val options = manager.getAppWidgetOptions(id)
        val density = context.resources.displayMetrics.density
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) * density
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) * density
        if (w <= 0f || h <= 0f) return null
        val s = minOf(w / w0, h / h0)
        return floatArrayOf((x - (w - s * w0) / 2f) / s, (y - (h - s * h0) / 2f) / s)
    }

    /** A feel: (when in seconds, how long in ms, how strong 1..255). [alarm]: may play from the background. */
    fun buzz(context: Context, hits: List<Triple<Float, Long, Int>>, alarm: Boolean = false) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator() || hits.isEmpty()) return
        val timings = ArrayList<Long>()
        val amps = ArrayList<Int>()
        var clock = 0L
        for ((at, ms, amp) in hits.sortedBy { it.first }) {
            val start = (at * 1000).toLong()
            if (start > clock) { timings += start - clock; amps += 0 }
            timings += ms; amps += amp
            clock = maxOf(clock, start) + ms
        }
        val effect = VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1)
        if (alarm && android.os.Build.VERSION.SDK_INT >= 33) vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else vibrator.vibrate(effect)
    }

    fun click(context: Context, amp: Int = 170) = buzz(context, listOf(Triple(0f, 12L, amp)))
}
