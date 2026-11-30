package n7.fidgetwidgets.lab.e

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.EVT_AT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.EVTC
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.MOVED
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.min
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window

/**
 * 11 «Запотевшее стекло» (2×2). A clock in dot digits behind milky glass. The fog is a bitmap the document keeps
 * and draws into itself: the finger (a tap, or a drag within ~60 degrees of vertical) erases a soft fingertip trail (DST_OUT strokes); holding it
 * double tap breathes fog back on; a tap at the top edge lets a big drop run down; and
 * every [PASS] seconds the fog pattern is painted over it faintly, so the glass is matte again in ~2 min.
 * A few drops run down from the last wiped spot. Egg: the whole glass wiped (a 6×6 grid in memory, each cell
 * wiped within [WINDOW] s) → it fogs at once, an invisible finger draws a smiley, which runs down in drops,
 * then the glass fogs over again.
 *
 * The fog pattern itself is opaque (the base plus a fine low-contrast grain) and the bitmap is drawn at
 * [GLASS] alpha: refogging then converges to exactly the pattern, and the clock stays a faint ghost behind it.
 */
class FogWidget : FogProvider(FogDef)
class FogWideWidget : FogProvider(FogWideDef)

object FogDef : Fog("lab_fog", 260f, FogWidget::class.java, 9500, 9597)
/** The 4×2 glass: the same fog and egg, a larger clock across it. */
object FogWideDef : Fog("lab_fog_wide", 520f, FogWideWidget::class.java, 9550, 9596)

abstract class Fog(key: String, private val W: Float, provider: Class<*>, private val requestBase: Int, touchAction: Int) : InkDef(key, W, 260f, provider, requestBase, touchAction) {
    /** The smiley and the drips are laid out on the 260 square: this centres them on a wider glass. */
    private val OX = (W - 260f) / 2f
    private val BWX = (W * BS).toInt()
    private val CELLX = W / GRID
    private val CELLY = 260f / GRID
    private companion object {
    const val BS = 1.5f
    const val BW = 390
    /** Seconds between refog passes, and each pass's alpha (≈ 8/255: survives 8-bit rounding; ~98 passes to 95 %). */
    private const val PASS = 1.2f // ~2 min to matte again: 30 min was too slow for the owner (29.11.2026)
    private const val PASS_A = 0.03f
    private const val GLASS = 0.95f   // dense: the time is seen where the glass is wiped (29.11.2026)
    const val EGG_LEN = 5.2f
    private const val WINDOW = 150f
    private const val GRID = 6
    private const val TAU = 6.2831855f

    // ---- memory (after InkDoc.FIRST)
    private const val PX = FIRST
    private const val PY = FIRST + 1
    private const val LE = FIRST + 2
    private const val AX = FIRST + 3
    private const val AY = FIRST + 4
    private const val BX = FIRST + 5
    private const val BY = FIRST + 6
    private const val ACT = FIRST + 7
    private const val WX = FIRST + 8
    private const val WY = FIRST + 9
    private const val LW = FIRST + 10
    private const val RFP = FIRST + 11
    private const val RF = FIRST + 12
    private const val EGG = FIRST + 13
    private const val SE = FIRST + 14
    private const val INIT = FIRST + 15
    private const val NOWS = FIRST + 16   // the clock + SHIFT, sent along with a tap (the cells' moments are on this clock)
    // breathing on the glass (a double tap): when, where, the tap before
    private const val BRT = FIRST + 17
    private const val BRX = FIRST + 18
    private const val BRY = FIRST + 19
    private const val PT = FIRST + 20
    // a drop let go from the top edge: when, where
    private const val DRT = FIRST + 21
    private const val DRX = FIRST + 22
    // for the double tap: when the last touch event came, whether it came after a pause (not a drag), where the tap before was
    private const val LEV = FIRST + 23
    private const val QUIET = FIRST + 24
    private const val PTX = FIRST + 25
    private const val PTY = FIRST + 26
    private const val CELLS = FIRST + 27
    private const val SLOTS = CELLS + GRID * GRID - FIRST
    }

