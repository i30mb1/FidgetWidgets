package n7.fidgetwidgets.sick

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import n7.fidgetwidgets.engine.DotFont
import n7.fidgetwidgets.engine.ScreenFx
import kotlin.math.min
import kotlin.math.sin

/**
 * «Против залипания» (asked for in the form, 02.12.2026; the owner chose "feeds only", 15.12.2026): too long in a row in
 * TikTok and the like, and the seasick face comes up from the bottom of the screen and throws up over the app; then again,
 * sooner and sooner, until the feeds are left alone for [BREAK_MIN] minutes. Off until switched on in the widget's settings.
 *
 * The service that draws the widget ([n7.fidgetwidgets.liquid.LiquidService]) looks every [LOOK_MS] while the screen is on.
 */
object Doomscroll {
    private const val TAG = "Doomscroll"

    /** Minutes in a row it puts up with. */
    val LIMITS = listOf(15, 30, 60, 100)
    /** So many minutes out of the feeds and the count starts again. */
    const val BREAK_MIN = 5
    private const val LOOK_MS = 15_000L
    /** How far back the first look goes: longer than the longest limit. */
    private const val BACK_MS = 3 * 3600_000L

    private val FEEDS = setOf(
        "com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme",
        "com.google.android.youtube", "app.revanced.android.youtube", "app.rvx.android.youtube", "ru.rutube.app",
        "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona",
        "com.vkontakte.android", "com.vk.vkvideo", "ru.ok.android", "com.facebook.katana", "com.facebook.lite",
        "com.twitter.android", "com.reddit.frontpage", "com.pinterest", "com.snapchat.android", "video.like",
        "ru.zen.android", "com.yandex.zen",
    )

