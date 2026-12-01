package n7.fidgetwidgets.bubbles

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.remote.core.operations.ConditionalOperations
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.actions.HostAction
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.ceil
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.sin
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.DocClock
import kotlin.math.PI

/**
 * The bubble wrap, drawn twice from the same numbers: into a bitmap (classic variant, the app
 * pushes frames) and as a Remote Compose document that keeps every bubble's state in the
 * launcher's memory and pops under the finger with no help from the app
 * (see docs/remote-compose-state.md).
 */
object BubbleScene {
    /** The card, in design units; the sheet of bubbles sits inside it under the counter. */
    const val CARD_W = 544f
    const val CARD_H = 260f
    const val SHEET_X = 22f
    const val SHEET_Y = 54f
    private const val LABEL_BASELINE = 40f

    private const val COLOR_BG = 0xFF141416.toInt()
    private const val COLOR_FLAT = 0xFF2A2A30.toInt()
    private const val COLOR_LABEL = 0xFF8A8A93.toInt()
    private const val COLOR_COUNT = 0xFFF4F4F5.toInt()
    private const val COLOR_RING = 0xFFC9C9D1.toInt()
    private const val COLOR_LITE = 0x12FFFFFF
    private const val COLOR_SHINE = 0x73FFFFFF
    private val TONES = intArrayOf(0xFF34343B.toInt(), 0xFF3F3F47.toInt(), 0xFF4A4A53.toInt(), 0xFF575761.toInt())
    private const val LABEL = "ЛОПНУТО"
    private const val LABEL_SIZE = 20f
    private const val COUNT_SIZE = 28f
    private const val LABEL_SPACING = 0.16f
    /** Between the label and the number after it. */
    private const val COUNT_GAP = 12f

