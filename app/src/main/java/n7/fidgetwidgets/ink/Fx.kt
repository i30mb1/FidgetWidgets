package n7.fidgetwidgets.ink

import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.pow
import androidx.compose.remote.creation.sin
import java.util.IdentityHashMap

/**
 * A number that changes with time, written once and run two ways: as a formula inside the Remote
 * Compose document (the launcher works it out every frame), or worked out by the app for the
 * classic picture. The advent calendar's scene and its 31 easter eggs are drawn with these, so
 * both variants of the widget look the same and nothing is written twice.
 */
sealed class X {
    /** Its value in the last picture drawn and that picture's number ([eval]). */
    @JvmField internal var memo = 0L

    operator fun plus(o: X): X = Bin(ADD, this, o)
    operator fun plus(o: Float): X = if (o == 0f) this else Bin(ADD, this, K(o))
    operator fun minus(o: X): X = Bin(SUB, this, o)
    operator fun minus(o: Float): X = if (o == 0f) this else Bin(ADD, this, K(-o))
    operator fun times(o: X): X = Bin(MUL, this, o)
    operator fun times(o: Float): X = if (o == 1f) this else Bin(MUL, this, K(o))
    operator fun div(o: X): X = Bin(DIV, this, o)
    operator fun div(o: Float): X = Bin(MUL, this, K(1f / o))
    operator fun rem(o: Float): X = Bin(MOD, this, K(o))
    operator fun unaryMinus(): X = this * -1f
    operator fun plus(o: Int): X = plus(o.toFloat())
    operator fun minus(o: Int): X = minus(o.toFloat())
    operator fun times(o: Int): X = times(o.toFloat())

    companion object {
        const val ADD = 0
        const val SUB = 1
        const val MUL = 2
        const val DIV = 3
        const val MOD = 4
        const val MIN = 5
        const val MAX = 6
        const val POW = 7
        const val SIN = 10
        const val COS = 11
        const val ABS = 12
        const val FLOOR = 13
    }
}

/** A plain number. */
class K(val v: Float) : X()

/** A number from outside: the egg's time, the clock, the days left (see [Env]). */
class V(val slot: Int) : X()

class Bin(val op: Int, val a: X, val b: X) : X()
class Un(val op: Int, val a: X) : X()
class Clamp(val a: X, val lo: Float, val hi: Float) : X()

operator fun Float.plus(x: X): X = x + this
operator fun Float.minus(x: X): X = x * -1f + this
operator fun Float.times(x: X): X = x * this
fun k(v: Float): X = K(v)
fun k(v: Int): X = K(v.toFloat())

fun sin(x: X): X = Un(X.SIN, x)
fun cos(x: X): X = Un(X.COS, x)
fun abs(x: X): X = Un(X.ABS, x)
fun floor(x: X): X = Un(X.FLOOR, x)
fun min(a: X, b: X): X = Bin(X.MIN, a, b)
fun max(a: X, b: X): X = Bin(X.MAX, a, b)
fun min(a: X, b: Float): X = Bin(X.MIN, a, K(b))
fun max(a: X, b: Float): X = Bin(X.MAX, a, K(b))
fun pow(a: X, b: X): X = Bin(X.POW, a, b)
fun pow(a: Float, b: X): X = Bin(X.POW, K(a), b)
fun clamp(x: X, lo: Float, hi: Float): X = Clamp(x, lo, hi)
fun clamp01(x: X): X = Clamp(x, 0f, 1f)
/** 1 once [x] is above 0, else 0 (a sharp step). */
fun step(x: X): X = Clamp(x * 1000f, 0f, 1f)
/** 1 while [a] < [t] < [b]. */
fun window(t: X, a: Float, b: Float): X = step(t - a) * step(b - t)
fun smooth(x: X): X { val t = clamp01(x); return t * t * (3f - t * 2f) }
fun easeOut(x: X): X { val u = 1f - clamp01(x); return 1f - u * u * u }
fun easeIn(x: X): X { val t = clamp01(x); return t * t * t }
/** A spring's wobble: starts at 0, swings, dies away; 0 before [t] reaches 0. */
fun spring(t: X, freq: Float, damp: Float): X = pow(2.7182817f, max(t, 0f) * -damp) * sin(t * freq) * step(t)   // max: a time below 0 must not blow the power up (infinity times 0 is not a number, and the home screen shows an error for it)
fun lerp(a: X, b: X, u: X): X = a + (b - a) * u
fun lerp(a: Float, b: Float, u: X): X = u * (b - a) + a
/** Goes up from 0 to 1 over [a]..[b] and back down over [c]..[d]. */
fun bump(t: X, a: Float, b: Float, c: Float, d: Float): X = smooth((t - a) / (b - a)) * (1f - smooth((t - c) / (d - c)))

