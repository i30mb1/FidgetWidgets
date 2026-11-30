package n7.fidgetwidgets.sick

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.random.Random

/**
 * What the phone feels like while the face is sick, played at the moment each thing happens on
 * screen: a hiccup when it starts to feel queasy, a harder double one when it gets really bad,
 * a heavy retch for every heave, and a wet slap (with a little after-drip) for every gob that
 * hits the glass. Patterns are plain amplitude steps, which every vibration motor can play.
 */
object SickHaptics {
    private val random = Random(17)

    fun play(context: Context, sim: Seasick) {
        val effect = when {
            // The retch wins over everything else on the same frame.
            sim.heavedNow -> wave(longArrayOf(0, 45, 25, 70, 20, 110), intArrayOf(0, 140, 60, 210, 90, 255))
            sim.splatsNow > 0 -> {
                val hit = (150 + sim.splatSize * 10 + random.nextInt(40)).toInt().coerceIn(120, 255)
                wave(longArrayOf(0, 16, 35, 9), intArrayOf(0, hit, 0, hit / 3))
            }
            sim.worseNow == 2 -> wave(longArrayOf(0, 30, 70, 45), intArrayOf(0, 110, 0, 170))
            sim.worseNow == 1 -> wave(longArrayOf(0, 22), intArrayOf(0, 80))
            else -> return
        }
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (vibrator.hasVibrator()) vibrator.vibrate(effect)
    }

    private fun wave(timings: LongArray, strengths: IntArray) = VibrationEffect.createWaveform(timings, strengths, -1)
}
