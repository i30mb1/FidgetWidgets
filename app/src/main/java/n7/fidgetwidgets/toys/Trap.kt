package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.TAP
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window

/**
 * The flytrap, 2×2 (the owner, 18.12.2026; mock-up and how its pictures are made: docs/mockups/flytrap). A fly comes, sits down
 * and walks about; a tap snaps the trap shut in a tenth of a second. Caught: it struggles, is gulped down, one more of the five
 * little flies below lights up. Too early: the fly is off, the empty trap opens again. Easter egg: the fifth fly, and the trap
 * goes for the screen: both jaws shut on the glass, chew, let go.
 *
 * The plant is fourteen pictures of one closing, two at a time (the later one fading in), so it moves smoothly; everything else
 * is moved by formulas. Nobody touches it for a while: no more flies come and the document sleeps (the next tap snaps and calls them).
 */
class TrapWidget : InkProvider(TrapDef)

object TrapDef : InkDef("trap", 260f, 260f, TrapWidget::class.java, 6200, 4760), ToyHost {
    private const val BG = 0xFF141416.toInt()

    // ---- the times, in seconds
    private const val COMES = 1.9f       // the fly flies in
    private const val STAYS = 2.2f       // sits at least so long, at most twice that
    private const val LEAVES = 0.9f
    private const val SHUT = 0.1f
    private const val EMPTY = 0.65f      // since the tap: an empty trap begins to open
    private const val FULL = 2.6f        // one with a fly in it does
    private const val OPENS = 1.5f
    private const val GULP = 2.15f
    const val EGG_LEN = 4.6f
    private const val NEED = 5
    /** Untouched this long, no more flies come; a little later it stops swaying and sleeps. */
    private const val PLAYED = 16f
    private const val LIVES = 24f

    // Glitch's visit: he comes, sits down, touches a hair himself; held, spat out, off
    private const val G_SITS = 1.9f
    private const val G_SNAP = 5.1f
    private const val G_HOLD = 3.7f
    private const val G_OPENS = 0.28f
    private const val G_OFF = 3.7f

    private object E { const val T = 0; const val A = 1; const val HELD = 2; const val F = 3; const val HERE = 4; const val GF = 5; const val RND = 6; const val G = 7; const val ATE = 8; const val ET = 9; const val QUIET = 10; const val GT = 11; const val SN = 12 }

    const val SNAP = FIRST       // the last snap
    const val HELD = FIRST + 1   // 1: with the fly in it
    const val FLY = FIRST + 2    // when the fly comes (it may be yet to)
    const val RND = FIRST + 3    // this fly's luck: where it sits, how long, from which side
    const val GO = FIRST + 4     // when it left
    private const val GF = FIRST + 5     // how long it had been here by then
    const val ATE = FIRST + 6
    const val EGG = FIRST + 7
    const val TOLD = FIRST + 8   // told to the app with a tap: 0 nothing, 1 missed, 2 caught, 3 caught the fifth. Between taps it says what one would do now: a quick tap hands over the value from before it
    private const val BORN = FIRST + 9   // Glitch: when he came
    private const val SLOTS = 10

    // ---- the pictures
    private const val STEPS = 14
    private class Piece(val s: Shiny, val x: Float, val y: Float, val w: Float, val h: Float)
    @Volatile private var boxes: Map<String, FloatArray>? = null
    private fun piece(context: Context, name: String): Piece {
        val b = (boxes ?: context.assets.open("trap/boxes.txt").bufferedReader().readLines().filter { it.isNotBlank() }
            .associate { l -> l.split(' ').let { p -> p[0] to FloatArray(4) { p[it + 1].toFloat() } } }.also { boxes = it }).getValue(name)
        return Piece(Shiny.of(context, "trap/$name"), b[0], b[1], b[2], b[3])
    }
    private fun Ink.put(p: Piece, dx: Float = 0f, dy: Float = 0f, alpha: X? = null) = image(p.s.bmp, p.s.enc, p.x + dx, p.y + dy, p.w, p.h, alpha)