/** The numbers from outside. */
object Env {
    const val ET = 0      // seconds into the easter egg (large when none is playing)
    const val T = 1       // seconds since the widget started
    const val DAYS = 2    // whole days left to the New Year (today not counted)
    const val HH = 3      // what is left of today
    const val MM = 4
    const val SS = 5
    const val OT = 6      // seconds since today's door was opened (below 0: still shut)
    const val HT = 7      // seconds since the gift was last poked
    const val SIZE = 8

    val et = V(ET)
    val t = V(T)
    val days = V(DAYS)
    val hh = V(HH)
    val mm = V(MM)
    val ss = V(SS)
    val ot = V(OT)
    val ht = V(HT)
}

/** The debug self-check turns this on: a formula that gives infinity or "not a number" then fails loudly. */
object Strict { @Volatile var on = false }

/** Works an [X] out in the app, for the classic picture. */
fun X.eval(env: FloatArray, frame: Int = 0): Float {
    if (this is K) return v
    if (this is V) return env[slot]
    // one picture = one [frame] number: a formula many places share is worked out once in it, as the document does
    // (the number and its frame in one Long, so another thread drawing the same formula never leaves half of it)
    if (frame != 0) { val m = memo; if ((m ushr 32).toInt() == frame) return Float.fromBits(m.toInt()) }
    val r = eval0(env, frame)
    if (frame != 0) memo = (frame.toLong() shl 32) or (r.toRawBits().toLong() and 0xFFFFFFFFL)
    if (Strict.on && (r.isNaN() || r.isInfinite())) error("a formula gives $r")
    return r
}

private fun X.eval0(env: FloatArray, frame: Int): Float = when (this) {
    is K -> v
    is V -> env[slot]
    is Clamp -> a.eval(env, frame).coerceIn(lo, hi)
    is Un -> {
        val x = a.eval(env, frame)
        when (op) {
            X.SIN -> kotlin.math.sin(x)
            X.COS -> kotlin.math.cos(x)
            X.ABS -> kotlin.math.abs(x)
            else -> kotlin.math.floor(x)
        }
    }
    is Bin -> {
        val x = a.eval(env, frame)
        val y = b.eval(env, frame)
        when (op) {
            X.ADD -> x + y
            X.SUB -> x - y
            X.MUL -> x * y
            X.DIV -> if (y == 0f) 0f else x / y
            X.MOD -> x - y * kotlin.math.floor(x / y)
            X.MIN -> kotlin.math.min(x, y)
            X.MAX -> kotlin.math.max(x, y)
            else -> Math.pow(x.toDouble(), y.toDouble()).toFloat()
        }
    }
}

/** Turns [X]es into the document's formulas, each worked out once per frame and shared. */
class DocFx(private val c: RemoteComposeContextAndroid, private val vars: Array<RFloat>) {
    private val made = IdentityHashMap<X, RFloat>()
    /** How many formulas the drawing has asked for so far (a document holds only so many: see InkDoc). */
    val count get() = made.size

    /** The value to hand to a drawing call: a plain number, or the id of a formula. */
    fun f(x: X): Float = if (x is K) x.v else r(x).toFloat()

    fun r(x: X): RFloat = made.getOrPut(x) {
        with(c) {
            val out: RFloat = when (x) {
                is K -> { check(!x.v.isNaN() && !x.v.isInfinite()) { "a formula holds a number that is not a number" }; rf(x.v) }
                is V -> vars[x.slot]
                is Clamp -> clamp(x.lo, x.hi, r(x.a))
                is Un -> when (x.op) {
                    X.SIN -> sin(r(x.a))
                    X.COS -> cos(r(x.a))
                    X.ABS -> abs(r(x.a))
                    else -> floor(r(x.a))
                }
                is Bin -> {
                    val a = r(x.a)
                    val b = x.b
                    if (b is K) check(!b.v.isNaN() && !b.v.isInfinite()) { "a formula holds a number that is not a number (op ${x.op})" }
                    if (b is K) when (x.op) {
                        X.ADD -> a + b.v
                        X.SUB -> a - b.v
                        X.MUL -> a * b.v
                        X.DIV -> a / b.v
                        X.MOD -> a - floor(a / b.v) * b.v          // never below 0, as in the picture (a plain % keeps the sign)
                        X.MIN -> min(a, rf(b.v))
                        X.MAX -> max(a, rf(b.v))
                        else -> pow(a, b.v)
                    } else {
                        val rb = r(b)
                        when (x.op) {
                            X.ADD -> a + rb
                            X.SUB -> a - rb
                            X.MUL -> a * rb
                            X.DIV -> { val some = clamp(0f, 1f, abs(rb) * 1e30f); a / (rb - some + 1f) * some }   // a / 0 is 0, as in the picture
                            X.MOD -> a - floor(a / rb) * rb
                            X.MIN -> min(a, rb)
                            X.MAX -> max(a, rb)
                            else -> pow(a, rb)
                        }
                    }
                }
            }
            if (x is V) out else rf(out.toFloat())
        }
    }
}
