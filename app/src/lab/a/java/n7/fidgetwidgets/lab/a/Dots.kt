package n7.fidgetwidgets.lab.a

import n7.fidgetwidgets.ink.Ink

/** The «Точки» palette of the mock-ups and their dot-matrix digits (docs/mockups/live/harness.js). */
object Dots {
    const val CARD = 0xFF0B0B0C.toInt()
    const val SEAT = 0xFF17191C.toInt()
    const val LINE = 0xFF222428.toInt()
    const val FG = 0xFFF1EFE9.toInt()
    const val DIM = 0xFF8E8C86.toInt()
    const val FAINT = 0xFF3A3D43.toInt()
    const val RED = 0xFFFF3B41.toInt()

    private val DIGITS = mapOf(
        '0' to "01110 10001 10011 10101 11001 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 01110",
        '2' to "01110 10001 00001 00010 00100 01000 11111", '3' to "01110 10001 00001 00110 00001 10001 01110",
        '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
        '6' to "01110 10000 11110 10001 10001 10001 01110", '7' to "11111 00001 00010 00100 01000 01000 01000",
        '8' to "01110 10001 10001 01110 10001 10001 01110", '9' to "01110 10001 10001 01111 00001 00001 01110",
    )

    /** Width of [text] in dot digits at [pitch]. */
    fun width(text: String, pitch: Float) = text.length * 6 * pitch - pitch

    /** [text] (digits only) as dots, top-left at ([x], [y]): plain numbers, no formulas. */
    fun Ink.digits(text: String, x: Float, y: Float, pitch: Float, color: Int) {
        var cx = x
        for (ch in text) {
            val rows = (DIGITS[ch] ?: continue).split(" ")
            for (r in rows.indices) for (c in rows[r].indices) if (rows[r][c] == '1')
                circle(cx + c * pitch + pitch / 2f, y + r * pitch + pitch / 2f, pitch * 0.38f, color)
            cx += 6 * pitch
        }
    }

    fun mix(a: Int, b: Int, k: Float): Int {
        val t = k.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 255) + (((b shr s) and 255) - ((a shr s) and 255)) * t).toInt().coerceIn(0, 255)
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun alpha(color: Int, a: Float) = (color and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
}
