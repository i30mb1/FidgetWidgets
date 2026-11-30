package n7.fidgetwidgets.advent

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.modifiers.RecordingModifier
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.pet.YardWidget

/**
 * Debug only: does the home screen run AGSL shaders inside a Remote Compose document?
 * `adb shell am broadcast -n n7.fidgetwidgets/.advent.ShaderProbe` puts a test document (an
 * animated aurora from noise) into the yard widget; `--ez restore true` puts the yard back.
 */
class ShaderProbe : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("restore", false)) { YardWidget.refresh(context); return }
        val pending = goAsync()
        kotlin.concurrent.thread(name = "probe") { try { send(context, intent) } finally { pending.finish() } }
    }

    private fun send(context: Context, intent: Intent) {
        try {
            val bytes = if (intent.getBooleanExtra("island", false)) frames(islandFrames(context)) else if (intent.getBooleanExtra("candle", false)) frames(ShaderBake.bake(24, 520, 260)) else document()
            val views = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
            AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, YardWidget::class.java), views)
            Log.i(TAG, "probe document ${bytes.size} bytes sent")
        } catch (t: Throwable) {
            Log.e(TAG, "probe failed", t)
        }
    }

    private fun document(): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, 520),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, 260),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Shader probe"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(WidgetEngine.profile(), *header) {
            root {
                box(RecordingModifier().fillMaxSize().background(0xFF101014.toInt())) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val shader = mRemoteWriter.createShader(AURORA)
                        shader.setFloatUniform("iTime", ContinuousSec().toFloat())
                        shader.setFloatUniform("iSize", w.toFloat(), h.toFloat())
                        val id = shader.commit()
                        painter.setShader(id).commit()
                        drawRect(0f, 0f, w.toFloat(), h.toFloat())
                        painter.setShader(0).setColor(0xFFFFFFFF.toInt()).setTextSize(40f).commit()
                        drawTextAnchored("SHADER", 20f, 60f, -1f, 0f, 0)
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    private fun islandFrames(context: Context) = (0 until 16).map { i -> context.assets.open("island/%02d.webp".format(i)).use { android.graphics.BitmapFactory.decodeStream(it) } }

    /** Frames the launcher flips through by itself, back and forth. */
    private fun frames(frames: List<android.graphics.Bitmap>): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, 520),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, 260),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Island probe"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(WidgetEngine.profile(), *header) {
            val ids = frames.map { mRemoteWriter.addBitmap(it) }
            root {
                box(RecordingModifier().fillMaxSize().background(0xFF0A4F66.toInt())) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val clock = ContinuousSec()
                        // ping-pong through the 16 frames, 9 a second
                        val n = frames.size
                        val k = rf(androidx.compose.remote.creation.abs((androidx.compose.remote.creation.floor(clock * 12f) % (2f * n - 2f)) - (n - 1f)).toFloat())
                        ids.forEachIndexed { i, id ->
                            val on = rf(androidx.compose.remote.creation.clamp(0f, 1f, androidx.compose.remote.creation.abs(k - i.toFloat()) * -1f + 1f).toFloat())
                            save()
                            scale(on.toFloat(), on.toFloat(), (w / 2f).toFloat(), (h / 2f).toFloat())
                            drawBitmap(id, 0f, 0f, w.toFloat(), h.toFloat(), "")
                            restore()
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    companion object {
        private const val TAG = "ShaderProbe"
        private val AURORA = """
            uniform float iTime;
            uniform float2 iSize;
            float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }
            float noise(float2 p) { float2 i = floor(p); float2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y); }
            float fbm(float2 p) { float v = 0.0; float a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.0; a *= 0.5; } return v; }
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / iSize;
                float t = iTime * 0.25;
                float band = fbm(float2(uv.x * 3.0 + t, uv.y * 2.0 - t * 0.5));
                float curtain = smoothstep(0.35, 0.0, abs(uv.y - 0.35 - 0.15 * sin(uv.x * 4.0 + t * 2.0) - (band - 0.5) * 0.3));
                float3 col = mix(float3(0.02, 0.03, 0.08), float3(0.05, 0.08, 0.2), uv.y);
                col += curtain * mix(float3(0.1, 0.9, 0.5), float3(0.5, 0.2, 0.9), uv.x + band * 0.5) * (0.6 + 0.6 * band);
                return half4(col, 1.0);
            }
        """.trimIndent()
    }
}
