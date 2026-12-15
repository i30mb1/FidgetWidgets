package n7.fidgetwidgets.engine

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager

/**
 * A widget cannot draw outside its own rectangle. For a few seconds of a big moment (the farm's herd running in
 * from all over the screen, the seasick face throwing up over the whole glass) the app lays a clear window over the
 * home screen, draws the moment on it in screen pixels, and takes it away. It needs "display over other apps"
 * ([allowed]); without it the widget plays its moment inside itself, as before.
 *
 * The window takes no focus and only shows while the screen is on and unlocked. It catches the touches of those few
 * seconds and hands them to the scene to play with (wipe the sick off, bump an animal): Android draws a window that lets
 * touches through at most 80 % opaque, and the herd looked like ghosts. However the drawing goes, the window is taken away a second after the moment's end.
 */
object ScreenFx {
    private const val TAG = "ScreenFx"

    /** One moment drawn over the screen: [draw] gets the seconds since it began and the screen's size in pixels. */
    interface Scene {
        val duration: Float
        fun draw(c: Canvas, t: Float, width: Int, height: Int)
        /** A finger on the moment (screen pixels, [t] seconds in, [action] a MotionEvent action): it plays with the scene. */
        fun touch(x: Float, y: Float, action: Int, t: Float) {}
    }

    fun permitted(context: Context) = Settings.canDrawOverlays(context)

    /** The page in the phone's settings where "display over other apps" is turned on for this app. */
    fun askIntent(context: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun prefs(context: Context) = context.getSharedPreferences("screen_fx", Context.MODE_PRIVATE)

    /** The person's choice (the widgets' settings): over any app, or only over the home screen (the default). */
    fun everywhere(context: Context) = prefs(context).getBoolean("everywhere", false)
    fun setEverywhere(context: Context, value: Boolean) = prefs(context).edit().putBoolean("everywhere", value).apply()

    /** The person's own switch (the widgets' settings): turning it off needs no trip to the system's settings. */
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", true)
    fun setEnabled(context: Context, value: Boolean) = prefs(context).edit().putBoolean("enabled", value).apply()

    /** All that decides how the settings rows look: the page is laid out again when it changes (back from the system's settings). */
    fun settingsKey(context: Context) = listOf(permitted(context), enabled(context), everywhere(context), usageAllowed(context), exactAllowed(context))

    /** Exact alarms (Android 14+ has them off until the person turns them on): a moment at an exact time (the farm's herd) needs them. */
    fun exactAllowed(context: Context): Boolean = android.os.Build.VERSION.SDK_INT < 31 || try {
        context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == true
    } catch (t: Throwable) { false }

    fun exactIntent(context: Context) = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The system lets this app read which app is open (usage access), which "only over the home screen" needs. */
    fun usageAllowed(context: Context): Boolean = try {
        val ops = context.getSystemService(android.app.AppOpsManager::class.java)
        ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName) == android.app.AppOpsManager.MODE_ALLOWED
    } catch (t: Throwable) { false }

