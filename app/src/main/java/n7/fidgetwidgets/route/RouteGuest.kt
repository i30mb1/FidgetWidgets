package n7.fidgetwidgets.route

import android.content.Context
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ghost.GhostArt.BODY_W
import n7.fidgetwidgets.ghost.GhostArt.HB
import n7.fidgetwidgets.ghost.GhostArt.PAD
import n7.fidgetwidgets.ghost.GhostArt.SLICES
import n7.fidgetwidgets.ghost.GhostArt.U
import n7.fidgetwidgets.ghost.Ghosts
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window

/**
 * Glitch helps at «Маршрут» (the board of 01.12.2026): two short games lost in a row call him ([RouteHelp]). He flies in
 * («смотри за мной»), then walks the next way ahead of the light: every cell lights ultraviolet as he hovers over it, a
 * trail of short scanlines behind him. Then «твоя очередь»: he waits beside the grid, his eyes on the cells you tap.
 * Repeated right: «верно!», a bounce of joy, off home. A mistake with him there: he shows the same way once more (two
 * shows a visit at most), then gives up and flies off. A minute with nothing played: he flies off too.
 *
 * The same numbers drive the document and the picture for older phones ([RouteDef.E]): since he came, how many shows
 * (0..2 while he is here, [LEFT] once he gave up, [WON] once you made it), since the win, the cell after the one the
 * show is at, and how long nothing has been played.
 */
internal object RouteGuest {
    /** The show's step while he walks it (the light alone takes 0.55 s: he is slower, it is a lesson). */
    const val STEP = 0.9f
    /** He has flown in; the first show begins; after a mistake the show begins again. */
    const val ARRIVE = 1.4f
    const val FIRST = 1.5f
    const val AGAIN = 1.6f
    /** "верно!": the bounce of joy, the flight off; the next round waits until he is gone. */
    const val JOY = 1.5f
    const val OFF = 1.1f
    const val STAY = 2.8f
    /** After the second mistake he watches the cross for a moment, then flies off. */
    const val SIGH = 1.0f
    /** Nothing played this long (s): he flies off. The app sends him home a little later (its own timer, [IDLE_MS]). */
    const val IDLE = 60f
    const val IDLE_MS = 64_000L
    /** When the app sends him home: after the win (joy and flight played), after giving up (the sigh and flight played). */
    const val FAREWELL_MS = 2_700L
    const val GIVE_UP_MS = 2_300L
    /** The shows count: at most [SHOWS]; then [LEFT] (gave up) or [WON]. */
    const val SHOWS = 2
    const val LEFT = 3
    const val WON = 10

    /** His places on a card: his size, where he flies in from and to, where he waits, where he flies off to. */
    class Spots(val u: Float, val x0: Float, val y0: Float, val ax: Float, val ay: Float, val wx: Float, val wy: Float, val ex: Float, val ey: Float) {
        val s = u / U
    }
    /** Wide: as on the board (its pixels halved). Square: the strip right of the grid. */
    private val WIDE = Spots(15f, 565f, 45f, 370f, 60f, 380f, 200f, 575f, 20f)
    private val SQUARE = Spots(13f, 300f, 60f, 239f, 104f, 239f, 172f, 300f, -30f)
    fun spots(l: RouteDef.Lay) = if (l.wide) WIDE else SQUARE

    private fun same(x: X, n: Int): X = 1f - step(abs(x - n.toFloat()) - 0.5f)
    /** The middle of cell [c] (a number that may move); +0.5 so that 3 / 3 never lands a hair under 1. */
    private fun cellX(l: RouteDef.Lay, c: X): X { val row = floor((c + 0.5f) * (1f / 3f)); return (c - row * 3f) * l.pitch + (l.bx + l.size / 2f) }
    private fun cellY(l: RouteDef.Lay, c: X): X = floor((c + 0.5f) * (1f / 3f)) * l.pitch + (l.by + l.size / 2f)

    /** What the game's own captions and hints must give way to while he is here. */
    class Quiet(val captions: X, val hints: X)