    // ---- what the drawing reads
    private object E {
        const val T = 0; const val H1 = 1; const val H2 = 2; const val M1 = 3; const val M2 = 4
        const val AX = 5; const val AY = 6; const val BX = 7; const val BY = 8; const val ACT = 9
        const val FILL = 10; const val ET = 11; const val WS = 12; const val WX = 13; const val WY = 14; const val INITA = 15
        const val DS = 16; const val DX = 17; const val BA = 18; const val HX = 19; const val HY = 20; const val BD = 21
        const val SIZE = 22
    }

    /** Set by the "show the egg" button on the widget's page: the next document starts with the egg. */
    @Volatile var demo = false
    val store = FogStore

    // ============================================================================ the pictures
    private val pattern: Bitmap by lazy {
        val b = Bitmap.createBitmap(BWX, BW, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        cv.drawColor(0xFF5C6166.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = java.util.Random(7)
        val pitch = 3.2f * BS
        var y = 0f; var row = 0
        while (y < BW + 3) {
            var x = (row % 2) * pitch / 2f
            while (x < BWX + 3) {
                val a = 0.10f + r.nextFloat() * 0.10f
                p.color = Pal.a(0xFFC4CAD0.toInt(), a)
                cv.drawCircle(x + (r.nextFloat() - 0.5f) * 1.1f * BS, y + (r.nextFloat() - 0.5f) * 1.1f * BS, (0.9f + r.nextFloat() * 0.5f) * BS, p)
                x += pitch
            }
            y += pitch * 0.87f; row++
        }
        b
    }
    private val patternEnc by lazy { BitmapDoc.encode(pattern, 90) }
    /** The fog's average colour (base plus grain): a breath puff in it matches the glass around it. */
    private val fogMean: Int by lazy { Bitmap.createScaledBitmap(pattern, 1, 1, true).getPixel(0, 0) or 0xFF000000.toInt() }

    // ============================================================================ the drawing (shared with the classic picture)
    private fun dropAt(ink: Ink, x: X, y: X, r: X) = with(ink) {
        circle(x + 0.7f, y + 1f, r, 0x73000000)
        circle(x, y, r * 1.02f, Pal.a(0xFFCDD6DC.toInt(), 0.30f))
        circle(x - r * 0.15f, y - r * 0.2f, r * 0.6f, Pal.a(Pal.FG, 0.22f))
        circle(x - r * 0.38f, y - r * 0.4f, max(r * 0.28f, 0.45f), Pal.WHITE)
    }

    private val clockInk: Ink by lazy {
        Ink().apply {
            val p = if (W > 300f) 10f else 7f; val x0 = W / 2f - 12.5f * p; val y0 = 130f - 3f * p; val r = p * 0.36f
            dotDigit(V(E.H1), x0, y0, p, r, Pal.FG)
            dotDigit(V(E.H2), x0 + 6f * p, y0, p, r, Pal.FG)
            val blink = (cos(V(E.T) * TAU) * 0.5f + 0.5f) * 0.45f + 0.55f
            circle(k(x0 + 12.5f * p), k(y0 + 2 * p), blink * r, Pal.FG)
            circle(k(x0 + 12.5f * p), k(y0 + 4 * p), blink * r, Pal.FG)
            dotDigit(V(E.M1), x0 + 14f * p, y0, p, r, Pal.FG)
            dotDigit(V(E.M2), x0 + 20f * p, y0, p, r, Pal.FG)
        }
    }

    // the egg: an invisible finger draws a smiley (four pens), then it runs down
    private class Pen(val x: X, val y: X, val px: X, val py: X, val on: X)
    private fun pens(et: X): List<Pen> {
        val u1 = clamp01((et - 0.25f) / 1.2f); val a1 = u1 * TAU - 1.5708f
        val u2 = clamp01((et - 1.55f) / 0.18f); val u3 = clamp01((et - 1.8f) / 0.18f)
        val u4 = clamp01((et - 2.0f) / 0.45f); val a4 = u4 * (3.1416f * 0.74f) + 3.1416f * 0.13f
        return listOf(
            Pen(cos(a1) * 74f + (130f + OX), sin(a1) * 74f + 128f, cos(a1 - 0.22f) * 74f + (130f + OX), sin(a1 - 0.22f) * 74f + 128f, window(et, 0.25f, 1.5f)),
            Pen(k((104f + OX)), u2 * 19f + 100f, k((104f + OX)), u2 * 19f + 95f, window(et, 1.55f, 1.78f)),
            Pen(k((156f + OX)), u3 * 19f + 100f, k((156f + OX)), u3 * 19f + 95f, window(et, 1.8f, 2.0f)),
            Pen(cos(a4) * 44f + (130f + OX), sin(a4) * 44f + 128f, cos(a4 - 0.25f) * 44f + (130f + OX), sin(a4 - 0.25f) * 44f + 128f, window(et, 2.0f, 2.5f)),
        )
    }
    private val dripFrom: List<Pair<Float, Float>> = listOf(25f, 55f, 85f, 115f, 145f, 165f).map { d ->
        val a = Math.toRadians(d.toDouble()); ((130f + OX) + 74f * kotlin.math.cos(a).toFloat()) to (128f + 74f * kotlin.math.sin(a).toFloat())
    } + listOf(0.3f, 0.6f).map { q -> val a = Math.PI * (0.13 + 0.74 * q); ((130f + OX) + 44f * kotlin.math.cos(a).toFloat()) to (128f + 44f * kotlin.math.sin(a).toFloat()) } +
        listOf((104f + OX) to 121f, (156f + OX) to 121f)
    private fun dripY(y0: Float, u: X): X { val q = max(u, 0f); return q * 26f + sin(q * 3f) * 7f + q * q * 10f + (y0 + 3f) }

    // the drops after an ordinary wipe
    private val afterOff = floatArrayOf(-9f, 4f, 12f)
    private fun afterU(k: Int): X = V(E.WS) - (0.8f + k * 0.7f)
    private fun afterY(k: Int, u: X): X { val q = max(u, 0f); return q * 22f + sin(q * 3f) * 6f + V(E.WY) + (15f + k * 2f) }
    private fun afterX(k: Int): X = V(E.WX) + afterOff[k]

    /** The big drop from the top edge: slow at first, then faster, off the glass in ~3 s. */
    private fun bigY(u: X): X { val q = max(u, 0f); return q * q * 20f + q * 16f + 30f }

    private val overInk: Ink by lazy {
        Ink().apply {
            for (k in 0 until 3) {
                val u = afterU(k)
                only(window(u, 0f, 3.4f)) { dropAt(this, afterX(k), afterY(k, u), 2.6f - u * 0.3f) }
            }
            only(window(V(E.DS), 0f, 3.3f)) { dropAt(this, V(E.DX) + sin(V(E.DS) * 5f) * 0.6f, bigY(V(E.DS)), k(5.5f)) }
            val et = V(E.ET)
            only(window(et, 0f, 0.15f)) { box(0f, 0f, W, 260f, 0f, Pal.a(0xFFC8CDD2.toInt(), 0.22f)) }
            val ps = pens(et)
            only(window(et, 0.25f, 2.5f)) {
                var gx: X = k(0f); var gy: X = k(0f)
                for (p in ps) { gx = gx + p.x * p.on; gy = gy + p.y * p.on }
                ring(gx, gy, k(7f), 1f, Pal.a(Pal.FG, 0.28f))
            }
            only(window(et, 2.45f, 5.1f)) {
                dripFrom.forEachIndexed { i, (x, y) ->
                    val u = et - (2.45f + i * 0.07f)
                    dropAt(this, k(x) + sin(u * 2f + i) * 0.8f, dripY(y, u), clamp01(u * 4f) * 2.4f + 0.4f)
                }
            }
        }
    }

    // ============================================================================ the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val showEgg = demo; demo = false
        var fogId = 0; var patId = 0; var startId = 0
        val start = startImage(context)
        return BitmapDoc.build(
            profile, W, 260f, "Fog", SLOTS, Pal.CARD, if (homeScreen) touchActionId() else null, cover = true, clip = false,
            setup = {
                fogId = writer.createBitmap(BWX, BW)
                patId = writer.addBitmap(patternEnc)
                startId = writer.addBitmap(start)
            },
            update = {
                with(c) {
                    fun st(x: RFloat): RFloat = rf(x.toFloat())
                    fun cl(x: RFloat) = clamp(0f, 1f, x)
                    fun since(slot: Int) = clock + SHIFT - v(slot)
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    set(INIT, eq(v(WARM), 2f))
                    val cx = v(TAPX); val cy = v(TAPY)
                    // the finger, as the last frame left it: moved or touched, and whether it goes on from the frame before
                    val e = st(max(v(EVTC), v(MOVED)))
                    val gap = st(clock - v(LE))
                    val jump = st(abs(cx - v(PX)) + abs(cy - v(PY)))
                    val cont = st(step(gap * -1f + 0.2f) * step(jump * -1f + 60f))
                    val eggOn = st(step(since(EGG) * -1f + EGG_LEN))
                    val inside = st(st(step(cx + 2f) * step(cx * -1f + (W + 2f))) * st(step(cy + 2f) * step(cy * -1f + 262f)))
                    val act = st(e * (eggOn * -1f + 1f) * inside * step(v(WARM) - 8f))
                    set(LE, v(LE) + e * (clock - v(LE)))
                    set(AX, cx); set(AY, cy)
                    // a new touch: a short upright fingertip; a drag: the stretch from the last point
                    set(BX, cx + cont * (v(PX) - cx))
                    set(BY, cy - 5f + cont * (v(PY) - cy + 5f))
                    set(ACT, act)
                    set(PX, cx); set(PY, cy)
                    mark(LW, act)
                    set(WX, v(WX) + act * (cx - v(WX)))
                    set(WY, v(WY) + act * (cy - v(WY)))
                    // breathing: a double tap (two taps within 0.4 s) puts a puff of fog where it landed
                    // (a finger held still would be the launcher's long press: it lifts the widget, checked 30.11.2026)
                    // (a drag also makes a "tap" every 0.12 s: a real tap's event comes after a pause, and lands near the one before)
                    // an event after a pause makes it 1; only an event that moved the finger makes it 0 (a tap's own lift does not)
                    set(QUIET, v(QUIET) + v(EVTC) * (max(step(clock - v(LEV) - 0.06f), (v(MOVED) * -1f + 1f) * v(QUIET)) - v(QUIET)))
                    set(LEV, v(LEV) + v(EVTC) * (clock - v(LEV)))
                    val near = st(step(abs(cx - v(PTX)) * -1f + 30f) * step(abs(cy - v(PTY)) * -1f + 30f))
                    val dbl = st(st(v(T1) * v(QUIET)) * st(step(v(PT) - clock + 0.45f) * near) * st(inside * (eggOn * -1f + 1f)))
                    val qt = st(v(T1) * v(QUIET))   // only real taps count as "the tap before"
                    set(PT, v(PT) + qt * (clock - v(PT)))
                    set(PTX, v(PTX) + qt * (cx - v(PTX)))
                    set(PTY, v(PTY) + qt * (cy - v(PTY)))
                    mark(BRT, dbl)
                    set(BRX, v(BRX) + dbl * (cx - v(BRX)))
                    set(BRY, v(BRY) + dbl * (cy - v(BRY)))
                    // a tap at the top edge lets a drop go, which runs down the whole glass
                    val drop = st(v(T1) * step(cy * -1f + 48f) * inside * (eggOn * -1f + 1f))
                    mark(DRT, drop)
                    set(DRX, v(DRX) + drop * (cx - v(DRX)))
                    // refog: a faint pass every PASS seconds
                    val pass = st(floor(clock * (1f / PASS)))
                    set(RFP, pass)
                    set(RF, cl(abs(pass - v(RFP)) * 1000f) * step(v(WARM) - 8f))
                    // the egg: every cell of a 6×6 grid wiped within WINDOW seconds
                    val hx = List(GRID) { i -> st(cl((abs(cx - (i + 0.5f) * CELLX) * -1f + (CELLX / 2f + 6f)) * 1000f)) }
                    val hy = List(GRID) { i -> st(cl((abs(cy - (i + 0.5f) * CELLY) * -1f + (CELLY / 2f + 6f)) * 1000f)) }
                    val fresh = List(GRID * GRID) { i -> st(step(v(CELLS + i) - 1f) * step(since(CELLS + i) * -1f + WINDOW)) }
                    val parts = fresh.chunked(9).map { part -> var s = part[0]; for (q in 1 until part.size) s = s + part[q]; st(s) }
                    val cnt = st(parts[0] + parts[1] + parts[2] + parts[3])
                    var eggNow = step(cnt - 33.5f) * step(since(EGG) - (EGG_LEN + 6f))
                    if (showEgg) eggNow = max(eggNow, v(INIT))
                    val egg = st(eggNow)
                    for (i in 0 until GRID * GRID) {
                        val hit = st(act * hx[i % GRID] * hy[i / GRID])
                        set(CELLS + i, (v(CELLS + i) + hit * (clock + SHIFT - v(CELLS + i)) - v(BACK)) * (egg * -1f + 1f))
                    }
                    mark(EGG, egg)
                    set(SE, since(EGG))
                    set(NOWS, clock + SHIFT)
                }
            },
            values = {
                with(c) {
                    fun step(x: RFloat) = clamp(0f, 1f, x * 1000f)
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val sec = secOfDay
                    val hh = stored(floor(sec * (1f / 3600f)))
                    val mm = stored(floor(sec * (1f / 60f)) - hh * 60f)
                    val h1 = stored(floor(hh * 0.1f + 0.001f)); val m1 = stored(floor(mm * 0.1f + 0.001f))
                    val et = since(EGG)
                    val win = { a: Float, b: Float -> stored(step(et - a) * step(et * -1f + b)) }
                    fun win2(slot: Int) = stored(step(since(slot) * -1f + 1.1f))
                    val fill = stored(max(win(0f, 0.3f), max(v(RF) * PASS_A, win(3.9f, EGG_LEN) * 0.08f)))
                    arrayOf(clock, h1, stored(hh - h1 * 10f), m1, stored(mm - m1 * 10f), v(AX), v(AY), v(BX), v(BY), v(ACT), fill, et, since(LW), v(WX), v(WY), stored(step(v(WARM) * -1f + 5f)),
                        since(DRT), v(DRX), win2(BRT), v(BRX), v(BRY), since(BRT))
                }
            },
            draw = {
                clockInk.toDoc(c, fx)
                reset()
                into(fogId)
                // the first frames: the glass as the app left it (cleared, then drawn: an exact copy)
                paint(0xFF000000.toInt(), V(E.INITA), -1f, BlendMode.DST_OUT); rect(k(0f), k(0f), k(BWX.toFloat()), k(BW.toFloat()))
                paint(-1, V(E.INITA)); image(startId, 0f, 0f, BWX.toFloat(), BW.toFloat())
                // refog / fill: the opaque pattern over what is there
                paint(-1, V(E.FILL)); image(patId, 0f, 0f, BWX.toFloat(), BW.toFloat())
                // breath: for a second after the double tap fog builds up there, a little more each frame, spreading
                val br = min(V(E.BD), 1.1f) * 22f + 10f
                paint(fogMean, V(E.BA) * 0.06f); circle(V(E.HX) * BS, V(E.HY) * BS, br * BS)
                paint(fogMean, V(E.BA) * 0.10f); circle(V(E.HX) * BS, V(E.HY) * BS, br * (0.6f * BS))
                // the finger: a soft fingertip trail (three strokes, the widest the faintest)
                for ((wd, a) in listOf(40f to 0.3f, 30f to 0.55f, 21f to 1f)) {
                    paint(0xFF000000.toInt(), V(E.ACT) * a, wd * BS, BlendMode.DST_OUT)
                    line(V(E.BX) * BS, V(E.BY) * BS, V(E.AX) * BS, V(E.AY) * BS)
                }
                // drops running down from the last wiped spot leave a thin clear trail
                for (k in 0 until 3) {
                    val u = afterU(k)
                    paint(0xFF000000.toInt(), window(u, 0f, 3.4f) * 0.9f, 3.4f * BS, BlendMode.DST_OUT)
                    line(afterX(k) * BS, afterY(k, u - 0.08f) * BS, afterX(k) * BS, afterY(k, u) * BS)
                }
                // the drop from the top edge clears a wider path all the way down
                paint(0xFF000000.toInt(), window(V(E.DS), 0f, 3.3f), 6f * BS, BlendMode.DST_OUT)
                line(V(E.DX) * BS, bigY(V(E.DS) - 0.05f) * BS, V(E.DX) * BS, bigY(V(E.DS)) * BS)
                // the egg's pens and drips
                val et = V(E.ET)
                for (p in pens(et)) for ((wd, a) in listOf(11f to 0.45f, 6.5f to 1f)) {
                    paint(0xFF000000.toInt(), p.on * a, wd * BS, BlendMode.DST_OUT)
                    line(p.px * BS, p.py * BS, p.x * BS, p.y * BS)
                }
                dripFrom.forEachIndexed { i, (x, y) ->
                    val u = et - (2.45f + i * 0.07f)
                    paint(0xFF000000.toInt(), window(u, 0f, 2.7f), 4.2f * BS, BlendMode.DST_OUT)
                    line(k(x * BS), dripY(y, u - 0.08f) * BS, k(x * BS), dripY(y, u) * BS)
                }
                done()
                paint(-1, k(GLASS)); image(fogId, 0f, 0f, W, 260f)
                reset()
                overInk.toDoc(c, fx)
            },
            extra = intArrayOf(SE, NOWS) + IntArray(GRID * GRID) { CELLS + it },
        )
    }

    // ============================================================================ the app's side
    // The app keeps the glass as it is (a bitmap the size of the document's fog bitmap, saved to a file, refogged by the
    // wall clock at the document's speed). Every document starts from it (the finger wipes only the document's own copy).
    private var eggBuzzAt = -100f
    private val rb = requestBase
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private fun rc(context: Context) = n7.fidgetwidgets.engine.WidgetEngine.useRemoteCompose(context) && android.os.Build.VERSION.SDK_INT >= 36

    /** A home-screen tap that came through the haptics service (after a general refresh): send our own widget again, whose tap opens the board. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        if (store.haptics(context)) InkWidgets.click(context, 80)
    }
    override fun tap(context: Context, x: Float, y: Float) {}

    /** Sends the widget: the document (it starts from the app's glass and keeps its own after that), or the picture on older phones. */
    fun push(context: Context) = refresh(context)

    // ---- the glass
    private val glass: Bitmap by lazy { pattern.copy(Bitmap.Config.ARGB_8888, true) }
    @Volatile private var loaded = false
    private val classicInk: Ink by lazy { Ink().apply { ops += clockInk.ops; image(glass, 0f, 0f, W, 260f, k(GLASS)) } }
    private val refogPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private fun file(context: Context) = java.io.File(context.filesDir, "lab_fog_$key.png")
    private fun prefs(context: Context) = context.getSharedPreferences("lab_e_fog_glass", Context.MODE_PRIVATE)

    /** The glass now: loaded once from its file, refogged up to this moment. Draw and wipe it under `synchronized(it)`. */
    fun glass(context: Context): Bitmap {
        val g = glass
        synchronized(g) {
            if (!loaded) {
                loaded = true
                try { android.graphics.BitmapFactory.decodeFile(file(context).path)?.let { saved -> g.eraseColor(0); Canvas(g).drawBitmap(saved, 0f, 0f, null) } } catch (_: Throwable) {}
            }
            val now = System.currentTimeMillis()
            val last = prefs(context).getLong("pass_$key", now)
            val passes = ((now - last) / (PASS * 1000f)).toLong()
            if (passes > 0) {
                val a = 1.0 - Math.pow(1.0 - PASS_A, passes.toDouble())
                refogPaint.alpha = (a * 255).toInt().coerceIn(1, 255)
                Canvas(g).drawBitmap(pattern, 0f, 0f, refogPaint)
            }
            if (passes > 0 || !prefs(context).contains("pass_$key")) prefs(context).edit().putLong("pass_$key", last + (passes * PASS * 1000f).toLong()).apply()
        }
        return g
    }

    fun save(context: Context) {
        val g = glass(context)
        try { synchronized(g) { java.io.FileOutputStream(file(context)).use { g.compress(Bitmap.CompressFormat.PNG, 100, it) } } } catch (t: Throwable) { android.util.Log.w("Fog", "glass not saved", t) }
    }

    /** What the document starts from: the glass as it is, compressed. */
    private fun startImage(context: Context) = glass(context).let { g -> synchronized(g) { BitmapDoc.encode(g, 92) } }

    private val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = 0xFF000000.toInt() }

