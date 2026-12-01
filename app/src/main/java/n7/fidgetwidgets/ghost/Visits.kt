package n7.fidgetwidgets.ghost

import android.content.Context
import android.content.Intent
import n7.fidgetwidgets.ghost.GhostArt.BODY_W
import n7.fidgetwidgets.ghost.GhostArt.HB
import n7.fidgetwidgets.ghost.GhostArt.PAD
import n7.fidgetwidgets.ghost.GhostArt.SLICES
import n7.fidgetwidgets.ghost.GhostArt.U
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.times

/**
 * Glitch goes visiting game widgets (the owner, 30.11.2026: start with tic-tac-toe, visit often, with a condition, and
 * mark the widgets he can visit with a small ghost). Only to a game that is on the home screen.
 *
 * When he goes:
 *  - on his own, often (the owner: 20 minutes was far too long, nobody keeps the screen on that long): checked every
 *    ~3 minutes while the screen is on (the alarm does not wake the phone), in the daytime (8-23 h), if nobody has
 *    touched him for 3 minutes, the game has not been played for a minute (a fresh document starts a new board, so a
 *    game in progress is never cut), and his last visit began at least 3 minutes ago; of the widgets that would have
 *    him ([OWN]), he picks the one he has not been to the longest;
 *  - the condition (the owner's idea): three losses to the tic-tac-toe bot in a row, and Glitch comes to play instead
 *    of it and gives in.
 * When he comes back: you beat him (he is glad and flies home), a tap on the sign in his own widget, or after
 * 12 minutes without a move in the game.
 *
 * While away, his own widget shows an empty room with a sign; the game draws him instead of its bot. Both are new
 * documents sent by the app (what is in a document's memory cannot be changed from outside); the score of the game
 * rides on every tap ([seen]) and is put back into the new document.
 */
object Visits {
    const val TICTAC = "tictac"
    const val WATER = "water"
    const val TOWER = "tower"
    const val MINES = "mines"
    const val RUNNER = "runner"
    const val FLUFF = "fluff"
    const val CATCH = "catch67"
    /** The sand of the «Вода и песок» widget (only while it holds sand and the service draws it). */
    const val SAND = "sand"
    /** The useless machine: he comes to a bored one and plays with its lever (useless/UselessGuest.kt). */
    const val USELESS = "useless"

