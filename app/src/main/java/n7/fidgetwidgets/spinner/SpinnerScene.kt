package n7.fidgetwidgets.spinner

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.core.operations.ConditionalOperations
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.abs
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
import n7.fidgetwidgets.spinner.SpinnerRide.U

/**
 * The fidget spinner, drawn twice from the same numbers: into a bitmap (classic variant) and as
 * a Remote Compose document that the finger turns directly inside the launcher.
 * Sizes are in design units of a [SIZE] x [SIZE] card and are scaled to the real widget.
 */
object SpinnerScene {
    const val SIZE = 260f
    private const val C = SIZE / 2f

    private const val REACH = 84f

    /** Fastest spin, degrees per second, and the share of speed friction takes per second. */
    const val MAX_SPEED = 3600f
    const val FRICTION = 0.55f
    /** Constant braking, degrees per second each second: ends the spin instead of a long crawl. */
    const val DRY_FRICTION = 45f
    /** Furthest a dragging finger can turn in one frame, degrees; more means a new touch. */
    private const val MAX_TURN = 60f

    // ---------------------------------------------------------------- classic: bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [ghost]: Glitch riding it (or leaving it), [clock] seconds for his idle motion. */
    fun render(size: Int, angle: Float, blades: Int, ghost: SpinnerRide.Pose? = null, clock: Float = 0f, skin: SpinnerSkin = SpinnerSkin.ALL[0]): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = size * 0.17f
        c.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), corner, corner, Path.Direction.CW)
        })
        c.drawColor(skin.bg)
        c.scale(size / SIZE, size / SIZE)
        c.save()
        c.rotate(angle, C, C)
        paint.style = Paint.Style.FILL
        val step = 360f / blades
        for (i in 0 until blades) {
            c.save()
            c.rotate(i * step, C, C)
            for (s in skin.arm) { paint.color = s.color; c.drawRect(C - s.half, C - REACH, C + s.half, C, paint) }
            c.restore()
        }
        for (i in 0 until blades) {
            c.save()
            c.rotate(i * step, C, C)
            disc(c, C - REACH, skin.weight, skin.glint, angle + i * step)
            c.restore()
        }
        disc(c, C, skin.hub, skin.glint, angle)
        c.restore()
        if (ghost != null) SpinnerGuest.draw(c, ghost, clock)
        return bmp
    }

    /** [turned]: how far the disc is turned; the sheen is turned back by as much, so the light stays where it is. */
    private fun disc(c: Canvas, y: Float, rings: List<SpinnerSkin.Ring>, glint: Int, turned: Float) {
        for (r in rings) { paint.color = r.color; c.drawCircle(C, y, r.r, paint) }
        if (glint == 0) return
        val g = SpinnerSkin.GLINT_R
        c.save()
        c.rotate(-turned, C, y)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = glint
        c.drawArc(C - g, y - g, C + g, y + g, 205f, 57f, false, paint)
        paint.color = faint(glint)
        c.drawArc(C - g, y - g, C + g, y + g, 40f, 30f, false, paint)
        paint.style = Paint.Style.FILL
        c.restore()
    }

    /** The light thrown back from below: the sheen's colour at a third of its strength. */
    private fun faint(color: Int) = ((color ushr 24) / 3 shl 24) or (color and 0xFFFFFF)

    // ---------------------------------------------------------------- Android 16+: document

    /**
     * Glitch rides this document ([SpinnerRide]): [at] seconds into his visit when it is made (a document rebuilt
     * mid-visit goes on from there), [touchedAt] the visit's last touch the app knows of (he stays [SpinnerRide.IDLE]
     * after it), [seatAdd] which blade he sits on (added to the spinner's angle, see [SpinnerRide.seatAdd]).
     */
    class Guest(val at: Float, val touchedAt: Float, val seatAdd: Float)

    /**
     * The spinner as a document the finger turns: dragging around the centre rotates it either
     * way with the speed of the hand, letting go lets it coast on its inertia until friction
     * stops it, and with [haptics] the launcher ticks once for every blade that passes the top. The app is not involved at all.
     * [offset]: degrees the blades stand turned at the start (where the last document left them at rest).
     */
    fun document(profile: Profile, blades: Int, haptics: Boolean, homeScreen: Boolean = false, offset: Float = 0f, guest: Guest? = null, skin: SpinnerSkin = SpinnerSkin.ALL[0]): ByteArray {
        // Built twice: the first pass only finds out which ids the memory's numbers get,
        // the second uses them so that every number starts each frame from its own last value.
        val ids = FloatArray(if (guest == null) STATE else GUEST_STATE)
        build(profile, blades, haptics, homeScreen, offset, guest, skin, null, ids)
        return build(profile, blades, haptics, homeScreen, offset, guest, skin, ids.copyOf(), ids)
    }

    private const val STATE = 20

    // ---- the easter egg: keep it spinning flat out and it overheats into a hyperjump
    private const val HEAT = 14       // grows while it spins faster than HOT_SPEED, cools below it
    private const val TRIG = 15
    const val EGG_AT = 16
    private const val EGG_ON = 17
    private const val WAS_ON = 18
    private const val AGE = 19        // seconds since the egg began (kept right when the clock starts its hour again)
    private const val HOT_SPEED = 1100f
    private const val HEAT_NEEDED = 0.9f
    private const val EGG_LEN = BlackHole.LEN

    // ---- Glitch's ride (only in a visit's document): the few moments it must remember
    const val ANGLE = 0
    const val SPEED = 1
    const val G0 = 20       // the clock on the first frame: the visit is timed from it
    const val EXT = 21      // the visit's second of the last touch while he rides (he stays IDLE after it)
    const val FLUNG = 22    // the visit's second a fast spin blew him off; 0 while it has not
    const val FA = 23       // his blade's angle at that moment
    const val FS = 24       // and the way it turned: +1 / -1
    const val WAVE = 25     // the visit's second of the last touch at him (he waves); 0: never
    private const val GUEST_STATE = 26

    /** Id of the action the document fires when a finger takes hold of the spinner. */
    const val GRAB_ACTION = 4243
    /** Id of the action fired when the finger lets go: carries "speed;angle" (and in a visit ";flung") for the app. */
    const val RELEASE_ACTION = 4244

    private fun build(profile: Profile, blades: Int, haptics: Boolean, homeScreen: Boolean, offset: Float, guest: Guest?, skin: SpinnerSkin, known: FloatArray?, state: FloatArray): ByteArray {
        // Ask for the display's full frame rate; by default the player draws about 30 frames a second.
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Spinner"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 120),
            // While a finger is on the widget, keep the launcher from taking the gesture
            // (a swipe down would otherwise open the notification shade, sideways would change page).
        )
        val total = state.size
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            // The launcher drops the document's haptics. When the finger lets go, the document tells
            // the app how fast it is spinning and where it stands, and the app plays the blade ticks
            // of the coast with the same friction as here (see SpinnerWidget.released). In a visit it also
            // says whether the spin blew Glitch off, so the app sends him home.
            val speedText = createTextFromFloat(state[1], 6, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val angleText = createTextFromFloat(state[0], 7, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val spinMeta = if (guest == null) textMerge(speedText, textCreateId(";"), angleText) else
                textMerge(textMerge(speedText, textCreateId(";"), angleText), textCreateId(";"), createTextFromFloat(state[FLUNG], 3, 2, Rc.TextFromFloat.PAD_PRE_NONE))
            // The launcher re-creates the memory on every frame from these start formulas, so
            // each number's start formula is the number itself: that is what makes it last.
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(total) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            val ghostBody = if (guest != null) mRemoteWriter.addPathData(SpinnerGuest.bodyDoc()) else 0
            val ghostLit = if (guest != null) mRemoteWriter.addPathData(SpinnerGuest.bodyDoc(-1f, -1.2f)) else 0
            val spiral = if (guest != null) mRemoteWriter.addPathData(SpinnerGuest.spiralDoc()) else 0
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        // The launcher drops the document's own haptics; this tells the app that a
                        // finger took hold, and the app clicks (see TapHapticService). A drag is no
                        // click, so it has to be the touch down; where it landed does not matter here.
                        // (Always on the home screen: the app also notes every touch for Glitch's visits.)
                        .let { if (homeScreen) it.onTouchDown(HostAction(GRAB_ACTION)).onClick(HostAction(RELEASE_ACTION, spinMeta)) else it }
                        .background(skin.bg)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()

                        // One "particle" is the spinner's memory: the launcher keeps these numbers
                        // between frames and recomputes each from the previous frame's values.
                        // A formula here may be at most 32 items long, hence the many small ones.
                        val angle = rf(state[0])
                        val speed = rf(state[1])
                        val lastFinger = rf(state[2])
                        val moved = rf(state[3])   // finger's turn around the centre in the last frame, degrees
                        val held = rf(state[4])    // 1 while the finger drags the spinner, 0 while it coasts
                        val go = rf(state[5])      // 0 when the finger landed somewhere new: that stops the spinner
                        val blade = rf(state[6])

                        // The frame time is measured here too: the clock now minus the clock last frame.
                        val lastClock = rf(state[8])
                        val follow = rf(state[10])  // turns the finger's move per frame into speed
                        val keep = rf(state[11])    // share of speed left after a frame of friction
                        val clock = DocClock.clock(writer)
                        val frame = clamp(0.002f, 0.05f, clock - lastClock)
                        // The clock starts again from 0 every hour: 1 on that frame. The egg's stored moment
                        // then moves back an hour with it, so "how long ago" never goes below 0.
                        val wrap = clamp(0f, 1f, (lastClock - clock - 1f) * 1000f)
                        // Direction from the widget's centre to the finger, in degrees. It has to be
                        // read inside the memory's formulas: a value stored outside them goes stale.
                        val cx = rf((w / 2f).toFloat())
                        val cy = rf((h / 2f).toFloat())
                        val fingerNow = toDeg(atan2(rf(Rc.Touch.POSITION_Y) - cy, rf(Rc.Touch.POSITION_X) - cx))
                        val finger = rf(state[12])
                        val brake = rf(state[13])   // speed that dry friction takes per frame: makes it stop for good
                        // The launcher only sends touches to documents that have a touch value, so
                        // keep one; its own result is not used.
                        addTouch(
                            0f, Float.NaN, 360f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS,
                            null, null, *fingerNow.toArray(),
                        )

                        val ride = guest?.let { Ride(writer, state, clock, wrap, offset, it) }

                        val turn = abs(((finger - lastFinger + 540f) % 360f) - 180f)
                        val step = 360f / blades
                        val f = arrayOf(
                            // Coasting uses the time that really passed since the last frame, so uneven
                            // frames do not show as stutter.
                            (angle + held * moved + (held * -1f + 1f) * speed * clamp(0f, 0.05f, clock - lastClock)).toArray(),
                            // Held: speed follows the finger. Free: friction eats a share of it every frame.
                            clamp(
                                -MAX_SPEED, MAX_SPEED,
                                go * (held * (speed * 0.6f + moved * follow) + (held * -1f + 1f) * (speed * keep - brake)),
                            ).toArray(),
                            finger.toArray(),
                            (((finger - lastFinger + 540f) % 360f) - 180f).toArray(),
                            // Moved, but no further than a finger can go in one frame.
                            clamp(0f, 1f, min(turn, turn * -1f + MAX_TURN) * 1000f).toArray(),
                            (clamp(0f, 1f, (turn - MAX_TURN) * 1000f) * -1f + 1f).toArray(),
                            floor(angle / step).toArray(),
                            blade.toArray(),
                            clock.toArray(),
                            frame.toArray(),
                            (rf(0.4f) / frame).toArray(),
                            (frame * -FRICTION + 1f).toArray(),
                            fingerNow.toArray(),
                            // In a visit, Glitch's ride turns it by itself: a push that holds CRUISE against the friction.
                            (if (ride == null) clamp(-1f, 1f, speed * 0.05f) * frame * DRY_FRICTION
                            else clamp(-1f, 1f, speed * 0.05f) * frame * DRY_FRICTION - ride.motor * rf(state[9]) * SpinnerRide.MOTOR).toArray(),
                            // Heat: seconds spent spinning faster than HOT_SPEED, minus seconds slower.
                            (clamp(0f, 1.5f, rf(state[HEAT]) + rf(state[9]) * (abs(speed) / HOT_SPEED - 1f)) * (rf(state[TRIG]) * -1f + 1f)).toArray(),
                            (clamp(0f, 1f, (rf(state[HEAT]) - HEAT_NEEDED) * 1000f) * clamp(0f, 1f, (clock - rf(state[EGG_AT]) - (EGG_LEN + 2f)) * 1000f)).toArray(),
                            (rf(state[EGG_AT]) + rf(state[TRIG]) * (clock - rf(state[EGG_AT])) - wrap * (rf(state[TRIG]) * -1f + 1f) * DocClock.hour).toArray(),
                            (
                                clamp(0f, 1f, (rf(state[AGE]) * -1f + EGG_LEN) * 1000f) *
                                    clamp(0f, 1f, rf(state[AGE]) * 1000f) * clamp(0f, 1f, abs(rf(state[EGG_AT])) * 1000f)
                                ).toArray(),
                            rf(state[EGG_ON]).toArray(),
                            (clock - rf(state[EGG_AT]) + wrap * DocClock.hour).toArray(),
                        ) + (ride?.formulas() ?: emptyArray())
                        if (known != null) n7.fidgetwidgets.ink.InkDoc.capture?.invoke(
                            // for the debug self-check (DocSim): the width stands in as its unit, the height as its origin
                            n7.fidgetwidgets.ink.InkDoc.Captured(state.copyOf(), f.map { it.copyOf() }, clock.toArray(), w.toArray(), h.toArray(), floatArrayOf(0f)),
                        )
                        val long = f.withIndex().filter { it.value.size > 32 }.map { "${it.index}:${it.value.size}" }
                        check(long.isEmpty()) { "formulas too long: $long" }
                        memoryLoad = intArrayOf(total, f.sumOf { it.size })
                        particlesLoop(memory, null, f) {
                            if (haptics) {
                                // A blade went past the top since the last frame: one tick.
                                conditionalOperations(ConditionalOperations.TYPE_NEQ, state[6], state[7])
                                performHaptic(Rc.Haptic.CLOCK_TICK)
                                endConditionalOperations()
                            }
                            if (haptics) {
                                // The egg begins: one heavy thud (plays in the app; the home screen drops it).
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[EGG_ON], state[WAS_ON])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                            }
                            val s = min(w / SIZE, h / SIZE)
                            translate(((w - s * SIZE) / 2f).toFloat(), ((h - s * SIZE) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())

                            // ---- the easter egg: the spinner turns into a black hole, collapses and springs back
                            // (on the frame the clock starts its hour again the stored moment is still the old one: add the hour)
                            val wrapNow = rf(clamp(0f, 1f, (rf(state[8]) - clock - 1f) * 1000f).toFloat())
                            val et = rf((clock - rf(state[EGG_AT]) + wrapNow * DocClock.hour).toFloat())
                            val on = rf(state[EGG_ON])
                            BlackHole.drawUnder(writer, et, on, skin.bg)
                            val shrink = BlackHole.spinnerScale(writer, et, on)
                            val twist = BlackHole.spinnerTwist(writer, et, on)
                            save()
                            scale(shrink.toFloat(), shrink.toFloat(), C, C)
                            val turned = rf((rf(state[0]) + twist + offset).toFloat())
                            rotate(turned, C, C)

                            for (i in 0 until blades) {
                                save()
                                rotate(i * step, C, C)
                                for (strip in skin.arm) {
                                    painter.setColor(strip.color).setStyle(Paint.Style.FILL).commit()
                                    drawRect(C - strip.half, C - REACH, C + strip.half, C)
                                }
                                restore()
                            }
                            fun disc(y: Float, rings: List<SpinnerSkin.Ring>, at: Float) {
                                for (r in rings) { painter.setColor(r.color).setStyle(Paint.Style.FILL).commit(); drawCircle(C, y, r.r) }
                                if (skin.glint == 0) return
                                // the sheen does not turn with the disc
                                val g = SpinnerSkin.GLINT_R
                                save()
                                rotate((turned * -1f - at).toFloat(), C, y)
                                painter.setColor(skin.glint).setStyle(Paint.Style.STROKE).setStrokeWidth(2.2f).commit()
                                drawArc(C - g, y - g, C + g, y + g, 205f, 57f)
                                painter.setColor(faint(skin.glint)).commit()
                                drawArc(C - g, y - g, C + g, y + g, 40f, 30f)
                                painter.setStyle(Paint.Style.FILL).commit()
                                restore()
                            }
                            for (i in 0 until blades) {
                                save()
                                rotate(i * step, C, C)
                                disc(C - REACH, skin.weight, i * step)
                                restore()
                            }
                            disc(C, skin.hub, 0f)
                            restore()
                            ride?.draw(ghostBody, ghostLit, spiral)
                            BlackHole.drawOver(writer, et, on)
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    /** The last built document's memory: slots, items of all its formulas (the debug self-check logs them). */
    @Volatile var memoryLoad = intArrayOf(0, 0)
    /** Debug self-check only (SpinnerGuestSim): the ids of Glitch's drawn pose (x, y, tilt, squash, alpha, joy, seated, glitch, tail). */
    @Volatile var poseHook: ((FloatArray) -> Unit)? = null

    /**
     * Glitch's ride in the document: the rules of [SpinnerRide] as formulas. What is worked out from the memory lives
     * beside it (`rf(x.toFloat())`), only the moments are remembered (CLAUDE.md: as few slots as possible).
     */
    private class Ride(val c: RemoteComposeContextAndroid, val state: FloatArray, val clock: RFloat, wrap: RFloat, offset: Float, val g: Guest) {
        private fun v(i: Int) = c.rf(state[i])
        private fun d(x: RFloat) = c.rf(x.toFloat())
        private fun step(x: RFloat) = clamp(0f, 1f, x * 1000f)
        private fun smooth(x: RFloat): RFloat { val t = d(clamp(0f, 1f, x)); return d(t * t * (t * -2f + 3f)) }
        /** The blade he sits on, at the spinner's angle 0, in 0..360. */
        private val base = ((offset + g.seatAdd) % 360f + 360f) % 360f
        private val R = SpinnerRide

        /** Seconds into the visit (the clock's hourly restart covered until G0 moves back with it). */
        val gt = d(clock - v(G0) + wrap * DocClock.hour + g.at)
        val leaveAt = d(min(max(v(EXT), g.touchedAt) + R.IDLE, R.CAP))
        val riding = d(step(gt - R.ARRIVE) * step(leaveAt - gt) * (step(v(FLUNG)) * -1f + 1f))
        /** Riding, and the document has run half a second (the first touch values are stale). */
        private val live = d(riding * step(gt - (g.at + 0.5f)))
        val motor = d(riding * step(gt - R.PUSH) * step(leaveAt - R.COAST - gt))
        /** The finger moved or landed last frame (slots 3 and 5 of the spinner). */
        private val touched = d(max(step(abs(v(3))), v(5) * -1f + 1f))
        /** The finger (slot 12: its direction from the centre last frame) points at his blade, within 28 degrees. */
        private val near = d(clamp(0f, 1f, (abs(((v(12) - d(v(0) % 360f + (base - 90f)) + 1260f) % 360f) - 180f) * -1f + 28f) * 1000f))
        private val trig = d(riding * step(abs(v(1)) - R.FLING))

        /** The ride's memory: its formulas, one per slot from [G0] on. */
        fun formulas(): Array<FloatArray> = arrayOf(
            (v(G0) + clamp(0f, 1f, abs(v(G0)) * -1000f + 1f) * (clock - v(G0)) - clamp(0f, 1f, (v(8) - clock - 1f) * 1000f) * DocClock.hour).toArray(),
            (v(EXT) + live * touched * (gt - v(EXT))).toArray(),
            (v(FLUNG) + trig * (gt - v(FLUNG))).toArray(),
            (v(FA) + trig * (v(0) + base - v(FA))).toArray(),
            (v(FS) + trig * (clamp(-1f, 1f, v(1) * 1000f) - v(FS))).toArray(),
            (v(WAVE) + live * touched * near * (gt - v(WAVE))).toArray(),
        )

        private fun fill(color: Int) = c.painter.setColor(color).setStyle(Paint.Style.FILL).commit()

        /** Glitch in his pose ([SpinnerRide.pose] as formulas; [SpinnerGuest.draw] is the same drawing for the classic picture). */
        fun draw(body: Int, lit: Int, spiral: Int) = with(c) {
            val pi = Math.PI.toFloat()
            val sa = d((v(0) + base) * SpinnerRide.DEG)
            val sinA = d(sin(sa)); val cosA = d(cos(sa))
            val seatX = d(sinA * R.R + R.C)
            val seatY = d(cosA * -R.R + (R.C - R.LIFT))
            val pa = smooth(gt / R.ARRIVE)
            val q = d(gt - leaveAt)
            val pl = smooth((q - 0.25f) / 1.95f)
            val xN = d(seatX * (pa - pl) + (pa * -1f + 1f) * R.SX + pl * R.EX)
            val yN = d(seatY * (pa - pl) + (pa * -1f + 1f) * R.SY + pl * R.EY - sin(pa * pi) * R.HOP - sin(pl * pi) * R.ARC)
            // thrown: off along the blade's path, falling, tumbling
            val fl = d(step(v(FLUNG)))
            val dt = d(max(gt - v(FLUNG), 0f) * fl)
            val fr = d(v(FA) * SpinnerRide.DEG)
            val sinF = d(sin(fr)); val cosF = d(cos(fr))
            val xF = d(sinF * R.R + R.C + v(FS) * cosF * dt * R.FLY_V)
            val yF = d(cosF * -R.R + (R.C - R.LIFT) + v(FS) * sinF * dt * R.FLY_V + dt * dt * R.FLY_G)
            val x = d(xN + (xF - xN) * fl)
            val y = d(yN + (yF - yN) * fl)
            val calm = d(fl * -1f + 1f)
            val land = d(gt - R.ARRIVE)
            val on = d(step(land))
            val seated = d(on * step(q * -1f) * calm)
            val ride = d(smooth(gt - R.PUSH) * seated)
            val lean = d(clamp(-1.5f, 1.5f, v(1) / R.CRUISE))
            val wv = d(gt - v(WAVE))
            val waving = d(step(v(WAVE)) * step(wv) * step(wv * -1f + R.WAVE_LEN))
            val left = d(step(q))
            val tiltN = d(sin(clamp(0f, 1f, land / 0.4f) * pi) * -15f + sin(gt * 3f) * ride * 6f - lean * seated * 5f)
            val tiltW = d(waving * sin(wv * 14f) * (wv / -R.WAVE_LEN + 1f) * 14f)
            val tiltL = d(left * (sin(q * 10f) * (smooth(q / 0.8f) * -1f + 1f) * 10f - pl * 14f))
            val tilt = d((tiltN + tiltW + tiltL) * calm + v(FS) * dt * R.TUMBLE * fl)
            val squash = d((pow(2.7182817f, max(land, 0f) * -6f) * cos(land * 16f) * on * 0.16f + sin(clamp(0f, 1f, q / 0.3f) * pi) * 0.18f) * calm)
            val joy = d(((pa * -1f + 1f) * 0.4f + smooth(gt - 3f) * seated * 0.7f + waving * 0.6f) * calm)
            val glitch = d(clamp(0f, 1f, (abs(v(1)) - 500f) / 200f) * seated * 0.15f + fl * 0.3f)
            val alpha = d(calm * step(q * -1f + R.LEAVE_LEN) + fl * step(dt * -1f + R.FLY_LEN))
            val tailShift = d(lean * cosA * seated * -1.6f)
            val G = SpinnerGuest
            poseHook?.invoke(floatArrayOf(x.toFloat(), y.toFloat(), tilt.toFloat(), squash.toFloat(), alpha.toFloat(), joy.toFloat(), seated.toFloat(), glitch.toFloat(), tailShift.toFloat()))

            // his shadow on the bearing
            save()
            translate((x + 3f).toFloat(), (y + 15.5f).toFloat())
            scale((seated * 13f).toFloat(), (seated * 3.5f).toFloat())
            fill(0x47000000); drawOval(-1f, -1f, 1f, 1f)
            restore()
            // streaks behind him in flight
            save()
            translate(x.toFloat(), y.toFloat())
            rotate((v(FA) + (v(FS) * -1f + 1f) * 90f).toFloat(), 0f, 0f)
            scale((fl * alpha).toFloat(), (fl * alpha).toFloat())
            for (i in 1 until 5) { fill(((0x40 * (1f - i / 5f)).toInt() shl 24) or 0xF4F4F6); drawRoundRect(-i * 12f - 8f, -1f, -i * 12f, 1f, 1f, 1f) }
            restore()

            save()
            translate(x.toFloat(), (y - abs(sin(clock * 9f)) * joy * (0.25f * U)).toFloat())
            rotate(tilt.toFloat(), 0f, 0f)
            scale(((squash * 0.7f + 1f) * alpha).toFloat(), ((squash * -1f + 1f) * alpha).toFloat())
            // the tail: four bars, swaying, streaming back while he rides
            for (k in 3 downTo 0) {
                val bx = d(sin(clock * 3.2f - k * 0.9f) * (U * 0.1f * (k + 1)) + G.TAIL_X[k] + sin(clock * 61f + k * 5.1f) * glitch * (U * 0.7f) + tailShift * (k + 1f))
                val by = G.BOTTOM + 0.12f * U + k * 0.3f * U
                val bw = G.TAIL_W[k]
                save()
                translate(bx.toFloat(), 0f)
                fill(G.SHADE); drawRoundRect(-bw / 2f + 0.5f, by + 0.6f, bw / 2f + 0.5f, by + 2.6f, 1f, 1f)
                fill(G.WHITE); drawRoundRect(-bw / 2f, by, bw / 2f, by + 2f, 1f, 1f)
                restore()
            }
            for (i in 0 until 4) {
                save()
                clipRect(-30f, G.BANDS[i], 30f, G.BANDS[i + 1])
                translate((sin(clock * 61f + i * 7.3f) * glitch * (U * 0.8f)).toFloat(), 0f)
                addClipPath(body)
                fill(G.SHADE); drawRect(-20f, -20f, 20f, 20f)
                fill(G.WHITE); drawPath(lit)
                fill(G.GROOVE)
                for (gy in G.GROOVES) drawRect(-20f, gy, 20f, gy + 0.6f)
                fill(0xCCFFFFFF.toInt()); drawOval(-7.8f, -7.8f, -2.6f, -4.7f)
                restore()
            }
            // eyes: dark capsules with a glint and a blink now and then, or spinning spirals once thrown; a small mouth
            save()
            translate((sin(clock * 61f + 2 * 7.3f) * glitch * (U * 0.8f)).toFloat(), 0f)
            val open = d((clamp(0f, 1f, ((clock + 1f) % 3.9f - 0.14f) * 1000f) * 0.85f + 0.15f) * calm)
            for (side in floatArrayOf(-1f, 1f)) {
                val ex = side * G.EYE_X
                save()
                scale(calm.toFloat(), open.toFloat(), ex, G.EYE_Y)
                fill(G.EYE); drawRoundRect(ex - G.EYE_W / 2f, G.EYE_Y - G.EYE_H / 2f, ex + G.EYE_W / 2f, G.EYE_Y + G.EYE_H / 2f, G.EYE_W / 2f, G.EYE_W / 2f)
                fill(G.WHITE); drawCircle(ex - G.EYE_W * 0.15f, G.EYE_Y - G.EYE_H * 0.2f, G.EYE_W * 0.2f)
                restore()
                save()
                translate(ex, G.EYE_Y)
                rotate((clock * 690f).toFloat(), 0f, 0f)
                scale(fl.toFloat(), fl.toFloat())
                painter.setColor(G.EYE).setStyle(Paint.Style.STROKE).setStrokeWidth(0.07f * U).commit()
                drawPath(spiral)
                restore()
            }
            fill(G.EYE); drawRoundRect(-U * 0.09f, G.TOP + U * 1.4f, U * 0.09f, G.TOP + U * 1.45f, 0.6f, 0.6f)
            restore()
            restore()
        }
    }
}
