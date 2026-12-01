package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.bottle.BottleGuest
import n7.fidgetwidgets.bottle.BottlePhysics
import n7.fidgetwidgets.bottle.BottleScene
import n7.fidgetwidgets.bottle.BottleWidget
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ghost.Visits
import kotlin.math.abs

/**
 * Glitch's visit to the bottle flip, checked without the home screen (`AdventCheck --es guest bottle` calls [run]):
 *  - the visit's document is built (its formula checks run), its size, memory slots and load are logged;
 *  - a frame sheet of the classic picture across the visit goes to files/bottle_guest.png;
 *  - the document's memory is played by [DocSim] ([sim]): throws are blocked while he gets in, every throw stands while
 *    he sits inside (in both modes), he climbs out after his throws or a minute without one, and then the bottle is its
 *    own again. Log tag "AdventCheck" (the sim's checks: PASS/FAIL lines, the last one counts them).
 */
object BottleGuestCheck {
    private const val TAG = "AdventCheck"

    fun run(context: Context) {
        Visits.anywhere = true
        try {
            // each part on its own: one failing does not hide the others
            try { sheet(context) } catch (t: Throwable) { Log.e(TAG, "bottle sheet FAIL: ${t.javaClass.simpleName} ${t.message}", t) }
            try { docs() } catch (t: Throwable) { Log.e(TAG, "bottle docs FAIL: ${t.javaClass.simpleName} ${t.message}", t) }
            var pass = 0; var fail = 0
            try {
                sim { name, ok, seen -> if (ok) pass++ else fail++; Log.i(TAG, "bottle sim ${if (ok) "PASS" else "FAIL"} $name: $seen") }
            } catch (t: Throwable) { fail++; Log.e(TAG, "bottle sim FAIL: ${t.javaClass.simpleName} ${t.message}", t) }
            Log.i(TAG, "bottle sim done: $pass passed, $fail failed")
        } finally {
            Visits.anywhere = false
        }
    }

    /** Both documents (without him and with him), with what they cost. */
    private fun docs() {
        for ((name, spec) in listOf("plain" to null, "guest" to BottleGuest.Spec(0f, BottleGuest.HELPS, BottleGuest.ARRIVE, null),
            "guest rebuilt" to BottleGuest.Spec(70f, 0, 20f, 66f))) {
            for (mode in listOf(BottleScene.FLICK, BottleScene.METER)) {
                var cap: n7.fidgetwidgets.ink.InkDoc.Captured? = null
                BottleScene.capture = { cap = it }
                val bytes = try {
                    BottleScene.document(WidgetEngine.profile(), mode, BottlePhysics.Level.NORMAL, true, homeScreen = true, guest = spec, streak = 3, best = 9)
                } finally { BottleScene.capture = null }
                val f = cap!!.f
                val items = f.sumOf { it?.size ?: 0 }
                val load = f.size * items
                Log.i(TAG, "bottle doc $name mode $mode: ${bytes.size} bytes, ${f.size} slots, longest formula ${f.maxOf { it?.size ?: 0 }}, load $load" +
                    if (f.size > n7.fidgetwidgets.ink.InkDoc.MAX_SLOTS || load > n7.fidgetwidgets.ink.InkDoc.MAX_LOAD) " TOO HEAVY" else "")
            }
        }
    }

    /** The classic picture across the visit: the arrival, a throw he stands, the exit. */
    private fun sheet(context: Context) {
        val g = BottleGuest
        val up = 480f
        val th = BottlePhysics.Throw(up, g.forcedSpin(up))
        val shots = ArrayList<Triple<String, Pair<Float, Float>, BottleGuest.Frame>>()
        fun frame(gt: Float, xt: Float, sit: Boolean, flight: Float = -1f, landed: Float = -1f) = BottleGuest.Frame(gt, xt, sit, flight, landed, 100f + gt + xt.coerceAtLeast(0f))
        for (t in floatArrayOf(0.3f, 0.9f, 1.5f, 1.9f, 2.3f, 2.6f, 3.4f)) shots += Triple("in %.1f".format(t), 0f to 0f, frame(t, -1f, t >= g.ARRIVE))
        for (k in floatArrayOf(0.3f, 0.55f, 0.85f)) {
            val t = k * th.flight
            shots += Triple("flip %.0f%%".format(k * 100), BottleWidget.pose(th, t, BottlePhysics.Outcome.STAND), frame(6f, -1f, true, flight = k))
        }
        for (l in floatArrayOf(0.06f, 0.6f)) {
            shots += Triple("landed +%.2f".format(l), BottleWidget.pose(th, th.flight + l, BottlePhysics.Outcome.STAND), frame(6f, -1f, true, landed = l))
        }
        for (x in floatArrayOf(0.2f, 0.6f, 1.1f, 2.5f)) shots += Triple("out %.1f".format(x), 0f to 0f, frame(20f, x, false))
        val cell = 300
        val cols = 4
        val rows = (shots.size + cols - 1) / cols
        val sheet = Bitmap.createBitmap(cols * cell, rows * (cell + 24), Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.BLACK)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f }
        shots.forEachIndexed { i, (name, pose, fr) ->
            val bmp = BottleScene.render(cell, pose.first, pose.second, 2, 9, "", 0, 0.4f, BottlePhysics.Level.NORMAL, fr)
            val x = (i % cols) * cell.toFloat(); val y = (i / cols) * (cell + 24f)
            c.drawBitmap(bmp, x, y, null)
            c.drawText(name, x + 8f, y + cell + 19f, label)
        }
        val out = java.io.File(context.getExternalFilesDir(null), "bottle_guest.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "bottle guest sheet (${shots.size} frames): $out")
    }

