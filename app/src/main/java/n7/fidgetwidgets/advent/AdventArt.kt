package n7.fidgetwidgets.advent

import n7.fidgetwidgets.ink.*
import java.util.Calendar
import kotlin.random.Random

/**
 * One day's gift behind the advent door: how it looks sitting in its cell ([hero], centred on
 * (x, y), [s] = scale, [t] = the clock) and its own easter egg ([egg], [len] seconds long, drawn
 * over the whole widget from the egg's time `et`; (gx, gy) is where the gift sits).
 * [buzz]: the egg's feel on the phone, as (when, ms, strength).
 */
class Gift(
    val name: String,
    val color: Int,
    val len: Float,
    val hero: Ink.(x: X, y: X, s: X, t: X) -> Unit,
    val egg: Ink.(et: X, gx: Float, gy: Float, t: X) -> Unit,
    val buzz: List<Triple<Float, Long, Int>> = listOf(Triple(0f, 30L, 200)),
    /** Some eggs move the whole widget: (scale x, scale y, turn in degrees) about its middle. */
    val stage: ((et: X) -> Triple<X, X, X>)? = null,
)

/** What the widget shows today. */
class Spec(
    /** Day of December whose gift is behind today's door, 1..31; 0 when there is none (not December). */
    val day: Int,
    /** Today's door was opened already. */
    val opened: Boolean,
    /** Days left, worked out by the app: only for the words beside the number. */
    val daysLeft: Int,
    /** The 2×2 calendar: the little house alone, the days left on its roof. */
    val square: Boolean = false,
) {
    /** The picture's width; its height is [AdventArt.H]. */
    val w: Float get() = if (square) AdventArt.H else AdventArt.W
    val gift: Gift? get() = if (day in 1..31) Gifts.all[day - 1] else null

    companion object {
        /** For a calendar moment; [testDay] (1..31) pretends it is that day of December. */
        fun of(now: Calendar, opened: Boolean, testDay: Int, square: Boolean = false): Spec {
            val month = now.get(Calendar.MONTH)
            val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
            val day = if (testDay in 1..31) testDay else if (month == Calendar.DECEMBER) dayOfMonth else 0
            return Spec(day, opened, AdventArt.daysLeft(now), square)
        }
    }
}

/** The widget's picture, written once for both variants (see [Ink]). 520 x 260 (the 2×2 one: 260 x 260). */
object AdventArt {
    const val W = 520f
    const val H = 260f

    // ---- colours
    const val BG = 0xFF111116.toInt()
    const val LABEL = 0xFF8A8A93.toInt()
    const val TEXT = 0xFFF4F4F5.toInt()
    const val RED = 0xFFF2382C.toInt()
    const val DOOR = 0xFF26262C.toInt()
    const val DOOR_EDGE = 0x0FFFFFFF
    const val HOLE = 0xFF0A0A0D.toInt()
    const val DOOR_NUM = 0xFF6A6A74.toInt()
    const val SNOW = 0xCCF4F4F5.toInt()
    const val SNOW_DIM = 0x66F4F4F5

    // ---- the doors: 8 x 4, days 1..31
    const val COLS = 8
    const val CW = 31f
    const val CH = 48f
    const val GX = W - 18f - COLS * CW
    const val GY = 30f

    fun cellX(day: Int) = GX + ((day - 1) % COLS) * CW
    fun cellY(day: Int) = GY + ((day - 1) / COLS) * CH
    fun giftX(day: Int) = cellX(day) + CW / 2f
    fun giftY(day: Int) = cellY(day) + CH / 2f

    /** Is the tap at ([x], [y]) on that day's door. */
    fun onDoor(spec: Spec, x: Float, y: Float): Boolean { val d = door(spec); return spec.day in 1..31 && kotlin.math.abs(x - d[0]) < d[2] && kotlin.math.abs(y - d[1]) < d[3] }

    fun daysLeft(now: Calendar): Int {
        val year = now.get(Calendar.YEAR)
        val inYear = if (java.util.GregorianCalendar().isLeapYear(year)) 366 else 365
        return inYear - now.get(Calendar.DAY_OF_YEAR)
    }

    fun plural(n: Int): String {
        val a = n % 10
        val b = n % 100
        return if (a == 1 && b != 11) "день" else if (a in 2..4 && (b < 10 || b >= 20)) "дня" else "дней"
    }

    private class Flake(val x: Float, val y: Float, val z: Float, val ph: Float)
    private val flakes = Random(7).let { r -> List(34) { Flake(r.nextFloat() * W, r.nextFloat() * H, 0.3f + r.nextFloat() * 0.7f, r.nextFloat() * 6f) } }

    /** The paper pop-up when the app has its art, the plain drawing otherwise. */
    fun draw(ink: Ink, spec: Spec) {
        val a = PaperAdvent.art(spec.square)
        when {
            a != null -> Gifts.on(spec.w) { PaperAdvent.draw(ink, spec, a) }
            spec.square -> with(ink) { at(k(0f), k(H / 4f), null, k(0.5f), k(0.5f)) { plain(this, spec) } }
            else -> plain(ink, spec)
        }
    }

    /** Today's door, for taps: (centre x, centre y, half width, half height). */
    fun door(spec: Spec): FloatArray {
        val day = spec.day
        val a = PaperAdvent.art(spec.square)
        if (a == null) {
            val s = if (spec.square) 0.5f else 1f
            return floatArrayOf(giftX(day) * s, giftY(day) * s + if (spec.square) H / 4f else 0f, (CW / 2f + 4f) * s, (CH / 2f + 4f) * s)
        }
        val b = PaperAdvent.doorBox(a)
        return floatArrayOf(b.cx, b.cy, b.w / 2f, b.h / 2f)
    }