    /** The fingertip from ([x0], [y0]) to ([x1], [y1]) in drawing units, as the document draws it: three strokes, the widest the faintest. */
    fun wipe(context: Context, x0: Float, y0: Float, x1: Float, y1: Float) {
        val g = glass(context)
        synchronized(g) {
            val cv = Canvas(g); cv.scale(BS, BS)
            for ((wd, a) in listOf(40f to 0.3f, 30f to 0.55f, 21f to 1f)) { eraser.strokeWidth = wd; eraser.alpha = (a * 255).toInt(); cv.drawLine(x0, y0, x1, y1, eraser) }
        }
        markCells(x1, y1)
    }
    /** A drop's thin trail. */
    fun trail(context: Context, x: Float, y0: Float, y1: Float) {
        val g = glass(context)
        synchronized(g) { val cv = Canvas(g); cv.scale(BS, BS); eraser.strokeWidth = 3.4f; eraser.alpha = 230; cv.drawLine(x, y0, x, y1, eraser) }
    }

    // the egg's grid, on the app's side (seconds of the wall clock)
    private val cellAt = DoubleArray(GRID * GRID) { -1e9 }
    private fun wall() = System.currentTimeMillis() / 1000.0
    private fun markCells(x: Float, y: Float) {
        val t = wall()
        for (i in 0 until GRID * GRID) {
            if (kotlin.math.abs(x - (i % GRID + 0.5f) * CELLX) < CELLX / 2f + 6f && kotlin.math.abs(y - (i / GRID + 0.5f) * CELLY) < CELLY / 2f + 6f) cellAt[i] = t
        }
    }
    /** The whole glass wiped (34 of 36 cells within the window): the board closes and the widget plays the egg. */
    fun eggDue(): Boolean {
        val t = wall()
        if (cellAt.count { t - it < WINDOW } < 34) return false
        cellAt.fill(-1e9)
        return true
    }
    fun startEgg(context: Context) {
        demo = true
        val g = glass(context)
        synchronized(g) {
            Canvas(g).drawBitmap(pattern, 0f, 0f, null)
            val cv = Canvas(g); cv.scale(BS, BS)
            val cx = 130f + OX
            for ((wd, a) in listOf(11f to 0.45f, 6.5f to 1f)) {
                eraser.strokeWidth = wd; eraser.alpha = (a * 255).toInt()
                cv.drawCircle(cx, 128f, 74f, eraser)
                cv.drawLine(104f + OX, 95f, 104f + OX, 119f, eraser); cv.drawLine(156f + OX, 95f, 156f + OX, 119f, eraser)
                cv.drawArc(android.graphics.RectF(cx - 44f, 84f, cx + 44f, 172f), 0.13f * 180f, 0.74f * 180f, false, eraser)
            }
            eraser.strokeWidth = 4.2f; eraser.alpha = 255
            for ((x, y) in dripFrom) cv.drawLine(x, y + 3f, x, y + 3f + 60f, eraser)
        }
    }
    val eggLen get() = EGG_LEN

