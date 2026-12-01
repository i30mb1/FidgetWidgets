package n7.fidgetwidgets.bottle

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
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
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sign
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.bottle.BottlePhysics.DAMP
import n7.fidgetwidgets.bottle.BottlePhysics.G
import n7.fidgetwidgets.bottle.BottlePhysics.TABLE
import n7.fidgetwidgets.engine.DocClock
import kotlin.math.PI

/**
 * The bottle flip, drawn two ways: as a Remote Compose document (the launcher runs the throw,
 * the flight and the landing by itself) and as bitmaps for phones without it.
 *
 * Two controls: FLICK (flick the bottle up; strength from the finger's speed) and METER (tap
 * when the running marker is in a good spot). After the throw everything follows from the
 * closed-form physics in [BottlePhysics], driven by the time since the throw.
 */
object BottleScene {
    const val SIZE = 260f
    private const val C = SIZE / 2f
    /** The bottle turns about a point a little below its middle: the water sits low. */
    private const val PIV = -22f

    const val COLOR_BG = 0xFF141416.toInt()
    private const val COLOR_LINE = 0xFFF4F4F5.toInt()
    private const val COLOR_TABLE = 0xFF2E2E34.toInt()
    private const val COLOR_WATER = 0xFF6E7FA0.toInt()
    private const val COLOR_SURFACE = 0xFFC9D6F2.toInt()
    private const val COLOR_CAP = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val COLOR_LABEL = 0xFF8A8A93.toInt()
    private const val COLOR_DIM = 0xFF2A2A30.toInt()
    private const val COLOR_GOOD = 0xFF4C5A44.toInt()
    private const val COLOR_CAPCELL = 0xFF4A2A66.toInt()

    const val FLICK = 0
    const val METER = 1
    val MODES = listOf("Бросок", "Шкала")

    /** Ids of the actions the document fires: the app plays the landing's haptics from them. */
    const val THROW_ACTION = 4250

    private const val METER_CELLS = 24
    private const val METER_X = 34f
    private const val METER_W = 8f
    private const val METER_SPEED = 1.7f

    /** The bottle's outline, base centre at 0,0, up is -y. */
    private fun outline(): Path = Path().apply {
        moveTo(-15f, -4f); quadTo(-15f, 0f, -11f, 0f); lineTo(11f, 0f); quadTo(15f, 0f, 15f, -4f)
        lineTo(15f, -40f); quadTo(15f, -46f, 9f, -50f); lineTo(6f, -52f); lineTo(6f, -58f)
        lineTo(-6f, -58f); lineTo(-6f, -52f); lineTo(-9f, -50f); quadTo(-15f, -46f, -15f, -40f); close()
    }

    /** What a throw of strength 0..420 on the meter would give, for colouring its cells. */
    fun meterCells(level: BottlePhysics.Level): IntArray = IntArray(METER_CELLS) { i ->
        val strength = 30f + (i + 0.5f) / METER_CELLS * 390f
        when (BottlePhysics.flick(strength, 0f, level).outcome) {
            BottlePhysics.Outcome.STAND -> 2
            BottlePhysics.Outcome.CAP -> 3
            BottlePhysics.Outcome.FALL -> 1
        }
    }

    // ---------------------------------------------------------------- remembered numbers
    private const val LAST_EVT = 0      // the touch event time last frame
    private const val QUIET = 1         // seconds since the last touch event
    private const val ARMED = 2         // 1 while a touch gesture has not been judged yet
    internal const val LAUNCH = 3        // when the bottle was thrown
    private const val UP = 4            // its up speed
    private const val SPIN = 5          // its spin
    private const val FLIGHT = 6        // how long it flies
    internal const val LAND_A = 7        // its angle on landing, -180..180
    internal const val RESULT = 8        // 1 stands, 2 on its cap, 3 falls
    internal const val LANDED = 9
    private const val WAS_LANDED = 10
    internal const val STREAK = 11
    private const val PREV_STREAK = 12
    internal const val BEST = 13
    private const val EGG_AT = 14
    private const val EGG_ON = 15
    private const val WAS_EGG_ON = 16
    private const val LAST_CLOCK = 17
    private const val DT = 18
    private const val NEW_UP = 19       // the throw the current gesture (or the meter) would make
    private const val NEW_SPIN = 20
    private const val NEW_T = 21
    private const val NEW_A = 22
    private const val NEW_W = 23
    internal const val NEW_RES = 24
    private const val TRIG = 25         // 1 on the frame the bottle is thrown
    internal const val BUSY = 26
    internal const val META_UP = 27      // what the app is told when the finger lets go
    internal const val META_SPIN = 28
    private const val META_AGE = 29
    private const val R_STAND = 30      // RESULT split into flags: one formula cannot hold the comparisons
    private const val R_CAP = 31
    private const val EDGE = 32         // 1 on the frame it lands
    private const val SETTLE = 33       // how long it stays busy after landing
    private const val N_STAND = 34      // the throw being prepared would stand
    private const val N_CAP = 35        // ... or land on its cap
    private const val RECENT = 36       // a throw was made in the last 0.6 s
    private const val FY_LAST = 37      // the finger's height last frame
    private const val FSPEED = 38       // how fast the finger moves up, design units a second (smoothed)
    private const val PEAK = 39         // the fastest it went up during this gesture
    private const val INST = 40         // the finger's up speed over the last frame
    private const val CHG = 41          // 1 if a touch event came last frame
    private const val STARTF = 42       // 1 if that touch began a new gesture
    private const val NOW = 43          // last frame's clock, counted the way the stored moments are (see "the hour's turn" below)
    private const val BACK = 44         // an hour on the frame after the clock started again from 0, else 0
    internal const val STATE = 45
    // Glitch's visit (BottleGuest), only in a document made while he is here: without him the memory stays as it was.
    internal const val G0 = STATE           // the clock on the first frame: the visit is timed from it
    internal const val HELPED = STATE + 1   // throws he has stood in this document
    internal const val OUT_AT = STATE + 2   // when he started to climb out; 0: not yet
    internal const val FORCE = STATE + 3    // 1 while he sits inside and helps: the throw stands for sure
    internal const val OPEN = STATE + 4     // 1 when the bottle takes a throw: he is not getting in or out
    private const val GUEST_SLOTS = 5