    private fun plain(ink: Ink, spec: Spec) = with(ink) {
        val t = Env.t
        val et = Env.et
        val gift = spec.gift
        val eggOn = if (gift == null) k(0f) else window(et, 0f, gift.len)
        val stage = gift?.stage?.invoke(et)
        if (stage != null) {
            ops += Ink.Push(k(W / 2f), k(H / 2f), stage.third * eggOn, (stage.first - 1f) * eggOn + 1f, (stage.second - 1f) * eggOn + 1f)
            ops += Ink.Push(k(-W / 2f), k(-H / 2f), null, k(1f), k(1f))
        }
        box(0f, 0f, W, H, 0f, BG)
        circle(W * 0.2f, -60f, 220f, 0x0A8AA0FF)
        // snow, falling and swaying
        for (f in flakes) {
            val y = (t * (16f * f.z) + f.y) % (H + 12f) - 6f
            val x = sin(t * 0.8f + f.ph) * (7f * f.z) + f.x
            circle(x, y, k(0.7f + f.z * 1.5f), if (f.z > 0.6f) SNOW else SNOW_DIM)
        }
        // ---- the count
        words("ДО НОВОГО ГОДА", 28f, 58f, 14f, LABEL)
        number(Env.days, 3, false, k(26f), k(118f), 76f, TEXT)
        val numW = when { spec.daysLeft >= 100 -> 138f; spec.daysLeft >= 10 -> 94f; else -> 50f }
        words(plural(spec.daysLeft), 30f + numW, 132f, 18f, 0xFFB9B9C0.toInt())
        number(Env.hh, 2, true, k(28f), k(170f), 24f, RED)
        words(":", 61f, 168f, 24f, RED)
        number(Env.mm, 2, true, k(68f), k(170f), 24f, RED)
        words(":", 101f, 168f, 24f, RED)
        number(Env.ss, 2, true, k(108f), k(170f), 24f, RED)
        val hint = when {
            gift == null -> "Адвент начнётся 1 декабря"
            !spec.opened -> "Открой дверцу дня"
            else -> gift.name
        }
        if (gift != null && !spec.opened) {
            // the hint changes once the door is open: "open it" fades to the gift's name
            gate(step(0f - Env.ot), 28f, 226f) { words(hint, 28f, 226f, 17f, LABEL) }
            gate(step(Env.ot), 28f, 226f) { words(gift.name, 28f, 226f, 17f, LABEL) }
        } else words(hint, 28f, 226f, 17f, LABEL)

        // ---- the doors
        for (d in 1..31) {
            val x = cellX(d)
            val y = cellY(d)
            if (d < spec.day) {
                // an opened day: a dark hole with a little glint of that day's gift
                box(x + 2f, y + 2f, CW - 4f, CH - 4f, 6f, HOLE)
                spark(k(x + CW / 2f), k(y + CH / 2f), k(3.2f), Gifts.all[d - 1].color)
            } else if (d == spec.day && gift != null) {
                box(x + 2f, y + 2f, CW - 4f, CH - 4f, 6f, HOLE)
                val opened = step(Env.ot)
                // the gift, hopping when poked; hidden while its egg plays
                val hop = spring(Env.ht, 16f, 4f)
                gate(opened * (1f - eggOn), giftX(d), giftY(d)) {
                    gift.hero(this, k(giftX(d)), k(giftY(d)) - hop * 6f, 1f + hop * 0.25f, t)
                }
                // the door swings open on its left hinge
                val swing = clamp01(Env.ot / 0.6f)
                val doorW = (CW - 4f) * cos(easeOut(swing) * 1.75f)
                gate(1f - step(Env.ot - 0.6f), x + 2f, y + CH / 2f) {
                    box(k(x + 2f), k(y + 2f), max(doorW, 0.5f), k(CH - 4f), 6f, DOOR)
                }
                // shut: a pulsing red edge and a question mark
                gate(step(0f - Env.ot), x + CW / 2f, y + CH / 2f) {
                    ring(k(x + CW / 2f), k(y + CH / 2f), k(13f) + sin(t * 4f) * 1.5f, 2f, RED)
                    words("?", x + CW / 2f, y + CH / 2f, 15f, TEXT, anchor = 0f, bold = true)
                }
            } else {
                box(x + 2f, y + 2f, CW - 4f, CH - 4f, 6f, DOOR)
                box(x + 4f, y + 4f, CW - 8f, 3f, 1.5f, DOOR_EDGE)
                words(d.toString(), x + CW / 2f, y + CH / 2f, 12f, DOOR_NUM, anchor = 0f)
            }
        }
        // ---- the egg, over everything
        if (gift != null) gate(eggOn) { gift.egg(this, et, giftX(spec.day), giftY(spec.day), t) }
        // New Year: the first seconds of January 1st, a salute by itself
        val sinceMidnight = (Env.hh * 3600f + Env.mm * 60f + Env.ss) * -1f + 86399f
        val newYear = step(Env.days - 363.5f) * step(9f - sinceMidnight)
        gate(newYear) { with(Gifts) { fireworks(sinceMidnight, 99) } }
        if (stage != null) { ops += Ink.Pop; ops += Ink.Pop }
    }
}
