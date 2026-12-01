package n7.fidgetwidgets.real

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

/**
 * The island's honest count of rest: it reads from the system when the screen was on and when it was
 * off (usage access, which the owner of the phone grants once in the settings), so that time spent in
 * any app counts as time in the phone, and only a dark screen counts as rest.
 *
 * While the screen is off a card stands up every [OFF_MINUTES]; while it is on, one folds down every
 * [ON_MINUTES]: half an hour of rest grows the whole island, half an hour in the phone clears it.
 * Nothing runs in between: the level is worked out from the screen's history whenever it is asked for.
 */
object IslandRest {
    const val OFF_MINUTES = 1f   // half an hour of rest grows the whole island (the owner, 29.11.2026)
    const val ON_MINUTES = 1f
    private const val FULL = 30f

    private fun prefs(context: Context) = context.getSharedPreferences("island_rest", Context.MODE_PRIVATE)

    /** The owner asked for the honest count (the switch in the widget's settings). */
    fun wanted(context: Context) = prefs(context).getBoolean("wanted", false)
    fun setWanted(context: Context, value: Boolean) = prefs(context).edit().putBoolean("wanted", value).apply()

    /** The system lets this app read the screen's history. */
    fun allowed(context: Context): Boolean = try {
        val ops = context.getSystemService(AppOpsManager::class.java)
        ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (t: Throwable) { false }

    fun on(context: Context) = wanted(context) && allowed(context)

    /** The system's page where the access is granted. */
    fun settings(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * How many cards stand now. The level and the screen's state are kept as of the last reading; the
     * screen's switches since then are read from the system and the level is carried through them.
     */
    fun level(context: Context): Float {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val lit = context.getSystemService(PowerManager::class.java)?.isInteractive ?: true
        if (!p.contains("at")) { p.edit().putFloat("level", IslandDef.START).putLong("at", now).putBoolean("lit", lit).apply(); return IslandDef.START }
        var level = p.getFloat("level", IslandDef.START)
        var from = p.getLong("at", now)
        var wasLit = p.getBoolean("lit", true)
        fun carry(to: Long) {
            val minutes = (to - from).coerceAtLeast(0L) / 60000f
            level = (if (wasLit) level - minutes / ON_MINUTES else level + minutes / OFF_MINUTES).coerceIn(0f, FULL)
            from = to
        }
        try {
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now)
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> { carry(e.timeStamp); wasLit = true }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> { carry(e.timeStamp); wasLit = false }
                }
            }
        } catch (t: Throwable) { android.util.Log.w("IslandRest", "no screen history", t) }
        carry(now)
        p.edit().putFloat("level", level).putLong("at", now).putBoolean("lit", lit).apply()
        return level
    }

    /** Starts the count again at [level], from now (the island was just put on the home screen). */
    fun reset(context: Context, level: Float) {
        val lit = context.getSystemService(PowerManager::class.java)?.isInteractive ?: true
        prefs(context).edit().putFloat("level", level).putLong("at", System.currentTimeMillis()).putBoolean("lit", lit).putFloat("shown", level).apply()
    }

    /** The level the widget last showed (so the next one makes the cards rise or fold from there). */
    fun shown(context: Context, fallback: Float) = prefs(context).getFloat("shown", fallback)
    fun setShown(context: Context, level: Float) = prefs(context).edit().putFloat("shown", level).apply()
}
