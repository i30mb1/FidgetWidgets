package n7.fidgetwidgets.useless

/** The colours of the useless machine's box; the hand, the lever and the light inside are the same in all of them. */
class UselessSkin(
    val name: String,
    val front: Int, val frontLight: Int, val top: Int, val rim: Int, val seam: Int, val wall: Int,
    val lid: Int, val lidUnder: Int, val lidEdge: Int, val lidShine: Int, val hinge: Int,
    val label: Int, val labelText: Int,
) {
    companion object {
        val ALL = listOf(
            UselessSkin(
                "Тёмная",
                front = 0xFF24242A.toInt(), frontLight = 0xFF2C2C33.toInt(), top = 0xFF3A3A43.toInt(), rim = 0xFF57575F.toInt(), seam = 0xFF4A4A54.toInt(), wall = 0xFF18181C.toInt(),
                lid = 0xFF41414A.toInt(), lidUnder = 0xFF1C1C21.toInt(), lidEdge = 0xFF50505A.toInt(), lidShine = 0xFF63636E.toInt(), hinge = 0xFF5E5E68.toInt(),
                label = 0xFF1C1C21.toInt(), labelText = 0xFF6A6A73.toInt(),
            ),
            // asked for in the form («что бы коробка была тёмно-белая»): an off-white, like the case of an old computer
            UselessSkin(
                "Белая",
                front = 0xFFCFC9BB.toInt(), frontLight = 0xFFDAD4C7.toInt(), top = 0xFFE9E4D8.toInt(), rim = 0xFFF8F5EC.toInt(), seam = 0xFFC4BDAE.toInt(), wall = 0xFF3A362E.toInt(),
                lid = 0xFFF1EDE2.toInt(), lidUnder = 0xFFA8A192.toInt(), lidEdge = 0xFFC9C2B3.toInt(), lidShine = 0xFFFFFFFF.toInt(), hinge = 0xFF9A9385.toInt(),
                label = 0xFF2A2823.toInt(), labelText = 0xFFB5AE9F.toInt(),
            ),
        )
    }
}
