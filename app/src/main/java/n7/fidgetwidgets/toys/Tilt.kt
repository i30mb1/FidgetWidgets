package n7.fidgetwidgets.toys

import android.content.Context
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.liquid.LiquidService

/**
 * A toy that moves with the phone, as the sand does (the owner, 15.12.2026), when its switch is on. The home screen gives a
 * document no sensors (docs/remote-compose-state.md), so then the app draws it: [LiquidService] calls [sensed] 25 times a
 * second. Off (the default) the home screen plays the document: smoother, the finger can pull it, no service.
 */
interface Tilting {
    /** The pull along the screen, m/s²: [ax] (left edge down is positive), [ay] (9.8 upright); sends a frame if anything moves. Returns whether it does. */
    fun sensed(context: Context, ax: Float, ay: Float, dt: Float): Boolean
    /** The phone's pull is forgotten: the toy stands straight. */
    fun level()
}

object Tilt {
    private val ALL: List<InkDef> get() = listOf(JellyDef, FerroDef)

    private fun prefs(context: Context) = context.getSharedPreferences("toys", Context.MODE_PRIVATE)
    fun on(context: Context, key: String) = prefs(context).getBoolean("tilt_$key", false)

    fun set(context: Context, def: InkDef, value: Boolean) {
        prefs(context).edit().putBoolean("tilt_${def.key}", value).apply()
        if (!value) (def as Tilting).level()
        def.refresh(context)
        if (value) LiquidService.wake(context) else LiquidService.rest(context)
    }

    /** Those on the home screen the service must draw. */
    fun placed(context: Context): List<Tilting> = ALL.filter { on(context, it.key) && InkWidgets.placed(context, it.provider) }.map { it as Tilting }
}
