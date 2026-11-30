package n7.fidgetwidgets.lab.a

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.remote.core.operations.ConditionalOperations
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin as rsin
import n7.fidgetwidgets.R
import n7.fidgetwidgets.engine.TapHapticService
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.CLK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.LAST_TAP_AT
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import n7.fidgetwidgets.lab.a.Dots.digits
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.random.Random

/**
 * 01 «Перекат», 2×2. Several trays on one home screen, one steel ball between them. A tap near a
 * tray's edge tilts it; when a neighbouring tray lies that way the ball rolls out of this one and
 * into the next. Each tray gets its own document (the ball lives in one of them); the roll-out
 * plays in the leaving tray's memory, the app then sends the neighbour a document in which the
 * ball rolls in. Egg: 10 transfers in a row: the ball, white-hot, draws a glowing figure eight
 * (a bitmap that keeps its pixels), flies at the viewer and bursts into sparks; a cold ball rolls in.
 */
class RollWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = RollGame.pushAll(context)
    override fun onDeleted(context: Context, ids: IntArray) = RollGame.removed(context, ids)
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RollGame.ACTION_CELL) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            val cell = intent.getIntExtra(InkWidgets.EXTRA_CELL, -1)
            if (id >= 0 && cell in 0 until 16) RollGame.cellTapped(context, id, cell)
            return
        }
        super.onReceive(context, intent)
    }
}

/** What one tray's document shows. */
class RollSpec(
    val id: Int = 0,
    /** The ball is in this tray. */
    val has: Boolean = true,
    /** Where the ball starts (drawing units); outside the tray when it rolls in. */
    val sx: Float = 130f,
    val sy: Float = 130f,
    /** A push the ball gets as the document starts (units per second, + to the right). */
    val v0: Float = 0f,
    val enter: Boolean = false,
    val leftOk: Boolean = false,
    val rightOk: Boolean = false,
    val heat: Float = 0f,
    val streak: Int = 0,
    val egg: Boolean = false,
    /** Seconds after the document starts that the egg begins. */
    val eggDelay: Float = 1.1f,
)

object RollDef : InkDef("lab_roll", 260f, 260f, RollWidget::class.java, 9100, 9190) {
    const val R = 14f
    const val G = 1900f
    const val EGG_LEN = 4.4f
    /** Where the egg's figure eight ends: the ball bursts there. */
    const val BURST_X = 218f
    const val BURST_Y = 130f

    object E { const val BX = 0; const val BY = 1; const val TX = 2; const val TY = 3; const val TAPX = 4; const val TAPY = 5; const val TK = 6; const val ET = 7; const val T = 8; const val VIS = 9; const val SIZE = 10 }
    private val bx = V(E.BX)
    private val by = V(E.BY)
    private val tx = V(E.TX)
    private val ty = V(E.TY)
    private val tk = V(E.TK)
    private val et = V(E.ET)

    // memory (after the common tap slots)
    private const val NX = FIRST; private const val NY = FIRST + 1; private const val T2 = FIRST + 2; private const val T3 = FIRST + 3
    private const val ER = FIRST + 4; private const val EL = FIRST + 5; private const val EU = FIRST + 6; private const val ED = FIRST + 7
    private const val TGX = FIRST + 8; private const val TGY = FIRST + 9; private const val LVR = FIRST + 10; private const val LVL = FIRST + 11
    private const val ON = FIRST + 12; private const val TVX = FIRST + 13; private const val TVY = FIRST + 14; private const val TX = FIRST + 15
    private const val TY = FIRST + 16; private const val VX = FIRST + 17; private const val VY = FIRST + 18; private const val KK = FIRST + 19
    private const val HW = FIRST + 20; private const val HWY = FIRST + 21; private const val BX = FIRST + 22; private const val BY = FIRST + 23
    private const val OL = FIRST + 24; private const val OR = FIRST + 25; private const val IN = FIRST + 26; private const val ID = FIRST + 27
    private const val AX = FIRST + 28; private const val AY = FIRST + 29; private const val AVX = FIRST + 30; private const val START = FIRST + 31
    private const val EGT = FIRST + 32; private const val U = FIRST + 33; private const val LX = FIRST + 34; private const val LY = FIRST + 35
    private const val PLX = FIRST + 36; private const val PLY = FIRST + 37; private const val A0 = FIRST + 38
    private const val SLOTS = 39

    private const val TEXTURE = 0xFF1D1F23.toInt()
    private const val RIM = 0xB3F1EFE9.toInt()

