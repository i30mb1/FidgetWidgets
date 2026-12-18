package n7.fidgetwidgets.ghost

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import n7.fidgetwidgets.engine.EncodedImage
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/**
 * The ghost's looks, drawn by the app once per style into sprites (the body cut into horizontal slices, the four tail
 * bars), which the document then moves with formulas. Everything is in drawing units; [SC] pixels per unit.
 * The form is fixed (docs: the mascot page): a dome with straight sides, four shrinking bars for a tail; the eyes are
 * drawn live by the widget, not here.
 */
object GhostArt {
    const val U = 52f
    const val HB = 1.75f
    const val PAD = 14f
    const val SLICES = 8
    const val BODY_W = 2 * U + 2 * PAD
    const val BODY_H = HB * U + 2 * PAD
    val TAIL = floatArrayOf(0.92f, 0.7f, 0.48f, 0.26f)
    const val BAR_H = 0.18f * U
    private const val SC = 2.5f

    class Sprite(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float, val y0: Float = 0f)

    /** [slices] and [bars] per frame (only the static look has more than one); [rgb]: red, green, blue, white bodies and bars. */
    class Look(val slices: List<List<Sprite>>, val bars: List<List<Sprite>>, val rgbBodies: List<Sprite>? = null, val rgbBars: List<List<Sprite>>? = null)

    const val LINES = 0
    const val RGB = 1
    const val SLIME = 2
    const val STATIC = 3
    const val PAPER = 4
    /** Not one of his own looks in the settings: the one he takes when he visits a widget drawn in 3D (the owner, 30.11.2026). */
    const val GLOSS = 5
    /** For whoever bought the coffee (Supporter, the owner 01.12.2026): gold, hologram, neon tube, negative. */
    const val GOLD = 6
    const val HOLO = 7
    const val NEON = 8
    const val NEG = 9
    /** Of the toys' own materials, for his visits there (toys/ToyGuest.kt, 15.12.2026): the cradle's chrome, the magnetic oil, the dominoes' plastic. */
    const val CHROME = 10
    const val OIL = 11
    const val PLASTIC = 12
    /** Custard with vanilla in it: a bather in the creme brulee (toys/Brulee.kt). */
    const val CUSTARD = 13

    private val cache = HashMap<Int, Look>()

    fun look(style: Int): Look = synchronized(cache) { cache.getOrPut(style) { make(style) } }

    private fun make(style: Int): Look = when (style) {
        RGB -> {
            val cols = listOf(0xFFFF2A2A.toInt(), 0xFF2AFF46.toInt(), 0xFF3C64FF.toInt(), Color.WHITE)
            val bodies = cols.map { c -> body { cv -> rgbBody(cv, c) } }
            val bars = cols.map { c -> List(4) { k -> bar(k, 1f) { cv, w, h -> rgbBar(cv, w, h, c) } } }
            Look(listOf(slices(bodies[3])), listOf(bars[3]), bodies.map { sprite(it) }, bars)
        }
        STATIC -> Look(List(3) { f -> slices(body { cv -> staticBody(cv, f) }) }, List(3) { f -> List(4) { k -> bar(k, 1f) { cv, w, h -> staticBar(cv, w, h, f * 7 + k) } } })
        SLIME -> Look(listOf(slices(body(::slimeBody))), listOf(List(4) { k -> bar(k, 1.25f) { cv, w, h -> slimeBar(cv, w, h) } }))
        PAPER -> Look(listOf(slices(body(::paperBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> paperBar(cv, w, h, k) } }))
        GOLD -> Look(listOf(slices(body(::goldBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> goldBar(cv, w, h) } }))
        HOLO -> Look(listOf(slices(body(::holoBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> holoBar(cv, w, h, k) } }))
        NEON -> Look(listOf(slices(body(::neonBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> neonBar(cv, w, h) } }))
        NEG -> Look(listOf(slices(body(::negBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> negBar(cv, w, h) } }))
        CHROME -> Look(listOf(slices(body { mirrorBody(it, 1f) })), listOf(List(4) { k -> bar(k, 1.2f) { cv, w, h -> mirrorBar(cv, w, h, 1f) } }))
        OIL -> Look(listOf(slices(body { mirrorBody(it, 0.62f) })), listOf(List(4) { k -> bar(k, 1.2f) { cv, w, h -> mirrorBar(cv, w, h, 0.62f) } }))
        PLASTIC -> Look(listOf(slices(body(::plasticBody))), listOf(List(4) { k -> bar(k, 1.15f) { cv, w, h -> plasticBar(cv, w, h) } }))
        GLOSS -> Look(listOf(slices(body { glossBody(it, GLOSSY) })), listOf(List(4) { k -> bar(k, 1.15f) { cv, w, h -> glossBar(cv, w, h, GLOSSY) } }))
        CUSTARD -> Look(listOf(slices(body { glossBody(it, CUSTARDY); vanilla(it) })), listOf(List(4) { k -> bar(k, 1.15f) { cv, w, h -> glossBar(cv, w, h, CUSTARDY) } }))
        else -> Look(listOf(slices(body(::linesBody))), listOf(List(4) { k -> bar(k, 1f) { cv, w, h -> linesBar(cv, w, h) } }))
    }