    /** A widget he can visit: its key, the sign in his own widget meanwhile, its two sizes, how to send it again. */
    private class Spot(val key: String, val sign: String, val wide: Class<*>, val square: Class<*>, val send: (Context) -> Unit)
    private val SPOTS = listOf(
        Spot(TICTAC, "ушёл в крестики-нолики", n7.fidgetwidgets.tictac.TicTacWidget::class.java, n7.fidgetwidgets.tictac.TicTacSqWidget::class.java) {
            n7.fidgetwidgets.tictac.TicTacDef.refresh(it); n7.fidgetwidgets.tictac.TicTacSqDef.refresh(it) },
        Spot(WATER, "ушёл к воде", n7.fidgetwidgets.water.WaterWidget::class.java, n7.fidgetwidgets.water.WaterSqWidget::class.java) {
            n7.fidgetwidgets.water.WaterDef.refresh(it); n7.fidgetwidgets.water.WaterSqDef.refresh(it) },
        Spot(TOWER, "ушёл строить башню", n7.fidgetwidgets.tower.TowerWidget::class.java, n7.fidgetwidgets.tower.TowerSqWidget::class.java) {
            n7.fidgetwidgets.tower.TowerDef.refresh(it); n7.fidgetwidgets.tower.TowerSqDef.refresh(it) },
        Spot(MINES, "ушёл к сапёру", n7.fidgetwidgets.mines.MinesWidget::class.java, n7.fidgetwidgets.mines.MinesSqWidget::class.java) {
            n7.fidgetwidgets.mines.MinesDef.refresh(it); n7.fidgetwidgets.mines.MinesSqDef.refresh(it) },
        Spot(RUNNER, "ушёл на пробежку", n7.fidgetwidgets.runner.RunnerWidget::class.java, n7.fidgetwidgets.runner.RunnerWidget::class.java) {
            n7.fidgetwidgets.runner.RunnerDef.refresh(it) },
        Spot(CATCH, "держит табло 6-7", n7.fidgetwidgets.catch67.Catch67Widget::class.java, n7.fidgetwidgets.catch67.Catch67SqWidget::class.java) {
            n7.fidgetwidgets.catch67.Catch67Def.refresh(it); n7.fidgetwidgets.catch67.Catch67SqDef.refresh(it) },
        Spot(SAND, "ищет клад в песке", n7.fidgetwidgets.liquid.LiquidWideWidget::class.java, n7.fidgetwidgets.liquid.LiquidWidget::class.java) {
            n7.fidgetwidgets.liquid.LiquidWidget.refresh(it) },
        Spot(USELESS, "играет с машиной", n7.fidgetwidgets.useless.UselessWidget::class.java, n7.fidgetwidgets.useless.UselessWidget::class.java) {
            n7.fidgetwidgets.useless.UselessWidget.refresh(it) },
        Spot(FLUFF, "прячется в пуху", n7.fidgetwidgets.fluff.FluffWidget::class.java, n7.fidgetwidgets.fluff.FluffWidget::class.java) {
            n7.fidgetwidgets.fluff.FluffDef.refresh(it) },
    )
    private fun spot(game: String) = SPOTS.first { it.key == game }
    /** Three hours in the daytime without a glass: he goes to the water widget and sits there, sad, until one. */
    const val THIRST = 3 * 3600_000L
    const val ACTION_TICK = "n7.fidgetwidgets.ghost.VISIT_TICK"
    private const val REQUEST = 1540
    private const val EVERY = 3 * 60_000L
    const val IDLE_GHOST = 3 * 60_000L
    const val IDLE_GAME = 60_000L
    /** Between two visits of his own (the owner, 01.12.2026: «надо все в 3 минуты делать»; was 10). */
    const val GAP = 3 * 60_000L
    const val STAY_IDLE = 12 * 60_000L

    private fun prefs(context: Context) = context.getSharedPreferences("ghost_visits", Context.MODE_PRIVATE)

    /** Where he is now: "" at home, or the game's key. */
    fun away(context: Context): String = (prefs(context).getString("away", "") ?: "").takeIf { k -> k.isEmpty() || SPOTS.any { it.key == k } } ?: ""   // a game he no longer visits (6-7, 01.12.2026): home
    fun at(context: Context, game: String) = away(context) == game

    /** The game's score as last seen on a tap: you, bot. */
    fun score(context: Context) = prefs(context).getInt("you", 0) to prefs(context).getInt("bot", 0)

    /** A finished game, counted once by its number: returns the losses in a row. */
    fun result(context: Context, game: Int, lost: Boolean, of: String = ""): Int {
        val p = prefs(context)
        val (stored, losses) = Rules.count(p.getInt("lastGame$of", -1), p.getInt("losses$of", 0), game, lost)
        p.edit().putInt("lastGame$of", game).putInt("losses$of", stored).apply()
        return losses
    }

    /** A tap on a game he may be visiting: it is being played (he stays while it is). */
    fun played(context: Context) = prefs(context).edit().putLong("gameTap", System.currentTimeMillis()).apply()

    /** A tap on [game], whether he is there or not: which game is being played now. */
    fun touch(context: Context, game: String) {
        val now = System.currentTimeMillis()
        prefs(context).edit().putLong("tap_$game", now).apply { if (away(context) == game) putLong("gameTap", now) }.apply()
    }

    /** Left alone this long, the game he is visiting gives him up to a game being played (the owner, 30.11.2026). */
    const val MOVE_IDLE = 2 * 60_000L