    // ---------------------------------------------------------------- classic: bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val face: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /**
     * Where the number starts: after the label, measured (it used to sit at a fixed place over the label's last letter,
     * «ЛОПНУТ8»). [spacing]: the label's letter spacing (the classic picture spaces it, the document does not).
     */
    private fun countX(typeface: Typeface, spacing: Float): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = LABEL_SIZE; letterSpacing = spacing }
        return SHEET_X + p.measureText(LABEL) + COUNT_GAP
    }
    private val classicCountX by lazy { countX(face, LABEL_SPACING) }
    /** The document's player draws the label in its own font: measured with the wider of the two likely ones. */
    private val docCountX by lazy { maxOf(countX(Typeface.DEFAULT, 0f), countX(face, 0f)) }

    /** Glitch's visit as the classic picture shows it: his bubble, seconds into the visit, freed at (0 = not yet). */
    class Visit(val index: Int, val gt: Float, val freed: Float, val clock: Float)

    /** One frame: [ages] = seconds since each bubble was popped; [visit]: Glitch is visiting. */
    fun render(width: Int, height: Int, ages: FloatArray, count: Int, visit: Visit? = null): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = minOf(width, height) * 0.17f
        c.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), corner, corner, Path.Direction.CW)
        })
        c.drawColor(COLOR_BG)
        val s = minOf(width / CARD_W, height / CARD_H)
        c.translate((width - s * CARD_W) / 2f, (height - s * CARD_H) / 2f)
        c.scale(s, s)

        paint.style = Paint.Style.FILL
        paint.typeface = face
        paint.color = COLOR_LABEL
        paint.textSize = LABEL_SIZE
        paint.letterSpacing = LABEL_SPACING
        c.drawText(LABEL, SHEET_X, LABEL_BASELINE, paint)
        paint.letterSpacing = 0f
        paint.color = COLOR_COUNT
        paint.textSize = COUNT_SIZE
        c.drawText(count.toString(), classicCountX, LABEL_BASELINE + 3f, paint)

        c.translate(SHEET_X, SHEET_Y)
        Bubbles.all.forEachIndexed { index, b ->
            val age = ages[index]
            // What is left of a popped bubble: a faint circle with a dot.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = COLOR_FLAT
            c.drawCircle(b.x, b.y, b.r * 0.55f, paint)
            c.drawCircle(b.x, b.y, 2f, paint)
            paint.style = Paint.Style.FILL
            val r = b.r * Bubbles.size(age)
            // his bubble is drawn with him, after the others
            if (r > 0.4f && index != visit?.index) {
                paint.color = TONES[b.tone]
                c.drawCircle(b.x, b.y, r, paint)
                // A lighter patch up and to the left gives the bubble its roundness.
                paint.color = COLOR_LITE
                c.drawCircle(b.x - r * 0.16f, b.y - r * 0.18f, r * 0.68f, paint)
                paint.color = COLOR_SHINE
                c.drawCircle(b.x - r * 0.38f, b.y - r * 0.4f, r * 0.2f * (r / b.r).coerceAtMost(1f), paint)
            }
            Bubbles.ring(age)?.let { ring ->
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ring[1]
                paint.color = COLOR_RING
                c.drawCircle(b.x, b.y, b.r * ring[0], paint)
                paint.style = Paint.Style.FILL
            }
        }
        visit?.let { BubbleGuest.draw(c, it.index, it.gt, it.freed, it.clock, Bubbles.size(ages[it.index])) }
        return bmp
    }

    /** A still picture: a full sheet with a couple of bubbles popped. */
    fun picture(width: Int, height: Int): Bitmap {
        val ages = FloatArray(Bubbles.all.size) { Bubbles.UNTOUCHED }
        intArrayOf(3, 10, 20).forEach { ages[it] = 2f }
        return render(width, height, ages, 3)
    }

    // ---------------------------------------------------------------- Android 16+: document

    /** Places of the remembered numbers; [EACH] per bubble follow from [PER_BUBBLE]. */
    private const val LAST_X = 0
    private const val LAST_Y = 1
    private const val FRESH = 2       // 1 on the frame after the finger landed or moved
    private const val TOUCH_X = 3     // the finger in sheet units, or far away when there is no new touch
    private const val TOUCH_Y = 4
    internal const val COUNT = 5
    private const val LAST_COUNT = 6
    private const val SUMS = 7        // pops of this frame, added up in groups: one formula cannot hold them all
    private const val GROUPS = 4
    private const val FLATS = SUMS + GROUPS   // bubbles that cannot be popped yet, in the same groups
    private const val TRIG = FLATS + GROUPS   // 1 when every bubble is popped: the easter egg starts
    private const val EGG_AT = TRIG + 1       // when the easter egg began
    internal const val EGG_ON = TRIG + 2       // 1 while it plays
    private const val BURST = TRIG + 3        // 1 once the giant bubble has burst
    private const val WAS_BURST = TRIG + 4
    private const val CLK = TRIG + 5          // the clock last frame
    private const val NOW = TRIG + 6          // the same, counted the way the stored moments are (see "the hour's turn" below)
    private const val BACK = TRIG + 7         // an hour on the frame after the clock started again from 0, else 0
    internal const val G0 = TRIG + 8           // when Glitch's visit began (set on the first frame; 0 before it: the first frame)
    internal const val PER_BUBBLE = TRIG + 9
    private const val READY_AT = 0    // the moment this bubble can be popped again
    internal const val POP = 1         // 1 on the frame it is popped
    private const val GROWN = 2       // how far it has grown back, 0..1
    internal const val SIZE = 3        // what is drawn: 0..BULGE
    private const val FULL = 4        // 1 once it has grown back after a pop
    private const val WAS_FULL = 5
    private const val POP_AT = 6      // when it was last popped
    private const val AT_POP = 7      // how big it was then: a half-grown bubble collapses from its own size
    private const val FLAT = 8        // 1 while it cannot be popped
    internal const val EACH = 9
    private const val STATE = PER_BUBBLE + EACH * 24
    // ---- only while Glitch visits (every slot costs, see CLAUDE.md): two more after the bubbles
    internal const val FT = STATE              // visit seconds when his bubble was popped and he was freed; 0 = not yet
    internal const val SELF = STATE + 1        // 1 while he pops it himself: the finger is put on his bubble

    // ---- the easter egg: pop every bubble and a giant one is born from them
    /** Seconds the easter egg lasts, and when the sheet starts to grow back during it. */
    private const val EGG_LEN = 5.2f
    private const val REFILL = 3.3f
    private const val BURST_AT = 3.0f
    /** Middle of the sheet, where the giant bubble grows. */
    private const val MID_X = 250f
    private const val MID_Y = 94f
    private const val GIANT = 72f
    private const val DROPS = 32

    /**
     * The launcher's ready-made haptics, lightest to firmest: small bubbles get the faintest
     * ticks, big ones a soft click, and two of one size still differ.
     */
    private val POP_FEEL = arrayOf(
        intArrayOf(Rc.Haptic.SEGMENT_FREQUENT_TICK, Rc.Haptic.SEGMENT_TICK),
        intArrayOf(Rc.Haptic.CLOCK_TICK, Rc.Haptic.TEXT_HANDLE_MOVE),
        intArrayOf(Rc.Haptic.KEYBOARD_TAP, Rc.Haptic.CONTEXT_CLICK),
    )

    /** Id of the action the document fires on touch; the widget maps it to the app's PendingIntent. */
    const val TOUCH_ACTION = 4242

    /**
     * [homeScreen]: the copy for the launcher, which tells the app about touches so the app can
     * click (the launcher drops the document's own haptics). In the app's own player that click
     * catcher would take the touches away from the bubbles, and haptics work there anyway.
     */
    /**
     * Glitch visiting, when the document is made: his bubble, seconds into the visit, and the visit second he was
     * freed at as far as the app knows (0 = not yet), so a document made again mid-visit carries on where it was.
     */
    class Guest(val index: Int, val at: Float, val freed: Float = 0f)

    /** [count]: the counter to start from (a new document starts its memory from nothing). */
    fun document(profile: Profile, haptics: Boolean, homeScreen: Boolean = false, guest: Guest? = null, count: Int = 0): ByteArray {
        // Built twice: the first pass finds out the ids of the remembered numbers, the second
        // gives each one itself as its starting value, which is what keeps it between frames.
        val ids = FloatArray(if (guest != null) STATE + 2 else STATE)
        build(profile, haptics, homeScreen, guest, count, null, ids)
        return build(profile, haptics, homeScreen, guest, count, ids.copyOf(), ids)
    }

    /** Slots of the document's memory (debug self-check). */
    fun slots(guest: Boolean) = if (guest) STATE + 2 else STATE

    private fun build(profile: Profile, haptics: Boolean, homeScreen: Boolean, guest: Guest?, startCount: Int, known: FloatArray?, state: FloatArray): ByteArray {
        val bubbles = Bubbles.all
        check(STATE == PER_BUBBLE + EACH * bubbles.size)
        val slots = state.size
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, CARD_W.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, CARD_H.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Bubbles"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 120),
            // A finger sliding over the bubbles pops them; the launcher must not take that as a page swipe.
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val writer = this
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(slots) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            val guestIds = guest?.let { BubbleGuestScene.ids(writer, it.index) }
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            // The launcher drops a document's haptics, so the document tells the app where the finger
            // was ("x;y" in pixels) and the app clicks (see TapHapticService). On a click (press and
            // release): on touch down the player sends the action before it updates the finger's
            // position, and the system player of Android 16 sends nothing on touch up.
            val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
            val where = textMerge(touchX, textCreateId(";"), touchY)
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        // The system player paints a light ripple for a click where the click sits in
                        // this chain; placed before the background, the background paints over it.
                        // (always on the home screen, not only for the click: the app also learns that the sheet is
                        // played, which keeps Glitch from coming, and that his bubble was popped)
                        .let { if (homeScreen) it.onClick(HostAction(TOUCH_ACTION, where)) else it }
                        .background(COLOR_BG)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val s = min(w / CARD_W, h / CARD_H)
                        // Where the sheet's corner is on screen and how big one of its units is.
                        val unit = rf(s.toFloat())
                        val originX = rf(((w - s * CARD_W) / 2f + s * SHEET_X).toFloat())
                        val originY = rf(((h - s * CARD_H) / 2f + s * SHEET_Y).toFloat())
                        val clock = DocClock.clock(writer)
                        val hour = DocClock.hour
                        val fingerX = rf(Rc.Touch.POSITION_X)
                        val fingerY = rf(Rc.Touch.POSITION_Y)
                        // The launcher only sends touches to documents that have a touch value.
                        addTouch(
                            0f, Float.NaN, 1f, Rc.Touch.STOP_INSTANTLY, 0f, Rc.Haptic.NO_HAPTICS,
                            null, null, *fingerX.toArray(),
                        )

                        val fresh = rf(state[FRESH])
                        val touchX = rf(state[TOUCH_X])
                        val touchY = rf(state[TOUCH_Y])
                        val count = rf(state[COUNT])

                        // Every formula sees last frame's numbers and may be at most 32 items long.
                        val formulas = arrayOfNulls<FloatArray>(slots)
                        formulas[LAST_X] = fingerX.toArray()
                        formulas[LAST_Y] = fingerY.toArray()
                        formulas[FRESH] = clamp(
                            0f, 1f,
                            (abs(fingerX - rf(state[LAST_X])) + abs(fingerY - rf(state[LAST_Y]))) * 1000f,
                        ).toArray()
                        // A finger that has not moved is thrown far off the sheet, so a bubble that
                        // grows back under a resting or lifted finger is not popped again.
                        // While Glitch pops his bubble himself, the finger is put on it.
                        val gb = guest?.let { bubbles[it.index] }
                        formulas[TOUCH_X] = ((fingerX - originX) / unit * fresh + (fresh - 1f) * 1000f).let { if (gb != null) it + rf(state[SELF]) * (gb.x + 1000f) else it }.toArray()
                        formulas[TOUCH_Y] = ((fingerY - originY) / unit * fresh + (fresh - 1f) * 1000f).let { if (gb != null) it + rf(state[SELF]) * (gb.y + 1000f) else it }.toArray()
                        // the first frame (G0 not set yet) starts the counter from the app's count
                        val first = clamp(0f, 1f, abs(rf(state[G0])) * 1000f) * -1f + 1f
                        formulas[COUNT] = (count + rf(state[SUMS]) + rf(state[SUMS + 1]) + rf(state[SUMS + 2]) + rf(state[SUMS + 3]) + first * startCount.toFloat()).toArray()
                        formulas[LAST_COUNT] = count.toArray()
                        val perGroup = bubbles.size / GROUPS
                        for (group in 0 until GROUPS) {
                            var sum = rf(state[PER_BUBBLE + EACH * (group * perGroup) + POP])
                            var flat = rf(state[PER_BUBBLE + EACH * (group * perGroup) + FLAT])
                            for (i in 1 until perGroup) {
                                sum = sum + rf(state[PER_BUBBLE + EACH * (group * perGroup + i) + POP])
                                flat = flat + rf(state[PER_BUBBLE + EACH * (group * perGroup + i) + FLAT])
                            }
                            formulas[SUMS + group] = sum.toArray()
                            formulas[FLATS + group] = flat.toArray()
                        }
                        // The hour's turn: the clock starts again from 0 every hour (engine/DocClock). The memory
                        // measures time by NOW, last frame's clock; on the frame after the jump NOW is still
                        // counted the old way (plus an hour) and BACK is an hour, and every stored moment moves
                        // back by BACK on that frame, so "how long ago" never goes below 0. A moment that was
                        // never set starts at 0 and moves back too: it only gets longer ago.
                        formulas[CLK] = clock.toArray()
                        val jumped = clamp(0f, 1f, (rf(state[CLK]) - clock - 1f) * 1000f)
                        formulas[NOW] = (clock + jumped * hour).toArray()
                        formulas[BACK] = (jumped * hour).toArray()
                        val now = rf(state[NOW])
                        val back = rf(state[BACK])
                        // The visit's start, from the clock on the first frame and how far into the visit the document
                        // was made; it moves back with the other moments when the hour turns.
                        val g0 = rf(state[G0])
                        formulas[G0] = (g0 + (clamp(0f, 1f, abs(g0) * 1000f) * -1f + 1f) * (clock - (guest?.at ?: 0f) - g0) - back).toArray()
                        if (guest != null) {
                            val ft = rf(state[FT])
                            val unfreed = clamp(0f, 1f, ft * -1000f + 1f)
                            // his bubble popped while he is inside (by a finger or by himself): the visit second it happened
                            // (while not freed FT is 0, so the visit's time alone is added); at least what the app knew
                            val pop = rf(state[PER_BUBBLE + EACH * guest.index + POP])
                            formulas[FT] = max(
                                ft + unfreed * pop * clamp(0f, 1f, (now - g0 - BubbleGuestMotion.IN) * 1000f) * (now - g0),
                                rf(guest.freed),
                            ).toArray()
                            formulas[SELF] = (clamp(0f, 1f, (now - g0 - BubbleGuestMotion.SELF) * 1000f) * unfreed).toArray()
                        }
                        val eggAt = rf(state[EGG_AT])
                        val on = rf(state[EGG_ON])
                        // Every bubble popped (none can be popped yet), and not right after the last egg.
                        formulas[TRIG] = (
                            clamp(0f, 1f, (rf(state[FLATS]) + rf(state[FLATS + 1]) + rf(state[FLATS + 2]) + rf(state[FLATS + 3]) - (bubbles.size - 0.5f)) * 1000f) *
                                clamp(0f, 1f, (now - eggAt - (EGG_LEN + 1f)) * 1000f)
                            ).toArray()
                        formulas[EGG_AT] = (eggAt + rf(state[TRIG]) * (now - eggAt) - back).toArray()
                        // Until the first egg its time is 0: that must not count as playing.
                        formulas[EGG_ON] = (
                            clamp(0f, 1f, (eggAt + EGG_LEN - now) * 1000f) * clamp(0f, 1f, (now - eggAt) * 1000f) * clamp(0f, 1f, abs(eggAt) * 1000f)
                            ).toArray()
                        formulas[BURST] = (on * clamp(0f, 1f, (now - eggAt - BURST_AT) * 1000f)).toArray()
                        formulas[WAS_BURST] = rf(state[BURST]).toArray()
                        bubbles.forEachIndexed { index, b ->
                            val at = PER_BUBBLE + EACH * index
                            val readyAt = rf(state[at + READY_AT])
                            val pop = rf(state[at + POP])
                            val popAt = rf(state[at + POP_AT])
                            // During the egg every bubble waits, then they grow back in a wave from the middle.
                            val wave = REFILL + kotlin.math.hypot(b.x - MID_X, b.y - MID_Y) * 0.004f + (Bubbles.READY - Bubbles.REGROW)
                            formulas[at + READY_AT] = (
                                (readyAt + pop * (now + Bubbles.READY - readyAt)) * (on * -1f + 1f) + on * (eggAt + wave) - back
                                ).toArray()
                            // Popped when the finger is on it, it has started to grow back, and it was not
                            // popped on the previous frame already.
                            formulas[at + POP] = (
                                ceil(clamp(0f, 1f, max(abs(touchX - b.x), abs(touchY - b.y)) * -1f + (b.r + 3f))) *
                                    clamp(0f, 1f, (now - readyAt) * 1000f) * (pop * -1f + 1f)
                                ).toArray()
                            formulas[at + POP_AT] = (popAt + pop * (now - popAt) - back).toArray()
                            formulas[at + AT_POP] = (rf(state[at + AT_POP]) + pop * (rf(state[at + GROWN]) - rf(state[at + AT_POP]))).toArray()
                            formulas[at + FLAT] = clamp(0f, 1f, (readyAt - now) * 1000f).toArray()
                            formulas[at + GROWN] = (
                                cos(clamp(0f, 1f, (now - readyAt + (Bubbles.READY - Bubbles.REGROW)) / Bubbles.GROW) * PI.toFloat()) * -0.5f + 0.5f
                                ).toArray()
                            // Grown back, but only after a real pop: a fresh sheet must not tick 24 times. Its size at
                            // the pop is the sign of a real pop (READY_AT goes below 0 when the hour turns).
                            formulas[at + FULL] = (
                                clamp(0f, 1f, (rf(state[at + GROWN]) - 0.985f) * 1000f) * clamp(0f, 1f, rf(state[at + AT_POP]) * 1000f)
                                ).toArray()
                            formulas[at + WAS_FULL] = rf(state[at + FULL]).toArray()
                            // Right after the pop the collapse wins, later the regrowth does.
                            formulas[at + SIZE] = max(
                                rf(state[at + GROWN]),
                                pow(clamp(0f, 1f, (popAt - now) / Bubbles.COLLAPSE + (1f + Bubbles.SWELL / Bubbles.COLLAPSE)), 3f) *
                                    (rf(state[at + AT_POP]) * Bubbles.BULGE),
                            ).toArray()
                        }
                        formulas.forEachIndexed { index, formula ->
                            check(formula != null && formula.size <= 32) { "formula $index is ${formula?.size} items long" }
                        }
                        // the debug simulator (DocSim) plays these formulas without the home screen
                        if (known != null) n7.fidgetwidgets.ink.InkDoc.capture?.invoke(
                            n7.fidgetwidgets.ink.InkDoc.Captured(state.copyOf(), formulas.map { it?.copyOf() }, clock.toArray(), unit.toArray(), originX.toArray(), originY.toArray()),
                        )

                        @Suppress("UNCHECKED_CAST")
                        particlesLoop(memory, null, formulas as Array<FloatArray>) {
                            if (haptics) {
                                bubbles.forEachIndexed { index, b ->
                                    val at = PER_BUBBLE + EACH * index
                                    conditionalOperations(ConditionalOperations.TYPE_GT, state[at + POP], 0.5f)
                                    performHaptic(POP_FEEL[b.size][b.variant])
                                    endConditionalOperations()
                                    conditionalOperations(ConditionalOperations.TYPE_GT, state[at + FULL], state[at + WAS_FULL])
                                    performHaptic(Rc.Haptic.SEGMENT_FREQUENT_TICK)
                                    endConditionalOperations()
                                }
                                conditionalOperations(ConditionalOperations.TYPE_GT, state[BURST], state[WAS_BURST])
                                performHaptic(Rc.Haptic.LONG_PRESS)
                                endConditionalOperations()
                            }
                            translate(((w - s * CARD_W) / 2f).toFloat(), ((h - s * CARD_H) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())

                            painter.setColor(COLOR_LABEL).setTextSize(LABEL_SIZE).commit()
                            drawTextAnchored(LABEL, SHEET_X, LABEL_BASELINE, -1f, 0f, 0)
                            painter.setColor(COLOR_COUNT).setTextSize(COUNT_SIZE).commit()
                            val number = createTextFromFloat(state[COUNT], 6, 0, Rc.TextFromFloat.PAD_PRE_NONE)
                            drawTextAnchored(number, docCountX, LABEL_BASELINE + 3f, -1f, 0f, 0)

                            translate(SHEET_X, SHEET_Y)
                            // The clock as the stored moments count it: an hour more on the frames around the hour's turn.
                            val now2 = clock + max(clamp(0f, 1f, (rf(state[CLK]) - clock - 1f) * 1000f) * hour, rf(state[BACK]))
                            val et = rf((now2 - rf(state[EGG_AT])).toFloat())
                            val on = rf(state[EGG_ON])
                            painter.setColor(COLOR_FLAT).commit()
                            // At the start of the egg what is left of the bubbles is sucked into the middle.
                            val p0 = rf(clamp(0f, 1f, et / 0.7f).toFloat())
                            val pull = rf((on * p0 * p0 * (p0 * -2f + 3f)).toFloat())
                            bubbles.forEach { b ->
                                save()
                                translate(((pull * (MID_X - b.x))).toFloat(), ((pull * (MID_Y - b.y))).toFloat())
                                drawCircle(b.x, b.y, 2.4f)
                                restore()
                            }
                            // Each layer of every bubble is scaled about the bubble's centre by its size.
                            fun layer(color: Int, only: (Bubbles.Bubble) -> Boolean, draw: (Bubbles.Bubble) -> Unit) {
                                var started = false
                                bubbles.forEachIndexed { index, b ->
                                    // his bubble is drawn with him, after the others
                                    if (!only(b) || index == guest?.index) return@forEachIndexed
                                    if (!started) {
                                        painter.setColor(color).commit()
                                        started = true
                                    }
                                    val size = state[PER_BUBBLE + EACH * index + SIZE]
                                    save()
                                    scale(size, size, b.x, b.y)
                                    draw(b)
                                    restore()
                                }
                            }
                            for (tone in TONES.indices) layer(TONES[tone], { it.tone == tone }) { drawCircle(it.x, it.y, it.r) }
                            layer(COLOR_LITE, { true }) { drawCircle(it.x - it.r * 0.16f, it.y - it.r * 0.18f, it.r * 0.68f) }
                            layer(COLOR_SHINE, { true }) { drawCircle(it.x - it.r * 0.38f, it.y - it.r * 0.4f, it.r * 0.2f) }
                            if (guest != null && guestIds != null) {
                                val g0 = rf(state[G0])
                                val set = rf(clamp(0f, 1f, abs(g0) * 1000f).toFloat())
                                // the visit's time; on the very first frame (no start yet) where the app made it
                                val gt = rf(((now2 - g0) * set + (set * -1f + 1f) * guest.at).toFloat())
                                BubbleGuestScene.draw(writer, guest.index, gt, rf(state[FT]), clock, state[PER_BUBBLE + EACH * guest.index + SIZE], guestIds)
                            }
                            drawEgg(writer, et, on)
                        }                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    /**
     * The easter egg, in sheet units: a giant soap bubble inflates from the pulled-in remains,
     * turns like a glass globe, wobbles like jelly while it swells towards the viewer, and bursts
     * into a spray of drops flying at the screen, with a flash and a shock ring.
     */
    private fun drawEgg(c: RemoteComposeContextAndroid, et: androidx.compose.remote.creation.RFloat, on: androidx.compose.remote.creation.RFloat) = with(c) {
        // A formula has a length limit: keep the argument as a stored value, not repeated three times.
        fun smooth(x: androidx.compose.remote.creation.RFloat): androidx.compose.remote.creation.RFloat {
            val v = rf(x.toFloat())
            return v * v * (v * -2f + 3f)
        }
        val pi = PI.toFloat()
        // Inflates with an overshoot (ease-out-back).
        val grow = rf(clamp(0f, 1f, (et - 0.6f) / 0.9f).toFloat())
        val g1 = rf((grow - 1f).toFloat())
        val back = rf((g1 * g1 * (g1 * 2.70158f + 1.70158f) + 1f).toFloat())
        val gone = rf(clamp(0f, 1f, (et - BURST_AT) * 1000f).toFloat())
        // Swells towards the viewer, and wobbles like jelly while it does.
        val near = rf((smooth(clamp(0f, 1f, (et - 1.6f) / 1.4f)) * 0.55f + 1f).toFloat())
        val jelly = rf((sin(et * 17f) * 0.09f * clamp(0f, 1f, (et - 1.5f) * 1000f) * clamp(0f, 1f, (et * -1f + (BURST_AT + 0.1f)) / 1.6f)).toFloat())
        val k = rf((on * back * near * (gone * -1f + 1f)).toFloat())

        save()
        translate(MID_X, MID_Y)
        // Its shadow on the sheet below.
        save()
        translate(0f, GIANT * 1.05f)
        scale((k * 1.1f).toFloat(), (k * 0.22f).toFloat())
        painter.setRadialGradient(0f, 0f, GIANT, intArrayOf(0x70000000, 0x00000000), floatArrayOf(0f, 1f), android.graphics.Shader.TileMode.CLAMP).commit()
        drawCircle(0f, 0f, GIANT)
        restore()

        scale((k * (jelly + 1f)).toFloat(), (k * (jelly * -1f + 1f)).toFloat())
        // The film: clear in the middle, coloured towards the rim.
        painter.setRadialGradient(
            0f, 0f, GIANT,
            intArrayOf(0x14FFFFFF, 0x2288CCFF, 0x88A97CFF.toInt(), 0xE6FF9BD6.toInt()), floatArrayOf(0f, 0.62f, 0.86f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        ).commit()
        drawCircle(0f, 0f, GIANT)
        // A rainbow running round the rim.
        save()
        rotate((et * 70f).toFloat(), 0f, 0f)
        painter.setSweepGradient(0f, 0f, intArrayOf(0xFF7FE7FF.toInt(), 0xFFB39BFF.toInt(), 0xFFFF9BD6.toInt(), 0xFFFFE08A.toInt(), 0xFF7FE7FF.toInt()), floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f))
            .setStyle(android.graphics.Paint.Style.STROKE).setStrokeWidth(5f).commit()
        drawCircle(0f, 0f, GIANT - 3f)
        restore()
        painter.setShader(0).setColor(0x38FFFFFF).setStrokeWidth(1.4f).commit()
        // Meridians turning: a glass globe spinning slowly.
        for (m in 0 until 4) {
            save()
            scale(cos(et * 1.6f + m * pi / 4f).toFloat(), 1f)
            drawCircle(0f, 0f, GIANT - 1f)
            restore()
        }
        // Two parallels.
        drawOval(-GIANT * 0.93f, -GIANT * 0.47f, GIANT * 0.93f, -GIANT * 0.27f)
        drawOval(-GIANT * 0.93f, GIANT * 0.27f, GIANT * 0.93f, GIANT * 0.47f)
        painter.setStyle(android.graphics.Paint.Style.FILL).setColor(0xD8FFFFFF.toInt()).commit()
        // The window reflected in it, and a soft glint on the far side.
        drawOval(-GIANT * 0.58f, -GIANT * 0.66f, -GIANT * 0.18f, -GIANT * 0.40f)
        drawCircle(-GIANT * 0.12f, -GIANT * 0.6f, GIANT * 0.06f)
        painter.setColor(0x40FFFFFF).commit()
        drawOval(GIANT * 0.22f, GIANT * 0.38f, GIANT * 0.66f, GIANT * 0.62f)
        restore()

        // ---- the burst
        val u = rf(clamp(0f, 1f, (et - BURST_AT) / 1.1f).toFloat())
        val live = rf((on * gone).toFloat())
        val u1 = rf((u * -1f + 1f).toFloat())
        val fly = rf((u1 * u1 * u1 * -1f + 1f).toFloat())
        val fade = rf(((u * u * u * u) * -1f + 1f).toFloat())
        // A flash, then a ring running outwards.
        val f = rf(clamp(0f, 1f, (et - BURST_AT) / 0.18f).toFloat())
        save()
        translate(MID_X, MID_Y)
        val fk = rf((live * (f * 3f + 1f) * clamp(0f, 1f, (f * -1f + 1f) * 1000f)).toFloat())
        scale(fk.toFloat(), fk.toFloat())
        painter.setColor(0x66FFFFFF).commit()
        drawCircle(0f, 0f, GIANT * 1.5f)
        restore()
        val ring = rf(clamp(0f, 1f, (et - BURST_AT) / 0.55f).toFloat())
        save()
        translate(MID_X, MID_Y)
        val rk = rf((live * (ring * 4f + 1f) * clamp(0f, 1f, (ring * -1f + 1f) * 1000f)).toFloat())
        scale(rk.toFloat(), rk.toFloat())
        painter.setColor(0xA0FFFFFF.toInt()).setStyle(android.graphics.Paint.Style.STROKE).setStrokeWidth(2.5f).commit()
        drawCircle(0f, 0f, GIANT * 1.55f)
        restore()
        painter.setStyle(android.graphics.Paint.Style.FILL).commit()
        // Drops fly out at the screen: further out and bigger as they come closer.
        for (i in 0 until DROPS) {
            val angle = i * 2f * pi / DROPS + ((i * 7) % 5) * 0.09f
            val speed = 0.7f + ((i * 13) % 7) * 0.1f
            val size = 2.6f + (i % 3) * 1.6f
            val reach = rf((fly * (230f * speed) + GIANT * 1.5f).toFloat())
            save()
            translate((reach * kotlin.math.cos(angle) + MID_X).toFloat(), (reach * kotlin.math.sin(angle) + MID_Y).toFloat())
            val r = rf((live * (u * 5f + 1f) * fade * size).toFloat())
            scale(r.toFloat(), r.toFloat())
            painter.setColor(if (i % 2 == 0) 0xE0BFD8FF.toInt() else 0xE0F2C2FF.toInt()).commit()
            drawCircle(0f, 0f, 1f)
            painter.setColor(0xF0FFFFFF.toInt()).commit()
            drawCircle(-0.38f, -0.38f, 0.32f)
            restore()
        }
    }
}
