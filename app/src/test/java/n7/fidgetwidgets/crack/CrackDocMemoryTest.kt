package n7.fidgetwidgets.crack

import androidx.compose.remote.core.operations.Utils
import androidx.compose.remote.core.operations.utilities.AnimatedFloatExpression
import androidx.compose.remote.core.operations.utilities.NanMap
import androidx.compose.remote.creation.Rc
import androidx.compose.remote.creation.profile.RcPlatformProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The memory of the «Трещины» document played without a phone: the real formulas, frame by frame, the way the player runs
 * them (every slot from the previous frame's values, like debug DocSim), with a clock and a finger the test moves. Checks
 * Glitch's visit (a tap near him calls him out and cracks nothing; taps elsewhere crack; a break sends him away) and the
 * cracks a new document is given.
 */
class CrackDocMemoryTest {
    /** A tiny player for [CrackScene.memory]: the finger is in card units (unit 1, origin 0). */
    private class Sim(material: Int, start: CrackScene.Start = CrackScene.Start()) {
        val mem = CrackScene.memory(RcPlatformProfiles.WIDGETS_V6, material, start)
        private val slotOf = HashMap<Int, Int>().apply { mem.state.forEachIndexed { i, id -> put(Utils.idFromNan(id), i) } }
        private val clockId = Utils.idFromNan(mem.clock.single())
        private val touchX = Utils.idFromNan(Rc.Touch.POSITION_X)
        private val touchY = Utils.idFromNan(Rc.Touch.POSITION_Y)
        private val touchT = Utils.idFromNan(Rc.Touch.TOUCH_EVENT_TIME)
        private val exp = AnimatedFloatExpression()
        var vals = FloatArray(mem.state.size)
        var t = 100f
        private var fx = 0f; private var fy = 0f; private var evt = 0f

        private fun resolve(v: Float): Float {
            if (!v.isNaN() || AnimatedFloatExpression.isMathOperator(v) || NanMap.isDataVariable(v)) return v
            val id = Utils.idFromNan(v)
            slotOf[id]?.let { return vals[it] }
            return when (id) {
                clockId -> t; touchX -> fx; touchY -> fy; touchT -> evt
                else -> error("unknown value id $id")
            }
        }

        fun frame() {
            t += 1f / 30f
            vals = FloatArray(vals.size) { i ->
                val eq = mem.f[i] ?: floatArrayOf(mem.state[i])
                val sub = FloatArray(eq.size) { resolve(eq[it]) }
                exp.eval(sub, sub.size)
            }
        }
        fun run(seconds: Float) = repeat((seconds * 30f).toInt()) { frame() }
        fun tap(x: Float, y: Float) { fx = x; fy = y; evt = t + 0.0001f; run(0.4f) }
        operator fun get(slot: Int) = vals[slot]
        val items get() = mem.f.sumOf { it?.size ?: 1 }
    }

    private val spot = CrackGuest.Spot(150f, 150f, CrackGuest.OWN)
    private fun guestSim(material: Int, seeds: List<FloatArray> = emptyList(), at: Float = 0f, outAt: Float? = null) =
        Sim(material, CrackScene.Start(seeds, CrackScene.Guest(spot, at, outAt)))
    private fun Sim.gt(material: Int) = t - this[CrackScene.guestSlots(material).g0]
    private fun Sim.outAt(material: Int) = CrackGuest.PEEK_MAX - this[CrackScene.guestSlots(material).outK]

    @Test fun formulasFitAndTheMemoryStaysLight() {
        for (m in 0..2) {
            val plain = Sim(m)
            val visit = guestSim(m, seeds = List(5) { floatArrayOf(40f + it * 30f, 60f, 5f) })
            println("material $m: ${plain.mem.state.size} slots, load ${plain.mem.state.size * plain.items} plain, ${visit.mem.state.size * visit.items} with a visit and kept cracks")
            assertEquals(62, visit.mem.state.size)
            assertTrue(visit.mem.f.all { (it?.size ?: 1) <= 32 })
        }
    }

    @Test fun keptCracksComeBackOnTheSecondFrame() {
        for (m in 0..2) {
            val seeds = listOf(floatArrayOf(90f, 100f, 12f), floatArrayOf(160f, 140f, 3f))
            val s = Sim(m, CrackScene.Start(seeds))
            s.run(0.2f)
            assertEquals(2f, s[CrackScene.SLOT_N], 0f)
            assertEquals(90f, s[CrackScene.hitSlot(0)], 0.01f)
            assertEquals(140f, s[CrackScene.hitSlot(1) + 1], 0.01f)
            // "when" stays 0: long ago, fully grown
            assertEquals(0f, s[CrackScene.hitSlot(0) + 2], 0f)
            s.run(0.5f)
            s.tap(60f, 200f)
            assertEquals("a tap after the kept ones goes to the next slot", 3f, s[CrackScene.SLOT_N], 0f)
            assertEquals(60f, s[CrackScene.hitSlot(2)], 0.01f)
        }
    }

    @Test fun aTapNearHimCallsHimOutAndCracksNothing() {
        for (m in 0..2) {
            val s = guestSim(m)
            s.run(5f)
            assertEquals("not out yet", CrackGuest.PEEK_MAX, s.outAt(m), 0.01f)
            val tapAt = s.gt(m)
            s.tap(162f, 140f)
            assertEquals("material $m: no crack under him", 0f, s[CrackScene.SLOT_N], 0f)
            assertEquals("material $m: he comes out at the tap", tapAt, s.outAt(m), 0.1f)
            // taps elsewhere crack as usual
            s.tap(60f, 200f)
            assertEquals(1f, s[CrackScene.SLOT_N], 0f)
            // once he is out, a tap there is an ordinary crack again
            s.run(1f)
            s.tap(150f, 150f)
            assertEquals(2f, s[CrackScene.SLOT_N], 0f)
            assertEquals("the second tap did not move his time", tapAt, s.outAt(m), 0.1f)
        }
    }

    @Test fun aTapBeforeHisEyesAreInBringsHimOutWhenTheyAre() {
        val s = guestSim(CrackModel.GLASS)
        s.run(0.5f)
        s.tap(150f, 150f)
        assertEquals(CrackGuest.PEEK0, s.outAt(CrackModel.GLASS), 0.01f)
        assertEquals(0f, s[CrackScene.SLOT_N], 0f)
    }

    @Test fun aDocumentSentMidVisitCarriesOn() {
        val s = guestSim(CrackModel.ICE, at = 34f, outAt = 33f)
        s.run(1f)
        assertEquals("the visit's clock runs from the document's start", 1f, s.gt(CrackModel.ICE), 0.1f)
        assertEquals(33f, CrackGuest.out(33f) - s[CrackScene.guestSlots(CrackModel.ICE).outK], 0.01f)
        // he is out already: a tap at him cracks the ice
        s.tap(150f, 150f)
        assertEquals(1f, s[CrackScene.SLOT_N], 0f)
    }

    @Test fun aBreakDuringTheVisitSendsHimAway() {
        val g = CrackModel.GLASS
        val s = guestSim(g)
        s.run(3f)
        val peek = CrackScene.guestSlots(g).peek
        assertEquals(1f, s[peek], 0f)
        // five in one spot (away from him) punches through: the egg
        repeat(5) { s.tap(50f, 210f) }
        s.run(0.2f)
        // the drawing hides him for good: a break or an egg came after the visit began
        assertTrue("the egg is seen as after the visit's start", s[CrackScene.SLOT_EGG_AT] > s[CrackScene.guestSlots(g).g0])
        // a tap at his place during the egg does not crack (he is not drawn, the app sends him home once it is over)
        val n = s[CrackScene.SLOT_N]
        s.tap(150f, 150f)
        assertEquals(n, s[CrackScene.SLOT_N], 0f)
    }

    @Test fun anOldBreakDoesNotCount() {
        // never set (0) and moved back an hour at the clock's turn: still before the visit
        val g = guestSim(CrackModel.ICE)
        g.run(1f)
        assertTrue(g[CrackScene.SLOT_PHASE_AT] < g[CrackScene.guestSlots(CrackModel.ICE).g0])
    }

    @Test fun withoutAVisitEveryTapCracks() {
        for (m in 0..2) {
            val s = Sim(m)
            s.run(1f)
            s.tap(150f, 150f)
            s.tap(100f, 120f)
            assertEquals(2f, s[CrackScene.SLOT_N], 0f)
        }
    }
}
