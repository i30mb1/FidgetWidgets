package n7.fidgetwidgets.lab.c

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import n7.fidgetwidgets.R
import n7.fidgetwidgets.ink.InkWidgets
import kotlin.concurrent.thread
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * The sensors of part c, as a foreground service:
 *  - «Одуванчик»: a tap on the widget starts this service through the widget's own PendingIntent, so
 *    the start counts as "started by interacting with an app widget / a PendingIntent sent by a
 *    visible app" and may take the microphone type although the app is in the background (Android
 *    14+ rule for while-in-use permissions). It listens 3 s (loudness only, nothing is kept), then
 *    the widget plays the blow.
 * It stops by itself when neither is busy.
 */
class LabSensorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false
    private var lingerUntil = 0L
    private var dying = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Dandelions.ACTION -> blowTap()
            else -> { if (!goForeground(false)) return START_NOT_STICKY }
        }
        scheduleStop(500)
        return START_NOT_STICKY
    }

    // ---- foreground: microphone only while listening

    private fun goForeground(mic: Boolean): Boolean {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Датчики пробных виджетов", NotificationManager.IMPORTANCE_LOW))
        val text = when {
            mic -> "Одуванчик слушает 3 секунды"
            else -> "Виджет отвечает на касание"
        }
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(text)
            .setOngoing(true)
            .build()
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        if (mic) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        return try {
            startForeground(ID, notification, type)
            true
        } catch (t: Exception) {
            // a microphone start the system did not allow (no permission, or not counted as a widget interaction)
            Log.w(TAG, "foreground (mic=$mic) refused: ${t.javaClass.simpleName}: ${t.message}")
            if (mic) false else { stopSelf(); false }
        }
    }

    private val stopCheck = Runnable {
        val now = SystemClock.uptimeMillis()
        if (!listening && lingerUntil <= now) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else scheduleStop(maxOf(300L, lingerUntil - now))
    }

    private fun scheduleStop(ms: Long) {
        handler.removeCallbacks(stopCheck)
        handler.postDelayed(stopCheck, ms)
    }

    private fun linger(ms: Long) { lingerUntil = maxOf(lingerUntil, SystemClock.uptimeMillis() + ms) }

    // ---- «Одуванчик»

    private fun blowTap() {
        if (listening || Dandelions.busy()) { goForeground(listening); return }
        if (!Dandelions.micGranted(this)) {
            goForeground(false)
            Dandelions.show(this, Dandelions.Stage.NOMIC, 1f)
            InkWidgets.click(this, 120)
            linger(1500)
            return
        }
        if (!goForeground(true)) {
            goForeground(false)
            Dandelions.show(this, Dandelions.Stage.NOMIC, 1f)
            linger(1500)
            return
        }
        listening = true
        Dandelions.show(this, Dandelions.Stage.LISTEN, LISTEN_S + 1f)
        InkWidgets.click(this, 170)
        thread(name = "lab-listen") {
            val db = listen((LISTEN_S * 1000).toLong())
            handler.post { heard(db) }
        }
    }

    private fun heard(db: Float) {
        listening = false
        // drop the microphone type at once
        goForeground(false)
        val str = ((db + 42f) / 36f * 100f).coerceIn(0f, 100f)
        Log.i(TAG, "blow: peak %.1f dBFS -> strength %.0f".format(db, str))
        val len = Dandelions.blown(this, str)
        val egg = Dandelions.stage == Dandelions.Stage.EGG
        InkWidgets.click(this, if (str > 8f) 200 else 90)
        if (egg) handler.postDelayed({ InkWidgets.buzz(this, listOf(Triple(0f, 40L, 255), Triple(0.12f, 20L, 140))) }, (Dandelions.EGG_CLIMAX * 1000).toLong())
        handler.postDelayed({ Dandelions.push(this) }, (len * 1000).toLong() + 200)
        linger((len * 1000).toLong() + 600)
        scheduleStop(300)
    }

    /** The loudest 20 ms of [ms], in dBFS (about -90 for silence, 0 for the loudest). Nothing is stored. */
    @SuppressLint("MissingPermission")
    private fun listen(ms: Long): Float {
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate / 5 * 2))
        } catch (t: Exception) { Log.w(TAG, "no recorder: $t"); return -90f }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return -90f }
        val chunk = ShortArray(rate / 50)
        var peak = 0.0
        var silent = 0
        var chunks = 0
        // The answer must come while the person is still blowing (owner, 29.11.2026: «дую — ничего не происходит»,
        // the seeds used to fly only after the whole 3 s window). The room's level is taken from the first 200 ms;
        // a blow is a jump well above it, and 350 ms after the jump the loudest moment is final and the seeds go.
        var floor = 0.0
        var burstEnd = 0L
        try {
            rec.startRecording()
            val start = SystemClock.uptimeMillis()
            val end = start + ms
            while (SystemClock.uptimeMillis() < end) {
                val n = rec.read(chunk, 0, chunk.size)
                if (n <= 0) continue
                var sum = 0.0
                for (i in 0 until n) sum += chunk[i].toDouble() * chunk[i]
                val rms = sqrt(sum / n)
                if (rms < 0.5) silent++
                chunks++
                val now = SystemClock.uptimeMillis()
                if (now - start < 200) { floor = maxOf(floor, rms); continue }
                if (rms > peak) peak = rms
                // a jump of 15 dB over the room, and at least -40 dBFS
                if (burstEnd == 0L && rms > maxOf(floor * 5.6, 330.0)) burstEnd = now + 350
                if (burstEnd != 0L && now >= burstEnd) break
            }
            if (burstEnd == 0L) peak = minOf(peak, floor) // nothing above the room: no blow
            Log.i(TAG, "listen: room %.0f, peak %.0f, blow %s".format(floor, peak, burstEnd != 0L))
        } catch (t: Exception) {
            Log.w(TAG, "recording failed: $t")
        } finally {
            try { rec.stop() } catch (_: Exception) {}
            rec.release()
        }
        // all zeros: the system gave the app a silenced microphone (it is counted as "in the background")
        if (chunks > 0 && silent == chunks) Log.w(TAG, "the microphone gave only silence: no while-in-use access?")
        return if (peak <= 0.0) -90f else (20.0 * log10(peak / 32768.0)).toFloat()
    }

    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }

    override fun onDestroy() {
        dying = true
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "LabSensors"
        private const val CHANNEL = "lab_sensors"
        private const val ID = 9394
        private const val FRAME_MS = 50L
        private const val LISTEN_S = 3f
    }
}
