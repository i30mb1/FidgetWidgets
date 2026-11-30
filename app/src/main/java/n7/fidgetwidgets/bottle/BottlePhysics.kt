package n7.fidgetwidgets.bottle

import kotlin.math.abs
import kotlin.math.exp

/**
 * Bottle flip, in closed form: from the throw alone the flight time, the angle and the spin at
 * the moment it hits the table are known, and so is the outcome. The widget's document and the
 * app (for the haptics) use these same formulas, so the thud comes exactly when it lands.
 * Units: design units of the 260 card, seconds, degrees. Tuned in docs/mockups/bottle-flip.
 */
object BottlePhysics {
    const val TABLE = 206f
    const val G = 900f
    /** How fast the spin dies away in flight: the water moves out to the bottom of the bottle. */
    const val DAMP = 1.4f
    /** A throw's up speed lies between these. */
    const val MIN_UP = 260f
    const val MAX_UP = 650f
    /** Spin follows the strength of the throw, as with a real wrist. */
    const val SPIN_PER_UP = 2.2f

    /**
     * How forgiving the landing is: the largest tilt and spin at the moment of impact that still
     * stands (or lands on the cap). Chosen in the widget's settings.
     */
    enum class Level(val title: String, val standAngle: Float, val standSpin: Float, val capAngle: Float, val capSpin: Float) {
        EASY("Легко", 56f, 1350f, 27f, 850f),
        NORMAL("Норм", 42f, 950f, 20f, 600f),
        HARD("Сложно", 24f, 520f, 12f, 360f),
    }

    /** How long after landing the bottle is busy (wobbling or lying), before it can be thrown again. */
    const val SETTLE_OK = 0.9f
    const val SETTLE_CAP = 1.6f
    const val SETTLE_FAIL = 1.3f

    enum class Outcome { STAND, CAP, FALL }

    class Throw(val up: Float, val spin: Float, val level: Level = Level.NORMAL) {
        val flight: Float get() = 2f * up / G
        /** Angle when it hits the table. */
        val landAngle: Float get() = spin / DAMP * (1f - exp(-DAMP * flight))
        val landSpin: Float get() = spin * exp(-DAMP * flight)

        val outcome: Outcome
            get() {
                val a = wrap(landAngle)
                val w = abs(landSpin)
                return when {
                    abs(a) < level.standAngle && w < level.standSpin -> Outcome.STAND
                    abs(abs(a) - 180f) < level.capAngle && w < level.capSpin -> Outcome.CAP
                    else -> Outcome.FALL
                }
            }

        val settle: Float get() = when (outcome) {
            Outcome.STAND -> SETTLE_OK
            Outcome.CAP -> SETTLE_CAP
            Outcome.FALL -> SETTLE_FAIL
        }
    }

    /** A throw from how hard the finger flicked: [strength] 0..420 (and a little extra spin from [side]). */
    fun flick(strength: Float, side: Float = 0f, level: Level = Level.NORMAL): Throw {
        val up = (230f + strength).coerceIn(MIN_UP, MAX_UP)
        return Throw(up, SPIN_PER_UP * up + side * 0.5f, level)
    }

    fun wrap(a: Float): Float {
        var x = ((a + 180f) % 360f + 360f) % 360f - 180f
        if (x == -180f) x = 180f
        return x
    }
}
