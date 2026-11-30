package n7.fidgetwidgets.lab.e

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Paint
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ink.DocFx
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.EVTC
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.FRESH
import n7.fidgetwidgets.ink.InkDoc.HOUR
import n7.fidgetwidgets.ink.InkDoc.LAST_EVT
import n7.fidgetwidgets.ink.InkDoc.LAST_TAP_AT
import n7.fidgetwidgets.ink.InkDoc.LAST_X
import n7.fidgetwidgets.ink.InkDoc.LAST_Y
import n7.fidgetwidgets.ink.InkDoc.MOVED
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAP
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.X

/**
 * [InkDoc] with a persistent canvas: the same memory and tap slots (InkDoc.FIRST.. are the widget's), plus
 * bitmaps that the document itself draws into every frame and never erases (writer.createBitmap +
 * drawOnBitmap(id, 1, 0), verified on the phone 29.11.2026, docs/remote-compose-state.md). The finger is read
 * inside the memory's loop ([InkDoc.TAPX] / [InkDoc.TAPY] follow it every frame), so the drawing into the
 * bitmap needs no round trip to the app. Alpha of a stroke is a formula (0 = nothing drawn): conditional
 * blocks see their condition a frame late, which would miss one-frame events.
 */
object BitmapDoc {
    class Canvas(val c: RemoteComposeContextAndroid, val fx: DocFx) {
        fun f(x: X): Float = fx.f(x)

        /** Everything until [done] goes into bitmap [id] (kept between frames). */
        fun into(id: Int) { c.writer.drawOnBitmap(id, 1, 0) }
        fun done() { c.writer.drawOnBitmap(0, 0, 0); reset() }

        /** A paint: [blend] mode, [alpha] a formula 0..1 (multiplied into the colour's own alpha by the caller). */
        fun paint(color: Int, alpha: X?, stroke: Float = -1f, blend: BlendMode = BlendMode.SRC_OVER) {
            val p = c.painter.setColor(color).setBlendMode(blend)
            if (stroke < 0f) p.setStyle(Paint.Style.FILL) else p.setStyle(Paint.Style.STROKE).setStrokeWidth(stroke).setStrokeCap(Paint.Cap.ROUND)
            if (alpha != null) p.setAlpha(f(alpha))
            p.commit()
        }
        fun line(x1: X, y1: X, x2: X, y2: X) = c.drawLine(f(x1), f(y1), f(x2), f(y2))
        fun circle(x: X, y: X, r: X) = c.drawCircle(f(x), f(y), f(r))
        fun rect(l: X, t: X, r: X, b: X) = c.drawRect(f(l), f(t), f(r), f(b))
        fun image(id: Int, l: Float, t: Float, r: Float, b: Float) = c.writer.drawBitmap(id, l, t, r, b, null)

        /** Back to a plain paint, so that what follows (an [n7.fidgetwidgets.ink.Ink]) is not drawn with a blend or alpha left over. */
        fun reset() { c.painter.setBlendMode(BlendMode.SRC_OVER).setAlpha(1f).setColor(-1).setStyle(Paint.Style.FILL).setFilterBitmap(true).commit() }
    }

