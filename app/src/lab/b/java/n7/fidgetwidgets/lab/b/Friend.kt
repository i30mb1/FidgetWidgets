package n7.fidgetwidgets.lab.b

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlin.random.Random

/**
 * Two phones paired through a server: what one tells the other. There is no server yet, so the
 * other phone is [BotFriend], a bot inside the app. A real link (a server with push messages)
 * implements [FriendLink] the same way and goes into [Friends.link]; the widgets do not change.
 */
sealed class FriendEvent {
    /** A rhythm knocked on the circle. */
    class Knock(val beats: List<Beat>) : FriendEvent()

    /**
     * Pops on the shared sheet [sheet]. A pop at a moment still to come is the friend's finger on its way
     * (the widget shows a red ring there until then); whoever is first on a bubble keeps it.
     */
    class Pops(val sheet: Int, val pops: List<Pop>) : FriendEvent()

    /** The sheet [sheet] is finished (all bubbles popped): both start the next one. */
    class SheetDone(val sheet: Int) : FriendEvent()
}

/** One beat: [o] seconds after the first one, at ([x], [y]) on the circle, each -1..1 of its radius. */
class Beat(val o: Float, val x: Float, val y: Float)

/** One bubble [cell] (0..59, row by row) popped at [at] (wall clock, ms). */
class Pop(val cell: Int, val at: Long)

fun interface FriendListener {
    fun onFriend(context: Context, event: FriendEvent)
}

interface FriendLink {
    /** True while the friend is not a person (the widget's page says so). */
    val isBot: Boolean

    /** Sends [event] to the friend. Answers come back to the listener, on the main thread. */
    fun send(context: Context, event: FriendEvent)

    fun setListener(listener: FriendListener?)

    /**
     * The app is awake for a paired widget on the home screen ([topic]: "knock" or "duo"; called from an alarm
     * every few minutes). A server link would look into its inbox here; the bot may knock or pop on its own.
     */
    fun awake(context: Context, topic: String)
}

/** The one link the widgets use, and where its events go. */
object Friends {
    val link: FriendLink by lazy {
        BotFriend.also { link ->
            link.setListener { context, event ->
                when (event) {
                    is FriendEvent.Knock -> KnockDef.fromFriend(context, event)
                    is FriendEvent.Pops, is FriendEvent.SheetDone -> DuoDef.fromFriend(context, event)
                }
            }
        }
    }

    const val ACTION_AWAKE = "n7.fidgetwidgets.lab.b.AWAKE"