    // ---- canvases and cutting

    private fun body(draw: (Canvas) -> Unit): Bitmap {
        val b = Bitmap.createBitmap((BODY_W * SC).toInt(), (BODY_H * SC).toInt(), Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); cv.scale(SC, SC); draw(cv)
        return b
    }

    /** Bar [k] as a sprite: its own width plus the pad round it, [tall] times the usual height. */
    private fun bar(k: Int, tall: Float, draw: (Canvas, Float, Float) -> Unit): Sprite {
        val w = 2 * TAIL[k] * U
        val h = BAR_H * tall
        val b = Bitmap.createBitmap(((w + 2 * PAD) * SC).toInt(), ((h + 2 * PAD) * SC).toInt(), Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); cv.scale(SC, SC); cv.translate(PAD, PAD); draw(cv, w, h)
        return sprite(b)
    }

    private fun slices(full: Bitmap): List<Sprite> = List(SLICES) { i ->
        val y0 = Math.round(i * full.height / SLICES.toFloat())
        val y1 = Math.round((i + 1) * full.height / SLICES.toFloat())
        sprite(Bitmap.createBitmap(full, 0, y0, full.width, y1 - y0), y0 / SC - PAD)
    }

    private fun sprite(b: Bitmap, y0: Float = 0f): Sprite {
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, out)
        val bytes = out.toByteArray()
        return Sprite(b, EncodedImage(bytes, b.width, b.height), b.width / SC, b.height / SC, y0)
    }

    // ---- the form

    /** Half the body's width [y] units below its top. */
    fun hw(y: Float): Float = if (y < U) kotlin.math.sqrt(maxOf(0f, U * U - (U - y) * (U - y))) else U * (1f - (y - U) / (HB * U) * 0.06f)

    private fun bodyPath(): Path = Path().apply {
        val l = PAD; val r = PAD + 2 * U; val top = PAD; val bot = PAD + HB * U; val inset = U * 0.06f
        moveTo(l, top + U)
        arcTo(RectF(l, top, r, top + 2 * U), 180f, 180f, false)
        lineTo(r - inset, bot - 5f)
        quadTo(r - inset, bot, r - inset - 5f, bot)
        lineTo(l + inset + 5f, bot)
        quadTo(l + inset, bot, l + inset, bot - 5f)
        close()
    }

    /** The body as scanlines (the canonical look). */
    private fun stripsPath(): Path = Path().apply {
        val su = U / 8.5f
        var y = 0f
        while (y < HB * U - 0.5f) {
            val w = hw(y + su / 2f)
            addRect(PAD + U - w, PAD + y, PAD + U + w, PAD + y + su * 0.72f, Path.Direction.CW)
            y += su
        }
    }

    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ADD = PorterDuffXfermode(PorterDuff.Mode.ADD)

    private fun glow(cv: Canvas, p: Path, color: Int, radius: Float) {
        cv.drawPath(p, paint().apply { this.color = color; maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.OUTER) })
    }

    private fun fringe(cv: Canvas, p: Path, d: Float) {
        cv.save(); cv.translate(-d, 0f); cv.drawPath(p, paint().apply { color = 0xC000C8FF.toInt(); xfermode = ADD }); cv.restore()
        cv.save(); cv.translate(d, 0f); cv.drawPath(p, paint().apply { color = 0xC0FF28A0.toInt(); xfermode = ADD }); cv.restore()
    }

    // ---- lines (canonical)

    private fun linesFill(cv: Canvas, p: Path, x0: Float, y0: Float, w: Float, h: Float) {
        glow(cv, p, 0xB08CE6FF.toInt(), 9f)
        fringe(cv, p, 1.6f)
        cv.drawPath(p, paint().apply { shader = LinearGradient(x0, y0, x0 + w, y0 + h * 1.4f, intArrayOf(Color.WHITE, 0xFFD6F3FF.toInt(), 0xFF6FC4E8.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP) })
    }

    private fun linesBody(cv: Canvas) {
        val p = stripsPath()
        linesFill(cv, p, PAD, PAD, 2 * U, HB * U)
        cv.save(); cv.clipPath(p)
        cv.drawCircle(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.8f, paint().apply { shader = RadialGradient(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.8f, 0xE6FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.drawOval(RectF(PAD + U * 1.45f, PAD + U * 0.1f, PAD + U * 2.45f, PAD + U * 2.7f), paint().apply { color = 0x59143C64 })
        cv.restore()
    }

    private fun linesBar(cv: Canvas, w: Float, h: Float) {
        val p = Path().apply { addRoundRect(RectF(0f, 0f, w, h * 0.8f), 1.5f, 1.5f, Path.Direction.CW) }
        linesFill(cv, p, 0f, 0f, w, h)
    }

    // ---- RGB triplet

    private fun rgbFill(cv: Canvas, p: Path, color: Int, cx: Float, cy: Float, r: Float) {
        glow(cv, p, (color and 0xFFFFFF) or 0x90000000.toInt(), 9f)
        val dark = Color.rgb((Color.red(color) * 0.45f).toInt(), (Color.green(color) * 0.45f).toInt(), (Color.blue(color) * 0.45f).toInt())
        val mid = if (color == Color.WHITE) 0xFFE4ECF4.toInt() else color
        val far = if (color == Color.WHITE) 0xFF9FB4C8.toInt() else dark
        cv.drawPath(p, paint().apply { shader = RadialGradient(cx, cy, r, intArrayOf(mid, mid, far), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP) })
    }

    private fun rgbBody(cv: Canvas, color: Int) {
        val p = bodyPath()
        rgbFill(cv, p, color, PAD + U * 0.6f, PAD + U * 0.5f, U * 2.2f)
        cv.save(); cv.clipPath(p)
        cv.drawOval(RectF(PAD + U * 0.22f, PAD + U * 0.28f, PAD + U * 0.74f, PAD + U * 0.5f), paint().apply { this.color = 0x55FFFFFF })
        cv.drawCircle(PAD + U * 0.32f, PAD + U * 0.62f, U * 0.055f, paint().apply { this.color = 0x99FFFFFF.toInt() })
        cv.restore()
    }

    private fun rgbBar(cv: Canvas, w: Float, h: Float, color: Int) {
        val p = Path().apply { addRoundRect(RectF(0f, 0f, w, h), h / 2f, h / 2f, Path.Direction.CW) }
        rgbFill(cv, p, color, w * 0.3f, 0f, w)
    }

    // ---- rainbow slime

    private val RAINBOW = intArrayOf(0xFF7EF9FF.toInt(), 0xFF9D8CFF.toInt(), 0xFFFF8FD8.toInt(), 0xFFFFE08A.toInt(), 0xFF8AFFC1.toInt(), 0xFF7EF9FF.toInt())

    private fun slimeFill(cv: Canvas, p: Path, cx: Float, cy: Float, r: Float, x0: Float, y0: Float, w: Float, h: Float) {
        glow(cv, p, 0x70C8AAFF, 8f)
        cv.drawPath(p, paint().apply { color = 0xFF14101E.toInt() })
        cv.drawPath(p, paint().apply { shader = SweepGradient(cx, cy, RAINBOW, null); alpha = 170 })
        cv.drawPath(p, paint().apply { shader = RadialGradient(cx - r * 0.15f, cy - r * 0.2f, r, intArrayOf(0x73FFFFFF, 0x0AFFFFFF, 0x8C280050.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP) })
        cv.save(); cv.clipPath(p)
        val line = paint().apply { color = 0x12FFFFFF }
        var y = y0
        while (y < y0 + h) { cv.drawRect(x0, y, x0 + w, y + 1.1f, line); y += 3.6f }
        cv.restore()
        cv.drawPath(p, paint().apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = 0xD9FFF5FF.toInt() })
    }

    private fun slimeBody(cv: Canvas) {
        val p = bodyPath()
        slimeFill(cv, p, PAD + U * 0.7f, PAD + U * 0.9f, U * 2.3f, PAD, PAD, 2 * U, HB * U)
        cv.drawOval(RectF(PAD + U * 0.26f, PAD + U * 0.3f, PAD + U * 0.74f, PAD + U * 0.54f), paint().apply { color = 0x66FFFFFF })
        cv.drawCircle(PAD + U * 0.34f, PAD + U * 0.64f, U * 0.05f, paint().apply { color = Color.WHITE })
    }

    private fun slimeBar(cv: Canvas, w: Float, h: Float) {
        val p = Path().apply { addRoundRect(RectF(0f, 0f, w, h), h / 2f, h / 2f, Path.Direction.CW) }
        slimeFill(cv, p, w * 0.4f, h * 0.5f, w, 0f, 0f, w, h)
        cv.drawOval(RectF(w * 0.12f, h * 0.18f, w * 0.4f, h * 0.45f), paint().apply { color = 0x66FFFFFF })
    }

    // ---- static

    private fun noise(seed: Int, w: Int, h: Int): Bitmap {
        val r = Random(seed)
        val px = IntArray(w * h) { val v = r.nextInt(256); Color.rgb((v * 0.92f).toInt(), (v * 0.97f).toInt(), v) }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun staticFill(cv: Canvas, p: Path, seed: Int, x0: Float, y0: Float, w: Float, h: Float) {
        glow(cv, p, 0x60A0DCFF, 7f)
        fringe(cv, p, 2f)
        val cell = 1.8f
        val n = noise(seed, ((w + 2 * PAD) / cell).toInt() + 2, ((h + 2 * PAD) / cell).toInt() + 2)
        val sh = BitmapShader(n, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(cell, cell) }) }
        cv.drawPath(p, Paint().apply { shader = sh; isFilterBitmap = false })
        cv.drawPath(p, paint().apply { shader = LinearGradient(x0, y0, x0 + w * 1.1f, y0 + h * 1.3f, intArrayOf(0x59FFFFFF, 0x00000000, 0xB3050A1E.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP) })
        cv.drawPath(p, paint().apply { style = Paint.Style.STROKE; strokeWidth = 1.1f; color = 0x80C8EBFF.toInt() })
    }

    private fun staticBody(cv: Canvas, frame: Int) = staticFill(cv, bodyPath(), 101 + frame * 13, PAD, PAD, 2 * U, HB * U)

    private fun staticBar(cv: Canvas, w: Float, h: Float, seed: Int) =
        staticFill(cv, Path().apply { addRect(0f, 0f, w, h * 0.85f, Path.Direction.CW) }, 500 + seed, 0f, 0f, w, h)

    // ---- paper

    private const val CREAM = 0xFFF8F0E0.toInt()

    private fun specks(cv: Canvas, seed: Int, w: Float, h: Float) {
        val r = Random(seed)
        val p = paint()
        repeat((w * h / 9f).toInt()) {
            p.color = Color.argb((r.nextFloat() * 30).toInt(), 120 + r.nextInt(60), 90 + r.nextInt(40), 60)
            val x = r.nextFloat() * w; val y = r.nextFloat() * h
            cv.drawRect(x, y, x + 0.4f + r.nextFloat() * 0.9f, y + 0.4f, p)
        }
    }

    private fun paperBody(cv: Canvas) {
        val p = bodyPath()
        cv.drawPath(p, paint().apply { color = CREAM; setShadowLayer(3f * SC, 2.2f * SC, 3.6f * SC, 0x66000000) })
        cv.save(); cv.clipPath(p)
        specks(cv, 7, BODY_W, BODY_H)
        cv.drawRect(PAD + U, 0f, BODY_W, BODY_H, paint().apply { shader = LinearGradient(PAD + U, 0f, PAD + 2 * U, 0f, 0x00000000, 0x29603C1E, Shader.TileMode.CLAMP) })
        cv.drawLine(PAD + U * 1.02f, PAD, PAD + U * 0.96f, PAD + HB * U, paint().apply { color = 0x33785A3C; strokeWidth = 0.6f })
        val cheek = paint().apply { color = 0x73F08C82 }
        cv.drawOval(RectF(PAD + U * 0.27f, PAD + U * 1.34f, PAD + U * 0.49f, PAD + U * 1.46f), cheek)
        cv.drawOval(RectF(PAD + U * 1.51f, PAD + U * 1.34f, PAD + U * 1.73f, PAD + U * 1.46f), cheek)
        cv.restore()
        cv.drawPath(p, paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.7f; color = 0x598C6E50 })
    }

    private fun paperBar(cv: Canvas, w: Float, h: Float, k: Int) {
        val r = RectF(0f, 0f, w, h)
        cv.drawRect(r, paint().apply { color = if (k % 2 == 1) 0xFFEFE4CF.toInt() else 0xFFF6EDDC.toInt(); setShadowLayer(2.2f * SC, 1.6f * SC, 2.6f * SC, 0x59000000) })
        cv.save(); cv.clipRect(r); specks(cv, 30 + k, w, h); cv.restore()
    }

    // ---- 3D: a glossy cream figure lit from the upper left, like the 3D renders of the widgets he visits

    /** Lit, as it is, in the shade; the light the surroundings throw back from the right (its colour, seen through). */
    private val GLOSSY = intArrayOf(0xFFFFFBF4.toInt(), 0xFFE9E2D8.toInt(), 0xFF9C94A6.toInt(), 0x55B8C8FF)
    private val CUSTARDY = intArrayOf(0xFFFFFDF0.toInt(), 0xFFF6E7B2.toInt(), 0xFFB7934A.toInt(), 0x40FFD27A)

    private fun vanilla(cv: Canvas) {
        val rnd = Random(5)
        cv.save(); cv.clipPath(bodyPath())
        repeat(16) { cv.drawCircle(PAD + U * (0.12f + rnd.nextFloat() * 1.76f), PAD + U * (0.62f + rnd.nextFloat() * 1.05f), U * 0.022f, paint().apply { color = 0xCC5A3C14.toInt() }) }
        cv.restore()
    }

    private fun glossBody(cv: Canvas, c: IntArray) {
        val p = bodyPath()
        // a soft drop shadow, then the body shaded round: lit upper left, falling off to the lower right
        cv.drawPath(p, paint().apply { color = c[1]; setShadowLayer(4f * SC, 2.5f * SC, 4f * SC, 0x73000000) })
        cv.save(); cv.clipPath(p)
        cv.drawPath(p, paint().apply { shader = RadialGradient(PAD + U * 0.62f, PAD + U * 0.55f, U * 2.1f, c.copyOf(3), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP) })
        // a cool bounce light along the right edge and some shade where it meets the tail
        cv.drawRect(PAD + U * 1.55f, 0f, BODY_W, BODY_H, paint().apply { shader = LinearGradient(PAD + U * 1.55f, 0f, PAD + 2 * U, 0f, c[3] and 0xFFFFFF, c[3], Shader.TileMode.CLAMP) })
        cv.drawRect(0f, PAD + HB * U * 0.78f, BODY_W, BODY_H, paint().apply { shader = LinearGradient(0f, PAD + HB * U * 0.78f, 0f, PAD + HB * U, 0x00000000, 0x40302440, Shader.TileMode.CLAMP) })
        // the gloss: a soft highlight on the dome and a sharp glint in it
        cv.drawOval(RectF(PAD + U * 0.3f, PAD + U * 0.18f, PAD + U * 0.95f, PAD + U * 0.55f), paint().apply { shader = RadialGradient(PAD + U * 0.6f, PAD + U * 0.34f, U * 0.36f, 0xCCFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.drawOval(RectF(PAD + U * 0.46f, PAD + U * 0.27f, PAD + U * 0.62f, PAD + U * 0.36f), paint().apply { color = 0xF2FFFFFF.toInt() })
        val cheek = paint().apply { color = 0x66F08C9A }
        cv.drawOval(RectF(PAD + U * 0.27f, PAD + U * 1.34f, PAD + U * 0.49f, PAD + U * 1.46f), cheek)
        cv.drawOval(RectF(PAD + U * 1.51f, PAD + U * 1.34f, PAD + U * 1.73f, PAD + U * 1.46f), cheek)
        cv.restore()
    }

    /** A tail bar as a lit capsule. */
    private fun glossBar(cv: Canvas, w: Float, h: Float, c: IntArray) {
        val r = RectF(0f, 0f, w, h)
        cv.drawRoundRect(r, h / 2f, h / 2f, paint().apply { color = c[1]; setShadowLayer(2.5f * SC, 1.6f * SC, 2.8f * SC, 0x66000000) })
        cv.drawRoundRect(r, h / 2f, h / 2f, paint().apply { shader = LinearGradient(0f, 0f, 0f, h, c.copyOf(3), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP) })
        cv.drawRoundRect(RectF(h * 0.4f, h * 0.14f, w * 0.55f, h * 0.38f), h * 0.12f, h * 0.12f, paint().apply { color = 0x99FFFFFF.toInt() })
    }

    // ---- a mirror: what the ray-traced balls show (docs/mockups/new5/sprites.py): a bright window above, a violet wall on the
    // left, a pink one on the right, a dark room between. [lit]: 1 = chrome, less = black oil

    private fun lit(c: Int, k: Float) = Color.argb(Color.alpha(c), (Color.red(c) * k).toInt(), (Color.green(c) * k).toInt(), (Color.blue(c) * k).toInt())

    private fun mirrorBody(cv: Canvas, lit: Float) {
        val p = bodyPath()
        val dark = if (lit > 0.9f) intArrayOf(0xFF55555F.toInt(), 0xFF33333B.toInt(), 0xFF43434D.toInt(), 0xFF2A2533.toInt()) else intArrayOf(0xFF2E2E36.toInt(), 0xFF121217.toInt(), 0xFF1B1B22.toInt(), 0xFF0C0A10.toInt())
        cv.drawPath(p, paint().apply { shader = LinearGradient(0f, PAD, 0f, PAD + HB * U, dark, floatArrayOf(0f, 0.5f, 0.6f, 1f), Shader.TileMode.CLAMP) })
        cv.save(); cv.clipPath(p)
        val soft = BlurMaskFilter(2.6f, BlurMaskFilter.Blur.NORMAL)
        // the walls, bent along the sides
        cv.drawOval(RectF(PAD - U * 0.22f, PAD + U * 0.62f, PAD + U * 0.36f, PAD + U * 1.62f), paint().apply { color = lit(0xFFB268F5.toInt(), lit); maskFilter = soft })
        cv.drawOval(RectF(PAD + U * 1.66f, PAD + U * 0.62f, PAD + U * 2.22f, PAD + U * 1.62f), paint().apply { color = lit(0xFFF07AAE.toInt(), lit); maskFilter = soft })
        // the window in the dome
        val win = Path().apply {
            moveTo(PAD + U * 0.42f, PAD + U * 0.38f)
            quadTo(PAD + U, PAD - U * 0.14f, PAD + U * 1.58f, PAD + U * 0.38f)
            quadTo(PAD + U * 1.42f, PAD + U * 0.42f, PAD + U * 1.38f, PAD + U * 0.6f)
            quadTo(PAD + U, PAD + U * 0.68f, PAD + U * 0.62f, PAD + U * 0.6f)
            quadTo(PAD + U * 0.58f, PAD + U * 0.42f, PAD + U * 0.42f, PAD + U * 0.38f); close()
        }
        cv.drawPath(win, paint().apply { color = lit(0xFFFFFFFF.toInt(), 0.35f + lit * 0.65f); maskFilter = BlurMaskFilter(1.2f, BlurMaskFilter.Blur.NORMAL) })
        // the floor
        cv.drawOval(RectF(PAD + U * 0.4f, PAD + U * 1.5f, PAD + U * 1.6f, PAD + U * 1.95f), paint().apply { color = lit(0xFF6A5086.toInt(), lit); maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL) })
        cv.restore()
        cv.drawPath(p, paint().apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = lit(0xB0C9C2DC.toInt(), lit) })
    }

    private fun mirrorBar(cv: Canvas, w: Float, h: Float, lit: Float) {
        val r = RectF(0f, 0f, w, h)
        cv.drawRoundRect(r, h / 2f, h / 2f, paint().apply { shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(lit(0xFFF4F4FA.toInt(), lit), lit(0xFF5A5A66.toInt(), lit), lit(0xFF2A2533.toInt(), lit)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP) })
        cv.save(); cv.clipRect(r)
        cv.drawRoundRect(RectF(0f, 0f, h, h), h / 2f, h / 2f, paint().apply { color = lit(0xC0B268F5.toInt(), lit) })
        cv.drawRoundRect(RectF(w - h, 0f, w, h), h / 2f, h / 2f, paint().apply { color = lit(0xC0F07AAE.toInt(), lit) })
        cv.restore()
        cv.drawRoundRect(RectF(h * 0.9f, h * 0.12f, w - h * 0.9f, h * 0.3f), h * 0.1f, h * 0.1f, paint().apply { color = lit(0xD0FFFFFF.toInt(), lit) })
    }

    // ---- glossy ultraviolet plastic, as the dominoes

    private fun plasticBody(cv: Canvas) {
        val p = bodyPath()
        cv.drawPath(p, paint().apply { color = 0xFF7A2BFF.toInt(); setShadowLayer(4f * SC, 2.5f * SC, 4f * SC, 0x73000000) })
        cv.save(); cv.clipPath(p)
        cv.drawPath(p, paint().apply { shader = RadialGradient(PAD + U * 0.62f, PAD + U * 0.5f, U * 2.2f, intArrayOf(0xFFC79BFF.toInt(), 0xFF8A3DFF.toInt(), 0xFF4A149E.toInt()), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP) })
        cv.drawRect(PAD + U * 1.5f, 0f, BODY_W, BODY_H, paint().apply { shader = LinearGradient(PAD + U * 1.5f, 0f, PAD + 2 * U, 0f, 0x00FF5FD0, 0x80FF5FD0.toInt(), Shader.TileMode.CLAMP) })
        cv.drawOval(RectF(PAD + U * 0.3f, PAD + U * 0.16f, PAD + U * 1.0f, PAD + U * 0.54f), paint().apply { shader = RadialGradient(PAD + U * 0.62f, PAD + U * 0.34f, U * 0.4f, 0xE6FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.drawOval(RectF(PAD + U * 0.46f, PAD + U * 0.25f, PAD + U * 0.66f, PAD + U * 0.36f), paint().apply { color = 0xF7FFFFFF.toInt() })
        cv.restore()
        cv.drawPath(p, paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.9f; color = 0x66E6CCFF })
    }

    private fun plasticBar(cv: Canvas, w: Float, h: Float) {
        val r = RectF(0f, 0f, w, h)
        cv.drawRoundRect(r, h / 2f, h / 2f, paint().apply { color = 0xFF7A2BFF.toInt(); setShadowLayer(2.5f * SC, 1.6f * SC, 2.8f * SC, 0x66000000) })
        cv.drawRoundRect(r, h / 2f, h / 2f, paint().apply { shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFFC79BFF.toInt(), 0xFF8A3DFF.toInt(), 0xFF4A149E.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP) })
        cv.drawRoundRect(RectF(h * 0.4f, h * 0.14f, w * 0.55f, h * 0.36f), h * 0.11f, h * 0.11f, paint().apply { color = 0xB3FFFFFF.toInt() })
    }

    // ---- gold: polished metal, lit from the upper left (the glints that come and go are drawn live by the widget)

    private val GOLD_RAMP = intArrayOf(0xFFFFF7D6.toInt(), 0xFFFFD45A.toInt(), 0xFFD99A1E.toInt(), 0xFF8A5A0C.toInt())

    private fun goldFill(cv: Canvas, p: Path, x0: Float, y0: Float, w: Float, h: Float) {
        glow(cv, p, 0xA0FFBE3C.toInt(), 8f)
        cv.drawPath(p, paint().apply { shader = LinearGradient(x0, y0, x0 + w * 0.9f, y0 + h * 1.5f, GOLD_RAMP, floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP) })
    }

    private fun goldBody(cv: Canvas) {
        val p = stripsPath()
        goldFill(cv, p, PAD, PAD, 2 * U, HB * U)
        cv.save(); cv.clipPath(p)
        cv.drawCircle(PAD + U * 0.6f, PAD + U * 0.55f, U * 0.75f, paint().apply { shader = RadialGradient(PAD + U * 0.6f, PAD + U * 0.55f, U * 0.75f, 0xEEFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        // a diagonal sheen across the strips and a warm shade on the right
        val sheen = Path().apply { moveTo(PAD + U * 1.05f, PAD); lineTo(PAD + U * 1.35f, PAD); lineTo(PAD + U * 0.75f, PAD + HB * U); lineTo(PAD + U * 0.45f, PAD + HB * U); close() }
        cv.drawPath(sheen, paint().apply { color = 0x66FFFFFF })
        cv.drawOval(RectF(PAD + U * 1.45f, PAD + U * 0.1f, PAD + U * 2.45f, PAD + U * 2.7f), paint().apply { color = 0x406A3A00 })
        cv.restore()
    }

    private fun goldBar(cv: Canvas, w: Float, h: Float) = goldFill(cv, Path().apply { addRoundRect(RectF(0f, 0f, w, h * 0.8f), 1.5f, 1.5f, Path.Direction.CW) }, 0f, 0f, w, h)

    // ---- hologram: every strip its own colour, a rainbow running down him

    private fun hue(hDeg: Float, s: Float, v: Float) = Color.HSVToColor(floatArrayOf(((hDeg % 360f) + 360f) % 360f, s, v))

    private fun holoStrip(cv: Canvas, l: Float, t: Float, r: Float, b: Float, hDeg: Float) {
        cv.drawRect(l, t, r, b, paint().apply { shader = LinearGradient(l, 0f, r, 0f, intArrayOf(hue(hDeg, 0.55f, 1f), hue(hDeg + 60f, 0.25f, 1f), hue(hDeg + 130f, 0.55f, 1f)), null, Shader.TileMode.CLAMP) })
    }

    private fun holoBody(cv: Canvas) {
        glow(cv, stripsPath(), 0x80A0C8FF.toInt(), 8f)
        val su = U / 8.5f
        var y = 0f; var i = 0
        while (y < HB * U - 0.5f) {
            val w = hw(y + su / 2f)
            holoStrip(cv, PAD + U - w, PAD + y, PAD + U + w, PAD + y + su * 0.66f, 200f + i * 16f)
            y += su; i++
        }
        val p = stripsPath()
        cv.save(); cv.clipPath(p)
        cv.drawCircle(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.7f, paint().apply { shader = RadialGradient(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.7f, 0xB3FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.restore()
    }

    private fun holoBar(cv: Canvas, w: Float, h: Float, k: Int) {
        glow(cv, Path().apply { addRect(0f, 0f, w, h * 0.8f, Path.Direction.CW) }, 0x80A0C8FF.toInt(), 6f)
        holoStrip(cv, 0f, 0f, w, h * 0.8f, 200f + (13 + k * 2) * 16f)
    }

    // ---- neon: only the outline, a bent glass tube glowing ultraviolet

    private fun tube(cv: Canvas, p: Path) {
        cv.drawPath(p, paint().apply { color = 0x1AB03DFF })
        val pen = paint().apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
        pen.strokeWidth = 7f; pen.color = 0xFFB03DFF.toInt(); pen.maskFilter = BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL); cv.drawPath(p, pen)
        pen.strokeWidth = 4f; pen.maskFilter = BlurMaskFilter(2.5f, BlurMaskFilter.Blur.NORMAL); cv.drawPath(p, pen)
        pen.maskFilter = null; pen.strokeWidth = 2.6f; pen.color = 0xFFE3B8FF.toInt(); cv.drawPath(p, pen)
        pen.strokeWidth = 1f; pen.color = 0xCCFFFFFF.toInt(); cv.drawPath(p, pen)
    }

    private fun neonBody(cv: Canvas) = tube(cv, bodyPath())

    private fun neonBar(cv: Canvas, w: Float, h: Float) = tube(cv, Path().apply { addRoundRect(RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), h / 2f, h / 2f, Path.Direction.CW) })

    // ---- negative: a dark Glitch for light wallpapers, where the white looks hardly show

    private fun negFill(cv: Canvas, p: Path, x0: Float, y0: Float, w: Float, h: Float) {
        cv.save(); cv.translate(-1.8f, 0f); cv.drawPath(p, paint().apply { color = 0x8C0096D2.toInt() }); cv.restore()
        cv.save(); cv.translate(1.8f, 0f); cv.drawPath(p, paint().apply { color = 0x80DC1E8C.toInt() }); cv.restore()
        cv.drawPath(p, paint().apply {
            shader = LinearGradient(x0, y0, x0 + w, y0 + h * 1.4f, 0xFF3A3550.toInt(), 0xFF0E0C16.toInt(), Shader.TileMode.CLAMP)
            setShadowLayer(2.5f * SC, 0f, 1.5f * SC, 0x59140A28)
        })
    }

    private fun negBody(cv: Canvas) {
        val p = stripsPath()
        negFill(cv, p, PAD, PAD, 2 * U, HB * U)
        cv.save(); cv.clipPath(p)
        cv.drawCircle(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.7f, paint().apply { shader = RadialGradient(PAD + U * 0.6f, PAD + U * 0.6f, U * 0.7f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.restore()
    }

    private fun negBar(cv: Canvas, w: Float, h: Float) = negFill(cv, Path().apply { addRoundRect(RectF(0f, 0f, w, h * 0.8f), 1.5f, 1.5f, Path.Direction.CW) }, 0f, 0f, w, h)
}
