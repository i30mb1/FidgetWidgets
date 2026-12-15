package n7.fidgetwidgets.ink

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.Rc

/**
 * A drawing written once: circles, lines, boxes and words whose places are [X]es. It is played
 * either into the Remote Compose document ([toDoc]) or onto a bitmap by the app ([toCanvas]).
 */
class Ink {
    sealed class Op
    class Circle(val x: X, val y: X, val r: X, val color: Int) : Op() {
        /** The radius, never below 0, worked out here once: a plain number stays a plain number (every formula counts, and dots are many). */
        val rr: X = if (r is K) K(maxOf(r.v, 0f)) else max(r, 0f)
    }
    class Ring(val x: X, val y: X, val r: X, val width: Float, val color: Int) : Op() { val rr: X = if (r is K) K(maxOf(r.v, 0f)) else max(r, 0f) }
    class Line(val x1: X, val y1: X, val x2: X, val y2: X, val width: Float, val color: Int) : Op()
    class Box(val x: X, val y: X, val w: X, val h: X, val radius: Float, val color: Int) : Op() {
        // the far corner, worked out here once: plain numbers stay plain numbers (a document holds only so many formulas)
        val right: X = if (x is K && w is K) K(x.v + w.v) else x + w
        val bottom: X = if (y is K && h is K) K(y.v + h.v) else y + h
    }
    class Words(val text: String, val x: Float, val y: Float, val size: Float, val color: Int, val anchor: Float, val bold: Boolean) : Op()
    /** A number written out, [digits] wide, padded with zeros when [pad]. */
    class Number(val value: X, val digits: Int, val pad: Boolean, val x: X, val y: X, val size: Float, val color: Int, val anchor: Float, val after: Int = 0, val weight: Int = 300) : Op()
    /** Moves, turns (degrees) and scales what follows, until the matching [Pop]. */
    /** Leans what follows: y grows by [ky] for every unit of x (a card turning away from the viewer). */
    class Skew(val ky: X) : Op()
    class Push(val tx: X, val ty: X, val deg: X?, val sx: X, val sy: X) : Op()
    /** Shows what follows only while [on] is 1 (the document scales it to nothing otherwise). */
    class Gate(val on: X, val px: Float, val py: Float) : Op()
    /**
     * Draws what follows only while [on] is 1: the player skips it altogether otherwise (cheaper than a [Gate] for one
     * picture out of many). It follows [on] a frame late, so it is for whole pictures swapped, not for things that grow.
     */
    class Only(val on: X) : Op()
    /**
     * Draws what follows only while [value] is exactly [n]: one picture out of many by a number (a digit, a cell's state, a width).
     * Unlike [Only] with a formula that compares, this asks the document for no formula at all: the player compares the number itself.
     * A document with many thousands of formulas stops working them out (found on "The tower" and "Minesweeper", 29.11.2026).
     */
    class Pick(val value: X, val n: Float) : Op()
    object Pop : Op()
    /** A picture, stretched to the box (x, y, w, h). */
    class Image(val bmp: android.graphics.Bitmap, val x: Float, val y: Float, val w: Float, val h: Float, val alpha: X? = null, val enc: n7.fidgetwidgets.engine.EncodedImage? = null) : Op()

    val ops = ArrayList<Op>()

    fun circle(x: X, y: X, r: X, color: Int) { ops += Circle(x, y, r, color) }
    fun circle(x: Float, y: Float, r: Float, color: Int) = circle(k(x), k(y), k(r), color)
    fun ring(x: X, y: X, r: X, width: Float, color: Int) { ops += Ring(x, y, r, width, color) }
    fun line(x1: X, y1: X, x2: X, y2: X, width: Float, color: Int) { ops += Line(x1, y1, x2, y2, width, color) }
    fun box(x: X, y: X, w: X, h: X, radius: Float, color: Int) { ops += Box(x, y, w, h, radius, color) }
    fun box(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) = box(k(x), k(y), k(w), k(h), radius, color)
    fun skew(ky: X) { ops += Skew(ky) }
    fun image(bmp: android.graphics.Bitmap, x: Float, y: Float, w: Float, h: Float) { ops += Image(bmp, x, y, w, h) }
    /** A picture seen through [alpha] (0 gone .. 1 whole), a number that may move: crossfades between lights. */
    fun image(bmp: android.graphics.Bitmap, x: Float, y: Float, w: Float, h: Float, alpha: X) { ops += Image(bmp, x, y, w, h, alpha) }
    /**
     * A picture whose compressed bytes ([enc]) go into the document as they are (build with
     * `profile.withEncodedImages()`): without them the library re-encodes it as PNG, several times bigger and slow.
     */
    fun image(bmp: android.graphics.Bitmap, enc: n7.fidgetwidgets.engine.EncodedImage, x: Float, y: Float, w: Float, h: Float, alpha: X? = null) { ops += Image(bmp, x, y, w, h, alpha, enc) }

