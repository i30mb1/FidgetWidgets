package n7.fidgetwidgets.engine

import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid

/**
 * The clock of a widget document. The home screen's clock (`ContinuousSec`) runs from 0 to 3600
 * and starts again from 0 at the top of every hour, so every scene must survive that jump: a
 * stored moment moves back by [hour] on the frame the clock jumps (docs/remote-compose-state.md,
 * "Часы документа каждый час начинаются с нуля").
 *
 * For testing, [testHour] makes the clock start again every few seconds instead, so the jump can
 * be watched on the phone (debug: `AdventCheck --ef hour 20`).
 */
object DocClock {
    @Volatile var testHour = 0f

    /** Seconds after which the clock starts again from 0. */
    val hour: Float get() = if (testHour > 0f) testHour else 3600f

    /** The document's clock: use this instead of `ContinuousSec()`. */
    fun clock(c: RemoteComposeContextAndroid): RFloat = with(c) { if (testHour > 0f) rf((ContinuousSec() % testHour).toFloat()) else ContinuousSec() }   // rf(...): one number in a formula, like the real clock
}
