package n7.fidgetwidgets.pet

import android.graphics.Paint
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.core.operations.ConditionalOperations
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
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.engine.DocClock
import n7.fidgetwidgets.engine.withEncodedImages

/**
 * The 4×2 yard as a Remote Compose document. Every thing in it does something when tapped: the
 * bowl feeds, the yarn plays, the alarm clock rings (and makes the cat jump), the lamp lights up,
 * the bush lets out a butterfly, the cushion is for a nap, the cat's head is for stroking (ten in a
 * row: the easter egg) and its tummy for a paw fight. Left alone it lives by itself: it washes,
 * yawns, snaps at a fly, flicks its tail. When it wants something, a thought bubble says what and a
 * ring pulses round the thing to tap. Every picture is pre-rendered ([YardFrames]).
 */
object YardScene {
    const val W = 520f
    const val H = 260f
    private const val K = W / YardFrames.W
    const val TOUCH_ACTION = 4290

    /** The things, in document units: centre and half size of where a tap uses them. */
    class Zone(val id: Int, val name: String, val cx: Float, val cy: Float, val rx: Float, val ry: Float) {
        fun has(x: Float, y: Float) = kotlin.math.abs(x - cx) < rx && kotlin.math.abs(y - cy) < ry
    }

    val BOWL = Zone(1, "bowl", 318f, 214f, 30f, 26f)
    val YARN = Zone(2, "yarn", 214f, 220f, 28f, 26f)
    val CLOCK = Zone(3, "clock", 119f, 179f, 76f, 38f)
    val LAMP = Zone(4, "lamp", 458f, 112f, 28f, 72f)
    val BUSH = Zone(5, "bush", 94f, 100f, 32f, 42f)
    val CUSHION = Zone(6, "cushion", 413f, 205f, 60f, 26f)
    val HEAD = Zone(7, "head", 260f, 52f, 62f, 50f)
    val BELLY = Zone(8, "belly", 262f, 140f, 50f, 40f)
    val ZONES = listOf(BOWL, YARN, CLOCK, LAMP, BUSH, CUSHION, HEAD, BELLY)

    /** Which thing a tap at ([x], [y]) uses, the same way the document decides (0: none). */
    fun zoneAt(x: Float, y: Float, clock: Boolean): Int = ZONES.firstOrNull { it.has(x, y) && (clock || it != CLOCK) }?.id ?: 0

    const val PET_LEN = 1.6f
    const val EAT_LEN = 1.8f
    const val PLAY_LEN = 1.9f
    const val EGG_LEN = 3.0f
    const val BELLY_LEN = 1.5f
    const val RING_LEN = 1.2f
    const val LAMP_LEN = 8f
    const val FLY_LEN = 2.2f
    const val NAP_LEN = 8f
    const val STARTLE_FPS = 5f
    const val EGG_STROKES = 10
    const val STROKE_GAP = 1.6f
    /** Every this many seconds it does something by itself. */
    const val IDLE_EVERY = 28f

    private const val LAST_X = 0
    private const val LAST_Y = 1
    private const val LAST_EVT = 2
    private const val EVTC = 3
    private const val MOVED = 4
    private const val EVT_AT = 5
    private const val FRESH = 6
    private const val WARM = 7
    private const val TAP = 8
    private const val TAPX = 9
    private const val TAPY = 10
    private const val LAST_TAP_AT = 11
    private const val T1 = 12          // the tap, one, two and three frames later
    private const val T2 = 13
    private const val T3 = 14
    private const val ZIN = 15         // ZIN + id - 1: 1 when the tap is in that zone (one formula each: they are long)
    private const val FIRST = 23       // the zone among the things (not the cat), 0 if none
    private const val ZONE = 24        // the zone tapped: a thing first, else the cat's head or tummy
    private const val PT = 25          // 1 on the frame a stroke lands
    private const val NEAR = 26
    private const val CHAIN = 27
    private const val EGG_AT = 28
    private const val WAS_EGG = 29
    private const val AT = 30          // when each zone was last used: AT + id - 1
    // The clock starts again from 0 every hour (docs/remote-compose-state.md). A frame after it does,
    // every stored moment moves back an hour, so "how long ago" stays right.
    private const val CLK = AT + 8     // last frame's clock
    private const val WRAPH = AT + 9   // an hour's seconds on the frame the clock started again, else 0
    private const val HRS = AT + 10    // what a never used moment holds by now: 0 minus an hour for every such start
    private const val STATE = AT + 11