    /** The drawing is on a card 200 × 200, as in the mock-up. [guest]: Glitch in place of the fly. */
    private fun draw(context: Context, guest: Boolean = here(context)): Ink = Ink().apply {
        val t = V(E.T); val a = V(E.A); val held = V(E.HELD); val et = V(E.ET); val quiet = V(E.QUIET); val gt = V(E.GT); val sn = V(E.SN)
        box(0f, 0f, w, h, 0f, BG)
        ops += Ink.Push(k(0f), k(0f), null, k(1.3f), k(1.3f))
        Shiny.of(context, "trap/glow").let { shiny(it, 100f, 96f, 200f) }

        val egg = window(et, 0f, EGG_LEN)
        // ---- how far it is shut, 0..1
        val hold = if (guest) k(G_HOLD) else held * (FULL - EMPTY) + EMPTY
        val going = clamp01(a * (1f / SHUT))
        val own = going * going * (1f - smooth((a - hold) * (1f / (if (guest) G_OPENS else OPENS))))
        val c = lerp(own, step(et - 2.6f) * (1f - smooth((et - 3.6f) / 0.8f)), egg)
        val at = min(c * (STEPS - 1f), STEPS - 1.001f)
        val n = floor(at)
        val part = at - n
        fun plant(kind: String) {
            val p = List(STEPS) { piece(context, "${kind}_$it") }
            for (i in 0 until STEPS - 1) pick(n, i) { put(p[i]); put(p[i + 1], alpha = part) }
        }

        // ---- how it is thrown about
        val alive = clamp01((LIVES - quiet) * (1f / 4f))
        val hit = spring(a - SHUT, 60f, 9f)
        // a tap while it is busy: it shivers
        val poke = spring(quiet, 38f, 7f) * step(a - quiet - 0.15f)
        val every = if (guest) 0.62f else 0.55f
        val fight = spring((a - 0.35f) % every, 44f, 6f) * (if (guest) window(a, 0.35f, 3.1f) else window(a, 0.35f, 2.0f) * held)
        // the egg: leans back, goes for the glass; comes home small and shut
        val back = smooth(et / 0.55f) * (1f - smooth((et - 0.6f) / 0.12f)) * egg
        val lunge = smooth((et - 0.6f) / 0.26f)
        val late = step(et - 2.6f)
        val eggBig = lerp(1f - back * 0.16f + lunge * 1.9f, smooth((et - 2.9f) / 0.7f) * 0.45f + 0.55f, late)
        val feel = if (guest) smooth((a - 3.15f) / 0.5f) * step(G_HOLD - a) * (sin(t * 70f) * 0.014f + 0.09f) - spring(a - G_HOLD + 0.06f, 24f, 6f) * 0.07f
            else bump(a, GULP, GULP + 0.14f, GULP + 0.16f, GULP + 0.36f) * held * -0.05f
        val big = lerp(feel + 1f, eggBig, egg)
        val visible = 1f - window(et, 0.9f, 2.6f)

        only(visible) {
            // held by the end of its stem, at the card's edge (else its cut shows); only what grows past its size grows from the middle
            val more = max(big - 1f, k(0f))
            at(more * -100f, more * 21f + hit * 4f + 125f + (back * 8f - lunge * (1f - late) * 6f) * egg, sin(t * 1.1f) * 0.5f * alive + hit * 1.2f + fight * 2.4f + poke * 2f, big) {
                at(0f, -121f) {
                    put(piece(context, "stem"))
                    plant("trap")
                    if (guest) sitter(t, a, gt, sn) else prey(context, t, a, held)
                    // what is in front of the one inside: the near half alone
                    only(if (guest) sn * step(G_HOLD + G_OPENS - a) else held * step(SHUT - a)) { plant("near") }
                }
            }
        }
        if (guest) visitor(t, a, gt, sn) else { flying(context, t); score(context, a, held, egg) }
        bite(context, et)
        ops += Ink.Pop
    }