    /** Steel grey → orange → white; [hi]: the lit body, else the darker rim. */
    fun heatColor(h: Float, hi: Boolean): Int {
        val a = if (hi) intArrayOf(154, 160, 168) else intArrayOf(78, 83, 90)
        val b = if (hi) intArrayOf(255, 150, 60) else intArrayOf(190, 70, 20)
        val c = if (hi) intArrayOf(255, 252, 244) else intArrayOf(255, 205, 150)
        val rgb = IntArray(3) { i -> if (h < 0.6f) (a[i] + (b[i] - a[i]) * h / 0.6f).toInt() else (b[i] + (c[i] - b[i]) * (h - 0.6f) / 0.4f).toInt() }
        return (0xFF shl 24) or (rgb[0].coerceIn(0, 255) shl 16) or (rgb[1].coerceIn(0, 255) shl 8) or rgb[2].coerceIn(0, 255)
    }

    // ---- the drawing

    /** The tray: card, seat with a matte dot texture that slides with the tilt, light on the low rim, the tap ring, the counter. */
    private fun Ink.tray(s: RollSpec) {
        box(0f, 0f, w, h, 40f, Dots.CARD)
        at(tx * 3f, ty * 3f) { box(16f, 16f, 228f, 228f, 16f, Dots.SEAT) }
        at(tx * 5f, ty * 5f) {
            var y = 28f
            while (y < 234f) { var x = 28f; while (x < 234f) { circle(x, y, 1.2f, TEXTURE); x += 12f }; y += 12f }
        }
        line(k(17f), k(30f), k(17f), k(230f), 1f, Dots.LINE); line(k(243f), k(30f), k(243f), k(230f), 1f, Dots.LINE)
        line(k(30f), k(17f), k(230f), k(17f), 1f, Dots.LINE); line(k(30f), k(243f), k(230f), k(243f), 1f, Dots.LINE)
        // the low side of the tilted tray catches light on its rim
        gate(clamp01(tx * 3f), 243f, 130f) { line(k(243f), k(36f), k(243f), k(224f), 2f, RIM) }
        gate(clamp01(tx * -3f), 17f, 130f) { line(k(17f), k(36f), k(17f), k(224f), 2f, RIM) }
        gate(clamp01(ty * 3f), 130f, 243f) { line(k(36f), k(243f), k(224f), k(243f), 2f, RIM) }
        gate(clamp01(ty * -3f), 130f, 17f) { line(k(36f), k(17f), k(224f), k(17f), 2f, RIM) }
        // a neighbour that way: a faint gate in the rim
        for ((ok, x) in listOf(s.leftOk to 7f, s.rightOk to 253f)) if (ok) for (i in -1..1) circle(x, 130f + i * 7f, 1.5f, Dots.FAINT)
        gate(window(tk, 0f, 0.4f)) { ring(V(E.TAPX), V(E.TAPY), easeOut(tk / 0.4f) * 16f + 6f, 1.2f, 0x998E8C86.toInt()) }
        // transfers in a row, in the corner
        val txt = s.streak.toString()
        val col = if (s.streak == 0) Dots.FAINT else if (s.heat > 0.5f) heatColor(s.heat, true) else Dots.DIM
        digits(txt, 232f - Dots.width(txt, 2.4f), 28f, 2.4f, col)
    }