    private fun sim(spec: BottleGuest.Spec?, mode: Int = BottleScene.METER, streak: Int = 0, best: Int = 0): DocSim {
        var cap: n7.fidgetwidgets.ink.InkDoc.Captured? = null
        BottleScene.capture = { cap = it }
        val bytes = try {
            BottleScene.document(WidgetEngine.profile(), mode, BottlePhysics.Level.NORMAL, true, homeScreen = true, guest = spec, streak = streak, best = best)
        } finally { BottleScene.capture = null }
        return DocSim(cap!!, bytes)
    }

    /** The meter's throw at the document's clock [t] (the same formula as the document's). */
    private fun meterThrow(t: Float) =
        BottlePhysics.flick(30f + (kotlin.math.sin(t * 1.7f - Math.PI.toFloat() / 2f) * 0.5f + 0.5f) * 390f, 0f, BottlePhysics.Level.NORMAL)

    /** Plays frames until the meter would give [want] (a miss, say, to see that he stands it anyway). */
    private fun waitMeter(s: DocSim, want: BottlePhysics.Outcome) {
        var n = 0
        while (meterThrow(s.t + 1f / 30f).outcome != want && n < 600) { s.frame(); n++ }
    }

    /**
     * Plays frames until the document itself judges the throw a tap would make as [res] (1 stands, 2 cap, 3 falls) on
     * two frames in a row. (The test's own meter formula is a few frames ahead of the document's chain of one-frame
     * steps, and a stand window on the meter is only ~5 frames wide at 30 fps: predicting from it missed the window.)
     */
    private fun waitDoc(s: DocSim, res: Float) {
        var n = 0; var run = 0
        while (run < 2 && n < 900) { s.frame(); n++; run = if (s[BottleScene.NEW_RES] == res) run + 1 else 0 }
    }

    /** Frames until the bottle is no longer busy (landed and settled: a miss may take 1.4 s of flight + 1.3 s). */
    private fun waitSettled(s: DocSim) {
        s.run(0.2f)
        var n = 0
        while (s[BottleScene.BUSY] != 0f && n < 150) { s.frame(); n++ }
        s.run(0.1f)
    }

    /** A tap (meter mode), then frames until the bottle has landed and settled. */
    private fun meterTap(s: DocSim) { s.tap(130f, 150f); s.frame(); waitSettled(s) }

