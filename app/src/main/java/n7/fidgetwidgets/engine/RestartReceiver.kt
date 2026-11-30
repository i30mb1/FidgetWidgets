package n7.fidgetwidgets.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import n7.fidgetwidgets.liquid.LiquidService
import n7.fidgetwidgets.liquid.LiquidWidget
import n7.fidgetwidgets.sick.SickWidget

/**
 * Wakes the service that draws sand and "Seasick" on the home screen again after the app was
 * updated or the phone restarted. Without it those widgets would sleep ("tap to wake") until
 * the first tap. Android lets an app start a foreground service from exactly these two
 * broadcasts.
 */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED && intent.action != Intent.ACTION_BOOT_COMPLETED) return
        n7.fidgetwidgets.real.Farm.restoreAlarm(context)   // a running farm timer keeps its end signal after a reboot
        if (!LiquidService.needed(context) || LiquidService.running) return
        try {
            context.startForegroundService(Intent(context, LiquidService::class.java))
            Log.i(TAG, "service woken after ${intent.action}")
        } catch (t: Exception) {
            Log.w(TAG, "could not wake the service after ${intent.action}", t)
            LiquidWidget.refresh(context, start = false)
            SickWidget.refresh(context, start = false)
        }
    }

    private companion object {
        const val TAG = "RestartReceiver"
    }
}
