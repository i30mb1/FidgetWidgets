package n7.fidgetwidgets.toys

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.max
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ghost.GhostArt.BODY_W
import n7.fidgetwidgets.ghost.GhostArt.HB
import n7.fidgetwidgets.ghost.GhostArt.PAD
import n7.fidgetwidgets.ghost.GhostArt.SLICES
import n7.fidgetwidgets.ghost.GhostArt.TAIL
import n7.fidgetwidgets.ghost.GhostArt.U
import n7.fidgetwidgets.ghost.Ghosts
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window

/**
 * Glitch's visits to the five toys (the owner, 15.12.2026): he comes by himself to one nobody has touched for three minutes
 * (ghost/Visits.kt, [n7.fidgetwidgets.ghost.Come.BORED]) and becomes a part of it: the thing stuck in the jelly, the core of
 * the plasma ball, a ball of the cradle, the one who cannot keep his hands off the dominoes, a bather in the oil. He is of
 * the toy's own material. Left alone for [LEAVE] seconds he goes, and the document and the app agree on when.
 *
 * A toy that has him: two more numbers of the drawing, since he came ([X] `gt`) and since he began to go (`go`, below 0
 * while he stays), and one memory slot for the moment he came.
 */
object ToyGuest {
    /** Untouched this long, he goes; [OUT]: how long his going takes. */
    const val LEAVE = 60f
    const val OUT = 1.3f

    fun here(context: Context, def: InkDef) = Visits.at(context, def.key, def.provider)

    // ---- the document: [born] is the slot of the moment he came, the first frames of this document

    fun InkDoc.Memory.arrival(born: Int) = set(born, with(c) { v(born) + step(v(InkDoc.WARM) * -1f + 2.5f) * (clock - v(born)) - v(InkDoc.BACK) })

    /** How long he has been here, and since he began to go. */
    fun InkDoc.Values.times(born: Int): Array<RFloat> = with(c) {
        arrayOf(stored(clock - v(born) + back), stored(clock - max(v(InkDoc.EVT_AT), v(born)) + back - LEAVE))
    }

    // ---- the app's copy

    private val handler = Handler(Looper.getMainLooper())
    private val tokens = java.util.concurrent.ConcurrentHashMap<String, Any>()
    private val came = java.util.concurrent.ConcurrentHashMap<String, Float>()
    private val touched = java.util.concurrent.ConcurrentHashMap<String, Float>()

    private val leaving = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** He came or went ([Visits]): the toy's new document. He is counted from here, and goes home when nobody plays. */
    fun send(context: Context, def: InkDef) {
        if (here(context, def)) {
            val t = InkDef.now()
            came[def.key] = t; touched[def.key] = t
            leaving.remove(def.key)
            homeIn(context, def.key, LEAVE + OUT + 0.6f)
        }
        def.refresh(context)
    }

    /** Every tap on a toy: noted for his visits; he stays as long as it is played with. */
    fun touch(context: Context, def: InkDef) {
        Visits.touch(context, def.key)
        if (!here(context, def)) return
        // (the egg has already sent him home: one more tap does not keep him)
        if (leaving.containsKey(def.key)) return
        touched[def.key] = InkDef.now()
        homeIn(context, def.key, LEAVE + OUT + 0.6f)
    }

    /** The egg blew him out: home in [sec], when he has flown off, whatever is tapped meanwhile. */
    fun farewell(context: Context, def: InkDef, sec: Float) {
        if (!here(context, def)) return
        leaving[def.key] = true
        homeIn(context, def.key, sec)
    }

    private fun homeIn(context: Context, key: String, sec: Float) {
        val app = context.applicationContext
        val token = tokens.getOrPut(key) { Any() }
        handler.removeCallbacksAndMessages(token)
        val setAt = System.currentTimeMillis()
        handler.postAtTime({ if (Visits.at(app, key)) Visits.homeWhenDue(app, setAt, (sec * 1000).toLong()) }, token, SystemClock.uptimeMillis() + (sec * 1000).toLong())
    }

    /** The egg blew him out at [blown] (its [et]), or he has gone by himself: the toy's own thing is back in its place. */
    fun gone(et: X, blown: Float, go: X): X = max(window(et, blown, 90f), step(go - OUT))

    /** The two numbers for a picture: [live] = it is drawn frame by frame (the service), else he is simply there. */
    fun env(def: InkDef, t: Float, live: Boolean = false): FloatArray {
        if (!live) return floatArrayOf(maxOf(3f, t % 600f), -1f)
        val from = came.getOrPut(def.key) { t }
        return floatArrayOf(t - from, t - maxOf(from, touched[def.key] ?: from) - LEAVE)
    }
}

/** A toy he visits: named moments of his visit, for the debug self-check (`AdventCheck --es guest <key>`). */
interface ToyHost { fun guestSamples(): List<Pair<String, FloatArray>> }