    /**
     * [game]'s condition for a visit came true. He comes from home; or, if he is visiting another game nobody has played
     * for [MOVE_IDLE], he moves over: he goes where you play. Never from the water (he waits there for a glass) and never
     * from a game being played now.
     */
    fun want(context: Context, game: String) {
        val here = away(context)
        val now = System.currentTimeMillis()
        if (Rules.goes(now, game, here, prefs(context).getLong("tap_$here", 0L)).isEmpty()) return
        if (here.isEmpty()) return goTo(context, game)
        if (!ghostPlaced(context) || !placed(context, game)) return
        prefs(context).edit().putString("away", game).putLong("since", now).putLong("gameTap", now).putLong("been_$game", now).apply()
        android.util.Log.i("Visits", "Glitch moves from $here to $game")
        sendAll(context)
    }

    /** A game's own reason to call him (the sand: its treasure is buried), in the daytime only: he sleeps at night. */
    fun call(context: Context, game: String) {
        if (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 8..22) want(context, game)
    }

    /** Where he goes on his own (the others he visits only when called: a lost game, a buried grain, thirst). */
    private val OWN = listOf(TICTAC, USELESS)

    /** The rules alone, without the phone (tested in VisitRulesTest). */
    object Rules {
        /** Of (game, when he was last there), the one he has not been to the longest; the first of equals. Null: none. */
        fun pick(open: List<Pair<String, Long>>): String? = open.minByOrNull { it.second }?.first

        /**
         * One finished game [game] (counted once: a second tap on the same ended game changes nothing): [lost] adds a loss,
         * anything else ends the run. Returns (what to keep, the losses in a row now); three of them call Glitch and the
         * count starts again.
         */
        fun count(lastGame: Int, losses: Int, game: Int, lost: Boolean): Pair<Int, Int> {
            if (lastGame == game) return losses to losses
            val now = if (lost) losses + 1 else 0
            return (if (now >= LOSSES) 0 else now) to now
        }
        const val LOSSES = 3

        /** Time to go on his own. All times in ms; [hour] of the day. */
        fun goes(now: Long, hour: Int, ghostTap: Long, gameTap: Long, since: Long) =
            hour in 8..22 && now - ghostTap > IDLE_GHOST && now - gameTap > IDLE_GAME && now - since > GAP

        /** Where he goes when [game] calls ([here]: where he is, "" at home; [hereTap]: the last tap there). "" = he stays put. */
        fun goes(now: Long, game: String, here: String, hereTap: Long): String = when {
            here == game -> ""
            here.isEmpty() -> game
            here == WATER -> ""                       // he waits at the water for a glass
            now - hereTap < MOVE_IDLE -> ""           // the game he is in is being played
            else -> game                              // he goes where you play
        }

        /** Time to come back home from the game. */
        fun returns(now: Long, gameTap: Long, gamePlaced: Boolean) = !gamePlaced || now - gameTap > STAY_IDLE
    }

    /** He came home a moment ago: his widget's new document flies him in from the edge instead of standing him there. */
    /** When the visit now on began (ms); a game may pick its part from it. */
    fun sinceMs(context: Context) = prefs(context).getLong("since", 0L)

    fun justHome(context: Context) = System.currentTimeMillis() - prefs(context).getLong("homeAt", 0L) < 15_000L

