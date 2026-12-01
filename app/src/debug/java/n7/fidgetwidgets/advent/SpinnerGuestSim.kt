package n7.fidgetwidgets.advent

import android.content.Context
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.spinner.SpinnerRide
import n7.fidgetwidgets.spinner.SpinnerScene
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Glitch's ride on the spinner, played by [DocSim] on the document's real formulas: the motor carries him, a slow spin
 * keeps him on, a fast one blows him off for good (before the black hole can start), left alone he climbs off, a touch
 * at him makes him wave, a document rebuilt mid-visit goes on from there.
 *
 * The spinner's memory reads the finger's direction from the widget's centre; in the simulation the width stands in as
 * the unit (1) and the height as the origin (0), so the centre is (0.5, 0) and a finger goes round it at radius 0.3.
 * Hook (DocSim.runAll): `if (part == null || part == "spinner") guard("spinner") { SpinnerGuestSim.run(context, ::check) }`
 */
object SpinnerGuestSim {
    private const val TAG = "DocSim"
    private val S = SpinnerScene

    private fun doc(at: Float = 0f, touchedAt: Float = 0f) = DocSim.of {
        S.document(WidgetEngine.profile(), 3, haptics = false, homeScreen = false, guest = SpinnerScene.Guest(at, touchedAt, 0f))
    }

    /** A finger at [deg] (the direction from the centre, as the document measures it). */
    private fun finger(s: DocSim, deg: Float) {
        val r = Math.toRadians(deg.toDouble())
        s.tap(0.5f + 0.3f * cos(r).toFloat(), 0.3f * sin(r).toFloat())
    }

    /** Drags round the centre at [speed] degrees a second for [seconds], then lets go (the finger stays where it is). */
    private fun drag(s: DocSim, speed: Float, seconds: Float, from: Float = 0f): Float {
        var a = from
        repeat((seconds * 30f).toInt()) { finger(s, a); s.frame(); a += speed / 30f }
        return a
    }

    /** Seconds into the visit (the slots keep the clock of its first frame). */
    private fun gt(s: DocSim, at: Float = 0f) = s.t - s[S.G0] + at

    fun run(context: Context, check: (String, Boolean, String) -> Unit) {
        // 1. he lands, pushes off, the motor turns the spinner by itself
        val s = doc()
        s.run(1f)
        check("spinner: the visit's clock starts", s[S.G0] > 0f, "G0 ${s[S.G0]}")
        s.run(6f)
        check("spinner: the ride turns it by itself near CRUISE", s[S.SPEED] in 220f..400f && s[S.FLUNG] == 0f, "speed ${s[S.SPEED]} flung ${s[S.FLUNG]}")
        // 2. a slow spin keeps him on (and is noted as a touch)
        var a = drag(s, 300f, 1.5f)
        s.run(1f)
        check("spinner: a slow spin keeps him on", s[S.FLUNG] == 0f, "flung ${s[S.FLUNG]} speed ${s[S.SPEED]}")
        check("spinner: a touch while riding is noted", s[S.EXT] > 7f, "ext ${s[S.EXT]} at gt ${gt(s)}")
        // 3. a fast one blows him off, along the way it turned, and he stays gone; the motor stops
        a = drag(s, 1500f, 0.5f, a)
        check("spinner: a fast spin blows him off", s[S.FLUNG] > 0f && s[S.FS] == 1f, "flung ${s[S.FLUNG]} dir ${s[S.FS]} speed ${s[S.SPEED]}")
        val flung = s[S.FLUNG]
        s.run(14f)
        check("spinner: blown off stays blown off", s[S.FLUNG] == flung, "flung ${s[S.FLUNG]} (was $flung)")
        check("spinner: no motor once he is gone", abs(s[S.SPEED]) < 40f, "speed ${s[S.SPEED]}")
        // 3b. the other way round: thrown the other way
        val r = doc()
        r.run(4f)
        drag(r, -1500f, 0.5f, 90f)
        check("spinner: a fast spin backwards throws him backwards", r[S.FLUNG] > 0f && r[S.FS] == -1f, "flung ${r[S.FLUNG]} dir ${r[S.FS]}")

        // 4. left alone: still riding before IDLE, the spinner coasts out and he climbs off after it
        val idle = doc()
        idle.run(50f)
        check("spinner: untouched, he still rides at 50 s", idle[S.SPEED] > 220f && idle[S.FLUNG] == 0f, "speed ${idle[S.SPEED]}")
        idle.run(15f)
        check("spinner: untouched, the motor stops before he climbs off", abs(idle[S.SPEED]) < 30f && idle[S.FLUNG] == 0f, "speed ${idle[S.SPEED]} at ${gt(idle)}")

        // 5. the black hole: spun flat out, he is blown off before the egg begins
        val egg = doc()
        egg.run(3f)
        drag(egg, 1700f, 2.4f)
        egg.run(0.5f)
        val eggAt = egg[S.EGG_AT] - egg[S.G0]
        check("spinner: the black hole still comes", egg[S.EGG_AT] > 0f, "egg ${egg[S.EGG_AT]} heat speed ${egg[S.SPEED]}")
        check("spinner: he is gone before the black hole", egg[S.FLUNG] > 0f && egg[S.FLUNG] < eggAt, "flung ${egg[S.FLUNG]} egg at $eggAt")

        // 6. a touch at him: he waves
        val w = doc()
        w.run(4f)
        val seat = w[S.ANGLE] + 0f - 90f    // his blade (seatAdd 0) as the finger's direction
        finger(w, seat + 4f); w.frame(); w.run(0.2f)
        check("spinner: a touch at him makes him wave", w[S.WAVE] > 0f, "wave ${w[S.WAVE]} angle ${w[S.ANGLE]}")
        val far = doc()
        far.run(4f)
        finger(far, far[S.ANGLE] - 90f + 150f); far.frame(); far.run(0.2f)
        check("spinner: a touch elsewhere does not", far[S.WAVE] == 0f && far[S.EXT] > 0f, "wave ${far[S.WAVE]} ext ${far[S.EXT]}")

        // 7. rebuilt mid-visit (30 s in, touched at 20 s): he rides on and leaves on the same time
        val mid = doc(at = 30f, touchedAt = 20f)
        mid.run(4f)
        check("spinner: a rebuilt document rides on", mid[S.SPEED] > 150f && mid[S.FLUNG] == 0f, "speed ${mid[S.SPEED]} gt ${gt(mid, 30f)}")
        mid.run(SpinnerRide.CAP - 34f + 1f)
        check("spinner: a rebuilt document still lets him go by CAP", abs(mid[S.SPEED]) < 30f, "speed ${mid[S.SPEED]} gt ${gt(mid, 30f)}")
        // 8. what the document draws is SpinnerRide's pose (the classic picture's), frame by frame through a whole visit
        posesMatch(check)
        Log.i(TAG, "spinner ride: memory ${S.memoryLoad[0]} slots, ${S.memoryLoad[1]} items")
    }

