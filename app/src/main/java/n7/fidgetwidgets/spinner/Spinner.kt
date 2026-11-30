package n7.fidgetwidgets.spinner

import android.content.Context
import android.os.SystemClock
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

/**
 * The fidget spinner's settings, and the physics of its classic variant: a tap adds speed and
 * friction slows it down exponentially, so the whole spin after a tap is one closed formula —
 * the app can draw any moment of it and predict when every blade passes the top (for the ticks).
 */
object Spinner {
    /** Friction, 1/s: speed falls e times every 1/K seconds. */
    const val K = 0.8f
    /** Degrees per second added by one tap, and the fastest it can go. */
    private const val KICK = 900f
    private const val MAX_SPEED = 3600f
    /** Below this speed, degrees per second, the spinner is considered stopped. */
    const val STOP_SPEED = 8f

    val BLADES = listOf(2, 3, 4)

    /** One spin: where and how fast it started. Angles in degrees, time in seconds. */
    class Motion(val startAngle: Float, val startSpeed: Float, val startedAt: Long) {
        /** Seconds until it stops. */
        val duration: Float get() = if (startSpeed <= STOP_SPEED) 0f else ln(startSpeed / STOP_SPEED) / K

        fun angleAt(seconds: Float): Float = startAngle + startSpeed / K * (1f - exp(-K * min(seconds, duration)))
        fun speedAt(seconds: Float): Float = if (seconds >= duration) 0f else startSpeed * exp(-K * seconds)

        /** Seconds since this spin started. */
        fun age(): Float = (SystemClock.elapsedRealtime() - startedAt) / 1000f
    }

    private fun prefs(context: Context) = context.getSharedPreferences("spinner", Context.MODE_PRIVATE)

    fun blades(context: Context) = BLADES[prefs(context).getInt("blades", 1).coerceIn(0, BLADES.lastIndex)]
    fun bladesIndex(context: Context) = prefs(context).getInt("blades", 1).coerceIn(0, BLADES.lastIndex)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setBlades(context: Context, index: Int) = prefs(context).edit().putInt("blades", index).apply()
    fun setHaptics(context: Context, on: Boolean) = prefs(context).edit().putBoolean("haptics", on).apply()

    fun motion(context: Context): Motion {
        val p = prefs(context)
        val startedAt = p.getLong("startedAt", 0L)
        // A start time from before a reboot is in the future or far past: treat as stopped.
        val valid = startedAt in 1..SystemClock.elapsedRealtime()
        return Motion(p.getFloat("angle", 0f), if (valid) p.getFloat("speed", 0f) else 0f, startedAt)
    }

    /** A tap: adds speed to whatever the spinner is doing right now and returns the new spin. */
    fun kick(context: Context): Motion {
        val old = motion(context)
        val age = old.age()
        val next = Motion(
            old.angleAt(age) % 360f,
            (old.speedAt(age) + KICK).coerceAtMost(MAX_SPEED),
            SystemClock.elapsedRealtime(),
        )
        prefs(context).edit()
            .putFloat("angle", next.startAngle).putFloat("speed", next.startSpeed).putLong("startedAt", next.startedAt)
            .apply()
        return next
    }

    /**
     * Seconds, from the start of [motion], at which a blade passes the top — one haptic tick each.
     * Ticks closer together than [minGap] seconds are skipped.
     */
    fun ticks(motion: Motion, blades: Int, minGap: Float = 0.03f): List<Float> {
        val step = 360f / blades
        val reach = motion.startSpeed / K
        val out = ArrayList<Float>()
        var target = step - (motion.startAngle % step)
        var last = -1f
        while (target < reach && out.size < 400) {
            val t = -ln(1f - target / reach) / K
            if (t >= motion.duration) break
            if (t - last >= minGap) {
                out += t
                last = t
            }
            target += step
        }
        return out
    }
}
