package n7.fidgetwidgets.liquid

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import n7.fidgetwidgets.R
import n7.fidgetwidgets.sand.SandScene
import n7.fidgetwidgets.sand.SandGrid
import n7.fidgetwidgets.sick.Seasick
import n7.fidgetwidgets.sick.Shake
import n7.fidgetwidgets.sick.SickScene
import n7.fidgetwidgets.sick.SickHaptics
import n7.fidgetwidgets.sick.SickWidget
import android.appwidget.AppWidgetManager
import java.util.Locale

/**
 * Draws the widgets the launcher cannot play by itself. While this foreground service is alive
 * it reads the accelerometer, simulates liquid and sand, and pushes a fresh bitmap to those
 * widgets about 25 times a second. The app starts it when such a widget is set up, a tap on the
 * widget starts it too, and another tap stops it. While the screen is off it sleeps. While the phone lies still and
 * nothing on the widgets moves, it draws only [IDLE_MS] apart and reads the sensor slowly (the owner, 05.12.2026: battery).
 */
class LiquidService : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private var ax = 0f
    private var ay = 9.81f
    private var az = 0f
    private var lastStep = 0L
    private var started = 0L
    private var frames = 0
    private var fpsMark = 0L
    private var pushMs = 0f

    /** One heap of grains per sand copy; made anew when its shape or look changes. */
    private class Sand(val key: String, val grid: SandGrid, var debt: Float = 0f, var shown: Boolean = false, var guest: n7.fidgetwidgets.sand.SandGuest? = null,
                       /** When the treasure was taken (0: it is there); when its next check is due. */
                       var goneAt: Long = 0L, var nextCall: Long = 0L)
    private val sands = HashMap<Int, Sand>()
    /** One seasick face per copy; made anew when the hero changes. */
    /** [armed]: a tap woke it, so the phone's shaking makes it sick until it throws up once (see [Seasick.shakeAlways]). */
    private class Sick(val sim: Seasick, var shown: Boolean = false, var armed: Boolean = false)
    private val sicks = HashMap<Int, Sick>()
    private val sickScene = SickScene()
    private val shake = Shake()
    /** [last]: the frame sent last; the same picture is not sent again (the dot grid often looks alike frame after frame). */
    private class Water(val key: String, val sim: WaterSim, var last: android.graphics.Bitmap? = null)
    private val waters = HashMap<Int, Water>()

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) pause() else resume()
        }
    }
    private var paused = false

    /** The phone lies still and nothing moves: a tick every [IDLE_MS], the sensor at UI rate. */
    private var idle = false
    /** Where gravity stood when the phone last moved, and when that was. */
    private var restX = 0f
    private var restY = 9.81f
    private var restZ = 0f
    private var stillSince = 0L
    /** Something on a widget is still moving this tick (sand falling, water sloshing, a sick face, Glitch digging). */
    private var busy = false
    private var pushes = 0

    private fun listen(rate: Int) {
        val sm = getSystemService(SensorManager::class.java)
        sm.unregisterListener(this)
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, rate) }
    }

    /** The phone moved (or a tap came): full speed at once. */
    private fun wakeUp(now: Long) {
        stillSince = now
        if (!idle) return
        idle = false
        Log.i(TAG, "awake")
        if (paused) return
        listen(SensorManager.SENSOR_DELAY_GAME)
        handler.removeCallbacks(tick)
        lastStep = SystemClock.uptimeMillis()
        handler.post(tick)
    }

    private fun moved(): Boolean {
        val dx = ax - restX; val dy = ay - restY; val dz = az - restZ
        if (dx * dx + dy * dy + dz * dz < MOVE * MOVE && kotlin.math.abs(shake.x) + kotlin.math.abs(shake.y) < SHAKE) return false
        restX = ax; restY = ay; restZ = az
        return true
    }

    /** A value asked of the system or the settings at most once a second (it was every frame, 25 times a second). */
    private class Slow<T>(val load: () -> T) {
        private var at = -1L
        private var value: T? = null
        @Suppress("UNCHECKED_CAST")
        fun get(now: Long): T { if (at < 0 || now - at >= 1000L) { value = load(); at = now }; return value as T }
        fun forget() { at = -1L }
    }
    private val copies = Slow { LiquidWidget.copies(this).filter { !LiquidWidget.playsItself(this, it) } }
    private val sandLook = Slow { SandScene.Look.load(this) }
    private val waterLook = Slow { LiquidScene.Look.load(this) }
    private val tankSensors = Slow { n7.fidgetwidgets.aquarium.AquariumDef.needsSensors(this) }
    private val tiltToys = Slow { n7.fidgetwidgets.toys.Tilt.placed(this) }
    private val sickIds = Slow { SickWidget.ids(this) }
    private val hero = Slow { Seasick.hero(this) }
    private val sickHaptics = Slow { Seasick.haptics(this) }
    private val sickInk = Slow { n7.fidgetwidgets.sick.SickInk.ALL[Seasick.ink(this)] }
    private val doomscroll = n7.fidgetwidgets.sick.Doomscroll.Watch()
    private val sickShakeAlways = Slow { Seasick.shakeAlways(this) }
    /** The sand copy Glitch is visiting now (-1: none): asked of the visits once a second. */
    private val sandHost = Slow {
        val v = n7.fidgetwidgets.ghost.Visits
        if (v.away(this) != v.SAND) -1
        else LiquidWidget.copies(this).firstOrNull { it.sand && v.at(this, v.SAND, it.provider) }?.id ?: -1
    }
    /** The sand copy he would visit (the wide one when both stand): only it calls him. */
    private val sandHome = Slow {
        val host = n7.fidgetwidgets.ghost.Visits.host(this, n7.fidgetwidgets.ghost.Visits.SAND)
        LiquidWidget.copies(this).firstOrNull { it.sand && it.provider == host }?.id ?: -1
    }
    private fun forgetSlow() = listOf(copies, sandLook, sandHost, sandHome, waterLook, tankSensors, tiltToys, sickIds, hero, sickHaptics, sickInk, sickShakeAlways).forEach { it.forget() }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            val elapsed = (now - lastStep).coerceIn(1, 100)
            val dt = elapsed / 1000f
            lastStep = now
            val pull = LiquidScene.gravity(ax, ay)
            busy = false

            val t0 = SystemClock.elapsedRealtimeNanos()
            val context = this@LiquidService
            for (copy in copies.get(now)) {
                val frame = if (copy.sand) {
                    val look = sandLook.get(now)
                    val key = "${copy.cols}/${look.key}"
                    val sand = sands[copy.id]?.takeIf { it.key == key }
                        ?: Sand(key, SandScene.newGrid(copy.cols, look)).also { sands[copy.id] = it }
                    sand.debt += dt * SandScene.STEPS_PER_SECOND * look.style.fine
                    var moved = 0
                    while (sand.debt >= 1f) {
                        sand.grid.step(pull[0], pull[1])
                        moved += sand.grid.moved
                        sand.debt -= 1f
                    }
                    sand.debt = sand.debt.coerceAtMost(3f)
                    // Glitch's visit (ghost/Visits.kt): he comes, digs for the odd grain, flies home when he has it
                    val hosting = sandHost.get(now) == copy.id
                    if (hosting && sand.guest == null) sand.guest = n7.fidgetwidgets.sand.SandGuest()
                    if (!hosting && sand.guest != null) { sand.guest?.release(sand.grid, look.style.pitch); sand.guest = null; sand.shown = false }
                    if (sand.guest == null) treasure(context, copy, sand, now, pull[0], pull[1])
                    sand.guest?.let { guest ->
                        guest.step(sand.grid, look.style.pitch, pull[0], pull[1], dt)
                        if (guest.done) { sand.guest = null; sand.shown = false; n7.fidgetwidgets.ghost.Visits.comeHome(context); sandHost.forget() }
                    }
                    // Sand at rest looks the same frame after frame: do not send it again.
                    if (moved != 0 || sand.guest != null) busy = true
                    if (moved == 0 && sand.shown && sand.guest == null) continue
                    sand.shown = true
                    SandScene.render(copy.frameWidth, LiquidWidget.FRAME_HEIGHT, sand.grid, look, pull[0], pull[1], guest = sand.guest)
                } else {
                    val look = waterLook.get(now)
                    val key = "${copy.cols}/${look.style}"
                    val water = waters[copy.id]?.takeIf { it.key == key }
                        ?: Water(key, WaterSim(copy.cols, look.style.rows)).also { waters[copy.id] = it }
                    water.sim.step(pull[0], pull[1], dt)
                    if (!water.sim.calm) busy = true
                    val picture = LiquidScene.render(copy.frameWidth, LiquidWidget.FRAME_HEIGHT, water.sim, look)
                    if (water.last?.sameAs(picture) == true) continue
                    water.last = picture
                    picture
                }
                pushes++
                LiquidWidget.push(context, copy, frame)
            }
            // idle: ticks are already 2.5 times rarer, so the tank draws on each
            if (tankSensors.get(now)) n7.fidgetwidgets.aquarium.AquariumDef.sensed(context, ax, dt, if (idle) 0 else frames)
            // the jelly and the magnetic drop with the phone's tilt on (toys/Tilt.kt)
            for (toy in tiltToys.get(now)) if (toy.sensed(context, ax, ay, dt)) { busy = true; pushes++ }
            val hero = hero.get(now)
            val buzz = sickHaptics.get(now)
            val shakeAlways = sickShakeAlways.get(now)
            sickScene.ink = sickInk.get(now)
            if (sickIds.get(now).isNotEmpty()) doomscroll.look(context, now)
            for (id in sickIds.get(now)) {
                val sick = sickOf(id, hero)
                // the phone's shaking makes it sick always, or (the default) only after a tap on it, until it throws up once: a copy
                // forgotten on another home screen page kept throwing up and buzzing in a pocket (the owner, 01.12.2026: the launcher
                // had put extra copies on pages out of sight); the owner chooses in the settings
                val shaken = shakeAlways || sick.armed
                sick.sim.step(if (shaken) shake.x else 0f, if (shaken) shake.y else 0f, dt)
                if (sick.sim.startedNow) sick.armed = false
                if (buzz) SickHaptics.play(context, sick.sim)
                // throwing up: over the whole screen too, when allowed and the home screen has told where the widget is
                if (sick.sim.startedNow) {
                    // not told where the widget is (no tap yet): from the middle of the screen
                    val dm = resources.displayMetrics
                    val spot = n7.fidgetwidgets.engine.WidgetSpot.of(context, "sick$id")
                        ?: android.graphics.Rect(dm.widthPixels / 4, dm.heightPixels * 2 / 5, dm.widthPixels * 3 / 4, dm.heightPixels * 2 / 5 + dm.widthPixels / 2)
                    val (mx, my) = sick.sim.mouth()
                    // over the screen every time (the owner, 01.12.2026: it was once in 90 s, then 30; "there is a switch to turn it off")
                    val shown = n7.fidgetwidgets.engine.ScreenFx.show(context, kind = "sick") { n7.fidgetwidgets.sick.SickSplash(spot, mx, my, (now % 100000).toInt(), sickInk.get(now)) }
                    Log.i(TAG, "sick $id throws up, over the screen: $shown at $spot")
                    // every third time Glitch at home on his clock throws up too (ghost/GhostVomit.kt)
                    n7.fidgetwidgets.ghost.GhostVomit.onSick(context, shown)
                }
                // A calm face looks the same frame after frame: do not send it again.
                val calm = sick.sim.sick <= 0f && !sick.sim.busy && kotlin.math.abs(sick.sim.x) + kotlin.math.abs(sick.sim.y) < 0.05f
                if (!calm) busy = true
                if (calm && sick.shown) continue
                sick.shown = true
                pushes++
                SickWidget.push(context, id, sickScene.render(SickWidget.FRAME, sick.sim))
            }
            pushMs = pushMs * 0.9f + (SystemClock.elapsedRealtimeNanos() - t0) / 1e6f * 0.1f
            frames++
            if (now - fpsMark >= 1000) {
                Log.i(TAG, String.format(Locale.US, "ticks %d fps, pushed %d, avg tick %.1f ms%s", frames, pushes, pushMs, if (idle) ", idle" else ""))
                frames = 0
                pushes = 0
                fpsMark = now
            }
            if (moved() || busy) stillSince = now
            // something began to move by itself (Glitch came, sand was dug): full speed again
            if (idle && busy) { idle = false; listen(SensorManager.SENSOR_DELAY_GAME) }
            if (!idle && now - stillSince >= STILL_MS) {
                idle = true
                Log.i(TAG, "idle: the phone lies still, nothing moves")
                listen(SensorManager.SENSOR_DELAY_UI)
            }
            handler.postDelayed(this, if (idle) IDLE_MS else FRAME_MS)
        }
    }

    /** The system did not let this start go foreground: the service is stopping and draws nothing. */
    private var refused = false

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Живые виджеты", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Живой виджет работает")
            .setContentText("Двигает виджеты по наклону телефона: вода и песок, «Укачало», аквариум, желе и капля")
            .build()
        try {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (t: Exception) {
            // the system may refuse a foreground start from the background: no crash, the widgets keep their still pictures
            Log.w(TAG, "not allowed to go foreground: ${t.javaClass.simpleName}")
            refused = true
            stopSelf()
            return
        }

        listen(SensorManager.SENSOR_DELAY_GAME)
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })
        running = true
        lastStep = SystemClock.uptimeMillis()
        started = lastStep
        stillSince = lastStep
        fpsMark = lastStep
        handler.post(tick)
        Log.i(TAG, "started")
    }

    /**
     * The ultraviolet grain (sand/SandGuest.kt, the owner 01.12.2026): taken by Glitch, a new one falls in from the top
     * twenty seconds later; buried, it calls him, checked every three minutes.
     */
    private fun treasure(context: Context, copy: LiquidWidget.Copy, sand: Sand, now: Long, gx: Float, gy: Float) {
        val tr = n7.fidgetwidgets.sand.SandTreasure
        if (tr.find(sand.grid) < 0) {
            if (sand.goneAt == 0L) sand.goneAt = now
            else if (now - sand.goneAt > tr.AGAIN_MS && tr.drop(sand.grid)) { sand.goneAt = 0L; sand.shown = false }
        }
        if (copy.id != sandHome.get(now)) return
        if (sand.nextCall == 0L) sand.nextCall = now + tr.CALL_MS
        if (now < sand.nextCall) return
        sand.nextCall = now + tr.CALL_MS
        if (tr.buried(sand.grid, gx, gy)) n7.fidgetwidgets.ghost.Visits.call(context, n7.fidgetwidgets.ghost.Visits.SAND)
        sandHost.forget()
    }

    private fun sickOf(id: Int, hero: Int): Sick =
        sicks[id]?.takeIf { it.sim.hero == hero } ?: Sick(Seasick(hero)).also { sicks[id] = it }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (refused) return START_NOT_STICKY
        forgetSlow()      // a tap or a change in the app: read the widgets and settings anew at once
        wakeUp(SystemClock.uptimeMillis())
        if (intent?.action == ACTION_POKE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            if (id >= 0) sickOf(id, Seasick.hero(this)).apply { sim.poke(); armed = true }
            n7.fidgetwidgets.engine.WidgetSpot.remember(this, "sick$id", intent.sourceBounds)
            Log.i(TAG, "poke $id at ${intent.sourceBounds}")
            return START_NOT_STICKY
        }
        // A tap on a stopped widget creates the service. A tap on a running one does nothing: it used to stop it, which looked like
        // a bug (the owner, 29.11.2026). The service stops when the last widget it draws is taken off the home screen.
        return START_NOT_STICKY
    }

    /** Screen off: stop reading the sensor and drawing, but stay alive. */
    private fun pause() {
        if (paused) return
        paused = true
        handler.removeCallbacks(tick)
        getSystemService(SensorManager::class.java).unregisterListener(this)
    }

    private fun resume() {
        if (!paused) return
        paused = false
        idle = false
        forgetSlow()
        listen(SensorManager.SENSOR_DELAY_GAME)
        lastStep = SystemClock.uptimeMillis()
        stillSince = lastStep
        handler.post(tick)
    }

    private fun shutdown() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (refused) { super.onDestroy(); return }      // nothing was set up
        running = false
        handler.removeCallbacks(tick)
        getSystemService(SensorManager::class.java).unregisterListener(this)
        unregisterReceiver(screen)
        LiquidWidget.refresh(this, start = false)
        SickWidget.refresh(this, start = false)
        Log.i(TAG, "stopped")
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        shake.feed(event.values[0], event.values[1])
        ax = ax * 0.8f + event.values[0] * 0.2f
        ay = ay * 0.8f + event.values[1] * 0.2f
        az = az * 0.8f + event.values[2] * 0.2f
        if (idle && moved()) wakeUp(SystemClock.uptimeMillis())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val TAG = "LiquidFgs"
        const val ACTION_TOGGLE = "n7.fidgetwidgets.liquid.TOGGLE"
        const val ACTION_POKE = "n7.fidgetwidgets.sick.POKE"

        /** True while some widget on the home screen needs this service to draw it. */
        fun needed(context: Context): Boolean =
            LiquidWidget.copies(context).any { !LiquidWidget.playsItself(context, it) } || SickWidget.ids(context).isNotEmpty() ||
                n7.fidgetwidgets.aquarium.AquariumDef.needsSensors(context) || n7.fidgetwidgets.toys.Tilt.placed(context).isNotEmpty()

        /** Starts the service if a widget needs it and it is not running (Android allows this only at some moments: from the app, after a tap). */
        fun wake(context: Context) {
            if (running || !needed(context)) return
            try { context.startForegroundService(Intent(context, LiquidService::class.java)) } catch (t: Exception) { Log.i(TAG, "not started from here: ${t.javaClass.simpleName}") }
        }
        /** Stops it when nothing needs it any more. */
        fun rest(context: Context) { if (!needed(context)) context.stopService(Intent(context, LiquidService::class.java)) }
        private const val CHANNEL = "live_widgets"
        private const val FRAME_MS = 40L
        /** A tick while the phone lies still and nothing moves (not longer: the simulations step at most 0.1 s at a time). */
        private const val IDLE_MS = 100L
        /** How long the phone and the widgets must be still before [IDLE_MS]. */
        private const val STILL_MS = 3000L
        /** A change of gravity, m/s², that counts as the phone moving (about three degrees). */
        private const val MOVE = 0.5f
        /** Shaking ([Shake], 0..1 per axis) that counts as the phone moving. */
        private const val SHAKE = 0.08f

        @Volatile
        var running = false
    }
}
