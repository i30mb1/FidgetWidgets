package n7.fidgetwidgets.advent

import android.content.Context
import android.util.Log
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.route.RouteDef
import n7.fidgetwidgets.route.RouteGuest
import n7.fidgetwidgets.route.Routes

/**
 * Glitch's visit to «Маршрут» played in its document's memory ([DocSim]), as a person plays it: he starts the show
 * himself, a right repeat makes him glad and holds the next round until he is gone, a mistake brings the same way again,
 * a second one makes him give up, and the game he helped with goes on in the document after him. PASS / FAIL lines under
 * the tag DocSim. Called from [RouteGuestCheck]; to run it with the other games, add to DocSim.runAll:
 *   if (part == null || part == "routeguest") guard("route guest") { RouteGuestSim.run(context, ::check) }
 */
object RouteGuestSim {
    private const val TAG = "DocSim"

    fun run(context: Context): Pair<Int, Int> {
        var pass = 0; var fail = 0
        run(context) { name, ok, seen -> if (ok) { pass++; Log.i(TAG, "PASS $name") } else { fail++; Log.e(TAG, "FAIL $name: $seen") } }
        return pass to fail
    }

    fun run(context: Context, check: (String, Boolean, String) -> Unit) {
        val R = RouteDef
        val visits = n7.fidgetwidgets.ghost.Visits
        val anywhere = visits.anywhere
        visits.anywhere = true
        fun waitInput(s: DocSim): Boolean { var w = 0; while (s[R.INPUT] < 0.5f && w < 600) { s.frame(); w++ }; return w < 600 }
        try {
            var way = emptyList<Int>()
            for ((name, l) in listOf("wide" to R.WIDE, "square" to R.SQUARE)) {
                // ---- repeated right
                visits.pretend(context, visits.ROUTE)
                R.testSeed = 67; R.testGuestAge = 0f
                val s = try { DocSim.of { R.build(context, WidgetEngine.profile(), null, l) } } finally { R.testSeed = null; R.testGuestAge = null }
                s.run(0.5f)
                s.tap(l.cx(4), l.cy(4)); s.run(0.5f)
                check("route guest $name: a tap while he flies in starts nothing", s[R.GAMEON] < 0.5f && s[R.SHOWS] == 0f, "gameon ${s[R.GAMEON]}, shows ${s[R.SHOWS]}")
                s.run(1.0f)
                check("route guest $name: he starts the first show himself", s[R.GAMEON] > 0.5f && s[R.SHOWS] == 1f && s[R.LEN] == 3f, "gameon ${s[R.GAMEON]}, shows ${s[R.SHOWS]}, len ${s[R.LEN]}")
                check("route guest $name: the show waits for him (no input yet)", s[R.INPUT] < 0.5f, "input ${s[R.INPUT]}")
                val seen = ArrayList<Int>()
                repeat(3) {
                    if (!waitInput(s)) return@repeat
                    val want = s[R.EXP].toInt(); seen += want
                    s.tap(l.cx(want), l.cy(want)); s.run(0.5f)
                }
                if (name == "wide") way = seen.toList()
                check("route guest $name: repeated, he is glad", s[R.SHOWS] == RouteGuest.WON.toFloat() && s[R.FAILED] < 0.5f, "shows ${s[R.SHOWS]}, failed ${s[R.FAILED]}, way $seen")
                s.run(RouteGuest.STAY - 0.8f)
                check("route guest $name: the next round waits until he is gone", s[R.LEN] == 3f, "len ${s[R.LEN]}")
                s.run(1.0f)
                check("route guest $name: then it begins, one longer", s[R.LEN] == 4f && s[R.GAMEON] > 0.5f, "len ${s[R.LEN]}")

                // ---- two mistakes
                R.testSeed = 67; R.testGuestAge = 0f
                val b = try { DocSim.of { R.build(context, WidgetEngine.profile(), null, l) } } finally { R.testSeed = null; R.testGuestAge = null }
                b.run(1.6f)
                waitInput(b)
                val first = b[R.EXP].toInt()
                b.tap(l.cx((first + 1) % 9), l.cy((first + 1) % 9)); b.run(0.5f)
                check("route guest $name: a mistake ends the round", b[R.FAILED] > 0.5f && b[R.GAMEON] < 0.5f && b[R.SHOWS] == 1f, "failed ${b[R.FAILED]}, shows ${b[R.SHOWS]}")
                b.run(RouteGuest.AGAIN + 0.3f)
                check("route guest $name: he shows it again", b[R.GAMEON] > 0.5f && b[R.SHOWS] == 2f, "gameon ${b[R.GAMEON]}, shows ${b[R.SHOWS]}")
                waitInput(b)
                check("route guest $name: the same way again", b[R.EXP].toInt() == first, "first $first, now ${b[R.EXP]}")
                val again = b[R.EXP].toInt()
                b.tap(l.cx((again + 1) % 9), l.cy((again + 1) % 9)); b.run(0.5f)
                check("route guest $name: a second mistake, he gives up", b[R.SHOWS] == RouteGuest.LEFT.toFloat(), "shows ${b[R.SHOWS]}")
                check("route guest $name: both games lost are on record (count * 16 + length)", b[R.LOST] == 2f * 16f + 3f, "lost ${b[R.LOST]}")
                b.run(RouteGuest.AGAIN + 1f)
                check("route guest $name: no third show", b[R.GAMEON] < 0.5f, "gameon ${b[R.GAMEON]}")
                b.tap(l.cx(4), l.cy(4)); b.run(0.4f)
                check("route guest $name: your tap starts a game again", b[R.GAMEON] > 0.5f, "gameon ${b[R.GAMEON]}")
            }

            // ---- the game goes on after him: the plain document carried over from his way (the same dice, the next length)
            visits.pretend(context, "")
            Routes.carry(context, R.key, 67f, 4)
            val c = DocSim.of { R.build(context, WidgetEngine.profile(), 1, R.WIDE) }
            c.run(0.3f)
            check("route carry: the game goes on, one longer", c[R.GAMEON] > 0.5f && c[R.LEN] == 4f, "gameon ${c[R.GAMEON]}, len ${c[R.LEN]}")
            val seen = ArrayList<Int>()
            repeat(4) {
                if (!waitInput(c)) return@repeat
                val want = c[R.EXP].toInt(); seen += want
                c.tap(R.WIDE.cx(want), R.WIDE.cy(want)); c.run(0.5f)
            }
            check("route carry: on the same way", seen.take(3) == way && seen.size == 4, "his $way, now $seen")
            check("route carry: the round counts", c[R.LEN] >= 4f && c[R.FAILED] < 0.5f, "len ${c[R.LEN]}, failed ${c[R.FAILED]}")
        } finally {
            visits.anywhere = anywhere
        }
    }
}