    /**
     * Glitch and his captions, over the game ([stepLen]: the show's step in this drawing). Returns what the game's own
     * captions and hints must give way to.
     */
    fun Ink.guest(context: Context, l: RouteDef.Lay, stepLen: Float, lead: Float): Quiet {
        val E = RouteDef.E
        val sp = spots(l)
        val t = V(E.T); val gt = V(E.GT); val shows = V(E.SHOWS); val won = V(E.WON); val idle = V(E.IDLE)
        val on = V(E.ON); val pause = V(E.PAUSE); val st = V(E.ST); val len = V(E.LEN); val ft = V(E.FT); val tt = V(E.TT)
        val present = step(2.5f - shows) * step(IDLE - idle)
        val shows0 = same(shows, 0)
        val wonOn = same(shows, WON)
        val leftOn = same(shows, LEFT)

        // ---- the show: from the cell he is at (or his perch, before the first cell) to the next one (or his waiting place)
        val s = (st - lead) * (1f / stepLen)
        val sidx = floor(s)
        val frac = s - sidx
        val input = on * (1f - pause) * step(s - len)
        val flying = on * (1f - pause) * (1f - step(s - len)) * present
        val pre = 1f - step(st - lead)
        val last = step(sidx + 1.5f - len)
        val first = same(shows, 1)
        val perchX = first * (sp.ax - sp.wx) + sp.wx
        val perchY = first * (sp.ay - sp.wy) + sp.wy
        val ax = lerp(cellX(l, V(E.SHOWC)), perchX, pre)
        val ay = lerp(cellY(l, V(E.SHOWC)) - 4f, perchY, pre)
        val bx = lerp(cellX(l, V(E.NEXTC)), k(sp.wx), last)
        val by = lerp(cellY(l, V(E.NEXTC)) - 4f, k(sp.wy), last)
        val raw = (frac - 0.5f) * 2f
        val mm = smooth(raw)
        val hop = sin(mm * 3.1416f)
        val showX = lerp(ax, bx, mm)
        val showY = lerp(ay, by, mm) - hop * (sp.u * 0.7f) + sin(t * 3f) * 1.5f

        // ---- standing: flying in, waiting beside the grid, the bounce of joy; then off past the edge
        val arr = easeOut(gt * (1f / ARRIVE))
        val lt = wonOn * (won - JOY) + leftOn * (ft - SIGH) + step(2.5f - shows) * step(idle - IDLE) * (idle - IDLE)
        val off = smooth(lt * (1f / OFF))
        val joy = wonOn * window(won, 0f, JOY) + shows0 * (1f - step(gt - ARRIVE)) * 0.6f
        val standX0 = shows0 * (lerp(sp.x0, sp.ax, arr) - sp.wx) + sp.wx
        val standY0 = shows0 * (lerp(sp.y0, sp.ay, arr) - sp.wy) + sp.wy
        val standX = lerp(standX0, k(sp.ex), off)
        val standY = lerp(standY0, k(sp.ey), off) + sin(t * 1.7f) * 2.5f * (1f - off) - abs(sin(t * 9f)) * (sp.u * 0.25f) * joy

        val gx = flying * (showX - standX) + standX
        val gy = flying * (showY - standY) + standY
        val visible = clamp01(present + wonOn + leftOn + step(2.5f - shows) * step(idle - IDLE)) * (1f - step(lt - OFF - 0.05f))

        // ---- the trail: short scanlines left behind along the way he moves, fading with distance
        val trailY = sp.u * 1.0f
        only(flying * step(raw)) {
            for (i in 1..8) {
                val m = clamp01(raw - i * 0.05f)
                val g = clamp01((raw - i * 0.05f) * 6f) * clamp01((1f - raw) * 4f + 0.15f)
                val a = (0x5A * (1f - i / 9f)).toInt().coerceIn(0, 255)
                at(lerp(ax, bx, smooth(m)) + (((i * 7) % 5) - 2f) * (sp.u / 15f), lerp(ay, by, smooth(m)) + trailY + i * 0.75f) {
                    gate(g) { box(-sp.u * 0.47f, 0f, sp.u * 0.94f, 1.6f, 0.8f, (a shl 24) or 0xF4F4F6) }
                }
            }
        }

        // ---- his eyes: on the way ahead while he flies, on the cell you tapped (for a moment), else on the grid, wandering
        val recent = window(tt, 0f, 1.2f) * (1f - flying) * present
        val reach = if (l.wide) 125f else 110f
        val lookX = flying * clamp((bx - ax) * (1f / 60f), -1f, 1f) +
            recent * clamp((cellX(l, V(E.LASTC)) - gx) * (1f / reach), -1f, 1f) + (1f - flying) * (1f - recent) * (sin(t * 0.8f) * 0.35f - 0.35f)
        val lookY = recent * clamp((cellY(l, V(E.LASTC)) - gy) * (1f / reach), -1f, 1f)
        val tilt = flying * clamp((bx - ax) * (1f / 68f), -1f, 1f) * hop * 10f - off * 12f + recent * lookX * 4f
        // landing and the joy: a squash on a spring
        val squash = shows0 * spring(gt - ARRIVE, 16f, 5f) * 0.12f + wonOn * spring(won, 14f, 4f) * 0.15f
        val glitch = shows0 * (1f - arr) * 0.7f + off * 0.5f + flying * window(st, 0f, 0.2f) * 0.6f
        only(visible) { at(gx, gy, tilt, 1f - squash * 0.6f, squash + 1f) { routeGhost(context, sp.s, t, glitch, lookX, lookY) } }

        // ---- his captions: in the console's line on the wide card; in a strip at the bottom of the square one, for a moment
        val inShow = present * (shows0 * step(gt - ARRIVE) + (1f - shows0) * on * (1f - pause) * (1f - input))
        val turn = present * input * (1f - shows0)
        val wonCap = wonOn * window(won, 0f, STAY)
        val again = same(shows, 2)
        if (l.wide) {
            only(inShow * (1f - again)) { words("смотри за мной", l.rx, 138f, 15f, FG, bold = true) }
            only(inShow * again) { words("смотри ещё раз", l.rx, 138f, 15f, FG, bold = true) }
            only(turn) { words("твоя очередь", l.rx, 138f, 15f, FG, bold = true) }
            only(wonCap) { words("верно!", l.rx, 138f, 15f, UV, bold = true) }
        } else {
            val turnNow = turn * window(st - len * stepLen - lead, 0f, 2.2f)
            only(clamp01(inShow + turnNow + wonCap)) { box(0f, 229f, 260f, 31f, 0f, BG) }
            only(inShow * (1f - again)) { words("смотри за мной", 130f, 245f, 12f, FG, anchor = 0f, bold = true) }
            only(inShow * again) { words("смотри ещё раз", 130f, 245f, 12f, FG, anchor = 0f, bold = true) }
            only(turnNow) { words("твоя очередь", 130f, 245f, 12f, FG, anchor = 0f, bold = true) }
            only(wonCap) { words("верно!", 130f, 245f, 12f, UV, anchor = 0f, bold = true) }
        }
        return Quiet(clamp01(inShow + turn + wonCap), present)
    }

