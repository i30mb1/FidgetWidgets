package n7.fidgetwidgets.lab.a

import androidx.compose.remote.core.operations.Header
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
import androidx.compose.remote.creation.RFloat
import n7.fidgetwidgets.ink.DocFx
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.EVTC
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.FRESH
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

/**
 * [InkDoc.build] with two openings for raw writer code (a persistent bitmap, impulse sparks), which
 * the [Ink] engine has no ops for. The tap memory is the same as InkDoc's (same slot numbers), so
 * [InkDoc.Memory] / [InkDoc.Values] work unchanged.
 *
 *  - [inks] are drawn in order inside the memory loop; [between] runs after inks[i] (index i), in
 *    drawing units, with the memory's numbers at hand (`state`).
 *  - [prelude] runs before the layout (create bitmaps here: inside the loop they would be made anew every frame).
 *  - [after] runs after the memory loop, also in drawing units: for an `impulse` (a particle system
 *    of its own, kept out of the memory loop).
 */
object ADoc {
    fun build(
        profile: Profile, w0: Float, h0: Float, name: String, slots: Int, inks: List<Ink>, background: Int,
        touchAction: Int?, update: InkDoc.Memory.() -> Unit, values: InkDoc.Values.() -> Array<RFloat>,
        extra: IntArray? = null,
        between: (RemoteComposeContextAndroid.(index: Int, fx: DocFx, state: FloatArray) -> Unit)? = null,
        after: (RemoteComposeContextAndroid.(state: FloatArray) -> Unit)? = null,
        prelude: (RemoteComposeContextAndroid.() -> Unit)? = null,
    ): ByteArray {
        val total = FIRST + slots
        val ids = FloatArray(total)
        one(profile, w0, h0, name, total, inks, background, touchAction, update, values, null, ids, extra, between, after, prelude)
        return one(profile, w0, h0, name, total, inks, background, touchAction, update, values, ids.copyOf(), ids, extra, between, after, prelude)
    }

    private fun one(
        profile: Profile, w0: Float, h0: Float, name: String, total: Int, inks: List<Ink>, background: Int,
        touchAction: Int?, update: InkDoc.Memory.() -> Unit, values: InkDoc.Values.() -> Array<RFloat>, known: FloatArray?, state: FloatArray,
        extra: IntArray?,
        between: (RemoteComposeContextAndroid.(Int, DocFx, FloatArray) -> Unit)?,
        after: (RemoteComposeContextAndroid.(FloatArray) -> Unit)?,
        prelude: (RemoteComposeContextAndroid.() -> Unit)?,
    ): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, w0.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, h0.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, name),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val memory = createParticles(state, Array(total) { floatArrayOf(if (known == null) 0f else known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            prelude?.invoke(this)
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            var where = textMerge(touchX, textCreateId(";"), touchY)
            for (slot in extra ?: IntArray(0)) where = textMerge(where, textCreateId(";"), createTextFromFloat(state[slot], 5, 2, Rc.TextFromFloat.PAD_PRE_NONE))
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        .let { if (touchAction != null) it.onClick(HostAction(touchAction, where)) else it }
                        .background(background)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / w0, h / h0)
                        val unit = rf(s.toFloat())
                        val ox = ((w - s * w0) / 2f).toFloat()
                        val oy = ((h - s * h0) / 2f).toFloat()
                        val originX = rf(ox)
                        val originY = rf(oy)
                        val clock = n7.fidgetwidgets.engine.DocClock.clock(this@RemoteComposeContextAndroid)
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *fingerX.toArray())
                        val f = arrayOfNulls<FloatArray>(total)
                        fun v(i: Int) = rf(state[i])
                        for (i in 0 until total) f[i] = v(i).toArray()
                        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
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
                        f[BACK] = (clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * InkDoc.HOUR).toArray()
                        InkDoc.Memory(this@RemoteComposeContextAndroid, state, clock, f).update()
                        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
                        check(long.isEmpty()) { "formulas too long: $long" }
                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, f as Array<FloatArray>) {
                            save()
                            translate(ox, oy)
                            scale(s.toFloat(), s.toFloat())
                            val vars = InkDoc.Values(this@RemoteComposeContextAndroid, state, clock).values()
                            val fx = DocFx(this@RemoteComposeContextAndroid, vars)
                            inks.forEachIndexed { i, ink ->
                                ink.toDoc(this@RemoteComposeContextAndroid, fx)
                                between?.invoke(this@RemoteComposeContextAndroid, i, fx, state)
                            }
                            restore()
                        }
                        if (after != null) {
                            save()
                            translate(ox, oy)
                            scale(s.toFloat(), s.toFloat())
                            after.invoke(this@RemoteComposeContextAndroid, state)
                            restore()
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
