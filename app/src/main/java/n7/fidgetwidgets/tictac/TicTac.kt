package n7.fidgetwidgets.tictac

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.miniGhost
import kotlin.random.Random

/**
 * Tic-tac-toe against a rude bot, as a terminal (the look the owner chose: variant A, dots). A black
 * card: the board on the left, crosses and noughts made of dots; on the right the score in dot digits
 * and a three-line console into which the bot types its insults letter by letter. No character, no
 * decoration. Tap the console and the bot snaps back. Easter egg: beat it twice in a row and it
 * "crashes": noise over the screen, garbage in the console, НЕ СЧИТАЕТСЯ.
 *
 * The whole game is in the document's memory: the nine cells, whose turn it is, and the bot's
 * choice, worked out by formulas: finish its own line if it can, else block the player's, else the
 * best free cell (centre, corners, edges, with a little dice). It does not see forks, so it can be beaten.
 *
 * Glitch visits (ghost/Visits.kt): after three losses in a row he comes to play instead of the bot, and gives in (blocks
 * nothing, finishes nothing). His noughts are little dot ghosts, he blinks into the cell he takes and floats back, dances
 * if he wins anyway, scatters into lines and flies home when you win. 
 */
class TicTacWidget : InkProvider(TicTacDef)
class TicTacSqWidget : InkProvider(TicTacSqDef)

/** The same game on a 2×2 square: the score, the board, and one line for the bot. It shares the app's copy of the game. */
object TicTacSqDef : InkDef("tictacsq", 260f, 260f, TicTacSqWidget::class.java, 1340, 4530) {
    override fun document(context: Context, profile: Profile, homeScreen: Boolean) = TicTacDef.square(context, profile, if (homeScreen) touchActionId() else null)
    override fun ink(context: Context) = TicTacDef.squareInk(context)
    override fun env(context: Context, t: Float) = TicTacDef.env(context, t)
    override fun moving(t: Float) = TicTacDef.moving(t)
    override fun tap(context: Context, x: Float, y: Float) = TicTacDef.tapAt(context, x, y, false)
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = TicTacDef.tapWith(context, x, y, extra)
    override fun samples(context: Context) = TicTacDef.samples(context)
    override fun tapZones(context: Context) = TicTacDef.zonesFor(false)
}

