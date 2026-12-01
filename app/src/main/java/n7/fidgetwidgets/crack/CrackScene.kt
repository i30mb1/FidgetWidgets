package n7.fidgetwidgets.crack

import android.graphics.Paint
import android.graphics.Path
import androidx.compose.remote.core.operations.ConditionalOperations
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.crack.CrackGeo.C
import n7.fidgetwidgets.crack.CrackGeo.Crack
import n7.fidgetwidgets.crack.CrackGeo.SIZE
import n7.fidgetwidgets.crack.CrackModel.Companion.FALL_DELAY
import n7.fidgetwidgets.crack.CrackModel.Companion.FALL_LEN
import n7.fidgetwidgets.crack.CrackModel.Companion.GLASS_EGG
import n7.fidgetwidgets.crack.CrackModel.Companion.ICE_DELAY
import n7.fidgetwidgets.crack.CrackModel.Companion.PLATE_EGG
import n7.fidgetwidgets.crack.CrackModel.Companion.PLATE_WAIT
import n7.fidgetwidgets.engine.DocClock

/**
 * "Трещины" as a Remote Compose document: the launcher keeps every hit in the document's memory
 * (see docs/remote-compose-state.md) and draws the cracks, the break and the easter eggs with
 * no help from the app. Three materials, one document each: glass, ice and a kintsugi plate.
 * The rules are the same as [CrackModel]'s.
 */
object CrackScene {
    val MATERIALS = listOf("Стекло", "Лёд", "Кинцуги")

    /** Id of the action the document fires on a tap; the widget maps it to the app's haptics. */
    const val TOUCH_ACTION = 4260

    // ---- the remembered numbers
    private const val LAST_X = 0
    private const val LAST_Y = 1
    private const val FRESH = 2       // 1 on the frame after the finger landed or moved
    private const val TAP = 3         // 1 on the frame a new tap is taken (not too soon after the last)
    private const val TAPX = 4        // where, in card units
    private const val TAPY = 5
    private const val LAST_TAP_AT = 6
    private const val HIT = 7         // 1 on the frame a tap cracks the sheet (it was not busy)
    private const val HX = 8
    private const val HY = 9
    private const val NEAR = 10       // 1 when the tap is within a finger's width of the last one
    private const val LTX = 11
    private const val LTY = 12
    private const val N = 13          // hits so far
    private const val SAME = 14       // hits in a row on the same spot
    private const val PHASE_AT = 15   // glass: the eighth hit (falls apart FALL_DELAY later); ice: the sixth
    private const val PX = 16
    private const val PY = 17
    private const val LOCK = 18       // 1 while it breaks, lies open or plays an easter egg
    private const val WAS_LOCK = 19
    private const val EGG_AT = 20
    private const val EX = 21
    private const val EY = 22
    private const val OPEN_END = 23   // ice: when the water is frozen over again
    private const val FISH_AT = 24
    private const val FX = 25
    private const val FY = 26
    private const val FISHT = 27      // 1 on the frame a tap on open water sends up the carp
    private const val EGG_BUSY = 28   // glass: 1 while the easter egg plays (half of LOCK, which is too long a formula)
    private const val LAST_EVT = 29   // the touch event time last frame
    private const val EVTC = 30       // 1 on the frame a touch event arrived
    private const val MOVED = 31      // 1 when the finger is somewhere else than last frame
    private const val EVT_AT = 32     // when the last touch event arrived
    private const val WARM = 33       // frames since the document started, up to 10: the first touch values are stale
    private const val OPEN_NOW = 34   // ice: 1 while the water is open and not yet freezing over
    private const val CLK = 35        // the clock last frame
    private const val NOW = 36        // the same, counted the way the stored moments are (see "the hour's turn" in formulas)
    private const val BACK = 37       // an hour on the frame after the clock started again from 0, else 0
    private const val SLOTS = 38      // per hit: x, y, when
    private const val STATE = SLOTS + 3 * CrackModel.MAX

    private const val BUCKETS = 10    // the gold of a vein shows up in this many steps along it

    /**
     * Glitch's visit and the cracks kept from before need a few numbers more: they live in slots the material leaves
     * unused (no new slots: every slot costs the launcher ~slots², CLAUDE.md). [g0]: the clock on the visit's first frame;
     * [outK]: how much earlier than planned a tap called him out; [near]: the finger is near him while he peeks;
     * [peek]: he peeks (not out yet); [first]: 1 on the frame the kept cracks and the visit's start are put in.
     */
    class GuestSlots(val g0: Int, val outK: Int, val near: Int, val peek: Int, val first: Int)
    fun guestSlots(material: Int) = when (material) {
        CrackModel.GLASS -> GuestSlots(OPEN_END, FISH_AT, FX, FY, OPEN_NOW)
        CrackModel.ICE -> GuestSlots(EGG_AT, EX, EY, EGG_BUSY, SAME)
        else -> GuestSlots(PHASE_AT, PX, PY, EX, SAME)
    }
    /** Slot of the hit count and of hit [k]'s x (y and when follow), for the self-checks. */
    const val SLOT_N = N
    fun hitSlot(k: Int) = SLOTS + 3 * k
    const val SLOT_WARM = WARM
    const val SLOT_PHASE_AT = PHASE_AT
    const val SLOT_EGG_AT = EGG_AT

    /**
     * What a new document starts with (a document starts its memory from nothing): the cracks kept from before ([hits]:
     * x, y, oldest first, at most one less than breaks the sheet; they come back long grown) and Glitch's visit.
     */
    class Start(val hits: List<FloatArray> = emptyList(), val guest: Guest? = null)
    /** Glitch is visiting: the crack he sews, [at] seconds into the visit when the document is made, [outAt] if a tap already called him out. */
    class Guest(val spot: CrackGuest.Spot, val at: Float, val outAt: Float?)

    fun document(profile: Profile, material: Int, haptics: Boolean, homeScreen: Boolean = false, start: Start = Start()): ByteArray {
        // Built twice: the first pass finds the ids of the remembered numbers, the second gives
        // each one itself as its starting value, which is what keeps it between frames.
        val ids = FloatArray(STATE)
        build(profile, material, haptics, homeScreen, start, null, ids)
        return build(profile, material, haptics, homeScreen, start, ids.copyOf(), ids)
    }

