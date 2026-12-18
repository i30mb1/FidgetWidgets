package n7.fidgetwidgets.advent

import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.T1

/**
 * The advent calendar as a Remote Compose document. The launcher counts down by itself (days from
 * its calendar, the rest of today from its clock), keeps the snow falling, opens today's door on a
 * tap and plays the gift's easter egg after five quick pokes. The app only decides which day it is
 * and sends a new document after midnight.
 */
object AdventScene {
    const val TOUCH_ACTION = 4300
    const val POKES = 5
    const val POKE_GAP = 1.2f

    private const val ON_DOOR = FIRST      // 1 when the last tap was on today's door
    private const val USE = FIRST + 1      // 1 on the frame a tap on the door counts
    private const val POKE = FIRST + 2     // 1 on the frame the (open) gift is poked
    private const val OPEN_AT = FIRST + 3  // when the door opened, less the base (the memory starts at 0)
    private const val HIT_AT = FIRST + 4   // when the gift was last poked
    private const val NEAR = FIRST + 5
    private const val CHAIN = FIRST + 6
    private const val EGG_AT = FIRST + 7   // when the egg started, plus EGG_SHIFT
    private const val GO = FIRST + 8       // 1 on the frame the egg is due to start
    private const val SLOTS = 9

    /** Stored times are shifted so that the starting 0 means "long ago" or "not yet". */
    private const val EGG_SHIFT = 100f
    private const val SHUT = 1e5f
    private fun openBase(spec: Spec) = if (spec.opened) -100f else SHUT

    fun document(profile: Profile, spec: Spec, haptics: Boolean, homeScreen: Boolean = false): ByteArray {
        val ink = Ink().also { AdventArt.draw(it, spec) }
        val day = spec.day
        val base = openBase(spec)
        val len = spec.gift?.len ?: 4f
        return InkDoc.build(
            profile, spec.w, AdventArt.H, if (spec.square) "AdventSq" else "Advent", SLOTS, ink, AdventArt.BG, if (homeScreen) TOUCH_ACTION else null,
            update = {
                if (day in 1..31) AdventArt.door(spec).let { d -> set(ON_DOOR, inBox(d[0], d[1], d[2], d[3])) }
                set(USE, v(T1) * v(ON_DOOR))
                // A tap on a shut door opens it; once it has been open a moment, taps poke the gift.
                val openAt = v(OPEN_AT) + base
                if (spec.gift != null && !spec.opened) {
                    val shut = step(openAt - clock)
                    // the clock starts again from 0 every hour: stored moments go back with it (a door never opened stays at 0)
                    set(OPEN_AT, v(OPEN_AT) + v(USE) * shut * (clock - base - v(OPEN_AT)) - v(InkDoc.BACK) * step(androidx.compose.remote.creation.abs(v(OPEN_AT)) - 0.5f))
                }
                set(POKE, v(USE) * step(clock - openAt - 0.4f))
                set(NEAR, step((clock - v(HIT_AT) - POKE_GAP) * -1f))
                // a tap anywhere off the door (and any tap before December, when there is no door) shakes the page: the trees lean, the card shivers
                set(HIT_AT, v(HIT_AT) + androidx.compose.remote.creation.clamp(0f, 1f, v(POKE) + v(T1) * (v(ON_DOOR) * -1f + 1f)) * (clock - v(HIT_AT)) - v(InkDoc.BACK))
                set(CHAIN, (v(CHAIN) + v(POKE) * (v(NEAR) * v(CHAIN) + 1f - v(CHAIN))) * step(clock - v(EGG_AT) + (EGG_SHIFT - 0.05f)))
                set(GO, v(POKE) * v(NEAR) * step(v(CHAIN) - (POKES - 1.5f)) * step(clock - v(EGG_AT) + (EGG_SHIFT - len - 1f)))
                set(EGG_AT, v(EGG_AT) + v(GO) * (clock + EGG_SHIFT - v(EGG_AT)) - v(InkDoc.BACK))
            },
            // the paper page fills the widget to its edges (a fitted 2:1 picture leaves strips at the sides)
            cover = PaperAdvent.art(spec.square) != null,
            values = {
                val leap = stored(clamp(0f, 1f, (year % 4f) * -1000f + 1f))
                val days = stored(leap + 365f - dayOfYear)
                val left = stored(secOfDay * -1f + 86399f)
                arrayOf(
                    stored(clock - v(EGG_AT) + EGG_SHIFT + back),
                    clock,
                    days,
                    stored(floor(left / 3600f)),
                    stored(floor((left % 3600f) / 60f)),
                    stored(left % 60f),
                    stored(clock - v(OPEN_AT) - base + back * clamp(0f, 1f, (androidx.compose.remote.creation.abs(v(OPEN_AT)) - 0.5f) * 1000f)),
                    stored(clock - v(HIT_AT) + back),
                )
            },
        )
    }
}