    internal const val EGG_LEN = 3.8f
    /** The easter egg plays on every this many in a row. */
    const val EGG_EVERY = 7f

    /**
     * [guest]: Glitch is visiting ([BottleGuest]). [streak], [best]: the app's count, the document starts from it (a new
     * document is sent whenever Glitch moves anywhere, and its memory starts empty).
     */
    fun document(
        profile: Profile, mode: Int, level: BottlePhysics.Level, haptics: Boolean, homeScreen: Boolean = false,
        guest: BottleGuest.Spec? = null, streak: Int = 0, best: Int = 0,
    ): ByteArray {
        val p = profile
        val ids = FloatArray(slots(guest))
        build(p, mode, level, haptics, homeScreen, guest, streak, best, null, ids)
        return build(p, mode, level, haptics, homeScreen, guest, streak, best, ids.copyOf(), ids)
    }

    /** Memory slots of a document with or without Glitch. */
    fun slots(guest: BottleGuest.Spec?) = STATE + if (guest != null) GUEST_SLOTS else 0

    /** Debug self-check only: gets the memory's formulas of the next document made (DocSim). */
    @Volatile var capture: ((n7.fidgetwidgets.ink.InkDoc.Captured) -> Unit)? = null

    private fun build(
        profile: Profile, mode: Int, level: BottlePhysics.Level, haptics: Boolean, homeScreen: Boolean,
        guest: BottleGuest.Spec?, seedStreak: Int, seedBest: Int, known: FloatArray?, state: FloatArray,
    ): ByteArray {
        val total = state.size
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Bottle flip"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 120),
        )
        val cells = meterCells(level)
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(total) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            val bodyPath = mRemoteWriter.addPathData(outline())
            val ghostPaths = if (guest == null) null else
                BottleGuestDoc.Paths(mRemoteWriter.addPathData(BottleGuest.bodyPath()), mRemoteWriter.addPathData(BottleGuest.bodyPath(-1f, -1.2f)))
            // The launcher drops the document's haptics: when the finger lets go the app is told
            // the throw ("up;spin;age") and plays the landing at the right moment.
            val meta = textMerge(
                createTextFromFloat(state[META_UP], 4, 1, Rc.TextFromFloat.PAD_PRE_NONE), textCreateId(";"),
                createTextFromFloat(state[META_SPIN], 5, 1, Rc.TextFromFloat.PAD_PRE_NONE), textCreateId(";"),
                createTextFromFloat(state[META_AGE], 3, 3, Rc.TextFromFloat.PAD_PRE_NONE),
            )
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        // always on the home screen: the app counts the throws (three misses call Glitch)
                        .let { if (homeScreen) it.onClick(HostAction(THROW_ACTION, meta)) else it }
                        .background(COLOR_BG)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / SIZE, h / SIZE)
                        val unit = rf(s.toFloat())
                        val clock = DocClock.clock(writer)
                        val hour = DocClock.hour
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *rf(Rc.Touch.POSITION_X).toArray())

                        fun v(i: Int) = rf(state[i])
                        fun d(x: RFloat) = rf(x.toFloat())
                        val f = arrayOfNulls<FloatArray>(total)
                        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
                        val changed = clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f)
                        f[LAST_EVT] = evt.toArray()
                        f[LAST_CLOCK] = clock.toArray()
                        f[DT] = clamp(0.002f, 0.05f, clock - v(LAST_CLOCK)).toArray()
                        // The hour's turn: the clock starts again from 0 every hour (engine/DocClock). The memory
                        // measures time by NOW, last frame's clock; on the frame after the jump NOW is still
                        // counted the old way (plus an hour) and BACK is an hour, and every stored moment moves
                        // back by BACK on that frame, so "how long ago" never goes below 0.
                        val jumped = clamp(0f, 1f, (v(LAST_CLOCK) - clock - 1f) * 1000f)
                        f[NOW] = (clock + jumped * hour).toArray()
                        f[BACK] = (jumped * hour).toArray()
                        val now = v(NOW)
                        val back = v(BACK)
                        // 1 on the document's first frame only (its memory starts at 0, the clock never stays there)
                        val first = clamp(0f, 1f, abs(v(LAST_CLOCK)) * -1000f + 1f)

                        // ---- Glitch's visit (BottleGuest): its clock, and whether he sits inside or is getting in or out
                        if (guest != null) {
                            val g = BottleGuest
                            val gt = d(now - v(G0) + guest.at)                       // seconds into the visit
                            val outSet = d(clamp(0f, 1f, abs(v(OUT_AT)) * 1000f))
                            val xt = d((now - v(OUT_AT)) * outSet + outSet - 1f)       // seconds into his exit, -1 before it
                            // set on the first frame (it was 0), then moved back with the other moments when the hour turns
                            val g0Set = clamp(0f, 1f, abs(v(G0)) * 1000f)
                            f[G0] = (v(G0) + (g0Set * -1f + 1f) * clock - back * g0Set).toArray()
                            // (written out, not through gt and outSet: it is the one that must not lag)
                            f[FORCE] = (
                                clamp(0f, 1f, (now - v(G0) + (guest.at - g.ARRIVE)) * 1000f) * (clamp(0f, 1f, abs(v(OUT_AT)) * 1000f) * -1f + 1f)
                                ).toArray()
                            f[HELPED] = (v(HELPED) + v(EDGE) * v(FORCE)).toArray()
                            // a throw while he sits and still helps, or once he has gone; none while he gets in or out
                            val left = clamp(0f, 1f, (v(HELPED) * -1f + (guest.need - 0.5f)) * 1000f)
                            f[OPEN] = (v(FORCE) * left + clamp(0f, 1f, (xt - g.EXIT) * 1000f)).toArray()
                            // He climbs out: his throws are stood and the last one cheered (after the egg, if it plays) ...
                            // (none left to stand when the document is made: the app has planned his exit, see below)
                            val helpDone = if (guest.need <= 0) rf(0f) else d(
                                clamp(0f, 1f, (v(HELPED) - guest.need + 0.5f) * 1000f) *
                                    clamp(0f, 1f, (now - v(LAUNCH) - v(FLIGHT) - g.CHEER) * 1000f) * (v(EGG_ON) * -1f + 1f)
                            )
                            // ... or a minute has gone by without a throw ...
                            val thrownAt = d((v(LAUNCH) - v(G0) + guest.at) * clamp(0f, 1f, abs(v(LAUNCH)) * 1000f))
                            val idle = d(clamp(0f, 1f, (gt - max(thrownAt, guest.idleFrom) - g.IDLE) * 1000f))
                            // ... or the app already planned it (a document made again in the middle of the visit)
                            val planned = guest.outAt
                            val baked = if (planned == null) rf(0f) else d(clamp(0f, 1f, (gt - planned) * 1000f))
                            val late = if (planned == null) rf(0f) else d(max(gt - planned, 0f) * baked)
                            val go = d(v(FORCE) * (outSet * -1f + 1f) * max(max(helpDone, idle), baked))
                            f[OUT_AT] = (v(OUT_AT) + go * (now - late - v(OUT_AT)) - back * outSet).toArray()
                        }
                        f[QUIET] = ((v(QUIET) + v(DT)) * (changed * -1f + 1f)).toArray()
                        // A gesture is judged once its touches have stopped for a moment: the finger has let go.
                        val released = clamp(0f, 1f, (v(QUIET) - 0.08f) * 1000f) * v(ARMED)
                        f[ARMED] = clamp(0f, 1f, v(ARMED) * (released * -1f + 1f) + changed).toArray()

                        // ---- the throw this gesture (or the meter) would make
                        // The finger's own speed: the player's VELOCITY_Y stays 0, so it is measured here,
                        // frame to frame, and the fastest moment of the flick is kept.
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        val starting = clamp(0f, 1f, (v(QUIET) - 0.05f) * 1000f) * changed
                        f[FY_LAST] = fingerY.toArray()
                        // Never divide by a zero frame time or scale: a NaN in memory breaks the player
                        // (it stores references as NaNs and would take the value for one).
                        f[INST] = ((v(FY_LAST) - fingerY) / max(unit, 0.01f) / max(v(DT), 0.002f)).toArray()
                        f[CHG] = changed.toArray()
                        f[STARTF] = starting.toArray()
                        f[FSPEED] = (
                            (v(CHG) * -1f + 1f) * v(FSPEED) * 0.8f + v(CHG) * (v(STARTF) * -1f + 1f) * (v(FSPEED) * 0.4f + v(INST) * 0.6f)
                            ).toArray()
                        f[PEAK] = (max(v(PEAK), v(FSPEED)) * (v(STARTF) * -1f + 1f)).toArray()
                        if (mode == FLICK) {
                            // A gentle flick (~1000 units/s) barely lifts it, a firm one (~1300) flips it, a sharp one (~3000) flips it twice.
                            val strength = clamp(0f, 420f, (v(PEAK) - 300f) * 0.12f)
                            f[NEW_UP] = clamp(BottlePhysics.MIN_UP, BottlePhysics.MAX_UP, strength + 230f).toArray()
                        } else {
                            val marker = sin(clock * METER_SPEED - (PI / 2).toFloat()) * 0.5f + 0.5f
                            f[NEW_UP] = clamp(BottlePhysics.MIN_UP, BottlePhysics.MAX_UP, marker * 390f + 260f).toArray()
                        }
                        val rawSpin = v(NEW_UP) * BottlePhysics.SPIN_PER_UP
                        f[NEW_SPIN] = if (guest == null) rawSpin.toArray() else {
                            // Glitch turns it from inside: the spin ends in whole turns (at least one), LEAN past upright
                            // (BottleGuest.forcedSpin, the same for the classic picture).
                            // Its turn factor from the same NEW_UP as rawSpin (not from NEW_T, a frame older: with the
                            // meter running that frame's difference landed it 7° off); never 0, or 0 × infinity puts a
                            // NaN in memory.
                            val k = d(max((pow(2.7182817f, v(NEW_UP) * (-DAMP * 2f / G)) * -1f + 1f) / DAMP, 0.05f))
                            val turns = max(floor(rawSpin * k / 360f + 0.5f), 1f)
                            (rawSpin + v(FORCE) * ((turns * 360f + BottleGuest.LEAN) / k - rawSpin)).toArray()
                        }
                        f[NEW_T] = (v(NEW_UP) * (2f / G)).toArray()
                        // Angle on landing: spin / DAMP * (1 - e^(-DAMP * T)), wrapped to -180..180.
                        f[NEW_A] = (((v(NEW_SPIN) / DAMP * (pow(2.7182817f, v(NEW_T) * -DAMP) * -1f + 1f) + 180f) % 360f) - 180f).toArray()
                        f[NEW_W] = abs(v(NEW_SPIN) * pow(2.7182817f, v(NEW_T) * -DAMP)).toArray()
                        val stand = clamp(0f, 1f, (abs(v(NEW_A)) * -1f + level.standAngle) * 1000f) * clamp(0f, 1f, (v(NEW_W) * -1f + level.standSpin) * 1000f)
                        val onCap = clamp(0f, 1f, (abs(abs(v(NEW_A)) - 180f) * -1f + level.capAngle) * 1000f) * clamp(0f, 1f, (v(NEW_W) * -1f + level.capSpin) * 1000f)
                        f[N_STAND] = stand.toArray()
                        f[N_CAP] = onCap.toArray()
                        val res = v(N_STAND) * -2f + 3f - v(N_CAP) * (v(N_STAND) * -1f + 1f)
                        // with Glitch inside it stands, whatever the level
                        f[NEW_RES] = (if (guest == null) res else res * (v(FORCE) * -1f + 1f) + v(FORCE)).toArray()

                        // ---- thrown? FLICK: a fast flick upwards has just been let go; METER: a new tap.
                        // (The bottle takes it when it is free: not busy, and Glitch not getting in or out.)
                        val free = if (guest == null) v(BUSY) * -1f + 1f else (v(BUSY) * -1f + 1f) * v(OPEN)
                        val trig = if (mode == FLICK) {
                            released * clamp(0f, 1f, (v(PEAK) - 150f) * 1000f) * free
                        } else {
                            changed * clamp(0f, 1f, (v(QUIET) - 0.15f) * 1000f) * free
                        }
                        f[TRIG] = trig.toArray()
                        val t = v(TRIG)
                        // 0 means "never thrown" and stays 0; a real moment may go below 0 when the hour turns.
                        f[LAUNCH] = (v(LAUNCH) + t * (now - v(LAUNCH)) - back * clamp(0f, 1f, (abs(v(LAUNCH)) + t) * 1000f)).toArray()
                        val thrown = clamp(0f, 1f, abs(v(LAUNCH)) * 1000f)
                        f[UP] = (v(UP) + t * (v(NEW_UP) - v(UP))).toArray()
                        f[SPIN] = (v(SPIN) + t * (v(NEW_SPIN) - v(SPIN))).toArray()
                        f[FLIGHT] = (v(FLIGHT) + t * (v(NEW_T) - v(FLIGHT))).toArray()
                        f[LAND_A] = (v(LAND_A) + t * (v(NEW_A) - v(LAND_A))).toArray()
                        f[RESULT] = (v(RESULT) + t * (v(NEW_RES) - v(RESULT))).toArray()
                        val since = now - v(LAUNCH)
                        f[R_STAND] = clamp(0f, 1f, (v(RESULT) * -1f + 1.5f) * 1000f).toArray()
                        f[R_CAP] = (clamp(0f, 1f, (v(RESULT) - 1.5f) * 1000f) * clamp(0f, 1f, (v(RESULT) * -1f + 2.5f) * 1000f)).toArray()
                        f[SETTLE] = (
                            v(R_STAND) * BottlePhysics.SETTLE_OK + v(R_CAP) * BottlePhysics.SETTLE_CAP +
                                (v(R_STAND) * -1f - v(R_CAP) + 1f) * BottlePhysics.SETTLE_FAIL
                            ).toArray()
                        f[BUSY] = (clamp(0f, 1f, (v(FLIGHT) + v(SETTLE) - since) * 1000f) * thrown).toArray()
                        f[LANDED] = (clamp(0f, 1f, (since - v(FLIGHT)) * 1000f) * thrown).toArray()
                        f[WAS_LANDED] = v(LANDED).toArray()
                        f[EDGE] = clamp(0f, 1f, (v(LANDED) - v(WAS_LANDED)) * 1000f).toArray()
                        // (On the first frame the count starts from the app's.)
                        val streak = v(STREAK) + v(EDGE) * (v(R_STAND) + v(R_CAP) * 3f + (v(R_STAND) + v(R_CAP) - 1f) * v(STREAK))
                        f[STREAK] = (if (seedStreak == 0) streak else streak + first * seedStreak.toFloat()).toArray()
                        f[PREV_STREAK] = (if (seedStreak == 0) v(STREAK) else v(STREAK) + first * seedStreak.toFloat()).toArray()
                        f[BEST] = (if (seedBest == 0) max(v(BEST), v(STREAK)) else max(v(BEST), v(STREAK)) + first * seedBest.toFloat()).toArray()
                        // Every seven in a row: the easter egg.
                        val tens = clamp(0f, 1f, (floor(v(STREAK) / EGG_EVERY) - floor(v(PREV_STREAK) / EGG_EVERY)) * 1000f)
                        // (Before the first egg its time is 0 and moves back too: it only gets longer ago.)
                        f[EGG_AT] = (v(EGG_AT) + tens * (now - v(EGG_AT)) - back).toArray()
                        f[EGG_ON] = (
                            clamp(0f, 1f, (v(EGG_AT) + EGG_LEN - now) * 1000f) * clamp(0f, 1f, (now - v(EGG_AT)) * 1000f) * clamp(0f, 1f, abs(v(EGG_AT)) * 1000f)
                            ).toArray()
                        f[WAS_EGG_ON] = v(EGG_ON).toArray()
                        // For the app: the throw just made (and how long ago), or the one the gesture is about to make.
                        f[RECENT] = (clamp(0f, 1f, (since * -1f + 0.6f) * 1000f) * thrown).toArray()
                        val recent = v(RECENT)
                        // A touch that throws nothing (no flick, the bottle busy, Glitch getting in or out) tells the app
                        // an up speed of 0, so it is not counted as a throw.
                        val will = d(if (mode == FLICK) clamp(0f, 1f, (v(PEAK) - 150f) * 1000f) * free else free)
                        f[META_UP] = (v(UP) * recent + v(NEW_UP) * (recent * -1f + 1f) * will).toArray()
                        // A throw Glitch turns: its spin is told with BottleGuest.FORCED on top, so the app knows it stood.
                        val metaSpin = v(SPIN) * recent + v(NEW_SPIN) * (recent * -1f + 1f)
                        f[META_SPIN] = (if (guest == null) metaSpin else metaSpin + v(FORCE) * BottleGuest.FORCED).toArray()
                        f[META_AGE] = (since * recent + (recent * -1f + 1f) * -0.05f).toArray()
                        val tooLong = f.withIndex().filter { (_, x) -> x == null || x.size > 32 }.map { (i, x) -> "$i:${x?.size}" }
                        check(tooLong.isEmpty()) { "formulas too long (index:items): $tooLong" }
                        if (known != null) capture?.invoke(
                            n7.fidgetwidgets.ink.InkDoc.Captured(state.copyOf(), f.map { it?.copyOf() }, clock.toArray(), unit.toArray(), floatArrayOf(0f), floatArrayOf(0f))
                        )

                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, f as Array<FloatArray>) {
                            fun stored(x: RFloat) = rf(x.toFloat())
                            if (haptics) {
                                // The landing: a thud when it stands, a sharp knock on its cap, a slap when it falls.
                                fun landHaptic(res: Float, type: Int) {
                                    conditionalOperations(ConditionalOperations.TYPE_GT, state[LANDED], state[WAS_LANDED])
                                    conditionalOperations(ConditionalOperations.TYPE_EQ, state[RESULT], res)
                                    performHaptic(type)
                                    endConditionalOperations()
                                    endConditionalOperations()
                                }
                                landHaptic(1f, Rc.Haptic.KEYBOARD_TAP)
                                landHaptic(2f, Rc.Haptic.CONFIRM)
                                landHaptic(3f, Rc.Haptic.LONG_PRESS)
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[EGG_ON], state[WAS_EGG_ON])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                            }
                            translate(((w - s * SIZE) / 2f).toFloat(), ((h - s * SIZE) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())

                            val eggOn = v(EGG_ON)
                            // The clock as the stored moments count it: an hour more on the frames around the hour's turn.
                            val now2 = stored(clock + max(clamp(0f, 1f, (v(LAST_CLOCK) - clock - 1f) * 1000f) * hour, v(BACK)))
                            val et = stored(now2 - v(EGG_AT))
                            save()

                            // ---- where the bottle is now
                            val since2 = stored(now2 - v(LAUNCH))
                            val active = stored(clamp(0f, 1f, abs(v(LAUNCH)) * 1000f) * v(BUSY))
                            val flying = stored(active * clamp(0f, 1f, (v(FLIGHT) - since2) * 1000f))
                            val tau = stored(max(since2 - v(FLIGHT), 0f))
                            val height = stored(flying * (v(UP) * since2 - since2 * since2 * (G / 2f)))
                            val flyAngle = stored(v(SPIN) / DAMP * (pow(2.7182817f, since2 * -DAMP) * -1f + 1f))
                            val wobble = stored(pow(2.7182817f, tau * -6f) * cos(tau * 18f))
                            val landA = v(LAND_A)
                            val dir = stored(sign(landA + 0.001f))
                            // Stands: rocks from its landing angle back to straight. Cap: the same about 180. Falls: tips onto its side.
                            val standA = stored(landA * wobble)
                            val capA = stored(dir * 180f + (landA - dir * 180f) * wobble)
                            val fallT = stored(clamp(0f, 1f, tau / 0.32f))
                            val fallA = stored(landA + (dir * 90f - landA) * (fallT * fallT * (fallT * -2f + 3f)))
                            val r1 = stored(clamp(0f, 1f, (v(RESULT) * -1f + 1.5f) * 1000f))
                            val r2 = stored(clamp(0f, 1f, (v(RESULT) - 1.5f) * 1000f) * clamp(0f, 1f, (v(RESULT) * -1f + 2.5f) * 1000f))
                            val r3 = stored(clamp(0f, 1f, (v(RESULT) - 2.5f) * 1000f))
                            val groundA = stored(r1 * standA + r2 * capA + r3 * fallA)
                            // The egg: the bottle shakes like a fizzy drink before the cap goes.
                            val shake = stored(eggOn * clamp(0f, 1f, (et * -1f + Geyser.POP) * 1000f) * sin(et * 70f) * (et * 22f))
                            val angle = stored(active * (flying * flyAngle + (flying * -1f + 1f) * groundA) + shake)
                            // Lying on its side it rests lower: half its width instead of its pivot height.
                            val lying = stored(active * (flying * -1f + 1f) * r3 * fallT)
                            val by = stored(height * -1f + TABLE + lying * 7f)

                            // ---- Glitch: his keys by the visit's clock and the exit's (BottleGuest)
                            val visit = if (guest == null || ghostPaths == null) null else {
                                val gt = stored(now2 - v(G0) + guest.at)
                                val outSet = stored(clamp(0f, 1f, abs(v(OUT_AT)) * 1000f))
                                val xt = stored((now2 - v(OUT_AT)) * outSet + outSet - 1f)
                                val inside = stored(clamp(0f, 1f, (gt - BottleGuest.IN_AT) * 1000f) * (clamp(0f, 1f, (xt - BottleGuest.OUT_GLASS) * 1000f) * -1f + 1f))
                                val drain = stored(BottleGuestDoc.track(writer, gt, BottleGuest.DRAIN) * (BottleGuestDoc.track(writer, xt, BottleGuest.REFILL) * -1f + 1f))
                                Visit(xt, BottleGuestDoc.channels(writer, gt, xt), inside, drain)
                            }

                            // ---- the table and the shadow
                            painter.setColor(COLOR_TABLE).setStyle(Paint.Style.STROKE).setStrokeWidth(2f).commit()
                            drawLine(22f, TABLE + 1f, 238f, TABLE + 1f)
                            painter.setStyle(Paint.Style.FILL).setColor(0x73000000).commit()
                            save()
                            val shadow = stored(max(height * -0.006f + 1f, 0.25f))
                            scale(shadow.toFloat(), 1f, C, TABLE + 3f)
                            drawOval(C - 16f, TABLE + 0f, C + 16f, TABLE + 6f)
                            restore()

                            // ---- the bottle
                            save()
                            translate(C, (by + PIV).toFloat())
                            rotate(angle.toFloat(), 0f, 0f)
                            translate(0f, -PIV)
                            // Water: the part of the body below a line that stays level with the table
                            // on the ground and is flung to the base in the air.
                            save()
                            addClipPath(bodyPath)
                            val tilt = stored(flying * sin(since2 * 9f) * 6f + (flying * -1f + 1f) * angle * -1f)
                            if (visit == null) {
                                rotate(tilt.toFloat(), 0f, -23f)
                                painter.setColor(COLOR_WATER).commit()
                                drawRect(-60f, -15f, 60f, 60f)
                                painter.setColor(COLOR_SURFACE).commit()
                                drawRect(-60f, -15.8f, 60f, -14.2f)
                            } else {
                                // With Glitch the water goes into him (it sinks away as he arrives and comes back as he leaves) ...
                                save()
                                rotate(tilt.toFloat(), 0f, -23f)
                                translate(0f, (visit.drain * 17f).toFloat())
                                painter.setColor(COLOR_WATER).commit()
                                drawRect(-60f, -15f, 60f, 60f)
                                painter.setColor(COLOR_SURFACE).commit()
                                drawRect(-60f, -15.8f, 60f, -14.2f)
                                restore()
                                // ... and he sits at the bottom: a slow bob, sloshing in the flip, a squash on landing, a cheer
                                val ch = visit.ch
                                val sit = v(FORCE)
                                val fp = stored(clamp(0f, 1f, since2 / max(v(FLIGHT), 0.01f)))
                                val slosh = stored(flying * sin(fp * 6.2831855f) * sit)
                                val spring = stored(v(LANDED) * pow(2.7182817f, tau * -7f) * cos(tau * 22f) * sit)
                                val cheer = stored(v(LANDED) * clamp(0f, 1f, (tau - 0.15f) * 1000f) * clamp(0f, 1f, (tau * -1f + 1.3f) * 1000f) * sit)
                                val G = BottleGuest
                                BottleGuestDoc.ghost(
                                    writer, ghostPaths!!,
                                    x = stored(ch[G.X] - C + slosh * 4f),
                                    y = stored(ch[G.Y] - TABLE + sit * sin(clock * 2.2f) * 0.8f - flying * sit * sin(fp * PI.toFloat()) * 3f),
                                    s = stored(ch[G.S] * visit.inside),
                                    sx = stored(ch[G.SX] * (spring * 0.22f + 1f)), sy = stored(ch[G.SY] * (spring * -0.3f + 1f)),
                                    tilt = stored(ch[G.TILT] + slosh * -24f), glitch = ch[G.GLITCH], joy = stored(ch[G.JOY] + cheer),
                                    shiver = ch[G.SHIVER], clock = clock,
                                )
                                // the water's tint over him, its surface still level
                                rotate(tilt.toFloat(), 0f, -23f)
                                scale(visit.inside.toFloat(), visit.inside.toFloat(), 0f, -15f)
                                painter.setColor(G.TINT).commit()
                                drawRect(-60f, -15f, 60f, 60f)
                                painter.setColor(G.TINT_SURFACE).commit()
                                drawRect(-60f, -15.6f, 60f, -14.6f)
                            }
                            restore()
                            painter.setColor(COLOR_LINE).setStyle(Paint.Style.STROKE).setStrokeWidth(2.4f).commit()
                            drawPath(bodyPath)
                            painter.setStyle(Paint.Style.FILL).setColor(COLOR_CAP).commit()
                            save()
                            val capOn = stored(eggOn * clamp(0f, 1f, (et - Geyser.POP) * 1000f) * -1f + 1f)
                            scale(capOn.toFloat(), capOn.toFloat(), 0f, -61f)
                            drawRoundRect(-7.5f, -65f, 7.5f, -58f, 2f, 2f)
                            restore()
                            painter.setColor(0x59FFFFFF).commit()
                            drawRoundRect(-10f, -38f, -8f, -10f, 1f, 1f)
                            restore()

                            // ---- words
                            painter.setColor(COLOR_LABEL).setTextSize(20f).commit()
                            drawTextAnchored("ФЛИП", 24f, 40f, -1f, 0f, 0)
                            painter.setColor(COLOR_LINE).setTextSize(24f).commit()
                            drawTextAnchored(createTextFromFloat(state[STREAK], 3, 0, Rc.TextFromFloat.PAD_PRE_NONE), 236f, 42f, 1f, 0f, 0)
                            painter.setColor(COLOR_LABEL).setTextSize(17f).commit()
                            val best = textMerge(textCreateId("РЕКОРД "), createTextFromFloat(state[BEST], 3, 0, Rc.TextFromFloat.PAD_PRE_NONE))
                            drawTextAnchored(best, 236f, 247f, 1f, 0f, 0)
                            // The verdict shows for a moment after landing.
                            val verdict = stored(v(LANDED) * clamp(0f, 1f, (tau * -1f + 1.1f) * 1000f))
                            fun word(text: String, color: Int, k: RFloat) {
                                save()
                                val sc = stored(verdict * k)
                                scale(sc.toFloat(), sc.toFloat(), C, 82f)
                                painter.setColor(color).setTextSize(26f).commit()
                                drawTextAnchored(text, C, 82f, 0f, 0f, 0)
                                restore()
                            }
                            word("СТОИТ!", COLOR_LINE, r1)
                            word("НА КРЫШКУ!", COLOR_CAP, r2)
                            word("МИМО", COLOR_LABEL, r3)

                            if (mode == METER) {
                                // The meter: good cells green, the cap red; the marker runs while the bottle waits.
                                cells.forEachIndexed { i, kind ->
                                    painter.setColor(when (kind) { 2 -> COLOR_GOOD; 3 -> COLOR_CAPCELL; else -> COLOR_DIM }).commit()
                                    val x = METER_X + i * METER_W
                                    drawRect(x, 214f, x + METER_W - 2f, 220f)
                                }
                                if (guest != null) {
                                    // with Glitch inside every cell stands
                                    save()
                                    scale(1f, v(FORCE).toFloat(), 0f, 217f)
                                    painter.setColor(COLOR_GOOD).commit()
                                    for (i in 0 until METER_CELLS) drawRect(METER_X + i * METER_W, 214f, METER_X + i * METER_W + METER_W - 2f, 220f)
                                    restore()
                                }
                                val marker = stored(sin(clock * METER_SPEED - (PI / 2).toFloat()) * 0.5f + 0.5f)
                                val waiting = stored(v(BUSY) * -1f + 1f)
                                save()
                                translate((marker * (METER_CELLS * METER_W)).toFloat(), 0f)
                                scale(waiting.toFloat(), waiting.toFloat(), METER_X, 217f)
                                painter.setColor(COLOR_LINE).commit()
                                drawRect(METER_X - 3f, 211f, METER_X + 3f, 223f)
                                restore()
                                painter.setColor(COLOR_LABEL).setTextSize(17f).commit()
                                drawTextAnchored("НАЖМИ.", 24f, 247f, -1f, 0f, 0)
                            } else {
                                painter.setColor(COLOR_LABEL).setTextSize(17f).commit()
                                drawTextAnchored("БРОСЬ ВВЕРХ", 24f, 247f, -1f, 0f, 0)
                            }
                            restore()

                            // ---- Glitch outside the bottle: flying in, or out with the drops he shakes off
                            if (visit != null) {
                                val G = BottleGuest
                                val ch = visit.ch
                                val out = stored(visit.inside * -1f + 1f)
                                BottleGuestDoc.drops(writer, ch[G.X], ch[G.Y], stored(clamp(0f, 1f, (visit.xt - G.DROPS_AT) / G.DROPS_LEN)))
                                BottleGuestDoc.ghost(
                                    writer, ghostPaths!!, ch[G.X], ch[G.Y], stored(ch[G.S] * out), ch[G.SX], ch[G.SY],
                                    ch[G.TILT], ch[G.GLITCH], ch[G.JOY], ch[G.SHIVER], clock,
                                )
                            }

                            // ---- the easter egg: the cap pops and a geyser splashes the glass
                            Geyser.draw(writer, et, eggOn, by)
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    /** Glitch's visit as the drawing reads it: the exit's clock, his channels, inside the glass (0..1), the water gone into him. */
    private class Visit(val xt: RFloat, val ch: List<RFloat>, val inside: RFloat, val drain: RFloat)

    // ---------------------------------------------------------------- bitmaps (classic variant)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val face: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /** The bottle at height [lift] above the table, turned by [angle]; [words] under it; Glitch at [guest] when he visits. */
    fun render(
        size: Int, lift: Float, angle: Float, streak: Int, best: Int, verdict: String, verdictColor: Int, meter: Float?,
        level: BottlePhysics.Level = BottlePhysics.Level.NORMAL, guest: BottleGuest.Frame? = null,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = size * 0.17f
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), corner, corner, Path.Direction.CW) })
        c.drawColor(COLOR_BG)
        c.scale(size / SIZE, size / SIZE)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = COLOR_TABLE
        c.drawLine(22f, TABLE + 1f, 238f, TABLE + 1f, paint)
        paint.style = Paint.Style.FILL; paint.color = 0x73000000
        val sh = (1f - lift * 0.006f).coerceAtLeast(0.25f)
        c.drawOval(C - 16f * sh, TABLE, C + 16f * sh, TABLE + 6f, paint)
        c.save()
        c.translate(C, TABLE - lift + PIV)
        c.rotate(angle)
        c.translate(0f, -PIV)
        val body = outline()
        c.save()
        c.clipPath(body)
        val waterTilt = if (lift > 0.5f) 0f else -angle
        c.save()
        c.rotate(waterTilt, 0f, -23f)
        // with Glitch the water goes into him: it sinks away as he arrives and comes back as he leaves
        if (guest != null) c.translate(0f, BottleGuest.drain(guest) * 17f)
        paint.color = COLOR_WATER
        c.drawRect(-60f, -15f, 60f, 60f, paint)
        paint.color = COLOR_SURFACE
        c.drawRect(-60f, -15.8f, 60f, -14.2f, paint)
        c.restore()
        if (guest != null) BottleGuest.drawInside(c, guest, waterTilt)
        c.restore()
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.4f; paint.color = COLOR_LINE
        c.drawPath(body, paint)
        paint.style = Paint.Style.FILL; paint.color = COLOR_CAP
        c.drawRoundRect(-7.5f, -65f, 7.5f, -58f, 2f, 2f, paint)
        c.restore()
        paint.typeface = face
        paint.color = COLOR_LABEL; paint.textSize = 20f; paint.textAlign = Paint.Align.LEFT
        c.drawText("ФЛИП", 24f, 46f, paint)
        paint.color = COLOR_LINE; paint.textSize = 24f; paint.textAlign = Paint.Align.RIGHT
        c.drawText(streak.toString(), 236f, 48f, paint)
        paint.color = COLOR_LABEL; paint.textSize = 17f
        c.drawText("РЕКОРД $best", 236f, 247f, paint)
        if (verdict.isNotEmpty()) {
            paint.color = verdictColor; paint.textSize = 26f; paint.textAlign = Paint.Align.CENTER
            c.drawText(verdict, C, 90f, paint)
        }
        if (meter != null) {
            meterCells(level).forEachIndexed { i, kind ->
                val x = METER_X + i * METER_W
                // with Glitch inside every cell stands
                paint.color = if (guest?.sit == true) COLOR_GOOD else when (kind) { 2 -> COLOR_GOOD; 3 -> COLOR_CAPCELL; else -> COLOR_DIM }
                c.drawRect(x, 214f, x + METER_W - 2f, 220f, paint)
            }
            paint.color = COLOR_LINE
            val mx = METER_X + meter * METER_CELLS * METER_W
            c.drawRect(mx - 3f, 211f, mx + 3f, 223f, paint)
        }
        paint.textAlign = Paint.Align.LEFT; paint.color = COLOR_LABEL; paint.textSize = 17f
        c.drawText("НАЖМИ.", 24f, 247f, paint)
        if (guest != null) BottleGuest.drawOutside(c, guest)
        return bmp
    }

    const val VERDICT_STAND = COLOR_LINE
    const val VERDICT_CAP = COLOR_CAP
    const val VERDICT_FALL = COLOR_LABEL
}
