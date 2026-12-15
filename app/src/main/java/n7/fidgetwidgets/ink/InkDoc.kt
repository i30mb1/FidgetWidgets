package n7.fidgetwidgets.ink

import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile

/**
 * Builds a Remote Compose widget document from an [Ink] drawing plus a little memory: the common
 * part every tap widget needs (a new tap, where it landed, in the drawing's units), and the
 * widget's own numbers ([Memory.set]), each updated once a frame from last frame's values
 * (see docs/remote-compose-state.md). The memory starts at 0.
 */
object InkDoc {
    // the tap, common to all
    const val LAST_X = 0
    const val LAST_Y = 1
    const val LAST_EVT = 2
    const val EVTC = 3
    const val MOVED = 4
    const val EVT_AT = 5
    const val FRESH = 6
    const val WARM = 7
    /** 1 on the frame a new tap lands. */
    const val TAP = 8
    /** Where it landed, in the drawing's units (valid from the frame after [TAP]). */
    const val TAPX = 9
    const val TAPY = 10
    const val LAST_TAP_AT = 11
    /** [TAP], a frame later: by then [TAPX] / [TAPY] hold its place. */
    const val T1 = 12
    /** Last frame's clock (to notice the hour turning over). */
    const val CLK = 13
    /** An hour's seconds on the frame after the clock started again from 0, else 0 (a cheap, one-frame-late [Memory.wrap] * [HOUR]). */
    const val BACK = 14
    /** The widget's own numbers start here. */
    const val FIRST = 15

    /** What the widget's formulas can read and set. */
    class Memory(val c: RemoteComposeContextAndroid, private val state: FloatArray, val clock: RFloat, val f: Array<FloatArray?>) {
        fun v(i: Int): RFloat = c.rf(state[i])
        fun set(i: Int, x: RFloat) { f[i] = x.toArray() }
        /**
         * 1 on the frame the clock has started again from 0: the home screen's clock runs 0..3600 and
         * begins anew every hour. A stored moment must then move back an hour with it, or "how long
         * ago" goes below 0: `set(AT, ... - wrap * HOUR)`.
         */
        val wrap: RFloat get() = with(c) { clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) }
        /** 1 when the tap now being read ([T1]) is inside the box centred on (cx, cy). */
        fun inBox(cx: Float, cy: Float, rx: Float, ry: Float): RFloat = with(c) {
            clamp(0f, 1f, (abs(v(TAPX) - cx) * -1f + rx) * 1000f) * clamp(0f, 1f, (abs(v(TAPY) - cy) * -1f + ry) * 1000f)
        }
        /** 1 once [x] is above 0. */
        // x * 1e6, not 1e3: a time threshold crossed between frames lands a few ms past it, and with 1e3 that came out as 0.996,
        // not 1: Route's "next round" fired 99.6 %, its pause and place went fractional and right taps stopped counting (found
        // by DocSim, 30.11.2026). Anything 1e-6 past the edge is a whole 1 now.
        fun step(x: RFloat): RFloat = with(c) { clamp(0f, 1f, x * 1000000f) }
        /** 1 when [x] is (about) [k]. */
        fun eq(x: RFloat, k: Float): RFloat = with(c) { clamp(0f, 1f, abs(x - k) * -2f + 1f) }
        /** A steady "random" 0..1 from [x] (the moment of a tap, say). */
        fun rand(x: RFloat, salt: Float = 0f): RFloat = with(c) { val s = androidx.compose.remote.creation.sin(x * 12.9898f + salt) * 43758.547f; s - androidx.compose.remote.creation.floor(s) }

