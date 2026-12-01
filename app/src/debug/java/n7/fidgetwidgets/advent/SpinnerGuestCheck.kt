package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.spinner.Spinner
import n7.fidgetwidgets.spinner.SpinnerRide
import n7.fidgetwidgets.spinner.SpinnerScene
import java.io.File
import kotlin.math.exp

/**
 * Debug self-check of Glitch's ride on the spinner (`AdventCheck --es guest spinner`): builds the ride's document (its
 * size and memory in logcat, tag AdventCheck; it throws if a formula is too long), and draws the classic picture across
 * the visit into files/spinner_guest.png: he flies in and lands, rides the carousel, a tap blows him off tumbling; then
 * (the last row) left alone, he climbs off and flies home.
 */
object SpinnerGuestCheck {
    private const val TAG = "AdventCheck"

    fun run(context: Context) {
        val profile = WidgetEngine.profile()
        val plain = SpinnerScene.document(profile, 3, haptics = true, homeScreen = true)
        val plainLoad = SpinnerScene.memoryLoad.copyOf()
        val ride = SpinnerScene.document(profile, 3, haptics = true, homeScreen = true, offset = 47f, guest = SpinnerScene.Guest(0f, 0f, SpinnerRide.seatAdd(47f, 3)))
        val load = SpinnerScene.memoryLoad
        Log.i(TAG, "spinner: plain document ${plain.size} bytes, memory ${plainLoad[0]} slots / ${plainLoad[1]} items (load ${plainLoad[0] * plainLoad[1] / 1000}k)")
        Log.i(TAG, "spinner ride: document ${ride.size} bytes, memory ${load[0]} slots / ${load[1]} items (load ${load[0] * load[1] / 1000}k)" +
            if (load[0] > 64 || load[0] * load[1] > 60_000) " TOO HEAVY" else "")
        for (b in Spinner.BLADES) SpinnerScene.document(profile, b, haptics = false, homeScreen = true, guest = SpinnerScene.Guest(30f, 12f, SpinnerRide.seatAdd(200f, b)))

        // the classic ride: three rows of a ride blown off at FLING_T, one row of a ride left alone
        val flingT = 7.4f
        val rows = listOf(
            floatArrayOf(0.3f, 0.8f, 1.3f, 1.6f),
            floatArrayOf(2.2f, 3.6f, 5.2f, 7.35f),
            floatArrayOf(7.5f, 7.7f, 7.95f, 8.3f),
            floatArrayOf(56f, 60.15f, 60.7f, 61.3f),
        )
        val fw = 300; val gap = 8; val lh = 22
        val sheet = Bitmap.createBitmap(4 * (fw + gap), 4 * (fw + lh + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF2A2A2E.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E0E6.toInt(); textSize = 16f }
        val base = 47f
        val add = SpinnerRide.seatAdd(base, 3)
        val leave = SpinnerRide.leaveAt(0f)
        for ((ri, row) in rows.withIndex()) for ((ci, gt) in row.withIndex()) {
            val blown = ri < 3 && gt >= flingT
            val angle: Float
            val speed: Float
            if (blown) {
                // the tap kicks the spinner from where the ride had it (Spinner.kickFrom), Spinner.Motion's friction after
                val a0 = base + SpinnerRide.rideAngle(flingT, leave)
                val v0 = SpinnerRide.rideSpeed(flingT, leave) + 900f
                val dt = gt - flingT
                angle = a0 + v0 / Spinner.K * (1f - exp(-Spinner.K * dt))
                speed = v0 * exp(-Spinner.K * dt)
            } else {
                angle = base + SpinnerRide.rideAngle(gt, leave)
                speed = SpinnerRide.rideSpeed(gt, leave)
            }
            val seatAtFling = base + SpinnerRide.rideAngle(flingT, leave) + add
            val pose = SpinnerRide.pose(gt, angle + add, speed, leave, if (blown) flingT else 0f, seatAtFling, 1f, if (ri == 1 && ci == 2) 4.9f else 0f)
            val bmp = SpinnerScene.render(fw, angle, 3, pose, gt)
            val x = ci * (fw + gap); val y = ri * (fw + lh + gap)
            cv.drawBitmap(bmp, x.toFloat(), (y + lh).toFloat(), null)
            val what = when {
                gt < SpinnerRide.ARRIVE -> "flies in"
                blown -> "blown off"
                gt >= leave -> "climbs off"
                ri == 1 && ci == 2 -> "waves"
                else -> "rides"
            }
            cv.drawText("%.2f s  %s".format(gt, what), x + 4f, y + 16f, text)
        }
        val out = File(context.getExternalFilesDir(null), "spinner_guest.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "spinner ride: frame sheet ${out.absolutePath}")
    }
}
