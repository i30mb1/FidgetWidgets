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
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.toDeg
import n7.fidgetwidgets.engine.DocClock

/**
 * The fidget spinner, drawn twice from the same numbers: into a bitmap (classic variant) and as
 * a Remote Compose document that the finger turns directly inside the launcher.
 * Sizes are in design units of a [SIZE] x [SIZE] card and are scaled to the real widget.
 */
object SpinnerScene {
    const val SIZE = 260f
    private const val C = SIZE / 2f

    private const val COLOR_BG = 0xFF141416.toInt()
    private const val COLOR_ARM = 0xFF3A3A3F.toInt()
    private const val COLOR_WEIGHT = 0xFF404046.toInt()
    private const val COLOR_WEIGHT_RING = 0xFF56565D.toInt()
    private const val COLOR_HUB = 0xFF56565D.toInt()
    private const val COLOR_HUB_RING = 0xFF6A6A72.toInt()
    private const val COLOR_HOLE = 0xFF242428.toInt()

    private const val REACH = 84f
    private const val ARM_HALF = 10.5f
    private const val OUTER_R = 31f
    private const val RING_R = 18.5f
    private const val HOLE_R = 9.5f

    /** Fastest spin, degrees per second, and the share of speed friction takes per second. */
    const val MAX_SPEED = 3600f
    const val FRICTION = 0.55f
    /** Constant braking, degrees per second each second: ends the spin instead of a long crawl. */
    const val DRY_FRICTION = 45f
    /** Furthest a dragging finger can turn in one frame, degrees; more means a new touch. */
    private const val MAX_TURN = 60f