    fun usageIntent() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * The home screen is in front right now: the last app the system saw come to the front is the launcher. Without
     * usage access this cannot be known, and the answer is no (better no moment than one over a banking app).
     */
    fun onHome(context: Context): Boolean {
        if (!usageAllowed(context)) return false
        val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName ?: return false
        return try {
            val now = System.currentTimeMillis()
            val events = context.getSystemService(android.app.usage.UsageStatsManager::class.java).queryEvents(now - 3600_000L, now)
            val e = android.app.usage.UsageEvents.Event()
            var front: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                if (e.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) front = e.packageName
            }
            Log.i(TAG, "in front: $front (home $home)")
            front == home
        } catch (t: Throwable) { Log.w(TAG, "no usage events", t); false }
    }

    /** A call (phone or messenger) is going on: no moment then, it must never cover "answer" or "hang up". */
    private fun inCall(context: Context): Boolean {
        val mode = context.getSystemService(android.media.AudioManager::class.java)?.mode ?: return false
        return mode == android.media.AudioManager.MODE_IN_CALL || mode == android.media.AudioManager.MODE_IN_COMMUNICATION ||
            mode == android.media.AudioManager.MODE_RINGTONE || mode == android.media.AudioManager.MODE_CALL_SCREENING
    }

    /**
     * Whether a moment may be shown right now, and how: null = not (no permission, screen off or locked, a call, or not
     * the home screen when only that was chosen); true = over the home screen, playing with the finger; false = over
     * another app ("everywhere"), letting every touch through to it. [over]: the moment is meant for other apps and has its
     * own switch (sick/Doomscroll.kt), so this one's two settings do not count.
     */
    fun allowed(context: Context, over: Boolean = false): Boolean? {
        if (!(over || enabled(context)) || !permitted(context)) return null
        val power = context.getSystemService(PowerManager::class.java)
        val lock = context.getSystemService(KeyguardManager::class.java)
        if (power?.isInteractive != true || lock?.isKeyguardLocked == true || inCall(context)) return null
        if (onHome(context)) return true
        return if (over || everywhere(context)) false else null
    }

    private var current: Layer? = null

    /** Plays [scene] over the screen from [startAt] seconds in. False when it may not ([allowed]). Any thread. */
    private val lastShown = HashMap<String, Long>()

    /**
     * Plays [scene] over the screen from [startAt] seconds in. False when it may not ([allowed]), or when a moment of the
     * same [kind] was shown less than [every] seconds ago (it must stay a treat, not a nuisance). Any thread.
     */
    fun show(context: Context, startAt: Float = 0f, kind: String = "", every: Float = 0f, over: Boolean = false, scene: () -> Scene): Boolean {
        val touchable = allowed(context, over) ?: return false
        val now = SystemClock.elapsedRealtime()
        synchronized(lastShown) {
            val before = lastShown[kind]
            if (every > 0f && before != null && now - before < every * 1000) return false
            lastShown[kind] = now
        }
        // the scene (its pictures) is made only now that it will be shown
        val made = try { scene() } catch (t: Throwable) { Log.w(TAG, "no scene", t); return false }
        val app = context.applicationContext
        main.post {
            try { open(app, made, startAt, touchable) } catch (t: Throwable) { Log.w(TAG, "no overlay", t) }
        }
        return true
    }

    /** No window lives longer than this, whatever a scene says (seconds). */
    private const val MAX_SECONDS = 8f
    private val main = Handler(Looper.getMainLooper())

    /**
     * The window over the screen. It takes the screen's touches, so it must never outstay its moment: it goes when the
     * moment ends (drawn or touched past the end), when drawing or touching throws, and in any case [MAX_SECONDS] + 1 s
     * after it opened, on the app's own main-thread timer (not the view's, which only runs once the view is attached).
     */
    @SuppressLint("ViewConstructor")
    private class Layer(context: Context, val scene: Scene, startAt: Float, val done: (Layer) -> Unit) : View(context) {
        private val begin = SystemClock.uptimeMillis() - (startAt * 1000).toLong()
        private val where = IntArray(2)
        val length = scene.duration.coerceIn(0f, MAX_SECONDS)
        private fun now() = (SystemClock.uptimeMillis() - begin) / 1000f

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
            val t = now()
            if (t >= length) { done(this); return false }
            try { scene.touch(event.rawX, event.rawY, event.actionMasked, t) } catch (e: Throwable) { Log.w(TAG, "touch failed", e); done(this) }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            val t = now()
            if (t >= length) { done(this); return }
            try {
                // the scene draws in screen pixels; this window may start a little below the top (a status bar it was kept out of)
                getLocationOnScreen(where)
                val w = resources.displayMetrics.widthPixels.coerceAtLeast(width)
                val h = resources.displayMetrics.heightPixels.coerceAtLeast(height + where[1])
                canvas.save()
                canvas.translate(-where[0].toFloat(), -where[1].toFloat())
                scene.draw(canvas, t, w, h)
                canvas.restore()
            } catch (e: Throwable) { Log.w(TAG, "drawing failed", e); done(this); return }
            postInvalidateOnAnimation()
        }
    }

    /** Takes [layer] away. Should the system refuse, it is made invisible and lets every touch through, so it can never block the phone. */
    private fun close(wm: WindowManager, layer: Layer) {
        if (current === layer) current = null
        try { wm.removeView(layer); return } catch (t: Throwable) { Log.w(TAG, "could not remove the window", t) }
        try {
            val p = layer.layoutParams as? WindowManager.LayoutParams ?: return
            p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            p.alpha = 0f
            wm.updateViewLayout(layer, p)
        } catch (t: Throwable) { Log.w(TAG, "could not even hide the window", t) }
    }

    private fun open(context: Context, scene: Scene, startAt: Float, touchable: Boolean) {
        val wm = context.getSystemService(WindowManager::class.java) ?: return
        current?.let { close(wm, it) }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                // over another app every touch goes through to it (Android then draws the window at most 80 % opaque)
                (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            title = "ScreenFx"
        }
        var closed = false
        lateinit var layer: Layer
        val shut = Runnable { if (!closed) { closed = true; close(wm, layer) } }
        layer = Layer(context, scene, startAt) { main.post(shut) }
        if (layer.length - startAt <= 0f) return
        // the timer first: whatever happens to the window from here on, it is gone in time
        main.postDelayed(shut, ((layer.length - startAt + 1f) * 1000).toLong())
        try { wm.addView(layer, params) } catch (t: Throwable) { closed = true; main.removeCallbacks(shut); throw t }
        current = layer
        Log.i(TAG, "showing ${scene.javaClass.simpleName} from $startAt s")
    }
}

/**
 * Where a widget sits on the screen, as the home screen last told it with a tap (the intent's source bounds).
 * The moments of [ScreenFx] fly from there or into it.
 */
object WidgetSpot {
    private fun prefs(context: Context) = context.getSharedPreferences("widget_spot", Context.MODE_PRIVATE)

    fun remember(context: Context, key: String, bounds: Rect?) {
        if (bounds == null || bounds.isEmpty) return
        prefs(context).edit().putString(key, bounds.flattenToString()).putLong("$key.at", System.currentTimeMillis()).apply()
    }

    /** The widget was taken off or got a new size: its old place is no use. */
    fun forget(context: Context, key: String) = prefs(context).edit().remove(key).remove("$key.at").apply()

    fun of(context: Context, key: String): Rect? = prefs(context).getString(key, null)?.let { Rect.unflattenFromString(it) }

    /** The last tapped of [keys] that has a place, with its key. */
    fun latest(context: Context, vararg keys: String): Pair<String, Rect>? =
        keys.mapNotNull { k -> of(context, k)?.let { Triple(k, it, prefs(context).getLong("$k.at", 0L)) } }
            .maxByOrNull { it.third }?.let { it.first to it.second }
}
