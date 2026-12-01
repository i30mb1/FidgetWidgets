package n7.fidgetwidgets.ghost

import android.content.Context

/** How Glitch comes to a widget (ghost/Visits.kt). */
enum class Come {
    /** Only when the widget calls him: the player keeps losing ([Visits.want]) or the widget has its own reason ([Visits.call]). */
    HELP,
    /** On his own too, whenever he is free (every [Visits.GAP] he picks the place he has not been to the longest). */
    OWN,
    /** On his own, but only to a widget nobody has touched for [Visits.BORED_MS] ([Visits.touch] records the taps). */
    BORED,
}

/**
 * A widget Glitch visits: all it takes, in one line of the list in [Visits].
 * [key]: its name in the prefs (`tap_<key>`, `been_<key>`); [sign]: what his own widget says meanwhile («ушёл …»);
 * [wide], [square]: its two providers (the same class twice when it has one size; with both on the screen he visits
 * the wide one); [come]: when he comes; [stay]: for a visit with its own end (a pantomime, a minute in a bubble), the
 * longest it may last before the alarm sends him home, in case the app was gone before the widget could; null: he
 * stays while it is played, until [Visits.STAY_IDLE] without a touch; [open]: the widget can have him now (the sand only
 * while it holds sand); [send]: sends the widget a new document, so it draws him or stops drawing him.
 *
 * The widget itself then: draws him only while `Visits.at(context, key, provider)`, calls `Visits.touch` on taps,
 * `Visits.want` when the player needs help (for [Come.HELP]), and `Visits.comeHomeLater` when his part is over.
 */
class Place(
    val key: String,
    val sign: String,
    val wide: Class<*>,
    val square: Class<*>,
    val come: Come,
    val stay: Long? = null,
    val open: (Context) -> Boolean = { true },
    val send: (Context) -> Unit,
)
