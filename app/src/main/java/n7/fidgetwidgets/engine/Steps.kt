package n7.fidgetwidgets.engine

import kotlin.math.ceil

/**
 * Walks a simulation from [from] to [to] in equal steps no longer than [step]: [each] gets the step's length and the
 * time at its end (exactly [to] on the last one).
 *
 * The steps are counted, not summed: the clock is elapsedRealtime in seconds as a Float, and after ~6 days of uptime
 * adding 1/60 to it no longer changes it — a summing loop never ended and froze the main thread (ANRs 02.12.2026).
 */
inline fun steps(from: Float, to: Float, step: Float, each: (dt: Float, at: Float) -> Unit) {
    val span = to - from
    if (!(span > 0f)) return
    val n = ceil(span / step).toInt().coerceAtLeast(1)
    val dt = span / n
    for (i in 1..n) each(dt, if (i == n) to else from + dt * i)
}