object TicTacDef : InkDef("tictac", 520f, 260f, TicTacWidget::class.java, 1320, 4520) {
    const val EGG_LEN = 3.6f
    private const val THINK = 1f
    private val LINES = listOf(intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8), intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8), intArrayOf(0, 4, 8), intArrayOf(2, 4, 6))
    private val PREF = floatArrayOf(3f, 1f, 3f, 1f, 5f, 1f, 3f, 1f, 3f)
    private val NAMES = listOf("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3", "C3")

    private const val BG = 0xFF0B0B0C.toInt()
    private const val SEAT = 0xFF17191C.toInt()
    private const val FG = 0xFFF1EFE9.toInt()
    private const val DIM = 0xFF8E8C86.toInt()
    private const val FAINT = 0xFF3A3D43.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)

    /** Where things are on the card: the board's corner and cell, the score's and the console's left edge. */
    private class Lay(val wide: Boolean) {
        val bx = if (wide) 30f else 43f
        val by = if (wide) 30f else 44f
        val c = if (wide) 66f else 58f
        val rx = if (wide) 262f else 18f
        val right = if (wide) 500f else 244f
        fun cx(i: Int) = bx + (i % 3) * c + c / 2f
        fun cy(i: Int) = by + (i / 3) * c + c / 2f
    }
    private val WIDE = Lay(true)
    /** Debug self-check (DocSim): the centre of cell [i] on the wide card, in drawing units. */
    internal fun cellCentre(i: Int) = floatArrayOf(WIDE.cx(i), WIDE.cy(i))
    private val SQUARE = Lay(false)
    fun square(context: Context, profile: Profile, touch: Int?) = build(context, profile, touch, SQUARE)
    fun squareInk(context: Context) = draw(context, SQUARE)

    // what the bot types
    private val START = listOf("ну давай, удиви меня", "опять ты? мало было?", "ходи уже, гений", "я даже не разогрелся", "крестики твои, победа моя")
    private val TAUNT = listOf("серьёзно? туда?", "моя бабушка ходит лучше", "ха. ха. ха.", "смело. и глупо", "ты это специально?", "жалкое зрелище", "думал долго, а толку",
        "мне тебя почти жаль", "ход новичка. классика", "так играют только дети")
    private val GLOAT = listOf("иди тренируйся на кошках", "лёгкая прогулка", "больно было смотреть", "ещё разок, неудачник?", "я даже не старался")
    private val WHINE = listOf("тебе просто повезло", "я поддавался. честно", "экран был грязный", "не считается. переиграем", "ты жульничал, я видел")
    private val TIE = listOf("ничья. позор нам обоим", "скукота. давай ещё", "не проиграл. уже успех")
    private val POKE = listOf("руки убрал", "не трогай, я думаю", "щекотно. прекрати", "лапы прочь от гения")
    private val NOISE = listOf("#@%&!! ▒▒▓░ ▓▒ 0x67", "▓▒░ SEGFAULT ░▒▓ %%", "!!&#  ▒▒ 6-7 ▒▒  #&!!")

    // 5×7 dot digits, 7×7 dot marks
    private val DIGITS = listOf("01110 10001 10001 10001 10001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00010 00100 01000 11111", "11110 00001 00001 01110 00001 00001 11110",
        "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "00110 01000 10000 11110 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000",
        "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00010 01100")
    private const val CROSS = "1000001 0100010 0010100 0001000 0010100 0100010 1000001"
    private const val NOUGHT = "0011100 0100010 1000001 1000001 1000001 0100010 0011100"
    /** Glitch's mark while he plays: a little ghost of dots, eyes left out, a ragged tail. */
    private const val GHOSTY = "0011100 0111110 1101011 1111111 1111111 1111110 0101011"

    // what Glitch says when he plays instead of the bot (kind, a little cheeky)
    private val G_START = listOf("бу! сегодня я за бота", "бот ушёл, играю я", "я призрак, мне можно всё", "ходи, я подожду. вечно", "сыграем? я не кусаюсь")
    private val G_TAUNT = listOf("ууу, страшный ход", "сквозь стену вижу твой план", "хи-хи. туда?", "я бы туда не ходил", "мне не страшно. почти", "о, смелый ход", "щас как глюкну",
        "я тут полетаю рядом", "а я вот так", "интересно, интересно")
    private val G_GLOAT = listOf("бу! я выиграл", "призраки не проигрывают", "ещё партейку? я не устаю", "хи-хи, глюк в мою пользу", "танцую!")
    private val G_WHINE = listOf("ура, ты победил! я домой", "вот видишь, можешь! пока", "молодец. лечу к себе", "я поддавался. тсс. пока", "так держать! ухожу сквозь стену")
    private val G_TIE = listOf("ничья. призрачная", "никто не выиграл. бу", "ещё разок? по-дружески")
    private val G_POKE = listOf("щекотно!", "сквозь меня не тыкают", "ой, я рассыпаюсь", "эй, я думаю")

    private object E {
        const val T = 0
        const val CELL = 1          // 9: what is in each cell (0, 1 cross, 2 nought)
        const val PUT = 10          // 9: since each cell was filled
        const val LINE = 19         // 8: this line is complete
        const val PW = 27; const val BW = 28; const val TIE = 29; const val YOU = 30; const val BOT = 31
        const val PH = 32; const val SAID = 33; const val POKE = 34; const val ET = 35; const val MARKS = 36
        const val WAIT = 37; const val LP = 38; const val LB = 39; const val NOUGHTS = 40
        const val ST = 41           // since the document started (Glitch flies in)
        const val SIZE = 42
    }
    private val t = V(E.T)
    private val et = V(E.ET)

    // ---- memory
    // Only what must be remembered from frame to frame lives here; everything worked out from it (whose mark is where, the
    // lines, the bot's scores, the taps) is a formula beside the memory. The player goes through every memory slot's
    // formula once per slot per frame (remote-core ParticlesLoop.paint calls updateVariables after loading each slot), so
    // the cost grows with slots squared: 188 slots took a whole core on the home screen (30.11.2026), 44 do not.
    internal const val C = FIRST          // 9 cells
    private const val AT = FIRST + 9      // 9: when each cell was filled
    internal const val WAIT = FIRST + 18      // the bot is to move
    private const val MOVE_AT = FIRST + 19
    private const val GO = FIRST + 20         // the bot moves on this frame
    internal const val PWIN = FIRST + 21
    internal const val BWIN = FIRST + 22
    private const val FULL = FIRST + 23
    internal const val OVER = FIRST + 24
    private const val WAS = FIRST + 25
    private const val ENDED = FIRST + 26
    private const val END_AT = FIRST + 27
    internal const val YOU = FIRST + 28
    internal const val BOTS = FIRST + 29
    private const val NEWG = FIRST + 30
    internal const val GAME = FIRST + 31
    private const val ROW = FIRST + 32        // the player's wins in a row
    private const val EGG = FIRST + 33
    private const val POKE_AT = FIRST + 34
    private const val NEV = FIRST + 35        // how many things have happened (feeds the phrase dice)
    private const val PH = FIRST + 36
    private const val SAID_AT = FIRST + 37
    private const val LP = FIRST + 38         // the player's last cell
    private const val LB = FIRST + 39         // the bot's
    private const val INIT = FIRST + 40       // the document's first frame (the score is put back)
    private const val BORN = FIRST + 41       // when the document started
    private const val SLOTS = 42

    private fun same(x: X, n: Int): X = 1f - step(abs(x - n.toFloat()) - 0.5f)
    /**
     * A dot pattern as one small picture, drawn once by the app and kept: the home screen then draws one image instead of
     * a circle per dot. (Each dot used to be its own drawing command, ~950 of them with every digit's ten patterns waiting
     * in their picks, and the launcher went through all of them 30 times a second: ~70% of a core, the phone lagged, 30.11.)
     */
    private class DotPic(val bmp: android.graphics.Bitmap, val enc: n7.fidgetwidgets.engine.EncodedImage, val w: Float, val h: Float, val pad: Float)
    private val dotPics = HashMap<String, DotPic>()

    private fun dotPic(pattern: String, pitch: Float, r: Float, color: Int): DotPic = synchronized(dotPics) {
        dotPics.getOrPut("$pattern|$pitch|$r|$color") {
            val rows = pattern.split(" ")
            val sc = 3f
            val pad = r + 1f
            val w = (rows[0].length - 1) * pitch + 2 * pad
            val h = (rows.size - 1) * pitch + 2 * pad
            val b = android.graphics.Bitmap.createBitmap((w * sc).toInt() + 1, (h * sc).toInt() + 1, android.graphics.Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(b); cv.scale(sc, sc)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            rows.forEachIndexed { j, row -> row.forEachIndexed { i, ch -> if (ch == '1') cv.drawCircle(pad + i * pitch, pad + j * pitch, r, paint) } }
            val out = java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
            DotPic(b, n7.fidgetwidgets.engine.EncodedImage(out.toByteArray(), b.width, b.height), b.width / sc, b.height / sc, pad)
        }
    }

    private fun Ink.dots(pattern: String, x: Float, y: Float, pitch: Float, r: Float, color: Int) {
        val d = dotPic(pattern, pitch, r, color)
        image(d.bmp, d.enc, x - d.pad, y - d.pad, d.w, d.h)
    }

    /** A number 00..99 in dot digits, its top-left at ([x], [y]). */
    private fun Ink.dotNumber(value: X, x: Float, y: Float, color: Int) {
        val places = listOf(floor(value / 10f) % 10f, value % 10f)
        for ((place, digit) in places.withIndex()) for (n in 0..9) pick(digit, n) { dots(DIGITS[n], x + place * 22f, y, 3.4f, 1.35f, color) }
    }

    // =========================================================================================== the drawing
    private fun draw(context: Context, l: Lay): Ink = Ink().apply {
        val guest = n7.fidgetwidgets.ghost.Visits.at(context, n7.fidgetwidgets.ghost.Visits.TICTAC, if (l.wide) TicTacWidget::class.java else TicTacSqWidget::class.java)
        val pw = V(E.PW); val bw = V(E.BW); val tie = V(E.TIE); val ph = V(E.PH); val said = V(E.SAID); val poke = V(E.POKE); val marks = V(E.MARKS)
        val waiting = V(E.WAIT); val noughts = V(E.NOUGHTS)
        val egg = window(et, 0f, EGG_LEN)
        val over = clamp01(pw + bw + tie)
        val lw = if (l.wide) 520f else 260f
        box(0f, 0f, lw, 260f, 0f, BG)

        // ---- the board: seats, marks of dots, the winning stroke; it shakes when the bot crashes
        at(sin(et * 71f) * 3f * egg, sin(et * 53f) * 2f * egg) {
            val pitch = l.c / 11f
            val inset = (l.c - pitch * 6f) / 2f
            for (i in 0 until 9) {
                val x = l.bx + (i % 3) * l.c; val y = l.by + (i / 3) * l.c
                box(x + 3f, y + 3f, l.c - 6f, l.c - 6f, 10f, SEAT)
                val cell = V(E.CELL + i); val put = V(E.PUT + i)
                only(same(cell, 0)) { circle(l.cx(i), l.cy(i), 2f, FAINT) }
                val pop = spring(put, 18f, 6f) * 0.3f + clamp01(put * 10f)
                gate(same(cell, 1), l.cx(i), l.cy(i)) { at(k(l.cx(i)), k(l.cy(i)), null, pop) { dots(CROSS, inset - l.c / 2f, inset - l.c / 2f, pitch, pitch * 0.38f, FG) } }
                gate(same(cell, 2), l.cx(i), l.cy(i)) { at(k(l.cx(i)), k(l.cy(i)), null, pop) { dots(if (guest) GHOSTY else NOUGHT, inset - l.c / 2f, inset - l.c / 2f, pitch, pitch * 0.38f, RED) } }
            }
            for ((n, line) in LINES.withIndex()) {
                val a = line[0]; val b = line[2]
                only(V(E.LINE + n) * pw) { line(k(l.cx(a)), k(l.cy(a)), k(l.cx(b)), k(l.cy(b)), 5f, 0x8CF1EFE9.toInt()) }
                only(V(E.LINE + n) * bw) { line(k(l.cx(a)), k(l.cy(a)), k(l.cx(b)), k(l.cy(b)), 5f, 0x8CB03DFF.toInt()) }
            }
        }

        // ---- the score: two dot numbers, each with its owner written under it
        val sy = if (l.wide) 28f else 10f
        val sx = if (l.wide) l.rx else 70f
        dotNumber(V(E.YOU), sx, sy, FG)
        dotNumber(V(E.BOT), sx + 78f, sy, RED)
        circle(sx + 58f, sy + 6f, 1.4f, DIM); circle(sx + 58f, sy + 15f, 1.4f, DIM)
        if (l.wide) { words("ты", sx, sy + 40f, 11f, DIM); words(if (guest) "глитч" else "бот", sx + 78f, sy + 40f, 11f, DIM); box(l.rx, 84f, l.right - l.rx, 1f, 0f, 0xFF222428.toInt()) }

        // ---- the bot's line: only the bot speaks here. Its name, three dots while it thinks, and what it says, which stays until the next thing happens
        val y3 = if (l.wide) 142f else 246f
        if (l.wide) {
            words(if (guest) "ГЛИТЧ" else "БОТ", l.rx, 112f, 11f, RED, bold = true)
            only(waiting * (1f - over) * (1f - egg)) { for (d in 0 until 3) circle(k(l.rx + 34f + d * 8f), k(108f) - clamp01(sin(t * 6f - d * 0.9f)) * 3f, k(1.6f), DIM) }
        }
        fun say(on: X, lines: List<String>) {
            val pick = floor(ph * lines.size.toFloat())
            for ((j, text) in lines.withIndex()) only(on * same(pick, j)) { words(text, l.rx, y3, if (l.wide) 15f else 13f, FG, bold = true) }
        }
        val poked = window(poke, 0f, 2.5f) * (1f - over) * (1f - egg)
        val playing = (1f - over) * (1f - poked) * (1f - egg)
        say(poked, if (guest) G_POKE else POKE)
        say(playing * (1f - step(marks - 0.5f)), if (guest) G_START else START)
        say(playing * step(marks - 0.5f), if (guest) G_TAUNT else TAUNT)
        say(bw * (1f - egg), if (guest) G_GLOAT else GLOAT); say(pw * (1f - egg), if (guest) G_WHINE else WHINE); say(tie * (1f - pw) * (1f - bw), if (guest) G_TIE else TIE)
        // a red tick beside a fresh line, so a new one is noticed
        only(window(said, 0f, 0.9f) * step(sin(said * 20f)) * (1f - egg)) { box(l.rx - 8f, y3 - 12f, 3f, 14f, 0f, RED) }
        if (l.wide) {
            only((1f - over) * (1f - step(marks - 0.5f))) { words("твой ход: тапни клетку", l.rx, 232f, 11f, 0xFF6B6A66.toInt()) }
            only((1f - over) * step(marks - 0.5f) * (1f - waiting)) { words("твой ход", l.rx, 232f, 11f, 0xFF6B6A66.toInt()) }
            only(over * (1f - egg)) { words("тап — ещё раз", l.rx, 232f, 11f, 0xFF6B6A66.toInt()) }
        }

        // no mark on the widget itself (the owner: it only gets in the way); the app's list shows a small ghost instead
        if (guest) guestGhost(context, l, pw, bw, said)

        // ---- the egg: the bot crashes
        only(egg) {
            val frame = floor(et * 9f) % 3f
            if (l.wide) {
                words("ERR 0x67: НЕ СЧИТАЕТСЯ", l.rx, 142f, 15f, RED, bold = true)
                for ((j, text) in NOISE.withIndex()) only(same(frame, j)) { words(text, l.rx, 168f, 13f, RED, bold = true) }
                only(step(et - 2.2f)) { words("перезагрузка…", l.rx, 194f, 13f, FG, bold = true) }
            } else {
                only(1f - step(et - 2.2f)) { words("ERR: НЕ СЧИТАЕТСЯ", l.rx, y3, 13f, RED, bold = true) }
                only(step(et - 2.2f)) { words("перезагрузка…", l.rx, y3, 13f, FG, bold = true) }
            }
            val q = Random(67)
            // the noise runs past the card's edges: on the home screen the widget is a little larger than the drawing
            // (it is fitted, not stretched), and lines stopping at the drawing's edge showed it as a frame
            for (n in 0 until 12) {
                val y = (et * (60f + q.nextFloat() * 160f) + q.nextFloat() * 340f) % 340f - 40f
                box(k(-120f), y, k(lw + 240f), k(2f + q.nextFloat() * 5f), 0f, if (n % 3 == 0) 0x33B03DFF else 0x1FF1EFE9)
            }
        }
    }

    /**
     * Glitch at the game: he floats at his place (the console's right end; on the square card, top right), blinks into
     * the cell he takes and floats back, dances when he wins, scatters into lines and is gone when he loses.
     */
    private fun Ink.guestGhost(context: Context, l: Lay, pw: X, bw: X, said: X) {
        val s = if (l.wide) 0.36f else 0.26f
        val homeX = if (l.wide) l.right - 26f else 236f
        val homeY = if (l.wide) 14f else 4f
        val lb = V(E.LB)
        val dance = bw * (1f - pw)
        // you won: he waves for a second (a hop and a tilt), then flies off past the right edge, lines trailing
        val wave = pw * window(said, 0f, 1.1f)
        val off = pw * smooth((said - 1.0f) / 1.0f)
        val gone = pw * step(said - 2.0f)
        // the start of a visit: he flies in from past the right edge
        val arrive = 1f - smooth(V(E.ST) / 1.1f)
        val lw = if (l.wide) 520f else 260f
        val fly = (arrive + off) * (lw - homeX + 90f)
        val bob = sin(t * 1.7f) * 3f + dance * (sin(t * 9f) * -7f) + wave * (clamp01(sin(said * 9f)) * -8f)
        var inCell: X = k(0f)
        for (i in 0 until 9) inCell = inCell + same(lb, i) * window(V(E.PUT + i), 0f, 0.9f) * same(V(E.CELL + i), 2)
        val home = clamp01(1f - inCell)
        only(home * (1f - gone)) {
            at(k(homeX) + fly, k(homeY) + bob, sin(t * 9f) * 10f * dance + sin(said * 12f) * 14f * wave) { miniGhost(context, k(0f), k(0f), s, t, clamp01((arrive + off) * 0.7f)) }
        }
        for (i in 0 until 9) {
            val put = V(E.PUT + i)
            only(same(lb, i) * window(put, 0f, 0.9f) * same(V(E.CELL + i), 2)) {
                // blinks in with scattered lines, hangs over the cell, then is gone (back at his place)
                val glitch = 1f - smooth(put / 0.18f) + smooth((put - 0.7f) / 0.2f)
                miniGhost(context, k(l.cx(i)), k(l.cy(i) - l.c * 0.62f) + sin(t * 3f) * 2f, if (l.wide) 0.34f else 0.3f, t, glitch)
            }
        }
    }

    // =========================================================================================== the document
    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray = build(context, profile, if (homeScreen) touchActionId() else null, WIDE)

    /** What the drawing needs that is worked out from the memory: each line complete, how many crosses and noughts. */
    private class Shown(val lines: List<RFloat>, val crosses: RFloat, val noughts: RFloat)

    private fun build(context: Context, profile: Profile, touch: Int?, l: Lay): ByteArray {
        // the score as last seen on a tap is put back: a new document (a visit, a refresh) keeps it
        val (seedYou, seedBot) = n7.fidgetwidgets.ghost.Visits.score(context)
        // Glitch gives in (he comes to help after three losses in a row): he neither blocks nor finishes lines
        val guest = n7.fidgetwidgets.ghost.Visits.at(context, n7.fidgetwidgets.ghost.Visits.TICTAC, if (l.wide) TicTacWidget::class.java else TicTacSqWidget::class.java)
        // worked out in [update], drawn through [values] (both run in the same pass, update first)
        var shown: Shown? = null
        // the console is the thing to poke: its lines on the wide card, the bottom line on the square one
        val pz = if (l.wide) floatArrayOf((l.rx + l.right) / 2f, 135f, (l.right - l.rx) / 2f, 43f) else floatArrayOf(130f, 240f, 126f, 16f)
        return InkDoc.build(
            profile.withEncodedImages(), if (l.wide) 520f else 260f, 260f, if (l.wide) "TicTac" else "TicTacSq", SLOTS, draw(context, l), BG, touch,
            update = {
                with(c) {
                    fun rmax(x: RFloat, y: RFloat) = androidx.compose.remote.creation.max(x, y)
                    fun cl(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x)
                    fun not(slot: Int) = v(slot) * -1f + 1f
                    fun mark(slot: Int, hit: RFloat) = set(slot, v(slot) + hit * (clock + SHIFT - v(slot)) - v(BACK))
                    /** A value worked out from the memory, kept beside it (a formula of its own, not a slot). */
                    fun d(x: RFloat): RFloat = rf(x.toFloat())
                    fun total(xs: List<RFloat>): RFloat { var t = xs[0]; for (i in 1 until xs.size) t = t + xs[i]; return t }
                    fun weighed(xs: List<RFloat>, cells: IntRange): RFloat { var t = xs[cells.first] * cells.first.toFloat(); for (i in cells.first + 1..cells.last) t = t + xs[i] * i.toFloat(); return t }
                    // whose mark is where
                    val p = List(9) { d(eq(v(C + it), 1f)) }
                    val b = List(9) { d(eq(v(C + it), 2f)) }
                    val em = List(9) { d(eq(v(C + it), 0f)) }
                    // the eight lines: how many of each, who has one, where the bot can finish and where it must block
                    val pl = LINES.map { line -> d(total(line.map { p[it] })) }
                    val bl = LINES.map { line -> d(total(line.map { b[it] })) }
                    val pt = pl.map { d(step(it - 2.5f)) }
                    val bt = bl.map { d(step(it - 2.5f)) }
                    val wn = LINES.indices.map { d(eq(bl[it], 2f) * eq(pl[it], 0f)) }
                    val kn = LINES.indices.map { d(eq(pl[it], 2f) * eq(bl[it], 0f)) }
                    // the bot's choice: the free cell with the highest score
                    val sc = List(9) { i ->
                        val mine = LINES.indices.filter { i in LINES[it] }
                        val ws = d(total(mine.map { wn[it] }) * (if (guest) 0f else 100f) + total(mine.map { kn[it] }) * (if (guest) 0f else 10f))
                        d(em[i] * (ws + d(rand(v(GAME), i * 3.7f + 1f)) * (if (guest) 9f else 2.5f) + (PREF[i] + 1f)))
                    }
                    val mx = d(rmax(d(rmax(rmax(rmax(sc[0], sc[1]), rmax(sc[2], sc[3])), sc[4])), d(rmax(rmax(sc[5], sc[6]), rmax(sc[7], sc[8])))))
                    // the player's tap on a free cell, when it is their turn
                    val free = d(not(WAIT) * not(OVER))
                    // (a formula beside the memory holds at most 32 items: the box test gets its own)
                    val hit = List(9) { i -> d(v(T1) * d(inBox(l.cx(i), l.cy(i), l.c / 2f - 1f, l.c / 2f - 1f)) * free * em[i]) }
                    val any = d(total(hit))
                    mark(MOVE_AT, any)
                    // the bot answers after a moment's thought
                    val ready = d(v(WAIT) * step(clock + SHIFT - v(MOVE_AT) - THINK))
                    // * not(GO): GO fires on one frame only, so the bot never puts a second mark into the same cell
                    set(GO, ready * v(WAIT) * not(OVER) * step(mx - 0.5f) * not(GO))
                    set(WAIT, cl((v(WAIT) + any) * not(GO) * not(NEWG)))
                    // step() is clamp(x * 1000): at the best cell SC - MX is 0, so the margin must give a whole 1 (0.0005 gave 0.5,
                    // and the bot's "2" came out as 1, a cross). Cells within 0.001 of the best would tie; the dice make that unlikely.
                    val chz = List(9) { i -> d(v(GO) * step(sc[i] - mx + 0.001f)) }
                    for (i in 0 until 9) {
                        set(C + i, (v(C + i) + hit[i] + chz[i] * 2f) * not(NEWG))
                        mark(AT + i, cl(hit[i] + chz[i]))
                    }
                    // which cell each side took last (for the console)
                    set(LP, v(LP) * (any * -1f + 1f) + d(weighed(hit, 0..4)) + d(weighed(hit, 5..8)))
                    val took = d(cl(total(chz)))
                    set(LB, v(LB) * (took * -1f + 1f) + d(weighed(chz, 0..4)) + d(weighed(chz, 5..8)))
                    // how it ended
                    set(PWIN, cl(total(pt)))
                    set(BWIN, cl(total(bt)))
                    set(FULL, step(total(em) * -1f + 0.5f))
                    set(OVER, cl(v(PWIN) + v(BWIN) + v(FULL)))
                    set(ENDED, v(OVER) * not(WAS)); set(WAS, v(OVER))
                    mark(END_AT, v(ENDED))
                    set(INIT, eq(v(WARM), 2f))
                    mark(BORN, v(INIT))
                    set(YOU, (v(YOU) + v(ENDED) * v(PWIN)) % 100f + v(INIT) * (rf(seedYou.toFloat()) - v(YOU)))
                    set(BOTS, (v(BOTS) + v(ENDED) * v(BWIN)) % 100f + v(INIT) * (rf(seedBot.toFloat()) - v(BOTS)))
                    // two wins in a row: the egg
                    val eggNow = d(v(ENDED) * v(PWIN) * eq(v(ROW), 1f))
                    set(ROW, (v(ROW) + v(ENDED) * v(PWIN)) * (v(ENDED) * not(PWIN) * -1f + 1f) * (eggNow * -1f + 1f))   // after the egg the count starts again
                    mark(EGG, eggNow)
                    // a tap after the end deals a new game
                    set(NEWG, v(T1) * v(OVER) * step(clock + SHIFT - v(END_AT) - 1f) * step(clock + SHIFT - v(EGG) - EGG_LEN))
                    set(GAME, (v(GAME) + v(NEWG)) % 1000f)
                    // the console: a new phrase with everything that happens; a tap on it annoys the bot
                    val hm = d(v(T1) * d(inBox(pz[0], pz[1], pz[2], pz[3])))
                    mark(POKE_AT, hm)
                    set(NEV, (v(NEV) + v(GO) + v(ENDED) + v(NEWG) + hm) % 5000f)
                    set(PH, rand(v(NEV), 5f) * 0.999f)
                    mark(SAID_AT, cl(v(GO) + v(ENDED) + v(NEWG)))
                    // for the drawing
                    shown = Shown(List(8) { d(pt[it] + bt[it]) }, d(total(p)), d(total(b)))
                }
            },
            values = {
                with(c) {
                    fun since(slot: Int) = stored(clock + SHIFT - v(slot) + back)
                    val w = shown!!
                    arrayOf(clock) + Array(9) { v(C + it) } + Array(9) { since(AT + it) } + Array(8) { stored(w.lines[it]) } +
                        arrayOf(v(PWIN), v(BWIN), stored(v(FULL) * (v(PWIN) * -1f + 1f) * (v(BWIN) * -1f + 1f)), v(YOU), v(BOTS), v(PH), since(SAID_AT), since(POKE_AT), since(EGG),
                            stored(w.crosses), v(WAIT), v(LP), v(LB), stored(w.noughts), since(BORN))
                }
            },
            fps = 30,
            // what a tap brings back to the app: how the game stands, for the visits and the score
            extra = intArrayOf(OVER, PWIN, ROW, YOU, BOTS, BWIN, GAME),
        )
    }

    // =========================================================================================== the app's own copy (the picture on older phones)
    private val cells = IntArray(9)
    private val putAt = FloatArray(9) { -100f }
    private var waitSince = -1f
    private var you = 0
    private var bots = 0
    private var row = 0
    private var lastYou = 0
    private var lastBot = 0
    private var phrase = 0.3f
    private var saidAt = -100f
    private var pokeAt = -100f
    private var eggAt = -100f
    private var endAt = -100f
    private var counted = false
    private var games = 0
    private val dice = Random(System.nanoTime())

    private fun has(who: Int) = LINES.any { l -> l.all { cells[it] == who } }
    private fun over() = has(1) || has(2) || cells.none { it == 0 }

    /** The bot's move, when its thinking time is up; and the end of a game, counted once. */
    private fun sync(context: Context, now: Float) {
        if (waitSince >= 0f && now - waitSince >= THINK && !over()) {
            val scores = FloatArray(9) { i ->
                if (cells[i] != 0) return@FloatArray -1f
                val mine = LINES.filter { i in it }
                val win = mine.count { l -> l.count { cells[it] == 2 } == 2 && l.none { cells[it] == 1 } }
                val block = mine.count { l -> l.count { cells[it] == 1 } == 2 && l.none { cells[it] == 2 } }
                if (n7.fidgetwidgets.ghost.Visits.at(context, n7.fidgetwidgets.ghost.Visits.TICTAC, TicTacWidget::class.java)) PREF[i] + 1f + dice.nextFloat() * 9f
                else win * 100f + block * 10f + PREF[i] + 1f + dice.nextFloat() * 2.5f
            }
            val best = scores.indices.maxByOrNull { scores[it] } ?: return
            cells[best] = 2; putAt[best] = now; lastBot = best; waitSince = -1f; phrase = dice.nextFloat() * 0.999f; saidAt = now
        }
        if (over() && !counted) {
            counted = true; endAt = now; phrase = dice.nextFloat() * 0.999f; saidAt = now; waitSince = -1f
            val haptics = Tics.haptics(context)
            when {
                has(1) -> { you++; row++; if (row == 2) { row = 0; eggAt = now; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 500L, 80), Triple(0.5f, 80L, 255))) } }
                has(2) -> { bots++; row = 0; if (haptics) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 255), Triple(0.12f, 40L, 255))) }
                else -> row = 0
            }
        }
    }

    override fun ink(context: Context) = draw(context, WIDE)
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t
            for (i in 0 until 9) { it[E.CELL + i] = cells[i].toFloat(); it[E.PUT + i] = t - putAt[i] }
            for ((n, line) in LINES.withIndex()) it[E.LINE + n] = if (line.all { c -> cells[c] == 1 } || line.all { c -> cells[c] == 2 }) 1f else 0f
            it[E.PW] = if (has(1)) 1f else 0f; it[E.BW] = if (has(2)) 1f else 0f; it[E.TIE] = if (over() && !has(1) && !has(2)) 1f else 0f
            it[E.YOU] = you.toFloat(); it[E.BOT] = bots.toFloat(); it[E.PH] = phrase; it[E.SAID] = t - saidAt; it[E.POKE] = t - pokeAt; it[E.ET] = t - eggAt
            it[E.MARKS] = cells.count { c -> c == 1 }.toFloat(); it[E.NOUGHTS] = cells.count { c -> c == 2 }.toFloat()
            it[E.WAIT] = if (waitSince >= 0f) 1f else 0f; it[E.LP] = lastYou.toFloat(); it[E.LB] = lastBot.toFloat(); it[E.ST] = 100f
        }
    }
    override fun moving(t: Float) = waitSince >= 0f || t - saidAt < 2f || t - pokeAt < 2.6f || t - eggAt < EGG_LEN || putAt.any { t - it < 0.6f }

    override fun tap(context: Context, x: Float, y: Float) = tapAt(context, x, y, true)

    /** Older phones: the whole card (after a game: a new one), the bot's console (a poke), the nine cells (as [tapAt] tells them). */
    fun zonesFor(wide: Boolean): List<n7.fidgetwidgets.ink.TapZone> {
        val l = if (wide) WIDE else SQUARE
        val w = if (wide) 520f else 260f
        val console = if (wide) n7.fidgetwidgets.ink.TapZone(l.rx + 1f, 93f, l.right - l.rx - 2f, 84f) else n7.fidgetwidgets.ink.TapZone(0f, 225f, 260f, 35f)
        return listOf(n7.fidgetwidgets.ink.TapZone.whole(w, 260f), console) + (0 until 9).map { n7.fidgetwidgets.ink.TapZone(l.cx(it) - l.c / 2f, l.cy(it) - l.c / 2f, l.c, l.c) }
    }
    override fun tapZones(context: Context) = zonesFor(true)

    fun tapAt(context: Context, x: Float, y: Float, wide: Boolean) {
        val now = now()
        val l = if (wide) WIDE else SQUARE
        val haptics = Tics.haptics(context)
        sync(context, now)
        if (over()) {
            if (now - endAt < 1f || now - eggAt < EGG_LEN) return
            n7.fidgetwidgets.ghost.Visits.seen(context, you, bots)
            afterGame(context, you + bots + games, has(1), has(2))
            games++
            cells.fill(0); counted = false; waitSince = -1f; phrase = dice.nextFloat() * 0.999f; saidAt = now
            return
        }
        if (if (wide) x > l.rx && x < l.right && y > 92f && y < 178f else y > 224f) { pokeAt = now; phrase = dice.nextFloat() * 0.999f; if (haptics) InkWidgets.click(context, 140); return }
        if (waitSince >= 0f) return
        val cell = (0 until 9).firstOrNull { kotlin.math.abs(x - l.cx(it)) < l.c / 2f - 1f && kotlin.math.abs(y - l.cy(it)) < l.c / 2f - 1f } ?: return
        if (cells[cell] != 0) return
        cells[cell] = 1; putAt[cell] = now; lastYou = cell; waitSince = now
        if (haptics) InkWidgets.click(context, 170)
    }

    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        if (Tics.haptics(context)) InkWidgets.click(context, 170)
        if (extra.size < 7) return
        n7.fidgetwidgets.ghost.Visits.seen(context, extra[3].toInt(), extra[4].toInt())
        n7.fidgetwidgets.ghost.Visits.touch(context, n7.fidgetwidgets.ghost.Visits.TICTAC)
        if (extra[0] > 0.5f) afterGame(context, extra[6].toInt(), extra[1] > 0.5f, extra[5] > 0.5f)
    }

    /**
     * The first tap after a game ([game] = its number, so it is counted once): you beat Glitch, he flies home happy;
     * three losses to the bot in a row, Glitch comes to play instead and gives in.
     */
    private fun afterGame(context: Context, game: Int, won: Boolean, lost: Boolean) {
        val visits = n7.fidgetwidgets.ghost.Visits
        val losses = visits.result(context, game, lost)
        if (visits.at(context, visits.TICTAC)) { if (won) visits.comeHomeLater(context, 1500L) }   // (only his copy can be won against him)
        else if (losses >= n7.fidgetwidgets.ghost.Visits.Rules.LOSSES) visits.want(context, visits.TICTAC)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(board: String, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 30f
            val c = board.map { ch -> when (ch) { 'x' -> 1; 'o' -> 2; else -> 0 } }
            for (i in 0 until 9) { it[E.CELL + i] = c[i].toFloat(); it[E.PUT + i] = 100f }
            for ((n, line) in LINES.withIndex()) it[E.LINE + n] = if (line.all { i -> c[i] == 1 } || line.all { i -> c[i] == 2 }) 1f else 0f
            it[E.YOU] = 3f; it[E.BOT] = 12f; it[E.PH] = 0.1f; it[E.SAID] = 100f; it[E.POKE] = 100f; it[E.ET] = 100f
            it[E.MARKS] = c.count { m -> m == 1 }.toFloat(); it[E.NOUGHTS] = c.count { m -> m == 2 }.toFloat(); it[E.LP] = 0f; it[E.LB] = 4f; it[E.ST] = 100f
            body(it)
        }
        val out = arrayListOf("начало" to e("........."), "бот думает" to e("x........") { it[E.WAIT] = 1f }, "печатает" to e("x...o..x.") { it[E.PH] = 0.15f; it[E.SAID] = 0.6f; it[E.PUT + 4] = 0.12f; it[E.LP] = 7f },
            "игра" to e("xo..o.x.x") { it[E.PH] = 0.55f; it[E.LP] = 8f; it[E.LB] = 1f }, "бот выиграл" to e("xox.o.xo.") { it[E.BW] = 1f; it[E.PH] = 0.1f; it[E.BOT] = 13f; it[E.LB] = 7f },
            "ты выиграл" to e("xxxoo....") { it[E.PW] = 1f; it[E.PH] = 0.7f; it[E.LP] = 2f }, "диагональ" to e("x.o.xo..x") { it[E.PW] = 1f; it[E.PH] = 0.1f },
            "ничья" to e("xoxxoooxx") { it[E.TIE] = 1f; it[E.PH] = 0.4f }, "тык в консоль" to e("x...o....") { it[E.POKE] = 0.4f; it[E.PH] = 0.3f })
        // with Glitch as the guest: he blinks into the cell he took, and scatters after losing
        out += "в клетке 0.05" to e("x...o....") { it[E.LB] = 4f; it[E.PUT + 4] = 0.05f; it[E.SAID] = 0.05f }
        out += "в клетке 0.4" to e("x...o....") { it[E.LB] = 4f; it[E.PUT + 4] = 0.4f; it[E.SAID] = 0.4f }
        out += "прилетает 0.4" to e(".........") { it[E.ST] = 0.4f }
        out += "машет 0.4" to e("xxxoo....") { it[E.PW] = 1f; it[E.PH] = 0.3f; it[E.SAID] = 0.4f }
        out += "улетает 1.5" to e("xxxoo....") { it[E.PW] = 1f; it[E.PH] = 0.3f; it[E.SAID] = 1.5f }
        for (s in listOf(0.5f, 1.6f, 2.8f)) out += "яйцо $s" to e("xxxoo....") { it[E.PW] = 1f; it[E.ET] = s; it[E.PH] = 0.7f }
        return out
    }
}

object Tics {
    private fun prefs(context: Context) = context.getSharedPreferences("tictac", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
}
