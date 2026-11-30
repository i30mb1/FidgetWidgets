package n7.fidgetwidgets.lab.b

import android.content.Context
import android.os.PowerManager
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.floor

/** The palette «Точки» of the mock-ups, and the dot digits. */
internal object Dots {
    const val CARD = 0xFF0B0B0C.toInt()
    const val SEAT = 0xFF17191C.toInt()
    const val OPEN = 0xFF101113.toInt()
    const val LINE = 0xFF222428.toInt()
    const val FG = 0xFFF1EFE9.toInt()
    const val DIM = 0xFF8E8C86.toInt()
    const val FAINT = 0xFF3A3D43.toInt()
    const val RED = 0xFFFF3B41.toInt()

    private val DIGITS = listOf(
        "01110 10001 10011 10101 11001 10001 01110", "00100 01100 00100 00100 00100 00100 01110",
        "01110 10001 00001 00010 00100 01000 11111", "01110 10001 00001 00110 00001 10001 01110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110",
        "01110 10000 11110 10001 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00001 01110",
    )

    private fun Ink.pattern(p: String, x: Float, y: Float, pitch: Float, color: Int) {
        p.split(" ").forEachIndexed { j, row -> row.forEachIndexed { i, ch -> if (ch == '1') circle(x + i * pitch + pitch / 2f, y + j * pitch + pitch / 2f, pitch * 0.36f, color) } }
    }

    /** [value] in dot digits, [places] of them, the top-left at ([x], [y]); each digit is one picture picked by the number itself (no formulas). */
    fun Ink.dotNumber(value: X, places: Int, x: Float, y: Float, pitch: Float, color: Int) {
        for (place in 0 until places) {
            var div = 1f; repeat(places - 1 - place) { div *= 10f }
            val digit = floor(value / div) % 10f
            for (n in 0..9) pick(digit, n) { pattern(DIGITS[n], x + place * pitch * 6f, y, pitch, color) }
        }
    }

    /** Width of [places] dot digits. */
    fun width(places: Int, pitch: Float) = places * pitch * 6f - pitch

    /** A colour between [a] and [b]. */
    fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun alpha(color: Int, a: Float) = ((a * 255).toInt().coerceIn(0, 255) shl 24) or (color and 0xFFFFFF)

    /** Feels only make sense while someone looks at the screen. */
    fun awake(context: Context) = context.getSystemService(PowerManager::class.java)?.isInteractive ?: true
}