    /** The memory's formulas alone, for the unit tests (no drawing, so no Android): ids of the slots, formulas, the clock's id. */
    internal class Memory(val state: FloatArray, val f: Array<FloatArray?>, val clock: FloatArray)
    internal fun memory(profile: Profile, material: Int, start: Start = Start()): Memory {
        var out: Memory? = null
        val state = FloatArray(STATE)
        RemoteComposeContextAndroid(profile, RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt())) {
            createParticles(state, Array(STATE) { floatArrayOf(0f) }, 1)
            val clock = DocClock.clock(this)
            out = Memory(state.copyOf(), formulas(state, material, clock, rf(Rc.Touch.POSITION_X), rf(Rc.Touch.POSITION_Y), rf(1f), rf(0f), rf(0f), start), clock.toArray())
        }
        return out!!
    }

    private fun linesPath(c: Crack, dx: Float = 0f, dy: Float = 0f, pick: (CrackGeo.Seg) -> Boolean = { true }) = Path().apply {
        for (s in c.segs) if (pick(s)) { moveTo(s.ax + dx, s.ay + dy); lineTo(s.bx + dx, s.by + dy) }
    }

    private fun dotsPath(dots: List<FloatArray>, k: Float = 1f) = Path().apply { for (d in dots) addCircle(d[0], d[1], d[2] * k, Path.Direction.CW) }

    private fun facetsPath(c: Crack, blue: Boolean) = Path().apply {
        for (f in c.facets) if (f.blue == blue) { moveTo(f.pts[0], f.pts[1]); lineTo(f.pts[2], f.pts[3]); lineTo(f.pts[4], f.pts[5]); close() }
    }

    private fun circlePath(x: Float, y: Float, r: Float) = Path().apply { addCircle(x, y, r, Path.Direction.CW) }

    /** The sheen band that runs over new glass, and the light band over the plate in its egg. */
    private fun band(w: Float, len: Float) = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w - len, SIZE); lineTo(-len, SIZE); close() }

    private fun build(profile: Profile, material: Int, haptics: Boolean, homeScreen: Boolean, start: Start, known: FloatArray?, state: FloatArray): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Cracks"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val bg = when (material) {
            CrackModel.GLASS -> 0xFF17181D.toInt()
            CrackModel.ICE -> 0xFF123A55.toInt()
            else -> 0xFF141416.toInt()
        }
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(STATE) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            val paths = Paths(writer, material)
            val guestIds = start.guest?.let { CrackGuestDoc.Ids(writer, material, it.spot) }
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val where = textMerge(touchX, textCreateId(";"), touchY)
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        // The launcher drops the document's haptics: it tells the app where the finger
                        // was, and the app clicks (see TapHapticService). Before the background, so the
                        // background paints over the click's ripple. Always on the home screen: the app also
                        // keeps its copy of the cracks and counts the taps for Glitch's visits (Visits.touch).
                        .let { if (homeScreen) it.onClick(HostAction(TOUCH_ACTION, where)) else it }
                        .background(bg)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / SIZE, h / SIZE)
                        val unit = rf(s.toFloat())
                        val originX = rf(((w - s * SIZE) / 2f).toFloat())
                        val originY = rf(((h - s * SIZE) / 2f).toFloat())
                        val clock = DocClock.clock(writer)
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        // The launcher only sends touches to documents that have a touch value.
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *fingerX.toArray())

                        val formulas = formulas(state, material, clock, fingerX, fingerY, unit, originX, originY, start)
                        // the debug self-check plays the memory (DocSim)
                        if (known != null) n7.fidgetwidgets.ink.InkDoc.capture?.invoke(
                            n7.fidgetwidgets.ink.InkDoc.Captured(state.copyOf(), formulas.toList(), clock.toArray(), unit.toArray(), originX.toArray(), originY.toArray()),
                        )
                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, formulas as Array<FloatArray>) {
                            if (haptics) {
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[HIT], 0.5f)
                                performHaptic(if (material == CrackModel.ICE) Rc.Haptic.CLOCK_TICK else Rc.Haptic.CONTEXT_CLICK)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[LOCK], state[WAS_LOCK])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[FISHT], 0.5f)
                                performHaptic(Rc.Haptic.KEYBOARD_TAP)
                                endConditionalOperations()
                            }
                            translate(((w - s * SIZE) / 2f).toFloat(), ((h - s * SIZE) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())
                            // The clock as the stored moments count it: an hour more on the frames around the hour's turn.
                            val now2 = rf((clock + max(clamp(0f, 1f, (rf(state[CLK]) - clock - 1f) * 1000f) * DocClock.hour, rf(state[BACK]))).toFloat())
                            when (material) {
                                CrackModel.GLASS -> drawGlass(writer, state, paths, now2)
                                CrackModel.ICE -> drawIce(writer, state, paths, now2)
                                else -> drawPlate(writer, state, paths, now2)
                            }
                            start.guest?.let { g ->
                                val broken = when (material) {
                                    CrackModel.GLASS -> max(rf(state[PHASE_AT]), rf(state[EGG_AT]))
                                    CrackModel.ICE -> rf(state[PHASE_AT])
                                    else -> rf(state[EGG_AT])
                                }
                                CrackGuestDoc.draw(writer, state, guestSlots(material), material, g, guestIds!!, now2, rf(broken.toFloat()), rf(state[WARM]))
                            }
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    /** Every number's formula for the next frame; each sees only last frame's numbers. */
    private fun RemoteComposeContextAndroid.formulas(
        state: FloatArray, material: Int, clock: RFloat, fingerX: RFloat, fingerY: RFloat, unit: RFloat, originX: RFloat, originY: RFloat, start: Start,
    ): Array<FloatArray?> {
        fun v(i: Int) = rf(state[i])
        val f = arrayOfNulls<FloatArray>(STATE)
        for (i in 0 until STATE) f[i] = v(i).toArray()

        // The hour's turn: the clock starts again from 0 every hour (engine/DocClock). The memory
        // measures time by NOW, last frame's clock; on the frame after the jump NOW is still counted
        // the old way (plus an hour) and BACK is an hour, and every stored moment moves back by BACK
        // on that frame, so "how long ago" never goes below 0. A moment that was never set starts
        // at 0 and moves back too: it only gets longer ago.
        f[CLK] = clock.toArray()
        val jumped = clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f)
        f[NOW] = (clock + jumped * DocClock.hour).toArray()
        f[BACK] = (jumped * DocClock.hour).toArray()
        val now = v(NOW)
        val back = v(BACK)

        // A tap: the finger landed or moved, not too soon after the last tap, and not twice in a row.
        f[LAST_X] = fingerX.toArray()
        f[LAST_Y] = fingerY.toArray()
        // A new tap: a touch event that is somewhere else, or (a tap on the same spot) comes a while
        // after the last event. The lift of a quick tap is neither, so it does not crack again.
        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
        f[LAST_EVT] = evt.toArray()
        f[EVTC] = clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f).toArray()
        f[MOVED] = clamp(0f, 1f, (abs(fingerX - v(LAST_X)) + abs(fingerY - v(LAST_Y))) * 1000f).toArray()
        f[EVT_AT] = (v(EVT_AT) + v(EVTC) * (now - v(EVT_AT)) - back).toArray()
        f[FRESH] = (v(EVTC) * max(v(MOVED), clamp(0f, 1f, (now - v(EVT_AT) - 0.25f) * 1000f))).toArray()
        f[WARM] = min(v(WARM) + 1f, 10f).toArray()
        f[TAP] = (
            v(FRESH) * clamp(0f, 1f, (now - v(LAST_TAP_AT) - CrackModel.GAP) * 1000f) * (v(TAP) * -1f + 1f) * clamp(0f, 1f, (v(WARM) - 6f) * 1000f)
            ).toArray()
        f[TAPX] = ((fingerX - originX) / unit).toArray()
        f[TAPY] = ((fingerY - originY) / unit).toArray()
        f[LAST_TAP_AT] = (v(LAST_TAP_AT) + v(TAP) * (now - v(LAST_TAP_AT)) - back).toArray()

        // Glitch's visit (CrackGuest): when it began, whether he peeks, whether a tap near him calls him out.
        val gs = guestSlots(material)
        val guest = start.guest
        val seeds = start.hits.take(CrackModel.MAX)
        // 1 on the second frame only (WARM is 0 on the first): the kept cracks and the visit's start are put in then,
        // into slots that are still 0 (no tap is taken before WARM 6). Every item here costs the launcher on every slot.
        if (guest != null || seeds.isNotEmpty()) f[gs.first] = clamp(0f, 1f, (v(WARM) * -1f + 0.5f) * 1000f).toArray()
        val first = v(gs.first)
        if (guest != null) {
            val out = CrackGuest.out(guest.outAt)
            f[gs.g0] = (v(gs.g0) + first * clock - back).toArray()
            val gt = now - v(gs.g0) + guest.at
            // (a break or an egg ends the visit: the app sends him home once it is over, with a new document; until then
            // the sheet is busy and takes no taps anyway, so "he peeks" needs no "and nothing broke")
            f[gs.peek] = clamp(0f, 1f, (v(gs.g0) - v(gs.outK) - now + (out - guest.at)) * 1000f).toArray()
            val cx = (fingerX - originX) / unit
            val cy = (fingerY - originY) / unit
            f[gs.near] = (clamp(0f, 1f, (max(abs(cx - guest.spot.x), abs(cy - guest.spot.y)) * -1f + CrackGuest.NEAR) * 1000f) * v(gs.peek)).toArray()
            // out = [out] - outK: a tap near him while he peeks brings it forward to the tap (not before his eyes are there)
            f[gs.outK] = (v(gs.outK) + v(TAP) * v(gs.near) * (max(gt, CrackGuest.PEEK0) * -1f + out - v(gs.outK))).toArray()
        }

        // It cracks when the sheet is not busy (and, for the plate, the tap is on the plate); a tap that calls Glitch out does not.
        val busy = if (guest != null) max(v(LOCK), v(gs.near)) else v(LOCK)
        val accept = if (material == CrackModel.PLATE) {
            val dx = v(TAPX) - C
            val dy = v(TAPY) - C
            // (busy pushes the one clamp far below 0: the formula has no room for a factor of its own)
            v(TAP) * clamp(0f, 1f, (dx * dx * -1f - dy * dy + CrackModel.PLATE_R * CrackModel.PLATE_R) * 1000f - busy * 1e9f)
        } else v(TAP) * (busy * -1f + 1f)
        f[HIT] = accept.toArray()
        f[HX] = v(TAPX).toArray()
        f[HY] = v(TAPY).toArray()
        f[NEAR] = clamp(0f, 1f, (max(abs(v(TAPX) - v(LTX)), abs(v(TAPY) - v(LTY))) * -1f + 22f) * 1000f).toArray()
        f[LTX] = (v(LTX) + v(HIT) * (v(HX) - v(LTX))).toArray()
        f[LTY] = (v(LTY) + v(HIT) * (v(HY) - v(LTY))).toArray()

        // The hits, one memory slot each; all forgotten when a break or an egg is over.
        val hit = v(HIT)
        val n = v(N)
        val reset = clamp(0f, 1f, (v(WAS_LOCK) - v(LOCK)) * 1000f)
        f[N] = if (seeds.isEmpty()) ((n + hit) * (reset * -1f + 1f)).toArray()
        else ((n + hit) * (reset * -1f + 1f) + first * seeds.size.toFloat()).toArray()
        for (k in 0 until CrackModel.MAX) {
            val at = SLOTS + 3 * k
            val mine = clamp(0f, 1f, hit - abs(n - k.toFloat()))   // 1 for the slot the hit goes to (n is a whole number)
            val seed = seeds.getOrNull(k)
            if (seed == null) {
                f[at] = (v(at) + mine * (v(HX) - v(at))).toArray()
                f[at + 1] = (v(at + 1) + mine * (v(HY) - v(at + 1))).toArray()
            } else {
                // a crack kept from before: put back on the second frame; its "when" stays 0, long ago (grown, gold run)
                f[at] = (v(at) + mine * (v(HX) - v(at)) + first * seed[0]).toArray()
                f[at + 1] = (v(at + 1) + mine * (v(HY) - v(at + 1)) + first * seed[1]).toArray()
            }
            f[at + 2] = (v(at + 2) + mine * (now - v(at + 2)) - back).toArray()
        }
        f[WAS_LOCK] = v(LOCK).toArray()
        val sameOk = clamp(0f, 1f, (v(SAME) - 3.5f) * 1000f)
        when (material) {
            CrackModel.GLASS -> {
                // Five in one spot punches through (the easter egg); the eighth hit breaks it.
                f[SAME] = ((v(SAME) + hit * (v(NEAR) * v(SAME) - v(SAME) + 1f)) * (reset * -1f + 1f)).toArray()
                val egg = hit * v(NEAR) * sameOk * clamp(0f, 1f, (now - v(EGG_AT) - 6f) * 1000f)
                f[EGG_AT] = (v(EGG_AT) + egg * (now - v(EGG_AT)) - back).toArray()
                f[EX] = (v(EX) + egg * (v(HX) - v(EX))).toArray()
                f[EY] = (v(EY) + egg * (v(HY) - v(EY))).toArray()
                // ("...and not the punch" sits inside the one clamp: the formula has no room for a second.)
                val fall = hit * clamp(0f, 1f, (n - (CrackModel.GLASS_HITS - 1.5f) - v(NEAR) * sameOk * 100f) * 1000f)
                f[PHASE_AT] = (v(PHASE_AT) + fall * (now - v(PHASE_AT)) - back).toArray()
                f[PX] = (v(PX) + fall * (v(HX) - v(PX))).toArray()
                f[PY] = (v(PY) + fall * (v(HY) - v(PY))).toArray()
                f[EGG_BUSY] = (clamp(0f, 1f, (v(EGG_AT) + GLASS_EGG - now) * 1000f) * clamp(0f, 1f, abs(v(EGG_AT)) * 1000f)).toArray()
                f[LOCK] = max(
                    clamp(0f, 1f, (v(PHASE_AT) + (FALL_DELAY + FALL_LEN) - now) * 1000f) * clamp(0f, 1f, abs(v(PHASE_AT)) * 1000f),
                    v(EGG_BUSY),
                ).toArray()
            }
            CrackModel.ICE -> {
                // The sixth hit breaks it; a tap on the open water sends up the carp.
                val brk = hit * clamp(0f, 1f, (n - (CrackModel.ICE_HITS - 1.5f)) * 1000f)
                f[PHASE_AT] = (v(PHASE_AT) + brk * (now - v(PHASE_AT)) - back).toArray()
                f[PX] = (v(PX) + brk * (v(HX) - v(PX))).toArray()
                f[PY] = (v(PY) + brk * (v(HY) - v(PY))).toArray()
                f[OPEN_END] = (max(
                    v(OPEN_END) + brk * (now + (ICE_DELAY + CrackModel.ICE_OPEN) - v(OPEN_END)),
                    v(FISHT) * (now + CrackModel.FISH_EXTEND),
                ) - back).toArray()
                f[LOCK] = (clamp(0f, 1f, (v(OPEN_END) - now) * 1000f) * clamp(0f, 1f, abs(v(PHASE_AT)) * 1000f)).toArray()
                f[OPEN_NOW] = (
                    clamp(0f, 1f, (now - v(PHASE_AT) - ICE_DELAY) * 1000f) * v(LOCK) * clamp(0f, 1f, (v(OPEN_END) - CrackModel.REFREEZE - now) * 1000f)
                    ).toArray()
                f[FISHT] = (v(TAP) * v(OPEN_NOW) * clamp(0f, 1f, (now - v(FISH_AT) - CrackModel.FISH_COOLDOWN) * 1000f)).toArray()
                f[FISH_AT] = (v(FISH_AT) + v(FISHT) * (now - v(FISH_AT)) - back).toArray()
                f[FX] = (v(FX) + v(FISHT) * (v(HX) - v(FX))).toArray()
                f[FY] = (v(FY) + v(FISHT) * (v(HY) - v(FY))).toArray()
            }
            else -> {
                // The eighth vein: once its gold has run, the plate flips.
                val egg = hit * clamp(0f, 1f, (n - (CrackModel.PLATE_HITS - 1.5f)) * 1000f)
                f[EGG_AT] = (v(EGG_AT) + egg * (now + PLATE_WAIT - v(EGG_AT)) - back).toArray()
                f[LOCK] = (clamp(0f, 1f, (v(EGG_AT) + PLATE_EGG - now) * 1000f) * clamp(0f, 1f, abs(v(EGG_AT)) * 1000f)).toArray()
            }
        }
        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
        check(long.isEmpty()) { "formulas too long: $long" }
        return f
    }

    /** The path data of one material, written into the document once. */
    private class Paths(c: RemoteComposeContextAndroid, material: Int) {
        private fun add(c: RemoteComposeContextAndroid, p: Path) = c.mRemoteWriter.addPathData(p)
        val crack = ArrayList<IntArray>()
        val shards = ArrayList<Int>()
        val gold = ArrayList<Array<IntArray>>()
        var band = 0
        var light = 0
        var frost = 0
        var air = 0
        var edge = 0
        var edgeDots = 0
        var plate = 0
        var ornament = 0
        var fishBody = 0
        var fishTail = 0
        var fishFin = 0

        init {
            when (material) {
                CrackModel.GLASS -> {
                    for (web in CrackGeo.glassWebs) crack += intArrayOf(
                        add(c, facetsPath(web, false)), add(c, facetsPath(web, true)),
                        add(c, linesPath(web, 0.9f, 1.1f)),
                        add(c, linesPath(web) { !it.main }), add(c, linesPath(web) { it.main }),
                        add(c, linesPath(web, -0.3f, -0.3f) { it.main && it.d1 < 7f }),
                        add(c, dotsPath(web.dust)),
                    )
                    for (s in CrackGeo.glassShards) shards += add(c, s.path())
                    band = add(c, band(34f, 260f))
                    light = add(c, Path().apply { moveTo(0f, 0f); lineTo(120f, 0f); lineTo(0f, 150f); close() })
                }
                CrackModel.ICE -> {
                    for (ice in CrackGeo.iceCracks) crack += intArrayOf(
                        add(c, Path().apply { addCircle(0f, 0f, 3.5f, Path.Direction.CW); addPath(dotsPath(ice.dust)) }),
                        add(c, linesPath(ice, 1f, 1.4f) { it.main }),
                        add(c, linesPath(ice) { it.main }),
                        add(c, linesPath(ice) { !it.main }),
                    )
                    for (s in CrackGeo.iceFloes) shards += add(c, s.path())
                    light = add(c, Path().apply { moveTo(0f, 0f); lineTo(190f, 0f); lineTo(0f, 170f); close() })
                    frost = add(c, dotsPath(CrackGeo.frost))
                    air = add(c, dotsPath(CrackGeo.airBubbles))
                    val e = CrackGeo.iceEdge
                    edge = add(c, Path().apply {
                        moveTo(C + e[0], C + e[1])
                        for (i in 1 until e.size / 2) lineTo(C + e[2 * i], C + e[2 * i + 1])
                        close()
                    })
                    edgeDots = add(c, Path().apply { for (i in 0 until e.size / 2 step 2) addCircle(C + e[2 * i], C + e[2 * i + 1], 0.008f, Path.Direction.CW) })
                    fishBody = add(c, CrackGeo.fishBody())
                    fishTail = add(c, CrackGeo.fishTail())
                    fishFin = add(c, CrackGeo.fishFin())
                }
                else -> {
                    for (vein in CrackGeo.plateVeins) {
                        crack += intArrayOf(add(c, linesPath(vein)))
                        val step = vein.maxD / BUCKETS
                        gold += Array(BUCKETS) { b ->
                            val inB: (CrackGeo.Seg) -> Boolean = { it.d0 >= b * step && it.d0 < (b + 1) * step }
                            intArrayOf(add(c, linesPath(vein, 0.5f, 0.7f, inB)), add(c, linesPath(vein, pick = inB)), add(c, linesPath(vein, -0.5f, -0.6f, inB)))
                        }
                    }
                    plate = add(c, circlePath(C, C, 108f))
                    ornament = add(c, dotsPath(CrackGeo.ornament))
                    band = add(c, band(26f, 160f))
                }
            }
        }
    }

    private fun smooth(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = rf(x.toFloat())
        rf((t * t * (t * -2f + 3f)).toFloat())
    }

    private fun easeOut(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = rf(x.toFloat())
        rf((pow(t * -1f + 1f, 3f) * -1f + 1f).toFloat())
    }

    private fun fill(c: RemoteComposeContextAndroid, color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()
    private fun stroke(c: RemoteComposeContextAndroid, color: Int, width: Float) = c.painter.setColor(color).setStyle(Paint.Style.STROKE).setStrokeWidth(width).commit()

    private fun label(c: RemoteComposeContextAndroid, text: String, color: Int) = with(c) {
        painter.setColor(color).setStyle(Paint.Style.FILL).setTextSize(20f).commit()
        drawTextAnchored(text, 24f, 40f, -1f, 0f, 0)
    }

    // ---------------------------------------------------------------- glass

    private fun drawGlass(c: RemoteComposeContextAndroid, state: FloatArray, p: Paths, clock: RFloat) = with(c) {
        fill(c, 0x0CFFFFFF)
        drawPath(p.light)
        label(c, "СТЕКЛО", 0xFF8A8A93.toInt())

        val n = rf(state[N])
        val phaseAt = rf(state[PHASE_AT])
        val ft = rf((clock - phaseAt - FALL_DELAY).toFloat())
        val falling = rf((clamp(0f, 1f, ft * 1000f) * clamp(0f, 1f, (ft * -1f + FALL_LEN) * 1000f) * clamp(0f, 1f, abs(phaseAt) * 1000f)).toFloat())
        val eggAt = rf(state[EGG_AT])
        val et = rf((clock - eggAt).toFloat())
        val eggOn = rf((clamp(0f, 1f, et * 1000f) * clamp(0f, 1f, (et * -1f + GLASS_EGG) * 1000f) * clamp(0f, 1f, abs(eggAt) * 1000f)).toFloat())
        val show = rf(clamp(0f, 1f, (falling + eggOn) * -1f + 1f).toFloat())

        // ---- the webs: each grows out of its point of impact
        for (k in 0 until CrackGeo.GLASS_HITS) {
            val at = SLOTS + 3 * k
            val vis = rf((clamp(0f, 1f, (n - (k + 0.5f)) * 1000f) * show).toFloat())
            val g = rf((vis * easeOut(c, clamp(0f, 1f, (clock - rf(state[at + 2])) / 0.22f))).toFloat())
            val ids = p.crack[k]
            save()
            translate(state[at], state[at + 1])
            scale(g.toFloat(), g.toFloat())
            fill(c, 0x14FFFFFF); drawPath(ids[0])
            fill(c, 0x129FB4FF); drawPath(ids[1])
            stroke(c, 0x8C000000.toInt(), 1.5f); drawPath(ids[2])
            stroke(c, 0xB3C9D2E0.toInt(), 0.7f); drawPath(ids[3])
            stroke(c, 0xEBEEF2F8.toInt(), 0.95f); drawPath(ids[4])
            stroke(c, 0xFFFFFFFF.toInt(), 1.6f); drawPath(ids[5])
            fill(c, 0xE6FFFFFF.toInt()); drawPath(ids[6])
            restore()
        }

        // ---- the fall: a wave from the last hit; each piece tumbles and drops
        val px = rf(state[PX])
        val py = rf(state[PY])
        CrackGeo.glassShards.forEachIndexed { i, sh ->
            val dist = rf(((abs(px * -1f + sh.cx) + abs(py * -1f + sh.cy)) * 0.75f).toFloat())
            val tau = rf(max(ft - dist / 420f, 0f).toFloat())
            val flip = rf(cos(tau * sh.spin).toFloat())
            val moving = rf(clamp(0f, 1f, tau * 1000f).toFloat())
            save()
            translate((tau * ((sh.cx - C) * 0.35f)).toFloat(), (tau * tau * 550f - tau * 60f).toFloat())
            rotate((tau * sh.rot).toFloat(), sh.cx, sh.cy)
            scale((flip * falling).toFloat(), falling.toFloat(), sh.cx, sh.cy)
            fill(c, 0xFF22242B.toInt()); drawPath(p.shards[i])
            stroke(c, 0xFF3A3D47.toInt(), 0.6f); drawPath(p.shards[i])
            save()
            scale(moving.toFloat(), moving.toFloat(), sh.cx, sh.cy)
            stroke(c, 0xFF9AA1B4.toInt(), 0.9f); drawPath(p.shards[i])
            val lit = rf((clamp(0f, 1f, (abs(flip) - 0.7f) * 4f)).toFloat())
            scale(lit.toFloat(), lit.toFloat(), sh.cx, sh.cy)
            fill(c, 0x30FFFFFF); drawPath(p.shards[i])
            restore()
            restore()
        }

        // ---- the easter egg: punched through, the pieces fly at the viewer in slow motion, then a rewind
        val ex = rf(state[EX])
        val ey = rf(state[EY])
        val rew = rf(clamp(0f, 1f, (et - 2.1f) * 1000f).toFloat())
        val back = rf((smooth(c, clamp(0f, 1f, (et - 2.1f) / 0.85f)) * -1f + 1f).toFloat())
        CrackGeo.glassShards.forEachIndexed { i, sh ->
            val dist = rf(((abs(ex * -1f + sh.cx) + abs(ey * -1f + sh.cy)) * (0.75f / 700f)).toFloat())
            val goOut = easeOut(c, clamp(0f, 1f, (et - dist) / 1.5f))
            val goBack = rf((easeOut(c, clamp(0f, 1f, (dist * -1f + 2.1f) / 1.5f)) * back).toFloat())
            val go = rf((goOut * (rew * -1f + 1f) + goBack * rew).toFloat())
            val k = rf(pow(go * (-0.9f * sh.z) + 1f, -1f).toFloat())
            val flip = rf(cos(go * (sh.spin * 1.6f)).toFloat())
            val vis = rf((eggOn * clamp(0f, 1f, (go - 0.01f) * 1000f)).toFloat())
            save()
            translate(state[EX], state[EY])
            scale(k.toFloat(), k.toFloat())
            translate(((ex * -1f + sh.cx) * go * 0.25f - ex).toFloat(), ((ey * -1f + sh.cy) * go * 0.25f - ey).toFloat())
            rotate((go * (sh.rot * 1.5f)).toFloat(), sh.cx, sh.cy)
            scale((flip * vis).toFloat(), vis.toFloat(), sh.cx, sh.cy)
            fill(c, 0xFF2C2F38.toInt()); drawPath(p.shards[i])
            save(); translate(1.6f, 0f); stroke(c, 0xCCFF5C7A.toInt(), 1.2f); drawPath(p.shards[i]); restore()
            save(); translate(-1.6f, 0f); stroke(c, 0xCC6FA8FF.toInt(), 1.2f); drawPath(p.shards[i]); restore()
            stroke(c, 0xFFE6ECF7.toInt(), 1f); drawPath(p.shards[i])
            restore()
        }
        // The flash where it went through.
        val fl = rf(clamp(0f, 1f, et / 0.35f).toFloat())
        val flash = rf(((fl * -1f + 1f) * (fl * -1f + 1f) * 70f * eggOn).toFloat())
        save()
        translate(state[EX], state[EY])
        scale(flash.toFloat(), flash.toFloat())
        fill(c, 0xEEFFFFFF.toInt())
        drawCircle(0f, 0f, 1f)
        restore()
        // The rewind: tape noise and a blinking ◀◀.
        val rewOn = rf((eggOn * rew * clamp(0f, 1f, (et * -1f + 3.0f) * 1000f)).toFloat())
        fill(c, 0x22FFFFFF)
        for (b in 0 until 5) {
            save()
            translate(0f, (sin(clock * (7f + b * 3.3f) + b * 1.7f) * 125f + C).toFloat())
            scale(1f, (rewOn * (1.5f + b * 0.8f)).toFloat())
            drawRect(0f, 0f, SIZE, 1f)
            restore()
        }
        val blink = rf((rewOn * (clamp(0f, 1f, sin(clock * 19f) * 1000f) * 0.65f + 0.35f)).toFloat())
        save()
        scale(blink.toFloat(), blink.toFloat(), 230f, 32f)
        painter.setColor(0xFFF4F4F5.toInt()).setStyle(Paint.Style.FILL).setTextSize(20f).commit()
        drawTextAnchored("◀◀", 236f, 40f, 1f, 0f, 0)
        restore()

        // ---- a sheen runs over the new glass
        val start = rf(max(phaseAt + (FALL_DELAY + FALL_LEN), eggAt + 2.95f).toFloat())
        val since = rf((clock - start).toFloat())
        val sheenOn = rf((clamp(0f, 1f, since * 1000f) * clamp(0f, 1f, (since * -1f + 0.8f) * 1000f) * clamp(0f, 1f, (abs(phaseAt) + abs(eggAt)) * 1000f)).toFloat())
        val sx = rf((smooth(c, clamp(0f, 1f, since / 0.8f)) * 420f - 80f).toFloat())
        save()
        translate(sx.toFloat(), 0f)
        scale(sheenOn.toFloat(), 1f)
        fill(c, 0x1FFFFFFF)
        drawPath(p.band)
        restore()
    }

    // ---------------------------------------------------------------- ice

    private const val WATER = 0xFF123A55.toInt()
    private const val ICE = 0xFFB9DBEF.toInt()

    private fun drawIce(c: RemoteComposeContextAndroid, state: FloatArray, p: Paths, clock: RFloat) = with(c) {
        val n = rf(state[N])
        val phaseAt = rf(state[PHASE_AT])
        val openEnd = rf(state[OPEN_END])
        val te = rf((clock - phaseAt - ICE_DELAY).toFloat())
        val open = rf((clamp(0f, 1f, te * 1000f) * clamp(0f, 1f, (openEnd - clock) * 1000f) * clamp(0f, 1f, abs(phaseAt) * 1000f)).toFloat())
        val whole = rf((open * -1f + 1f).toFloat())
        val px = rf(state[PX])
        val py = rf(state[PY])

        // ---- open water: rings spreading from where it broke
        for (k in 0 until 3) {
            val rt = rf((te - k * 0.45f).toFloat())
            val act = rf((open * clamp(0f, 1f, rt * 1000f) * clamp(0f, 1f, (rt * -1f + 1.6f) * 1000f)).toFloat())
            val r = rf((max(rt, 0f) * 55f + 6f).toFloat())
            val wq = rf(((clamp(0f, 1f, rt / 1.6f) * -1f + 1f) * 2f).toFloat())
            save()
            translate(state[PX], state[PY])
            scale((r * act).toFloat(), (r * act).toFloat())
            fill(c, 0xFF9FD3F0.toInt())
            drawCircle(0f, 0f, 1f)
            val inner = rf(((r - wq - 0.01f) / r).toFloat())
            scale(inner.toFloat(), inner.toFloat())
            fill(c, WATER)
            drawCircle(0f, 0f, 1f)
            restore()
        }
        // ---- the floes drift apart and bob
        val drift = easeOut(c, clamp(0f, 1f, te / 0.9f))
        CrackGeo.iceFloes.forEachIndexed { i, sh ->
            val dist = rf(((abs(px * -1f + sh.cx) + abs(py * -1f + sh.cy)) * 0.75f + 1f).toFloat())
            val push = rf(((pow(dist / 70f + 1f, -1f) * 16f + 8f) * drift).toFloat())
            val dx = rf(((px * -1f + sh.cx) / dist * push).toFloat())
            val dy = rf(((py * -1f + sh.cy) / dist * push + sin(te * 2.6f + sh.ph) * 1.2f).toFloat())
            save()
            translate(dx.toFloat(), dy.toFloat())
            rotate((drift * (sh.rot * 0.05f)).toFloat(), sh.cx, sh.cy)
            scale((open * 0.94f).toFloat(), (open * 0.94f).toFloat(), sh.cx, sh.cy)
            save(); translate(1.2f, 2.6f); fill(c, 0xFF5F93B8.toInt()); drawPath(p.shards[i]); restore()
            fill(c, 0xFFBFE0F2.toInt()); drawPath(p.shards[i])
            stroke(c, 0xFFFFFFFF.toInt(), 1.2f); drawPath(p.shards[i])
            restore()
        }

        // ---- the carp: out of the water in an arc at the viewer, a flip, back in with a splash
        val fishAt = rf(state[FISH_AT])
        val fx = rf(state[FX])
        val fy = rf(state[FY])
        val ft = rf((clock - fishAt).toFloat())
        val u = rf(clamp(0f, 1f, ft / CrackModel.FISH_LEN).toFloat())
        val fon = rf((clamp(0f, 1f, (u - 0.04f) * 1000f) * clamp(0f, 1f, (u * -1f + 0.97f) * 1000f) * clamp(0f, 1f, abs(fishAt) * 1000f) * open).toFloat())
        val arc = rf(sin(u * Math.PI.toFloat()).toFloat())
        save()
        translate(((fx * -1f + C) * u * 0.4f + fx + u * 30f - 15f).toFloat(), (fy - arc * 80f).toFloat())
        rotate((u * 290f - 55f).toFloat(), 0f, 0f)
        val fs = rf(((arc * 1.7f + 0.5f) * fon).toFloat())
        scale(fs.toFloat(), fs.toFloat())
        fill(c, 0xFFFF9A5A.toInt()); drawPath(p.fishTail)
        fill(c, 0xFFFF6F2A.toInt()); drawPath(p.fishBody)
        fill(c, 0xFFFF9A5A.toInt()); drawPath(p.fishFin)
        fill(c, 0xFFFFF6EE.toInt()); drawOval(-5f, -4f, 9f, 6f); drawOval(-16f, -5f, -8f, 1f)
        fill(c, 0x8CFFFFFF.toInt()); drawOval(-10f, -8.4f, 12f, -3.6f)
        fill(c, 0xFF141416.toInt()); drawCircle(14f, -2f, 2f)
        fill(c, 0xFFFFFFFF.toInt()); drawCircle(14.6f, -2.6f, 0.7f)
        restore()
        // Splashes where it leaves the water and where it comes back in.
        fill(c, 0xFFCFEAFA.toInt())
        for (sp in 0 until 2) {
            val st = rf((ft - sp * 1.45f).toFloat())
            val son = rf((clamp(0f, 1f, st * 1000f) * clamp(0f, 1f, (st * -1f + 0.8f) * 1000f) * clamp(0f, 1f, abs(fishAt) * 1000f) * open).toFloat())
            val sx = if (sp == 0) fx else rf(((fx * -1f + C) * 0.4f + fx + 15f).toFloat())
            for (d in CrackGeo.splash) {
                val r = rf(((st / 0.8f * -1f + 1f) * (d[2] * (if (sp == 0) 1f else 1.4f)) * son).toFloat())
                save()
                translate((sx + st * (kotlin.math.cos(d[0]) * d[1])).toFloat(), (fy + st * (kotlin.math.sin(d[0]) * d[1]) + st * st * 260f).toFloat())
                scale(r.toFloat(), r.toFloat())
                drawCircle(0f, 0f, 1f)
                restore()
            }
        }

        // ---- the whole sheet, with its cracks
        save()
        scale(whole.toFloat(), whole.toFloat(), C, C)
        fill(c, ICE); drawRect(0f, 0f, SIZE, SIZE)
        fill(c, 0x99E4F3FB.toInt()); drawPath(p.light)
        fill(c, 0x2E2A6C99); drawRect(0f, 200f, SIZE, SIZE)
        fill(c, 0x8CFFFFFF.toInt()); drawPath(p.frost)
        stroke(c, 0x99FFFFFF.toInt(), 1f); drawPath(p.air)
        label(c, "ЛЁД", 0xFF5C7F99.toInt())
        for (k in 0 until CrackGeo.ICE_HITS) {
            val at = SLOTS + 3 * k
            val vis = rf(clamp(0f, 1f, (n - (k + 0.5f)) * 1000f).toFloat())
            val g = rf((vis * easeOut(c, clamp(0f, 1f, (clock - rf(state[at + 2])) / 0.5f))).toFloat())
            val ids = p.crack[k]
            save()
            translate(state[at], state[at + 1])
            scale(g.toFloat(), g.toFloat())
            fill(c, 0xD9FFFFFF.toInt()); drawPath(ids[0])
            stroke(c, 0xFF4F87B0.toInt(), 2.4f); drawPath(ids[1])
            stroke(c, 0xFFFFFFFF.toInt(), 1.3f); drawPath(ids[2])
            stroke(c, 0xE6FFFFFF.toInt(), 0.8f); drawPath(ids[3])
            restore()
        }
        restore()

        // ---- new ice grows over the water before it closes
        val rg = rf(clamp(0f, 1f, (clock - openEnd + CrackModel.REFREEZE) / CrackModel.REFREEZE).toFloat())
        val grow = rf((rg * rg * (rg * -2f + 3f) * open * 200f).toFloat())
        save()
        scale(grow.toFloat(), grow.toFloat(), C, C)
        fill(c, ICE); drawPath(p.edge)
        fill(c, 0xCCFFFFFF.toInt()); drawPath(p.edgeDots)
        restore()
    }

    // ---------------------------------------------------------------- kintsugi plate

    private fun drawPlate(c: RemoteComposeContextAndroid, state: FloatArray, p: Paths, clock: RFloat) = with(c) {
        val n = rf(state[N])
        val eggAt = rf(state[EGG_AT])
        val et = rf((clock - eggAt).toFloat())
        val eggOn = rf((clamp(0f, 1f, et * 1000f) * clamp(0f, 1f, (et * -1f + PLATE_EGG) * 1000f) * clamp(0f, 1f, abs(eggAt) * 1000f)).toFloat())
        val up = smooth(c, clamp(0f, 1f, et / 0.35f))
        val down = smooth(c, clamp(0f, 1f, (et - 2.25f) / 0.4f))
        val lift = rf((up * (down * -1f + 1f) * eggOn).toFloat())
        val th = rf((smooth(c, clamp(0f, 1f, (et - 0.35f) / 1.75f)) * eggOn * (4f * Math.PI.toFloat())).toFloat())
        val sx = rf(cos(th).toFloat())
        val late = rf((et - 2.25f).toFloat())
        val bounce = rf((sin(late * 14f) * pow(2.7182817f, min(late * -6f, 0f)) * (clamp(0f, 1f, late * 1000f) * eggOn * 0.04f)).toFloat())
        val sc = rf((lift * 0.05f + bounce + 1f).toFloat())

        // The shadow under the plate spreads as it lifts and thins as it turns edge-on.
        val shadow = rf(((lift * -0.2f + 1f) * max(abs(sx), 0.25f) * 110f).toFloat())
        save()
        translate(134f, (lift * 10f + 138f).toFloat())
        scale(shadow.toFloat(), shadow.toFloat())
        fill(c, 0x73000000)
        drawCircle(0f, 0f, 1f)
        restore()

        save()
        translate(C, (lift * -6f + C).toFloat())
        scale((sx * sc).toFloat(), sc.toFloat())
        translate(-C, -C)
        fill(c, 0xFFE9E1D3.toInt()); drawCircle(C, C, 108f)
        fill(c, 0xFFF8F3EA.toInt()); drawCircle(C - 12f, C - 14f, 82f)
        stroke(c, 0xFFD2C7B4.toInt(), 5f); drawCircle(C, C, 100f)
        stroke(c, 0xFFE2D9CA.toInt(), 1.5f); drawCircle(C, C, 62f)
        fill(c, 0xFF3E5C9A.toInt()); drawPath(p.ornament)

        // ---- the veins: a dark crack, then gold running along it from the point of impact
        val keep = rf((eggOn * clamp(0f, 1f, (et - 0.8f) * 1000f) * -1f + 1f).toFloat())
        save()
        addClipPath(p.plate)
        for (k in 0 until CrackGeo.PLATE_HITS) {
            val at = SLOTS + 3 * k
            val vein = CrackGeo.plateVeins[k]
            val vis = rf((clamp(0f, 1f, (n - (k + 0.5f)) * 1000f) * keep).toFloat())
            val age = rf((clock - rf(state[at + 2])).toFloat())
            val g = rf((vis * easeOut(c, clamp(0f, 1f, age / 0.25f))).toFloat())
            val reveal = rf((smooth(c, clamp(0f, 1f, (age - 0.45f) / 1.2f)) * vis * vein.maxD).toFloat())
            save()
            translate(state[at], state[at + 1])
            save()
            scale(g.toFloat(), g.toFloat())
            stroke(c, 0xFF5B4E40.toInt(), 1.3f); drawPath(p.crack[k][0])
            restore()
            val step = vein.maxD / BUCKETS
            val shown = Array(BUCKETS) { b -> rf(clamp(0f, 1f, (reveal - (b + 0.5f) * step) * 1000f).toFloat()) }
            val looks = arrayOf(0xFF9C6E1E.toInt() to 3.2f, 0xFFE2B04A.toInt() to 2.4f, 0xFFFFF0BE.toInt() to 0.9f)
            looks.forEachIndexed { layer, (color, width) ->
                stroke(c, color, width)
                for (b in 0 until BUCKETS) {
                    save()
                    scale(shown[b].toFloat(), shown[b].toFloat())
                    drawPath(p.gold[k][b][layer])
                    restore()
                }
            }
            restore()
        }
        // A band of light runs over the plate while it turns.
        val sw = rf(clamp(0f, 1f, (et - 0.5f) / 1.6f).toFloat())
        val swOn = rf((eggOn * clamp(0f, 1f, sw * 1000f) * clamp(0f, 1f, (sw * -1f + 1f) * 1000f)).toFloat())
        save()
        translate((sw * 380f - 60f).toFloat(), 0f)
        scale(swOn.toFloat(), 1f)
        fill(c, 0x73FFFFFF)
        drawPath(p.band)
        restore()
        restore()
        // The back of the plate is all gold.
        val gold = rf(clamp(0f, 1f, sx * -1000f).toFloat())
        save()
        scale(gold.toFloat(), gold.toFloat(), C, C)
        fill(c, 0xFFD9A63E.toInt()); drawCircle(C, C, 108f)
        fill(c, 0xFFF3CF78.toInt()); drawCircle(C - 10f, C - 12f, 84f)
        fill(c, 0xFFFFE9A6.toInt()); drawCircle(C - 28f, C - 32f, 30f)
        stroke(c, 0xFFFFF0BE.toInt(), 2f); drawCircle(C, C, 100f)
        restore()
        restore()

        // ---- golden fireflies rise around it
        CrackGeo.fireflies.forEachIndexed { i, ff ->
            val t = rf((et - 0.3f - ff[2]).toFloat())
            val on = rf((eggOn * clamp(0f, 1f, t * 1000f) * clamp(0f, 1f, (t * -1f + 2.2f) * 1000f)).toFloat())
            val r = rf(((abs(sin(t * 9f + i * 1.7f)) * 1.8f + 1f) * (clamp(0f, 1f, (t - 1.6f) / 0.6f) * -1f + 1f) * on).toFloat())
            save()
            translate((sin(t * 3f + i.toFloat()) * 8f + ff[0]).toFloat(), (t * -50f + ff[1]).toFloat())
            scale(r.toFloat(), r.toFloat())
            fill(c, 0xFFFFD36E.toInt()); drawCircle(0f, 0f, 1.7f)
            fill(c, 0xFFFFFFFF.toInt()); drawCircle(0f, 0f, 0.6f)
            restore()
        }
    }
}
