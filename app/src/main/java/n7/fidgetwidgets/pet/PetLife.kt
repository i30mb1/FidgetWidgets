package n7.fidgetwidgets.pet

import android.content.Context
import java.util.Calendar

/**
 * The pet's life, after Glyph Pet: food and joy run down by themselves, feeding and petting fill
 * them, and it sleeps at night. Nothing dies: a neglected pet is just sad and waits. The app keeps
 * these numbers; the widget document shows the mood they add up to.
 */
object PetLife {
    enum class Mood { NORMAL, HUNGRY, SAD, SLEEP }

    /** Points lost per hour, out of 100 (slower than on the Glyph Matrix: a widget is glanced at, not held). */
    private const val FOOD_PER_HOUR = 9f
    private const val JOY_PER_HOUR = 7f
    const val FEED = 35f
    const val PET = 12f

    private fun prefs(context: Context) = context.getSharedPreferences("pet", Context.MODE_PRIVATE)

    class Needs(val food: Float, val joy: Float, val sleeping: Boolean)

    /** The needs now, with the time since they were last saved taken off. */
    fun needs(context: Context, now: Long = System.currentTimeMillis()): Needs {
        val p = prefs(context)
        val last = p.getLong("last", now)
        val hours = ((now - last).coerceAtLeast(0L)) / 3_600_000f
        val food = (p.getFloat("food", 70f) - hours * FOOD_PER_HOUR).coerceIn(0f, 100f)
        val joy = (p.getFloat("joy", 70f) - hours * JOY_PER_HOUR).coerceIn(0f, 100f)
        return Needs(food, joy, night(now))
    }

    private fun save(context: Context, food: Float, joy: Float, now: Long) {
        prefs(context).edit().putFloat("food", food).putFloat("joy", joy).putLong("last", now).apply()
    }

    fun night(now: Long): Boolean {
        val h = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return h >= 23 || h < 7
    }

    fun mood(context: Context): Mood {
        val n = needs(context)
        return when {
            n.sleeping -> Mood.SLEEP
            n.food < 25f -> Mood.HUNGRY
            n.joy < 25f -> Mood.SAD
            else -> Mood.NORMAL
        }
    }

    /** Fed: false when it is full and turns the food down. */
    fun feed(context: Context): Boolean {
        val now = System.currentTimeMillis()
        val n = needs(context, now)
        if (n.food > 92f) return false
        save(context, (n.food + FEED).coerceAtMost(100f), n.joy, now)
        return true
    }

    /** Played with: a lot of joy, a little hunger. */
    fun play(context: Context) {
        val now = System.currentTimeMillis()
        val n = needs(context, now)
        save(context, (n.food - 3f).coerceAtLeast(0f), (n.joy + 22f).coerceAtMost(100f), now)
    }

    fun pet(context: Context) {
        val now = System.currentTimeMillis()
        val n = needs(context, now)
        save(context, n.food, (n.joy + PET).coerceAtMost(100f), now)
    }

    /**
     * What it asks for, if anything: food when hungry, a stroke when sad, the cushion late in the
     * evening, a game when a little bored. The yard shows it as a thought bubble and a ring.
     */
    fun want(context: Context): String? {
        val now = System.currentTimeMillis()
        val n = needs(context, now)
        if (n.sleeping) return null
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return when {
            n.food < 35f -> "fish"
            n.joy < 30f -> "heart"
            hour in 21..22 -> "pillow"
            n.joy < 60f -> "yarn"
            else -> null
        }
    }

    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
}