    /**
     * One of [frames] at a time, the one [index] (a number that may move with time) points at; all
     * stretched to the box. In the document every frame is a picture gated to nothing unless chosen.
     */
    fun frames(frames: List<android.graphics.Bitmap>, index: X, x: Float, y: Float, w: Float, h: Float) {
        frames.forEachIndexed { k, bmp ->
            gate(1f - step(abs(index - k.toFloat()) - 0.5f), x + w / 2f, y + h / 2f) { image(bmp, x, y, w, h) }
        }
    }

    fun words(text: String, x: Float, y: Float, size: Float, color: Int, anchor: Float = -1f, bold: Boolean = false) { ops += Words(text, x, y, size, color, anchor, bold) }
    fun number(value: X, digits: Int, pad: Boolean, x: X, y: X, size: Float, color: Int, anchor: Float = -1f, after: Int = 0, weight: Int = 300) { ops += Number(value, digits, pad, x, y, size, color, anchor, after, weight) }

    inline fun at(tx: X, ty: X, deg: X? = null, sx: X = k(1f), sy: X = sx, body: Ink.() -> Unit) {
        ops += Push(tx, ty, deg, sx, sy); body(); ops += Pop
    }
    inline fun at(tx: Float, ty: Float, deg: X? = null, sx: X = k(1f), sy: X = sx, body: Ink.() -> Unit) = at(k(tx), k(ty), deg, sx, sy, body)
    inline fun only(on: X, body: Ink.() -> Unit) {
        ops += Only(on); body(); ops += Pop
    }
    inline fun pick(value: X, n: Int, body: Ink.() -> Unit) {
        ops += Pick(value, n.toFloat()); body(); ops += Pop
    }
    inline fun gate(on: X, px: Float = 0f, py: Float = 0f, body: Ink.() -> Unit) {
        ops += Gate(on, px, py); body(); ops += Pop
    }

    // ---- the house style: glossy balls

    /** A glossy ball: an offset shadow, a darker rim, the body, a soft highlight and a sharp glint. */
    fun ball(x: X, y: X, r: X, color: Int, shadow: Boolean = true) {
        if (shadow) circle(x + r * 0.22f, y + r * 0.32f, r, SHADOW)
        circle(x, y, r, shade(color, -0.45f))
        circle(x - r * 0.1f, y - r * 0.12f, r * 0.84f, color)
        circle(x - r * 0.26f, y - r * 0.32f, r * 0.4f, (shade(color, 0.45f) and 0xFFFFFF) or 0x99000000.toInt())
        circle(x - r * 0.42f, y - r * 0.46f, r * 0.14f, GLINT)
    }
    fun ball(x: Float, y: Float, r: Float, color: Int, shadow: Boolean = true) = ball(k(x), k(y), k(r), color, shadow)
    /** A lit ball: a glow round it and a brighter body. */
    fun glow(x: X, y: X, r: X, color: Int) {
        circle(x, y, r * 2.4f, (color and 0xFFFFFF) or 0x22000000)
        circle(x, y, r * 1.6f, (color and 0xFFFFFF) or 0x33000000)
        ball(x, y, r, shade(color, 0.15f), shadow = false)
    }
    /** A spark: a body and a glint, nothing else (for many at once). */
    fun spark(x: X, y: X, r: X, color: Int) {
        circle(x, y, r, color)
        circle(x - r * 0.35f, y - r * 0.38f, r * 0.34f, GLINT)
    }

