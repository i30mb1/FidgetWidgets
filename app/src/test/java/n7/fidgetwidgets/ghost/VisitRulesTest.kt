package n7.fidgetwidgets.ghost

import n7.fidgetwidgets.ghost.Visits.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Glitch goes visiting tic-tac-toe and when he comes back (ghost/Visits.kt). */
class VisitRulesTest {

    /** Plays finished games through [Rules.count] the way the app sees them: (game number, lost). Returns the losses after each. */
    private fun play(vararg games: Pair<Int, Boolean>): List<Int> {
        var last = -1; var kept = 0
        return games.map { (game, lost) -> Rules.count(last, kept, game, lost).also { kept = it.first; last = game }.second }
    }

    @Test fun heIsOnHisPageBeforeAnyWidgetIsPlaced() {
        // a new person opens his page: no widget of his stands anywhere, and he must be there, whatever was left from before
        assertTrue(Rules.inside(placed = false, away = "", peeking = false, here = false))
        assertTrue(Rules.inside(placed = false, away = "water", peeking = true, here = false))
        assertTrue(Rules.inside(placed = true, away = "", peeking = false, here = true))
        assertFalse(Rules.inside(placed = true, away = "", peeking = false, here = false))
        assertFalse(Rules.inside(placed = true, away = "water", peeking = false, here = true))
    }

    @Test fun threeLossesInARowCallHim() {
        assertEquals(listOf(1, 2, 3), play(1 to true, 2 to true, 3 to true))
    }

    @Test fun aWinOrATieEndsTheRun() {
        assertEquals(listOf(1, 2, 0, 1), play(1 to true, 2 to true, 3 to false, 4 to true))
    }

    @Test fun theSameGameIsCountedOnce() {
        // two taps after the same lost game (the first deals a new one, a quick second one may still bring the old number)
        assertEquals(listOf(1, 1, 2), play(1 to true, 1 to true, 2 to true))
    }

    @Test fun afterHeCameTheCountStartsAgain() {
        assertEquals(listOf(1, 2, 3, 1, 2, 3), play(1 to true, 2 to true, 3 to true, 4 to true, 5 to true, 6 to true))
    }

    private val min = 60_000L
    private val now = 100 * 60 * min

    @Test fun goesOftenWhenLeftAlone() {
        assertTrue(Rules.goes(now, 14, ghostTap = now - 4 * min, gameTap = now - 2 * min, since = now - 11 * min))
    }

    @Test fun staysWhileTouchedOrPlayed() {
        assertFalse("he was just touched", Rules.goes(now, 14, now - min, now - 5 * min, 0L))
        assertFalse("the game is being played", Rules.goes(now, 14, now - 5 * min, now - 20_000L, 0L))
    }

    @Test fun everyTwoMinutes() {
        assertFalse(Rules.goes(now, 14, now - 5 * min, now - 5 * min, since = now - 90_000L))
        assertTrue(Rules.goes(now, 14, now - 5 * min, now - 5 * min, since = now - 2 * min - 10_000L))
    }

    @Test fun goesWhereHeHasNotBeenTheLongest() {
        assertEquals("useless", Rules.pick(listOf("tictac" to now - 4 * min, "useless" to now - 30 * min)))
        assertEquals("tictac", Rules.pick(listOf("tictac" to 0L, "useless" to now - 30 * min)))      // never been there
        assertEquals("tictac", Rules.pick(listOf("tictac" to 0L, "useless" to 0L)))                    // equals: the first
        assertEquals(null, Rules.pick(emptyList()))
    }

    @Test fun sleepsAtNight() {
        for (hour in listOf(23, 0, 3, 7)) assertFalse("hour $hour", Rules.goes(now, hour, 0L, 0L, 0L))
        for (hour in listOf(8, 12, 22)) assertTrue("hour $hour", Rules.goes(now, hour, 0L, 0L, 0L))
    }

    @Test fun goesWhereYouPlay() {
        // at home: he comes
        assertEquals("tower", Rules.goes(now, "tower", "", 0L))
        // visiting mines nobody played for 3 minutes, you lose at the tower: he moves
        assertEquals("tower", Rules.goes(now, "tower", "mines", now - 3 * min))
        // mines being played a moment ago: he stays where he helps
        assertEquals("", Rules.goes(now, "tower", "mines", now - 30_000L))
        // at the water he waits for a glass
        assertEquals("", Rules.goes(now, "tower", "water", 0L))
        // already there
        assertEquals("", Rules.goes(now, "tower", "tower", 0L))
    }

    @Test fun restsAtHomeBetweenVisits() {
        assertFalse(Rules.goes(now, 14, now - 5 * min, now - 5 * min, since = now - 3 * min, homeAt = now - 20_000L))
        assertTrue(Rules.goes(now, 14, now - 5 * min, now - 5 * min, since = now - 3 * min, homeAt = now - 60_000L))
    }

    @Test fun helpTakesHimFromAVisitNobodyTouched() {
        // on his own in the bubbles a minute ago, nobody has touched him there: a lost tower game takes him at once
        assertEquals("tower", Rules.goes(now, "tower", "bubbles", hereTap = now - 10 * min, since = now - min))
        // but not from a game you are playing with him
        assertEquals("", Rules.goes(now, "tower", "tictac", hereTap = now - 20_000L, since = now - min))
    }

    @Test fun comesBackWhenTheGameIsLeftOrRemoved() {
        assertFalse(Rules.returns(now, gameTap = now - 60_000L, gamePlaced = true))
        assertTrue(Rules.returns(now, gameTap = now - 2 * min, gamePlaced = true))
        assertTrue(Rules.returns(now, gameTap = now, gamePlaced = false))
    }
}