    fun encode(bmp: Bitmap, quality: Int = 88): EncodedImage {
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, out)
        return EncodedImage(out.toByteArray(), bmp.width, bmp.height)
    }

    /**
     * [setup]: create bitmaps / add images (in the same order on both passes: their ids must not move).
     * [update]: the widget's memory formulas. [values]: what the drawing reads (V(slot)). [draw]: the frame.
     */
    fun build(
        profile: Profile, w0: Float, h0: Float, name: String, slots: Int, background: Int, touchAction: Int?,
        setup: RemoteComposeContextAndroid.() -> Unit,
        update: InkDoc.Memory.() -> Unit,
        values: InkDoc.Values.() -> Array<RFloat>,
        draw: Canvas.() -> Unit,
        extra: IntArray? = null, fps: Int = 60,
        /** [cover]: fill the whole widget (a sliver is cut off two sides) instead of fitting inside it; [clip]: round the corners. */
        cover: Boolean = false, clip: Boolean = true,
    ): ByteArray {
        val total = InkDoc.FIRST + slots
        val ids = FloatArray(total)
        val p = profile.withEncodedImages()
        one(p, w0, h0, name, total, background, touchAction, setup, update, values, draw, null, ids, extra, fps, cover, clip)
        return one(p, w0, h0, name, total, background, touchAction, setup, update, values, draw, ids.copyOf(), ids, extra, fps, cover, clip)
    }

    private fun one(
        profile: Profile, w0: Float, h0: Float, name: String, total: Int, background: Int, touchAction: Int?,
        setup: RemoteComposeContextAndroid.() -> Unit, update: InkDoc.Memory.() -> Unit, values: InkDoc.Values.() -> Array<RFloat>,
        draw: Canvas.() -> Unit, known: FloatArray?, state: FloatArray, extra: IntArray?, fps: Int, cover: Boolean, clip: Boolean,
    ): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, w0.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, h0.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, name),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, fps),
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val memory = createParticles(state, Array(total) { floatArrayOf(if (known == null) 0f else known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            setup()
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            var where = textMerge(touchX, textCreateId(";"), touchY)
            for (slot in extra ?: IntArray(0)) where = textMerge(where, textCreateId(";"), createTextFromFloat(state[slot], 5, 2, Rc.TextFromFloat.PAD_PRE_NONE))
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .let { if (clip) it.clip(RoundedRectShape(44f, 44f, 44f, 44f)) else it }
                        .let { if (touchAction != null) it.onClick(HostAction(touchAction, where)) else it }
                        .background(background)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = if (cover) max(w / w0, h / h0) else min(w / w0, h / h0)
                        val unit = rf(s.toFloat())
                        val originX = rf(((w - s * w0) / 2f).toFloat())
                        val originY = rf(((h - s * h0) / 2f).toFloat())
                        val clock = n7.fidgetwidgets.engine.DocClock.clock(this@RemoteComposeContextAndroid)
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *fingerX.toArray())
                        val f = arrayOfNulls<FloatArray>(total)
                        fun v(i: Int) = rf(state[i])
                        for (i in 0 until total) f[i] = v(i).toArray()
                        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
                        // the common tap slots, exactly as InkDoc keeps them
                        f[LAST_X] = fingerX.toArray()
                        f[LAST_Y] = fingerY.toArray()
                        f[LAST_EVT] = evt.toArray()
                        f[EVTC] = clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f).toArray()
                        f[MOVED] = clamp(0f, 1f, (abs(fingerX - v(LAST_X)) + abs(fingerY - v(LAST_Y))) * 1000f).toArray()
                        f[EVT_AT] = (v(EVT_AT) + v(EVTC) * (clock - v(EVT_AT)) - v(BACK)).toArray()
                        f[FRESH] = (v(EVTC) * max(v(MOVED), clamp(0f, 1f, (clock - v(EVT_AT) - 0.25f) * 1000f))).toArray()
                        f[WARM] = min(v(WARM) + 1f, 10f).toArray()
                        f[TAP] = (v(FRESH) * clamp(0f, 1f, (clock - v(LAST_TAP_AT) - 0.12f) * 1000f) * (v(TAP) * -1f + 1f) * clamp(0f, 1f, (v(WARM) - 6f) * 1000f)).toArray()
                        f[TAPX] = ((fingerX - originX) / unit).toArray()
                        f[TAPY] = ((fingerY - originY) / unit).toArray()
                        f[LAST_TAP_AT] = (v(LAST_TAP_AT) + v(TAP) * (clock - v(LAST_TAP_AT)) - v(BACK)).toArray()
                        f[T1] = v(TAP).toArray()
                        f[CLK] = clock.toArray()
                        f[BACK] = (clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * HOUR).toArray()
                        InkDoc.Memory(this@RemoteComposeContextAndroid, state, clock, f).update()
                        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
                        check(long.isEmpty()) { "formulas too long: $long" }
                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, f as Array<FloatArray>) {
                            translate(((w - s * w0) / 2f).toFloat(), ((h - s * h0) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())
                            val vars = InkDoc.Values(this@RemoteComposeContextAndroid, state, clock).values()
                            val fx = DocFx(this@RemoteComposeContextAndroid, vars)
                            Canvas(this@RemoteComposeContextAndroid, fx).apply { reset(); draw() }
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
