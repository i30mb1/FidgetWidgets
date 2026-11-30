package n7.fidgetwidgets.ghost

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Typeface
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.ghost.GhostArt.Sprite
import java.io.ByteArrayOutputStream

/**
 * The clock behind Glitch (the owner, 30.11.2026: all three looks are good, so all three are offered, and it can be
 * switched off). The app draws the digits 0-9 and the colon once per look and size; the document picks the right one
 * for the time. Looks: scanlines (the ghost's own material, dim), neon outline in the brand ultraviolet, dots (as in
 * our games).
 */
object GhostClock {
    const val OFF = 0
    const val LINES = 1
    const val NEON = 2
    const val DOTS = 3

    /** Digits 0..9 then the colon; all digits share one width ([adv]), the colon is narrower. Units are drawing units. */
    class Face(val glyphs: List<Sprite>, val adv: Float, val colonW: Float, val h: Float, val pad: Float)

    private const val SC = 2f
    private val cache = HashMap<Long, Face>()

    fun face(look: Int, h: Float): Face = synchronized(cache) { cache.getOrPut(look * 10000L + h.toLong()) { make(look, h) } }

    private fun make(look: Int, h: Float): Face {
        val type = when (look) { NEON -> Typeface.create("sans-serif-medium", Typeface.NORMAL); else -> Typeface.create("sans-serif-black", Typeface.NORMAL) }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = type; textSize = h * 1.1f; textAlign = Paint.Align.CENTER }
        // fit: the tallest digit takes 0.8 of the cell
        val bounds = android.graphics.Rect(); text.getTextBounds("0", 0, 1, bounds)
        text.textSize *= h * 0.8f / bounds.height()
        val adv = (0..9).maxOf { text.measureText(it.toString()) } * 1.04f
        val colonW = adv * 0.42f
        val pad = if (look == NEON) h * 0.18f else h * 0.04f
        val glyphs = (0..10).map { n -> glyph(look, if (n == 10) ":" else n.toString(), if (n == 10) colonW else adv, h, pad, text) }
        return Face(glyphs, adv, colonW, h, pad)
    }

    private fun glyph(look: Int, s: String, cw: Float, h: Float, pad: Float, text: Paint): Sprite {
        val wpx = ((cw + 2 * pad) * SC).toInt(); val hpx = ((h + 2 * pad) * SC).toInt()
        val b = Bitmap.createBitmap(wpx, hpx, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); cv.scale(SC, SC); cv.translate(pad, pad)
        val bounds = android.graphics.Rect(); text.getTextBounds("0", 0, 1, bounds)
        val base = h / 2f + bounds.height() / 2f   // digits sit centred in the cell
        when (look) {
            NEON -> {
                val stroke = Paint(text).apply { style = Paint.Style.STROKE; strokeWidth = h * 0.035f; strokeJoin = Paint.Join.ROUND }
                stroke.color = 0xFFB03DFF.toInt(); stroke.maskFilter = BlurMaskFilter(h * 0.12f, BlurMaskFilter.Blur.NORMAL); cv.drawText(s, cw / 2f, base, stroke)
                stroke.maskFilter = BlurMaskFilter(h * 0.04f, BlurMaskFilter.Blur.NORMAL); cv.drawText(s, cw / 2f, base, stroke)
                stroke.maskFilter = null; stroke.color = 0xFFE7C2FF.toInt(); cv.drawText(s, cw / 2f, base, stroke)
            }
            DOTS -> {
                // the glyph sampled on a grid of dots
                val hi = Bitmap.createBitmap((cw * 4).toInt().coerceAtLeast(1), (h * 4).toInt(), Bitmap.Config.ALPHA_8)
                Canvas(hi).apply { scale(4f, 4f); drawText(s, cw / 2f, base, Paint(text).apply { color = 0xFFFFFFFF.toInt() }) }
                val pitch = h / 12f
                val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC8CDD7.toInt() }
                var y = pitch / 2f
                while (y < h) {
                    var x = (cw % pitch) / 2f + pitch / 2f
                    while (x < cw) {
                        val px = (x * 4).toInt().coerceIn(0, hi.width - 1); val py = (y * 4).toInt().coerceIn(0, hi.height - 1)
                        if (Color.alpha(hi.getPixel(px, py)) > 110) cv.drawCircle(x, y, pitch * 0.33f, dot)
                        x += pitch
                    }
                    y += pitch
                }
                hi.recycle()
            }
            else -> {
                // the ghost's material: white to pale blue, cut into scanlines
                text.shader = LinearGradient(0f, 0f, 0f, h, 0xFFFFFFFF.toInt(), 0xFF9FD8F2.toInt(), Shader.TileMode.CLAMP)
                text.color = 0xFFFFFFFF.toInt(); cv.drawText(s, cw / 2f, base, text); text.shader = null
                val cut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
                val sh = h / 13f
                var y = sh * 0.62f
                while (y < h + pad) { cv.drawRect(-pad, y, cw + pad, y + sh * 0.38f, cut); y += sh }
            }
        }
        val out = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, out)
        val bytes = out.toByteArray()
        return Sprite(b, EncodedImage(bytes, b.width, b.height), b.width / SC, b.height / SC)
    }

    private object Color { fun alpha(c: Int) = c ushr 24 }   // the alpha of a pixel (ALPHA_8 reads as black with alpha)
}
