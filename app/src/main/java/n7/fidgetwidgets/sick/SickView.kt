package n7.fidgetwidgets.sick

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View

/**
 * "Seasick" running live on its page in the app: shake the phone, or tap the face, until it
 * cannot take any more.
 */
@SuppressLint("ViewConstructor")
class SickView(context: Context, hero: Int, private val haptics: Boolean) : View(context), SensorEventListener {
    private val sim = Seasick(hero)
    private val scene = SickScene().apply { ink = SickInk.ALL[Seasick.ink(context)] }
    private val shake = Shake()
    private var last = 0L

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val sm = context.getSystemService(SensorManager::class.java)
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        last = SystemClock.uptimeMillis()
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        context.getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onDetachedFromWindow()
    }

    override fun onSensorChanged(event: SensorEvent) = shake.feed(event.values[0], event.values[1])

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) sim.poke()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = ((now - last).coerceIn(1, 50)) / 1000f
        last = now
        sim.step(shake.x, shake.y, dt)
        if (haptics) SickHaptics.play(context, sim)
        scene.draw(canvas, width, height, sim)
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

}

/** Turns accelerometer readings into "how hard the phone is being shaken", -1..1 on each axis. */
class Shake {
    private var slowX = 0f
    private var slowY = 9.81f
    var x = 0f; private set
    var y = 0f; private set

    fun feed(ax: Float, ay: Float) {
        // What is left after taking away the slow part (gravity, a tilt) is the shaking.
        slowX += (ax - slowX) * 0.06f
        slowY += (ay - slowY) * 0.06f
        x = (-(ax - slowX) / 6f).coerceIn(-1f, 1f)
        y = ((ay - slowY) / 6f).coerceIn(-1f, 1f)
    }
}