    // ---- the fly: where it is while it comes, sits, walks and leaves
    private class Way(val x: X, val y: X, val flip: X, val out: X, val walks: X)
    private fun way(): Way {
        val here = V(E.HERE); val rnd = V(E.RND); val g = V(E.G)
        val f = lerp(V(E.GF), V(E.F), here)
        val flip = step((rnd * 7f) % 1f - 0.5f) * 2f - 1f
        val u = clamp01(f * (1f / COMES))
        val e = smooth(u)
        val go = clamp01((f - COMES - 0.4f) / (rnd * STAYS + (STAYS - 0.8f)))
        val spot = clamp(rnd * 1.3f - 0.65f + flip * go * 0.34f, -1f, 1f)
        val round = (1f - u) * 26f
        // off: to the side it came to, and up
        val o = clamp01(clamp01(g * (1f / LEAVES)) * (1f - here))
        val x = lerp(flip * -125f + 100f, spot * 31f + 105.5f, e) + sin(f * 7.3f) * round + flip * (o * o * 150f)
        val y = lerp(k(18f), spot * 5.6f + 94.6f, e) + cos(f * 6.1f) * round * 0.8f - sin(u * 3.1416f) * 14f - pow(o, k(1.4f)) * 190f
        return Way(x, y, flip, o, step(go) * step(1f - go))
    }

    private fun Ink.body(context: Context, frame: X?, way: Way) = at(0f, 0f, null, way.flip, k(1f)) {
        if (frame == null) put(piece(context, "fly_0"), -43f, -43f)
        else for (i in 0..2) pick(frame, i) { put(piece(context, "fly_$i"), -43f, -43f) }
    }

    /** Sitting on the far half, or going down with it. */
    private fun Ink.prey(context: Context, t: X, a: X, held: X) {
        val f = V(E.F); val here = V(E.HERE)
        val way = way()
        only(max(here * step(f - COMES) * step(V(E.RND) * STAYS + (COMES + STAYS) - f), held * step(a) * step(SHUT - a))) {
            at(way.x - 2f, way.y + 5f, null, k(17f), k(6f)) { circle(0f, 0f, 1f, 0x66140004) }
            at(way.x, way.y - 4f) { body(context, floor((t * 14f) % 3f) * way.walks, way) }
        }
    }

    private fun Ink.flying(context: Context, t: X) {
        val here = V(E.HERE)
        val way = way()
        only(max(here * window(V(E.F), 0f, COMES), (1f - here) * window(V(E.G), 0f, LEAVES))) {
            at(way.x, way.y, sin(t * 9f) * 10f, way.out * 0.63f + 1f) {
                // wings too fast to see
                at(0f, 0f, null, way.flip, k(1f)) {
                    for (i in 0..1) at(k(-8f), k(-8f), sin(t * 90f + i) * 14f + (i * 77f - 126f)) { at(15f, 0f, null, k(17f), k(6.5f)) { circle(0f, 0f, 1f, 0x4DD6E8F0) } }
                }
                body(context, null, way)
            }
        }
    }

    /** The five below: the only counter. */
    private fun Ink.score(context: Context, a: X, held: X, egg: X) {
        val lit = V(E.ATE) - held * step(FULL - 0.1f - a)      // the one inside counts once it is swallowed
        val on = Shiny.of(context, "trap/mark"); val off = Shiny.of(context, "trap/none")
        only(1f - egg) {
            for (i in 0 until NEED) {
                val x = 66.5f + i * 17f
                shiny(off, x, 180f, 17f)
                only(step(lit - (i + 0.5f))) { shiny(on, x, 180f, 17f) }
            }
        }
    }