    companion object {
        /** Pictures drawn so far: every one works its formulas out afresh, each once. */
        private val FRAMES = java.util.concurrent.atomic.AtomicInteger()
        const val SHADOW = 0x59000000
        const val GLINT = 0xF2FFFFFF.toInt()

        fun shade(color: Int, k: Float): Int {
            val a = color ushr 24
            var r = (color shr 16) and 255
            var g = (color shr 8) and 255
            var b = color and 255
            if (k > 0) { r += ((255 - r) * k).toInt(); g += ((255 - g) * k).toInt(); b += ((255 - b) * k).toInt() } else { r = (r * (1 + k)).toInt(); g = (g * (1 + k)).toInt(); b = (b * (1 + k)).toInt() }
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    // ---- playing it

    private val bitmapIds = java.util.IdentityHashMap<android.graphics.Bitmap, Int>()

    /** Into the document; [fx] turns the places into formulas. */
    fun toDoc(c: RemoteComposeContextAndroid, fx: DocFx) = with(c) {
        bitmapIds.clear()
        var color = 0
        var fill = true
        fun paint(col: Int, stroke: Float = -1f) {
            if (stroke < 0) {
                if (!fill || color != col) { painter.setColor(col).setStyle(Paint.Style.FILL).commit(); fill = true; color = col }
            } else {
                painter.setColor(col).setStyle(Paint.Style.STROKE).setStrokeWidth(stroke).setStrokeCap(Paint.Cap.ROUND).commit(); fill = false; color = col
            }
        }
        // every formula is worked out up front, each frame: one first met inside a shut gate would not be, and would go stale for the rest
        val needed = ops.flatMap { op ->
            when (op) {
                is Circle -> listOf(op.x, op.y, op.rr)
                is Ring -> listOf(op.x, op.y, op.rr)
                is Line -> listOf(op.x1, op.y1, op.x2, op.y2)
                is Box -> listOf(op.x, op.y, op.right, op.bottom)
                is Number -> listOf(op.value, op.x, op.y)
                is Push -> listOfNotNull(op.tx, op.ty, op.deg, op.sx, op.sy)
                is Skew -> listOf(op.ky)
                is Gate -> listOf(op.on)
                is Only -> listOf(op.on)
                is Pick -> listOf(op.value)
                is Image -> listOfNotNull(op.alpha)
                else -> emptyList()
            }
        }
        fx.plan(needed)
        for (x in needed) fx.f(x)
        // which open groups are gates: a shut gate's drawing is skipped by the player altogether (not drawn at size 0)
        val gates = ArrayList<Boolean>()
        for (op in ops) when (op) {
            is Circle -> { paint(op.color); drawCircle(fx.f(op.x), fx.f(op.y), fx.f(op.rr)) }
            is Ring -> { paint(op.color, op.width); drawCircle(fx.f(op.x), fx.f(op.y), fx.f(op.rr)) }
            is Line -> { paint(op.color, op.width); drawLine(fx.f(op.x1), fx.f(op.y1), fx.f(op.x2), fx.f(op.y2)) }
            is Box -> {
                paint(op.color)
                val x = fx.f(op.x)
                val y = fx.f(op.y)
                drawRoundRect(x, y, fx.f(op.right), fx.f(op.bottom), op.radius, op.radius)
            }
            is Words -> {
                painter.setColor(op.color).setStyle(Paint.Style.FILL).setTextSize(op.size).setTypeface(if (op.bold) 1 else 0, if (op.bold) 600 else 400, false).commit()
                fill = true; color = op.color
                drawTextAnchored(op.text, op.x, op.y, op.anchor, 0f, 0)
            }
            is Number -> {
                painter.setColor(op.color).setStyle(Paint.Style.FILL).setTextSize(op.size).setTypeface(0, op.weight, false).commit()
                fill = true; color = op.color
                val text = createTextFromFloat(fx.f(op.value), op.digits.toShort(), op.after.toShort(), if (op.pad) Rc.TextFromFloat.PAD_PRE_ZERO else Rc.TextFromFloat.PAD_PRE_NONE)
                drawTextAnchored(text, fx.f(op.x), fx.f(op.y), op.anchor, 0f, 0)
            }
            is Push -> {
                gates += false
                save()
                translate(fx.f(op.tx), fx.f(op.ty))
                if (op.deg != null) rotate(fx.f(op.deg), 0f, 0f)
                if (op.sx !is K || (op.sx as K).v != 1f || op.sy !is K || (op.sy as K).v != 1f) scale(fx.f(op.sx), fx.f(op.sy))
            }
            is Skew -> mRemoteWriter.skew(0f, fx.f(op.ky))
            is Gate -> { gates += false; save(); val g = fx.f(op.on); scale(g, g, op.px, op.py) }
            is Only -> {
                gates += true
                conditionalOperations(androidx.compose.remote.core.operations.ConditionalOperations.TYPE_GT, fx.f(op.on), 0.5f)
                save()
            }
            is Pick -> {
                gates += true
                conditionalOperations(androidx.compose.remote.core.operations.ConditionalOperations.TYPE_EQ, fx.f(op.value), op.n)
                save()
            }
            Pop -> {
                restore()
                if (gates.isNotEmpty() && gates.removeAt(gates.size - 1)) {
                    endConditionalOperations()
                    // the paint set inside may not have happened: set it afresh for whatever comes next
                    color = 0; fill = false
                }
            }
            is Image -> {
                val id = bitmapIds.getOrPut(op.bmp) { if (op.enc != null) mRemoteWriter.addBitmap(op.enc) else mRemoteWriter.addBitmap(op.bmp) }
                // a picture is drawn through the paint's alpha: a see-through colour set for a shadow before it would fade it too
                if (op.alpha != null || (color ushr 24) != 0xFF) { painter.setColor(-1).setStyle(Paint.Style.FILL).commit(); fill = true; color = -1 }
                if (op.alpha != null) painter.setAlpha(fx.f(op.alpha)).commit()
                drawBitmap(id, op.x, op.y, op.x + op.w, op.y + op.h, "")
                if (op.alpha != null) { painter.setColor(-1).commit(); color = -1 }
            }
        }
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()

    /** Onto a bitmap, with the numbers worked out from [env]. */
    fun toCanvas(cv: Canvas, env: FloatArray, regular: Typeface?, light: Typeface?) {
        var skip = 0
        val frame = FRAMES.incrementAndGet()
        for (op in ops) {
            if (skip > 0) {
                when (op) { is Push, is Gate, is Only, is Pick -> skip++; Pop -> skip--; else -> {} }
                continue
            }
            when (op) {
                is Circle -> { val r = op.r.eval(env, frame); if (r > 0f) { fill(op.color); cv.drawCircle(op.x.eval(env, frame), op.y.eval(env, frame), r, paint) } }
                is Ring -> { val r = op.r.eval(env, frame); if (r > 0f) { stroke(op.color, op.width); cv.drawCircle(op.x.eval(env, frame), op.y.eval(env, frame), r, paint) } }
                is Line -> { stroke(op.color, op.width); cv.drawLine(op.x1.eval(env, frame), op.y1.eval(env, frame), op.x2.eval(env, frame), op.y2.eval(env, frame), paint) }
                is Box -> {
                    fill(op.color)
                    val x = op.x.eval(env, frame)
                    val y = op.y.eval(env, frame)
                    rect.set(x, y, x + op.w.eval(env, frame), y + op.h.eval(env, frame))
                    cv.drawRoundRect(rect, op.radius, op.radius, paint)
                }
                is Words -> text(cv, op.text, op.x, op.y, op.size, op.color, op.anchor, if (op.bold) Typeface.create(regular, Typeface.BOLD) else regular)
                is Number -> {
                    val raw = op.value.eval(env, frame).coerceAtLeast(0f)
                    val s = if (op.after > 0) {
                        val whole = raw.toInt().toString().let { if (op.pad) it.padStart(op.digits, '0') else it }
                        whole + "." + ((raw - raw.toInt()) * Math.pow(10.0, op.after.toDouble())).toInt().toString().padStart(op.after, '0')
                    } else { val v = raw.toInt(); if (op.pad) v.toString().padStart(op.digits, '0') else v.toString() }
                    text(cv, s, op.x.eval(env, frame), op.y.eval(env, frame), op.size, op.color, op.anchor, if (op.weight > 400) regular else light)
                }
                is Push -> {
                    cv.save()
                    cv.translate(op.tx.eval(env, frame), op.ty.eval(env, frame))
                    if (op.deg != null) cv.rotate(op.deg.eval(env, frame))
                    cv.scale(op.sx.eval(env, frame), op.sy.eval(env, frame))
                }
                is Skew -> cv.skew(0f, op.ky.eval(env, frame))
                // as in the document: an open gate also scales what it holds by its value (things grow in, not just appear)
                is Gate -> { val g = op.on.eval(env, frame); if (g < 0.01f) skip = 1 else { cv.save(); if (g != 1f) cv.scale(g, g, op.px, op.py) } }
                is Only -> if (op.on.eval(env, frame) < 0.5f) skip = 1 else cv.save()
                is Pick -> if (kotlin.math.abs(op.value.eval(env, frame) - op.n) >= 0.5f) skip = 1 else cv.save()
                Pop -> cv.restore()
                is Image -> {
                    val a = op.alpha?.eval(env, frame)?.coerceIn(0f, 1f) ?: 1f
                    if (a > 0.004f) { imagePaint.alpha = (a * 255).toInt(); rect.set(op.x, op.y, op.x + op.w, op.y + op.h); cv.drawBitmap(op.bmp, null, rect, imagePaint); imagePaint.alpha = 255 }
                }
            }
        }
    }

    private fun fill(color: Int) { paint.style = Paint.Style.FILL; paint.color = color }
    private fun stroke(color: Int, width: Float) { paint.style = Paint.Style.STROKE; paint.strokeWidth = width; paint.strokeCap = Paint.Cap.ROUND; paint.color = color }
    private fun text(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, anchor: Float, face: Typeface?) {
        paint.style = Paint.Style.FILL; paint.color = color; paint.textSize = size; paint.typeface = face
        val w = paint.measureText(s)
        val fm = paint.fontMetrics
        cv.drawText(s, x - w * (anchor + 1f) / 2f, y - (fm.ascent + fm.descent) / 2f, paint)
    }
}
