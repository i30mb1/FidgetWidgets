package n7.fidgetwidgets.liquid

import android.content.Context
import android.graphics.Color
import kotlin.math.roundToInt

/**
 * How water and sand are drawn. All three share the rules "no dots where there is nothing"
 * and "light comes from above": the surface is the brightest, the body darkens with depth.
 */
enum class MatterStyle(val title: String, val pitch: Float, val rows: Int, private val dot: Float) {
    /** Black and white: dots fade towards the bottom, one accent dot (brand ultraviolet). */
    CLEAN("Чистый", 10f, 22, 3.7f),
    /** Small dots packed tight, colour darkening with depth: reads as a real mass. */
    DENSE("Плотный", 6.3f, 35, 2.7f),
    /** Only the surface is bright; the body is a faint small dot. */
    LINE("Контур", 10f, 22, 3.7f);

    /** Columns that fit a widget [aspect] (width / height) times as wide as it is tall. */
    fun columns(aspect: Float): Int = ((LiquidScene.H * aspect - 2 * LiquidScene.MARGIN) / pitch).roundToInt().coerceIn(12, 90)

    /** How much finer this grid is than the 10-unit one; depths and speeds are scaled by it. */
    val fine: Float get() = 10f / pitch

    /** The largest dot of this style (inhabitants are drawn with it). */
    val full: Float get() = dot

    /** How many different colours there are: bucket indexes are 0 until this. */
    val buckets: Int get() = if (this == LINE) 3 else 5

    /**
     * Colour bucket of water [depth] under the surface, measured in 10-unit cells;
     * [jitter] 0..2 breaks up even bands.
     */
    fun bucket(depth: Float, jitter: Int): Int = when (this) {
        CLEAN -> (depth / 3f).toInt().coerceIn(0, 4)
        DENSE -> if (depth < 0.9f) 0 else (1 + ((depth + jitter * 0.5f) / 3.2f).toInt()).coerceAtMost(4)
        LINE -> if (depth < 1f) 0 else if (depth < 2f) 1 else 2
    }

    /** Radius of a dot of colour [bucket]. */
    fun radius(bucket: Int): Float = if (this != LINE) dot else when (bucket) { 0 -> 3.7f; 1 -> 2.6f; else -> 1.3f }

    /** The colours of the buckets for matter whose own colour is [base] (only DENSE is coloured). */
    fun palette(base: Int): IntArray = when (this) {
        CLEAN -> MONO
        LINE -> OUTLINE
        DENSE -> intArrayOf(mix(base, Color.WHITE, 0.78f), mix(base, Color.WHITE, 0.34f), base, mix(base, Color.BLACK, 0.26f), mix(base, Color.BLACK, 0.5f))
    }

    /** Colour of the accent: the inhabitant, the float, the one odd grain. */
    val accent: Int get() = if (this == CLEAN) n7.fidgetwidgets.ui.Ds.ACCENT else Color.WHITE

    companion object {
        private val MONO = intArrayOf(0xFFFFFFFF.toInt(), 0xFFCFCFD4.toInt(), 0xFFA2A2A9.toInt(), 0xFF77777F.toInt(), 0xFF55555C.toInt())
        private val OUTLINE = intArrayOf(0xFFFFFFFF.toInt(), 0xFF9A9AA2.toInt(), 0xFF3A3A42.toInt())

        val NAMES = entries.map { it.title }

        fun load(context: Context): MatterStyle = entries[MatterSettings.style(context).coerceIn(0, entries.lastIndex)]

        private fun mix(from: Int, to: Int, share: Float): Int = Color.rgb(
            (Color.red(from) + (Color.red(to) - Color.red(from)) * share).roundToInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * share).roundToInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * share).roundToInt(),
        )
    }
}
