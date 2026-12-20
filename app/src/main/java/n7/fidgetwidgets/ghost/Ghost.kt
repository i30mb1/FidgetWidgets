package n7.fidgetwidgets.ghost

import n7.fidgetwidgets.engine.steps
import android.content.Context
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.GhostArt.BAR_H
import n7.fidgetwidgets.ghost.GhostArt.BODY_W
import n7.fidgetwidgets.ghost.GhostArt.HB
import n7.fidgetwidgets.ghost.GhostArt.SLICES
import n7.fidgetwidgets.ghost.GhostArt.Sprite
import n7.fidgetwidgets.ghost.GhostArt.TAIL
import n7.fidgetwidgets.ghost.GhostArt.U
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.TapZone
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import androidx.compose.remote.creation.abs as rabs
import androidx.compose.remote.creation.clamp as rclamp
import androidx.compose.remote.creation.max as rmax
import androidx.compose.remote.creation.sin as rsin

/**
 * Glitch, the app's mascot, 2×2: a ghost made of scanlines with a tail of four bars. A tap anywhere sends it there (the
 * tail streams after it); a tap on it scares it and it breaks into lines, each look in its own way. Left alone it
 * drifts about; at night it sleeps. Easter egg: seven quick taps on it and it switches off like an old television
 * (lines fly at you, the picture folds into a line, a dot, darkness, static) and pops back up, dizzy.
 * Small life on top (30.11): it leans into a flight, glances about, hiccups a glitch now and then, yawns late in the evening.
 * The mascot: always first in the app's list; 2×2 and 4×2 (the wide one has the whole width to fly and roam).
 */
class GhostWidget : InkProvider(GhostDef) {
    override fun onEnabled(context: Context) { if (!InkWidgets.placed(context, GhostWideWidget::class.java)) Visits.moveIn(context) }

    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        if (intent.action == Visits.ACTION_TICK) return Visits.tick(context)
        super.onReceive(context, intent)
        // every send of the widget (boot, update, placing it) makes sure the visit alarm is set
        if (intent.action == android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE) Visits.schedule(context)
    }
}
class GhostWideWidget : InkProvider(GhostWideDef) {
    override fun onEnabled(context: Context) { if (!InkWidgets.placed(context, GhostWidget::class.java)) Visits.moveIn(context) }

    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        super.onReceive(context, intent)
        if (intent.action == android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE) Visits.schedule(context)
    }
}

object GhostDef : GhostKind("ghost", 260f, GhostWidget::class.java, 1500, 4610)
object GhostWideDef : GhostKind("ghostwide", 520f, GhostWideWidget::class.java, 1520, 4620)

const val SCARE_LEN = 0.9f
/** The looks cut into strips: they scatter into lines on a scare. */
private val STRIPS = setOf(GhostArt.LINES, GhostArt.STATIC, GhostArt.GOLD, GhostArt.HOLO, GhostArt.NEG, GhostArt.NEON)
const val EGG_LEN = 3.4f
private const val NEED = 7
private const val GAP = 0.8f
private const val REST_Y = 62f
/** Where the shadow lies, and how far below its top the ghost is tapped. */
private const val FLOOR = 238f
private const val GHOST_H = HB * U + 0.12f * U + 3 * 0.3f * U + BAR_H
private val TAILX = floatArrayOf(0f, 0.14f, -0.06f, 0.22f)
/** No card: the widget is see-through, Glitch hangs right on the wallpaper (the owner, 30.11.2026: no frame to be seen). */
private const val BG = 0x00000000

// ---- the drawing's numbers
private object E {
    const val T = 0; const val GX = 1; const val GY = 2; const val BX = 3; const val BY = 7; const val SA = 11; const val ET = 12; const val TA = 13; const val SEC = 14; const val ST = 15; const val SIZE = 16
}

// ---- the document's memory
internal const val GX = FIRST
internal const val GY = FIRST + 1
private const val VX = FIRST + 2
private const val VY = FIRST + 3
private const val TX = FIRST + 4
private const val TY = FIRST + 5
private const val TAP_AT = FIRST + 6
private const val DT = FIRST + 7
private const val INIT = FIRST + 8
private const val ROAM = FIRST + 9
private const val WX = FIRST + 10
private const val WY = FIRST + 11
private const val ON = FIRST + 12
private const val MOVE = FIRST + 13
internal const val SCARE = FIRST + 14
private const val AT = FIRST + 15
private const val NEAR = FIRST + 16
private const val CHAIN = FIRST + 17
private const val EGG = FIRST + 18
private const val BX = FIRST + 19      // four tail bars, x then y
private const val BY = FIRST + 23
private const val START = FIRST + 27   // when the document started (to fly in or out at its start)
private const val SLOTS = 28

/** Glitch at width [wd] (260 = 2×2, 520 = 4×2); the height is always 260. */
open class GhostKind(key: String, wd: Float, provider: Class<*>, requestBase: Int, touchAction: Int) : InkDef(key, wd, 260f, provider, requestBase, touchAction) {
    /** Resting place: the middle; it flies and roams between the side margins. */
    private val restX = wd / 2f
    private val maxX = wd - 68f
    private val roam = wd / 2f - 72f
    /** Where a new document puts him: at rest, or past the right edge when he has just come home (he then flies in). */
    private var startX = restX
    private val t = V(E.T)
    private val gx = V(E.GX)
    private val gy = V(E.GY)
    private fun bx(k: Int) = V(E.BX + k)
    private fun by(k: Int) = V(E.BY + k)
    private val sa = V(E.SA)
    private val et = V(E.ET)
    private val ta = V(E.TA)
    private val sec = V(E.SEC)

    // ---- the drawing

    private fun Ink.sprite(s: Sprite, x: Float, y: Float, alpha: X? = null) = image(s.bmp, s.enc, x, y, s.w, s.h, alpha)

