package n7.fidgetwidgets.ghost

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import n7.fidgetwidgets.engine.ScreenFx

/**
 * When the home screen was in front, from the system's journal (needs usage access). Glitch goes visiting while nobody is
 * looking and waits there (the owner, 18.12.2026: «надо почаще, и да, можно пока не смотришь»): the home screen is opened for
 * a second or two, and a check every two minutes hardly ever met it. The launcher shows a new document only when it comes to
 * the front, so a scene begins when it is first seen, and a visit is counted from that moment.
 */
object HomeSight {
    /** The launcher came to the front ([on]) or left it (another app, the screen off). */
    class Step(val at: Long, val on: Boolean)

    /** When it was in front after [since], up to [now]. The [steps] may begin earlier: what was in front at [since] matters. */
    fun spans(steps: List<Step>, since: Long, now: Long): List<LongRange> = buildList {
        var from = -1L
        for (s in steps) {
            if (s.on) { if (from < 0L) from = s.at }
            else if (from >= 0L) { if (s.at > since) add(maxOf(from, since)..s.at); from = -1L }
        }
        if (from >= 0L && now >= from) add(maxOf(from, since)..now)
    }

    fun total(spans: List<LongRange>) = spans.sumOf { it.last - it.first }

    /** The same from the phone; null: it cannot be known. */
    fun since(context: Context, since: Long): List<LongRange>? {
        if (!ScreenFx.usageAllowed(context)) return null
        val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName ?: return null
        return try {
            val now = System.currentTimeMillis()
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(since - 3600_000L, now) ?: return null
            val e = UsageEvents.Event()
            val steps = ArrayList<Step>()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> steps.add(Step(e.timeStamp, e.packageName == home))
                    UsageEvents.Event.ACTIVITY_PAUSED -> if (e.packageName == home) steps.add(Step(e.timeStamp, false))
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> steps.add(Step(e.timeStamp, false))
                }
            }
            spans(steps, since, now)
        } catch (t: Throwable) { android.util.Log.w("Visits", "no usage events", t); null }
    }
}
