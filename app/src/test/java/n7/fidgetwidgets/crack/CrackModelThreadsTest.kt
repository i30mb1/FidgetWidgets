package n7.fidgetwidgets.crack

import org.junit.Assert.assertEquals
import org.junit.Test

/** The picture is drawn on its own thread while taps land: the list being drawn must not change under it (Play, 1.12). */
class CrackModelThreadsTest {
    private fun glass() = CrackModel(CrackModel.GLASS).apply {
        tap(40f, 50f, 0f); tap(120f, 200f, 1f); tap(200f, 90f, 2f)
    }

    @Test fun aTapWhileTheCracksAreDrawn() {
        val m = glass()
        var drawn = 0
        m.hits.forEach { if (drawn++ == 0) m.tap(60f, 220f, 3f) }
        assertEquals("the frame shows the cracks it began with", 3, drawn)
        assertEquals("the next one shows the new crack too", 4, m.hits.size)
    }

    @Test fun glitchTakesACrackWhileTheCracksAreDrawn() {
        val m = glass()
        var drawn = 0
        m.hits.forEach { if (drawn++ == 0) m.takeLast(3f) }
        assertEquals(3, drawn)
        assertEquals(2, m.hits.size)
    }

    @Test fun theSheetIsClearedWhileTheCracksAreDrawn() {
        val m = CrackModel(CrackModel.GLASS)
        repeat(CrackModel.GLASS_HITS) { m.tap(20f + it * 28f, 60f, it.toFloat()) }
        var drawn = 0
        m.hits.forEach { if (drawn++ == 0) m.settle(60f) }
        assertEquals(CrackModel.GLASS_HITS, drawn)
        assertEquals(0, m.hits.size)
    }
}