    /** The ball (and, in the egg, its flight along the figure eight, its swelling, the flash and the shock ring). */
    private fun Ink.ball(s: RollSpec) {
        var x: X = bx
        var y: X = by
        var r: X = k(R)
        var show: X = V(E.VIS)
        if (s.egg) {
            val m = smooth(et / 0.45f) * window(et, 0f, 3.2f)
            val u = n7.fidgetwidgets.ink.pow(clamp01(et / 3f), k(1.35f)) * (3f * PI.toFloat()) - PI.toFloat() / 2f
            val lx = sin(u) * 88f + 130f
            val ly = sin(u * 2f) * 72f + 130f
            val grow = smooth((et - 2.5f) / 0.5f) * 1.3f + 1f
            val jit = sin(et * 90f) * (grow - 1f) * 2f
            x = bx + (lx - bx) * m + jit
            y = by + (ly - by) * m + jit
            r = grow * R
            show = show * (1f - step(et - 3f))
        }
        val lo = heatColor(s.heat, false)
        val hi = heatColor(s.heat, true)
        gate(show) {
            circle(x + r * 0.25f, y + r * 0.4f, r, 0x8C000000.toInt())
            if (s.heat > 0.25f) circle(x, y, r * (1.6f + 0.6f * s.heat), Dots.alpha(hi, 0.10f + 0.18f * s.heat))
            circle(x, y, r, lo)
            circle(x - r * 0.14f, y - r * 0.16f, r * 0.84f, hi)
            // a small pit rolls across the ball with its motion
            circle(x + sin(x / R) * r * 0.5f, y + sin(y / R) * r * 0.5f, r * 0.13f * (cos(x / R) * cos(y / R) * 0.6f + 0.4f), Dots.alpha(lo, 0.8f))
            circle(x - r * 0.34f, y - r * 0.38f, r * 0.46f, 0x33FFFFFF)
            circle(x - r * 0.38f, y - r * 0.44f, r * 0.15f, 0xF2FFFFFF.toInt())
            circle(x + r * 0.42f, y + r * 0.46f, r * 0.08f, 0x40FFFFFF)
        }
        if (s.egg) {
            gate(window(et, 3f, 3.3f)) { circle(k(BURST_X), k(BURST_Y), smooth((et - 3f) / 0.3f) * 380f + 30f, 0x55FFF0DC) }
            gate(window(et, 3f, 3.9f)) { ring(k(BURST_X), k(BURST_Y), smooth((et - 3f) / 0.9f) * 320f + 20f, 3f, 0xCCFFC88C.toInt()) }
            gate(window(et, 3f, 3.9f)) { ring(k(BURST_X), k(BURST_Y), smooth((et - 3.08f) / 0.9f) * 220f + 10f, 1.5f, 0x99FFFFFF.toInt()) }
        }
    }

    private class Spark(val vx: Float, val vy: Float, val life: Float, val size: Float)
    private val sparks = Random(7).let { rnd -> List(36) { val a = rnd.nextFloat() * 2f * PI.toFloat(); val v = 60f + rnd.nextFloat() * 380f
        Spark(kotlin.math.cos(a) * v, kotlin.math.sin(a) * v - 60f, 0.5f + rnd.nextFloat(), 1f + rnd.nextFloat() * 2.2f) } }

    /** The egg for older phones: the trail as segments that appear as the ball passes, the sparks as circles. */
    private fun Ink.classicEgg() {
        val n = 40
        fun p(i: Int): Pair<Float, Float> {
            val u = Math.pow(i / n.toDouble(), 1.35).toFloat() * 3f * PI.toFloat() - PI.toFloat() / 2f
            return (130f + 88f * kotlin.math.sin(u)) to (130f + 72f * kotlin.math.sin(2f * u))
        }
        for (i in 0 until n) {
            val (x1, y1) = p(i); val (x2, y2) = p(i + 1)
            gate(window(et, 3f * (i + 1) / n, 4.8f)) {
                line(k(x1), k(y1), k(x2), k(y2), 14f, 0x29FF7828)
                line(k(x1), k(y1), k(x2), k(y2), 5f, 0x73FFBE6E)
                line(k(x1), k(y1), k(x2), k(y2), 1.6f, 0xF2FFFAEB.toInt())
            }
        }
        val tau = et - 3f
        val damp = (1f - n7.fidgetwidgets.ink.pow(2.7182817f, n7.fidgetwidgets.ink.max(tau, 0f) * -1.5f)) * (1f / 1.5f)
        for (sp in sparks) gate(window(et, 3f, 3f + sp.life)) {
            spark(damp * sp.vx + BURST_X, damp * sp.vy + BURST_Y + tau * tau * 130f, k(sp.size), heatColor(0.7f, true))
        }
    }

    private fun docInks(s: RollSpec) = listOf(Ink().apply { tray(s) }, Ink().apply { ball(s) })

    fun pictureInk(s: RollSpec) = Ink().apply { tray(s); if (s.egg) classicEgg(); if (s.has) ball(s) }

    // ---- the document