    private fun draw(context: Context): Ink = Ink().apply {
        val style = Ghosts.style(context)
        val look = GhostArt.look(style)
        val eye = Ghosts.eye(style)
        val glint = Ghosts.glint(style)

        val night = clamp01(step(k(25200f) - sec) + step(sec - 82800f))
        val sleep = if (still) k(0f) else night * step(ta - 30f)
        val bob = sin(t * 1.7f) * (k(4f) - sleep * 2.5f)
        val clockLook = Ghosts.clock(context)
        val sc = scenes(context, clockLook, sleep)
        val g = clamp01(1f - smooth(sa / SCARE_LEN) + sc.fright)
        val g2 = g * g
        val scared = step(g - 0.1f)
        val lead = bx(0) - gx
        val hidden = window(et, 0f, 2.0f)
        val back = window(et, 2.0f, EGG_LEN)
        val grow = 1f - back * (1f - smooth((et - 2f) / 0.25f) - spring(et - 2f, 16f, 5f) * 0.25f)
        val fold = if (style == GhostArt.PAPER) {
            // paper folds flat and stands up again with a shiver (the KcalAI road's spring)
            val b = sa - 0.22f
            1f - window(sa, 0f, 2f) * ((1f - step(b)) * smooth(sa / 0.22f) * 0.92f + step(b) * (0.92f - (1f - pow(b)) * 0.92f))
        } else k(1f)
        val frame = floor(t * 14f) % 3f
        val awake = if (still) k(1f) else 1f - sleep
        // a hiccup: now and then a couple of lines slip for a moment (its name, after all)
        val hic = window(t % 8.7f, 0f, 0.16f) * awake
        // late evening (22-23 h) it yawns every so often
        val evening = if (still) k(0f) else step(sec - 79200f) * (1f - step(sec - 82800f))
        val yp = (t % 13f) / 1.4f
        val yawn = window(yp, 0f, 1f) * sin(clamp01(yp) * kotlin.math.PI.toFloat()) * evening
        // leans into a flight, head first
        val lean = clamp(lead * -0.32f, -12f, 12f)

        // ---- the clock behind him; a still picture leaves it out, its time would go stale
        if (clockLook == GhostClock.HANDS && !still) hands(1f - sc.onClock * 0.5f)
        else if (clockLook != GhostClock.OFF && !still) clock(context, clockLook, lead, 1f - sc.onClock * 0.5f, sc.kick)
        val px = sc.x
        val py = sc.y

        // (a still picture, the app's tile or the launcher's list, always shows him: it is not a place he can be in)
        if (!still && !Visits.inside(context, provider)) { away(context); return@apply }

        // the floor shadow shrinks as the ghost rises
        gate(1f - hidden, restX, FLOOR) {
            at(px, k(FLOOR), null, (k(0.6f) + py * 0.006f) * grow * (1f - sc.noShadow), k(0.16f) * grow * (1f - sc.noShadow)) { circle(0f, 0f, 46f, 0x66000000) }
        }

        // the neon tube blinks now and then, like an old sign
        val neonA: X? = if (style == GhostArt.NEON && !still) k(1f) - step(sin(t * 0.9f) - 0.97f) * 0.55f else null

        fun Ink.face(dx: X, dy: X) {
            // eyes follow the flight, and glance aside now and then on their own
            val glance = (step(sin(t * 0.55f) - 0.7f) - step(sin(t * 0.55f) * -1f - 0.7f)) * 4f * awake
            val lookX = clamp(-lead * 0.15f + glance + sc.lookX, -5f, 5f)
            val blink = window((t + 2f) % 4.3f, 0f, 0.14f)   // +2 s: a picture drawn at time 0 has its eyes open
            val shut = (1f - blink * 0.85f) * (1f - sleep * 0.88f) * (1f - yawn * 0.6f) * (1f - sc.happy * 0.7f)
            val ew = U * 0.24f
            val eh = shut * (U * 0.42f) * (k(1f) + scared * 0.2f)
            for (s in listOf(-1f, 1f)) {
                val ex = dx + lookX + s * U * 0.38f
                val ey = dy + U * 1.05f + sc.lookY - sc.happy * 3f
                if (style == GhostArt.STATIC) box(ex - (ew / 2f + 2.5f), ey - eh / 2f - 2.5f, k(ew + 5f), eh + 5f, 8f, 0xFFF4F6F8.toInt())   // eyes need a clear patch on the noise
                box(ex - ew / 2f, ey - eh / 2f, k(ew), eh, 6f, eye)
                circle(ex - ew * 0.15f, ey - eh * 0.2f, (1f - blink) * (1f - sleep) * (1f - sc.happy) * (ew * 0.2f), glint)
            }
            val o = clamp01(scared + step(yawn - 0.05f) + sc.mouth)
            box(dx - U * 0.09f * (1f - o), dy + U * 1.4f, (1f - o) * (U * 0.18f), k(U * 0.05f), 1.3f, eye)
            circle(dx, dy + U * 1.43f, scared * (U * 0.09f) + yawn * (U * 0.13f) + sc.mouth * (U * 0.08f), eye)
        }

        fun Ink.tail(set: List<Sprite>, ox: X, oy: X, alpha: X?, scramble: Boolean) {
            for (kk in 3 downTo 0) {
                val s = set[kk]
                var x = bx(kk) - gx + ox + TAILX[kk] * U + sin(t * 3.2f - kk * 0.9f) * (U * 0.1f * (kk + 1))
                if (scramble) x = x + sin(t * 61f + kk * 5.1f) * (U * 0.6f) * g2
                val y = by(kk) - gy + oy + (HB * U + 0.12f * U + kk * 0.3f * U)
                val deg = if (style == GhostArt.PAPER) sin(t * 2.6f - kk.toFloat()) * 4f else null
                val sx = if (style == GhostArt.SLIME) k(1f) + sin(t * 14f + kk.toFloat()) * (g * 0.18f) else k(1f)
                at(x, y, deg, sx, k(1f)) { sprite(s, -s.w / 2f, -GhostArt.PAD, alpha ?: neonA) }
            }
        }

        fun Ink.body(set: List<Sprite>) {
            for (i in 0 until SLICES) {
                val s = set[i]
                val f = (i + 0.5f) / SLICES
                var ox = lead * (f * f * 0.8f)
                if (style in STRIPS) ox = ox + sin(t * 61f + i * 7.3f) * (U * 0.55f) * g2
                if (style == GhostArt.HOLO) ox = ox + sin(t * 2f + i * 0.8f) * 1.6f
                if (style == GhostArt.SLIME) ox = ox + sin(t * 16f - i * 0.9f) * 9f * g + sin(t * 3f - i * 0.6f) * 1f
                if (i == 2) ox = ox + hic * 9f
                if (i == 5) ox = ox - hic * 12f
                at(ox, k(0f)) { sprite(s, -BODY_W / 2f, s.y0, neonA) }
            }
        }

        // ---- his digital sick, every third time «Укачало» throws up (GhostVomit): he squeezes while it comes
        val vomit = !still && GhostVomit.vomiting(context)
        val vst = V(E.ST)
        val squash: X = if (vomit) GhostVomit.squash(vst) else k(1f)
        val widen: X = if (vomit) k(2f) - squash else k(1f)

        // ---- the ghost, scaled about its foot (it pops up from the floor after the egg; paper folds down to it)
        gate(1f - hidden, restX, FLOOR) {
            at(px, py + bob + GHOST_H, lean * (1f - hidden) + sc.tilt, grow * sc.sx * widen, grow * fold * sc.sy * squash) { at(0f, -GHOST_H) {
                if (style == GhostArt.RGB) {
                    val rb = look.rgbBodies!!
                    val rbars = look.rgbBars!!
                    // apart on a scare, a little apart while flying (each colour lags its own way), a hair apart at rest
                    val a = clamp01(smooth(sa / 0.18f) - smooth((sa - 1.1f) / 0.4f) + hic * 0.12f)
                    val ox = listOf(k(-2.2f), lead * 0.25f + a * 44f, lead * 0.5f - a * 44f + 2.2f)
                    val oy = listOf(a * -34f, a * 16f, a * 16f)
                    // each one shrinks a little about its middle while they are apart, so all three fit
                    val mid = GHOST_H / 2f
                    val sc = k(1f) - a * 0.3f
                    for (c in 0 until 3) at(ox[c], oy[c] + mid, null, sc) { at(0f, -mid) { tail(rbars[c], k(0f), k(0f), null, false); sprite(rb[c], -BODY_W / 2f, -GhostArt.PAD) } }
                    val white = clamp01(1f - a * 6f)
                    tail(rbars[3], k(0f), k(0f), white, false)
                    sprite(rb[3], -BODY_W / 2f, -GhostArt.PAD, white)
                    only(1f - step(a - 0.15f)) { face(k(0f), k(0f)) }
                    only(step(a - 0.15f)) { for (c in 0 until 3) at(ox[c], oy[c] + mid, null, sc) { at(0f, -mid) { face(k(0f), k(0f)) } } }
                } else {
                    for (fr in look.slices.indices) {
                        val one: Ink.() -> Unit = { tail(look.bars[fr], k(0f), k(0f), null, style != GhostArt.PAPER && style != GhostArt.SLIME); body(look.slices[fr]) }
                        if (look.slices.size == 1) one() else pick(frame, fr) { one() }
                    }
                    face(k(0f), k(0f))
                }
                if (style == GhostArt.GOLD && !still) sparkles()
                if (sc.on) bubble(sc)
            } }
        }
        if (sc.on) { juggle(sc, px, py + bob); cuckooRings(sc, px, py + bob) }
        if (vomit) with(GhostVomit) { ghostVomit(vst, px, py + bob, FLOOR, if (w > h * 1.5f) 150f else 80f, look.bars[0]) }

        // ---- just home: "я дома!" over his head while he flies in and settles (only in a document made on coming home)
        if (startX > w) gate(window(V(E.ST), 0.6f, 3.2f), restX, REST_Y) {
            at(gx, gy + bob - 16f, null, k(0.6f) + smooth((V(E.ST) - 0.6f) / 0.3f) * 0.4f) {
                box(-40f, -15f, 80f, 26f, 13f, 0xF2FFFFFF.toInt())
                words("я дома!", 0f, 4f, 13f, 0xFF10131C.toInt(), anchor = 0f, bold = true)
            }
        }

        // ---- asleep: z's rise
        gate(sleep, restX, REST_Y) {
            for (i in 0 until 3) {
                val p = (t * 0.35f + i / 3f) % 1f
                at(px + U * 0.7f + p * 26f + sin(p * 6f) * 4f, py + bob + sc.onClock * 60f - p * 40f, null, k(0.6f) + p * 0.6f) { words("z", 0f, 0f, 18f, 0xCCFFFFFF.toInt(), anchor = 0f, bold = true) }
            }
        }

        // ---- the egg: the old television switching off
        gate(window(et, 0f, 0.6f), restX, REST_Y) {
            val e = smooth(et / 0.6f)
            val set = look.slices[0]
            for (i in 0 until SLICES) {
                val s = set[i]
                val spread = kotlin.math.sin(i * 2.3f + 1f) * 60f
                at(gx + e * spread, gy + s.y0 + e * ((i - 3.5f) * 14f), null, k(1f) + e * 1.3f) { sprite(s, -BODY_W / 2f, 0f, (1f - e) * (1f - e)) }
            }
        }
        // the television switching off happens on the ghost itself, with no screen behind (the widget has no card)
        only(window(et, 0.6f, 2.05f)) {
            val ey = gy + 80f
            gate(window(et, 0.6f, 0.86f), restX, 130f) {
                val lw = (1f - smooth((et - 0.6f) / 0.25f)) * 170f
                box(gx - lw / 2f, ey - 2f - (1f - smooth((et - 0.6f) / 0.12f)) * 40f, lw, k(4f) + (1f - smooth((et - 0.6f) / 0.12f)) * 80f, 2f, 0xFFF4FBFF.toInt())
                circle(gx, ey, lw * 0.5f, 0x22CFF1FF)
            }
            circle(gx, ey, window(et, 0.84f, 1.6f) * (1f - smooth((et - 0.86f) / 0.7f)) * 5f, 0xFFFFFFFF.toInt())
            circle(gx, ey, window(et, 0.84f, 1.6f) * (1f - smooth((et - 0.86f) / 0.7f)) * 14f, 0x44CFF1FF)
            gate(window(et, 1.6f, 2.05f), restX, 130f) {
                for (i in 0 until 12) {
                    val x = gx + sin(t * 53f + i * 1.7f) * 80f - 20f
                    val y = ey + sin(t * 37f + i * 2.9f) * 70f
                    box(x, y, k(14f + (i % 4) * 12f), k(2f + (i % 3) * 2f), 0f, if (i % 2 == 0) 0xFFB8C4CC.toInt() else 0xFF5E6870.toInt())
                }
            }
        }
        // dizzy: two little stars circle its head when it is back
        gate(window(et, 2.1f, EGG_LEN), restX, REST_Y) {
            for (s in 0 until 2) {
                val a = t * 7f + s * kotlin.math.PI.toFloat()
                circle(gx + cos(a) * (U * 0.6f), gy + bob - 8f + sin(a) * 5f, k(3.2f), 0xFFFFE08A.toInt())
            }
        }
    }