    /** Comes home after [delayMs]: the game's farewell (a wave, then off past the edge) plays before the documents change. */
    fun comeHomeLater(context: Context, delayMs: Long, from: String = away(context)) {
        val app = context.applicationContext
        // only if he is still there: meanwhile he may have gone to help in another game
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ if (away(app) == from) comeHome(app) }, delayMs)
    }

    fun ghostTouched(context: Context) = prefs(context).edit().putLong("ghostTap", System.currentTimeMillis()).apply()

    /** A tap on the game: its score and when it was played. */
    fun seen(context: Context, you: Int, bot: Int) =
        prefs(context).edit().putInt("you", you).putInt("bot", bot).putLong("gameTap", System.currentTimeMillis()).apply()

    /** His own widget is on the home screen: without it he goes nowhere and shows up nowhere (the owner, 30.11.2026). */
    fun lives(context: Context) = ghostPlaced(context)
    private fun ghostPlaced(context: Context) = InkWidgets.placed(context, GhostWidget::class.java) || InkWidgets.placed(context, GhostWideWidget::class.java)
    private fun tictacPlaced(context: Context) =
        InkWidgets.placed(context, n7.fidgetwidgets.tictac.TicTacWidget::class.java) || InkWidgets.placed(context, n7.fidgetwidgets.tictac.TicTacSqWidget::class.java)
    private fun waterPlaced(context: Context) =
        InkWidgets.placed(context, n7.fidgetwidgets.water.WaterWidget::class.java) || InkWidgets.placed(context, n7.fidgetwidgets.water.WaterSqWidget::class.java)
    private fun placed(context: Context, game: String) = spot(game).let { InkWidgets.placed(context, it.wide) || InkWidgets.placed(context, it.square) } &&
        (game != SAND || n7.fidgetwidgets.liquid.MatterSettings.isSand(context))

    // ---- one Glitch on the whole home screen (the owner, 30.11.2026: no copies anywhere). Where two sizes of a widget
    // stand, he lives in or visits only one of them: the wide one when it is there.
    private fun one(context: Context, wide: Class<*>, square: Class<*>): Class<*> = if (InkWidgets.placed(context, wide)) wide else square
    /** The ghost widget he lives in. */
    fun home(context: Context): Class<*> = one(context, GhostWideWidget::class.java, GhostWidget::class.java)
    /** The copy of [game] he visits. */
    fun host(context: Context, game: String): Class<*> = spot(game).let { one(context, it.wide, it.square) }
    /** He is at [game] and it is the copy [provider]. */
    fun at(context: Context, game: String, provider: Class<*>) = at(context, game) && (anywhere || (host(context, game) == provider && ghostPlaced(context)))
    /** Debug self-check (DocSim) only: he counts as present in any copy, whatever stands on the phone's home screen. */
    @Volatile var anywhere = false
    /** He is in this ghost widget now ([provider]): at home, not out, and it is his home copy. */
    fun inside(context: Context, provider: Class<*>) = away(context).isEmpty() && !peeking(context) && (anywhere || home(context) == provider)

    /** What the sign in his own widget says while he is out. */
    fun where(context: Context, provider: Class<*>): String = when {
        away(context).isNotEmpty() -> spot(away(context)).sign; peeking(context) -> "на минутку отошёл"
        home(context) != provider -> "Глитч в соседнем окне"; else -> "" }

    /** He is looking in on a glass of water for a moment (his own widget shows the sign meanwhile). */
    fun peeking(context: Context) = System.currentTimeMillis() < prefs(context).getLong("peekUntil", 0L)

    /**
     * A glass while he is visiting the game: water matters more (the owner, 30.11.2026), so he leaves the game for the
     * water: the game's bot is back, the water's new document flies him in, his own widget shows the sign for a moment.
     * Returns false when he was not at the game.
     */
    fun summon(context: Context): Boolean {
        if (away(context).isEmpty() || away(context) == WATER) return false
        val now = System.currentTimeMillis()
        prefs(context).edit().putString("away", "").putLong("peekAt", now).putLong("peekUntil", now + 2_600L).putLong("calledAt", now).apply()
        android.util.Log.i("Visits", "Glitch leaves the game for the water")
        sendAll(context)
        val app = context.applicationContext
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            prefs(app).edit().putLong("homeAt", System.currentTimeMillis()).apply()
            GhostDef.refresh(app); GhostWideDef.refresh(app)
        }, 2_700L)
        return true
    }
    /** He was called to the water a moment ago: its new document starts with him flying in. */
    fun called(context: Context) = System.currentTimeMillis() - prefs(context).getLong("calledAt", 0L) < 4_000L

    /** A glass: he looks in on the water for a moment, and his own widget is empty meanwhile (there is one Glitch). */
    fun peek(context: Context) {
        val p = prefs(context); val now = System.currentTimeMillis()
        if (!ghostPlaced(context) || away(context).isNotEmpty() || now - p.getLong("peekAt", 0L) < 5_000L) return
        p.edit().putLong("peekAt", now).putLong("peekUntil", now + 2_600L).apply()
        GhostDef.refresh(context); GhostWideDef.refresh(context)
        val app = context.applicationContext
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            prefs(app).edit().putLong("homeAt", System.currentTimeMillis()).apply()
            GhostDef.refresh(app); GhostWideDef.refresh(app)
        }, 2_700L)
    }

    fun goTo(context: Context, game: String) {
        if (!ghostPlaced(context) || !placed(context, game)) return
        val now = System.currentTimeMillis()
        prefs(context).edit().putString("away", game).putLong("since", now).putLong("gameTap", now).putLong("been_$game", now).apply()
        android.util.Log.i("Visits", "Glitch goes to $game")
        sendAll(context)
    }

    /** Debug self-check only: says where he is without sending anything. */
    fun pretend(context: Context, game: String) = prefs(context).edit().putString("away", game).apply()

    fun comeHome(context: Context) {
        if (away(context).isEmpty()) return
        prefs(context).edit().putString("away", "").putLong("ghostTap", System.currentTimeMillis()).putLong("homeAt", System.currentTimeMillis()).apply()
        android.util.Log.i("Visits", "Glitch is home")
        sendAll(context)
    }

    private fun sendAll(context: Context) {
        GhostDef.refresh(context); GhostWideDef.refresh(context)
        for (sp in SPOTS) sp.send(context)
    }

    /** The alarm: maybe go, maybe come back; then the next one. */
    fun tick(context: Context) {
        val p = prefs(context); val now = System.currentTimeMillis()
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val water = n7.fidgetwidgets.water.Water
        if (away(context) == WATER) {
            // he waits at the water for a glass; not past bedtime, not for ever
            if (!waterPlaced(context) || hour !in 8..22 || water.count(context) >= water.goal(context) || now - p.getLong("since", 0L) > 2 * 3600_000L) comeHome(context)
        } else if (away(context) == USELESS) {
            // his pantomime is long over (the app was gone before it could send him home)
            if (now - p.getLong("since", 0L) > (n7.fidgetwidgets.useless.UselessGuest.LEN * 1000).toLong() + 5_000L) comeHome(context)
        } else if (away(context).isNotEmpty()) {
            if (Rules.returns(now, p.getLong("gameTap", 0L), placed(context, away(context)))) comeHome(context)
        } else if (waterPlaced(context) && hour in 9..22 && water.count(context) < water.goal(context) &&
            now - maxOf(water.drankAt(context), p.getLong("since", 0L)) > THIRST) {
            goTo(context, WATER)
        } else if (Rules.goes(now, hour, p.getLong("ghostTap", 0L), p.getLong("gameTap", 0L), p.getLong("since", 0L))) {
            // on his own: of the widgets that would have him now, the one he has not been to the longest (the owner,
            // 01.12.2026). Help where you lose is not here: the games call him themselves (want), at once.
            val open = OWN.filter { placed(context, it) && (it != USELESS || now - p.getLong("tap_$USELESS", 0L) > n7.fidgetwidgets.useless.UselessGuest.BORED_MS) }
            Rules.pick(open.map { it to p.getLong("been_$it", 0L) })?.let { goTo(context, it) }
        }
        schedule(context)
    }

    fun schedule(context: Context) {
        if (!ghostPlaced(context)) return
        val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val intent = android.app.PendingIntent.getBroadcast(context, REQUEST, Intent(context, GhostWidget::class.java).setAction(ACTION_TICK),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        // a short wait while he is away (to come back in time), the usual pause at home
        val wait = if (away(context).isNotEmpty()) 4 * 60_000L else EVERY
        // RTC, not RTC_WAKEUP: a sleeping phone is not woken, the check simply runs when the screen comes on
        try { alarms.setWindow(android.app.AlarmManager.RTC, System.currentTimeMillis() + wait, 60_000L, intent) } catch (t: Throwable) { android.util.Log.w("Visits", "no alarm", t) }
    }
}

