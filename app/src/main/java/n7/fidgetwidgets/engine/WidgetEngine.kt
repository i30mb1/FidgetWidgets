package n7.fidgetwidgets.engine

import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.profile.RcPlatformProfiles

/**
 * Every live widget ships in two variants:
 *  - Remote Compose: the launcher itself draws, animates and reads sensors (Android 16+);
 *  - classic: the app renders bitmaps from a foreground service (any Android).
 * This object decides which one a given phone gets.
 */
object WidgetEngine {
    private const val PREFS = "widget_engine"
    private const val KEY_FORCE_CLASSIC = "force_classic"

    /** Document version the system player understands, or -1 when there is no player. */
    fun supportedVersion(): Long =
        if (Build.VERSION.SDK_INT >= 36) RemoteViews.DrawInstructions.getSupportedVersion() else -1

    fun remoteComposeAvailable(): Boolean = supportedVersion() >= 6

    /** Profile matching what the system player can read; only valid when [remoteComposeAvailable]. */
    fun profile(): Profile =
        if (supportedVersion() >= 7) RcPlatformProfiles.WIDGETS_V7 else RcPlatformProfiles.WIDGETS_V6

    fun useRemoteCompose(context: Context): Boolean =
        remoteComposeAvailable() && !forceClassic(context)   // the variant follows the phone; the test switch only works in a debug build

    /** A debug build: test switches ("для проверки") are shown and obeyed only here, never in the release. */
    fun debug(context: Context): Boolean = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Test switch: lets a new phone show the variant old phones will get. */
    fun forceClassic(context: Context): Boolean =
        debug(context) &&
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_FORCE_CLASSIC, false)

    fun setForceClassic(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FORCE_CLASSIC, value).apply()
    }
}