    /** He is visiting a game: the clock and a sign on a nail, nothing else (no shadow, no trail: the owner 30.11.2026). */
    private var sign = "ушёл в крестики-нолики"

    private fun Ink.away(context: Context) {
        sign = Visits.where(context, provider)
        val cx = restX
        val st = V(E.ST)
        // the first moment of the visit: he says goodbye and flies off past the right edge, lines trailing
        gate(window(st, 0f, 1.6f), restX, REST_Y) {
            val go = smooth((st - 0.5f) / 1.1f)
            val x = k(cx) + go * (w - cx + 110f)
            miniGhost(context, x, k(REST_Y) - go * 20f + sin(st * 9f) * 3f * (1f - go), 1f, st, go * 0.5f)
            only(1f - step(st - 0.9f)) {
                at(x, k(REST_Y - 20f)) { box(-58f, -15f, 116f, 26f, 13f, 0xF2FFFFFF.toInt()); words(if (sign.contains("крестики")) "пока, я играть!" else if (sign.contains("вод")) "я к воде!" else "я в гости!", 0f, 4f, 12f, 0xFF10131C.toInt(), anchor = 0f, bold = true) }
            }
        }
        only(step(st - 1.2f)) { sign() }
    }

    private fun Ink.sign() {
        // a door sign on a nail, "back soon": it hangs on two threads and sways a little, the digits stay free
        // (variant 2 of the board, the owner 30.11.2026)
        val swing = sin(t * 2.1f) * 3f
        if (w > h * 1.5f) {
            // the wide card: a plank over the clock, in the band above the digits
            val hint = "тапни — позову домой"
            val pw = 26f + maxOf(measure(sign, 13f, true), measure(hint, 10.5f, false)) + 14f
            val nx = w / 2f; val ny = 5f
            at(k(nx), k(ny), swing) {
                line(k(0f), k(0f), k(-pw * 0.3f), k(11f), 1.3f, 0xB31F2126.toInt())
                line(k(0f), k(0f), k(pw * 0.3f), k(11f), 1.3f, 0xB31F2126.toInt())
                box(-pw / 2f, 11f, pw, 42f, 10f, 0xF21F2126.toInt())
                ghostMark(-pw / 2f + 14f, 22f, 0xFFB03DFF.toInt())
                words(sign, -pw / 2f + 26f, 30f, 13f, 0xFFF1EFE9.toInt(), bold = true)
                words(hint, -pw / 2f + 26f, 46f, 10.5f, 0xFF9A9892.toInt())
            }
            nail(nx, ny)
            return
        }
        // the square card: a narrow hanger in the margin right of the digits, the words wrapped to its width
        val hw = 54f
        val lines = wrap(sign, hw - 6f, 10f)
        val hh = 52f + lines.size * 13f
        val nx = w - hw / 2f - 1f; val ny = 8f
        at(k(nx), k(ny), swing) {
            line(k(0f), k(0f), k(-hw * 0.33f), k(18f), 1.2f, 0xB31F2126.toInt())
            line(k(0f), k(0f), k(hw * 0.33f), k(18f), 1.2f, 0xB31F2126.toInt())
            box(-hw / 2f, 18f, hw, hh, 9f, 0xF21F2126.toInt())
            ghostMark(0f, 26f, 0xFFB03DFF.toInt())
            lines.forEachIndexed { i, s -> words(s, 0f, 59f + i * 13f, 10f, 0xFFF1EFE9.toInt(), anchor = 0f, bold = true) }
            words("тап — домой", 0f, 18f + hh - 8f, 8.5f, 0xFF9A9892.toInt(), anchor = 0f)
        }
        nail(nx, ny)
    }