    // ---------------------------------------------------------------- classic: bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun render(size: Int, angle: Float, blades: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = size * 0.17f
        c.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), corner, corner, Path.Direction.CW)
        })
        c.drawColor(COLOR_BG)
        c.scale(size / SIZE, size / SIZE)
        c.rotate(angle, C, C)
        paint.style = Paint.Style.FILL
        val step = 360f / blades
        paint.color = COLOR_ARM
        for (i in 0 until blades) {
            c.save()
            c.rotate(i * step, C, C)
            c.drawRect(C - ARM_HALF, C - REACH, C + ARM_HALF, C, paint)
            c.restore()
        }
        for (i in 0 until blades) {
            c.save()
            c.rotate(i * step, C, C)
            disc(c, C - REACH, COLOR_WEIGHT, COLOR_WEIGHT_RING)
            c.restore()
        }
        disc(c, C, COLOR_HUB, COLOR_HUB_RING)
        return bmp
    }

    private fun disc(c: Canvas, y: Float, outer: Int, ring: Int) {
        paint.color = outer
        c.drawCircle(C, y, OUTER_R, paint)
        paint.color = ring
        c.drawCircle(C, y, RING_R, paint)
        paint.color = COLOR_HOLE
        c.drawCircle(C, y, HOLE_R, paint)
    }

    // ---------------------------------------------------------------- Android 16+: document

    /**
     * The spinner as a document the finger turns: dragging around the centre rotates it either
     * way with the speed of the hand, letting go lets it coast on its inertia until friction
     * stops it, and with [haptics] the launcher ticks once for every blade that passes the top. The app is not involved at all.
     */
    fun document(profile: Profile, blades: Int, haptics: Boolean, homeScreen: Boolean = false): ByteArray {
        // Built twice: the first pass only finds out which ids the memory's numbers get,
        // the second uses them so that every number starts each frame from its own last value.
        val ids = FloatArray(STATE)
        build(profile, blades, haptics, homeScreen, null, ids)
        return build(profile, blades, haptics, homeScreen, ids.copyOf(), ids)
    }

    private const val STATE = 20

    // ---- the easter egg: keep it spinning flat out and it overheats into a hyperjump
    private const val HEAT = 14       // grows while it spins faster than HOT_SPEED, cools below it
    private const val TRIG = 15
    private const val EGG_AT = 16
    private const val EGG_ON = 17
    private const val WAS_ON = 18
    private const val AGE = 19        // seconds since the egg began (kept right when the clock starts its hour again)
    private const val HOT_SPEED = 1100f
    private const val HEAT_NEEDED = 0.9f
    private const val EGG_LEN = BlackHole.LEN

    /** Id of the action the document fires when a finger takes hold of the spinner. */
    const val GRAB_ACTION = 4243
    /** Id of the action fired when the finger lets go: carries "speed;angle" for the app's ticks. */
    const val RELEASE_ACTION = 4244

    private fun build(profile: Profile, blades: Int, haptics: Boolean, homeScreen: Boolean, known: FloatArray?, state: FloatArray): ByteArray {
        // Ask for the display's full frame rate; by default the player draws about 30 frames a second.
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Spinner"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 120),
            // While a finger is on the widget, keep the launcher from taking the gesture
            // (a swipe down would otherwise open the notification shade, sideways would change page).
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            // The launcher drops the document's haptics. When the finger lets go, the document tells
            // the app how fast it is spinning and where it stands, and the app plays the blade ticks
            // of the coast with the same friction as here (see SpinnerWidget.released).
            val speedText = createTextFromFloat(state[1], 6, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val angleText = createTextFromFloat(state[0], 7, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val spinMeta = textMerge(speedText, textCreateId(";"), angleText)
            // The launcher re-creates the memory on every frame from these start formulas, so
            // each number's start formula is the number itself: that is what makes it last.
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(STATE) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        // The launcher drops the document's own haptics; this tells the app that a
                        // finger took hold, and the app clicks (see TapHapticService). A drag is no
                        // click, so it has to be the touch down; where it landed does not matter here.
                        .let { if (haptics && homeScreen) it.onTouchDown(HostAction(GRAB_ACTION)).onClick(HostAction(RELEASE_ACTION, spinMeta)) else it }
                        .background(COLOR_BG)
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
                        val lastBlade = rf(state[7])

                        // The frame time is measured here too: the clock now minus the clock last frame.
                        val lastClock = rf(state[8])
                        val dt = rf(state[9])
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

                        val turn = abs(((finger - lastFinger + 540f) % 360f) - 180f)
                        val step = 360f / blades
                        particlesLoop(
                            memory, null,
                            arrayOf(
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
                                (clamp(-1f, 1f, speed * 0.05f) * frame * DRY_FRICTION).toArray(),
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
                            ),
                        ) {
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
                            BlackHole.drawUnder(writer, et, on)
                            val shrink = BlackHole.spinnerScale(writer, et, on)
                            val twist = BlackHole.spinnerTwist(writer, et, on)
                            save()
                            scale(shrink.toFloat(), shrink.toFloat(), C, C)
                            rotate(rf((rf(state[0]) + twist).toFloat()), C, C)

                            painter.setColor(COLOR_ARM).commit()
                            for (i in 0 until blades) {
                                save()
                                rotate(i * step, C, C)
                                drawRect(C - ARM_HALF, C - REACH, C + ARM_HALF, C)
                                restore()
                            }
                            fun disc(y: Float, outer: Int, ring: Int) {
                                painter.setColor(outer).commit()
                                drawCircle(C, y, OUTER_R)
                                painter.setColor(ring).commit()
                                drawCircle(C, y, RING_R)
                                painter.setColor(COLOR_HOLE).commit()
                                drawCircle(C, y, HOLE_R)
                            }
                            for (i in 0 until blades) {
                                save()
                                rotate(i * step, C, C)
                                disc(C - REACH, COLOR_WEIGHT, COLOR_WEIGHT_RING)
                                restore()
                            }
                            disc(C, COLOR_HUB, COLOR_HUB_RING)
                            restore()
                            BlackHole.drawOver(writer, et, on)
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