/** [this] with a guest's two numbers after it ([ToyGuest]), for a toy's samples. */
fun FloatArray.guest(gt: Float = 100f, go: Float = -1f) = this + floatArrayOf(gt, go)

/**
 * Glitch with a face that plays, for a toy: ([x], [y]) = the top of his head's centre, [s] times his size, in [look].
 * [glitch] 0..1 scatters his lines; [hair] 0..1 stands them apart; [gx], [gy] -1..1: where he looks; [squeeze] 1: his eyes
 * are screwed up; [mouth] 0 (a line) .. 1 (wide open); [alpha]: his body; [tail] 0..1: the bars below; [face] off: a
 * reflection.
 */
fun Ink.toyGhost(
    look: Int, x: X, y: X, s: X, t: X, deg: X? = null, sy: X = s, glitch: X = k(0f), hair: X = k(0f), gx: X = k(0f), gy: X = k(0f),
    squeeze: X = k(0f), mouth: X = k(0f), alpha: X? = null, tail: X? = null, face: Boolean = true,
) {
    val art = GhostArt.look(look)
    at(x, y, deg, s, sy) {
        val bars: Ink.() -> Unit = {
            for (n in 3 downTo 0) {
                val b = art.bars[0][n]
                at(sin(t * 3.2f - n * 0.9f) * (U * 0.1f * (n + 1)) + sin(t * 61f + n * 5.1f) * (U * 0.7f) * glitch + (TAIL[n] - 0.6f) * U * 0.2f, hair * (n * U * 0.14f) + (HB + 0.12f + n * 0.3f) * U) {
                    image(b.bmp, b.enc, -b.w / 2f, -PAD, b.w, b.h, alpha)
                }
            }
        }
        if (tail == null) bars() else at(k(0f), (1f - tail) * -(HB * U * 0.4f), null, k(1f), tail) { bars() }
        for (i in 0 until SLICES) {
            val sl = art.slices[0][i]
            at(sin(t * 61f + i * 7.3f) * (U * 0.8f) * glitch + hair * sin(t * 47f + i * 2.9f) * (U * 0.10f), hair * (-(SLICES - 1 - i) * U * 0.13f)) { image(sl.bmp, sl.enc, -BODY_W / 2f, sl.y0, sl.w, sl.h, alpha) }
        }
        if (face) at(k(0f), hair * (-3f * U * 0.13f)) { toyFace(look, t, gx, gy, squeeze, mouth) }
    }
}

/** His face alone, in his own units (the head's top at 0): for the ball of oil he turns into, too. */
fun Ink.toyFace(look: Int, t: X, gx: X = k(0f), gy: X = k(0f), squeeze: X = k(0f), mouth: X = k(0f)) {
    val eye = Ghosts.eye(look)
    val glint = Ghosts.glint(look)
    val ew = U * 0.24f
    val eh = U * 0.42f
    val open = 1f - window((t + 1f) % 3.9f, 0f, 0.14f) * 0.85f
    at(gx * (U * 0.17f), gy * (U * 0.15f)) {
        only(1f - squeeze) {
            for (side in listOf(-1f, 1f)) {
                val ex = side * U * 0.38f
                box(k(ex - ew / 2f), open * (-eh / 2f) + U * 1.05f, k(ew), open * eh, 6f, eye)
                circle(gx * (ew * 0.2f) + (ex - ew * 0.12f), gy * (eh * 0.15f) + (U * 1.05f - eh * 0.18f), k(ew * 0.22f), glint)
            }
        }
        // screwed up: > <
        only(squeeze) {
            for (side in listOf(-1f, 1f)) {
                val ex = side * U * 0.38f
                line(k(ex + side * ew * 0.62f), k(U * 0.9f), k(ex - side * ew * 0.5f), k(U * 1.05f), 4.6f, eye)
                line(k(ex - side * ew * 0.5f), k(U * 1.05f), k(ex + side * ew * 0.62f), k(U * 1.2f), 4.6f, eye)
            }
        }
        val mw = clamp01(mouth) * (U * 0.1f) + U * 0.18f
        box(mw * -0.5f, k(U * 1.4f), mw, clamp01(mouth) * (U * 0.26f) + U * 0.06f, 5f, eye)
    }
}

/** What he says, centred on ([x], [y]), shown while [on]. */
fun Ink.toySay(text: String, x: X, y: X, on: X) = only(on) {
    at(x, y) {
        val wide = text.length * 7.4f + 20f
        box(-wide / 2f, -13f, wide, 26f, 13f, 0xF2F1EFE9.toInt())
        words(text, 0f, 2.6f, 13f, 0xFF111111.toInt(), anchor = 0f, bold = true)
    }
}