    private fun Ink.nail(x: Float, y: Float) {
        circle(x, y, 3.2f, 0xFF2A2C31.toInt())
        circle(x - 0.9f, y - 0.9f, 1.1f, 0x88FFFFFF.toInt())
    }

    private fun measure(s: String, size: Float, bold: Boolean) =
        android.graphics.Paint().apply { textSize = size; if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD }.measureText(s)

    /** The sign's words in lines no wider than [max]; a long word may break after its hyphen. */
    private fun wrap(s: String, max: Float, size: Float): List<String> {
        val parts = s.split(" ").flatMap { wd -> if (measure(wd, size, true) > max && '-' in wd) wd.split("-").let { p -> p.dropLast(1).map { "$it-" } + p.last() } else listOf(wd) }
        val out = mutableListOf<String>()
        for (p in parts) {
            val last = out.lastOrNull()
            val joined = if (last == null) null else last + (if (last.endsWith("-")) "" else " ") + p
            if (joined != null && measure(joined, size, true) <= max) out[out.size - 1] = joined else out += p
        }
        return out
    }

    /** Where each digit's cell starts and its row's top: hh:mm in one line on the wide card, hours over minutes on the square one. */
    private fun cells(face: GhostClock.Face): Pair<FloatArray, FloatArray> {
        val xs = FloatArray(4); val ys = FloatArray(4)
        if (w > h * 1.5f) {
            val left = (w - (4 * face.adv + face.colonW)) / 2f
            for (p in 0 until 4) { xs[p] = left + p * face.adv + (if (p >= 2) face.colonW else 0f); ys[p] = 120f - face.h / 2f }
        } else {
            val left = (w - 2 * face.adv) / 2f
            for (p in 0 until 4) { xs[p] = left + (p % 2) * face.adv; ys[p] = (if (p < 2) 70f else 190f) - face.h / 2f }
        }
        return xs to ys
    }

    private fun faceOf(context: Context, look: Int) = GhostClock.face(context, look, if (w > h * 1.5f) 150f else 112f)

    private fun digitsOf(s: X): List<X> {
        val hh = floor(s / 3600f)
        val mm = floor((s % 3600f) / 60f)
        return listOf(floor(hh / 10f), hh % 10f, floor(mm / 10f), mm % 10f)
    }

    /**
     * The clock behind him. [dim] dims it while he sleeps on it; [kick] (0..1, the coffee scene "catching the minute"):
     * at the end of a minute the last digit is knocked away and the new one drops into its place.
     */
    private fun Ink.clock(context: Context, look: Int, lead: X, dim: X, kick: X?) {
        val wide = w > h * 1.5f
        val face = faceOf(context, look)
        val ss = sec % 60f
        val digits = digitsOf(sec)
        val (xs, ys) = cells(face)
        val fly = clamp01(abs(lead) / 12f)
        val tick = 1f - step((floor(ss) % 2f) - 0.5f)          // on for even seconds
        val flicker = 1f - window(ss, 0f, 0.5f) * step(sin(t * 55f)) * 0.7f
        val fall = smooth((ss - 58.8f) / 1.2f) * step(ss - 58.8f)
        // the glitch clock breaks up at the turn of a minute, and hiccups now and then on its own
        val gk = if (look == GhostClock.GLITCH) n7.fidgetwidgets.ink.max(window(ss, 0f, 0.6f) * (1f - ss / 0.6f), window(t % 11.3f, 0f, 0.18f) * 0.6f) else k(0f)
        val alpha: X = when (look) {
            GhostClock.NEON -> flicker * 0.95f; GhostClock.DOTS -> (1f - fall) * 0.42f
            GhostClock.SEGMENTS -> k(0.85f); GhostClock.FLIP -> k(0.62f); GhostClock.GLITCH -> gk * 0.3f + 0.3f
            GhostClock.NIXIE -> k(1f)
            else -> k(0.24f)
        } * dim
        // a flip card turns over in the first 0.4 s of a minute, where its digit changed
        val prev = if (look == GhostClock.FLIP) digitsOf((sec + 86399f) % 86400f) else null
        val turn = clamp01(ss / 0.4f)
        for (p in 0 until 4) {
            val cx = xs[p] + face.adv / 2f
            var ox: X = k(0f)
            var oy: X = k(0f)
            if (look == GhostClock.LINES) {
                // a digit leans aside smoothly as the ghost flies through it (it follows him, no shaking: a jitter fast in
                // time and the hiccup's jump read as the clock lagging, the owner 30.11)
                val near = clamp01(1f - abs(gx - cx) / 70f) * fly
                ox = sin(gx * 0.06f + p * 1.7f) * 7f * near
            }
            if (look == GhostClock.DOTS) oy = fall * fall * (90f + p * 30f)
            if (look == GhostClock.GLITCH) ox = sin(t * 61f + p * 2.1f) * gk * 18f
            if (kick != null && p == 3) {
                // knocked off to the right and up, then the new digit drops in from above with a little bounce
                val out = clamp01((ss - 59.6f) / 0.4f) * step(ss - 59.6f)
                val fallIn = clamp01(ss / 0.35f)
                val drop = (1f - step(ss - 0.35f)) * (1f - fallIn * fallIn) * -(ys[p] + face.h + 10f) -
                    window(ss, 0.35f, 0.47f) * sin(clamp01((ss - 0.35f) / 0.12f) * kotlin.math.PI.toFloat()) * 9f
                ox = ox + out * kick * 190f
                oy = oy + (out * -70f + drop) * kick
            }
            fun Ink.digit(d: X, a: X, set: List<Sprite>) { for (n in 0..9) pick(d, n) { val g = set[n]; image(g.bmp, g.enc, xs[p] - face.pad, ys[p] - face.pad, g.w, g.h, a) } }
            if (prev != null) {
                val flips = step(abs(digits[p] - prev[p]) - 0.5f) * (1f - step(ss - 0.4f))
                only(1f - flips) { digit(digits[p], alpha, face.glyphs) }
                only(flips) {
                    // squashed about the hinge: the old card folds away, the new one unfolds
                    val mid = ys[p] + face.h / 2f
                    at(k(0f), k(mid), null, k(1f), abs(cos(turn * kotlin.math.PI.toFloat()))) { at(0f, -mid) {
                        only(1f - step(turn - 0.5f)) { digit(prev[p], alpha, face.glyphs) }
                        only(step(turn - 0.5f)) { digit(digits[p], alpha, face.glyphs) }
                    } }
                }
            } else if (face.off != null) at(ox, oy) {
                val off = face.off[0]
                image(off.bmp, off.enc, xs[p] - face.pad, ys[p] - face.pad, off.w, off.h, alpha)
                // at the turn of a minute the last lamp runs through its digits, at the turn of an hour all of them (real ones do it to
                // keep the digits clean); the gas trembles a little, and flutters when he flies through
                val run = (1f - step(ss - 0.8f)) * (if (p == 3) k(1f) else 1f - step(sec % 3600f - 60f))
                val d = floor((digits[p] + run * floor((1f - clamp01(ss / 0.8f)) * 12f)) % 10f)
                val near = clamp01(1f - abs(gx - cx) / 60f) * fly
                digit(d, alpha * (sin(t * 43f + p * 2.3f) * 0.03f + 0.95f - near * step(sin(t * 71f + p)) * 0.45f), face.glyphs)
            } else at(ox, oy) {
                face.cyan?.let { c -> only(step(gk - 0.02f)) { at(gk * -6f, k(0f)) { digit(digits[p], gk * 0.7f, c) } } }
                face.magenta?.let { m -> only(step(gk - 0.02f)) { at(gk * 6f, k(0f)) { digit(digits[p], gk * 0.7f, m) } } }
                digit(digits[p], alpha, face.glyphs)
            }
        }
        if (wide) {
            val g = face.glyphs[10]
            val ca: X = if (look == GhostClock.LINES || look == GhostClock.SEGMENTS || look == GhostClock.NIXIE) tick * alpha else alpha
            face.off?.let { o -> image(o[1].bmp, o[1].enc, xs[1] + face.adv - face.pad, ys[0] - face.pad, g.w, g.h, alpha) }
            image(g.bmp, g.enc, xs[1] + face.adv - face.pad, ys[0] - face.pad, g.w, g.h, ca)
        }
        if (look == GhostClock.DOTS) {
            // one ultraviolet dot runs under the digits as the second hand
            val x0 = xs[0]; val x1 = xs[3] + face.adv
            val y = (if (wide) ys[0] + face.h else ys[2] + face.h) + 8f
            circle(k(x0) + ss / 60f * (x1 - x0), k(y), k(3.4f) * (1f - fall) * dim, 0xFFC46BFF.toInt())
            circle(k(x0) + ss / 60f * (x1 - x0), k(y), k(9f) * (1f - fall) * dim, 0x33B03DFF)
        }
    }

