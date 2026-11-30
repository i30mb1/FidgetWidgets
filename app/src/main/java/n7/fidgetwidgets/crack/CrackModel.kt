package n7.fidgetwidgets.crack

/**
 * The rules of "Трещины" in plain Kotlin, the same as the home-screen document keeps them in its
 * memory: which tap cracks, when the sheet breaks, when an easter egg starts. The classic
 * variant draws from it; on the home screen the app keeps a copy to know which haptics to play.
 * Times are seconds on any steady clock.
 */
class CrackModel(val material: Int) {
    class Hit(val x: Float, val y: Float, val t: Float)

    enum class Event { NONE, CRACK, BREAK, EGG, FISH }

    val hits = ArrayList<Hit>()
    /** Glass: when the eighth hit landed (it falls apart FALL_DELAY later). Ice: when the sixth did. */
    var phaseAt = NEVER; private set
    var px = C; private set
    var py = C; private set
    /** Ice: when the open water freezes over again. */
    var openEnd = NEVER; private set
    /** Glass: the punch-through; plate: the flip (it starts PLATE_WAIT after the eighth vein). */
    var eggAt = NEVER; private set
    var ex = C; private set
    var ey = C; private set
    var fishAt = NEVER; private set
    var fx = C; private set
    var fy = C; private set
    private var lastTap = NEVER
    private var ltx = -999f
    private var lty = -999f
    private var same = 0
    private var busyUntil = NEVER

    fun locked(t: Float): Boolean = t < lockEnd()

    private fun lockEnd(): Float = when (material) {
        GLASS -> maxOf(phaseAt + FALL_DELAY + FALL_LEN, eggAt + GLASS_EGG)
        ICE -> openEnd
        else -> eggAt + PLATE_EGG
    }

    /** Clears the cracks once a break or an egg is over, like the document does. */
    fun settle(t: Float) {
        if (busyUntil > NEVER && t >= lockEnd()) {
            hits.clear()
            same = 0
            busyUntil = NEVER
        }
    }

    fun iceOpen(t: Float) = material == ICE && phaseAt > NEVER && t >= phaseAt + ICE_DELAY && t < openEnd

    /** A finger landed at ([x], [y]) card units. */
    fun tap(x: Float, y: Float, t: Float): Event {
        settle(t)
        if (t - lastTap < GAP) return Event.NONE
        lastTap = t
        if (iceOpen(t)) {
            if (t < openEnd - REFREEZE && t - fishAt > FISH_COOLDOWN) {
                fishAt = t; fx = x; fy = y
                openEnd = maxOf(openEnd, t + FISH_EXTEND)
                return Event.FISH
            }
            return Event.NONE
        }
        if (locked(t)) return Event.NONE
        if (material == PLATE && (x - C) * (x - C) + (y - C) * (y - C) > PLATE_R * PLATE_R) return Event.NONE
        val near = maxOf(kotlin.math.abs(x - ltx), kotlin.math.abs(y - lty)) < 22f
        ltx = x; lty = y
        val wasSame = same
        same = if (near) same + 1 else 1
        val n = hits.size
        if (n < MAX) hits += Hit(x, y, t)
        when (material) {
            GLASS -> {
                if (near && wasSame >= 4 && t - eggAt > 6f) {
                    eggAt = t; ex = x; ey = y; busyUntil = lockEnd()
                    return Event.EGG
                }
                if (n == GLASS_HITS - 1) {
                    phaseAt = t; px = x; py = y; busyUntil = lockEnd()
                    return Event.BREAK
                }
            }
            ICE -> if (n == ICE_HITS - 1) {
                phaseAt = t; px = x; py = y
                openEnd = t + ICE_DELAY + ICE_OPEN
                busyUntil = openEnd
                return Event.BREAK
            }
            else -> if (n == PLATE_HITS - 1) {
                eggAt = t + PLATE_WAIT; busyUntil = lockEnd()
                return Event.CRACK
            }
        }
        return Event.CRACK
    }

    /** Is anything still moving at [t] (classic variant: keep pushing frames)? */
    fun moving(t: Float): Boolean {
        if (locked(t) || t < fishAt + FISH_LEN + 0.8f) return true
        val growth = if (material == PLATE) 1.8f else 0.6f
        if (hits.any { t - it.t < growth }) return true
        // The sheen over new glass.
        val sheen = maxOf(phaseAt + FALL_DELAY + FALL_LEN, eggAt + 2.95f)
        return material == GLASS && t - sheen in 0f..0.8f
    }

    companion object {
        const val GLASS = 0
        const val ICE = 1
        const val PLATE = 2
        const val MAX = 8
        const val C = CrackGeo.C
        const val NEVER = -1000f
        const val GAP = 0.15f
        const val GLASS_HITS = CrackGeo.GLASS_HITS
        const val ICE_HITS = CrackGeo.ICE_HITS
        const val PLATE_HITS = CrackGeo.PLATE_HITS
        const val FALL_DELAY = 0.45f
        const val FALL_LEN = 1.8f
        const val GLASS_EGG = 3.4f
        const val ICE_DELAY = 0.55f
        const val ICE_OPEN = 3.4f
        const val REFREEZE = 1.3f
        const val FISH_LEN = 1.5f
        const val FISH_EXTEND = 2.8f
        const val FISH_COOLDOWN = 2.6f
        const val PLATE_WAIT = 1.7f
        const val PLATE_EGG = 2.9f
        const val PLATE_R = 104f
    }
}
