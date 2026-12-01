package n7.fidgetwidgets.useless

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
import androidx.compose.remote.creation.atan2
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin
import androidx.compose.remote.creation.toDeg
import n7.fidgetwidgets.engine.DocClock
import n7.fidgetwidgets.useless.UselessMotion.EGG_LEN
import n7.fidgetwidgets.useless.UselessMotion.ROUTINES
import kotlin.random.Random

/**
 * The useless machine as a Remote Compose document: tap and the lever flips on; the machine,
 * in one of its characters, flips it back off. The launcher keeps the machine's memory and plays
 * the routines from [UselessMotion]'s keys with no help from the app.
 */
object UselessScene {
    const val SIZE = 260f
    private const val C = SIZE / 2f

    /** Id of the action the document fires on a tap; the widget maps it to the app's haptics. */
    const val TOUCH_ACTION = 4270

    // ---- the remembered numbers
    private const val LAST_X = 0
    private const val LAST_Y = 1
    private const val LAST_EVT = 2
    private const val EVTC = 3
    private const val MOVED = 4
    private const val EVT_AT = 5
    private const val FRESH = 6      // 1 on the frame after a new touch landed
    private const val WARM = 7       // frames since the start, up to 10: the first touch values are stale
    private const val READY = 8      // 1 when a tap may flip the lever (it is off, the egg is over)
    private const val TAP = 9
    private const val LAST_TAP_AT = 10
    private const val NEAR = 11      // 1 when the last tap was less than STREAK_GAP ago
    private const val COUNT = 12
    private const val STREAK = 13
    private const val R = 14         // the steady "random" number of the next tap
    private const val PICK_A = 15
    private const val PICK_B = 16
    private const val ANG = 17       // 1 when the next tap makes it angry
    private const val CHOICE = 18
    private const val ROUT = 19      // the routine playing
    private const val T0 = 20        // when it started
    private const val OFF_SUM = 21   // when, into the playing routine, its lever is back off
    private const val READY_B = 22   // the other half of READY: started up, and no egg playing
    private const val OFF_AT = 23    // when its lever is back off
    private const val SL_SUM = 24    // when, into it, its lid first slams
    private const val G0 = 25      // the clock on the first frame: Glitch's visit is timed from it
    private const val SLAM = 26      // 1 once its lid has slammed shut
    private const val WAS_SLAM = 27
    private const val FLICK = 28     // 1 once its lever is off
    private const val WAS_FLICK = 29
    private const val EGG_AT = 30
    private const val WAS_EGG = 31
    private const val OH = 32        // six numbers: 1 for the routine playing, 0 for the others
    // The clock starts again from 0 every hour (docs/remote-compose-state.md). A frame after it does,
    // every stored moment moves back an hour (T0 and EGG_AT only once set: their 0 means "never").
    private const val CLK = OH + 6   // last frame's clock
    private const val WRAPH = OH + 7 // an hour's seconds on the frame the clock started again, else 0
    private const val FREE = OH + 8  // 1 when the machine takes taps: Glitch is not playing with it
    private const val STATE = OH + 9

    // ---- colours
    private const val BG = 0xFF141416.toInt()
    private const val FRONT = 0xFF24242A.toInt()
    private const val FRONT_LIGHT = 0xFF2C2C33.toInt()
    private const val TOP = 0xFF3A3A43.toInt()
    private const val LID = 0xFF41414A.toInt()
    private const val LID_UNDER = 0xFF1C1C21.toInt()
    private const val LID_EDGE = 0xFF50505A.toInt()
    private const val RIM = 0xFF57575F.toInt()
    private const val GLOVE = 0xFFF4F4F6.toInt()
    private const val GLOVE_SHADE = 0xFFD3D3DA.toInt()
    private const val ARM = 0xFF4A4A53.toInt()
    private const val RED = 0xFFE8321F.toInt()

    // Wrist of the hidden hand, where everything goes during the easter egg.
    private const val HIDE_X = 152f
    private const val HIDE_Y = 156f
    private const val SHOULDER_X = 158f
    private const val SHOULDER_Y = 178f

    /** [guest]: Glitch is visiting, this many seconds into his visit ([UselessGuest]) when the document is made. */
    fun document(profile: Profile, haptics: Boolean, homeScreen: Boolean = false, guest: Float? = null): ByteArray {
        val ids = FloatArray(STATE)
        build(profile, haptics, homeScreen, guest, null, ids)
        return build(profile, haptics, homeScreen, guest, ids.copyOf(), ids)
    }

    private fun lidPath() = Path().apply { moveTo(66f, 100f); lineTo(194f, 100f); lineTo(201f, 116f); lineTo(59f, 116f); close() }
    private fun holePath() = lidPath()