    fun document(profile: Profile, s: RollSpec, homeScreen: Boolean): ByteArray {
        val x0m = 30f - s.sx; val x1m = 230f - s.sx; val xcm = 130f - s.sx
        val y0m = 30f - s.sy; val y1m = 230f - s.sy; val ycm = 130f - s.sy
        var trail = 0
        return ADoc.build(
            profile, w, h, "Roll", SLOTS, docInks(s), Dots.CARD, if (homeScreen) touchActionId() else null,
            extra = intArrayOf(ID, AX, AY, AVX),
            update = {
                val dt = clamp(0f, 0.04f, clock - v(CLK))
                set(ID, c.rf(s.id.toFloat()))
                set(NX, (v(TAPX) - 130f) / 130f)
                set(NY, (v(TAPY) - 130f) / 130f)
                set(T2, v(T1)); set(T3, v(T2))
                set(ER, step(v(NX) - 0.446f) * step(v(NX) - abs(v(NY))))
                set(EL, step(v(NX) * -1f - 0.446f) * step(v(NX) * -1f - abs(v(NY))))
                set(ED, step(v(NY) - 0.446f) * step(v(NY) - abs(v(NX))))
                set(EU, step(v(NY) * -1f - 0.446f) * step(v(NY) * -1f - abs(v(NX))))
                // the tilt wanted: hard towards a tapped edge, gently towards a tap inside
                set(TGX, v(TGX) + v(T3) * ((v(ER) - v(EL)) * 0.42f + ((v(ER) + v(EL) + v(EU) + v(ED)) * -1f + 1f) * v(NX) * 0.25f - v(TGX)))
                set(TGY, v(TGY) + v(T3) * ((v(ED) - v(EU)) * 0.42f + ((v(ER) + v(EL) + v(EU) + v(ED)) * -1f + 1f) * v(NY) * 0.25f - v(TGY)))
                // a tapped edge with a neighbour behind it opens: the ball rolls out
                if (s.has && s.rightOk) set(LVR, max(v(LVR), v(T3) * v(ER)))
                if (s.has && s.leftOk) set(LVL, max(v(LVL), v(T3) * v(EL)))
                set(ON, max(step(v(LAST_TAP_AT) + 0.9f - clock), v(LVR) + v(LVL)))
                set(TVX, v(TVX) + ((v(TGX) * v(ON) - v(TX)) * 160f - v(TVX) * 15f) * dt)
                set(TVY, v(TVY) + ((v(TGY) * v(ON) - v(TY)) * 160f - v(TVY) * 15f) * dt)
                set(TX, v(TX) + v(TVX) * dt)
                set(TY, v(TY) + v(TVY) * dt)
                if (s.v0 != 0f) set(KK, eq(v(WARM), 7f) * s.v0)
                // against a wall and moving into it (a wall that is open does not count)
                set(HW, step(abs(v(BX) - xcm) - 99.5f) * step((v(BX) - xcm) * v(VX)) * ((v(LVR) + v(LVL)) * -1f + 1f))
                set(HWY, step(abs(v(BY) - ycm) - 99.5f) * step((v(BY) - ycm) * v(VY)))
                set(VX, (v(VX) + (v(TX) * G - v(VX) * 1.3f) * dt) * (v(HW) * -1.5f + 1f) + v(KK))
                set(VY, (v(VY) + (v(TY) * G - v(VY) * 1.3f) * dt) * (v(HWY) * -1.5f + 1f))
                if (s.enter) {
                    set(IN, max(v(IN), step(v(BX) - x0m - 1f) * step(v(BX) * -1f + (x1m - 1f))))
                    set(OL, v(IN) * -1f + 1f + v(LVL))
                    set(OR, v(IN) * -1f + 1f + v(LVR))
                } else {
                    set(OL, v(LVL))
                    set(OR, v(LVR))
                }
                set(BX, min(max(v(BX) + v(VX) * dt, v(OL) * -1000f + x0m), v(OR) * 1000f + x1m))
                set(BY, clamp(y0m, y1m, v(BY) + v(VY) * dt))
                set(AX, v(BX) + s.sx)
                set(AY, v(BY) + s.sy)
                set(AVX, v(VX))
                if (s.egg) {
                    set(START, v(START) + (step(v(START) - 1f) * -1f + 1f) * (clock + SHIFT) - v(BACK))
                    set(EGT, clock - v(START) + (SHIFT - s.eggDelay))
                    set(U, pow(clamp(0f, 1f, v(EGT) / 3f), 1.35f) * (3f * PI.toFloat()) - PI.toFloat() / 2f)
                    set(LX, rsin(v(U)) * 88f + 130f)
                    set(LY, rsin(v(U) * 2f) * 72f + 130f)
                    set(PLX, v(LX))
                    set(PLY, v(LY))
                    set(A0, v(A0) + (step(v(A0)) * -1f + 1f) * (c.rf(Rc.Time.ANIMATION_TIME) + 1f))
                }
            },
            values = {
                val ax = stored(v(BX) + s.sx)
                arrayOf(
                    ax, stored(v(BY) + s.sy), v(TX), v(TY), v(TAPX), v(TAPY), stored(clock - v(LAST_TAP_AT)),
                    if (s.egg) v(EGT) else c.rf(100f), clock,
                    if (s.has) stored(clamp(0f, 1f, (abs(ax - 130f) - 160f) * -1000f)) else c.rf(0f),
                )
            },
            prelude = if (!s.egg) null else ({ trail = writer.createBitmap(520, 520) }),
            between = if (!s.egg) null else ({ i, fx, state ->
                if (i == 0) {
                    // the trail: a segment a frame into a bitmap that is never wiped, while the ball runs the eight
                    val on = fx.f(window(et, 0.05f, 3f))
                    conditionalOperations(ConditionalOperations.TYPE_GT, on, 0.5f)
                    writer.drawOnBitmap(trail, 1, 0)
                    val x1 = (rf(state[PLX]) * 2f).toFloat(); val y1 = (rf(state[PLY]) * 2f).toFloat()
                    val x2 = (rf(state[LX]) * 2f).toFloat(); val y2 = (rf(state[LY]) * 2f).toFloat()
                    for ((width, color) in listOf(32f to 0x29FF7828, 10f to 0x73FFBE6E, 3.2f to 0xF2FFFAEB.toInt())) {
                        painter.setColor(color).setStyle(Paint.Style.STROKE).setStrokeWidth(width).setStrokeCap(Paint.Cap.ROUND).commit()
                        drawLine(x1, y1, x2, y2)
                    }
                    writer.drawOnBitmap(0, 0, 0)
                    endConditionalOperations()
                    // shown bright, then fading after the burst
                    painter.setColor(-1).setStyle(Paint.Style.FILL).commit()
                    painter.setAlpha(fx.f(1f - smooth((et - 3.2f) / 1.4f))).commit()
                    writer.drawBitmap(trail, 0f, 0f, 260f, 260f, null)
                    painter.setColor(-1).commit()
                    painter.setColor(0).commit()
                }
            }),
            after = if (!s.egg) null else ({ state ->
                // the burst: sparks flying out of the place the ball popped
                val a0 = rf(state[A0])
                val start = (a0 - 1f + (s.eggDelay + 3f) + (clamp(0f, 1f, a0 * 1000f) * -1f + 1f) * 1e6f).toFloat()
                val p = FloatArray(4)
                impulse(1.6f, start) {
                    val parts = createParticles(
                        p,
                        arrayOf(rf(BURST_X).toArray(), rf(BURST_Y).toArray(), (rand() * 420f - 210f).toArray(), (rand() * 420f - 270f).toArray()),
                        60,
                    )
                    impulseProcess {
                        particlesLoop(
                            parts, null,
                            arrayOf(
                                (rf(p[0]) + rf(p[2]) * 0.016f).toArray(),
                                (rf(p[1]) + rf(p[3]) * 0.016f).toArray(),
                                (rf(p[2]) * 0.975f).toArray(),
                                (rf(p[3]) * 0.975f + 4.5f).toArray(),
                            ),
                        ) {
                            painter.setColor(0x55FF9640).setStyle(Paint.Style.FILL).commit()
                            drawCircle(p[0], p[1], 4.5f)
                            painter.setColor(heatColor(0.75f, true)).commit()
                            drawCircle(p[0], p[1], 2.2f)
                            painter.setColor(0xF2FFFFFF.toInt()).commit()
                            drawCircle((rf(p[0]) - 0.7f).toFloat(), (rf(p[1]) - 0.8f).toFloat(), 0.8f)
                        }
                    }
                }
            }),
        )
    }

