package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.route.RouteDef
import n7.fidgetwidgets.route.RouteGuest
import n7.fidgetwidgets.route.RouteSqDef
import java.io.File

/**
 * Debug only: Glitch's visit to «Маршрут» (route/RouteGuest.kt) checked without touching the home screen.
 *  - builds the visit's document for both sizes (and the plain one, to compare): bytes, memory slots and load
 *    (TOO HEAVY past InkDoc.MAX_SLOTS / MAX_LOAD; a formula past 32 items throws in the build);
 *  - plays the visit's memory in [RouteGuestSim] (PASS / FAIL lines under the tag DocSim);
 *  - draws the classic picture across the visit, played by the app's own copy on a test clock, into
 *    files/route_guest.png: row 1 the wide card repeating his way, row 2 the square one, row 3 the wide card with two
 *    mistakes (he shows the way again, then gives up).
 * Nothing is sent to the widgets, nothing buzzes, Glitch is not moved (Visits.pretend, put back after).
 */
object RouteGuestCheck {
    private const val TAG = "AdventCheck"

    fun run(context: Context) {
        val visits = n7.fidgetwidgets.ghost.Visits
        val was = visits.away(context)
        visits.anywhere = true
        try {
            docs(context)
            val (pass, fail) = RouteGuestSim.run(context)
            Log.i(TAG, "route guest docsim: $pass passed, $fail failed")
            sheet(context)
        } catch (t: Throwable) {
            Log.e(TAG, "route guest FAILED", t)
        } finally {
            RouteDef.testNow = null; RouteDef.testGuestAge = null; RouteDef.testSeed = null
            RouteDef.testReset()
            visits.pretend(context, was); visits.anywhere = false
        }
    }

    private fun docs(context: Context) {
        val visits = n7.fidgetwidgets.ghost.Visits
        for ((guest, name) in listOf(false to "plain", true to "visit")) {
            visits.pretend(context, if (guest) visits.ROUTE else "")
            RouteDef.testGuestAge = if (guest) 0f else null
            for ((l, doc) in listOf(RouteDef.WIDE to "Route", RouteDef.SQUARE to "RouteSq")) {
                val bytes = RouteDef.build(context, WidgetEngine.profile(), null, l)
                val m = InkDoc.memoryLoad[doc] ?: intArrayOf(0, 0, 0)
                val heavy = m[0] > InkDoc.MAX_SLOTS || m[2] > InkDoc.MAX_LOAD
                Log.i(TAG, "route $name $doc: ${bytes.size} bytes, ${m[0]} memory slots, ${m[1]} items, load ${m[2] / 1000}k")
                if (heavy) Log.e(TAG, "TOO HEAVY route $name $doc: ${m[0]} memory slots, load ${m[2] / 1000}k")
            }
        }
        RouteDef.testGuestAge = null
    }

    /** One row of the sheet: the app's copy played on a test clock; [taps]: (time, right cell?) ; [shots]: frame times. */
    private fun row(context: Context, wide: Boolean, taps: List<Pair<Float, Boolean>>, shots: FloatArray, out: Canvas, y: Int, fw: Int, fh: Int) {
        val visits = n7.fidgetwidgets.ghost.Visits
        val def = if (wide) RouteDef else RouteSqDef
        val l = if (wide) RouteDef.WIDE else RouteDef.SQUARE
        val t0 = 1000f
        RouteDef.testReset()
        visits.pretend(context, visits.ROUTE)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f }
        var next = 0
        var clock = 0f
        // the copy moves on only when asked (as the service's frames ask it, ~14 a second): ask it every 50 ms
        fun until(s: Float) {
            while (clock < s) {
                clock = minOf(clock + 0.05f, s)
                // the taps due by now, each at its own moment (a right one on the wanted cell, a wrong one beside it)
                while (next < taps.size && taps[next].first <= clock) {
                    val (at, right) = taps[next++]
                    RouteDef.testNow = t0 + at
                    val want = def.env(context, t0 + at)[RouteDef.E.WANT].toInt()
                    val cell = if (right) want else (want + 1) % 9
                    RouteDef.tapAt(context, l.cx(cell), l.cy(cell), l)
                }
                RouteDef.testNow = t0 + clock
                def.env(context, t0 + clock)
            }
        }
        RouteDef.testNow = t0
        def.env(context, t0)       // he comes at t0
        for ((i, s) in shots.withIndex()) {
            until(s)
            RouteDef.testNow = t0 + s
            val env = def.env(context, t0 + s)
            val pic = InkWidgets.picture(def.ink(context), env, def.w, def.h, fh / def.h)
            out.drawBitmap(pic, (i * fw).toFloat(), y.toFloat(), null)
            out.drawText("%.1f s  shows %d".format(s, env[RouteDef.E.SHOWS].toInt()), i * fw + 10f, y + fh - 10f, label)
            pic.recycle()
        }
    }

    private fun sheet(context: Context) {
        // the wide visit, repeated right: flies in, the show (cells at 2.2 + 0.9 k), your turn from 4.9, three taps, joy, off
        val g = RouteGuest
        val show = g.FIRST + 0.7f
        val turn = show + 3 * g.STEP
        val good = listOf(turn + 0.6f to true, turn + 1.3f to true, turn + 2.0f to true)
        val won = turn + 2.0f
        val okShots = floatArrayOf(0.3f, 1.0f, 1.45f, show - 0.15f, show + 0.25f, show + 0.75f, show + 1.2f, show + 2.05f, turn + 0.4f, turn + 0.75f,
            won + 0.3f, won + 1.0f, won + g.JOY + 0.5f, won + g.JOY + 1.0f)
        // two mistakes: a wrong first cell, the show again (the same way), a wrong first cell again, he gives up
        val again = turn + 0.6f + g.AGAIN
        val turn2 = again + 0.7f + 3 * g.STEP
        val bad = listOf(turn + 0.6f to false, turn2 + 0.6f to false)
        val badShots = floatArrayOf(1.0f, show + 0.75f, turn + 0.4f, turn + 0.8f, turn + 1.6f, again + 0.5f, again + 1.4f, turn2 + 0.3f,
            turn2 + 0.9f, turn2 + 0.6f + g.SIGH + 0.4f, turn2 + 0.6f + g.SIGH + 0.9f)
        val fh = 260
        val wideW = 520; val sqW = 260
        val cols = okShots.size
        val bmp = Bitmap.createBitmap(cols * wideW, fh * 3, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(0xFF202024.toInt())
        row(context, true, good, okShots, cv, 0, wideW, fh)
        row(context, false, good, okShots, cv, fh, sqW, fh)
        row(context, true, bad, badShots, cv, fh * 2, wideW, fh)
        val file = File(context.getExternalFilesDir(null), "route_guest.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        Log.i(TAG, "route guest sheet: ${file.absolutePath}")
    }
}