    private fun build(profile: Profile, haptics: Boolean, homeScreen: Boolean, guest: Float?, known: FloatArray?, state: FloatArray): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Useless machine"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(STATE) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            val lid = mRemoteWriter.addPathData(lidPath())
            val hole = mRemoteWriter.addPathData(holePath())
            val above = mRemoteWriter.addPathData(Path().apply { addRect(-60f, -400f, 320f, 116f, Path.Direction.CW) })
            val strip = mRemoteWriter.addPathData(Path().apply { moveTo(50f, 130f); lineTo(210f, 130f); lineTo(201f, 116f); lineTo(59f, 116f); close() })
            val ghostBody = mRemoteWriter.addPathData(UselessGuest.bodyPath())
            val ghostLit = mRemoteWriter.addPathData(UselessGuest.bodyPath(-1f, -1.2f))
            val wall = mRemoteWriter.addPathData(Path().apply { moveTo(66f, 100f); lineTo(194f, 100f); lineTo(192f, 105f); lineTo(68f, 105f); close() })
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val where = textMerge(touchX, textCreateId(";"), touchY)
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        .let { if (homeScreen) it.onClick(HostAction(TOUCH_ACTION, where)) else it }
                        .background(BG)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / SIZE, h / SIZE)
                        val clock = DocClock.clock(writer)
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        addTouch(0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS, null, null, *fingerX.toArray())
                        val formulas = formulas(state, clock, fingerX, fingerY, guest)
                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, formulas as Array<FloatArray>) {
                            if (haptics) {
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[TAP], 0.5f)
                                performHaptic(Rc.Haptic.KEYBOARD_TAP)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[FLICK], state[WAS_FLICK])
                                performHaptic(Rc.Haptic.CONTEXT_CLICK)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[SLAM], state[WAS_SLAM])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[EGG_AT], state[WAS_EGG])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                            }
                            translate(((w - s * SIZE) / 2f).toFloat(), ((h - s * SIZE) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())
                            draw(writer, state, clock, Ids(lid, hole, above, strip, wall, ghostBody, ghostLit), guest)
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    private class Ids(val lid: Int, val hole: Int, val above: Int, val strip: Int, val wall: Int, val ghostBody: Int, val ghostLit: Int)

    /** Every number's formula for the next frame; each sees only last frame's numbers, at most 32 items long. */
    private fun RemoteComposeContextAndroid.formulas(state: FloatArray, clock: RFloat, fingerX: RFloat, fingerY: RFloat, guest: Float?): Array<FloatArray?> {
        fun v(i: Int) = rf(state[i])
        val f = arrayOfNulls<FloatArray>(STATE)
        for (i in 0 until STATE) f[i] = v(i).toArray()
        fun oneHot(r: Int) = clamp(0f, 1f, abs(v(ROUT) - r.toFloat()) * -1f + 1f)

        // A new touch: an event somewhere else, or on the same spot a while after the last one.
        val evt = rf(Rc.Touch.TOUCH_EVENT_TIME)
        f[LAST_X] = fingerX.toArray()
        f[LAST_Y] = fingerY.toArray()
        f[LAST_EVT] = evt.toArray()
        f[EVTC] = clamp(0f, 1f, abs(evt - v(LAST_EVT)) * 100000f).toArray()
        f[MOVED] = clamp(0f, 1f, (abs(fingerX - v(LAST_X)) + abs(fingerY - v(LAST_Y))) * 1000f).toArray()
        f[CLK] = clock.toArray()
        f[WRAPH] = (clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * DocClock.hour).toArray()
        /** The hour a set moment in [slot] moves back by on this frame. */
        fun shift(slot: Int) = v(WRAPH) * clamp(0f, 1f, abs(v(slot)) * 1000f)
        // The hour to add to "how long ago" while the moments have not moved back yet: on the frame
        // the clock started again and on the one after.
        val back = clamp(0f, 1f, (v(CLK) - clock - 1f) * 1000f) * DocClock.hour + v(WRAPH)
        f[EVT_AT] = (v(EVT_AT) + v(EVTC) * (clock - v(EVT_AT)) - v(WRAPH)).toArray()
        f[FRESH] = (v(EVTC) * max(v(MOVED), clamp(0f, 1f, (clock - v(EVT_AT) - 0.25f) * 1000f))).toArray()
        f[WARM] = min(v(WARM) + 1f, 10f).toArray()
        f[READY] = (clamp(0f, 1f, (clock - v(OFF_AT) + v(WRAPH)) * 1000f) * clamp(0f, 1f, (clock - v(LAST_TAP_AT) - UselessMotion.GAP + v(WRAPH)) * 1000f)).toArray()
        f[READY_B] = (
            clamp(0f, 1f, (v(WARM) - 6f) * 1000f) * (clamp(0f, 1f, abs(v(EGG_AT)) * 1000f) * clamp(0f, 1f, (v(EGG_AT) + EGG_LEN - clock) * 1000f) * -1f + 1f)
            ).toArray()
        f[G0] = (v(G0) + (clamp(0f, 1f, v(WARM) * 1000f) * -1f + 1f) * (clock - v(G0)) - shift(G0)).toArray()
        // while Glitch plays with it, the machine takes no taps
        f[FREE] = (if (guest == null) rf(1f) else clamp(0f, 1f, (clock - v(G0) + back + (guest - UselessGuest.LEN)) * 1000f)).toArray()
        f[TAP] = (v(FRESH) * v(READY) * v(READY_B) * (v(TAP) * -1f + 1f) * v(FREE)).toArray()

        // The tap: count it, chain it into a streak, pick the routine (or, the twentieth in a row, the egg).
        val tap = v(TAP)
        f[LAST_TAP_AT] = (v(LAST_TAP_AT) + tap * (clock - v(LAST_TAP_AT)) - v(WRAPH)).toArray()
        f[NEAR] = clamp(0f, 1f, (clock - v(LAST_TAP_AT) - UselessMotion.STREAK_GAP + v(WRAPH)) * -1000f).toArray()
        f[COUNT] = (v(COUNT) + tap).toArray()
        val giveUp = clamp(0f, 1f, (v(STREAK) - (UselessMotion.EGG_STREAK - 1.5f)) * 1000f)
        // the streak starts over on the frame after the egg began (told by its moment having just grown, not by the clock)
        f[STREAK] = ((v(STREAK) + tap * (v(NEAR) * v(STREAK) + 1f - v(STREAK))) * clamp(0f, 1f, (v(EGG_AT) - v(WAS_EGG)) * -1000f + 1f)).toArray()
        f[EGG_AT] = (v(EGG_AT) + tap * v(NEAR) * giveUp * (clock - v(EGG_AT)) - shift(EGG_AT)).toArray()
        f[WAS_EGG] = v(EGG_AT).toArray()
        f[T0] = (v(T0) + tap * (v(NEAR) * giveUp * -1f + 1f) * (clock - v(T0)) - shift(T0)).toArray()
        f[ROUT] = (v(ROUT) + tap * (v(CHOICE) - v(ROUT))).toArray()
        val x = v(COUNT) * 0.618034f + 0.31f
        f[R] = (x - floor(x)).toArray()
        val th = UselessMotion.THRESHOLDS
        f[PICK_A] = (clamp(0f, 1f, (v(R) - th[0]) * 1000f) + clamp(0f, 1f, (v(R) - th[1]) * 1000f) + clamp(0f, 1f, (v(R) - th[2]) * 1000f)).toArray()
        f[PICK_B] = (clamp(0f, 1f, (v(R) - th[3]) * 1000f) + clamp(0f, 1f, (v(R) - th[4]) * 1000f)).toArray()
        f[ANG] = (clamp(0f, 1f, (v(STREAK) - (UselessMotion.ANGRY_STREAK - 0.5f)) * 1000f) * clamp(0f, 1f, (v(R) - 0.5f) * 1000f)).toArray()
        val pick = v(PICK_A) + v(PICK_B)
        f[CHOICE] = ((pick + v(ANG) * (pick * -1f + UselessMotion.ANGRY_ID.toFloat())) * clamp(0f, 1f, v(COUNT) * 1000f)).toArray()
        // When the playing routine flicks the lever off and slams its lid.
        for (r in ROUTINES.indices) f[OH + r] = oneHot(r).toArray()
        fun sumOf(value: (UselessMotion.Routine) -> Float): RFloat {
            var acc: RFloat = v(OH) * value(ROUTINES[0])
            for (r in 1 until ROUTINES.size) acc = acc + v(OH + r) * value(ROUTINES[r])
            return acc
        }
        f[OFF_SUM] = sumOf { it.offAt }.toArray()
        f[OFF_AT] = (v(T0) + v(OFF_SUM) - shift(T0)).toArray()   // moves back on the same frame as T0
        f[SL_SUM] = sumOf { it.slams.firstOrNull() ?: 99f }.toArray()
        // (FLICK is 1 by then: every routine flicks the lever before its lid slams; it also says a routine was ever played)
        f[SLAM] = (clamp(0f, 1f, (clock - v(T0) - v(SL_SUM) + back) * 1000f) * v(FLICK)).toArray()
        f[WAS_SLAM] = v(SLAM).toArray()
        f[FLICK] = (clamp(0f, 1f, (clock - v(OFF_AT) + back) * 1000f) * clamp(0f, 1f, abs(v(T0)) * 1000f)).toArray()
        f[WAS_FLICK] = v(FLICK).toArray()

        val long = f.withIndex().filter { (it.value?.size ?: 99) > 32 }.map { "${it.index}:${it.value?.size}" }
        check(long.isEmpty()) { "formulas too long: $long" }
        return f
    }

    private fun fill(c: RemoteComposeContextAndroid, color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()

    private fun smooth(c: RemoteComposeContextAndroid, x: RFloat): RFloat = with(c) {
        val t = rf(x.toFloat())
        rf((t * t * (t * -2f + 3f)).toFloat())
    }

    /** Sums of many terms, kept short: a formula may hold only so many items. */
    private fun sum(c: RemoteComposeContextAndroid, terms: List<RFloat>, base: Float = 0f): RFloat = with(c) {
        var acc: RFloat? = null
        terms.chunked(6).forEach { chunk ->
            var part: RFloat = chunk[0]
            for (i in 1 until chunk.size) part = part + chunk[i]
            val stored = rf(part.toFloat())
            acc = if (acc == null) stored else rf((acc!! + stored).toFloat())
        }
        rf(((acc ?: rf(0f)) + base).toFloat())
    }

    /** One channel of the pose, of every routine blended by which one is playing. */
    private class Pose(val lid: RFloat, val wx: RFloat, val wy: RFloat, val angle: RFloat, val lever: RFloat, val eyes: RFloat, val shake: RFloat)

    private fun pose(c: RemoteComposeContextAndroid, state: FloatArray, clock: RFloat, back: RFloat): Pose = with(c) {
        val t0 = rf(state[T0])
        // Before the first tap nothing plays: its time is far past the end.
        val tau = rf((clock - t0 + back + (clamp(0f, 1f, abs(t0) * 1000f) * -1f + 1f) * 1000f).toFloat())
        val rout = rf(state[ROUT])
        val channels = Array(7) { ArrayList<RFloat>() }
        ROUTINES.forEachIndexed { r, routine ->
            val ks = routine.keys
            val steps = (1 until ks.size).map { i ->
                val a = ks[i - 1].t
                val d = ks[i].t - a
                smooth(c, clamp(0f, 1f, (tau - a) / d))
            }
            fun values(k: UselessMotion.Key) = floatArrayOf(k.lid, k.wx, k.wy, k.angle, k.lever, k.eyes, k.shake)
            val oh = rf(clamp(0f, 1f, abs(rout - r.toFloat()) * -1f + 1f).toFloat())
            for (ch in 0 until 7) {
                val terms = ArrayList<RFloat>()
                for (i in 1 until ks.size) {
                    val delta = values(ks[i])[ch] - values(ks[i - 1])[ch]
                    if (delta != 0f) terms += steps[i - 1] * delta
                }
                val value = if (terms.isEmpty()) rf(values(ks[0])[ch]) else sum(c, terms, values(ks[0])[ch])
                channels[ch] += rf((oh * value).toFloat())
            }
        }
        val out = channels.map { sum(c, it) }
        Pose(out[0], out[1], out[2], out[3], out[4], out[5], out[6])
    }

    /** A [UselessGuest.Track] at time [t], as formulas. */
    private fun track(c: RemoteComposeContextAndroid, t: RFloat, track: UselessGuest.Track): RFloat = with(c) {
        val pts = track.pts
        val terms = (1 until pts.size).filter { pts[it].second != pts[it - 1].second }.map { i ->
            val (a, va) = pts[i - 1]; val (b, vb) = pts[i]
            rf((smooth(c, clamp(0f, 1f, (t - a) / (b - a))) * (vb - va)).toFloat())
        }
        if (terms.isEmpty()) rf(pts[0].second) else sum(c, terms, pts[0].second)
    }

    /** Glitch in the machine's stuff (see [UselessGuest.draw], the same drawing for the classic picture). */
    private fun ghost(c: RemoteComposeContextAndroid, t: RFloat, on: RFloat, clock: RFloat, lidOpen: RFloat, ids: Ids) = with(c) {
        val G = UselessGuest
        fun g(i: Int) = track(c, t, G.GHOST[i])
        val a = rf((g(G.ALPHA) * on).toFloat())
        val gx = g(G.GX)
        val gy = rf((g(G.GY) - abs(sin(clock * 9f)) * 3f * g(G.JOY)).toFloat())
        val glitch = g(G.GLITCH)
        // his shadow on the box's top
        val over = rf((clamp(0f, 1f, (gx - 56f) / 8f) * clamp(0f, 1f, (gx * -1f + 204f) / 8f) * a).toFloat())
        save()
        translate(gx.toFloat(), 123.2f)
        scale((over * 13f).toFloat(), over.toFloat())
        fill(c, 0x40000000); drawOval(-1f, -1.7f, 1f, 1.7f)
        restore()
        save()
        translate(gx.toFloat(), gy.toFloat())
        rotate((g(G.TILT) + sin(clock * 31f) * 7f * g(G.SHIVER)).toFloat(), 0f, 0f)
        val sc = ((a * 0.4f + 0.6f) * clamp(0f, 1f, a * 1000f - 10f)).toFloat()
        scale(sc, sc)
        for (k in 3 downTo 0) {
            val bx = rf((sin(clock * 3.2f - k * 0.9f) * (G.UNIT * 0.1f * (k + 1)) + G.TAIL_X[k] + sin(clock * 61f + k * 5.1f) * (G.UNIT * 0.7f) * glitch).toFloat())
            val y = G.BOTTOM + 0.12f * G.UNIT + k * 0.3f * G.UNIT
            val w = G.TAIL_W[k]
            save()
            translate(bx.toFloat(), 0f)
            fill(c, G.SHADE); drawRoundRect(-w / 2f + 0.5f, y + 0.6f, w / 2f + 0.5f, y + 2.6f, 1f, 1f)
            fill(c, G.WHITE); drawRoundRect(-w / 2f, y, w / 2f, y + 2f, 1f, 1f)
            restore()
        }
        val warm = rf((lidOpen * clamp(0f, 1f, abs(gx - 130f) / -50f + 1f)).toFloat())
        for (i in 0 until 4) {
            save()
            clipRect(-30f, G.BANDS[i], 30f, G.BANDS[i + 1])
            translate((sin(clock * 61f + i * 7.3f) * (G.UNIT * 0.8f) * glitch).toFloat(), 0f)
            addClipPath(ids.ghostBody)
            fill(c, G.SHADE); drawRect(-20f, -20f, 20f, 20f)
            fill(c, G.WHITE); drawPath(ids.ghostLit)
            fill(c, G.GROOVE)
            for (y in G.GROOVES) drawRect(-20f, y, 20f, y + 0.6f)
            fill(c, 0xCCFFFFFF.toInt()); drawOval(-7.5f, -7.5f, -2.5f, -4.5f)
            save(); scale(warm.toFloat(), warm.toFloat(), 0f, 10f); fill(c, 0x66FFD08A); drawOval(-14f, 4f, 14f, 16f); restore()
            restore()
        }
        // eyes: dark capsules with a glint, a blink now and then; a small mouth
        save()
        translate((sin(clock * 61f + 2 * 7.3f) * (G.UNIT * 0.8f) * glitch).toFloat(), 0f)
        val ey = G.TOP + G.UNIT * 1.05f; val ew = G.UNIT * 0.24f; val eh = G.UNIT * 0.42f
        val open = rf((clamp(0f, 1f, ((clock + 1f) % 3.9f - 0.14f) * 1000f) * 0.85f + 0.15f).toFloat())
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * G.UNIT * 0.38f
            save()
            scale(1f, open.toFloat(), ex, ey)
            fill(c, G.EYE); drawRoundRect(ex - ew / 2f, ey - eh / 2f, ex + ew / 2f, ey + eh / 2f, ew / 2f, ew / 2f)
            fill(c, G.WHITE); drawCircle(ex - ew * 0.15f, ey - eh * 0.2f, ew * 0.2f)
            restore()
        }
        fill(c, G.EYE); drawRoundRect(-G.UNIT * 0.09f, G.TOP + G.UNIT * 1.4f, G.UNIT * 0.09f, G.TOP + G.UNIT * 1.45f, 0.6f, 0.6f)
        restore()
        restore()
    }

    private fun draw(c: RemoteComposeContextAndroid, state: FloatArray, clock: RFloat, ids: Ids, guest: Float?) = with(c) {
        // The clock has just started its hour again and the stored moments have not moved back yet
        // (the frame it happens on, and the one after): the hour to add to "how long ago".
        val back = rf((clamp(0f, 1f, (rf(state[CLK]) - clock - 1f) * 1000f) * DocClock.hour + rf(state[WRAPH])).toFloat())
        val p0 = pose(c, state, clock, back)
        // Glitch's visit: the machine plays his pantomime's keys instead of its routine
        val gt = rf((clock - rf(state[G0]) + back + (guest ?: 0f)).toFloat())
        val duelOn = if (guest == null) rf(0f) else rf((clamp(0f, 1f, gt * 1000f) * clamp(0f, 1f, (gt * -1f + UselessGuest.LEN) * 1000f) * clamp(0f, 1f, rf(state[WARM]) * 1000f)).toFloat())
        val p = if (guest == null) p0 else {
            val m = UselessGuest.MACHINE.map { track(c, gt, it) }
            fun mix(a: RFloat, b: RFloat) = rf((a + (b - a) * duelOn).toFloat())
            Pose(mix(p0.lid, m[0]), mix(p0.wx, m[1]), mix(p0.wy, m[2]), mix(p0.angle, m[3]), mix(p0.lever, m[4]), mix(p0.eyes, m[5]), mix(p0.shake, m[6]))
        }
        val eggAt = rf(state[EGG_AT])
        val et = rf((clock - eggAt + back).toFloat())
        val eggOn = rf((clamp(0f, 1f, et * 1000f) * clamp(0f, 1f, (et * -1f + EGG_LEN) * 1000f) * clamp(0f, 1f, abs(eggAt) * 1000f)).toFloat())
        val calm = rf((eggOn * -1f + 1f).toFloat())
        val bang = rf(clamp(0f, 1f, (et - 0.2f) * 1000f).toFloat())

        // In the egg the hand stays in, the lever snaps off at the bang, the box swells and bounces.
        val wx = rf((p.wx * calm + eggOn * HIDE_X).toFloat())
        val wy = rf((p.wy * calm + eggOn * HIDE_Y).toFloat())
        val lever = rf((p.lever * calm + eggOn * (bang * -2f + 1f)).toFloat())
        val swell = rf((smooth(c, clamp(0f, 1f, et / 0.2f)) * -0.07f * (bang * -1f + 1f)).toFloat())
        val late = rf((et - 0.2f).toFloat())
        val wobble = rf((sin(late * 20f) * pow(2.7182817f, min(late * -6f, 0f)) * 0.06f * bang).toFloat())
        val squash = rf(((swell + wobble) * eggOn + 1f).toFloat())
        val landT = rf((et - 3.45f).toFloat())
        val landing = rf((clamp(0f, 1f, landT * 1000f) * clamp(0f, 1f, (landT * -1f + 0.25f) * 1000f) * eggOn).toFloat())
        val shakeAmt = rf((p.shake * calm + eggOn * (bang * -1f + 1f) * 2.5f + landing * 2.5f).toFloat())
        val shakeX = rf((sin(clock * 70f) * shakeAmt).toFloat())

        // ---- the counter
        painter.setColor(0xFF8A8A93.toInt()).setStyle(Paint.Style.FILL).setTextSize(20f).commit()
        drawTextAnchored("БЕСПОЛЕЗНО", 24f, 40f, -1f, 0f, 0)
        painter.setColor(0xFFF4F4F5.toInt()).setTextSize(24f).commit()
        drawTextAnchored(createTextFromFloat(state[COUNT], 4, 0, Rc.TextFromFloat.PAD_PRE_NONE), 236f, 42f, 1f, 0f, 0)

        // ---- shadow on the table
        fill(c, 0x33000000); drawOval(18f, 210f, 242f, 234f)
        fill(c, 0x80000000.toInt()); drawOval(38f, 214f, 222f, 228f)

        save()
        translate(shakeX.toFloat(), 0f)
        scale(1f, squash.toFloat(), C, 216f)

        // ---- the box: front, top, the hole with its inner wall and a warm light inside
        fill(c, FRONT); drawRoundRect(50f, 128f, 210f, 216f, 10f, 10f)
        fill(c, FRONT_LIGHT); drawRoundRect(50f, 128f, 210f, 168f, 10f, 10f)
        fill(c, FRONT); drawRect(50f, 160f, 210f, 170f)
        fill(c, 0x24000000); drawRect(50f, 140f, 58f, 208f); drawRect(202f, 140f, 210f, 208f)
        fill(c, 0x30000000); drawRoundRect(50f, 204f, 210f, 216f, 10f, 10f)
        fill(c, 0xFF1C1C21.toInt()); drawRoundRect(88f, 176f, 172f, 195f, 4f, 4f)
        painter.setColor(0xFF6A6A73.toInt()).setTextSize(10f).commit()
        drawTextAnchored("НЕ  ТРОГАТЬ", C, 185.5f, 0f, 0f, 0)
        fill(c, TOP); drawPath(ids.strip)
        fill(c, RIM); drawRect(52f, 129.2f, 208f, 130.4f)
        fill(c, 0xFF4A4A54.toInt()); drawRect(54f, 131f, 206f, 132.2f)
        fill(c, 0xFF060607.toInt()); drawPath(ids.hole)
        fill(c, 0xFF18181C.toInt()); drawPath(ids.wall)

        val lidOpen = rf(p.lid.toFloat())
        save()
        addClipPath(ids.hole)
        save()
        scale((lidOpen * calm + eggOn).toFloat(), (lidOpen * calm + eggOn).toFloat(), C, 112f)
        fill(c, 0x2EFFB347); drawOval(70f, 100f, 190f, 124f)
        fill(c, 0x66FFD08A); drawOval(106f, 105f, 154f, 117f)
        restore()
        // Eyes peeping out, looking at the lever; now and then a blink.
        val blink = rf((clamp(0f, 1f, (sin(clock * 1.3f) - 0.985f) * 1000f) * -0.85f + 1f).toFloat())
        val eyes = rf((p.eyes * calm).toFloat())
        val look = rf((sin(lever * 0.62f) * 2.4f).toFloat())
        for (ex in floatArrayOf(114f, 146f)) {
            save()
            scale(eyes.toFloat(), (eyes * blink).toFloat(), ex, 111f)
            fill(c, 0xFFF4F4F5.toInt()); drawOval(ex - 6.5f, 106.8f, ex + 6.5f, 115.2f)
            save()
            translate(look.toFloat(), 0f)
            fill(c, 0xFF060607.toInt()); drawCircle(ex, 111.5f, 2.5f)
            fill(c, 0xCCFFFFFF.toInt()); drawCircle(ex - 0.8f, 110.6f, 0.8f)
            restore()
            restore()
        }
        restore()

        // ---- the lid, on its hinge at the back: its front edge rises, past upright we see its underside
        val keep = rf((eggOn * bang * clamp(0f, 1f, (et * -1f + 3.1f) * 1000f) * -1f + 1f).toFloat())
        val angle = rf((lidOpen * calm * 1.92f).toFloat())
        val fy = rf((cos(angle) * 16f - sin(angle) * 34f + 100f).toFloat())
        val k = rf(((fy - 100f) / 16f).toFloat())
        val drop = rf(((pow(clamp(0f, 1f, (et - 3.1f) / 0.35f) * -1f + 1f, 3f)) * -120f * eggOn * clamp(0f, 1f, (et - 3.1f) * 1000f)).toFloat())
        save()
        translate(0f, drop.toFloat())
        scale(keep.toFloat(), keep.toFloat(), C, 100f)
        save(); scale(1f, max(k, 0f).toFloat(), C, 100f); fill(c, LID); drawPath(ids.lid); restore()
        save(); scale(1f, min(k, 0f).toFloat(), C, 100f); fill(c, LID_UNDER); drawPath(ids.lid); restore()
        save(); translate(0f, fy.toFloat()); fill(c, LID_EDGE); drawRect(59f, 0f, 201f, 3.5f); fill(c, 0xFF63636E.toInt()); drawRect(60f, 0f, 200f, 0.9f); restore()
        fill(c, 0xFF5E5E68.toInt()); drawRoundRect(78f, 97.5f, 92f, 102.5f, 2f, 2f); drawRoundRect(168f, 97.5f, 182f, 102.5f, 2f, 2f)
        restore()

        // ---- the hand comes up out of the hole: an arm with a white glove; and in the egg, the white flag
        save()
        addClipPath(ids.above)
        val dx = rf((wx - SHOULDER_X).toFloat())
        val dy = rf((wy - SHOULDER_Y).toFloat())
        val len = rf(pow(dx * dx + dy * dy + 0.01f, 0.5f).toFloat())
        save()
        translate(SHOULDER_X, SHOULDER_Y)
        rotate(toDeg(atan2(dy, dx)).toFloat(), 0f, 0f)
        scale(len.toFloat(), 1f)
        fill(c, ARM); drawRect(0f, -4.5f, 1f, 4.5f)
        fill(c, 0xFF6C6C76.toInt()); drawRect(0f, -4.5f, 1f, -2.6f)
        restore()
        save()
        translate(wx.toFloat(), wy.toFloat())
        rotate((p.angle * calm + eggOn * -90f).toFloat(), 0f, 0f)
        fill(c, 0xFFDADAE0.toInt()); drawRoundRect(-10f, -7.5f, -3f, 7.5f, 2.5f, 2.5f)
        fill(c, GLOVE_SHADE); drawCircle(0.8f, 1.4f, 7.6f)
        fill(c, GLOVE); drawCircle(-0.4f, -0.6f, 7f)
        fill(c, GLOVE_SHADE); drawRoundRect(3f, -1.6f, 16.5f, 3f, 2.4f, 2.4f)
        fill(c, GLOVE); drawRoundRect(3f, -2.9f, 16.5f, 1.8f, 2.4f, 2.4f)
        fill(c, 0xFFE9E9EE.toInt()); drawCircle(5f, 4.4f, 2.6f); drawCircle(1.5f, 5.6f, 2.4f)
        fill(c, 0xFFE9E9EE.toInt()); drawRoundRect(-2f, -10f, 5f, -5f, 2.4f, 2.4f)
        fill(c, 0xCCFFFFFF.toInt()); drawOval(-5f, -5.5f, 0.5f, -2f)
        restore()
        // The white flag of surrender: up, waving, and down again.
        val rise0 = rf((smooth(c, clamp(0f, 1f, (et - 0.35f) / 0.5f)) * (smooth(c, clamp(0f, 1f, (et - 2.6f) / 0.4f)) * -1f + 1f) * eggOn).toFloat())
        val rise = if (guest == null) rise0 else rf((rise0 + track(c, gt, UselessGuest.GHOST[UselessGuest.FLAG]) * duelOn).toFloat())
        save()
        translate(C, (rise * -80f + 118f).toFloat())
        fill(c, 0xFFBDBDC4.toInt()); drawRect(-1.3f, 0f, 1.3f, 90f)
        fill(c, 0xFFE6E6EC.toInt()); drawCircle(0f, -1f, 2.4f)
        for (i in 0 until 8) {
            val x0 = i * 5f
            save()
            translate(0f, (sin(et * -11f + x0 * 0.18f) * (3f * x0 / 40f)).toFloat())
            fill(c, if (i % 2 == 0) 0xFFF4F4F5.toInt() else 0xFFE1E1E7.toInt())
            drawRect(1.3f + x0, 1f, 6.4f + x0, 25f)
            restore()
        }
        restore()
        restore()

        // ---- the lever on its metal plate
        fill(c, 0xFF2A2A31.toInt()); drawRoundRect(114f, 119f, 146f, 129f, 3f, 3f)
        fill(c, 0xFF4C4C56.toInt()); drawRect(116f, 119.3f, 144f, 120.3f)
        fill(c, 0xFF6E6E78.toInt()); drawCircle(118.5f, 124.5f, 1.3f); drawCircle(141.5f, 124.5f, 1.3f)
        save()
        translate(C, 124f)
        rotate((lever * 35.5f).toFloat(), 0f, 0f)
        fill(c, 0xFFC4C5CD.toInt()); drawRect(-2.2f, -22f, 2.2f, 0f)
        fill(c, 0xFF8E8F98.toInt()); drawRect(0.7f, -22f, 2.2f, 0f)
        fill(c, 0xFFB01F12.toInt()); drawCircle(0.4f, -21.4f, 6.2f)
        fill(c, RED); drawCircle(0f, -22f, 5.8f)
        fill(c, 0xFFFF6A4D.toInt()); drawCircle(-1f, -23.2f, 3.8f)
        fill(c, 0xFFFFFFFF.toInt()); drawCircle(-2.2f, -24.8f, 1.5f)
        restore()
        fill(c, 0xFF17171B.toInt()); drawOval(126f, 122.4f, 134f, 125.6f)

        // Puffs of dust where the lid slams.
        val puff = rf((shakeAmt * 1.6f).toFloat())
        fill(c, 0x8C5A5A63.toInt())
        for (pt in arrayOf(floatArrayOf(60f, 115f), floatArrayOf(200f, 115f), floatArrayOf(72f, 110f), floatArrayOf(188f, 110f))) {
            save()
            translate(pt[0], pt[1])
            scale(puff.toFloat(), puff.toFloat())
            drawCircle(0f, 0f, 1f)
            restore()
        }
        restore()
        if (guest != null) ghost(c, gt, duelOn, clock, lidOpen, ids)

        // ---- the egg: the lid flies off at the viewer, confetti bursts out
        val u = rf((pow(clamp(0f, 1f, (et - 0.2f) / 1.1f) * -1f + 1f, 3f) * -1f + 1f).toFloat())
        val flying = rf((eggOn * bang * clamp(0f, 1f, (u * -1f + 0.995f) * 1000f)).toFloat())
        val grow = rf(((u * 3.2f + 1f) * flying).toFloat())
        save()
        translate(C, (u * -170f + 108f).toFloat())
        scale(grow.toFloat(), (grow * cos(u * 9.4f)).toFloat())
        translate(-C, -108f)
        fill(c, LID); drawPath(ids.lid)
        fill(c, LID_EDGE); drawRect(59f, 116f, 201f, 119.5f)
        restore()
        val colors = intArrayOf(0xFFFF4533.toInt(), 0xFFFFD34D.toInt(), 0xFF4DD9FF.toInt(), 0xFF7CFF8A.toInt(), 0xFFF4F4F5.toInt())
        val rnd = Random(9)
        for (i in 0 until 36) {
            val vx = (rnd.nextFloat() - 0.5f) * 300f
            val vy = -260f - rnd.nextFloat() * 260f
            val z = rnd.nextFloat()
            val spin = (rnd.nextFloat() - 0.5f) * 800f
            val flip = 4f + rnd.nextFloat() * 8f
            val delay = 0.2f + rnd.nextFloat() * 0.15f
            val t = rf(max(et - delay, 0f).toFloat())
            val on = rf((eggOn * clamp(0f, 1f, (et - delay) * 1000f)).toFloat())
            val sc = rf(((t * (z * 1.4f) + 1f) * on).toFloat())
            save()
            translate((t * vx + C).toFloat(), (t * t * 420f + t * vy + 108f).toFloat())
            rotate((t * spin).toFloat(), 0f, 0f)
            scale((cos(t * flip) * sc).toFloat(), sc.toFloat())
            fill(c, colors[i % colors.size]); drawRect(-3.2f, -1.8f, 3.2f, 1.8f)
            fill(c, 0x55FFFFFF); drawRect(-3.2f, -1.8f, 3.2f, -0.6f)
            restore()
        }
    }
}
