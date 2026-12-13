package n7.fidgetwidgets.real

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.creation.ceil
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import java.util.Calendar

private fun assetFrames(context: Context, pattern: String, n: Int): List<Bitmap> =
    (0 until n).map { i -> context.assets.open(pattern.format(i)).use { BitmapFactory.decodeStream(it) } }

/** Back and forth through n frames at [fps]: an index 0..n-1 from the clock. */
private fun pingPong(t: X, n: Int, fps: Float): X = abs((n7.fidgetwidgets.ink.floor(t * fps) % (2f * n - 2f)) - (n - 1f))

object Real {
    private fun prefs(context: Context) = context.getSharedPreferences("real", Context.MODE_PRIVATE)
    fun haptics(context: Context, key: String) = prefs(context).getBoolean("haptics_$key", true)
    fun setHaptics(context: Context, key: String, v: Boolean) = prefs(context).edit().putBoolean("haptics_$key", v).apply()
    /**
     * The island's level to show for testing (0: it grows by itself). It lasts [ISLAND_DAY_MINUTES] and then goes back to
     * "сам" by itself: left on, it froze the island for a week and it never went bare (the owner, 14.12.2026).
     */
    fun islandDay(context: Context): Int {
        if (!n7.fidgetwidgets.engine.WidgetEngine.debug(context)) return 0
        val p = prefs(context)
        val v = p.getInt("island_day", 0)
        if (v > 0 && System.currentTimeMillis() - p.getLong("island_day_at", 0L) > ISLAND_DAY_MINUTES * 60_000L) { setIslandDay(context, 0); return 0 }
        return v
    }
    fun setIslandDay(context: Context, v: Int) {
        val p = prefs(context)
        val was = p.getInt("island_day", 0)
        p.edit().putInt("island_day", v).putLong("island_day_at", System.currentTimeMillis()).putInt("island_seen", 0).apply()
        // back to "сам": the count goes on from the level that was shown, from now (not from a week-old reading)
        if (v == 0 && was > 0) IslandDef.restart(context, was.toFloat())
    }
    const val ISLAND_DAY_MINUTES = 10
    /** The last day whose new cards have been popped up by a tap. */
    fun islandSeen(context: Context) = prefs(context).getInt("island_seen", 0)
    fun setIslandSeen(context: Context, v: Int) = prefs(context).edit().putInt("island_seen", v).apply()
    /** Days the island has been growing (from the first time it was shown). */
    fun islandDays(context: Context): Int {
        val p = prefs(context)
        var first = p.getLong("island_first", 0L)
        if (first == 0L) { first = System.currentTimeMillis(); p.edit().putLong("island_first", first).apply() }
        // whole calendar days: the island is a day older after every midnight
        fun dayStart(ms: Long) = java.util.Calendar.getInstance().apply { timeInMillis = ms; set(java.util.Calendar.HOUR_OF_DAY, 12); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
        return Math.round((dayStart(System.currentTimeMillis()) - dayStart(first)) / 86_400_000.0).toInt() + 1
    }
}

// =====================================================================================================
/**
 * The candle timer, 2×2: a candle drawn by a shader that the phone runs on its GPU into frames.
 * Tap: light it (the countdown starts), tap: pause, tap when it is out: light again. It burns down
 * with the time (the frames are drawn for how far it has burnt each time the widget is sent).
 */
