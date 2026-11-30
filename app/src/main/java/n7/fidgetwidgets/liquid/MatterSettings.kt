package n7.fidgetwidgets.liquid

import android.content.Context

/** The user's choices for the liquid or the sand widget (shared by all its copies on the home screen). */
class MatterSettings private constructor(private val file: String) {
    private fun prefs(context: Context) = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    fun fill(context: Context) = prefs(context).getInt("fill", 0)
    fun pet(context: Context) = prefs(context).getInt("pet", 0)

    fun setFill(context: Context, value: Int) = prefs(context).edit().putInt("fill", value).apply()
    fun setPet(context: Context, value: Int) = prefs(context).edit().putInt("pet", value).apply()

    companion object {
        val liquid = MatterSettings("liquid")
        val sand = MatterSettings("sand")
        fun of(sand: Boolean) = if (sand) this.sand else liquid

        /** How both fillings are drawn: an index into [MatterStyle]. Plotny (dense) by default. */
        fun style(context: Context) = context.getSharedPreferences("matter", Context.MODE_PRIVATE).getInt("look", 1)

        fun setStyle(context: Context, value: Int) =
            context.getSharedPreferences("matter", Context.MODE_PRIVATE).edit().putInt("look", value).apply()

        /** One widget, two fillings: true = sand, false = water. */
        fun isSand(context: Context) =
            context.getSharedPreferences("matter", Context.MODE_PRIVATE).getBoolean("sand", false)

        fun setSand(context: Context, sand: Boolean) =
            context.getSharedPreferences("matter", Context.MODE_PRIVATE).edit().putBoolean("sand", sand).apply()
    }
}