    // ---- InkDef: the app's page, the gallery tile, the self-check

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        if (homeScreen) {
            // a generic refresh would give every tray the same document: put the right ones back right after
            Handler(Looper.getMainLooper()).postDelayed({ RollGame.pushAll(context.applicationContext) }, 500)
            return document(profile, RollSpec(has = false), true)
        }
        val egg = SystemClock.elapsedRealtime() - RollGame.pageEggAt < 6000
        return document(profile, RollSpec(has = true, egg = egg, heat = if (egg) 1f else 0f, streak = if (egg) 10 else 0, eggDelay = 0.6f), false)
    }

    override fun ink(context: Context) = pictureInk(RollSpec())
    override fun env(context: Context, t: Float) = envAt(t, 130f, 130f, 100f)

    fun envAt(t: Float, x: Float, y: Float, eggT: Float) = FloatArray(E.SIZE).also {
        it[E.BX] = x; it[E.BY] = y; it[E.TK] = 100f; it[E.ET] = eggT; it[E.T] = t; it[E.VIS] = 1f
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        val out = arrayListOf("покой" to envAt(10f, 130f, 130f, 100f), "наклон" to envAt(10f, 220f, 100f, 100f).also { it[E.TX] = 0.42f })
        for (e in listOf(0.3f, 1.2f, 2.2f, 2.8f, 3.1f, 3.5f, 4.2f)) out += "яйцо $e" to envAt(10f, 130f, 130f, e)
        return out
    }

    /** Home-screen taps: the document sends its tray's id and the ball's place and speed along. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        if (extra.size >= 4) RollGame.tapped(context, extra[0].toInt(), x, y, extra[1], extra[2], extra[3])
    }
}

/**
 * The app's side of «Перекат»: which tray holds the ball, the trays' order, sending each tray its
 * document, and the transfers (with the streak and the egg).
 */