/**
 * Glitch small, for a visit: body slices, tail and eyes of his current look, at ([x], [y]) = the top of his head's
 * centre, [s] times his size. [glitch] 0..1 scatters his lines; [joy] makes him bounce. [look]: a look of the widget he
 * visits (his paper one in a paper world, the 3D one in a 3D world, the owner 30.11.2026) instead of his own.
 */
fun Ink.miniGhost(context: Context, x: X, y: X, s: Float, t: X, glitch: X, alpha: X? = null, look: Int? = null) {
    val id = look ?: Ghosts.style(context)
    val look = GhostArt.look(id)
    // eyes light on the dark looks (neon, negative), dark on the rest
    val eye = Ghosts.eye(id)
    val glint = Ghosts.glint(id)
    val tailX = floatArrayOf(0f, 0.14f, -0.06f, 0.22f)
    at(x, y, null, k(s), k(s)) {
        for (kk in 3 downTo 0) {
            val b = look.bars[0][kk]
            val bx = sin(t * 3.2f - kk * 0.9f) * (U * 0.1f * (kk + 1)) + tailX[kk] * U + sin(t * 61f + kk * 5.1f) * (U * 0.7f) * glitch
            at(bx, k(HB * U + 0.12f * U + kk * 0.3f * U)) { image(b.bmp, b.enc, -b.w / 2f, -PAD, b.w, b.h, alpha) }
        }
        for (i in 0 until SLICES) {
            val sl = look.slices[0][i]
            at(sin(t * 61f + i * 7.3f) * (U * 0.8f) * glitch, k(0f)) { image(sl.bmp, sl.enc, -BODY_W / 2f, sl.y0, sl.w, sl.h, alpha) }
        }
        val ew = U * 0.24f; val eh = U * 0.42f
        val blink = n7.fidgetwidgets.ink.window((t + 1f) % 3.9f, 0f, 0.14f)
        for (side in listOf(-1f, 1f)) {
            val ex = side * U * 0.38f
            box(k(ex - ew / 2f), k(U * 1.05f) - (1f - blink * 0.85f) * (eh / 2f), k(ew), (1f - blink * 0.85f) * eh, 6f, eye)
            circle(k(ex - ew * 0.15f), k(U * 1.05f - eh * 0.2f), (1f - blink) * (ew * 0.2f), glint)
        }
        box(-U * 0.09f, U * 1.4f, U * 0.18f, U * 0.05f, 1.3f, eye)
    }
}

/** What Glitch says over his head: a white rounded bubble, its right end near the point (the bubble sits up and left). */
fun Ink.ghostSay(text: String) {
    val wdt = text.length * 6.6f + 18f
    box(-wdt + 26f, -15f, wdt, 24f, 12f, 0xF2F1EFE9.toInt())
    words(text, -wdt / 2f + 26f, 2f, 12f, 0xFF111111.toInt(), anchor = 0f, bold = true)
}

/** The small mark on a widget Glitch can visit: a tiny ghost of a few strokes, dim ultraviolet. ([x], [y]): its top centre. */
fun Ink.ghostMark(x: Float, y: Float, color: Int = 0xFF7B4FB0.toInt()) {
    circle(x, y + 5f, 5f, color)
    box(x - 5f, y + 5f, 10f, 6f, 0f, color)
    box(x - 5f, y + 12.5f, 9f, 1.8f, 0.9f, color)
    box(x - 3.5f, y + 15.3f, 6f, 1.8f, 0.9f, color)
    circle(x - 2f, y + 6f, 1.1f, 0xFF0B0B0C.toInt()); circle(x + 2f, y + 6f, 1.1f, 0xFF0B0B0C.toInt())
}