    private fun prefs(context: Context) = context.getSharedPreferences("doomscroll", Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("on", false)
    fun setEnabled(context: Context, value: Boolean) = prefs(context).edit().putBoolean("on", value).apply()
    fun limit(context: Context) = prefs(context).getInt("limit", 30).takeIf { it in LIMITS } ?: 30
    fun setLimit(context: Context, value: Int) = prefs(context).edit().putInt("limit", value).apply()

    /** Debug self-check only (AdventCheck `--el doomlimit <ms>`): a short limit, so the whole way can be tried in a minute. */
    @Volatile var testLimitMs = 0L

    /** The count alone, without the phone (tested in DoomscrollTest). All times in ms. */
    class Meter(private val breakMs: Long = BREAK_MIN * 60_000L) {
        private var inFeed = false
        private var since = 0L
        private var spent = 0L
        private var last = 0L
        /** Times it has thrown up in this sitting. */
        var times = 0; private set

        /** From [at] on a feed is in front, or not (another app, the screen off). */
        fun front(feed: Boolean, at: Long) {
            if (feed == inFeed) return
            if (!feed) spent += at - since
            else if (at - since >= breakMs) { spent = 0L; times = 0 }
            inFeed = feed
            since = at
        }

        /** Time in the feeds in this sitting. */
        fun total(now: Long) = spent + if (inFeed) now - since else 0L

        /** Time to throw up: the limit is over, a feed is open, and it has been quiet long enough since the last time. */
        fun due(now: Long, limitMs: Long) = inFeed && total(now) >= limitMs && (times == 0 || now - last >= gap(times))

        fun thrown(now: Long) { times++; last = now }

        companion object {
            /** The wait after the [n]th time: 5 minutes, 4, 3, 2, then every minute. */
            fun gap(n: Int) = maxOf(6 - n, 1) * 60_000L
        }
    }

    /** Looks now and then at what is open; main thread. */
    class Watch {
        private var meter = Meter()
        /** The time of the last event read; 0 = nothing read yet. */
        private var read = 0L
        private var next = 0L

        fun look(context: Context, uptime: Long) {
            if (uptime < next) return
            next = uptime + LOOK_MS
            if (!enabled(context) || !ScreenFx.usageAllowed(context)) { read = 0L; return }
            val now = System.currentTimeMillis()
            try { read(context, now) } catch (t: Throwable) { Log.w(TAG, "no usage events", t); return }
            val limit = testLimitMs.takeIf { it > 0L } ?: (limit(context) * 60_000L)
            if (!meter.due(now, limit)) return
            val minutes = (meter.total(now) / 60_000L).toInt()
            // not shown (a call, no permission): the next look tries again
            if (show(context, minutes, meter.times)) { meter.thrown(now); Log.i(TAG, "$minutes min in the feeds, time ${meter.times}") }
        }

        private fun read(context: Context, now: Long) {
            val from = if (read == 0L || now < read) { meter = Meter(); now - BACK_MS } else read + 1
            read = maxOf(from, read)
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now) ?: return
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> meter.front(e.packageName in FEEDS, e.timeStamp)
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN, UsageEvents.Event.DEVICE_SHUTDOWN -> meter.front(false, e.timeStamp)
                }
                // the last event's own time, not now: one that is written a moment late is not missed
                read = maxOf(read, e.timeStamp)
            }
        }
    }

    /** Throws up over whatever is open, with "[minutes] МИН" over the face; [times] before it: the more, the messier. */
    fun show(context: Context, minutes: Int, times: Int): Boolean =
        ScreenFx.show(context, kind = "doomscroll", over = true) { scene(context, minutes, times) }

    fun scene(context: Context, minutes: Int, times: Int): ScreenFx.Scene =
        Scene(Seasick.hero(context), SickInk.ALL[Seasick.ink(context)], minutes, min(1f + times * 0.15f, 1.6f), (System.currentTimeMillis() % 100_000).toInt())

    /** The face comes up from below with the count on a dot board, throws up over the glass, and goes down again. */
    private class Scene(hero: Int, private val ink: SickInk, minutes: Int, private val dose: Float, private val seed: Int) : ScreenFx.Scene {
        private val words = "$minutes МИН"
        private val face = Seasick(hero)
        private val scene = SickScene()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var splash: SickSplash? = null
        private var before = 0f
        override val duration = RISE + 5.2f

        override fun draw(c: Canvas, t: Float, width: Int, height: Int) {
            val size = min(width, height) * 0.42f
            val rest = height - size * 1.22f
            val left = (width - size) / 2f
            val glass = splash ?: face.mouth().let { (mx, my) ->
                SickSplash(Rect(left.toInt(), rest.toInt(), (left + size).toInt(), (rest + size).toInt()), mx, my, seed, ink, dose)
            }.also { splash = it }
            // up on a spring (it overshoots a little), down again while the glass dries
            val p = (t / 0.55f).coerceIn(0f, 1f) - 1f
            val up = 1f + 2.7f * p * p * p + 1.7f * p * p
            val down = ((t - duration + 1.1f) / 0.6f).coerceIn(0f, 1f).let { it * it }
            val board = size * 0.36f
            val y = rest + (1f - up + down) * (height - rest + board)
            // its eyes spin and it sways; held just short of throwing up on its own card: the splash does that over the glass
            face.queasy()
            face.step(sin(t * 7f) * 0.45f, sin(t * 11f) * 0.2f, (t - before).coerceIn(0f, 0.05f))
            before = t
            if (y < height) {
                c.save()
                c.translate(left, y)
                scene.draw(c, size.toInt(), size.toInt(), face)
                c.restore()
            }
            if (t > RISE) glass.draw(c, t - RISE, width, height)
            // over the splats: the count stays readable
            if (y - board < height) board(c, left, y, size)
        }

        override fun touch(x: Float, y: Float, action: Int, t: Float) { if (t > RISE) splash?.touch(x, y, action, t - RISE) }

        /** The dot board over the face: the same dark card, the same dots. */
        private fun board(c: Canvas, left: Float, top: Float, size: Float) {
            val pitch = size / (DotFont.columns(words) + 6f)
            val h = pitch * (DotFont.ROWS + 5f)
            val y = top - h - size * 0.05f
            paint.color = 0xFF141416.toInt()
            c.drawRoundRect(left, y, left + size, y + h, h * 0.35f, h * 0.35f, paint)
            paint.color = 0xFFF4F4F5.toInt()
            DotFont.forEachDot(words) { col, row -> c.drawCircle(left + (col + 3.5f) * pitch, y + (row + 3f) * pitch, pitch * 0.42f, paint) }
        }

        private companion object { const val RISE = 0.9f }
    }
}
