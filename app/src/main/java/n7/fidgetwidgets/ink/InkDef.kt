package n7.fidgetwidgets.ink

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.WidgetEngine
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * One widget drawn with [Ink]: its drawing, its document, and the app's own copy of its state
 * (which plays the feel on the home screen and drives the picture on older phones).
 */
abstract class InkDef(
    val key: String,
    val w: Float,
    val h: Float,
    val provider: Class<*>,
    private val requestBase: Int,
    private val touchAction: Int,
) {
    /** The live document; [homeScreen] = taps come back to the app. */
    abstract fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray

    /** The drawing as it is now, and the numbers it is drawn at (time [t], the app's clock), for older phones. */
    abstract fun ink(context: Context): Ink
    abstract fun env(context: Context, t: Float): FloatArray

    /** A tap at ([x], [y]) drawing units, from the home screen or a tap cell. */
    open fun tap(context: Context, x: Float, y: Float) {}

    /**
     * Android 12-15: where the picture takes taps, so each target of the game can be hit (null: the
     * old 4 × 4 grid of tap cells). Asked again with every picture sent, so the zones can follow the
     * state (a question shown, a fish moved). See [TapZone].
     */
    open fun tapZones(context: Context): List<TapZone>? = null

    /** A tap on a zone of [tapZones] with an [id] of 0 and up; zones without one are taps at ([x], [y]). */
    open fun zoneTapped(context: Context, id: Int, x: Float, y: Float) = tap(context, x, y)

    /** A home-screen tap that also brings the numbers the document keeps in its [InkDoc.build] `extra` slots. */
    open fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = tap(context, x, y)

    /** True for a widget that changes with the day (something new arrives, the day's plan): it is sent again just after midnight. */
    open val daily: Boolean = false

    /** True while the widget shows the time: the picture for older phones is then sent again every minute (the document tells the time itself). */
    open fun minutely(context: Context): Boolean = false

    /** True while a picture that will stand still is drawn (a tile in the app's list): a clock in it would only show a stale time, so it is left out. */
    // only for the thread that draws it: after an update the pictures for the launcher's list are drawn while the widgets are sent
    // again, and a flag seen by both left Glitch's clock out of the document on the home screen, for good (18.12.2026)
    protected val still: Boolean get() = stillOn === Thread.currentThread()
    @Volatile private var stillOn: Thread? = null

    /** False when the app must draw this widget itself even where the home screen could play its document (it needs the phone's sensors). */
    open fun playsItself(context: Context): Boolean = true

    /** A layout to wrap the document in (R.layout.widget_gesture...: the widget keeps vertical swipes), or null. */
    open val wrap: Int? = null

    /** For the debug self-check: named moments to draw (states, egg frames). */
    open fun samples(context: Context): List<Pair<String, FloatArray>> = listOf("сейчас" to env(context, now()))

    /** Older phones: keep sending frames while this is true. */
    open fun moving(t: Float): Boolean = false

    protected fun touchActionId() = touchAction

    /** The widget was taken off the home screen: its midnight and minute alarms stop. */
    fun stopAlarms(context: Context) {
        InkWidgets.cancel(context, provider, requestBase + 60, InkWidgets.ACTION_MIDNIGHT)
        InkWidgets.cancel(context, provider, requestBase + 61, InkWidgets.ACTION_MINUTE)
    }

    fun refresh(context: Context) {
        if (daily) InkWidgets.atMidnight(context, provider, requestBase + 60)
        if (documented(context)) {
            try {
                val bytes = document(context, WidgetEngine.profile(), homeScreen = true)
                InkWidgets.pushDocument(context, provider, key, bytes, touchAction, requestBase + 50, wrap)
                Log.i("InkDef", "$key: document ${bytes.size} bytes")
                return
            } catch (t: Throwable) {
                Log.e("InkDef", "$key: remote compose variant failed, falling back to classic", t)
            }
        }
        if (minutely(context)) InkWidgets.atNextMinute(context, provider, requestBase + 61)
        pushPicture(context)
    }

    /** True when the home screen plays this widget's document (Android 16+), false when the app sends pictures. */
    fun documented(context: Context) = playsItself(context) && WidgetEngine.useRemoteCompose(context) && Build.VERSION.SDK_INT >= 36

    /** The widget's size on the home screen changed: a picture's tap zones are laid out again (a document needs nothing). */
    fun resized(context: Context) { if (!documented(context)) pushPicture(context) }

    fun picture(context: Context, scale: Float = 2f): Bitmap = InkWidgets.picture(ink(context), env(context, now()), w, h, scale)

    fun preview(context: Context): Bitmap = synchronized(this) { stillOn = Thread.currentThread(); try { picture(context) } finally { stillOn = null } }

    /** One frame of the picture, for the service that draws the widgets the home screen cannot play. */
    fun pushFrame(context: Context, scale: Float = 1.5f) = pushPicture(context, scale)

    private fun pushPicture(context: Context, scale: Float = 2f) {
        val bitmap = picture(context, scale)
        val zones = if (Build.VERSION.SDK_INT >= 31) try { tapZones(context) } catch (t: Throwable) { Log.e("InkDef", "$key: tap zones failed", t); null } else null
        if (zones != null && InkWidgets.pushZones(context, provider, key, bitmap, zones, w, h, requestBase + 20)) return
        InkWidgets.pushPicture(context, provider, bitmap, requestBase, card = wrap == n7.fidgetwidgets.R.layout.widget_gesture)
    }

    /** From the home screen: pixels, turned into drawing units. */
    fun touched(context: Context, x: Float, y: Float, extra: FloatArray? = null) {
        val p = InkWidgets.docPoint(context, provider, x, y, w, h) ?: return
        if (extra != null && extra.isNotEmpty()) tapWith(context, p[0], p[1], extra) else tap(context, p[0], p[1])
    }

    /** From a tap cell of the picture. */
    fun cellTapped(context: Context, cell: Int) {
        val p = InkWidgets.cellPoint(cell, w, h)
        tap(context, p[0], p[1])
        play(context)
    }

    /** From a tap zone of the picture ([tapZones]). */
    fun zoneHit(context: Context, id: Int, x: Float, y: Float) {
        if (id >= 0) zoneTapped(context, id, x, y) else tap(context, x, y)
        play(context)
    }

    /** After a tap on the picture: frames while it moves, then the picture at rest. */
    private fun play(context: Context) {
        // the service draws it already, 25 times a second
        if (!playsItself(context) && n7.fidgetwidgets.liquid.LiquidService.running) return
        val mine = generation.incrementAndGet()
        thread(name = key) {
            while (generation.get() == mine && moving(now())) {
                pushPicture(context, 1.5f)
                Thread.sleep(70)
            }
            if (generation.get() == mine) pushPicture(context)
        }
    }

    private val generation = AtomicInteger()

    companion object {
        // counted from the app's start, not the phone's: in a float, seconds since a switch-on a week ago move in steps of 0.06 s
        // (clicks off the beat, springs in jerks, and a loop that added 0.012 never ended: 15.12.2026). It begins well above 0,
        // so that "0 = long ago" still holds. Not to be stored: it starts again with the app.
        private val start = SystemClock.elapsedRealtime() - 10_000_000L
        fun now() = (SystemClock.elapsedRealtime() - start) / 1000f
    }
}