    /** The coffee clock with hands: a dial of the ghost's lines, hands as stacks of short bars, an ultraviolet dot for seconds. */
    private fun Ink.hands(dim: X) {
        val d = if (w > h * 1.5f) 236f else 220f
        val dial = GhostClock.dial(d)
        val cx = w / 2f; val cy = h / 2f
        image(dial.bmp, dial.enc, cx - d / 2f, cy - d / 2f, d, d, dim)
        val r = d / 2f - 2f
        fun hand(deg: X, len: Float, n: Int, color: Int) = at(k(cx), k(cy), deg) {
            for (j in 1..n) { val rr = len * j / n; val wd = 5f * (1f - j / n.toFloat() * 0.6f); box(-wd, -rr - len / n * 0.3f, wd * 2f, len / n * 0.6f, 1.5f, color) }
        }
        hand(sec / 43200f * 360f, r * 0.5f, 6, 0x80DCEBFF.toInt())
        hand((sec % 3600f) / 3600f * 360f, r * 0.75f, 9, 0x61DCEBFF)
        val a = (sec % 60f) / 60f * (2f * kotlin.math.PI.toFloat())
        circle(k(cx) + sin(a) * (r * 0.96f), k(cy) - cos(a) * (r * 0.96f), dim * 10f, 0x33B03DFF)
        circle(k(cx) + sin(a) * (r * 0.96f), k(cy) - cos(a) * (r * 0.96f), dim * 4f, 0xFFC46BFF.toInt())
    }

    // ---- the coffee scenes (Supporter, the owner 01.12.2026): all from the time and what the document already knows, no
    // memory of their own (the ghost has 28 slots of 64, and slots cost the launcher as their square)

    private class Scene(
        val on: Boolean, val x: X, val y: X, val sx: X, val sy: X, val tilt: X, val lookX: X, val lookY: X, val happy: X, val mouth: X,
        val fright: X, val noShadow: X, val onClock: X, val kick: X?, val juggle: X, val bubbleR: X, val pop: X, val popP: X,
        val cuckoo: X, val hs: X, val hours: X,
    )

    private fun scenes(context: Context, clockLook: Int, sleep: X): Scene {
        val zero = k(0f); val one = k(1f)
        if (still || !Ghosts.scenes(context)) return Scene(false, gx, gy, one, one, zero, zero, zero, zero, zero, zero, zero, zero, null, zero, zero, zero, zero, zero, zero, zero)
        val wide = w > h * 1.5f
        val pi = kotlin.math.PI.toFloat()
        val awake = 1f - sleep
        val calm = 1f - window(et, 0f, EGG_LEN)          // not during the egg
        val sm = sec % 60f
        val hs = sec % 3600f
        var x: X = gx; var y: X = gy
        var sx = one; var sy = one; var tilt = zero; var lookX = zero; var lookY = zero; var happy = zero; var mouth = zero; var fright = zero; var noShadow = zero

        // 1. catching the minute: at :57 he comes beside the last digit, at :59.6 knocks it away, the new one drops in, he is glad
        val digital = clockLook != GhostClock.OFF && clockLook != GhostClock.HANDS && clockLook != GhostClock.FLIP
        val kick = if (digital) awake * calm else null
        if (kick != null) {
            val face = faceOf(context, clockLook)
            val (xs, _) = cells(face)
            val cm = (step(sm - 57.5f) * smooth((sm - 57.5f) / 1.2f) + (1f - step(sm - 2f)) * (1f - smooth((sm - 0.6f) / 0.8f))) * kick
            val dash = step(sm - 59.4f) * smooth((sm - 59.4f) / 0.2f) + (1f - step(sm - 0.6f)) * (1f - smooth(sm / 0.6f))
            x = x + cm * (k(xs[3] + face.adv / 2f - 82f) + dash * 46f - x)
            y = y + cm * (k(if (wide) REST_Y else 108f) - y)
            sx = sx - window(sm, 59.58f, 59.75f) * cm * 0.16f
            happy = happy + window(sm, 0.4f, 1.8f) * cm
            lookX = lookX + cm * 4f
        }

        // 2. on their own every other minute at :20, while nobody touches him: juggling, hide and seek, the bubble
        val q = sm - 20f
        val turn = floor(sec / 60f) % 2f
        val which = floor(sec / 120f) % 3f
        val idle = step(ta - 20f) * awake * calm * (1f - turn) * window(q, 0f, 7f)
        val s0 = idle * window(which, -0.5f, 0.5f)
        val s1 = idle * window(which, 0.5f, 1.5f)
        val s2 = idle * window(which, 1.5f, 2.5f)
        val juggle = s0 * smooth(q / 0.5f) * (1f - smooth((q - 6.5f) / 0.5f))
        lookY = lookY - juggle * 6f
        val em = s1 * smooth(q / 0.4f) * (1f - smooth((q - 6.6f) / 0.4f))
        val half = step(q - 3.5f)
        val qq = q - half * 3.5f
        val pk = smooth((qq - 0.4f) / 0.5f) * (1f - smooth((qq - 2.6f) / 0.5f))
        val side = 1f - half * 2f
        val hideX = (1f - half) * (k(w + 24f) - pk * 66f) + half * (k(-24f) + pk * 66f)
        x = x + em * (hideX - x); y = y + em * (k(REST_Y + 10f) - y)
        tilt = tilt - side * pk * em * 10f
        lookX = lookX + em * (side * -3f + sin(qq * 9f) * 3f)
        noShadow = noShadow + em
        val grow = s2 * smooth(q / 3.2f) * (1f - step(q - 3.2f))
        mouth = mouth + s2 * (1f - step(q - 3.9f))
        fright = fright + s2 * window(q, 3.2f, 4.1f) * (1f - clamp01((q - 3.2f) / 0.9f))

        // 3. cuckoo, at the top of each hour (after the minute was caught): he rises over the middle, one hop and ring per hour
        val ce = window(hs, 3f, 9f) * smooth((hs - 3f) / 0.5f) * (1f - smooth((hs - 8.5f) / 0.5f)) * awake * calm
        val hr = floor(sec / 3600f) % 12f
        val hours = hr + (1f - step(hr - 0.5f)) * 12f
        val beat = step(hs - 3.8f) * step(hours * 0.4f + 3.8f - hs)
        val hop = abs(sin((hs - 3.8f) * (pi / 0.4f))) * beat
        x = x + ce * (k(restX) - x); y = y + ce * (k(REST_Y - 22f) - y) - hop * ce * 7f
        happy = happy + ce * beat
        mouth = mouth + ce * beat

        // 4. asleep on the clock: he dozes down on the digits, breathing; the clock dims. In his own shape: flattened,
        // he looked squashed (the owner, 14.12 and 21.12.2026: «его плющит»); only the breath moves him
        val onClock = if (clockLook != GhostClock.OFF) sleep * smooth((ta - 30f) / 2f) else zero
        // a little below his resting place: lowered to the digits whole, his dome went out over the card's top edge
        y = y + onClock * (k(REST_Y + 8f) - y)
        sy = sy - onClock * (sin(t * 1.4f) * 0.025f)
        noShadow = noShadow + onClock   // he lies on the digits: no shadow on the floor far below

        return Scene(true, x, y, sx, sy, tilt, lookX, lookY, clamp01(happy), clamp01(mouth), fright, clamp01(noShadow), onClock, kick,
            juggle, grow * (U * 0.85f), s2 * window(q, 3.2f, 3.8f), clamp01((q - 3.2f) / 0.6f), ce, hs, hours)
    }