    /** The memory as the sim checks it. */
    fun sim(check: (String, Boolean, String) -> Unit) {
        val g = BottleGuest
        val S = BottleScene
        // ---- without him: as before (and a new document starts from the app's streak)
        run {
            val s = sim(null, streak = 5, best = 9)
            s.run(0.2f)
            check("plain: starts from the app's streak", s[S.STREAK] == 5f && s[S.BEST] == 9f, "streak ${s[S.STREAK]}, best ${s[S.BEST]}")
            waitDoc(s, 3f)
            meterTap(s)
            check("plain: a miss is a miss", s[S.RESULT] == 3f && s[S.STREAK] == 0f, "result ${s[S.RESULT]}, streak ${s[S.STREAK]}")
            waitDoc(s, 1f)
            s.tap(130f, 150f); s.frame(); s.frame()
            check("plain: the app is told a real throw", s[S.META_UP] >= BottlePhysics.MIN_UP && s[S.META_SPIN] < g.FORCED, "up ${s[S.META_UP]}, spin ${s[S.META_SPIN]}")
            waitSettled(s)
            check("plain: a stand counts", s[S.RESULT] == 1f && s[S.STREAK] == 1f, "result ${s[S.RESULT]}, streak ${s[S.STREAK]}")
        }
        // ---- he comes, sits inside and stands two throws (meter: aimed at misses), then climbs out
        run {
            val s = sim(BottleGuest.Spec(0f, g.HELPS, g.ARRIVE, null))
            s.run(1.0f)
            s.tap(130f, 150f); s.frame(); s.frame()
            check("guest: no throw while he gets in", s[S.LAUNCH] == 0f && s[S.META_UP] == 0f, "launch ${s[S.LAUNCH]}, told up ${s[S.META_UP]}")
            s.run(2.4f)
            check("guest: then he sits inside", s[S.FORCE] == 1f && s[S.OPEN] == 1f, "force ${s[S.FORCE]}, open ${s[S.OPEN]}")
            for (n in 1..g.HELPS) {
                waitMeter(s, BottlePhysics.Outcome.FALL)
                s.tap(130f, 150f); s.frame(); s.frame()
                val told = s[S.META_SPIN]
                waitSettled(s)
                check("guest: throw $n (aimed at a miss) stands", s[S.RESULT] == 1f && s[S.STREAK] == n.toFloat() && s[S.HELPED] == n.toFloat(),
                    "result ${s[S.RESULT]}, streak ${s[S.STREAK]}, helped ${s[S.HELPED]}")
                check("guest: throw $n lands just past upright", abs(s[S.LAND_A] - g.LEAN) < 2f, "landing angle ${s[S.LAND_A]}")
                check("guest: throw $n is told to the app as his", told >= g.FORCED, "spin $told")
                if (n < g.HELPS) check("guest: still inside after throw $n", s[S.OUT_AT] == 0f && s[S.FORCE] == 1f, "out ${s[S.OUT_AT]}")
            }
            // settled (0.9 s after landing); past the cheer (1.5 s) he climbs out, and takes no throw meanwhile
            s.run(1.6f)
            check("guest: his throws done, he climbs out", s[S.OUT_AT] != 0f && s[S.FORCE] == 0f && s[S.OPEN] == 0f, "out ${s[S.OUT_AT]}, force ${s[S.FORCE]}, open ${s[S.OPEN]}")
            val launch = s[S.LAUNCH]
            s.tap(130f, 150f); s.frame(); s.frame()
            check("guest: no throw while he climbs out", s[S.LAUNCH] == launch, "launch $launch -> ${s[S.LAUNCH]}")
            s.run(g.EXIT)
            check("guest: gone, the bottle takes throws", s[S.OPEN] == 1f, "open ${s[S.OPEN]}")
            waitDoc(s, 3f)
            meterTap(s)
            check("guest: gone, a miss is a miss again", s[S.RESULT] == 3f && s[S.STREAK] == 0f, "result ${s[S.RESULT]}, streak ${s[S.STREAK]}")
        }
        // ---- a flick with him inside stands too
        run {
            val s = sim(BottleGuest.Spec(5f, 1, g.ARRIVE, null), mode = S.FLICK)
            s.run(0.5f)
            for (i in 0 until 6) { s.tap(130f, 200f - i * 45f); s.frame() }
            s.run(3f)
            check("guest flick: stands", s[S.RESULT] == 1f && s[S.HELPED] == 1f, "result ${s[S.RESULT]}, helped ${s[S.HELPED]}, launch ${s[S.LAUNCH]}")
            check("guest flick: lands just past upright", abs(s[S.LAND_A] - g.LEAN) < 2f, "landing angle ${s[S.LAND_A]}")
            check("guest flick: his one throw done, he climbs out", s[S.OUT_AT] != 0f, "out ${s[S.OUT_AT]}")
        }
        // ---- a minute without a throw: he climbs out himself
        run {
            val s = sim(BottleGuest.Spec(0f, g.HELPS, g.ARRIVE, null))
            s.run(g.ARRIVE + g.IDLE - 1f)
            check("guest idle: stays for a minute", s[S.OUT_AT] == 0f && s[S.FORCE] == 1f, "out ${s[S.OUT_AT]}")
            s.run(1.5f)
            check("guest idle: then climbs out", s[S.OUT_AT] != 0f && s[S.FORCE] == 0f, "out ${s[S.OUT_AT]}")
        }
        // ---- a document made again in the middle of his exit continues it
        run {
            val s = sim(BottleGuest.Spec(70f, 0, 20f, 68f))
            s.run(0.3f)
            val xt = s.t - s[S.OUT_AT]
            check("guest rebuilt: mid-exit, the exit goes on where it was", s[S.OUT_AT] != 0f && abs(xt - 2.3f) < 0.2f, "into the exit ${xt}s")
        }
        run {
            // made while he cheers his last throw: he stays until the planned moment, and takes no throw meanwhile
            val s = sim(BottleGuest.Spec(30f, 0, 20f, 31f))
            s.run(0.5f)
            check("guest rebuilt: cheering, still inside, no throw", s[S.OUT_AT] == 0f && s[S.FORCE] == 1f && s[S.OPEN] == 0f,
                "out ${s[S.OUT_AT]}, force ${s[S.FORCE]}, open ${s[S.OPEN]}")
            s.run(1f)
            check("guest rebuilt: then climbs out on time", s[S.OUT_AT] != 0f && abs(s.t - s[S.OUT_AT] - 0.5f) < 0.15f, "into the exit ${s.t - s[S.OUT_AT]}s")
        }
    }
}