    /** The board's picture: the clock behind the glass, the glass, and the drops on it ([drops]: x, y, r in drawing units). */
    fun paintBoard(context: Context, cv: Canvas, t: Float, drops: List<FloatArray>) {
        val env = env(context, t)
        clockInk.toCanvas(cv, env, InkWidgets.regular, InkWidgets.light)
        val g = glass(context)
        synchronized(g) { boardPaint.alpha = (GLASS * 255).toInt(); cv.drawBitmap(g, null, android.graphics.RectF(0f, 0f, W, 260f), boardPaint) }
        for (d in drops) {
            val x = d[0]; val y = d[1]; val r = d[2]
            dropPaint.color = 0x73000000; cv.drawCircle(x + 0.7f, y + 1f, r, dropPaint)
            dropPaint.color = Pal.a(0xFFCDD6DC.toInt(), 0.30f); cv.drawCircle(x, y, r * 1.02f, dropPaint)
            dropPaint.color = Pal.a(Pal.FG, 0.22f); cv.drawCircle(x - r * 0.15f, y - r * 0.2f, r * 0.6f, dropPaint)
            dropPaint.color = Pal.WHITE; cv.drawCircle(x - r * 0.38f, y - r * 0.4f, maxOf(r * 0.28f, 0.45f), dropPaint)
        }
    }
    private val boardPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val width get() = W
    /** The document plays on this phone (else the classic picture). */
    fun live(context: Context) = rc(context)
    fun haptics(context: Context) = store.haptics(context)

