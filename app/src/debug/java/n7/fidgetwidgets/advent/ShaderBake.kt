package n7.fidgetwidgets.advent

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.Log
import java.io.File
import kotlin.concurrent.thread

/**
 * Debug only: can the phone run our AGSL shader on its GPU and give us frames for a widget?
 * `adb shell am broadcast -n n7.fidgetwidgets/.advent.ShaderBake` renders the candle shader into
 * PNGs in the app's external files folder (bake_00.png ...).
 */
class ShaderBake : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread(name = "bake") {
            try {
                val w = 520
                val h = 520
                val dir = context.getExternalFilesDir(null) ?: context.filesDir
                val t0 = System.nanoTime()
                val shader = RuntimeShader(CANDLE)
                val paint = Paint().apply { this.shader = shader }
                val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
                val node = RenderNode("bake").apply { setPosition(0, 0, w, h) }
                val renderer = HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node) }
                val frames = intent.getIntExtra("frames", 6)
                for (i in 0 until frames) {
                    shader.setFloatUniform("iTime", 2f + i * 0.08f)
                    shader.setFloatUniform("iRes", w.toFloat(), h.toFloat())
                    shader.setFloatUniform("uBurn", 0.25f)
                    shader.setFloatUniform("uLit", 1f)
                    shader.setFloatUniform("uWind", 0.2f * kotlin.math.sin(i * 0.7f))
                    shader.setFloatUniform("uOut", 0f)
                    val c = node.beginRecording()
                    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    node.endRecording()
                    renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                    val img = reader.acquireNextImage()
                    val hb = img.hardwareBuffer!!
                    val bmp = Bitmap.wrapHardwareBuffer(hb, ColorSpace.get(ColorSpace.Named.SRGB))!!.copy(Bitmap.Config.ARGB_8888, false)
                    hb.close(); img.close()
                    File(dir, "bake_%02d.png".format(i)).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                renderer.destroy(); reader.close()
                Log.i(TAG, "baked $frames frames ${w}x$h in ${(System.nanoTime() - t0) / 1_000_000} ms into $dir")
            } catch (t: Throwable) {
                Log.e(TAG, "bake failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ShaderBake"

        /** [n] frames of the candle, w x h, on the GPU; the flame moves over about two seconds. */
        fun bake(n: Int, w: Int, h: Int): List<Bitmap> {
            val shader = RuntimeShader(CANDLE)
            val paint = Paint().apply { this.shader = shader }
            val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
            val node = RenderNode("bake").apply { setPosition(0, 0, w, h) }
            val renderer = HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node) }
            val out = ArrayList<Bitmap>()
            for (i in 0 until n) {
                shader.setFloatUniform("iTime", 2f + i * 0.085f)
                shader.setFloatUniform("iRes", w.toFloat(), h.toFloat())
                shader.setFloatUniform("uBurn", 0.25f)
                shader.setFloatUniform("uLit", 1f)
                shader.setFloatUniform("uWind", 0.25f * kotlin.math.sin(i * 0.26f))
                shader.setFloatUniform("uOut", 0f)
                val c = node.beginRecording()
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                node.endRecording()
                renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                val img = reader.acquireNextImage()
                val hb = img.hardwareBuffer!!
                out += Bitmap.wrapHardwareBuffer(hb, ColorSpace.get(ColorSpace.Named.SRGB))!!.copy(Bitmap.Config.ARGB_8888, false)
                hb.close(); img.close()
            }
            renderer.destroy(); reader.close()
            return out
        }
        /** The candle of atlas board 28, in AGSL. */
        val CANDLE = """
uniform float iTime; uniform float2 iRes; uniform float uBurn; uniform float uLit; uniform float uWind; uniform float uOut;
float hash(float2 p){ p = fract(p*float2(123.34, 456.21)); p += dot(p, p+45.32); return fract(p.x*p.y); }
float noise(float2 p){ float2 i=floor(p); float2 f=fract(p); f=f*f*(3.0-2.0*f);
  return mix(mix(hash(i),hash(i+float2(1,0)),f.x), mix(hash(i+float2(0,1)),hash(i+float2(1,1)),f.x), f.y); }
float fbm(float2 p){ float v=0.0; float a=0.5; for(int i=0;i<5;i++){ v+=a*noise(p); p=p*2.03+float2(1.7,9.2); a*=0.5; } return v; }
float sdBox(float2 p, float2 b, float r){ float2 q=abs(p)-b+r; return length(max(q,0.0))+min(max(q.x,q.y),0.0)-r; }
half4 main(float2 fc){
  float2 uv = fc / iRes;
  float2 p = (fc - 0.5*iRes) / iRes.y;
  float t = iTime;
  float top = mix(-0.08, 0.30, uBurn);
  float2 wick = float2(0.0, top - 0.035);
  float flick = 0.85 + 0.15*noise(float2(t*7.0, 1.3)) + 0.06*sin(t*31.0);
  float lit = uLit * flick;
  float3 col = float3(0.035, 0.028, 0.026);
  float dw = length((p - wick)*float2(0.9, 1.15));
  col += lit * float3(1.0, 0.55, 0.22) * 0.55 * exp(-dw*2.6);
  col += lit * float3(1.0, 0.70, 0.40) * 0.25 * exp(-dw*7.0);
  float table = smoothstep(0.405, 0.41, p.y);
  float3 wood = float3(0.06, 0.035, 0.022) * (0.8 + 0.3*fbm(float2(p.x*3.0, p.y*40.0)));
  wood += lit * float3(1.0,0.5,0.2) * 0.35 * exp(-length((p - float2(wick.x, 0.82 - wick.y))*float2(1.6, 3.0))*3.0);
  col = mix(col, wood, table);
  float2 cp = p - float2(0.0, (top + 0.41)*0.5);
  float halfH = (0.41 - top)*0.5;
  float dripx = 0.0;
  for (int i = 0; i < 4; i++) { float fi = float(i); float x = -0.07 + fi*0.047 + 0.01*sin(fi*7.0); float len = 0.03 + 0.12*fract(sin(fi*91.0)*43.0)*(0.3+uBurn);
    float dy = p.y - top; if (dy > 0.0 && dy < len) { dripx = max(dripx, (0.012 - abs(p.x - x)) * smoothstep(len, len*0.6, dy)); } }
  float body = sdBox(cp, float2(0.085, halfH), 0.012) - dripx*0.9;
  float inBody = smoothstep(0.002, -0.002, body);
  float shade = 0.55 + 0.45*cos((p.x/0.085)*1.35);
  float near = exp(-(p.y - top)*7.5);
  float3 wax = float3(0.86, 0.78, 0.64) * (0.18 + 0.55*shade);
  wax += lit * float3(1.0, 0.62, 0.30) * (0.65*near + 0.12) * (0.55 + 0.45*shade);
  wax += lit * float3(1.0, 0.85, 0.6) * 0.25 * smoothstep(0.02, 0.0, abs(p.x + 0.05)) * near;
  wax *= 0.92 + 0.08*fbm(p*60.0);
  col = mix(col, wax, inBody);
  float pool = smoothstep(0.004, 0.0, length((p - float2(0.0, top))*float2(1.0, 4.0)) - 0.085);
  col = mix(col, float3(0.95, 0.82, 0.62)*(0.3 + 0.9*lit*exp(-abs(p.x)*12.0)), pool*inBody*0.9 + pool*0.1);
  float wk = smoothstep(0.004, 0.0, abs(p.x - 0.004*sin(p.y*80.0)) - 0.0035) * step(top - 0.045, p.y) * step(p.y, top);
  col = mix(col, float3(0.05, 0.03, 0.02), wk);
  col += uOut * float3(1.0, 0.35, 0.08) * 0.8 * exp(-length(p - float2(0.0, top - 0.045))*90.0) * (0.7 + 0.3*sin(t*9.0));
  float2 f = p - wick; f.x -= uWind * pow(max(0.0, -f.y)*6.0, 1.6) * 0.05;
  float h = clamp(-f.y / 0.17, 0.0, 1.0);
  float wobble = (fbm(float2(f.x*18.0, f.y*14.0 + t*5.0)) - 0.5) * 0.06 * h;
  f.x += wobble + 0.012*sin(t*6.0 + f.y*30.0)*h;
  float width = 0.034 * pow(sin(3.14159*pow(h, 0.62)), 0.9) * (1.0 - 0.15*h) + 0.004;
  float fl = 1.0 - smoothstep(0.0, width, abs(f.x));
  fl *= smoothstep(0.012, 0.0, f.y) * step(-0.18, f.y);
  fl *= smoothstep(1.0, 0.75, h + 0.08*fbm(float2(f.x*30.0, t*3.0)));
  fl *= lit;
  float core = fl * smoothstep(0.5, 1.0, 1.0 - abs(f.x)/width) * smoothstep(0.95, 0.2, h);
  float3 flameCol = mix(float3(1.0, 0.35, 0.05), float3(1.0, 0.75, 0.3), smoothstep(0.0, 0.6, fl));
  flameCol = mix(flameCol, float3(1.0, 0.97, 0.88), core);
  float blue = fl * smoothstep(0.35, 0.0, h) * smoothstep(0.3, 1.0, abs(f.x)/width + 0.3);
  flameCol = mix(flameCol, float3(0.25, 0.4, 1.0), blue*0.7);
  col = mix(col, flameCol, clamp(fl*1.25, 0.0, 1.0));
  col += lit * float3(1.0, 0.6, 0.25) * 0.5 * exp(-length(f*float2(1.8, 1.0))*22.0);
  col *= 1.0 - 0.45*dot(uv - 0.5, uv - 0.5)*2.0;
  col = 1.0 - exp(-col*1.6);
  return half4(half3(pow(col, float3(0.92))), 1.0);
}
""".trimIndent()
    }
}