    private val LENS = floatArrayOf(EAT_LEN, PLAY_LEN, RING_LEN, LAMP_LEN, FLY_LEN, NAP_LEN, PET_LEN, BELLY_LEN)
    private fun at(zone: Zone) = AT + zone.id - 1

    /** [budget]: bytes of pictures the player may hold (see [YardFrames.budget]); pictures shrink to fit. */
    fun document(
        profile: Profile, frames: YardFrames.Set, mood: PetLife.Mood, want: String?, clock: Boolean, haptics: Boolean, budget: Long, homeScreen: Boolean = false,
    ): ByteArray {
        val ids = FloatArray(STATE)
        val p = profile.withEncodedImages()
        build(p, frames, mood, want, clock, haptics, homeScreen, budget, null, ids)
        return build(p, frames, mood, want, clock, haptics, homeScreen, budget, ids.copyOf(), ids)
    }

    private fun build(
        profile: Profile, frames: YardFrames.Set, mood: PetLife.Mood, want: String?, showClock: Boolean, haptics: Boolean, homeScreen: Boolean,
        budget: Long, known: FloatArray?, state: FloatArray,
    ): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, W.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, H.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Yard"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val night = mood == PetLife.Mood.SLEEP
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(STATE) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            val baseImage = frames.base(night, showClock)
            val wanted = if (night) setOf("sleep", "sleeppet")
            else buildSet {
                addAll(listOf("blink", "pet", "eat", "play", "egg", "belly", "tail", "lamp", "butterfly", "nap", "wash", "yawn", "flycatch"))
                if (showClock) add("startle")
                if (want != null) add("want_$want")
            }
            // Only the cut-outs made on this background: the same frames cut on the other one would
            // paint the alarm clock away (or in).
            val inUse = YardFrames.baseName(night, showClock)
            val pieces = frames.pieces.filter { it.base == inUse && (it.name in wanted || (showClock && it.name.startsWith("d"))) }
            // Decoded, the pictures must stay under the phone's budget: if they do not, all shrink alike.
            val bytes = 4L * (baseImage.width.toLong() * baseImage.height + pieces.sumOf { it.image.width.toLong() * it.image.height })
            val scale = if (bytes <= budget) 1f else kotlin.math.sqrt(budget.toDouble() / bytes).toFloat()
            val base = mRemoteWriter.addBitmap(YardFrames.shrink(baseImage, scale))
            val ids = pieces.associate { it.index to mRemoteWriter.addBitmap(YardFrames.shrink(it.image, scale)) }
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val where = textMerge(touchX, textCreateId(";"), touchY)
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        .let { if (haptics && homeScreen) it.onClick(HostAction(TOUCH_ACTION, where)) else it }
                        .background(0xFF141416.toInt())
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / W, h / H)
                        val unit = rf(s.toFloat())
                        val originX = rf(((w - s * W) / 2f).toFloat())
                        val originY = rf(((h - s * H) / 2f).toFloat())
                        val clock = DocClock.clock(writer)
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *fingerX.toArray())
                        val formulas = formulas(state, clock, fingerX, fingerY, unit, originX, originY, night, showClock)
                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, formulas as Array<FloatArray>) {
                            if (haptics) {
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[T3], 0.5f)
                                performHaptic(Rc.Haptic.CLOCK_TICK)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[EGG_AT], state[WAS_EGG])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                            }
                            translate(((w - s * W) / 2f).toFloat(), ((h - s * H) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())
                            // The island hangs in the air: it bobs and tips a little all the time, with dust drifting
                            // behind it and in front of it, so the eye reads depth. Whole turns per hour: the clock
                            // starts again from 0 every hour and the sway must not jump there.
                            fun rate(r: Float): Float = Math.round(r * DocClock.hour / 6.2831855f) * 6.2831855f / DocClock.hour
                            fun mote(seed: Int, speed: Float, radius: Float, color: Int) {
                                val span = W + 24f
                                val along = (clock * kotlin.math.abs(speed) + seed * 97.3f) % span
                                val x = rf((if (speed < 0f) along * -1f + (span - 12f) else along - 12f).toFloat())   // below 0: it drifts the other way
                                val y = rf((sin(clock * rate(0.31f + seed * 0.07f) + seed * 1.9f) * 9f + (H * (0.14f + 0.72f * ((seed * 0.381f) % 1f)))).toFloat())
                                painter.setColor(color).setStyle(Paint.Style.FILL).commit()
                                drawCircle(x.toFloat(), y.toFloat(), radius)
                            }
                            for (i in 0 until 7) mote(i, 2.2f + i * 0.5f, 1.1f + (i % 3) * 0.5f, if (night) 0x33FFE9A8 else 0x26FFFFFF)
                            painter.setColor(0xFFFFFFFF.toInt()).setStyle(Paint.Style.FILL).commit()   // the dust's faint paint must not dim the pictures drawn next
                            save()
                            translate(rf((sin(clock * rate(0.37f)) * 2.2f).toFloat()).toFloat(), rf((sin(clock * rate(0.83f)) * 1.8f).toFloat()).toFloat())
                            rotate(rf((sin(clock * rate(0.51f) + 1f) * 0.55f).toFloat()).toFloat(), W / 2f, H * 0.62f)
                            draw(writer, state, clock, base, pieces.filter { !it.name.startsWith("d") }, pieces.filter { it.name.startsWith("d") }, ids, night, want)
                            restore()
                            for (i in 0 until 5) mote(i + 11, -(5f + i * 1.7f), 1.3f + (i % 2) * 0.7f, if (night) 0x66FFE9A8 else 0x4DFFF6DC)
                            painter.setColor(0xFFFFFFFF.toInt()).setStyle(Paint.Style.FILL).commit()
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    private fun RemoteComposeContextAndroid.formulas(
        state: FloatArray, clock: RFloat, fingerX: RFloat, fingerY: RFloat, unit: RFloat, originX: RFloat, originY: RFloat,
        night: Boolean, showClock: Boolean,
    ): Array<FloatArray?> {
        fun v(i: Int) = rf(state[i])
        val f = arrayOfNulls<FloatArray>(STATE)
        for (i in 0 until STATE) f[i] = v(i).toArray()
        // A new touch: an event somewhere else, or on the same spot a while after the last one.
        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
        f[LAST_X] = fingerX.toArray()
        f[LAST_Y] = fingerY.toArray()
        f[LAST_EVT] = evt.toArray()
        f[EVTC] = clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f).toArray()
        f[MOVED] = clamp(0f, 1f, (abs(fingerX - v(LAST_X)) + abs(fingerY - v(LAST_Y))) * 1000f).toArray()
        f[EVT_AT] = (v(EVT_AT) + v(EVTC) * (clock - v(EVT_AT)) - v(WRAPH)).toArray()
        f[FRESH] = (v(EVTC) * max(v(MOVED), clamp(0f, 1f, (clock - v(EVT_AT) - 0.25f) * 1000f))).toArray()
        f[WARM] = min(v(WARM) + 1f, 10f).toArray()
        f[TAP] = (v(FRESH) * clamp(0f, 1f, (clock - v(LAST_TAP_AT) - 0.3f) * 1000f) * (v(TAP) * -1f + 1f) * clamp(0f, 1f, (v(WARM) - 6f) * 1000f)).toArray()
        f[TAPX] = ((fingerX - originX) / unit).toArray()
        f[TAPY] = ((fingerY - originY) / unit).toArray()
        f[LAST_TAP_AT] = (v(LAST_TAP_AT) + v(TAP) * (clock - v(LAST_TAP_AT)) - v(WRAPH)).toArray()
        // Which zone: one frame after the tap each zone checks the tap's place, then the things win
        // over the cat; the use comes three frames after the tap.
        f[T1] = v(TAP).toArray()
        f[T2] = v(T1).toArray()
        f[T3] = v(T2).toArray()
        for (z in ZONES) {
            val on = if (z == CLOCK && !showClock) rf(0f)
            else clamp(0f, 1f, (abs(v(TAPX) - z.cx) * -1f + z.rx) * 1000f) * clamp(0f, 1f, (abs(v(TAPY) - z.cy) * -1f + z.ry) * 1000f)
            f[ZIN + z.id - 1] = on.toArray()
        }
        var things: RFloat = v(ZIN) * 1f
        for (z in listOf(YARN, CLOCK, LAMP, BUSH, CUSHION)) things = things + v(ZIN + z.id - 1) * z.id.toFloat()
        f[FIRST] = things.toArray()
        f[ZONE] = (v(FIRST) + (v(ZIN + HEAD.id - 1) * HEAD.id.toFloat() + v(ZIN + BELLY.id - 1) * BELLY.id.toFloat()) * clamp(0f, 1f, (v(FIRST) * -1f + 0.5f) * 1000f)).toArray()
        val day = if (night) 0f else 1f
        fun hit(k: Int) = clamp(0f, 1f, abs(v(ZONE) - k.toFloat()) * -1f + 1f)
        for (z in ZONES) {
            val i = at(z)
            val len = LENS[z.id - 1]
            // (asleep, only these three answer; the formula is exactly 32 items long, so no "* day" here)
            val use = if (!night) v(T3) * hit(z.id) else if (z == HEAD || z == BELLY || z == CUSHION) v(T3) * clamp(0f, 1f, v(ZONE) * 1000f) else null
            f[i] = (if (use == null) v(i) - v(WRAPH) else v(i) + use * clamp(0f, 1f, (clock - v(i) - len * 0.6f) * 1000f) * (clock - v(i)) - v(WRAPH)).toArray()
        }
        // Strokes on the head, counted for the egg.
        f[PT] = (v(T3) * hit(HEAD.id) * day).toArray()
        f[NEAR] = clamp(0f, 1f, (clock - v(at(HEAD)) - STROKE_GAP) * -1000f).toArray()
        // the count starts over on the frame after the egg began (told by its moment having just grown, not by the clock)
        f[CHAIN] = ((v(CHAIN) + v(PT) * (v(NEAR) * v(CHAIN) + 1f - v(CHAIN))) * clamp(0f, 1f, (v(EGG_AT) - v(WAS_EGG)) * -1000f + 1f)).toArray()
        f[EGG_AT] = (
            v(EGG_AT) + v(PT) * v(NEAR) * clamp(0f, 1f, (v(CHAIN) - (EGG_STROKES - 1.5f)) * 1000f) *
                clamp(0f, 1f, (clock - v(EGG_AT) - 6f) * 1000f) * (clock - v(EGG_AT)) - v(WRAPH)
            ).toArray()
        f[WAS_EGG] = v(EGG_AT).toArray()
        f[CLK] = clock.toArray()
        f[WRAPH] = (clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * DocClock.hour).toArray()
        f[HRS] = (v(HRS) - v(WRAPH)).toArray()
        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
        check(long.isEmpty()) { "formulas too long: $long" }
        return f
    }

    private fun draw(
        c: RemoteComposeContextAndroid, state: FloatArray, clock: RFloat, base: Int, pieces: List<YardFrames.Piece>, digits: List<YardFrames.Piece>,
        ids: Map<Int, Int>, night: Boolean, want: String?,
    ) = with(c) {
        fun stored(x: RFloat) = rf(x.toFloat())
        // The clock has just started its hour again and the stored moments have not moved back yet
        // (the frame it happens on, and the one after): the hour to add to "how long ago".
        val back = stored(clamp(0f, 1f, (rf(state[CLK]) - clock - 1f) * 1000f) * DocClock.hour + rf(state[WRAPH]))
        /** 1 while the moment in [slot] has never been set. */
        fun never(slot: Int): RFloat = stored(clamp(0f, 1f, abs(rf(state[slot]) - rf(state[HRS])) * -1000f + 1f))
        fun window(slot: Int, len: Float): RFloat {
            val t = stored(clock - rf(state[slot]) + back)
            return stored(clamp(0f, 1f, t * 1000f) * clamp(0f, 1f, (t * -1f + len) * 1000f) * (never(slot) * -1f + 1f))
        }
        fun hit(k: Float, v: RFloat): RFloat = stored(clamp(0f, 1f, abs(v - k) * -1f + 1f))
        drawBitmap(base, 0f, 0f, W, H, "")

        val weights = HashMap<Int, RFloat>()
        fun add(frame: Int, w: RFloat) { weights[frame] = weights[frame]?.let { stored(it + w) } ?: w }
        fun framesOf(name: String) = pieces.filter { it.name == name }.map { it.frame }.distinct().sorted()
        /** A clip that started at [start], shown while [gate] is 1. */
        fun clip(name: String, start: RFloat, fps: Float, gate: RFloat, loop: Boolean) {
            val list = framesOf(name)
            if (list.isEmpty()) return
            val t = stored(clock - start)
            val idx = if (loop) stored(floor(t * fps) % list.size.toFloat()) else stored(min(floor(t * fps), (list.size - 1).toFloat()))
            list.forEachIndexed { k, fr -> add(fr, stored(gate * hit(k.toFloat(), idx))) }
        }
        fun startOf(z: Zone) = stored(rf(state[at(z)]) - back)
        val wantZone = when (want) { "fish" -> BOWL; "yarn" -> YARN; "heart" -> HEAD; "pillow" -> CUSHION; else -> null }

        if (night) {
            val pet = stored(max(max(window(at(HEAD), PET_LEN), window(at(BELLY), PET_LEN)), window(at(CUSHION), PET_LEN)))
            val last = stored(max(max(startOf(HEAD), startOf(BELLY)), startOf(CUSHION)))
            clip("sleeppet", last, 3f, pet, true)
            clip("sleep", rf(0f), 2f, stored(pet * -1f + 1f), true)
        } else {
            // Who wins: the egg, then whatever the finger did, then what it does by itself.
            val egg = window(EGG_AT, EGG_LEN)
            var free = stored(egg * -1f + 1f)
            clip("egg", stored(rf(state[EGG_AT]) - back), 3.5f, egg, false)
            fun react(name: String, z: Zone, fps: Float, loop: Boolean) {
                val on = stored(window(at(z), LENS[z.id - 1]) * free)
                clip(name, startOf(z), fps, on, loop)
                free = stored(free * (on * -1f + 1f))
            }
            react("play", YARN, 5f, false)
            react("eat", BOWL, 4f, false)
            react("belly", BELLY, 5f, true)
            react("pet", HEAD, 6f, true)
            react("startle", CLOCK, STARTLE_FPS, false)
            react("butterfly", BUSH, 5f, false)
            react("nap", CUSHION, 1.5f, true)
            // By itself, every IDLE_EVERY seconds: washing, yawning, a fly, a flick of the tail.
            val phase = stored(clock % IDLE_EVERY)
            val which = stored(floor(clock / IDLE_EVERY) % 4f)
            val idle = listOf(Triple("wash", 4f, 2f), Triple("yawn", 4f, 1.2f), Triple("flycatch", 6f, 1.1f), Triple("tail", 6f, 1.4f))
            idle.forEachIndexed { k, (name, fps, len) ->
                val on = stored(free * hit(k.toFloat(), which) * clamp(0f, 1f, (phase * -1f + len) * 1000f))
                clip(name, stored(clock - phase), fps, on, true)
            }
            val rest = stored(free * clamp(0f, 1f, (phase - 2f) * 1000f))
            // What it wants: the thought bubble until that thing is used.
            if (wantZone != null) {
                val stillWants = never(at(wantZone))
                framesOf("want_$want").firstOrNull()?.let { add(it, stored(rest * stillWants)) }
            }
            framesOf("blink").firstOrNull()?.let { add(it, stored(rest * clamp(0f, 1f, (sin(clock * 1.7f) - 0.97f) * 1000f))) }
            // The lamp, lit for a while after a tap (drawn first, under the cat's pictures).
            framesOf("lamp").firstOrNull()?.let { add(it, window(at(LAMP), LAMP_LEN)) }
        }
        val order = pieces.sortedBy { if (it.name == "lamp") 0 else 1 }
        for (p in order) {
            val wgt = weights[p.frame] ?: continue
            val id = ids[p.index] ?: continue
            save()
            scale(wgt.toFloat(), wgt.toFloat(), (p.x + p.w / 2f) * K, (p.y + p.h / 2f) * K)
            drawBitmap(id, p.x * K, p.y * K, (p.x + p.w) * K, (p.y + p.h) * K, "")
            restore()
        }
        // A ring pulsing round the thing it wants, until it is used.
        if (!night && wantZone != null) {
            val stillWants = never(at(wantZone))
            val pulse = stored((sin(clock * 4f) * 0.06f + 1f) * stillWants)
            save()
            scale(pulse.toFloat(), pulse.toFloat(), wantZone.cx, wantZone.cy)
            painter.setColor(0xCCFFE680.toInt()).setStyle(Paint.Style.STROKE).setStrokeWidth(2.5f).commit()
            drawOval(wantZone.cx - wantZone.rx, wantZone.cy - wantZone.ry * 0.8f, wantZone.cx + wantZone.rx, wantZone.cy + wantZone.ry * 0.8f)
            restore()
            painter.setStyle(Paint.Style.FILL).commit()
        }
        // The alarm clock's digits: one picture per digit and place; the one for the time now is shown.
        if (digits.isNotEmpty()) {
            val hours = stored(floor(rf(RemoteContext.FLOAT_TIME_IN_HR)))
            val minutes = stored(floor(rf(RemoteContext.FLOAT_TIME_IN_MIN)) % 60f)
            val values = arrayOf(stored(floor(hours / 10f)), stored(hours % 10f), stored(floor(minutes / 10f)), stored(minutes % 10f))
            // While the clock rings it jumps about, and the digits jump with it (the same shift the
            // ringing frames were drawn with, see YardFrames.SHAKE).
            save()
            if (!night) {
                val ring = window(at(CLOCK), RING_LEN)
                val k = stored(min(floor((clock - startOf(CLOCK)) * STARTLE_FPS), (YardFrames.SHAKE.size - 1).toFloat()))
                var dx: RFloat = rf(0f)
                var dy: RFloat = rf(0f)
                YardFrames.SHAKE.forEachIndexed { i, s ->
                    if (s != 0) {
                        val (sx, sy) = YardFrames.shift(s)
                        dx = stored(dx + hit(i.toFloat(), k) * (sx * K))
                        dy = stored(dy + hit(i.toFloat(), k) * (sy * K))
                    }
                }
                translate(stored(dx * ring).toFloat(), stored(dy * ring).toFloat())
            }
            val still = rf(1f)
            val digitWeight = HashMap<Int, RFloat>()
            for (p in digits) {
                val slot = p.name[1].digitToInt()
                val wgt = digitWeight.getOrPut(p.frame) { stored(hit(p.name[2].digitToInt().toFloat(), values[slot]) * still) }
                val id = ids[p.index] ?: continue
                save()
                scale(wgt.toFloat(), wgt.toFloat(), (p.x + p.w / 2f) * K, (p.y + p.h / 2f) * K)
                drawBitmap(id, p.x * K, p.y * K, (p.x + p.w) * K, (p.y + p.h) * K, "")
                restore()
            }
            restore()
        }
    }
}