    // ---- classic picture: the same glass
    override fun ink(context: Context): Ink = classicInk
    override fun minutely(context: Context) = true

    override fun env(context: Context, t: Float): FloatArray {
        glass(context)
        val c = java.util.Calendar.getInstance()
        val hh = c.get(java.util.Calendar.HOUR_OF_DAY); val mm = c.get(java.util.Calendar.MINUTE)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.H1] = (hh / 10).toFloat(); it[E.H2] = (hh % 10).toFloat(); it[E.M1] = (mm / 10).toFloat(); it[E.M2] = (mm % 10).toFloat()
            it[E.ET] = 100f; it[E.WS] = 100f; it[E.DS] = 100f
        }
    }


    /** Vertical drags wipe: a gesture wrapper keeps them from the shade, its border painted like the glass (lab_fog_gesture.xml). */
    override val wrap: Int get() = n7.fidgetwidgets.R.layout.lab_fog_gesture

    override fun samples(context: Context): List<Pair<String, FloatArray>> = listOf("сейчас" to env(context, now()))
}

/** Both sizes share their settings. */
val FogStore = Store("fog")

/** The providers send their own widget (its tap opens the drawing board), also on the minute alarm of the classic picture. */
open class FogProvider(private val def: Fog) : InkProvider(def) {
    override fun onUpdate(context: Context, manager: android.appwidget.AppWidgetManager, ids: IntArray) = def.push(context)
    override fun onReceive(context: Context, intent: android.content.Intent) {
        if (intent.action == InkWidgets.ACTION_MINUTE || intent.action == InkWidgets.ACTION_MIDNIGHT) {
            if (InkWidgets.placed(context, def.provider)) def.push(context) else def.stopAlarms(context)
            return
        }
        super.onReceive(context, intent)
    }
}
