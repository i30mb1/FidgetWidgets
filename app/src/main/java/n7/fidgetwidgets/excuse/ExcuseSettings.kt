package n7.fidgetwidgets.excuse

import android.content.Context

/** The user's choices for the excuse board. Kept next to the board's state. */
object ExcuseSettings {
    /** What the excuse is for; shown above the board. */
    val HEADERS = listOf(
        "Я ОПОЗДАЛ, ПОТОМУ ЧТО",
        "Я НЕ ПРИШЁЛ, ПОТОМУ ЧТО",
        "Я НЕ ОТВЕТИЛ, ПОТОМУ ЧТО",
        "Я НЕ СДЕЛАЛ, ПОТОМУ ЧТО",
    )
    val HEADER_NAMES = listOf("Опоздал", "Не пришёл", "Молчал", "Не сделал")

    /** Colour of the lit dots. */
    val COLORS = listOf(0xFFF4F4F5.toInt(), 0xFFFFB321.toInt(), 0xFF6DF29B.toInt(), 0xFFB03DFF.toInt())
    val COLOR_NAMES = listOf("Белый", "Янтарь", "Зелёный", "Ультрафиолет")

    private fun prefs(context: Context) = context.getSharedPreferences("excuse", Context.MODE_PRIVATE)

    /** A new excuse appears by itself about once an hour. */
    fun auto(context: Context) = prefs(context).getBoolean("auto", false)
    fun header(context: Context) = prefs(context).getInt("header", 0).coerceIn(0, HEADERS.lastIndex)
    fun color(context: Context) = prefs(context).getInt("color", 0).coerceIn(0, COLORS.lastIndex)

    fun setAuto(context: Context, value: Boolean) = prefs(context).edit().putBoolean("auto", value).apply()
    fun setHeader(context: Context, value: Int) = prefs(context).edit().putInt("header", value).apply()
    fun setColor(context: Context, value: Int) = prefs(context).edit().putInt("color", value).apply()
}
