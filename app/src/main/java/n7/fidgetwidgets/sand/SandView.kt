package n7.fidgetwidgets.sand

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.View
import n7.fidgetwidgets.liquid.LiquidScene

/**
 * The sand running live on the widget's page in the app: the same grid and drawing as the
 * widget, fed by the accelerometer, redrawn on every display frame.
 */
class SandView(context: Context, private val cols: Int, private val look: SandScene.Look) : View(context), SensorEventListener {
    private val grid = SandScene.newGrid(cols, look)
    private var ax = 0f
    private var ay = 9.81f
    private var last = 0L
    private var debt = 0f
    private val bg = Paint().apply { color = 0xFF141416.toInt() }
    private val clip = Path()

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

    override fun onSensorChanged(event: SensorEvent) {
        ax = ax * 0.8f + event.values[0] * 0.2f
        ay = ay * 0.8f + event.values[1] * 0.2f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val pull = LiquidScene.gravity(ax, ay)
        // Steps are paid out by the clock, so the sand runs at the same speed at any frame rate.
        debt += (now - last).coerceIn(0, 100) / 1000f * SandScene.STEPS_PER_SECOND * look.style.fine
        last = now
        while (debt >= 1f) {
            grid.step(pull[0], pull[1])
            debt -= 1f
        }
        val corner = minOf(width, height) * 0.17f
        clip.reset()
        clip.addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), corner, corner, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        val w = SandScene.width(cols, look)
        val s = minOf(width / w, height / LiquidScene.H)
        canvas.translate((width - s * w) / 2f, (height - s * LiquidScene.H) / 2f)
        canvas.scale(s, s)
        SandScene.draw(canvas, grid, look, pull[0], pull[1])
        canvas.restore()
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }
}
