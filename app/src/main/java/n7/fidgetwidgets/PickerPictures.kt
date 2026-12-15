package n7.fidgetwidgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import java.nio.ByteBuffer
import java.util.zip.CRC32

/**
 * The pictures in the launcher's widget list (API 35+; without them a card is empty).
 *
 * Every picture sent makes the launcher read its whole widget list again, on the same thread its "add widget" sheet
 * uses. Sending some forty at once on opening the app made the Nothing launcher crash in that sheet a few seconds
 * later (AddItemActivity, "Required value was null", 01.12.2026): the widget went on the screen only on the second or
 * third try, and the sheet showed no picture. So now: once a day and after an update, only the pictures that changed
 * since they were last sent (a checksum per provider), and [whenQuiet] holds the "add" button until the launcher is done.
 */
object PickerPictures {
    /** How long the launcher may be busy reading its list after the last picture. */
    private const val SETTLE_MS = 6_000L

    @Volatile private var publishing = false
    @Volatile private var lastSent = 0L
    /** Someone is waiting to add a widget: the rest of the pictures go out another time. */
    @Volatile private var hold = false

    fun publish(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("gallery", Context.MODE_PRIVATE)
        val stamp = "${app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime}:${System.currentTimeMillis() / 86_400_000L}"
        if (prefs.getString("pictures", null) == stamp || publishing) return
        publishing = true
        Thread {
            try { if (send(app)) prefs.edit().putString("pictures", stamp).apply() } finally { publishing = false }
        }.apply { name = "picker-pictures"; priority = Thread.MIN_PRIORITY }.start()
    }

    /** False: stopped halfway ([hold]), the rest goes out the next time the app is opened. */
    private fun send(context: Context): Boolean {
        val manager = context.getSystemService(AppWidgetManager::class.java)
        val sums = context.getSharedPreferences("picker_sums", Context.MODE_PRIVATE)
        for (entry in Catalog.entries) for (size in entry.sizes) {
            if (hold) return false
            try {
                val picture = entry.picture(context, size)
                val key = size.provider.name
                val sum = checksum(picture)
                if (sums.getLong(key, 0L) == sum) continue
                val views = RemoteViews(context.packageName, R.layout.widget_classic).apply { setImageViewBitmap(R.id.image, picture) }
                lastSent = SystemClock.elapsedRealtime()
                // false: Android's limit on how often a picture may be set; it is tried again tomorrow
                if (manager.setWidgetPreview(ComponentName(context, size.provider), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views))
                    sums.edit().putLong(key, sum).apply()
            } catch (t: Throwable) {
                Log.w("PickerPictures", "widget picture not set for ${entry.id} ${size.label}", t)
            }
        }
        return true
    }

    private fun checksum(bitmap: Bitmap): Long {
        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        bitmap.copyPixelsToBuffer(buffer)
        return CRC32().apply { update(buffer.array()); update(bitmap.width); update(bitmap.height) }.value
    }

    /** Runs [action] on the main thread once the launcher has had time to take the pictures sent last. */
    fun whenQuiet(action: () -> Unit) {
        val main = Handler(Looper.getMainLooper())
        hold = true
        fun attempt() {
            val wait = if (publishing) 100L else lastSent + SETTLE_MS - SystemClock.elapsedRealtime()
            if (wait <= 0) { hold = false; action() } else main.postDelayed({ attempt() }, wait)
        }
        attempt()
    }

    /**
     * Asks the launcher to put [size] of [entry] on the home screen. Its "add" sheet shows this picture of the widget as it
     * is now. False: this home screen cannot be asked, the person has to add the widget by hand. Kept small: the picture travels to the launcher in one parcel, and a big one sometimes did not show (30.11.2026).
     */
    fun pin(context: Context, entry: CatalogEntry, size: WidgetSize): Boolean {
        val manager = context.getSystemService(AppWidgetManager::class.java)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val full = entry.picture(context, size)
        val k = minOf(1f, PIN_PICTURE / maxOf(full.width, full.height))
        val small = if (k < 1f) Bitmap.createScaledBitmap(full, (full.width * k).toInt(), (full.height * k).toInt(), true) else full
        val picture = RemoteViews(context.packageName, R.layout.widget_classic).apply { setImageViewBitmap(R.id.image, small) }
        val extras = android.os.Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, picture) }
        // the pin waits for the launcher to settle (whenQuiet): if the person has left the app meanwhile, Android refuses it
        // ("must have a foreground activity"), and that crashed the app (Play vitals 05.12.2026)
        return try { manager.requestPinAppWidget(ComponentName(context, size.provider), extras, null) }
        catch (e: IllegalStateException) { Log.w("PickerPictures", "pin refused: the app is not in front", e); true }
    }

    /** The longer side of the picture in the "add" sheet, px. */
    private const val PIN_PICTURE = 640f
}