    /** Gold: four glints that come and go on him (in his own frame, top centre at 0, 0). */
    private fun Ink.sparkles() {
        val spots = listOf(-30f to 18f, 28f to 40f, -18f to 72f, 34f to 98f)
        spots.forEachIndexed { i, (sx, sy) ->
            val r = clamp01(sin(t * 1.9f + i * 1.6f) * 3f - 2f) * 5.5f
            box(k(sx) - r, k(sy - 0.7f), r * 2f, k(1.4f), 0.7f, 0xFFFFF8DC.toInt())
            box(k(sx - 0.7f), k(sy) - r, k(1.4f), r * 2f, 0.7f, 0xFFFFF8DC.toInt())
        }
    }

    /** The bubble of gum from his mouth, and its pop into flying lines (his frame). */
    private fun Ink.bubble(sc: Scene) {
        val r = sc.bubbleR
        circle(k(0f), r * 0.92f + U * 1.43f, r, 0xD8B66BFF.toInt())
        circle(r * -0.4f, r * 0.5f + U * 1.43f, r * 0.2f, 0xCCFFFFFF.toInt())
        only(sc.pop) {
            for (i in 0 until 12) {
                val a = i * 0.52f + 0.3f
                val d = sc.popP * (U * 3f)
                val len = (1f - sc.popP) * 22f
                box(d * kotlin.math.cos(a) - len * 0.5f, d * (kotlin.math.sin(a) * 0.7f) + U * 1.9f, len, k(3f), 1.5f, 0xFFCE78FF.toInt())
            }
        }
    }

    /** Three dots tossed over his head, one of them ultraviolet. */
    private fun Ink.juggle(sc: Scene, x: X, y: X) {
        only(step(sc.juggle - 0.01f)) {
            for (i in 0 until 3) {
                val ph = (t * 1.1f + i / 3f) % 1f
                val side = 1f - (floor(t * 1.1f + i / 3f) % 2f) * 2f
                // low arcs: above his head there is only some 60 units of card
                val jx = x + side * (1f - ph * 2f) * (U * 0.75f)
                val jy = y - sin(ph * kotlin.math.PI.toFloat()) * (U * 0.8f) - U * 0.1f
                if (i == 0) circle(jx, jy, sc.juggle * 14f, 0x33B03DFF)
                circle(jx, jy, sc.juggle * 6f, if (i == 0) 0xFFC46BFF.toInt() else 0xFFE8EEF5.toInt())
            }
        }
    }

    /** Cuckoo: a ring spreads from him at every hop, as many as the hour. */
    private fun Ink.cuckooRings(sc: Scene, x: X, y: X) {
        for (i in 0 until 12) {
            val rp = (sc.hs - (3.8f + i * 0.4f)) / 0.9f
            only(sc.cuckoo * window(rp, 0f, 1f) * step(sc.hours - (i + 0.5f))) { ring(x, y + 70f, rp * 110f + 36f, 2.5f, 0xB3C98BFF.toInt()) }
        }
    }