    private const val BG = 0xFF0B0B0C.toInt()
    private const val FG = 0xFFF1EFE9.toInt()
    private const val UV = n7.fidgetwidgets.ui.Ds.ACCENT
    private const val EYE = 0xFF0B1B2C.toInt()

    /**
     * Glitch as [n7.fidgetwidgets.ghost.miniGhost] draws him, centred on his body (not on the top of his head) and with
     * eyes that look: [lookX], [lookY] -1..1 move the pupils and the mouth a little that way. [s] times his size.
     */
    private fun Ink.routeGhost(context: Context, s: Float, t: X, glitch: X, lookX: X, lookY: X) {
        val look = GhostArt.look(Ghosts.style(context))
        val tailX = floatArrayOf(0f, 0.14f, -0.06f, 0.22f)
        at(k(0f), k(-0.86f * U * s), null, k(s), k(s)) {
            for (kk in 3 downTo 0) {
                val b = look.bars[0][kk]
                val bx = sin(t * 3.2f - kk * 0.9f) * (U * 0.1f * (kk + 1)) + tailX[kk] * U + sin(t * 61f + kk * 5.1f) * (U * 0.7f) * glitch
                at(bx, k(HB * U + 0.12f * U + kk * 0.3f * U)) { image(b.bmp, b.enc, -b.w / 2f, -PAD, b.w, b.h) }
            }
            for (i in 0 until SLICES) {
                val sl = look.slices[0][i]
                at(sin(t * 61f + i * 7.3f) * (U * 0.8f) * glitch, k(0f)) { image(sl.bmp, sl.enc, -BODY_W / 2f, sl.y0, sl.w, sl.h) }
            }
            val ew = U * 0.24f; val eh = U * 0.42f
            val lx = lookX * (U * 0.12f) + sin(t * 61f + 14.6f) * (U * 0.8f) * glitch
            val ly = lookY * (U * 0.08f)
            val blink = window((t + 1f) % 3.9f, 0f, 0.14f)
            for (side in listOf(-1f, 1f)) {
                val ex = lx + side * U * 0.38f
                box(ex - ew / 2f, ly + U * 1.05f - (1f - blink * 0.85f) * (eh / 2f), k(ew), (1f - blink * 0.85f) * eh, 6f, EYE)
                circle(ex - ew * 0.15f, ly + (U * 1.05f - eh * 0.2f), (1f - blink) * (ew * 0.2f), 0xFFFFFFFF.toInt())
            }
            box(lx - U * 0.09f, ly + U * 1.4f, k(U * 0.18f), k(U * 0.05f), 1.3f, EYE)
        }
    }
}