    /** The egg: both jaws on the glass, seen from inside; two bites more, and it lets go. */
    private fun Ink.bite(context: Context, et: X) {
        only(window(et, 0.78f, 3.5f)) {
            image(Shiny.of(context, "trap/dark").let { it.bmp }, Shiny.of(context, "trap/dark").enc, -100f, -70f, 400f, 340f, smooth((et - 0.78f) / 0.12f) * (1f - smooth((et - 2.9f) / 0.5f)) * 0.95f)
            val shut = clamp01((et - 0.78f) / 0.12f)
            val gap = (1f - shut * shut) * 130f + (bump(et, 1.5f, 1.72f, 1.74f, 1.9f) + bump(et, 2.0f, 2.22f, 2.24f, 2.4f)) * 26f + smooth((et - 2.85f) / 0.65f) * 150f
            val jolt = spring(et - 0.9f, 70f, 7f) * 5f + (spring(et - 1.9f, 70f, 9f) + spring(et - 2.4f, 70f, 9f)) * 3f
            val jaw = piece(context, "jaw")
            at(jolt, jolt * 0.6f) {
                at(k(108f), 138f - gap, null, k(-1.12f), k(-1.12f)) { put(jaw, -112f, -44f) }
                at(k(98f), gap + 62f, null, k(1.12f)) { put(jaw, -112f, -44f) }
            }
        }
    }

    // ---- Glitch
    private const val GS = 0.3f
    private fun here(context: Context) = Visits.at(context, Visits.TRAP, TrapWidget::class.java)

    /** On the far half until it shuts; then only his eyes in the slit. */
    private fun Ink.sitter(t: X, a: X, gt: X, sn: X) {
        only(step(gt - G_SITS) * (1f - sn * step(a - SHUT))) {
            val down = sn * clamp01(a * (1f / SHUT))
            toyGhost(GhostArt.GLOSS, k(105.5f), sin(t * 3f) * 1.6f + 54f + down * 14f, 1f * GS - down * 0.06f, t, gx = sin(t * 0.9f) * 0.6f, gy = sn * -0.8f + 0.2f, mouth = sn)
        }
        only(sn * window(a, SHUT, G_HOLD)) {
            at(sin(a * 1.7f) * 9f + 98f, k(91f), k(6f)) {
                val open = 1f - window(a % 0.9f, 0f, 0.1f) * 0.8f
                for (s in listOf(-1f, 1f)) {
                    val x = sin(a * 5f) * 2f + s * 7f
                    circle(x, k(0f), open * 6f, 0x40FFFFFF)
                    box(x - 2.2f, open * -3.4f, k(4.4f), open * 6.8f, 2.2f, 0xFFFFFAF0.toInt())
                }
            }
        }
    }

    /** In the air: on his way in, and thrown at the viewer. */
    private fun Ink.visitor(t: X, a: X, gt: X, sn: X) {
        only(window(gt, 0f, G_SITS)) {
            val u = smooth(gt / 1.8f)
            toyGhost(GhostArt.GLOSS, lerp(235f, 105.5f, u), lerp(8f, 58f, u) + sin(t * 3f) * (4f - u * 2.4f), k(GS), t, gx = k(-0.6f), gy = k(0.5f))
        }
        val p = a - G_HOLD
        only(sn * window(p, 0f, G_OFF)) {
            val u = clamp01(p / 0.55f)
            val q = clamp01((p - 2.6f) / 1.1f)
            val turn = clamp01(p / 0.75f)
            val s = sin(turn * 3.1416f) * 0.46f + GS
            at(lerp(105f, 118f, u) + q * q * 142f, lerp(98f, 76f, u) - sin(u * 3.1416f) * 52f - q * 30f + sin(t * 3f) * 3f, turn * 360f + sin(p * 50f) * 7f * window(p, 0.8f, 1.4f)) {
                toyGhost(GhostArt.GLOSS, k(0f), s * -(GhostArt.U * 1.1f), s, t, glitch = (1f - turn) * 0.5f, squeeze = window(p, 0.75f, 2.6f), mouth = 1f - turn)
            }
        }
        fun says(text: String, x: Float, y: Float, on: X) = at(x, y, null, k(0.8f)) { toySay(text, k(0f), k(0f), on) }
        says("о, мягко", 132f, 42f, window(gt, 2.1f, 4.4f) * (1f - sn))
        says("ПУСТИ", 100f, 32f, sn * window(a, 1.1f, 3.3f))
        says("тьфу, слюни", 138f, 40f, sn * window(p, 0.85f, 2.5f))
    }