    private fun pow(b: X): X = n7.fidgetwidgets.ink.pow(2.7182817f, n7.fidgetwidgets.ink.max(b, 0f) * -9f) * cos(b * 17f)

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        startX = if (homeScreen && Visits.justHome(context)) w + 90f else restX
        return docOf(context, profile, homeScreen)
    }

    /** The document being made plays his digital sick (GhostVomit). */
    private var vomitDoc = false

    private fun docOf(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = run { vomitDoc = homeScreen && GhostVomit.vomiting(context) }.let { InkDoc.build(
        profile.withEncodedImages(), w, h, "Glitch", SLOTS, draw(context), BG, if (homeScreen) touchActionId() else null,
        update = {
            with(c) {
                set(INIT, eq(v(WARM), 2f))
                set(DT, rclamp(0f, 0.05f, clock - v(CLK)))
                // a tap on the ghost scares it (and counts for the egg); anywhere else, it flies there
                val on = rf((rclamp(0f, 1f, (rabs(v(TAPX) - v(GX)) * -1f + 62f) * 1000f) * rclamp(0f, 1f, (rabs(v(TAPY) - v(GY) - 70f) * -1f + 80f) * 1000f)).toFloat())
                val calm = step(clock - v(EGG) + (SHIFT - EGG_LEN))
                set(ON, v(T1) * on * calm)
                set(MOVE, v(T1) * (on * -1f + 1f))
                set(TAP_AT, v(TAP_AT) + v(T1) * (clock + SHIFT - v(TAP_AT)) - v(BACK))
                // throwing up (GhostVomit), he stays at rest in the middle: the sick on the glass comes out of the middle of the card
                set(ROAM, step(clock + SHIFT - v(TAP_AT) - 6f) * (if (vomitDoc) step(clock + SHIFT - v(START) - (GhostVomit.LEN + 0.5f)) else rf(1f)))
                // at night (23-7 h, when he falls asleep) he does not roam: he settles at rest and sleeps there. Asleep on the clock,
                // still roaming, he slid over the digits flattened, bent and torn from his tail (the owner, 14.12.2026: "его плющит, а он спит")
                val hr = rf(androidx.compose.remote.core.RemoteContext.FLOAT_TIME_IN_HR)
                val day = rf((rclamp(0f, 1f, (hr - 7f) * 1000f) * rclamp(0f, 1f, (hr * -1f + 23f) * 1000f)).toFloat())
                set(WX, rsin(clock * 0.21f) * roam * day + restX)
                set(WY, rsin(clock * 0.33f) * 14f * day - day * 4f + REST_Y)
                // throwing up: held at rest (a value of its own beside the memory: the formulas stay within 32 items)
                val hold = if (vomitDoc) rf((step((clock + SHIFT - v(START)) * -1f + (GhostVomit.LEN + 0.5f)) * step(v(START) - 1f)).toFloat()) else rf(0f)
                set(TX, v(TX) + v(MOVE) * (rclamp(68f, maxX, v(TAPX)) - v(TX)) + v(ROAM) * (v(WX) - v(TX)) + rmax(v(INIT), hold) * (rf(restX) - v(TX)))
                set(TY, v(TY) + v(MOVE) * (rclamp(14f, 78f, v(TAPY) - 60f) - v(TY)) + v(ROAM) * (v(WY) - v(TY)) + rmax(v(INIT), hold) * (rf(REST_Y) - v(TY)))
                set(VX, (v(VX) + (v(TX) - v(GX)) * 38f * v(DT)) * (v(DT) * -5.5f + 1f) * (v(INIT) * -1f + 1f))
                set(VY, (v(VY) + (v(TY) - v(GY)) * 38f * v(DT)) * (v(DT) * -5.5f + 1f) * (v(INIT) * -1f + 1f))
                set(GX, v(GX) + v(VX) * v(DT) + v(INIT) * (rf(startX) - v(GX)))
                set(START, v(START) + v(INIT) * (clock + SHIFT - v(START)) - v(BACK))
                set(GY, v(GY) + v(VY) * v(DT) + v(INIT) * (rf(REST_Y) - v(GY)))
                // each tail bar follows the one before it (the first follows the ghost)
                for (kk in 0 until 4) {
                    val px = if (kk == 0) v(GX) else v(BX + kk - 1)
                    val py = if (kk == 0) v(GY) else v(BY + kk - 1)
                    set(BX + kk, v(BX + kk) + (px - v(BX + kk)) * rclamp(0f, 1f, v(DT) * 13f) + v(INIT) * (rf(startX) - v(BX + kk)))
                    set(BY + kk, v(BY + kk) + (py - v(BY + kk)) * rclamp(0f, 1f, v(DT) * 13f) + v(INIT) * (rf(REST_Y) - v(BY + kk)))
                }
                set(SCARE, v(SCARE) + v(ON) * (clock + SHIFT - v(SCARE)) - v(BACK))
                eggChain(ON, AT, NEAR, CHAIN, EGG, NEED, GAP, EGG_LEN)
            }
        },
        values = {
            with(c) {
                arrayOf(clock, v(GX), v(GY)) + Array(4) { v(BX + it) } + Array(4) { v(BY + it) } +
                    arrayOf(stored(clock - v(SCARE) + SHIFT + back), stored(clock - v(EGG) + SHIFT + back), stored(clock - v(TAP_AT) + SHIFT + back), secOfDay,
                        stored(clock - v(START) + SHIFT + back))
            }
        },
        // 45 frames a second (measured 30.11 with tic-tac-toe beside it: 60 → launcher ~79% of a core, the phone lagged;
        // 45 and 30 → ~42%, so 45, the smoother of the two)
        cover = true, extra = intArrayOf(GX, GY), fps = 45,
    ) }

    // ---- the app's own copy: the picture on older phones, and the feel of taps on the home screen

    private val chain = InkDoc.TapChain(NEED, GAP, EGG_LEN)
    private var x = restX
    private var y = REST_Y
    private var vx = 0f
    private var vy = 0f
    private var tx = restX
    private var ty = REST_Y
    private val barX = FloatArray(4) { restX }
    private val barY = FloatArray(4) { REST_Y }
    private var scareAt = -100f
    private var tapAt = -100f
    private var last = -1f

    private fun sync(t: Float) {
        if (last < 0f) last = t
        steps(maxOf(last, t - 3f), t, 1f / 60f) { dt, _ ->
            vx = (vx + (tx - x) * 38f * dt) * (1f - dt * 5.5f)
            vy = (vy + (ty - y) * 38f * dt) * (1f - dt * 5.5f)
            x += vx * dt; y += vy * dt
            for (kk in 0 until 4) {
                val px = if (kk == 0) x else barX[kk - 1]
                val py = if (kk == 0) y else barY[kk - 1]
                barX[kk] += (px - barX[kk]) * minOf(1f, dt * 13f)
                barY[kk] += (py - barY[kk]) * minOf(1f, dt * 13f)
            }
        }
        last = t
    }

    private fun onGhost(px: Float, py: Float, gx: Float, gy: Float) = kotlin.math.abs(px - gx) < 62f && kotlin.math.abs(py - gy - 70f) < 80f

    override fun ink(context: Context) = draw(context)

    override fun env(context: Context, t: Float): FloatArray {
        sync(t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.GX] = x; it[E.GY] = y
            for (kk in 0 until 4) { it[E.BX + kk] = barX[kk]; it[E.BY + kk] = barY[kk] }
            it[E.SA] = t - scareAt; it[E.ET] = t - chain.eggAt; it[E.TA] = t - tapAt
            it[E.SEC] = java.util.Calendar.getInstance().let { c -> c.get(java.util.Calendar.HOUR_OF_DAY) * 3600f + c.get(java.util.Calendar.MINUTE) * 60f + c.get(java.util.Calendar.SECOND) }
            it[E.ST] = 100f
        }
    }

    override fun moving(t: Float): Boolean {
        val tailOff = (0 until 4).maxOf { maxOf(kotlin.math.abs(barX[it] - x), kotlin.math.abs(barY[it] - y)) }
        return kotlin.math.abs(vx) + kotlin.math.abs(vy) > 2f || kotlin.math.abs(tx - x) + kotlin.math.abs(ty - y) > 1f || tailOff > 1f ||
            t - scareAt < 2.2f || chain.playing(t)
    }

    /** Older phones: the whole picture is a grid of places to tap. */
    override fun tapZones(context: Context): List<TapZone> {
        val cols = (w / h * 6f).toInt()
        return List(cols * 6) { TapZone(it % cols * w / cols, it / cols * h / 6f, w / cols, h / 6f) }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        if (Visits.away(context).isNotEmpty()) { Visits.ghostTouched(context); if (Ghosts.haptics(context)) InkWidgets.click(context, 120); return Visits.comeHome(context) }
        Visits.ghostTouched(context)
        val t = now()
        sync(t)
        tapAt = t
        val egg = chain.playing(t)
        if (onGhost(x, y, this.x, this.y)) {
            if (egg) return
            scareAt = t
            feel(context, chain.hit(t))
        } else {
            tx = x.coerceIn(68f, maxX); ty = (y - 60f).coerceIn(14f, 78f)
            if (Ghosts.haptics(context)) InkWidgets.click(context, 60)
        }
    }

    /** From the home screen: the document moves the ghost; this only gives the taps their feel. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        if (Visits.away(context).isNotEmpty()) { Visits.ghostTouched(context); if (Ghosts.haptics(context)) InkWidgets.click(context, 120); return Visits.comeHome(context) }
        Visits.ghostTouched(context)
        val t = now()
        if (extra.size >= 2 && onGhost(x, y, extra[0], extra[1])) {
            if (chain.playing(t)) return
            feel(context, chain.hit(t))
        } else if (Ghosts.haptics(context)) InkWidgets.click(context, 60)
    }

    private fun feel(context: Context, egg: Boolean) {
        if (!Ghosts.haptics(context)) return
        if (egg) InkWidgets.buzz(context, listOf(Triple(0f, 30L, 180), Triple(0.62f, 70L, 255), Triple(1.6f, 300L, 30), Triple(2.02f, 25L, 200)))
        else InkWidgets.click(context, 170)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(gx: Float, gy: Float, lag: Float = 0f, sa: Float = 100f, et: Float = 100f, night: Boolean = false, t: Float = 10f) = FloatArray(E.SIZE).also {
            it[E.T] = t; it[E.GX] = gx; it[E.GY] = gy
            for (kk in 0 until 4) { it[E.BX + kk] = gx + lag * (kk + 1); it[E.BY + kk] = gy }
            it[E.SA] = sa; it[E.ET] = et; it[E.TA] = 100f; it[E.ST] = 100f; it[E.SEC] = if (night) 3f * 3600f + 17f * 60f else 10f * 3600f + 9f * 60f + 20f
        }
        val c = restX
        val out = arrayListOf("покой" to e(c, 62f), "летит вправо" to e(c + 40f, 50f, -16f), "летит влево" to e(c - 40f, 50f, 16f),
            "икота" to e(c, 62f, t = 8.7f * 2f + 0.08f), "взгляд" to e(c, 62f, t = 3.2f),
            "испуг 0.1" to e(c, 62f, sa = 0.1f), "испуг 0.4" to e(c, 62f, sa = 0.4f), "сон" to e(c, 62f, night = true))
        out += "зевок" to e(c, 62f, t = 13f + 0.7f).also { it[E.SEC] = 22.5f * 3600f }
        // (drawn as the visit's leaving when he is away: the first moments of the document)
        for (x in listOf(0.3f, 1.0f, 1.4f)) out += "уходит $x" to e(c, 62f).also { it[E.ST] = x }
        out += "конец минуты" to e(c + 50f, 50f, -10f).also { it[E.SEC] = 10f * 3600f + 9f * 60f + 59.4f }
        for (x in listOf(0.05f, 0.3f, 0.6f)) out += "минута $x" to e(c - 50f, 50f).also { it[E.SEC] = 10f * 3600f + 10f * 60f + x }
        for (x in listOf(0.05f, 0.4f)) out += "час $x" to e(c, 62f).also { it[E.SEC] = 11f * 3600f + x }
        for (x in listOf(0.3f, 0.7f, 0.95f, 1.3f, 1.8f, 2.15f, 2.6f)) out += "яйцо $x" to e(c, 62f, et = x)
        // the coffee scenes (drawn only when bought): the time of day picks the scene, as in the document
        if (Ghosts.scenes(context)) {
            fun at(s: Float) = e(c, 62f).also { it[E.SEC] = s }
            for (s in listOf(57.8f, 59.2f, 59.7f, 60.15f, 60.4f, 61f)) out += "минута $s" to at(36000f + s)
            for (s in listOf(4.0f, 4.2f, 5.5f)) out += "ку-ку $s" to at(36000f + s)
            for (s in listOf(21f, 23.3f)) out += "жонглёр $s" to at(36000f + s)
            for (s in listOf(21.2f, 22.5f, 25.6f)) out += "прятки $s" to at(36120f + s)
            for (s in listOf(22f, 23.1f, 23.4f, 23.7f)) out += "пузырь $s" to at(36240f + s)
        }
        return out
    }
}

object Ghosts {
    private fun prefs(context: Context) = context.getSharedPreferences("ghost", Context.MODE_PRIVATE)
    /** His looks in the settings, by name and GhostArt id; the paid ones are for whoever bought the coffee (Supporter). */
    val STYLES = listOf("Строки", "RGB", "Слайм", "Шум", "Бумага")
    val STYLE_IDS = listOf(GhostArt.LINES, GhostArt.RGB, GhostArt.SLIME, GhostArt.STATIC, GhostArt.PAPER)
    val PAID_STYLES = listOf("Золото", "Голо", "Неон", "Негатив")
    val PAID_STYLE_IDS = listOf(GhostArt.GOLD, GhostArt.HOLO, GhostArt.NEON, GhostArt.NEG)
    /** The GhostArt id of his look; a paid one only while it is bought (a refund takes it back to the lines). */
    fun style(context: Context): Int {
        val s = prefs(context).getInt("style", 0)
        return if (s in STYLE_IDS || (s in PAID_STYLE_IDS && n7.fidgetwidgets.Supporter.has(context))) s else GhostArt.LINES
    }
    fun setStyle(context: Context, id: Int) = prefs(context).edit().putInt("style", id).apply()
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    val CLOCKS = listOf("Выкл", "Строки", "Неон", "Точки", "Лампы")
    val CLOCK_IDS = listOf(GhostClock.OFF, GhostClock.LINES, GhostClock.NEON, GhostClock.DOTS, GhostClock.NIXIE)
    val PAID_CLOCKS = listOf("Сегменты", "Табло", "Стрелки", "Сбой")
    val PAID_CLOCK_IDS = listOf(GhostClock.SEGMENTS, GhostClock.FLIP, GhostClock.HANDS, GhostClock.GLITCH)
    fun clock(context: Context): Int {
        val c = prefs(context).getInt("clock", GhostClock.LINES)
        return if (c in CLOCK_IDS || (c in PAID_CLOCK_IDS && n7.fidgetwidgets.Supporter.has(context))) c else GhostClock.LINES
    }
    fun setClock(context: Context, value: Int) = prefs(context).edit().putInt("clock", value).apply()
    /** The coffee scenes (catching the minute, cuckoo, juggling, hide and seek, asleep on the clock, the bubble). */
    fun scenes(context: Context) = n7.fidgetwidgets.Supporter.has(context) && prefs(context).getBoolean("scenes", true)
    fun setScenes(context: Context, value: Boolean) = prefs(context).edit().putBoolean("scenes", value).apply()

    /** His eyes and the glint in them, per look: dark on the light looks, light on the dark ones. */
    fun eye(style: Int): Int = when (style) {
        GhostArt.RGB -> 0xFF10131C.toInt(); GhostArt.SLIME -> 0xFF2A1240.toInt(); GhostArt.STATIC -> 0xFF05070C.toInt()
        GhostArt.PAPER, GhostArt.GLOSS -> 0xFF2B2420.toInt(); GhostArt.GOLD, GhostArt.CUSTARD -> 0xFF3A2405.toInt(); GhostArt.HOLO -> 0xFF1A1035.toInt()
        GhostArt.NEON -> 0xFFF0DCFF.toInt(); GhostArt.NEG, GhostArt.CHROME, GhostArt.OIL, GhostArt.PLASTIC -> 0xFFF4F1FF.toInt(); else -> 0xFF0B1B2C.toInt()
    }
    fun glint(style: Int): Int = when (style) { GhostArt.NEON -> 0xFFB03DFF.toInt(); GhostArt.NEG, GhostArt.CHROME, GhostArt.OIL -> 0xFF0E0C16.toInt(); GhostArt.PLASTIC -> 0xFF4A149E.toInt(); else -> 0xFFFFFFFF.toInt() }

    /** Draws every look's sprites and every clock face in the background (each is drawn once, then kept). */
    fun prewarm(context: Context) {
        val paid = n7.fidgetwidgets.Supporter.has(context)
        kotlin.concurrent.thread(name = "ghost-prewarm", priority = Thread.MIN_PRIORITY) {
            for (s in STYLE_IDS + (if (paid) PAID_STYLE_IDS else emptyList())) GhostArt.look(s)
            for (c in CLOCK_IDS) if (c != GhostClock.OFF) for (h in listOf(150f, 112f)) GhostClock.face(context, c, h)
            if (paid) for (c in PAID_CLOCK_IDS) if (c != GhostClock.HANDS) for (h in listOf(150f, 112f)) GhostClock.face(context, c, h)
        }
    }

    /** Sends both widgets again after a setting changed, off the main thread (building a document takes a moment). */
    fun resend(context: Context) {
        val app = context.applicationContext
        kotlin.concurrent.thread(name = "ghost-resend") { GhostDef.refresh(app); GhostWideDef.refresh(app) }
    }
}
