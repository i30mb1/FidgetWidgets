package n7.fidgetwidgets.lab.e

import android.content.Context
import n7.fidgetwidgets.engine.DotFont
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.X

/** The «Точки» palette of the mock-ups (docs/mockups/live/harness.js). */
object Pal {
    const val CARD = 0xFF0B0B0C.toInt()
    const val LINE = 0xFF222428.toInt()
    const val FG = 0xFFF1EFE9.toInt()
    const val DIM = 0xFF8E8C86.toInt()
    const val FAINT = 0xFF3A3D43.toInt()
    const val RED = 0xFFFF3B41.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    fun a(color: Int, alpha: Float) = (color and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)
}

/** One dot digit (5×7 of [DotFont]) whose value is the number [value] (0..9), top-left dot centre at ([x], [y]). */
fun Ink.dotDigit(value: X, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
    for (n in 0..9) pick(value, n) {
        DotFont.forEachDot(n.toString()) { cx, cy -> circle(x + cx * pitch, y + cy * pitch, r, color) }
    }
}

/** A fixed text in dot letters. */
fun Ink.dotText(text: String, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
    DotFont.forEachDot(text) { cx, cy -> circle(x + cx * pitch, y + cy * pitch, r, color) }
}

/** A small prefs store per widget: haptics and the app's copy of what must outlive a document. */
class Store(private val name: String) {
    private fun p(context: Context) = context.getSharedPreferences("lab_e_$name", Context.MODE_PRIVATE)
    fun haptics(context: Context) = p(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, on: Boolean) = p(context).edit().putBoolean("haptics", on).apply()
    fun int(context: Context, key: String, def: Int = 0) = p(context).getInt(key, def)
    fun setInt(context: Context, key: String, value: Int) = p(context).edit().putInt(key, value).apply()
    fun str(context: Context, key: String) = p(context).getString(key, "").orEmpty()
    fun setStr(context: Context, key: String, value: String) = p(context).edit().putString(key, value).apply()
}