    /** The document's drawn pose against [SpinnerRide.pose] on the same memory: arrival, ride, slow spin, wave, throw; and a ride left alone. */
    private fun posesMatch(check: (String, Boolean, String) -> Unit) {
        /** A ride document and the ids of its drawn pose (the second, final pass's). */
        fun posed(at: Float): Pair<DocSim, FloatArray> {
            var ids = FloatArray(0)
            S.poseHook = { ids = it }
            val sim = try { doc(at) } finally { S.poseHook = null }
            return sim to ids
        }
        val (s2, rideIds) = posed(0f)
        val (idle, idleIds) = posed(55f)
        check("spinner: the pose is reachable", rideIds.size == 9 && idleIds.size == 9, "${rideIds.size}")
        // DocSim works the formulas beside the memory out on demand: its own (private) evaluator, on the memory as it is now
        val resolve = DocSim::class.java.getDeclaredMethod("resolve", Float::class.javaPrimitiveType).apply { isAccessible = true }
        val memo = DocSim::class.java.getDeclaredField("memo").apply { isAccessible = true }
        var worst = 0f; var where = ""
        fun compare(sim: DocSim, poseIds: FloatArray, at: Float, label: String) {
            (memo.get(sim) as HashMap<*, *>).clear()
            val got = FloatArray(poseIds.size) { resolve.invoke(sim, poseIds[it]) as Float }
            val gt = sim.t - sim[S.G0] + at
            // the document's steps ramp over a thousandth of a second where the model's switch: a hair either side counts
            val wants = listOf(0f, -0.002f, 0.002f).map { dg ->
                val p = SpinnerRide.pose(gt + dg, sim[S.ANGLE], sim[S.SPEED], SpinnerRide.leaveAt(sim[S.EXT]), sim[S.FLUNG], sim[S.FA], sim[S.FS], sim[S.WAVE])
                floatArrayOf(p.x, p.y, p.tilt, 1f - p.sy, p.alpha, p.joy, p.seated, p.glitch, p.tailShift)
            }
            val tol = floatArrayOf(0.1f, 0.1f, 0.1f, 0.005f, 0.05f, 0.02f, 0.05f, 0.005f, 0.01f)
            val want = wants[0]
            for (i in got.indices) {
                val e = wants.minOf { abs(got[i] - it[i]) } / tol[i]
                if (e > worst) { worst = e; where = "$label gt=${"%.2f".format(gt)} #$i doc ${got[i]} model ${want[i]}" }
            }
        }
        repeat(30 * 9) { s2.frame(); compare(s2, rideIds, 0f, "ride") }
        drag(s2, 300f, 1f); repeat(30) { s2.frame(); compare(s2, rideIds, 0f, "after a slow spin") }
        finger(s2, s2[S.ANGLE] - 90f); repeat(40) { s2.frame(); compare(s2, rideIds, 0f, "wave") }
        drag(s2, 1500f, 0.4f, s2[S.ANGLE] - 60f); repeat(60) { s2.frame(); compare(s2, rideIds, 0f, "thrown") }
        // a ride rebuilt 55 s in and left alone: the motor stops, he climbs off and flies home
        repeat(30 * 10) { idle.frame(); compare(idle, idleIds, 55f, "left alone") }
        check("spinner: the document draws SpinnerRide's pose", worst <= 1f, "worst ${"%.1f".format(worst)}x tolerance at $where")
        Log.i(TAG, "spinner ride: pose off by at most ${"%.2f".format(worst)} of the tolerance")
    }
}