object RollGame {
    const val ACTION_CELL = "n7.fidgetwidgets.lab.a.ROLL_CELL"
    private const val TAG = "LabRoll"
    private const val NEED = 10
    private const val WINDOW_MS = 4500L
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var busyUntil = 0L
    @Volatile var pageEggAt = -100000L

    private fun prefs(c: Context) = c.getSharedPreferences("lab_roll", Context.MODE_PRIVATE)
    fun reversed(c: Context) = prefs(c).getBoolean("reverse", false)
    fun setReversed(c: Context, v: Boolean) = prefs(c).edit().putBoolean("reverse", v).apply()
    private fun owner(c: Context) = prefs(c).getInt("owner", -1)

    /** The trays from left to right: in the order they were added (the user can turn it round on the page). */
    fun ids(c: Context): List<Int> {
        val ids = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, RollWidget::class.java)).sorted()
        return if (reversed(c)) ids.reversed() else ids
    }

    /** The trays left and right of [id]; with exactly two, the other one is on both sides. */
    private fun neighbours(ids: List<Int>, id: Int): Pair<Int?, Int?> {
        val i = ids.indexOf(id)
        if (i < 0) return null to null
        if (ids.size == 2) return ids[1 - i] to ids[1 - i]
        return ids.getOrNull(i - 1) to ids.getOrNull(i + 1)
    }

    private fun docs(c: Context) = WidgetEngine.useRemoteCompose(c) && Build.VERSION.SDK_INT >= 36

    private fun spec(c: Context, ids: List<Int>, id: Int, has: Boolean, sx: Float = 130f, sy: Float = 130f, v0: Float = 0f, enter: Boolean = false,
                     streak: Int = 0, egg: Boolean = false, eggDelay: Float = 1.1f): RollSpec {
        val (l, r) = neighbours(ids, id)
        return RollSpec(id, has, sx, sy, v0, enter, l != null, r != null, if (egg) 1f else (streak / NEED.toFloat()).coerceAtMost(1f), streak, egg, eggDelay)
    }

    /** Every tray its document: the ball where it was last seen, in its tray. */
    fun pushAll(c: Context) {
        val ids = ids(c)
        if (ids.isEmpty()) return
        var own = owner(c)
        if (own !in ids) { own = ids.first(); prefs(c).edit().putInt("owner", own).apply() }
        val p = prefs(c)
        for (id in ids) push(c, id, spec(c, ids, id, id == own, p.getFloat("x", 130f), p.getFloat("y", 130f), streak = 0))
    }

    fun removed(c: Context, gone: IntArray) {
        if (owner(c) in gone) prefs(c).edit().remove("owner").apply()
        handler.post { pushAll(c.applicationContext) }
    }

    fun push(c: Context, id: Int, s: RollSpec) {
        if (docs(c)) {
            try {
                val bytes = RollDef.document(WidgetEngine.profile(), s, true)
                val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
                document.setOnClickPendingIntent(
                    9190,
                    PendingIntent.getForegroundService(
                        c, 9101,
                        Intent(c, TapHapticService::class.java).setAction(TapHapticService.ACTION_INK).setData(Uri.parse("ink://lab_roll")),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    ),
                )
                AppWidgetManager.getInstance(c).updateAppWidget(id, document)
                Log.i(TAG, "tray $id: document ${bytes.size} bytes, ball ${s.has}, egg ${s.egg}")
                return
            } catch (t: Throwable) {
                Log.e(TAG, "tray $id: remote compose failed, classic picture instead", t)
            }
        }
        classic(c, id, s, RollDef.envAt(InkDef.now(), s.sx.coerceIn(30f, 230f), s.sy, 100f))
    }

    // ---- home-screen taps (documents)

    fun tapped(c: Context, id: Int, x: Float, y: Float, ax: Float, ay: Float, avx: Float) {
        InkWidgets.click(c, 140)
        val now = SystemClock.elapsedRealtime()
        if (id != owner(c) || now < busyUntil) return
        prefs(c).edit().putFloat("x", ax.coerceIn(30f, 230f)).putFloat("y", ay.coerceIn(30f, 230f)).apply()
        val ids = ids(c)
        val (left, right) = neighbours(ids, id)
        val nx = (x - 130f) / 130f
        val ny = (y - 130f) / 130f
        // a little wider than the document's own test (0.446): what the document lets out, the app must catch
        val dir = when {
            right != null && nx > 0.42f && nx > kotlin.math.abs(ny) - 0.04f -> 1
            left != null && -nx > 0.42f && -nx > kotlin.math.abs(ny) - 0.04f -> -1
            else -> 0
        }
        if (dir == 0) return
        val to = if (dir > 0) right!! else left!!
        val (t, v) = rollOut(ax, avx, dir)
        val p = prefs(c)
        val streak = if (now - p.getLong("last", 0L) < WINDOW_MS + (t * 1000).toLong()) p.getInt("streak", 0) + 1 else 1
        val egg = streak >= NEED
        busyUntil = now + (t * 1000).toLong() + if (egg) 6500L else 250L
        val enterX = if (dir > 0) -16f else 276f
        val v0 = (kotlin.math.abs(v).coerceIn(260f, 900f)) * dir
        val sy = ay.coerceIn(30f, 230f)
        val delay = ((t - 0.12f) * 1000).toLong().coerceAtLeast(0L)
        InkWidgets.buzz(c, buildList {
            add(Triple(t + 0.1f, 18L, 200))
            if (egg) { add(Triple(t + 1.1f, 2400L, 28)); add(Triple(t + 1.1f + 3f, 45L, 255)) }
        })
        handler.postDelayed({
            val ids2 = ids(c)
            p.edit().putInt("owner", to).putInt("streak", if (egg) 0 else streak).putLong("last", if (egg) 0L else SystemClock.elapsedRealtime())
                .putFloat("x", 130f).putFloat("y", sy).apply()
            push(c, to, spec(c, ids2, to, true, enterX, sy, v0, enter = true, streak = if (egg) NEED else streak, egg = egg))
            if (to != id) push(c, id, spec(c, ids2, id, false, streak = if (egg) NEED else streak))
            if (egg) handler.postDelayed({ coldBall(c, to) }, ((1.1f + RollDef.EGG_LEN) * 1000).toLong())
        }, delay)
    }

    /** After the egg: a new cold ball rolls in from the top-left corner. */
    private fun coldBall(c: Context, id: Int) {
        val ids = ids(c)
        if (id !in ids) return pushAll(c)
        prefs(c).edit().putInt("owner", id).putInt("streak", 0).putLong("last", 0L).apply()
        for (other in ids) push(c, other, if (other == id) spec(c, ids, id, true, -16f, 60f, 420f, enter = true) else spec(c, ids, other, false))
    }

    /** The leaving roll, played by the app with the document's own physics: how long until the ball is out of sight, and how fast. */
    private fun rollOut(ax: Float, avx: Float, dir: Int): Pair<Float, Float> {
        var x = ax; var v = avx; var tilt = 0f; var tv = 0f; var t = 3f / 60f
        val dt = 1f / 60f
        while (t < 2.5f) {
            tv += ((0.42f * dir - tilt) * 160f - tv * 15f) * dt
            tilt += tv * dt
            v += (tilt * RollDef.G - v * 1.3f) * dt
            x += v * dt
            if (dir > 0 && x < 30f) { x = 30f; v = kotlin.math.abs(v) * 0.5f }
            if (dir < 0 && x > 230f) { x = 230f; v = -kotlin.math.abs(v) * 0.5f }
            t += dt
            if (dir > 0 && x > 260f + RollDef.R) break
            if (dir < 0 && x < -RollDef.R) break
        }
        return t to v
    }

    // ---- the egg on the widget's page and on the home screen

    fun showEgg(c: Context) {
        pageEggAt = SystemClock.elapsedRealtime()
        val ids = ids(c)
        val own = owner(c)
        if (own !in ids) return
        busyUntil = SystemClock.elapsedRealtime() + 6000L
        val p = prefs(c)
        push(c, own, spec(c, ids, own, true, p.getFloat("x", 130f), p.getFloat("y", 130f), streak = NEED, egg = true, eggDelay = 0.6f))
        handler.postDelayed({ coldBall(c, own) }, ((0.6f + RollDef.EGG_LEN) * 1000).toLong())
    }

    // ---- older phones: pictures, a tap cell per sixteenth

    private val ballAt = HashMap<Int, FloatArray>()

    private fun classic(c: Context, id: Int, s: RollSpec, env: FloatArray) {
        val bmp = InkWidgets.picture(RollDef.pictureInk(s), env, RollDef.w, RollDef.h, 2f)
        val views = RemoteViews(c.packageName, R.layout.widget_crack)
        views.setImageViewBitmap(R.id.image, bmp)
        val cells = intArrayOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6, R.id.c7, R.id.c8, R.id.c9, R.id.c10, R.id.c11, R.id.c12, R.id.c13, R.id.c14, R.id.c15)
        cells.forEachIndexed { i, cell ->
            views.setOnClickPendingIntent(cell, PendingIntent.getBroadcast(c, 9102,
                Intent(c, RollWidget::class.java).setAction(ACTION_CELL).setData(Uri.parse("roll://$id/$i"))
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(InkWidgets.EXTRA_CELL, i),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        AppWidgetManager.getInstance(c).updateAppWidget(id, views)
    }

    fun cellTapped(c: Context, id: Int, cell: Int) {
        InkWidgets.click(c, 140)
        val now = SystemClock.elapsedRealtime()
        if (id != owner(c) || now < busyUntil) return
        val ids = ids(c)
        val (left, right) = neighbours(ids, id)
        val col = cell % 4
        val row = cell / 4
        val at = ballAt.getOrPut(id) { floatArrayOf(130f, 130f) }
        val dir = if (col == 3 && right != null) 1 else if (col == 0 && left != null) -1 else 0
        if (dir == 0) {
            // the ball rolls a little towards the tap
            at[0] = (at[0] + ((col + 0.5f) * 65f - at[0]) * 0.6f).coerceIn(30f, 230f)
            at[1] = (at[1] + ((row + 0.5f) * 65f - at[1]) * 0.6f).coerceIn(30f, 230f)
            classic(c, id, spec(c, ids, id, true), RollDef.envAt(InkDef.now(), at[0], at[1], 100f))
            return
        }
        val to = if (dir > 0) right!! else left!!
        val p = prefs(c)
        val streak = if (now - p.getLong("last", 0L) < WINDOW_MS) p.getInt("streak", 0) + 1 else 1
        val egg = streak >= NEED
        busyUntil = now + if (egg) 6500L else 1200L
        p.edit().putInt("owner", to).putInt("streak", if (egg) 0 else streak).putLong("last", if (egg) 0L else now).apply()
        val y0 = at[1]
        thread(name = "lab_roll") {
            val from = at[0]
            for (f in 1..5) { classic(c, id, spec(c, ids, id, true), RollDef.envAt(0f, from + (300f - from) * f / 5f, y0, 100f)); Thread.sleep(70) }
            classic(c, id, spec(c, ids, id, false), RollDef.envAt(0f, 130f, 130f, 100f))
            val sIn = spec(c, ids, to, true, streak = if (egg) NEED else streak, egg = egg)
            val start = if (dir > 0) -16f else 276f
            val end = if (dir > 0) 110f else 150f
            for (f in 1..7) { classic(c, to, sIn, RollDef.envAt(0f, start + (end - start) * f / 7f, y0, 100f)); Thread.sleep(70) }
            InkWidgets.click(c, 200)
            ballAt[to] = floatArrayOf(end, y0)
            if (egg) {
                val t0 = SystemClock.elapsedRealtime()
                while (true) {
                    val e = (SystemClock.elapsedRealtime() - t0) / 1000f
                    if (e > RollDef.EGG_LEN) break
                    classic(c, to, sIn, RollDef.envAt(0f, end, y0, e))
                    Thread.sleep(90)
                }
                ballAt[to] = floatArrayOf(130f, 130f)
                classic(c, to, spec(c, ids, to, true), RollDef.envAt(0f, 130f, 130f, 100f))
            }
        }
    }
}
