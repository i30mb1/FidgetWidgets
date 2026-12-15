package n7.fidgetwidgets.spinner

import n7.fidgetwidgets.R

/**
 * The spinner's colours. A disc is circles on one centre, the widest first; an arm is strips along it ([Strip.half] = half
 * the width). Both look the same at every angle, so the light that must stay put while it turns ([glint]) is drawn apart.
 */
class SpinnerSkin(
    val name: String, val bg: Int,
    /** The layout round the document: its border is painted in [bg]. */
    val frame: Int,
    val arm: List<Strip>, val weight: List<Ring>, val hub: List<Ring>,
    /** The sheen on the rims, always from the upper left; 0: none. */
    val glint: Int = 0,
) {
    class Strip(val half: Float, val color: Int)
    class Ring(val r: Float, val color: Int)

    companion object {
        const val GLINT_R = 27f

        private fun rings(vararg r: Pair<Float, Long>) = r.map { Ring(it.first, it.second.toInt()) }
        private fun strips(vararg s: Pair<Float, Long>) = s.map { Strip(it.first, it.second.toInt()) }

        val ALL = listOf(
            SpinnerSkin(
                "Графит", 0xFF141416.toInt(), R.layout.widget_gesture,
                arm = strips(10.5f to 0xFF3A3A3F),
                weight = rings(31f to 0xFF404046, 18.5f to 0xFF56565D, 9.5f to 0xFF242428),
                hub = rings(31f to 0xFF56565D, 18.5f to 0xFF6A6A72, 9.5f to 0xFF242428),
            ),
            // asked for in the form, 12.12.2026 («Цвет в стиле vintage»): turned brass, cream and oxblood enamel on dark walnut
            SpinnerSkin(
                "Винтаж", 0xFF241A14.toInt(), R.layout.widget_gesture_vintage,
                arm = strips(10.5f to 0xFF8A6430, 9f to 0xFFB8894A, 2f to 0xFFD2A868),
                weight = rings(31f to 0xFF7A5526, 29.4f to 0xFFC0914F, 24.5f to 0xFF8A6430, 23.5f to 0xFFEFE0BE, 13.5f to 0xFF8A6430, 12.5f to 0xFFC0914F, 9.5f to 0xFF1A120D),
                hub = rings(31f to 0xFF7A5526, 29.4f to 0xFFC0914F, 24.5f to 0xFF4E1714, 23.5f to 0xFF8E2F27, 13.5f to 0xFF8A6430, 12.5f to 0xFFC0914F, 9.5f to 0xFF1A120D),
                glint = 0xB0FFF3D8.toInt(),
            ),
        )
    }
}
