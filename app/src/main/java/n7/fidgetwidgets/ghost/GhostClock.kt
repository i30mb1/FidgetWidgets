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
    /** For whoever bought the coffee (Supporter, the owner 01.12.2026): seven segments, flip cards, hands of lines, glitch. */
    const val SEGMENTS = 4
    const val FLIP = 5
    const val HANDS = 6
    const val GLITCH = 7
    /** Nixie lamps (the owner, 18.12.2026): rendered ahead from a shader, docs/mockups/nixie; the unlit lamp is always there, the lit digit over it. */
    const val NIXIE = 8

    /** Digits 0..9 then the colon; all digits share one width ([adv]), the colon is narrower. Units are drawing units. */
    class Face(val glyphs: List<Sprite>, val adv: Float, val colonW: Float, val h: Float, val pad: Float, val cyan: List<Sprite>? = null, val magenta: List<Sprite>? = null, val off: List<Sprite>? = null)

    private const val SC = 2f
    private val cache = HashMap<Long, Face>()

    fun face(context: android.content.Context, look: Int, h: Float): Face = synchronized(cache) { cache.getOrPut(look * 10000L + h.toLong()) { if (look == NIXIE) nixie(context, h) else make(look, h) } }

    private fun nixie(context: android.content.Context, h: Float): Face {
        val k = h / 150f
        fun s(name: String, w: Float) = n7.fidgetwidgets.toys.Shiny.of(context, "nixie/$name").let { Sprite(it.bmp, it.enc, w * k, 177f * k) }
        return Face((0..9).map { s("d$it", 133f) } + s("colon_on", 71f), 106f * k, 44f * k, h, 13.5f * k, off = listOf(s("off", 133f), s("colon_off", 71f)))
    }

    private fun make(look: Int, h: Float): Face {
        val type = when (look) { NEON -> Typeface.create("sans-serif-medium", Typeface.NORMAL); else -> Typeface.create("sans-serif-black", Typeface.NORMAL) }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = type; textSize = h * 1.1f; textAlign = Paint.Align.CENTER }
        // fit: the tallest digit takes 0.8 of the cell
        val bounds = android.graphics.Rect(); text.getTextBounds("0", 0, 1, bounds)
        text.textSize *= h * 0.8f / bounds.height()
        val adv = when (look) { SEGMENTS -> h * 0.62f; FLIP -> h * 0.74f; else -> (0..9).maxOf { text.measureText(it.toString()) } * 1.04f }
        val colonW = adv * if (look == FLIP) 0.3f else 0.42f
        val pad = when (look) { NEON -> h * 0.18f; SEGMENTS -> h * 0.1f; GLITCH -> h * 0.02f; else -> h * 0.04f }
        fun set(tint: Int) = (0..10).map { n -> glyph(look, if (n == 10) ":" else n.toString(), if (n == 10) colonW else adv, h, pad, text, tint) }
        val glyphs = set(0)
        // the glitch clock splits into colours at the turn of a minute: the same digits in cyan and magenta
        return if (look == GLITCH) Face(glyphs, adv, colonW, h, pad, set(0xFF00C8FF.toInt()), set(0xFFFF28A0.toInt())) else Face(glyphs, adv, colonW, h, pad)
    }

    private fun glyph(look: Int, s: String, cw: Float, h: Float, pad: Float, text: Paint, tint: Int = 0): Sprite {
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
            SEGMENTS -> if (s == ":") {
                val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SEG_ON; maskFilter = BlurMaskFilter(h * 0.03f, BlurMaskFilter.Blur.SOLID) }
                cv.drawCircle(cw / 2f, h * 0.32f, h * 0.045f, dot); cv.drawCircle(cw / 2f, h * 0.68f, h * 0.045f, dot)
            } else seg7(cv, s[0] - '0', cw * 0.08f, h * 0.04f, cw * 0.84f, h * 0.92f)
            FLIP -> if (s == ":") {
                val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99ECEEF0.toInt() }
                cv.drawCircle(cw / 2f, h * 0.36f, h * 0.04f, dot); cv.drawCircle(cw / 2f, h * 0.64f, h * 0.04f, dot)
            } else {
                // a card of the old station board: two halves, a hinge line between them, the digit in the middle
                val r = h * 0.08f; val inset = cw * 0.05f
                cv.drawRoundRect(android.graphics.RectF(inset, 0f, cw - inset, h), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D1F24.toInt() })
                cv.save(); cv.clipRect(inset, 0f, cw - inset, h / 2f)
                cv.drawRoundRect(android.graphics.RectF(inset, 0f, cw - inset, h), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF26282E.toInt() })
                cv.restore()
                val p = Paint(text).apply { color = 0xDDECEEF0.toInt(); textSize = text.textSize * 0.78f }
                val b = android.graphics.Rect(); p.getTextBounds("0", 0, 1, b)
                cv.drawText(s, cw / 2f, h / 2f + b.height() / 2f, p)
                cv.drawRect(inset, h / 2f - h * 0.008f, cw - inset, h / 2f + h * 0.008f, Paint().apply { color = 0xFF0B0C0E.toInt() })
            }
            GLITCH -> {
                // full digits (not cut into lines), white or one of the split colours
                text.shader = null; text.color = if (tint != 0) tint else 0xFFF4F8FF.toInt()
                cv.drawText(s, cw / 2f, base, text)
                text.color = 0xFFFFFFFF.toInt()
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

    private const val SEG_ON = 0xFFD79BFF.toInt()
    private const val SEG_OFF = 0x1CD79BFF
    private val SEG = listOf("abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abcdfg")

    /** A digit of an old alarm clock: seven bars, the unlit ones faintly there. */
    private fun seg7(cv: Canvas, d: Int, x: Float, y: Float, w: Float, h: Float) {
        val t = w * 0.17f
        val bars = mapOf(
            'a' to floatArrayOf(x + t * 0.6f, y, w - t * 1.2f, t), 'd' to floatArrayOf(x + t * 0.6f, y + h - t, w - t * 1.2f, t),
            'g' to floatArrayOf(x + t * 0.6f, y + h / 2f - t / 2f, w - t * 1.2f, t),
            'f' to floatArrayOf(x, y + t * 0.6f, t, h / 2f - t * 0.9f), 'b' to floatArrayOf(x + w - t, y + t * 0.6f, t, h / 2f - t * 0.9f),
            'e' to floatArrayOf(x, y + h / 2f + t * 0.3f, t, h / 2f - t * 0.9f), 'c' to floatArrayOf(x + w - t, y + h / 2f + t * 0.3f, t, h / 2f - t * 0.9f),
        )
        for ((key, r) in bars) {
            val on = key in SEG[d]
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (on) SEG_ON else SEG_OFF; if (on) maskFilter = BlurMaskFilter(h * 0.03f, BlurMaskFilter.Blur.SOLID) }
            cv.drawRoundRect(android.graphics.RectF(r[0], r[1], r[0] + r[2], r[1] + r[3]), t / 2f, t / 2f, p)
        }
    }

    /** The round dial of the clock with hands: sixty bars of the ghost's material, every fifth one long and brighter. [d]: diameter. */
    fun dial(d: Float): Sprite = synchronized(cache) { dials.getOrPut(d.toInt()) {
        val px = (d * SC).toInt()
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); cv.scale(SC, SC)
        val c = d / 2f; val r = d / 2f - 2f
        for (i in 0 until 60) {
            val big = i % 5 == 0
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (big) 0x70DCEBFF else 0x2EDCEBFF; strokeWidth = if (big) 4f else 2f; strokeCap = Paint.Cap.ROUND }
            val a = i / 60.0 * 2 * Math.PI; val r1 = r * if (big) 0.82f else 0.9f
            cv.drawLine(c + (kotlin.math.sin(a) * r1).toFloat(), c - (kotlin.math.cos(a) * r1).toFloat(), c + (kotlin.math.sin(a) * r).toFloat(), c - (kotlin.math.cos(a) * r).toFloat(), p)
        }
        val out = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, out)
        val bytes = out.toByteArray()
        Sprite(b, EncodedImage(bytes, b.width, b.height), d, d)
    } }
    private val dials = HashMap<Int, Sprite>()

    private object Color { fun alpha(c: Int) = c ushr 24 }   // the alpha of a pixel (ALPHA_8 reads as black with alpha)
}
