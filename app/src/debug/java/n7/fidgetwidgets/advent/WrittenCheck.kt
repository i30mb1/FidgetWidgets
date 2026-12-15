package n7.fidgetwidgets.advent

import androidx.compose.remote.core.operations.Utils
import androidx.compose.remote.core.operations.utilities.AnimatedFloatExpression
import n7.fidgetwidgets.ink.DocFx
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.eval
import kotlin.math.abs

/**
 * The document's drawing formulas, as [DocFx] wrote them (several steps in one), against the same numbers worked out by the app:
 * each is played by the player's own evaluator, with what it reads taken from the app's side. So the two variants of a widget
 * cannot drift apart when the writing changes.
 */
class WrittenCheck {
    private class One(val x: X, val rpn: FloatArray?)
    private val made = LinkedHashMap<Int, One>()
    /** One id handed in for two numbers from outside: what it is worth in a sample is not known. */
    private val twice = HashSet<Int>()
    /** Numbers from outside that this document holds as plain ones (the farm's overtime is a picture-only number, 0 there). */
    private val fixed = HashMap<Int, Float>()

    fun <T> during(build: () -> T): T {
        DocFx.spy = { x, rpn, id -> if (!id.isNaN()) { if (x is V) fixed[x.slot] = id } else {
            val key = Utils.idFromNan(id)
            val was = made[key]
            if (was != null && x is V && was.x is V && (was.x as V).slot != x.slot) twice += key
            made[key] = One(x, rpn?.copyOf())
        } }
        try { return build() } finally { DocFx.spy = null }
    }

    /** How many formulas were compared, and the first that differs. */
    fun compare(samples: List<Pair<String, FloatArray>>): Pair<Int, String?> {
        val exp = AnimatedFloatExpression()
        var n = 0
        for ((name, env0) in samples) {
            val env = env0.copyOf(maxOf(env0.size, 32))
            for ((slot, v) in fixed) env[slot] = v
            for ((id, one) in made) {
                val rpn = one.rpn ?: continue
                if (rpn.size > 32) return n to "#$id is ${rpn.size} long"
                var known = true
                val sub = FloatArray(rpn.size) {
                    val v = rpn[it]
                    if (!v.isNaN() || AnimatedFloatExpression.isMathOperator(v)) v else {
                        val from = Utils.idFromNan(v)
                        val src = made[from]
                        if (src == null || from in twice) { known = false; 0f } else src.x.eval(env)
                    }
                }
                if (one.x is V || !known) continue
                val want = one.x.eval(env)
                val got = exp.eval(sub, sub.size)
                n++
                if (!(abs(got - want) <= 0.002f + abs(want) * 0.0005f)) return n to "'$name' #$id: $got, not $want (${rpn.size} long: ${rpn.indices.joinToString(" ") { if (sub[it].isNaN()) "op" + (Utils.idFromNan(sub[it]) and 0xFF) else sub[it].toString() + (if (rpn[it].isNaN()) "<" + Utils.idFromNan(rpn[it]) else "") }})"
            }
        }
        return n to null
    }
}