/** The provider every [InkDef] widget uses: `class XWidget : InkProvider(XDef)`. */
open class InkProvider(private val def: InkDef) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = def.refresh(context)

    override fun onDisabled(context: Context) = def.stopAlarms(context)

    /** Taken off the home screen: its place, for moments over the whole screen (engine/ScreenFx.kt), is forgotten. */
    override fun onDeleted(context: Context, ids: IntArray) = n7.fidgetwidgets.engine.WidgetSpot.forget(context, def.key)

    /** A new size (or the phone turned, on a home screen that tells only one size): the tap zones move with the picture. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        n7.fidgetwidgets.engine.WidgetSpot.forget(context, def.key)   // a new size, maybe a new place: learnt again from the next tap
        def.resized(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == InkWidgets.ACTION_MIDNIGHT || intent.action == InkWidgets.ACTION_MINUTE) {
            // an alarm for a widget no longer on the home screen: do not set the next one
            return if (InkWidgets.placed(context, def.provider)) def.refresh(context) else def.stopAlarms(context)
        }
        if (intent.action == InkWidgets.ACTION_ZONE) {
            return def.zoneHit(context, intent.getIntExtra(InkWidgets.EXTRA_ZONE, -1), intent.getFloatExtra(InkWidgets.EXTRA_X, -1f), intent.getFloatExtra(InkWidgets.EXTRA_Y, -1f))
        }
        if (intent.action != InkWidgets.ACTION_TAP) return super.onReceive(context, intent)
        val cell = intent.getIntExtra(InkWidgets.EXTRA_CELL, -1)
        if (cell in 0 until 16) def.cellTapped(context, cell)
    }
}
