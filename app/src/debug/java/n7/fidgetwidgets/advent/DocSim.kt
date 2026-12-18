package n7.fidgetwidgets.advent

import android.content.Context
import android.util.Log
import androidx.compose.remote.core.operations.Utils
import androidx.compose.remote.core.operations.utilities.AnimatedFloatExpression
import androidx.compose.remote.core.operations.utilities.NanMap
import androidx.compose.remote.creation.Rc
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ink.InkDoc

/**
 * Plays a widget document's memory without the home screen: the real formulas the document carries, frame by frame,
 * the way the player runs them (every slot is worked out from the previous frame's values, see remote-core
 * ParticlesLoop.paint), with a clock and a finger the test controls. Then the games are checked as a person plays them.
 *
 *   adb shell am broadcast -f 32 -n n7.fidgetwidgets/n7.fidgetwidgets.advent.AdventCheck --ez docsim true --es part tictac
 *   (parts: tictac, guest, ghost, mines, route, island, water, catch67, trap, brulee; one per broadcast, each under the 60 s a broadcast may stay open)
 *   adb logcat -s DocSim      (each check: PASS or FAIL with what was seen; the last line counts them)
 *
 * Written 30.11.2026 after two breakages in a row (the bot playing crosses, losses not counted): run it after every
 * change to a game's formulas.
 */
