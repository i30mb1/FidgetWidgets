package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI
import kotlin.random.Random

private const val BG = 0xFF141416.toInt()
private const val LABEL = 0xFF8A8A93.toInt()
private const val TEXT = 0xFFF4F4F5.toInt()
private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
private const val GOLD = 0xFFFFC94A.toInt()
private const val GREEN = 0xFF3BA65E.toInt()

/** One switch, many widgets: the vibration of the little games. */
object Toys {
    private fun prefs(context: Context) = context.getSharedPreferences("toys", Context.MODE_PRIVATE)
    fun haptics(context: Context, key: String) = prefs(context).getBoolean("haptics_$key", true)
    fun setHaptics(context: Context, key: String, value: Boolean) = prefs(context).edit().putBoolean("haptics_$key", value).apply()
    fun best(context: Context, key: String, default: Float) = prefs(context).getFloat("best_$key", default)
    fun setBest(context: Context, key: String, value: Float) = prefs(context).edit().putFloat("best_$key", value).apply()
}

/** 1 when [x] is (about) the whole number [k]. */
private fun isK(x: X, k: Int): X = 1f - step(abs(x - k.toFloat()) - 0.5f)

// =====================================================================================================
/**
 * Exactly 10, 2×2: tap to start a stopwatch, tap to stop it on 10.00. After three seconds the
 * numbers hide. Easter egg: stop it within two hundredths: everything turns to gold, golden rings
 * go out, golden sparks fly at you and "PERFECT" grows out of the middle.
 */