/**
 * When Glitch is called to «Маршрут» (pure, tested in RouteHelpTest). Every game here ends with a wrong cell, so a
 * "mistake" is a game lost on a short way: before the way grew past [SHORT] (the first way is 3). [MISTAKES] of them in a
 * row call him; a longer game ends the run.
 */
object RouteHelp {
    const val SHORT = 4
    const val MISTAKES = 2
    /** The run after a game lost at way length [len]. */
    fun next(count: Int, len: Int): Int = if (len <= SHORT) count + 1 else 0
    fun calls(count: Int) = count >= MISTAKES
}

/**
 * What a tap on the home screen tells the app (pure, tested in RouteHelpTest). The document plays the game itself; the tap
 * brings along some of its memory (RouteDef's `extra`, in the order of the constants here). The click reaches the app when
 * the finger is lifted, and the document needs a few frames to work a tap out, so the memory may be from before the tap
 * or from after it: before it, the tap is judged against the cell wanted ([EXP]); after it, the document's own record says
 * (the games lost, [LOST]: count * 16 + way length; the place, [POS]; the shows, [SHOWS]).
 */
object RouteTap {
    const val BEST = 0; const val INPUT = 1; const val LEN = 2; const val POS = 3; const val EXP = 4; const val SEED = 5
    const val LOST = 6; const val LASTC = 7; const val CLK = 8; const val TAP_AT = 9; const val SHOWS = 10
    const val SIZE = 10

    /**
     * [failedLen]: a game lost (its way length) not counted yet, else -1; [seen]: the lost games now counted in this
     * document; [won]: the way was repeated in full; [gaveUp]: the mistake after Glitch's last show; [shows]: his shows (-1:
     * a document without him).
     */
    class Verdict(val failedLen: Int, val seen: Int, val won: Boolean, val gaveUp: Boolean, val shows: Int)

    /** [cell]: the cell under the finger (null: none); [seen]: the lost games of this document counted so far; [shift]: InkDoc.SHIFT. */
    fun read(e: FloatArray, cell: Int?, seen: Int, shift: Float): Verdict {
        val shows = if (e.size > SHOWS) e[SHOWS].toInt() else -1
        if (e.size < SIZE) return Verdict(-1, seen, false, false, shows)
        val len = e[LEN].toInt(); val pos = e[POS].toInt(); val exp = e[EXP].toInt()
        // worked out already: the document's last cell is this one, tapped a moment ago
        val worked = cell != null && e[LASTC].toInt() == cell && (e[CLK] + shift - e[TAP_AT]) in 0f..0.5f
        val fresh = cell != null && e[INPUT] > 0.5f && !worked
        val lost = kotlin.math.floor(e[LOST] / 16f + 0.001f).toInt()
        val lostLen = kotlin.math.round(e[LOST] - lost * 16f).toInt()
        var failedLen = -1; var nowSeen = seen
        if (lost > seen) { failedLen = lostLen; nowSeen = lost }
        else if (fresh && cell != exp) { failedLen = len; nowSeen = lost + 1 }
        val won = (fresh && cell == exp && pos + 1 >= len) || (worked && failedLen < 0 && pos >= len) || shows == RouteGuest.WON
        val gaveUp = shows == RouteGuest.LEFT || (shows == RouteGuest.SHOWS && failedLen >= 0)
        return Verdict(failedLen, nowSeen, won, gaveUp, shows)
    }
}
