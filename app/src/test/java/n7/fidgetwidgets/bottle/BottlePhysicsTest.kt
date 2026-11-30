package n7.fidgetwidgets.bottle

import org.junit.Assert.assertTrue
import org.junit.Test

class BottlePhysicsTest {
    private fun line(level: BottlePhysics.Level = BottlePhysics.Level.NORMAL): String = buildString {
        var s = 0f
        while (s <= 420f) {
            append(when (BottlePhysics.flick(s, 0f, level).outcome) {
                BottlePhysics.Outcome.STAND -> '#'
                BottlePhysics.Outcome.CAP -> 'C'
                BottlePhysics.Outcome.FALL -> '.'
            })
            s += 4f
        }
    }

    @Test fun thereIsAWindowForEachTrick() {
        val l = line()
        println("strength 0..420: $l")
        // A single flip that a person can hit, a narrow cap, and a harder double flip.
        val stands = Regex("#+").findAll(l).map { it.value.length }.toList()
        assertTrue("two stand windows (single and double flip): $stands", stands.size >= 2)
        assertTrue("the single flip window is not a pin-prick: $stands", stands.first() * 4 >= 16)
        assertTrue("there is a cap window", l.contains('C'))
        assertTrue("still a challenge: most throws fail", l.count { it == '.' } > l.length * 0.4)
    }

    @Test fun easierLevelsHaveWiderWindows() {
        val counts = BottlePhysics.Level.entries.map { level ->
            val l = line(level)
            println("${level.title.padEnd(7)} $l")
            l.count { it == '#' }
        }
        assertTrue("easy > normal > hard: $counts", counts[0] > counts[1] && counts[1] > counts[2])
    }
}