        /**
         * The easter-egg chain: [need] hits ([hit]: a slot that is 1 on a hit frame) each less than
         * [gap] seconds apart start the egg; [egg] then holds its start time plus [SHIFT] (the
         * memory starts at 0, which then means "long ago"). Uses four slots.
         */
        fun eggChain(hit: Int, at: Int, near: Int, chain: Int, egg: Int, need: Int, gap: Float, len: Float) {
            set(near, step((clock - v(at) - gap) * -1f))
            set(at, with(c) { v(at) + v(hit) * (clock - v(at)) - v(BACK) })
            set(chain, with(c) { (v(chain) + v(hit) * (v(near) * v(chain) + 1f - v(chain))) * step(clock - v(egg) + (SHIFT - 0.05f)) })
            set(egg, with(c) { v(egg) + v(hit) * v(near) * step(min(v(chain) - (need - 1.5f), clock - v(egg) + (SHIFT - len - 1f))) * (clock + SHIFT - v(egg)) - v(BACK) })   // one step of the smaller: both must be above 0 (keeps the formula within 32 items)
        }
    }

    /** Stored start times carry this, so that the memory's starting 0 means "long ago". */
    const val SHIFT = 100f
    /** The home screen's clock starts again from 0 after this many seconds. */
    val HOUR: Float get() = n7.fidgetwidgets.engine.DocClock.hour

    /** The app's copy of an [Memory.eggChain]. */
    class TapChain(private val need: Int, private val gap: Float, private val len: Float) {
        private val hits = ArrayList<Float>()
        var eggAt = -100f
            private set
        /** A hit at [t]; true when it starts the egg. */
        fun hit(t: Float): Boolean {
            if (hits.isNotEmpty() && t - hits.last() > gap) hits.clear()
            hits += t
            if (hits.size >= need && t - eggAt > len + 1f) { hits.clear(); eggAt = t; return true }
            return false
        }
        /**
         * The document says its egg plays (a slot that is 1 meanwhile, sent as `extra`): the home screen does not tell the app
         * of every quick tap (6 of 12 came, 15.12.2026), so the app's own count may fall behind. True when it starts the egg here.
         */
        fun told(t: Float): Boolean {
            if (t - eggAt <= len + 1f) return false
            hits.clear(); eggAt = t
            return true
        }
        fun playing(t: Float) = t - eggAt in 0f..len
    }

    /** What the drawing's numbers are made from. */
    class Values(val c: RemoteComposeContextAndroid, private val state: FloatArray, val clock: RFloat, private val sleeps: Boolean = false) {
        fun v(i: Int): RFloat = c.rf(state[i])
        /** 1 on the frame the clock has started again from 0 (see [Memory.wrap]): add `wrap * HOUR` to a "how long ago" on that frame. */
        val wrap: RFloat get() = with(c) { stored(clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f)) }
        /** For moments shifted with the [BACK] slot (`set(AT, ... - v(BACK))`): add this to a "how long ago"; it covers the two frames until the shift shows. */
        // (one that sleeps works this out after the memory has moved on, with this frame's numbers: there [BACK] is all of it)
        val back: RFloat get() = if (sleeps) v(BACK) else with(c) { stored(max(clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * HOUR, v(BACK))) }
        fun stored(x: RFloat): RFloat = c.rf(x.toFloat())
        val year: RFloat get() = c.rf(RemoteContext.FLOAT_YEAR)
        val dayOfYear: RFloat get() = c.rf(RemoteContext.FLOAT_DAY_OF_YEAR)
        val weekDay: RFloat get() = c.rf(RemoteContext.FLOAT_WEEK_DAY)
        val month: RFloat get() = c.rf(RemoteContext.FLOAT_CALENDAR_MONTH)
        val dayOfMonth: RFloat get() = c.rf(RemoteContext.FLOAT_DAY_OF_MONTH)
        /** Seconds since midnight, whole. */
        val secOfDay: RFloat get() = with(c) {
            stored(floor(rf(RemoteContext.FLOAT_TIME_IN_HR)) * 3600f + (floor(rf(RemoteContext.FLOAT_TIME_IN_MIN)) % 60f) * 60f + floor(rf(RemoteContext.FLOAT_TIME_IN_SEC)) % 60f)
        }
    }

    /**
     * [slots]: how many numbers the widget keeps (beyond the common ones). [update]: sets them,
     * once a frame. [values]: the drawing's [Env]-style inputs, in slot order. [touchAction]: the
     * id the home screen hands back on a tap (with "x;y" in pixels), or null.
     * [busy]: for a widget that stands still between touches: 1 while anything in it moves. Half a second after the last 1 the
     * document goes to sleep: no frames at all until a finger wakes it (a document that only stands still costs the home screen a
     * quarter of a core, 15.12.2026). Nothing in its drawing may then move by the time alone. Its clock is the seconds since the
     * home screen opened it, in a float: coarse after days, so such a widget is sent again each night ([InkDef.daily]).
     */
    /**
     * Debug self-check only (DocSim): what a document does every frame, to be played without the home screen. [state]: the
     * memory's variable ids; [f]: each slot's formula (RPN, as the player gets it); the others: the clock and the finger's
     * scale and origin as the formulas name them.
     */
    class Captured(val state: FloatArray, val f: List<FloatArray?>, val clock: FloatArray, val unit: FloatArray, val originX: FloatArray, val originY: FloatArray)
    @Volatile var capture: ((Captured) -> Unit)? = null

    /** Memory slots (with the common ones) a document may have, and its load (slots × items of all memory formulas). */
    const val MAX_SLOTS = 64
    const val MAX_LOAD = 60_000
    /** Last built document's memory by name: slots, items, load (for the debug self-check's table). */
    val memoryLoad = java.util.concurrent.ConcurrentHashMap<String, IntArray>()

    fun build(
        profile: Profile, w0: Float, h0: Float, name: String, slots: Int, ink: Ink, background: Int,
        touchAction: Int?, update: Memory.() -> Unit, values: Values.() -> Array<RFloat>, cover: Boolean = false, extra: IntArray? = null, fps: Int = 60,
        busy: (Memory.() -> RFloat)? = null,
    ): ByteArray {
        val total = FIRST + slots + if (busy != null) 1 else 0
        val ids = FloatArray(total)
        one(profile, w0, h0, name, total, ink, background, touchAction, update, values, null, ids, cover, extra, fps, busy)
        return one(profile, w0, h0, name, total, ink, background, touchAction, update, values, ids.copyOf(), ids, cover, extra, fps, busy)
    }

    private fun one(
        profile: Profile, w0: Float, h0: Float, name: String, total: Int, ink: Ink, background: Int,
        touchAction: Int?, update: Memory.() -> Unit, values: Values.() -> Array<RFloat>, known: FloatArray?, state: FloatArray, cover: Boolean, extra: IntArray?, fps: Int,
        busy: (Memory.() -> RFloat)?,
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
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val xy = textMerge(touchX, textCreateId(";"), touchY)
            // [extra]: remembered numbers ride along ("x;y;n1;n2..."), e.g. what a swipe has set
            var where = xy
            for (slot in extra ?: IntArray(0)) where = textMerge(where, textCreateId(";"), createTextFromFloat(state[slot], 7, 2, Rc.TextFromFloat.PAD_PRE_NONE))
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
                        // a picture fills the whole widget (a sliver is cut off two sides); a drawing fits inside it
                        val s = if (cover) max(w / w0, h / h0) else min(w / w0, h / h0)
                        val unit = rf(s.toFloat())
                        val originX = rf(((w - s * w0) / 2f).toFloat())
                        val originY = rf(((h - s * h0) / 2f).toFloat())
                        // the hour's clock asks for a frame always, even read by nobody who draws; the player's own does not
                        val clock = if (busy != null) rf(RemoteContext.FLOAT_ANIMATION_TIME) else n7.fidgetwidgets.engine.DocClock.clock(this@RemoteComposeContextAndroid)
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
                        f[EVT_AT] = (v(EVT_AT) + v(EVTC) * (clock - v(EVT_AT)) - v(BACK)).toArray()   // - BACK: stored moments go back with the clock every hour, or taps would be ignored until the clock catches up
                        f[FRESH] = (v(EVTC) * max(v(MOVED), clamp(0f, 1f, (clock - v(EVT_AT) - 0.25f) * 1000f))).toArray()
                        f[WARM] = min(v(WARM) + 1f, 10f).toArray()
                        f[TAP] = (v(FRESH) * clamp(0f, 1f, (clock - v(LAST_TAP_AT) - 0.12f) * 1000f) * (v(TAP) * -1f + 1f) * clamp(0f, 1f, (v(WARM) - 6f) * 1000f)).toArray()
                        f[TAPX] = ((fingerX - originX) / unit).toArray()
                        f[TAPY] = ((fingerY - originY) / unit).toArray()
                        f[LAST_TAP_AT] = (v(LAST_TAP_AT) + v(TAP) * (clock - v(LAST_TAP_AT)) - v(BACK)).toArray()
                        f[T1] = v(TAP).toArray()
                        f[CLK] = clock.toArray()
                        f[BACK] = (clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * (if (busy != null) v(CLK) - clock else rf(HOUR))).toArray()
                        val memo = Memory(this@RemoteComposeContextAndroid, state, clock, f)
                        memo.update()
                        val busyAt = total - 1
                        if (busy != null) f[busyAt] = with(memo) { v(busyAt) + rf(busy().toFloat()) * (clock - v(busyAt)) - v(BACK) }.toArray()
                        if (known != null) capture?.invoke(Captured(state.copyOf(), f.map { it?.copyOf() }, clock.toArray(), unit.toArray(), originX.toArray(), originY.toArray()))
                        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
                        check(long.isEmpty()) { "formulas too long: $long" }
                        // the memory's cost: the player substitutes every slot's formula once per slot per frame (remote-core
                        // ParticlesLoop.paint), so it grows with slots × all the memory's items. Tic-tac-toe at 188 slots
                        // (~530k a frame) took a whole core on the home screen (30.11.2026); keep within [MAX_SLOTS] / [MAX_LOAD].
                        val items = f.sumOf { it?.size ?: 1 }
                        memoryLoad[name] = intArrayOf(total, items, total * items)
                        if (known != null) {
                            android.util.Log.i("InkDoc", "$name: memory $total slots, $items items, load ${total * items / 1000}k")
                            if (n7.fidgetwidgets.ink.Strict.on) check(total <= MAX_SLOTS && total * items <= MAX_LOAD) {
                                "$name: memory too heavy ($total slots, load ${total * items / 1000}k; at most $MAX_SLOTS slots and ${MAX_LOAD / 1000}k): " +
                                    "keep only what must be remembered between frames, work the rest out beside the memory (CLAUDE.md)"
                            }
                        }
                        fun draw() {
                            translate(((w - s * w0) / 2f).toFloat(), ((h - s * h0) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())
                            val vars = Values(this@RemoteComposeContextAndroid, state, clock, sleeps = busy != null).values()
                            val fx = DocFx(this@RemoteComposeContextAndroid, vars)
                            ink.toDoc(this@RemoteComposeContextAndroid, fx)
                            android.util.Log.i("InkDoc", "$name: ${fx.count} drawing formulas")
                        }
                        @Suppress("UNCHECKED_CAST")
                        if (busy == null) particlesLoop(memory, null, f as Array<FloatArray>) { draw() }
                        else {
                            // awake: just begun, touched, or busy a moment ago. Asleep the memory stands, nobody asks for the next
                            // frame, and the last one stays on the screen; the finger has the player paint, and that wakes it
                            // (EVTC: the touch was noticed last frame, its moment is written only in this one)
                            val touched = rf(max(clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f), v(EVTC)).toFloat())
                            val lately = rf(clamp(0f, 1f, (max(v(busyAt) + 0.5f, v(EVT_AT) + 1.5f) - clock) * 1000000f).toFloat())
                            val awake = rf(max(max(touched, lately), clamp(0f, 1f, v(WARM) * -1f + 9.5f)).toFloat())
                            conditionalOperations(androidx.compose.remote.core.operations.ConditionalOperations.TYPE_GT, awake.toFloat(), 0.5f)
                            particlesLoop(memory, null, f as Array<FloatArray>) {}
                            endConditionalOperations()
                            draw()
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