    /** Wakes [provider] in a few minutes (inexact, only while the phone is awake), to call [FriendLink.awake]. */
    fun arm(context: Context, provider: Class<*>, requestCode: Int, minMinutes: Float, maxMinutes: Float) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val delay = (Random.nextFloat() * (maxMinutes - minMinutes) + minMinutes) * 60_000f
        val intent = PendingIntent.getBroadcast(context, requestCode, Intent(context, provider).setAction(ACTION_AWAKE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try { alarms.set(AlarmManager.RTC, System.currentTimeMillis() + delay.toLong(), intent) } catch (t: Throwable) { Log.w("Friends", "no alarm", t) }
    }

    fun disarm(context: Context, provider: Class<*>, requestCode: Int) {
        val intent = PendingIntent.getBroadcast(context, requestCode, Intent(context, provider).setAction(ACTION_AWAKE),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(intent)
        intent.cancel()
    }
}

/**
 * The friend while there is no server: answers a rhythm a couple of seconds later (often echoing it with a
 * twist, sometimes with one of its own), knocks on its own now and then, and pops bubbles in bursts at a
 * human pace, near its last one. It keeps its own copy of the sheet, as a server would.
 */
object BotFriend : FriendLink {
    override val isBot = true
    private var listener: FriendListener? = null
    private val main = Handler(Looper.getMainLooper())
    private val dice = Random(System.nanoTime())

    /** When the bot last knocked or was knocked to (wall clock, ms). */
    private var lastKnock = 0L

    // its copy of the shared sheet
    private var sheet = -1
    private val taken = BooleanArray(DuoDef.CELLS)
    private var lastCell = -1
    private var busyUntil = 0L

    override fun setListener(listener: FriendListener?) { this.listener = listener }

    private fun deliver(context: Context, event: FriendEvent, delayMs: Long = 0L) {
        val app = context.applicationContext
        main.postDelayed({ listener?.onFriend(app, event) }, delayMs)
    }

    override fun send(context: Context, event: FriendEvent) {
        when (event) {
            is FriendEvent.Knock -> {
                lastKnock = System.currentTimeMillis()
                // the friend "hears" it, thinks for a moment, answers
                deliver(context, FriendEvent.Knock(answer(event.beats)), (1500 + dice.nextInt(1100)).toLong())
            }
            is FriendEvent.Pops -> {
                follow(event.sheet)
                for (p in event.pops) if (p.cell in taken.indices) taken[p.cell] = true
                // you are popping: the friend joins in, most of the time
                if (dice.nextFloat() < 0.85f) burst(context, System.currentTimeMillis() + 1200 + dice.nextInt(1300))
            }
            is FriendEvent.SheetDone -> { if (event.sheet >= sheet) { sheet = event.sheet + 1; taken.fill(false); lastCell = -1; busyUntil = 0L } }
        }
    }

    override fun awake(context: Context, topic: String) {
        val now = System.currentTimeMillis()
        when (topic) {
            "knock" -> if (now - lastKnock > 90_000L && dice.nextFloat() < 0.7f) knockNow(context)
            "duo" -> if (dice.nextFloat() < 0.8f) burst(context, now + 1500)
        }
    }

    /** The friend knocks a rhythm of its own right now (also the page's "друг стучит" button). */
    fun knockNow(context: Context) {
        Friends.link   // makes sure the listener is in place
        lastKnock = System.currentTimeMillis()
        deliver(context, FriendEvent.Knock(own()))
    }

    /** The friend pops a burst right now (the page's button). */
    fun popNow(context: Context) { Friends.link; burst(context, System.currentTimeMillis() + 900, force = true) }

    // ---------------------------------------------------------------- rhythms

    private val steps = floatArrayOf(0.16f, 0.22f, 0.32f, 0.45f, 0.6f)

    private fun spot(): Pair<Float, Float> {
        val a = dice.nextFloat() * 6.2832f
        val r = kotlin.math.sqrt(dice.nextFloat()) * 0.85f
        return kotlin.math.cos(a) * r to kotlin.math.sin(a) * r
    }

    private fun own(): List<Beat> {
        val n = 3 + dice.nextInt(3)
        var o = 0f
        return List(n) { i ->
            if (i > 0) o += steps[dice.nextInt(steps.size)]
            val (x, y) = spot()
            Beat(o, x, y)
        }
    }

    /** Half the time your rhythm back with one more beat at the end (a game of echo), else one of its own. */
    private fun answer(yours: List<Beat>): List<Beat> {
        if (yours.size < 2 || yours.size >= KnockDef.MAX_BEATS || dice.nextFloat() < 0.5f) return own()
        val last = yours.last()
        val (x, y) = spot()
        return yours.map { Beat(it.o, -it.x, it.y) } + Beat(last.o + (yours[yours.size - 1].o - yours[yours.size - 2].o).coerceIn(0.16f, 0.6f), x, y)
    }

    // ---------------------------------------------------------------- bubbles

    private fun follow(s: Int) { if (s != sheet) { sheet = s; taken.fill(false); lastCell = -1; busyUntil = 0L } }

    private fun burst(context: Context, start: Long, force: Boolean = false) {
        if (sheet < 0) follow(DuoDef.sheetId(context))
        if (!force && start < busyUntil) return
        val free = taken.indices.filter { !taken[it] }.toMutableList()
        if (free.isEmpty()) return
        val n = minOf(free.size, 3 + dice.nextInt(5))
        var at = start
        val pops = ArrayList<Pop>()
        repeat(n) {
            val near = if (lastCell >= 0) free.filter { c -> kotlin.math.abs(c % 12 - lastCell % 12) <= 1 && kotlin.math.abs(c / 12 - lastCell / 12) <= 1 } else emptyList()
            val cell = (if (near.isNotEmpty() && dice.nextFloat() < 0.75f) near else free).random(dice)
            free.remove(cell); taken[cell] = true; lastCell = cell
            pops += Pop(cell, at)
            at += 250 + dice.nextInt(350)
        }
        busyUntil = at + 2000
        deliver(context, FriendEvent.Pops(sheet, pops))
    }
}