class DocSim(private val cap: InkDoc.Captured, bytes: ByteArray) {
    /** Values the formulas name that are themselves formulas kept apart in the document (`rf(x.toFloat())`), by id. */
    private val derived: Map<Int, FloatArray> = HashMap<Int, FloatArray>().also { out ->
        val doc = androidx.compose.remote.core.CoreDocument()
        doc.initFromBuffer(androidx.compose.remote.core.RemoteComposeBuffer.fromInputStream(java.io.ByteArrayInputStream(bytes)))
        fun walk(op: Any?, seen: MutableSet<Any>) {
            if (op == null || !seen.add(op)) return
            if (op is androidx.compose.remote.core.operations.FloatExpression) out[op.mId] = op.mSrcValue
            var k: Class<*>? = op.javaClass
            while (k != null && k.name.startsWith("androidx.compose.remote")) {
                for (fld in k.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(fld.modifiers)) continue
                    fld.isAccessible = true
                    val v = try { fld.get(op) } catch (_: Throwable) { null }
                    if (v is Collection<*>) v.forEach { if (it is androidx.compose.remote.core.Operation) walk(it, seen) }
                    else if (v is androidx.compose.remote.core.Operation) walk(v, seen)
                }
                k = k.superclass
            }
        }
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Any, Boolean>())
        doc.operations.forEach { walk(it, seen) }
    }
    private val total = cap.state.size
    private val slotOf = HashMap<Int, Int>().apply { cap.state.forEachIndexed { i, id -> put(Utils.idFromNan(id), i) } }
    private var vals = FloatArray(total)
    private val exp = AnimatedFloatExpression()
    private val clockId = single(cap.clock)
    private val unitId = single(cap.unit)
    private val oxId = single(cap.originX)
    private val oyId = single(cap.originY)
    private val touchX = Utils.idFromNan(Rc.Touch.POSITION_X)
    private val touchY = Utils.idFromNan(Rc.Touch.POSITION_Y)
    private val touchT = Utils.idFromNan(Rc.Touch.TOUCH_EVENT_TIME)
    private val dayId = Utils.idFromNan(androidx.compose.remote.core.RemoteContext.FLOAT_DAY_OF_YEAR)
    var t = 5f; private set
    private val wall get() = 12 * 3600f + t
    private var cur = 0
    private var fx = 0f; private var fy = 0f; private var evt = 0f

    private fun single(a: FloatArray) = if (a.size == 1 && a[0].isNaN()) Utils.idFromNan(a[0]) else -1

    private fun resolve(v: Float): Float {
        if (!v.isNaN() || AnimatedFloatExpression.isMathOperator(v) || NanMap.isDataVariable(v)) return v
        val id = Utils.idFromNan(v)
        slotOf[id]?.let { return vals[it] }
        return when (id) {
            clockId -> t
            touchX -> fx; touchY -> fy; touchT -> evt
            unitId -> 1f        // the drawing is played at its own size: a finger in drawing units
            // the phone's time of day (a test day starting at noon) and its sensors (lying still)
            2 -> wall; 3 -> wall / 60f; 4 -> wall / 3600f
            dayId -> 334f      // the day of the year: a fixed test day
            17, 18, 19 -> 0f
            oxId, oyId -> 0f
            in derived -> memo.getOrPut(id) { val e = derived.getValue(id); val sub = FloatArray(e.size) { resolve(e[it]) }; exp.eval(sub, sub.size) }
            else -> error("the formulas use a value DocSim does not know (id $id; clock $clockId, unit $unitId, origin $oxId/$oyId, touch $touchX/$touchY/$touchT, slot $cur: ${cap.f[cur]?.joinToString { if (it.isNaN()) "#" + Utils.idFromNan(it) else it.toString() }})")
        }
    }

    /** Formulas beside the memory, worked out once a frame (they read the memory as the last frame left it). */
    private val memo = HashMap<Int, Float>()

    fun frame(dt: Float = 1f / 30f) {
        t += dt
        memo.clear()
        val out = FloatArray(total)
        for (i in 0 until total) {
            cur = i
            val eq = cap.f[i] ?: floatArrayOf(cap.state[i])
            val sub = FloatArray(eq.size) { resolve(eq[it]) }
            out[i] = exp.eval(sub, sub.size)
        }
        vals = out
    }

    fun run(seconds: Float) { repeat((seconds * 30f).toInt()) { frame() } }

    /** A tap at ([x], [y]) drawing units (the finger goes down: a new event). */
    fun tap(x: Float, y: Float) { fx = x; fy = y; evt = t + 0.0001f }

    operator fun get(slot: Int) = vals[slot]

    companion object {
        private const val TAG = "DocSim"

        /** Builds a document with the capture on and gives its memory to [DocSim]. */
        fun of(build: () -> ByteArray): DocSim {
            var got: InkDoc.Captured? = null
            InkDoc.capture = { got = it }
            val bytes = try { build() } finally { InkDoc.capture = null }
            return DocSim(got ?: error("the document gave no formulas"), bytes)
        }

        /** All checks; returns (passed, failed). */
        fun runAll(context: Context, part: String? = null): Pair<Int, Int> {
            var pass = 0; var fail = 0
            fun check(name: String, ok: Boolean, seen: String) {
                if (ok) { pass++; Log.i(TAG, "PASS $name") } else { fail++; Log.e(TAG, "FAIL $name: $seen") }
            }
            fun guard(name: String, body: () -> Unit) = try { body() } catch (t: Throwable) { fail++; Log.e(TAG, "FAIL $name: ${t.javaClass.simpleName} ${t.message}", t) }
            val visits = n7.fidgetwidgets.ghost.Visits
            val was = visits.away(context)
            visits.pretend(context, "")
            visits.anywhere = true      // the tests must not depend on what stands on the home screen
            try {
                if (part == null || part == "tictac") guard("tictac") { tictac(context, ::check) }
                if (part == null || part == "guest") guard("tictac guest") { tictacGuest(context, ::check) }
                if (part == null || part == "ghost") guard("ghost") { ghost(context, ::check) }
                if (part == null || part == "mines") guard("mines") { mines(context, ::check) }
                if (part == null || part == "route") guard("route") { route(context, ::check) }
                if (part == null || part == "island") guard("island") { island(context, ::check) }
                if (part == null || part == "water") guard("water") { water(context, ::check) }
                if (part == null || part == "trap") guard("trap") { trap(context, ::check) }
                if (part == null || part == "brulee") guard("brulee") { brulee(context, ::check) }
                if (part == null || part == "catch67") guard("catch67") { catch67(context, ::check) }
                if (part == null || part == "bubbles") guard("bubbles") { BubblesDocSim.run(::check) }
                if (part == null || part == "bottle") guard("bottle") { BottleGuestCheck.sim(::check) }
                if (part == null || part == "routeguest") guard("route guest") { RouteGuestSim.run(context, ::check) }
                if (part == null || part == "spinner") guard("spinner") { SpinnerGuestSim.run(context, ::check) }
                if (part == null || part == "crack") guard("crack guest") { CrackDocSim.run(context, ::check) }
            } finally { visits.pretend(context, was); visits.anywhere = false }
            Log.i(TAG, "done${if (part != null) " ($part)" else ""}: $pass passed, $fail failed")
            return pass to fail
        }

        private fun ticDoc(context: Context) = of { n7.fidgetwidgets.tictac.TicTacDef.document(context, WidgetEngine.profile(), homeScreen = false) }

        private fun cells(s: DocSim) = (0 until 9).map { s[n7.fidgetwidgets.tictac.TicTacDef.C + it] }

        /** Taps free cells in [order] until the game ends; the bot answers after each. */
        private fun playOut(s: DocSim, order: List<Int>) {
            val T = n7.fidgetwidgets.tictac.TicTacDef
            for (round in 0 until 9) {
                if (s[T.OVER] > 0.5f) return
                val c = cells(s)
                val cell = order.firstOrNull { c[it] < 0.5f } ?: return
                val p = T.cellCentre(cell)
                s.tap(p[0], p[1]); s.run(1.8f)
            }
        }

        private fun tictac(context: Context, check: (String, Boolean, String) -> Unit) {
            val T = n7.fidgetwidgets.tictac.TicTacDef
            val s = ticDoc(context)
            s.run(1f)
            check("starts empty", cells(s).all { it == 0f }, "${cells(s)}")

            // one move: the player's cross, then the bot's nought
            val mid = T.cellCentre(4)
            s.tap(mid[0], mid[1]); s.run(2f)
            val c1 = cells(s)
            check("cells hold only 0, 1 or 2", c1.all { v -> listOf(0f, 1f, 2f).any { kotlin.math.abs(v - it) < 0.01f } }, "$c1")
            check("player's tap is a cross", kotlin.math.abs(c1[4] - 1f) < 0.01f, "centre = ${c1[4]}")
            check("bot answers with one nought", c1.count { kotlin.math.abs(it - 2f) < 0.01f } == 1 && c1.count { kotlin.math.abs(it - 1f) < 0.01f } == 1, "$c1")

            // the bot blocks: crosses at 0 and 4 threaten 8
            val s2 = ticDoc(context); s2.run(1f)
            val a = T.cellCentre(0); s2.tap(a[0], a[1]); s2.run(2f)
            val firstBot = cells(s2).indexOfFirst { kotlin.math.abs(it - 2f) < 0.01f }
            val next = listOf(4, 2, 6, 1, 3).first { it != firstBot && cells(s2)[it] < 0.5f }
            val b = T.cellCentre(next); s2.tap(b[0], b[1]); s2.run(2f)
            val threat = n7.fidgetwidgets.tictac.TicTacDef.let { listOf(intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8), intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8), intArrayOf(0, 4, 8), intArrayOf(2, 4, 6)) }
                .firstOrNull { l -> l.count { kotlin.math.abs(cells(s2)[it] - 1f) < 0.01f } == 2 && l.count { cells(s2)[it] < 0.5f } == 1 }
            check("bot blocks a line of two crosses", threat == null, "open threat ${threat?.toList()} on ${cells(s2)}")

            // a whole game, played badly (edges first): it ends, and exactly one side's score goes up by one, once
            // (the score starts from the one kept for the widget, so the checks look at how much it grew)
            val s3 = ticDoc(context); s3.run(1f)
            val you0 = s3[T.YOU]; val bot0 = s3[T.BOTS]
            playOut(s3, listOf(1, 3, 5, 7, 0, 2, 6, 8, 4))
            s3.run(2f)
            val you = s3[T.YOU]; val bot = s3[T.BOTS]
            check("a game ends", s3[T.OVER] > 0.5f, "over = ${s3[T.OVER]}, cells ${cells(s3)}")
            if (s3[T.BWIN] > 0.5f) check("a loss is counted for the bot", bot == bot0 + 1f && you == you0, "you $you0 → $you, bot $bot0 → $bot")
            else if (s3[T.PWIN] > 0.5f) check("a win is counted for the player", you == you0 + 1f && bot == bot0, "you $you0 → $you, bot $bot0 → $bot")
            else check("a tie counts for nobody", you == you0 && bot == bot0, "you $you0 → $you, bot $bot0 → $bot")
            s3.run(3f)
            check("the score is counted once", s3[T.YOU] == you && s3[T.BOTS] == bot, "you ${s3[T.YOU]}, bot ${s3[T.BOTS]}")

            // a tap after the end deals a new game, the score stays
            s3.tap(10f, 10f); s3.run(1f)
            check("a tap after the end clears the board", cells(s3).all { it == 0f } && s3[T.OVER] < 0.5f, "${cells(s3)}")
            check("the score survives a new game", s3[T.YOU] == you && s3[T.BOTS] == bot, "you ${s3[T.YOU]}, bot ${s3[T.BOTS]}")

            // three games lost in a row (if the bot wins them) count three
            val s4 = ticDoc(context); s4.run(1f)
            val startBot = s4[T.BOTS]
            var losses = 0
            repeat(3) {
                playOut(s4, listOf(1, 3, 5, 7, 0, 2, 6, 8, 4)); s4.run(1.5f)
                if (s4[T.BWIN] > 0.5f) losses++
                s4.tap(10f, 10f); s4.run(1f)
            }
            check("every loss is counted", s4[T.BOTS] - startBot == losses.toFloat(), "lost $losses, bot score $startBot → ${s4[T.BOTS]}")

            // the score put back into a new document
            val keep = context.getSharedPreferences("ghost_visits", Context.MODE_PRIVATE)
            val oldYou = keep.getInt("you", 0); val oldBot = keep.getInt("bot", 0)
            n7.fidgetwidgets.ghost.Visits.seen(context, 4, 7)
            try {
                val s5 = ticDoc(context); s5.run(1f)
                check("a new document keeps the score", s5[T.YOU] == 4f && s5[T.BOTS] == 7f, "you ${s5[T.YOU]}, bot ${s5[T.BOTS]}")
            } finally { keep.edit().putInt("you", oldYou).putInt("bot", oldBot).apply() }
        }

        /** Glitch as the guest gives in: his marks are still noughts, and he never blocks. */
        private fun tictacGuest(context: Context, check: (String, Boolean, String) -> Unit) {
            val T = n7.fidgetwidgets.tictac.TicTacDef
            n7.fidgetwidgets.ghost.Visits.pretend(context, n7.fidgetwidgets.ghost.Visits.TICTAC)
            var blocked = 0; var games = 0
            for (g in 0 until 6) {
                val s = ticDoc(context); s.run(1f)
                // seed the dice differently: deal g new games first
                // (4 s after each end: two wins in a row play the bot's crash, and a new game waits for it)
                repeat(g) { playOut(s, (0 until 9).toList()); s.run(4f); s.tap(10f, 10f); s.run(1f) }
                val a = T.cellCentre(0); s.tap(a[0], a[1]); s.run(2f)
                val c = cells(s)
                check("guest's mark is a nought (game $g)", c.count { kotlin.math.abs(it - 2f) < 0.01f } == 1, "$c")
                val second = listOf(1, 3, 4).first { c[it] < 0.5f }
                val target = mapOf(1 to 2, 3 to 6, 4 to 8)[second]!!
                val b = T.cellCentre(second); s.tap(b[0], b[1]); s.run(2f)
                if (cells(s)[target] < 0.5f || kotlin.math.abs(cells(s)[target] - 1f) < 0.01f) Unit else blocked++
                games++
            }
            // the bot blocks every time; Glitch picks by the dice, so he leaves the line open in most games
            check("guest mostly lets you win", blocked <= games / 2, "blocked $blocked of $games")
        }

        /**
         * Minesweeper on fixed mines: taps every cell in turn until the game ends, and logs the trace (which cells are open
         * after each tap, and how it ended), so a rewrite of the memory can be compared with the old one: `MINES TRACE`.
         */
        private fun mines(context: Context, check: (String, Boolean, String) -> Unit) {
            val M = n7.fidgetwidgets.mines.MinesDef
            for ((name, l) in listOf("wide" to M.WIDE, "square" to M.SQUARE)) {
                M.testSeed = 67L
                val s = try { of { M.build(context, WidgetEngine.profile(), null, l) } } finally { M.testSeed = null }
                s.run(1f)
                val trace = StringBuilder()
                val order = listOf(l.n / 2) + (0 until l.n)
                for (cell in order) {
                    if (s[M.WIN_SLOT] > 0.5f || s[M.LOSE_SLOT] > 0.5f) break
                    if (M.opened({ s[it] }, l)[cell]) continue
                    s.tap(l.cx(cell), l.cy(cell)); s.run(1.2f)
                    trace.append(M.opened({ s[it] }, l).joinToString("") { if (it) "1" else "0" }).append(' ')
                }
                val end = if (s[M.WIN_SLOT] > 0.5f) "WIN" else if (s[M.LOSE_SLOT] > 0.5f) "LOSE" else "ON"
                Log.i(TAG, "MINES TRACE $name $end ${trace.toString().trim()}")
                val first = M.opened({ s[it] }, l)
                check("mines $name: the first tap opens the middle", first[l.n / 2], "trace $trace")
                check("mines $name: playing every cell ends the game", end != "ON", "trace $trace")
                // a mine tapped (we tap blindly in order): the game is lost, or every safe cell got opened first: won
                check("mines $name: a win opens every safe cell", end != "WIN" || first.count { it } == l.n - l.mines, "${first.count { it }} open")
            }
        }

        /**
         * Route on fixed ways: a tap starts, then every round the wanted cells are tapped as the game asks (read from its
         * memory) until the way is 6 long, then one wrong tap. Logs `ROUTE TRACE` (length and place after every tap).
         */
        private fun route(context: Context, check: (String, Boolean, String) -> Unit) {
            val R = n7.fidgetwidgets.route.RouteDef
            for ((name, l) in listOf("wide" to R.WIDE, "square" to R.SQUARE)) {
                R.testSeed = 67
                val t0 = System.currentTimeMillis()
                val s = try { of { R.build(context, WidgetEngine.profile(), null, l) } } finally { R.testSeed = null }
                Log.i(TAG, "route $name: built in ${System.currentTimeMillis() - t0} ms")
                s.run(1f)
                Log.i(TAG, "route $name: 1 s played in ${System.currentTimeMillis() - t0} ms")
                val trace = StringBuilder()
                s.tap(l.cx(4), l.cy(4)); s.run(0.3f)
                check("route $name: a tap starts the game", s[R.GAMEON] > 0.5f, "gameon ${s[R.GAMEON]}")
                var taps = 0
                while (s[R.LEN] < 6f && taps < 40 && s[R.FAILED] < 0.5f) {
                    var waited = 0
                    while (s[R.INPUT] < 0.5f && waited < 300) { s.frame(); waited++ }
                    val want = s[R.EXP].toInt()
                    s.tap(l.cx(want), l.cy(want))
                    s.run(0.6f); taps++
                    trace.append("${s[R.LEN].toInt()}:${s[R.POS].toInt()}:$want ")
                }
                check("route $name: right taps grow the way", s[R.LEN] >= 6f && s[R.FAILED] < 0.5f, "trace $trace")
                var w2 = 0
                while (s[R.INPUT] < 0.5f && w2 < 300) { s.frame(); w2++ }
                val wrong = (s[R.EXP].toInt() + 1) % 9
                s.tap(l.cx(wrong), l.cy(wrong)); s.run(0.6f)
                check("route $name: a wrong tap ends the game", s[R.FAILED] > 0.5f && s[R.GAMEON] < 0.5f, "failed ${s[R.FAILED]}, gameon ${s[R.GAMEON]}")
                Log.i(TAG, "ROUTE TRACE $name ${trace.toString().trim()} | fail ${s[R.FAILED]}")
            }
        }

        /** Water: a tap is a glass, a tap on the last full dot takes it back, the count starts from the app's. */
        private fun water(context: Context, check: (String, Boolean, String) -> Unit) {
            val W = n7.fidgetwidgets.water.WaterDef
            val N = n7.fidgetwidgets.water.N
            val keep = n7.fidgetwidgets.water.Water.count(context)
            n7.fidgetwidgets.water.Water.setCount(context, 2)
            try {
                val s = of { W.document(context, WidgetEngine.profile(), homeScreen = false) }
                s.run(1f)
                check("water: starts from the day's count", s[N] == 2f, "n ${s[N]}")
                s.tap(300f, 60f); s.run(0.5f)
                check("water: a tap is a glass", s[N] == 3f, "n ${s[N]}")
                val last = W.dotAt(2); s.tap(last[0], last[1]); s.run(0.5f)
                check("water: a tap on the last full dot takes it back", s[N] == 2f, "n ${s[N]}")
                val first = W.dotAt(0); s.tap(first[0], first[1]); s.run(0.5f)
                check("water: a tap on an older dot is a glass", s[N] == 3f, "n ${s[N]}")
                repeat(30) { s.tap(300f, 60f); s.run(0.3f) }
                val goal = n7.fidgetwidgets.water.Water.goal(context).toFloat()
                check("water: the count stops at the goal", s[N] == goal, "n ${s[N]}, goal $goal")
            } finally { n7.fidgetwidgets.water.Water.setCount(context, keep) }
        }

        /** The island: a tap on a card makes it the tapped one; a tap on the sea leaves it. */
        /** The creme brulee: blows crack the crust where they fall, the fifth breaks it, three spoonfuls, the next portion; the torch poked thrice: the egg; Glitch's visit. */
        private fun brulee(context: Context, check: (String, Boolean, String) -> Unit) {
            val B = n7.fidgetwidgets.toys.BruleeDef
            val V = n7.fidgetwidgets.ghost.Visits
            fun doc() = of { B.document(context, WidgetEngine.profile(), homeScreen = false) }.also { it.run(0.5f) }
            fun age(s: DocSim, slot: Int) = s.t + InkDoc.SHIFT - s[slot]
            var nth = 0      // (a finger never comes down on the very same pixel twice)
            fun hit(s: DocSim, x: Float = 130f + nth++ % 3, y: Float = 125f, wait: Float = 0.5f) { s.tap(x, y); s.run(wait) }
            fun eat(s: DocSim) = repeat(3) { hit(s, wait = 0.6f) }
            val s = doc()
            check("brulee: whole, and says a tap cracks it", s[B.P] == 0f && s[B.TOLD] == 1f, "p ${s[B.P]} told ${s[B.TOLD]}")
            val at = listOf(90f to 80f, 170f to 100f, 100f to 160f, 250f to 130f)
            at.forEachIndexed { i, (x, y) ->
                hit(s, x, y)
                val cx = (s[B.CRACK + i * 2] * (190f / 2.85f) + 100f) * 1.3f; val cy = (s[B.CRACK + i * 2 + 1] * (190f / 2.85f * 0.913f) + 93.6f) * 1.3f
                val near = if (i < 3) kotlin.math.hypot(cx - x, cy - y) < 1.5f else cx in 180f..200f
                check("brulee: blow ${i + 1} cracks it where it fell", s[B.P] == i + 1f && near && s[B.TOLD] == i + 2f, "p ${s[B.P]} at $cx $cy for $x $y, told ${s[B.TOLD]}")
            }
            check("brulee: earlier cracks stay", kotlin.math.abs((s[B.CRACK] * (190f / 2.85f) + 100f) * 1.3f - 90f) < 1.5f, "${s[B.CRACK]}")
            s.tap(130f, 120f); s.run(0.2f)
            check("brulee: the fifth breaks it, and the app is told so", s[B.P] == 5f && s[B.TOLD] == 5f && age(s, B.BROKE) < 0.3f, "p ${s[B.P]} told ${s[B.TOLD]} broke ${age(s, B.BROKE)}")
            hit(s, wait = 0.15f); check("brulee: no spoon among the flying pieces", s[B.P] == 5f, "${s[B.P]}")
            s.run(0.5f)
            for (n in 1..3) { s.tap(60f + n, 60f); s.run(0.2f); check("brulee: spoonful $n", s[B.P] == 5f + n && s[B.TOLD] == 6f + n, "p ${s[B.P]} told ${s[B.TOLD]}"); s.run(0.5f) }
            hit(s); check("brulee: nothing to tap while it fills", s[B.P] == 8f && s[B.POKES] == 0f && s[B.TOLD] == 0f, "p ${s[B.P]} pokes ${s[B.POKES]} told ${s[B.TOLD]}")
            s.run(6f); check("brulee: a new whole crust, the other one", s[B.P] == 0f && s[B.SKIN] == 1f, "p ${s[B.P]} skin ${s[B.SKIN]}")
            // the same spot, as fast as a thumb goes: it must simply break
            val q = doc(); repeat(5) { hit(q, wait = 0.2f) }
            check("brulee: five quick taps on one spot break it, no egg", q[B.P] == 5f && age(q, B.EGG) > 50f, "p ${q[B.P]} egg ${age(q, B.EGG)}")
            q.run(0.5f); eat(q); q.run(2.9f)
            hit(q, wait = 0.3f); hit(q, wait = 0.3f)
            check("brulee: two pokes at the torch are borne", q[B.POKES] == 2f && age(q, B.EGG) > 50f, "pokes ${q[B.POKES]}")
            hit(q, wait = 0.2f); check("brulee: the third turns it on you", age(q, B.EGG) < 0.5f && q[B.TOLD] == 11f, "egg ${age(q, B.EGG)} told ${q[B.TOLD]}")
            q.run(2f); hit(q, wait = 0.1f); q.run(1f)
            check("brulee: behind the fire the crust is coal, taps wait", q[B.P] == 0f && q[B.BURNT] == 1f, "p ${q[B.P]} burnt ${q[B.BURNT]}")
            q.run(3f); check("brulee: and says one blow breaks it", q[B.TOLD] == 6f, "${q[B.TOLD]}")
            hit(q); check("brulee: the burnt crust goes at one blow", q[B.P] == 5f && q[B.BURNT] == 0f, "p ${q[B.P]} burnt ${q[B.BURNT]}")
            eat(q); q.run(6.5f); hit(q)
            check("brulee: after that it plays as before", q[B.P] == 1f && q[B.BURNT] == 0f, "p ${q[B.P]} burnt ${q[B.BURNT]}")
            val two = doc(); repeat(5) { hit(two) }; eat(two); two.run(2.9f); hit(two, wait = 0.3f); hit(two, wait = 6f); repeat(5) { hit(two) }; eat(two); two.run(2.9f); hit(two, wait = 0.3f)
            check("brulee: pokes of one portion do not count for the next", two[B.POKES] == 1f && age(two, B.EGG) > 50f, "pokes ${two[B.POKES]}")
            V.pretend(context, V.BRULEE)
            val g = doc(); g.run(0.5f); hit(g); check("brulee guest: not fetched before he sits", age(g, B.RIDE) > 50f, "${age(g, B.RIDE)}")
            g.run(1.5f); g.tap(100f, 130f); g.run(0.2f); check("brulee guest: a tap fetches him", age(g, B.RIDE) < 0.5f && g[B.TOLD] == 20f, "${age(g, B.RIDE)} told ${g[B.TOLD]}")
            val once = g[B.RIDE]; g.run(4f); hit(g); check("brulee guest: once a visit", g[B.RIDE] == once && g[B.TOLD] == 0f, "${g[B.RIDE]} vs $once")
            val own = doc(); own.run(10f); check("brulee guest: else the spoon comes by itself", age(own, B.RIDE) in 0.5f..2.5f, "${age(own, B.RIDE)}")
            V.pretend(context, "")
        }

        /** The flytrap: an early tap frightens the fly, a timely one catches it, five make the egg, left alone it sends for no more flies; Glitch's visit. */
        private fun trap(context: Context, check: (String, Boolean, String) -> Unit) {
            val T = n7.fidgetwidgets.toys.TrapDef
            val V = n7.fidgetwidgets.ghost.Visits
            fun doc() = of { T.document(context, WidgetEngine.profile(), homeScreen = false) }
            fun age(s: DocSim, slot: Int) = s.t + InkDoc.SHIFT - s[slot]
            fun until(s: DocSim, most: Float = 30f, cond: () -> Boolean): Boolean { var w = 0; while (!cond() && w < most * 30) { s.frame(); w++ }; return w < most * 30 }
            fun coming(s: DocSim) = s[T.FLY] > s[T.GO]
            val s = doc()
            check("trap: a fly comes by itself", until(s) { coming(s) && age(s, T.FLY) > 0.5f }, "fly ${s[T.FLY]} go ${s[T.GO]}")
            s.tap(130f, 130f); s.run(0.4f)
            check("trap: a tap too early misses and frightens it", s[T.HELD] == 0f && !coming(s) && s[T.TOLD] == 1f && s[T.ATE] == 0f, "held ${s[T.HELD]} told ${s[T.TOLD]} ate ${s[T.ATE]}")
            val snap = s[T.SNAP]
            s.tap(60f, 60f); s.run(0.3f)
            check("trap: shut, it does not snap again", s[T.SNAP] == snap, "${s[T.SNAP]} vs $snap")
            for (n in 1..5) {
                s.run(2f); s.tap(10f, 10f)      // somebody plays on (this one snaps at nothing or frightens the next)
                val sat = until(s) { coming(s) && age(s, T.FLY) > 2.2f && age(s, T.SNAP) > 4.2f }
                val before = s[T.TOLD]
                s.tap(130f, 120f); s.run(0.3f)
                check("trap: a quick tap on fly $n already tells the catch", before == (if (n == 5) 3f else 2f), "$before")
                check("trap: fly $n is caught", sat && s[T.HELD] == 1f && s[T.ATE] == n.toFloat() && s[T.TOLD] == (if (n == 5) 3f else 2f), "sat $sat held ${s[T.HELD]} ate ${s[T.ATE]} told ${s[T.TOLD]}")
                s.run(1f); check("trap: nothing more to tell after $n", s[T.TOLD] == 0f, "${s[T.TOLD]}")
            }
            check("trap: the fifth starts the egg", until(s, 5f) { age(s, T.EGG) < 1f } && s[T.ATE] == 0f, "egg ${age(s, T.EGG)} ago, ate ${s[T.ATE]}")
            val before = s[T.SNAP]; s.run(2f); s.tap(130f, 130f); s.run(0.3f)
            check("trap: no snap during the egg", s[T.SNAP] == before, "${s[T.SNAP]}")
            s.run(40f); val last = s[T.FLY]; s.run(30f)
            check("trap: left alone, no more flies", s[T.FLY] == last && !coming(s), "fly ${s[T.FLY]} vs $last")
            s.tap(130f, 130f); s.run(0.3f)
            check("trap: the first tap after that snaps", age(s, T.SNAP) < 0.5f, "${age(s, T.SNAP)}")
            check("trap: and calls the next fly", until(s, 8f) { coming(s) }, "")
            val lucks = ArrayList<Float>(); val many = doc()
            repeat(16) { many.tap(130f, 130f); until(many, 12f) { coming(many) && age(many, T.FLY) > 0.2f }; lucks += many[T.RND]; many.run(0.7f) }
            check("trap: flies come from both sides and sit in different places", lucks.count { it * 7f % 1f > 0.5f } in 3..13 && lucks.max() - lucks.min() > 0.5f, "$lucks")
            V.pretend(context, V.TRAP)
            val g = doc(); g.run(1f); g.tap(130f, 130f); g.run(0.2f)
            check("trap guest: in the air he is not caught", age(g, T.SNAP) > 50f, "${age(g, T.SNAP)}")
            g.run(2f); g.tap(130f, 130f); g.run(0.2f)
            check("trap guest: a tap catches him", age(g, T.SNAP) < 0.5f && g[T.TOLD] == 2f, "${age(g, T.SNAP)} told ${g[T.TOLD]}")
            val once = g[T.SNAP]; g.run(9f); g.tap(130f, 130f); g.run(0.3f)
            check("trap guest: once a visit", g[T.SNAP] == once, "${g[T.SNAP]} vs $once")
            val own = doc(); own.run(7f)
            check("trap guest: else he sets it off himself", age(own, T.SNAP) in 1f..3f, "${age(own, T.SNAP)}")
            V.pretend(context, "")
        }

        private fun island(context: Context, check: (String, Boolean, String) -> Unit) {
            val I = n7.fidgetwidgets.real.IslandDef
            val s = of { I.testDoc(context) }
            s.run(1f)
            check("island: no card tapped at first", s[I.CARD] == -1f, "card ${s[I.CARD]}")
            val cards = I.testCards(context)
            var ok = 0
            for (c in cards.take(6)) {
                s.tap(c[0], c[1]); s.run(0.4f)
                // where cards overlap the top one is taken, so the tapped card is this one or one laid over it
                if (s[I.CARD] >= c[2]) ok++
            }
            check("island: a tap on a card picks it (or the card over it)", ok == 6, "$ok of 6")
            val before = s[I.CARD]
            s.tap(2f, 2f); s.run(0.4f)
            check("island: a tap on the sea leaves the card", s[I.CARD] == before, "card ${s[I.CARD]} vs $before")
        }

        /**
         * Catch 6-7, one digit at a time (01.12.2026): the first slap stops the left digit, the second the right one. Rounds
         * slapped blindly must be judged by what was shown (6 then 7 wins, off 6 ends at once); aimed slaps must win; a catch
         * never turns into a cross. With Glitch: a tap late for the 7 is rewound and counts while he has rewinds, then he
         * goes; a catch of your own sends him home.
         */
        private fun catch67(context: Context, check: (String, Boolean, String) -> Unit) {
            val C = n7.fidgetwidgets.catch67.Catch67Def
            val V = n7.fidgetwidgets.ghost.Visits
            fun waitFor(s: DocSim, cond: () -> Boolean): Boolean { var w = 0; while (!cond() && w < 900) { s.frame(); w++ }; return w < 900 }
            fun slap(s: DocSim) { s.tap(470f, 230f); repeat(9) { s.frame() } }   // anywhere on the card: here its far corner
            fun newRound(s: DocSim) = waitFor(s) { s[C.STAGE] == 0f }
            V.pretend(context, "")
            run {
                val s = of { C.build(context, WidgetEngine.profile(), null, false) }
                s.run(1f)
                var wrong = 0; var rounds = 0; var wins = 0; var burnt = 0
                val log = StringBuilder()
                for (r in 0 until 40) {
                    newRound(s); repeat(r % 13) { s.frame() }
                    val before = s[C.STREAK]
                    slap(s)
                    val sl = s[C.SL]
                    if (sl == 6f) {
                        if (s[C.STAGE] != 1f) wrong++
                        repeat((r * 7) % 11) { s.frame() }
                        slap(s)
                        val sr = s[C.SR]
                        val won = s[C.STREAK] == before + 1f
                        if (s[C.STAGE] != 2f || won != (sr == 7f)) wrong++
                        if (won) { wins++; repeat(8) { s.frame() }; if (s[C.STREAK] == 0f) burnt++ }
                        log.append("6${sr.toInt()}${if (won) "+" else "-"} ")
                    } else {
                        if (s[C.STAGE] != 2f || s[C.STREAK] != 0f) wrong++
                        log.append("${sl.toInt()}x ")
                    }
                    rounds++
                }
                Log.i(TAG, "CATCH67 blind $log")
                check("catch67: each slap is judged by the digit shown", wrong == 0, "$wrong wrong of $rounds: $log")
                check("catch67: a catch never turns into a cross", burnt == 0, "$burnt burnt of $wins")
                // aimed: slap as soon as the left shows 6, then as soon as the right shows 7
                var aimedWins = 0
                for (r in 0 until 8) {
                    newRound(s)
                    // (as soon as a digit comes up, not at the very end of one that has stood a while; and a human sees a digit
                    // before tapping it: a tap within LAG of a flip counts the digit before)
                    waitFor(s) { s[C.LV] != 6f }; waitFor(s) { s[C.LV] == 6f }; repeat(4) { s.frame() }; slap(s)
                    if (s[C.STAGE] != 1f) continue
                    val before = s[C.STREAK]
                    waitFor(s) { s[C.RV] != 7f }; waitFor(s) { s[C.RV] == 7f }; repeat(4) { s.frame() }; slap(s)
                    if (s[C.STREAK] == before + 1f) aimedWins++
                }
                check("catch67: slaps aimed at 6, then 7 win", aimedWins == 8, "$aimedWins of 8")
                // a digit never comes up twice in a row (a flip always shows another one)
                run {
                    slap(s); var flips = 0; var same = 0
                    var lv = s[C.LV]; var rv = s[C.RV]; var ld = 0f; var rd = 0f
                    repeat(450) {
                        s.frame()
                        if (ld == 1f) { flips++; if (s[C.LV] == lv) same++ }
                        if (rd == 1f) { flips++; if (s[C.RV] == rv) same++ }
                        ld = s[C.LDUE]; rd = s[C.RDUE]; lv = s[C.LV]; rv = s[C.RV]
                    }
                    check("catch67: no digit twice in a row", flips > 40 && same == 0, "$same repeats of $flips flips")
                }
                // 20 s without a tap: paused, the digits stand; the first tap only wakes it, the next one plays
                newRound(s); s.run(C.IDLE + 1.5f)
                val lv0 = s[C.LV]; val rv0 = s[C.RV]; s.run(3f)
                check("catch67: idle, it pauses and the digits stand", s[C.PAUSED] == 1f && s[C.LV] == lv0 && s[C.RV] == rv0, "paused ${s[C.PAUSED]}, ${lv0}/${s[C.LV]} ${rv0}/${s[C.RV]}")
                slap(s)
                check("catch67: the first tap only wakes it", s[C.PAUSED] == 0f && s[C.STAGE] == 0f, "paused ${s[C.PAUSED]}, stage ${s[C.STAGE]}")
                slap(s)
                check("catch67: then a tap plays", s[C.STAGE] != 0f, "stage ${s[C.STAGE]}")
            }
            // Glitch rewinds a missed 7
            V.pretend(context, V.CATCH)
            try {
                val holds = C.holds(context)
                val s = of { C.build(context, WidgetEngine.profile(), null, false) }
                s.run(1f)
                check("catch67 guest: he is here", s[C.HERE] == 1f, "here ${s[C.HERE]}")
                val log = StringBuilder("rewinds $holds: ")
                var rewound = 0
                // a fresh 6 (as the aimed slaps above: not the very end of one that has stood a while, and past LAG of its flip)
                fun six(s: DocSim) { waitFor(s) { s[C.LV] != 6f }; waitFor(s) { s[C.LV] == 6f }; repeat(4) { s.frame() }; slap(s) }
                // late for the 7: a few frames after it flipped away (past LAG, well inside LATE_WINDOW); hitting the very frame of
                // the flip counted as the 7 itself, and whether it did hung on the dice (it broke when the digits slowed, 01.12.2026)
                fun late7(s: DocSim) { waitFor(s) { s[C.RV] != 7f }; waitFor(s) { s[C.RV] == 7f }; waitFor(s) { s[C.RV] != 7f }; repeat(6) { s.frame() } }
                for (i in 0 until holds) {
                    newRound(s); six(s)
                    late7(s)
                    val before = s[C.STREAK]
                    slap(s)
                    log.append("streak ${before.toInt()}→${s[C.STREAK].toInt()} used${s[C.USED].toInt()} here${s[C.HERE].toInt()} ")
                    if (s[C.STREAK] == before + 1f && s[C.USED] == i + 1f) rewound++
                }
                check("catch67 guest: a tap late for the 7 is rewound and counts, $holds times", rewound == holds, "$log")
                check("catch67 guest: his rewinds spent, he goes", s[C.HERE] == 0f, "$log")
                newRound(s); six(s)
                late7(s)
                val before = s[C.STREAK]; slap(s)
                check("catch67 guest: then a late tap is a miss", s[C.STREAK] == 0f && before >= 0f, "streak ${s[C.STREAK]}")
                val s2 = of { C.build(context, WidgetEngine.profile(), null, false) }
                s2.run(1f)
                slap(s2); newRound(s2)      // a new document stands paused until a tap (nobody has tapped it yet): wake it
                newRound(s2); six(s2); waitFor(s2) { s2[C.RV] != 7f }; waitFor(s2) { s2[C.RV] == 7f }; repeat(4) { s2.frame() }; slap(s2)
                check("catch67 guest: a catch of your own sends him home", s2[C.STREAK] == 1f && s2[C.HERE] == 0f, "streak ${s2[C.STREAK]}, here ${s2[C.HERE]}")
                // a late tap with nobody to rewind it is a miss (the plain game)
            } finally { V.pretend(context, "") }
        }

        /** Glitch flies where you tap, and is scared by a tap on him. */
        private fun ghost(context: Context, check: (String, Boolean, String) -> Unit) {
            val s = of { n7.fidgetwidgets.ghost.GhostDef.document(context, WidgetEngine.profile(), homeScreen = false) }
            s.run(1f)
            // left alone he roams at once (nobody has tapped yet), but always inside the card
            s.run(8f)
            val x0 = s[n7.fidgetwidgets.ghost.GX]
            check("roaming keeps him on the card", x0 in 60f..200f, "x = $x0")
            s.tap(30f, 200f); s.run(2.5f)
            check("a tap away sends him there", s[n7.fidgetwidgets.ghost.GX] < 90f, "x = ${s[n7.fidgetwidgets.ghost.GX]}")
            val gx = s[n7.fidgetwidgets.ghost.GX]; val gy = s[n7.fidgetwidgets.ghost.GY]
            val scareBefore = s[n7.fidgetwidgets.ghost.SCARE]
            s.tap(gx, gy + 70f); s.run(0.3f)
            check("a tap on him scares him", s[n7.fidgetwidgets.ghost.SCARE] != scareBefore, "scare stamp ${s[n7.fidgetwidgets.ghost.SCARE]}")
            check("a tap on him does not move him", kotlin.math.abs(s[n7.fidgetwidgets.ghost.GX] - gx) < 6f, "x ${s[n7.fidgetwidgets.ghost.GX]} vs $gx")
            ghostVomit(context, check)
        }

        /** His digital sick (GhostVomit, only in a home screen document): he holds still while it comes, then roams again. */
        private fun ghostVomit(context: Context, check: (String, Boolean, String) -> Unit) {
            val V = n7.fidgetwidgets.ghost.Visits
            val was = V.away(context)
            V.pretend(context, ""); val anywhere = V.anywhere; V.anywhere = true
            n7.fidgetwidgets.ghost.GhostVomit.pretend(context, true)
            val s = try { of { n7.fidgetwidgets.ghost.GhostDef.document(context, WidgetEngine.profile(), homeScreen = true) } }
            finally { n7.fidgetwidgets.ghost.GhostVomit.pretend(context, false); V.pretend(context, was); V.anywhere = anywhere }
            s.run(0.6f)
            val xs = ArrayList<Float>()
            repeat(36) { s.run(0.1f); xs += s[n7.fidgetwidgets.ghost.GX] }       // 0.6 .. 4.2 s: the sick comes and goes back
            check("throwing up he holds still", xs.max() - xs.min() < 4f, "x ${xs.min()}..${xs.max()}")
            val after = ArrayList<Float>()
            repeat(80) { s.run(0.1f); after += s[n7.fidgetwidgets.ghost.GX] }    // then 8 s more
            check("after it he roams again", after.max() - after.min() > 10f, "x ${after.min()}..${after.max()}")
        }
    }
}
