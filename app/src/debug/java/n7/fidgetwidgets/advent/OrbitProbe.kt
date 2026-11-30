package n7.fidgetwidgets.advent

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.Log
import android.widget.RemoteViews
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.real.IslandDef
import n7.fidgetwidgets.real.IslandWidget
import org.json.JSONObject
import kotlin.math.PI

/**
 * Debug only: can the home screen fly round the paper island? Every card is flat, so a camera
 * circling the island only moves each card along an ellipse, narrows it and leans it: formulas the
 * launcher can run. This puts a trial into the island widget: the ground turns, a dozen cards
 * (each a cross of two planes) turn with it; it drifts round by itself and a tap gives it a spin.
 *
 * `adb shell am broadcast -n n7.fidgetwidgets/.advent.OrbitProbe` (`--ei sectors 8`, `--ei cards 12`);
 * `--ez restore true` puts the island back.
 */
class OrbitProbe : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("restore", false)) { IslandDef.refresh(context); return }
        val pending = goAsync()
        kotlin.concurrent.thread(name = "orbit") {
            try {
                val bytes = if (intent.getBooleanExtra("swing", false)) swing(context) else document(context, intent.getIntExtra("sectors", 8), intent.getIntExtra("cards", 16), intent.getBooleanExtra("cross", false))
                AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, IslandWidget::class.java), RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build()))
                Log.i("OrbitProbe", "orbit document ${bytes.size} bytes sent")
            } catch (t: Throwable) {
                Log.e("OrbitProbe", "orbit failed", t)
            } finally { pending.finish() }
        }
    }

    /**
     * The third trial: the camera only sways a little to either side (and a tap nudges it). The page
     * (drawn with sea to spare) and the shadows turn under the cards; every card keeps facing the
     * viewer. At rest the picture is exactly the island as it was drawn.
     */
    private fun swing(context: Context): ByteArray {
        val w = 520f
        val h = 260f
        val cx = 262f
        val cy = 168f
        val sinP = kotlin.math.sin(Math.toRadians(43.0)).toFloat()
        fun bmp(name: String): Bitmap? = try { context.assets.open("island/$name").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        val json = JSONObject(context.assets.open("island/pieces.json").bufferedReader().use { it.readText() })
        val u = w / json.getDouble("width").toFloat()
        val list = json.getJSONArray("pieces")
        val all = (0 until list.length()).map { list.getJSONObject(it) }
        val wide = bmp("ground_wide.webp")!!
        val t = V(0)
        val phi = sin(t * 0.45f) * 0.24f + n7.fidgetwidgets.ink.spring(V(1), 4.5f, 1.3f) * 0.3f
        val ink = Ink().apply {
            at(cx, cy, null, k(1f), k(sinP)) {
                at(k(0f), k(0f), phi * (180f / PI.toFloat())) {
                    at(0f, 0f, null, k(1f), k(1f / sinP)) {
                        image(wide, -130f - cx, -65f - cy, 780f, 390f)
                        for (p in all) {
                            fun f(key: String) = p.optDouble(key, 0.0).toFloat() * u
                            val sb = bmp("s_${p.getString("id")}.webp") ?: continue
                            image(sb, f("sx") - cx, f("sy") - cy, f("sw"), f("sh"))
                        }
                    }
                }
            }
            for ((i, p) in all.withIndex().sortedBy { it.value.optDouble("depth", it.index.toDouble()) }) {
                fun f(key: String) = p.optDouble(key, 0.0).toFloat() * u
                val b = bmp("p_${p.getString("id")}.webp") ?: continue
                val x = f("hx") - cx
                val z = (f("hy") - cy) / sinP
                val sway = p.optDouble("sway", 0.0).toFloat()
                val wind = (sin(t * 0.9f + x * 0.012f) * 0.6f + sin(t * 1.7f + x * 0.02f + i) * 0.4f) * sway
                at(cos(phi) * x - sin(phi) * z + cx, (sin(phi) * x + cos(phi) * z) * sinP + cy, wind) { image(b, f("x") - f("hx"), f("y") - f("hy"), f("w"), f("h")) }
            }
        }
        val HIT_AT = FIRST
        return InkDoc.build(WidgetEngine.profile(), w, h, "Swing probe", 1, ink, 0xFF8FC6CC.toInt(), null,
            update = { set(HIT_AT, with(c) { v(HIT_AT) + v(T1) * (clock + InkDoc.SHIFT - v(HIT_AT)) }) },
            values = { with(c) { arrayOf(clock, stored(clock - v(HIT_AT) + InkDoc.SHIFT)) } })
    }

    private class Card(val x: Float, val z: Float, val bmp: Bitmap, val dx: Float, val dy: Float, val w: Float, val h: Float)

    private fun document(context: Context, sectors: Int, max: Int, cross: Boolean): ByteArray {
        val w = 520f
        val h = 260f
        val cx = 270f
        val cy = 168f
        val pitch = Math.toRadians(43.0)
        val sinP = kotlin.math.sin(pitch).toFloat()
        fun bmp(name: String): Bitmap? = try { context.assets.open("island/$name").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        val json = JSONObject(context.assets.open("island/pieces.json").bufferedReader().use { it.readText() })
        val u = w / json.getDouble("width").toFloat()
        val want = listOf("dune", "shell", "sprout", "crab", "grass tuft", "red flowers", "flower bush", "rocks", "palm", "palm 2", "palm 3", "sandcastle", "campfire", "banana plant", "totem", "yellow flowers").take(max)
        val list = json.getJSONArray("pieces")

        // the page as seen from straight above: the ground with the chosen cards' shadows, stretched back out, fading into plain sea
        val px = 2f                                    // pixels per unit
        val ground = bmp("ground.webp")!!
        val flatGround = Bitmap.createBitmap((w * px).toInt(), (h * px).toInt(), Bitmap.Config.ARGB_8888)
        val gc = Canvas(flatGround)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        gc.drawBitmap(ground, null, RectF(0f, 0f, w * px, h * px), paint)
        val cards = ArrayList<Card>()
        for (i in 0 until list.length()) {
            val p = list.getJSONObject(i)
            if (p.getString("name") !in want) continue
            val id = p.getString("id")
            fun f(key: String) = p.optDouble(key, 0.0).toFloat() * u
            bmp("s_$id.webp")?.let { gc.drawBitmap(it, null, RectF(f("sx") * px, f("sy") * px, (f("sx") + f("sw")) * px, (f("sy") + f("sh")) * px), paint) }
            cards += Card(f("hx") - cx, (f("hy") - cy) / sinP, bmp("p_$id.webp")!!, f("x") - f("hx"), f("y") - f("hy"), f("w"), f("h"))
        }
        val radius = 330f
        val size = (radius * 2 * px).toInt()
        val top = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val tc = Canvas(top)
        val sea = 0xFF8FC6CC.toInt()
        tc.drawColor(sea)
        tc.save()
        tc.translate(size / 2f, size / 2f)
        tc.scale(1f, 1f / sinP)
        tc.drawBitmap(flatGround, -cx * px, -cy * px, paint)
        tc.restore()
        val fade = Paint(Paint.ANTI_ALIAS_FLAG)
        fade.shader = RadialGradient(size / 2f, size / 2f, radius * px, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, sea, sea), floatArrayOf(0f, 0.6f, 0.76f, 1f), Shader.TileMode.CLAMP)
        tc.drawRect(0f, 0f, size.toFloat(), size.toFloat(), fade)

        // the drawing: V(0) the clock, V(1) the angle round the island (radians)
        val phi = V(1)
        val ink = Ink().apply {
            at(cx, cy, null, k(1f), k(sinP)) { at(k(0f), k(0f), phi * (180f / PI.toFloat())) { image(top, -radius, -radius, radius * 2, radius * 2) } }
            val sector = floor(phi / (2f * PI.toFloat() / sectors))
            for (j in 0 until sectors) {
                val mid = (j + 0.5f) * (2f * PI.toFloat() / sectors)
                val order = cards.sortedBy { it.x * kotlin.math.sin(mid) + it.z * kotlin.math.cos(mid) }
                gate(1f - step(abs(sector - j.toFloat()) - 0.5f), cx, cy) {
                    for (c in order) {
                        val sx = cos(phi) * c.x - sin(phi) * c.z + cx
                        val sy = (sin(phi) * c.x + cos(phi) * c.z) * sinP + cy
                        // the two planes of the cross
                        // cards that always face the viewer: only their places go round
                        if (!cross) at(sx, sy) { image(c.bmp, c.dx, c.dy, c.w, c.h) }
                        else for (turn in 0..1) {
                            val a = phi + turn * (PI.toFloat() / 2f)
                            at(sx, sy, null, cos(a), k(1f)) {
                                skew(sin(a) * sinP)
                                image(c.bmp, c.dx, c.dy, c.w, c.h)
                            }
                        }
                    }
                }
            }
        }
        val VEL = FIRST
        val PHI = FIRST + 1
        val LAST = FIRST + 2
        return InkDoc.build(WidgetEngine.profile(), w, h, "Orbit probe", 3, ink, sea, null,
            update = {
                with(c) {
                    val dt = androidx.compose.remote.creation.clamp(0f, 0.05f, clock - v(LAST))
                    set(LAST, clock)
                    set(VEL, v(VEL) * 0.975f + v(T1) * 2.6f)
                    set(PHI, (v(PHI) + (v(VEL) + 0.22f) * dt + 6.2831855f) % 6.2831855f)
                }
            },
            values = { arrayOf(clock, v(PHI)) })
    }
}