    // ---- the document
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val guest = here(context)
        return InkDoc.build(
            profile.withEncodedImages(), w, h, "Trap", SLOTS, draw(context, guest), BG, if (homeScreen) touchActionId() else null,
            update = {
                fun d(x: androidx.compose.remote.creation.RFloat) = c.rf(x.toFloat())
                val now = d(clock + SHIFT)
                val a = d(now - v(SNAP))
                if (guest) {
                    set(BORN, with(c) { v(BORN) + step(v(InkDoc.WARM) * -1f + 2.5f) * (now - v(BORN)) - v(BACK) })
                    // a tap once he sits, or his own clumsiness: once a visit
                    val gt = d(now - v(BORN))
                    val due = d(androidx.compose.remote.creation.max(v(TAP) * step(gt - G_SITS), step(gt - G_SNAP)))
                    val hit = d(step(v(BORN) - v(SNAP)) * step(v(BORN) - 1f) * due)
                    set(SNAP, v(SNAP) + hit * (now - v(SNAP)) - v(BACK))
                    set(TOLD, androidx.compose.remote.creation.max(step(a * -1f + 0.9f), step(v(BORN) - v(SNAP)) * step(gt - G_SITS)) * 2f)
                } else {
                    val f = d(now - v(FLY))
                    val g = d(now - v(GO))
                    val here = d(step(v(FLY) - v(GO)))
                    val stay = d(v(RND) * STAYS + (COMES + STAYS))
                    val rest = d(step(a - v(HELD) * (FULL - EMPTY) - (EMPTY + OPENS)) * step(now - v(EGG) - EGG_LEN))      // open, and no egg
                    val hit = d(v(TAP) * rest)
                    val sits = d(here * step(f - COMES) * step(stay - f))
                    val got = d(hit * sits)
                    // off by itself, or frightened by the snap while still in the air
                    val off = d(here * androidx.compose.remote.creation.max(step(f - stay), hit * step(f) * step(f * -1f + COMES)))
                    set(SNAP, v(SNAP) + hit * (now - v(SNAP)) - v(BACK))
                    set(HELD, v(HELD) + hit * (sits - v(HELD)))
                    set(GF, v(GF) + androidx.compose.remote.creation.max(got, off) * (f - v(GF)))
                    // (caught: "left" the moment it came, so nobody sees it go)
                    set(GO, v(GO) + off * (now - v(GO)) + got * (v(FLY) + 0.01f - v(GO)) - v(BACK))
                    // the next one: while somebody plays, or has just put the widget there
                    val played = d(step(v(EVT_AT) + PLAYED - clock) * step(v(InkDoc.WARM) - 6f) * step(v(ATE) * -1f + (NEED - 0.5f)))
                    val next = d((here * -1f + 1f) * step(g - LEAVES) * rest * (hit * -1f + 1f) * played)
                    set(FLY, v(FLY) + next * (now + 0.3f + rand(clock, 2f) * 1.1f - v(FLY)) - v(BACK))
                    set(RND, v(RND) + next * (rand(clock) - v(RND)))
                    val bites = d(step(v(ATE) - (NEED - 0.5f)) * rest)
                    set(ATE, (v(ATE) + got) * (bites * -1f + 1f))
                    set(EGG, v(EGG) + bites * (now - v(EGG)) - v(BACK))
                    val would = d(rest * (sits * (step(v(ATE) - (NEED - 1.5f)) + 1f) + 1f))
                    set(TOLD, androidx.compose.remote.creation.max(would, step(a * -1f + 0.9f) * (v(HELD) + 1f + step(v(ATE) - (NEED - 0.5f)))))
                }
            },
            values = {
                val now = stored(clock + SHIFT + back)
                with(c) {
                    val sure = { x: androidx.compose.remote.creation.RFloat -> androidx.compose.remote.creation.clamp(0f, 1f, x * 1000000f) }
                    arrayOf(clock, stored(now - v(SNAP)), v(HELD), stored(now - v(FLY)), stored(sure(v(FLY) - v(GO))), v(GF), v(RND), stored(now - v(GO)), v(ATE), stored(now - v(EGG)),
                        stored(clock - v(EVT_AT) + back), stored(now - v(BORN)), stored(sure(v(SNAP) - v(BORN))))
                }
            },
            extra = intArrayOf(TOLD),
            busy = if (guest) null else { {
                // in two parts: one formula holds 32 elements at most
                val fly = c.rf(androidx.compose.remote.creation.max(step(v(FLY) - v(GO)), step(v(GO) + (1f - SHIFT) - clock)).toFloat())
                val rest = c.rf(androidx.compose.remote.creation.max(step(v(EVT_AT) + LIVES - clock), step(v(EGG) + (EGG_LEN + 0.5f - SHIFT) - clock)).toFloat())
                androidx.compose.remote.creation.max(fly, rest)
            } },
        )
    }

    // ---- the app's copy: the same play, for the picture on older phones
    private val luck = java.util.Random()
    private var snapAt = -100f
    private var full = false
    private var flyAt = -50f
    private var goAt = -40f
    private var stayed = 0f
    private var rnd = 0.4f
    private var ate = 0
    private var eggAt = -100f
    private var lastTap = -100f
    private var cameAt = -100f

    private fun opened(t: Float) = t - snapAt > (if (full) FULL else EMPTY) + OPENS && t - eggAt > EGG_LEN

    /** What has happened by [t] without a tap: the fly left, the next one was sent for, the egg began. */
    @Synchronized private fun live(t: Float) {
        if (flyAt > goAt && t - flyAt > COMES + STAYS + rnd * STAYS) { stayed = COMES + STAYS + rnd * STAYS; goAt = flyAt + stayed }
        if (!opened(t)) return
        if (ate >= NEED) { ate = 0; eggAt = t; return }
        if (flyAt <= goAt && t - goAt > LEAVES && t - lastTap < PLAYED) { flyAt = t + 0.3f + luck.nextFloat() * 1.1f; rnd = luck.nextFloat() }
    }

    override fun ink(context: Context): Ink = draw(context, guest(context))
    private fun guest(context: Context) = !still && here(context)

    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: a fly has sat down
        if (still) return sample(f = 3f, rnd = 0.55f, ate = 2)
        live(t)
        if (guest(context)) {
            if (snapAt < cameAt && t - cameAt > G_SNAP) snapAt = cameAt + G_SNAP
            return floatArrayOf(t, t - snapAt, 1f, 100f, 0f, 0f, 0f, 100f, 0f, 100f, t - lastTap, t - cameAt, if (snapAt >= cameAt) 1f else 0f)
        }
        return floatArrayOf(t, t - snapAt, if (full) 1f else 0f, t - flyAt, if (flyAt > goAt) 1f else 0f, stayed, rnd, t - goAt, ate.toFloat(), t - eggAt, t - lastTap, 100f, 0f)
    }
    override fun moving(t: Float) = t - lastTap < LIVES || flyAt > goAt || !opened(t) || t - cameAt < G_SNAP + G_HOLD + G_OFF

    private var told = -1f
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        told = extra.getOrElse(0) { -1f }
        try { tap(context, x, y) } finally { told = -1f }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        Visits.touch(context, Visits.TRAP)
        val t = now()
        val guest = here(context)
        // the home screen's copy says itself what the tap did; the picture's is worked out here
        val did: Int
        if (told >= 0f) {
            if (t - snapAt < 0.9f) return
            did = told.toInt()
            if (did > 0) snapAt = t
            lastTap = t
        } else if (guest) {
            did = if (snapAt < cameAt && t - cameAt > G_SITS) 2 else 0
            if (did > 0) snapAt = t
            lastTap = t
        } else synchronized(this) {
            live(t)
            lastTap = t
            if (!opened(t)) did = 0
            else {
                val f = t - flyAt
                val here = flyAt > goAt
                snapAt = t
                full = here && f > COMES
                if (full) { stayed = f; goAt = flyAt + 0.01f; flyAt = goAt - 0.005f; ate++ }
                else if (here && f > 0f) { stayed = f; goAt = t }
                did = if (!full) 1 else if (ate >= NEED) 3 else 2
            }
        }
        if (guest && did > 0) Visits.comeHomeLater(context, ((G_HOLD + G_OFF) * 1000).toLong(), Visits.TRAP)
        if (Toys.haptics(context, key)) InkWidgets.buzz(context, feel(did, guest))
    }

    private fun feel(did: Int, guest: Boolean): List<Triple<Float, Long, Int>> = buildList {
        if (did == 0) { add(Triple(0f, 10L, 90)); return@buildList }
        add(Triple(0f, 26L, 255))
        if (did == 1) return@buildList
        // it beats against the walls, weaker and weaker; then the gulp
        for (i in 0 until if (guest) 5 else 3) { val s = 0.35f + i * if (guest) 0.62f else 0.55f; for (j in 0..2) add(Triple(s + j * 0.07f, 12L, 170 - i * 25 - j * 35)) }
        if (guest) { add(Triple(G_HOLD, 30L, 230)); return@buildList }
        add(Triple(GULP + 0.1f, 40L, 120))
        if (did < 3) return@buildList
        val e = FULL + OPENS
        add(Triple(e + 0.62f, 60L, 90)); add(Triple(e + 0.9f, 70L, 255)); add(Triple(e + 1.9f, 35L, 220)); add(Triple(e + 2.4f, 35L, 220))
    }

    /** His whole visit; a tap only makes it shorter. */
    val VISIT_MS = ((G_SNAP + G_HOLD + G_OFF + 0.6f) * 1000).toLong()

    /** He came or went ([Visits]): the visit is played once and ends by itself. */
    fun send(context: Context) {
        if (here(context)) {
            cameAt = now()
            Visits.comeHomeLater(context, VISIT_MS, Visits.TRAP)
        }
        refresh(context)
    }

    // ---- for the self-check
    private fun sample(a: Float = 100f, held: Float = 0f, f: Float = 100f, here: Float = 1f, gf: Float = 0f, rnd: Float = 0.4f, g: Float = 100f, ate: Int = 0, et: Float = 100f, gt: Float = 100f, sn: Float = 0f) =
        floatArrayOf(2f + a % 10f, a, held, f, here, gf, rnd, g, ate.toFloat(), et, 5f, gt, sn)

    override fun samples(context: Context): List<Pair<String, FloatArray>> = buildList {
        add("летит" to sample(f = 1f)); add("села" to sample(f = 2.2f)); add("ползёт" to sample(f = 3.3f, rnd = 0.8f)); add("улетает" to sample(here = 0f, gf = 5f, g = 0.35f))
        for (x in listOf(0.05f, 0.08f, 0.14f, 0.4f, 2.3f, 3.2f)) add("поймала $x" to sample(a = x, held = 1f, here = 0f, gf = 2.6f, ate = 3))
        add("мимо 0.3" to sample(a = 0.3f, here = 0f, gf = 1f, g = 0.3f))
        for (x in listOf(0.4f, 0.72f, 0.82f, 0.92f, 1.72f, 2.5f, 3.1f, 3.4f, 4f)) add("укус $x" to sample(et = x))
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> = buildList {
        for (x in listOf(0.8f, 1.6f, 3f)) add("гость $x" to sample(gt = x))
        for (x in listOf(0.05f, 0.09f, 0.6f, 1.6f, 3.6f, 3.8f, 4f, 4.3f, 5f, 6.8f)) add("схвачен $x" to sample(a = x, gt = 5.1f + x, sn = 1f))
    }
}
