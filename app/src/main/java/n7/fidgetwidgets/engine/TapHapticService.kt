package n7.fidgetwidgets.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import n7.fidgetwidgets.R
import n7.fidgetwidgets.bottle.BottleWidget
import n7.fidgetwidgets.bubbles.BubbleWidget
import n7.fidgetwidgets.crack.CrackWidget
import n7.fidgetwidgets.advent.AdventWidget
import n7.fidgetwidgets.pet.YardWidget
import n7.fidgetwidgets.spinner.SpinnerWidget
import n7.fidgetwidgets.useless.UselessWidget

/**
 * Plays the haptics of home-screen widgets.
 *
 * On Android 16 the system's widget player receives a document's haptic commands and drops
 * them (its CoreDocument.haptic is an empty method). So a widget document instead fires a host
 * action on touch, with where the finger landed as its metadata; the launcher turns that into
 * this service's PendingIntent. An app in the background may not vibrate, but a foreground
 * service may: this one starts, clicks, and stops a few seconds after the last touch. Android
 * holds back a foreground service's notification for several seconds, so it is normally never
 * shown.
 */
class TapHapticService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val stop = Runnable { stopSelf() }
    private val refreshYard = Runnable { YardWidget.refresh(this) }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // The system may refuse a foreground start (battery saver "Restricted", too many starts): then the touch is still played,
        // and the service stops at once instead of lingering, so it does not crash for not going foreground in time.
        val foreground = goForeground()
        val metadata = intent?.getStringExtra(EXTRA_METADATA).orEmpty()
        Log.i(TAG, "touch '$metadata' at ${intent?.sourceBounds}")
        // where the widget sits on the screen, for moments drawn over the whole screen (ScreenFx)
        if (intent?.action == ACTION_INK) WidgetSpot.remember(this, intent.data?.host.orEmpty(), intent.sourceBounds)
        val parts = metadata.split(';').mapNotNull { it.trim().replace(',', '.').toFloatOrNull() }
        when (intent?.action) {
            ACTION_BUBBLES -> if (parts.size >= 2) BubbleWidget.touched(this, parts[0], parts[1])
            ACTION_SPINNER -> SpinnerWidget.grab(this)
            ACTION_SPINNER_RELEASE -> if (parts.size >= 2) SpinnerWidget.released(this, parts[0], parts[1], parts.getOrElse(2) { 0f })
            ACTION_BOTTLE -> if (parts.size >= 3) BottleWidget.thrown(this, parts[0], parts[1], parts[2])
            ACTION_CRACK -> if (parts.size >= 2) CrackWidget.touched(this, parts[0], parts[1])
            ACTION_USELESS -> UselessWidget.touched(this)
            ACTION_ADVENT -> if (parts.size >= 2) AdventWidget.touched(this, parts[0], parts[1], square = false, bounds = intent.sourceBounds)
            ACTION_ADVENT_SQ -> if (parts.size >= 2) AdventWidget.touched(this, parts[0], parts[1], square = true, bounds = intent.sourceBounds)
            ACTION_INK -> if (parts.size >= 2) n7.fidgetwidgets.ink.InkRegistry.touch(this, intent.data?.host.orEmpty(), parts[0], parts[1], parts.drop(2).toFloatArray())
            ACTION_YARD -> if (parts.size >= 2) {
                YardWidget.touched(this, parts[0], parts[1])
                if (YardWidget.moodChanged) {
                    YardWidget.moodChanged = false
                    // A few seconds after the last tap, not in the middle of a game.
                    handler.removeCallbacks(refreshYard)
                    handler.postDelayed(refreshYard, 3500)
                }
            }
        }
        handler.removeCallbacks(stop)
        if (foreground) handler.postDelayed(stop, LINGER_MS) else stopSelf()
        return START_NOT_STICKY
    }

    private fun goForeground(): Boolean = try {
        startAsForeground(); true
    } catch (t: Exception) {
        Log.w(TAG, "not allowed to go foreground: ${t.javaClass.simpleName}"); false
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Отклик виджетов", NotificationManager.IMPORTANCE_MIN))
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Отклик виджета")
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        else startForeground(ID, notification)
    }

    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()
    @Deprecated("Android 14 calls this one")
    override fun onTimeout(startId: Int) = stopSelf()

    override fun onDestroy() {
        handler.removeCallbacks(stop)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "TapHaptic"
        const val ACTION_BUBBLES = "n7.fidgetwidgets.haptic.BUBBLES"
        const val ACTION_SPINNER = "n7.fidgetwidgets.haptic.SPINNER"
        const val ACTION_SPINNER_RELEASE = "n7.fidgetwidgets.haptic.SPINNER_RELEASE"
        const val ACTION_BOTTLE = "n7.fidgetwidgets.haptic.BOTTLE"
        const val ACTION_CRACK = "n7.fidgetwidgets.haptic.CRACK"
        const val ACTION_USELESS = "n7.fidgetwidgets.haptic.USELESS"
        const val ACTION_YARD = "n7.fidgetwidgets.haptic.YARD"
        const val ACTION_ADVENT = "n7.fidgetwidgets.haptic.ADVENT"
        const val ACTION_ADVENT_SQ = "n7.fidgetwidgets.haptic.ADVENT_SQ"
        const val ACTION_INK = "n7.fidgetwidgets.haptic.INK"
        /** Where the launcher puts the document's action metadata. */
        const val EXTRA_METADATA = "remotecompose_metadata"
        private const val CHANNEL = "widget_haptics"
        private const val ID = 7
        private const val LINGER_MS = 4000L
    }
}
