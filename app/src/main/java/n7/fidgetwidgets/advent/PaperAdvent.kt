package n7.fidgetwidgets.advent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import n7.fidgetwidgets.ink.*
import org.json.JSONObject
import kotlin.math.PI
import kotlin.random.Random

/**
 * The advent calendar as a paper pop-up (assets/advent, drawn in docs/mockups/paper-advent): a snowy
 * page, fir trees, a countdown board with cut paper digits, a little house whose door opens on
 * today's gift card. Every piece is a picture; the formulas only sway, fold and place them.
 * The same [Env] numbers as the plain drawing ([AdventArt.draw]), so the document and the app's
 * picture need no changes.
 */
object PaperAdvent {
    class R(val x: Float, val y: Float, val w: Float, val h: Float) { val cx get() = x + w / 2f; val cy get() = y + h / 2f }
    class Piece(val name: String, val sway: Float, val depth: Float, val r: R, val hx: Float, val hy: Float, val bmp: Bitmap, val sr: R, val shadow: Bitmap?)
    class Bulb(val x: Float, val y: Float)

    class Art(
        val ground: Bitmap, val pieces: List<Piece>,
        val doorShut: Bitmap, val doorOpen: Bitmap, val rShut: R, val rOpen: R, val hinge: Float,
        val day: List<Bitmap>, val flip: List<Bitmap>, val num: List<Bitmap>,
        /** The places of the days number when it has 1, 2 or 3 digits, and how each digit is glued askew (degrees). */
        val daySlots: List<List<R>>, val dayTilt: List<List<Float>>, val flipSlots: List<R>, val numSlots: List<R>, val numSlot1: R?,
        val rGift: R, val giftX: Float, val giftY: Float, val giftShadow: Bitmap?, val rGiftShadow: R,
        val flakes: List<Bitmap>, val glow: Bitmap?, val bulbs: List<Bulb>, val window: Bitmap?, val rWindow: R,
        /** The board's caption for 1 / 2-4 / many days («день», «дня», «дней»), laid over the printed one. */
        val caps: List<Bitmap>, val rCaption: R,
        val smoke: List<Bitmap>, val chimneyX: Float, val chimneyY: Float, val closed: Bitmap?, val rClosed: R,
        /** The picture's width, and how askew the caption is glued (degrees). */
        val w: Float, val captionTilt: Float,
    ) {
        var giftDay = 0
        var gift: Bitmap? = null
        var bits: List<Bitmap> = emptyList()
    }

    const val INK = 0xFF4A3A44.toInt()

    /** The part of the page (1560 x 780) a picture shows: its left top corner and its width there, and the picture's own width. */
    private class View(val x: Float, val y: Float, val span: Float, val w: Float) { val k get() = w / span }
    private val WIDE = View(0f, 0f, 1560f, AdventArt.W)
    /** The 2×2 calendar: the little house with its trees and mailbox; the board stays outside, its days move to the roof. */
    private val SQUARE = View(783f, 25f, 745f, AdventArt.H)

    @Volatile private var wide: Art? = null
    @Volatile private var small: Art? = null
    private val tried = BooleanArray(2)
    fun art(square: Boolean): Art? = if (square) small else wide

    private fun bmp(context: Context, name: String): Bitmap? =
        try { context.assets.open("advent/$name.webp").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }

    /** Loads the art once (null when the app has none: the plain drawing is used), and today's gift card. */
    @Synchronized fun load(context: Context, day: Int, square: Boolean = false): Art? {
        val i = if (square) 1 else 0
        if (!tried[i]) {
            tried[i] = true
            val a = try { read(context.applicationContext, square) } catch (e: Exception) { android.util.Log.w("PaperAdvent", "no paper art: $e"); null }
            if (square) small = a else wide = a
        }
        val a = art(square) ?: return null
        if (day in 1..31 && a.giftDay != day) {
            val id = "%02d".format(day)
            a.gift = bmp(context, "g_$id")
            a.bits = listOfNotNull(bmp(context, "b_${id}_a"), bmp(context, "b_${id}_b"))
            a.giftDay = day
        }
        return a
    }

    private fun read(context: Context, square: Boolean): Art {
        val view = if (square) SQUARE else WIDE
        fun px(x: Double) = (x.toFloat() - view.x) * view.k
        fun py(y: Double) = (y.toFloat() - view.y) * view.k
        fun size(v: Double) = v.toFloat() * view.k
        fun text(name: String) = context.assets.open("advent/$name").bufferedReader().use { it.readText() }
        val m = JSONObject(text("meta.json"))
        fun r(o: JSONObject?) = if (o == null) R(0f, 0f, 1f, 1f) else R(px(o.getDouble("x")), py(o.getDouble("y")), size(o.getDouble("w")), size(o.getDouble("h")))
        fun rs(name: String) = m.getJSONArray(name).let { arr -> List(arr.length()) { r(arr.getJSONObject(it)) } }
        val pj = JSONObject(text("pieces.json")).getJSONArray("pieces")
        val pieces = (0 until pj.length()).mapNotNull { i ->
            val p = pj.getJSONObject(i)
            // a piece outside the view, or with only a sliver of it inside, is left out, its shadow too
            if (minOf(p.getDouble("x") + p.getDouble("w"), (view.x + view.span).toDouble()) - maxOf(p.getDouble("x"), view.x.toDouble()) < 60.0) return@mapNotNull null
            val id = "%02d".format(p.getInt("id"))
            val b = bmp(context, "p_$id") ?: return@mapNotNull null
            fun fx(n: String) = px(p.optDouble(n, 0.0))
            fun fy(n: String) = py(p.optDouble(n, 0.0))
            fun fs(n: String) = size(p.optDouble(n, 0.0))
            Piece(p.getString("name"), p.optDouble("sway", 0.0).toFloat(), p.optDouble("depth", i.toDouble()).toFloat(),
                R(fx("x"), fy("y"), fs("w"), fs("h")), fx("hx"), fy("hy"), b, R(fx("sx"), fy("sy"), fs("sw"), fs("sh")), if (p.optDouble("sw", 0.0) > 1.0) bmp(context, "s_$id") else null)
        }
        val life = m.optJSONObject("life") ?: JSONObject()
        val bulbs = (life.optJSONArray("bulbs") ?: m.optJSONArray("bulbs"))?.let { arr -> List(arr.length()) { Bulb(px(arr.getJSONObject(it).getDouble("x")), py(arr.getJSONObject(it).getDouble("y"))) } } ?: emptyList()
        val chimney = life.optJSONObject("chimneyTop")
        val hinge = m.getJSONObject("giftHinge")
        // fewer pictures to draw every frame: the shadows never move, nor do the still pieces that stand behind every
        // moving one (the board carries the digits, so it stays a piece), so they are printed onto the page once, here
        val page = bmp(context, "ground")!!
        val ground = if (square) Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888) else page.copy(Bitmap.Config.ARGB_8888, true)
        val cv = android.graphics.Canvas(ground)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        val u = ground.width / view.w
        fun print(b: Bitmap, r: R) = cv.drawBitmap(b, null, android.graphics.RectF(r.x * u, r.y * u, (r.x + r.w) * u, (r.y + r.h) * u), paint)
        if (square) print(page, R(px(0.0), py(0.0), size(1560.0), size(780.0)))
        for (p in pieces) p.shadow?.let { print(it, p.sr) }
        val firstMoving = pieces.filter { it.sway > 0f || it.name.startsWith("board") }.minOfOrNull { it.depth } ?: Float.MAX_VALUE
        val still = pieces.filter { it.depth < firstMoving }.sortedBy { it.depth }
        for (p in still) print(p.bmp, p.r)
        val live = pieces.filter { it.depth >= firstMoving }.sortedBy { it.depth }.map { Piece(it.name, it.sway, it.depth, it.r, it.hx, it.hy, it.bmp, it.sr, null) }
        return Art(
            ground, live,
            bmp(context, "door_shut")!!, bmp(context, "door_open")!!, r(m.getJSONObject("door_shut")), r(m.getJSONObject("door_open")), px(m.getJSONObject("doorHinge").getDouble("x")),
            List(10) { bmp(context, "day_$it")!! }, List(10) { bmp(context, "flip_$it")!! }, List(10) { bmp(context, "num_$it")!! },
            if (square) (1..3).map { n -> List(n) { i -> r(roof(n, i)) } } else listOf(rs("daySlots1"), rs("daySlots2"), rs("daySlots")), if (square) ROOF_TILT else (1..3).map { n -> m.optJSONObject("dayTiltDeg")?.optJSONArray("$n")?.let { arr -> List(arr.length()) { arr.getDouble(it).toFloat() } } ?: List(n) { 0f } },
            if (square) emptyList() else rs("flipSlots"), rs("numSlots"), m.optJSONObject("numSlot1")?.let { r(it) },
            r(m.getJSONObject("gift")), px(hinge.getDouble("x")), py(hinge.getDouble("y")), bmp(context, "gift_shadow"), r(m.optJSONObject("giftShadow")),
            (1..3).mapNotNull { bmp(context, "flake_$it") }, bmp(context, "glow"), bulbs, bmp(context, "window_glow"), r(life.optJSONObject("windowGlow")),
            listOf("one", "few", "many").mapNotNull { bmp(context, "cap_$it") }, r(if (square) ROOF_CAPTION else m.optJSONObject("caption")),
            (1..3).mapNotNull { bmp(context, "smoke_$it") }, px(chimney?.optDouble("x", 0.0) ?: 0.0), py(chimney?.optDouble("y", 0.0) ?: 0.0),
            bmp(context, "closed"), r(m.optJSONObject("closed")),
            view.w, if (square) -3f else 0f,
        )
    }

    // ---- the 2×2 calendar's count: the board's own paper digits and caption, glued to the snow on the roof
    private fun box(cx: Double, cy: Double, w: Double, h: Double) = JSONObject().put("x", cx - w / 2).put("y", cy - h / 2).put("w", w).put("h", h)
    private fun roof(n: Int, i: Int): JSONObject { val w = 176 * 0.66; return box(1170 + (i - (n - 1) / 2.0) * w * 0.84, 190.0 - i * 4, w, 227 * 0.66) }
    private val ROOF_CAPTION get() = box(1175.0, 293.0, 420.0, 56.0)
    private val ROOF_TILT = listOf(listOf(-2f), listOf(-3f, 1f), listOf(-3f, 1f, -2f))

    /** Where a tap opens today's door and pokes the gift: the door and the gift above the sill. */
    fun doorBox(a: Art): R {
        val x0 = minOf(a.rShut.x, a.rGift.x)
        val y0 = minOf(a.rShut.y, a.rGift.y)
        val x1 = maxOf(a.rShut.x + a.rShut.w, a.rGift.x + a.rGift.w)
        val y1 = maxOf(a.rShut.y + a.rShut.h, a.rGift.y + a.rGift.h)
        return R(x0 - 6f, y0 - 6f, x1 - x0 + 12f, y1 - y0 + 12f)
    }

    private fun Ink.pic(b: Bitmap, r: R) = image(b, r.x, r.y, r.w, r.h)

    /** A free card about its middle, half a unit per pixel of its (2/3 size) picture. */
    private fun Ink.card(b: Bitmap, x: X, y: X, deg: X? = null, s: X = k(1f), alpha: X? = null) = at(x, y, deg, s) {
        val w = b.width / 2f
        val h = b.height / 2f
        if (alpha == null) image(b, -w / 2f, -h / 2f, w, h) else image(b, -w / 2f, -h / 2f, w, h, alpha)
    }

    private class Flake(val x: Float, val y: Float, val z: Float, val ph: Float)
    private val flakes = Random(7).let { r -> List(16) { Flake(r.nextFloat(), r.nextFloat() * AdventArt.H, 0.35f + r.nextFloat() * 0.65f, r.nextFloat() * 6f) } }

    /** A card standing up on its hinge: 0 flat, a little past 1, a shiver, then 1. */
    private fun rise(u: X): X = 1f - pow(2.7182817f, max(u, 0f) * -6f) * (cos(u * 9f) + sin(u * 9f) * 0.55f)

    fun draw(ink: Ink, spec: Spec, a: Art) = with(ink) {
        val t = Env.t
        val et = Env.et
        val gift = spec.gift
        val card = if (gift != null) a.gift else null
        val eggOn = if (gift == null) k(0f) else window(et, 0f, gift.len)
        val W = a.w
        val H = AdventArt.H
        // the whole pop-up shivers when the gift is poked, and shakes through its egg
        val shake = spring(Env.ht, 22f, 5f) * 0.6f + eggOn * sin(et * 31f) * bump(et, 0f, 0.15f, 0.5f, 1.2f) * 0.8f
        // the day's own egg may move the whole page (zoom, turn), as in the plain drawing
        val stage = gift?.stage?.invoke(et)
        if (stage != null) {
            ops += Ink.Push(k(W / 2f), k(H / 2f), stage.third * eggOn, (stage.first - 1f) * eggOn + 1f, (stage.second - 1f) * eggOn + 1f)
            ops += Ink.Push(k(-W / 2f), k(-H / 2f), null, k(1f), k(1f))
        }
        ops += Ink.Push(k(W / 2f), k(H), shake, k(1f), k(1f))
        ops += Ink.Push(k(-W / 2f), k(-H), null, k(1f), k(1f))
        image(a.ground, 0f, 0f, W, H)
        // a gust runs over the page from the left every few seconds
        fun gust(x: Float): X = bump((t + 40f - x * 0.006f) % 7f, 0f, 0.5f, 0.9f, 2.4f)
        val board = a.pieces.firstOrNull { it.name.startsWith("board") }
        for (p in a.pieces) {
            val lean = if (p.sway > 0f) (sin(t * (0.9f + (p.hx % 7f) * 0.07f) + p.hx * 0.05f) * 1.4f + gust(p.hx) * 5f + spring(Env.ht, 14f, 3f) * 3f) * p.sway else null
            at(k(p.hx), k(p.hy), lean) { image(p.bmp, p.r.x - p.hx, p.r.y - p.hy, p.r.w, p.r.h) }
            if (p === board) count(a)
            if (p.name == "house") { door(a, spec); if (spec.square) count(a) }
        }
        if (board == null && !spec.square) count(a)
        val ot = Env.ot
        val sill = k(a.giftY)
        // the gift's name on the snow, once it is out
        if (gift != null) gate(step(ot - 0.9f) * (1f - eggOn), a.giftX, H - 14f) { words(gift.name, a.giftX, H - 12f, 13f, INK, anchor = 0f) }
        else words("Адвент начнётся 1 декабря", a.giftX, H - 12f, 12f, INK, anchor = 0f)

        // ---- life: the garland winks, smoke climbs, snow falls
        a.glow?.let { g -> a.bulbs.forEachIndexed { i, b -> card(g, k(b.x), k(b.y), null, k(1f), sin(t * (1.6f + i % 3 * 0.5f) + i * 1.9f) * 0.5f + 0.5f) } }
        a.smoke.forEachIndexed { j, b ->
            val ph = (t / 4.2f + j / 3f) % 1f
            val size = (ph * 0.9f + 0.35f) * (1f - smooth((ph - 0.75f) / 0.25f)) * smooth(ph / 0.08f)
            card(b, k(a.chimneyX) + ph * 14f + sin(ph * 9f + j) * 3f, k(a.chimneyY) - ph * 44f, sin(ph * 5f + j) * 8f, size)
        }
        if (a.flakes.isNotEmpty()) for ((i, f) in flakes.take(if (spec.square) 10 else 16).withIndex()) {
            val y = (t * (14f * f.z) + f.y) % (H + 16f) - 8f
            val x = sin(t * 0.8f + f.ph) * (8f * f.z) + f.x * W
            card(a.flakes[i % a.flakes.size], x, y, t * (20f * f.z) + f.ph * 57f, k(0.45f + f.z * 0.55f))
        }

        // ---- the egg: the card leaps and tumbles, and the day's own egg (one of 31, Gifts.kt) plays over the page
        if (gift != null && card != null) gate(eggOn) {
            val leap = sin(clamp01(et / 1.6f) * PI.toFloat())
            // the card itself: up it goes, turning over twice, grows towards the viewer, lands with a wobble
            val turn = cos(clamp01(et / 1.6f) * (4f * PI.toFloat()))
            val land = spring(et - 1.6f, 15f, 3.5f)
            at(k(a.giftX), sill - leap * 70f, land * 10f + sin(et * 3f) * 3f * step(et - 1.6f), turn * (1f + leap * 0.35f), (1f + leap * 0.35f) * (1f - land * 0.08f)) {
                image(card, a.rGift.x - a.giftX, a.rGift.y - a.giftY, a.rGift.w, a.rGift.h)
            }
        }
        if (gift != null) gate(eggOn) { gift.egg(this, et, a.giftX, a.giftY, t) }
        // New Year: the first seconds of January 1st, a salute by itself
        val sinceMidnight = (Env.hh * 3600f + Env.mm * 60f + Env.ss) * -1f + 86399f
        gate(step(Env.days - 363.5f) * step(9f - sinceMidnight)) { with(Gifts) { fireworks(sinceMidnight, 99) } }
        ops += Ink.Pop; ops += Ink.Pop
        if (stage != null) { ops += Ink.Pop; ops += Ink.Pop }
    }

    /** Today's door, its gift and the glow in the window: drawn right after the house, under the nearer pieces. */
    private fun Ink.door(a: Art, spec: Spec) {
        val sill = k(a.giftY)
        val t = Env.t
        val et = Env.et
        val ot = Env.ot
        val gift = spec.gift
        val card = if (gift != null) a.gift else null
        val eggOn = if (gift == null) k(0f) else window(et, 0f, gift.len)
        val swing = clamp01(ot / 0.3f)
        // the window glows warm once the door is open
        a.window?.let { w -> if (gift != null) image(w, a.rWindow.x, a.rWindow.y, a.rWindow.w, a.rWindow.h, smooth(ot / 0.8f) * (sin(t * 2.3f) * 0.08f + 0.9f)) }
        if (gift != null && card != null) {
            // the gift card stands up from the sill; it hops when poked; its egg takes it over
            val up = rise((ot - 0.3f) / 1.0f) * step(ot - 0.3f)
            val hop = spring(Env.ht, 16f, 4f)
            a.giftShadow?.let { s -> image(s, a.rGiftShadow.x, a.rGiftShadow.y, a.rGiftShadow.w, a.rGiftShadow.h, clamp01(up) * (1f - eggOn)) }
            gate(step(ot - 0.3f) * (1f - eggOn), a.giftX, a.giftY) {
                at(k(a.giftX), sill - hop * 5f, sin(t * 1.7f) * 1.5f + hop * 6f, k(1f) + hop * 0.06f, up * (1f + hop * 0.1f)) {
                    image(card, a.rGift.x - a.giftX, a.rGift.y - a.giftY, a.rGift.w, a.rGift.h)
                }
            }
        } else if (gift == null) a.closed?.let { c ->
            at(k(a.rClosed.cx), k(a.rClosed.y + a.rClosed.h), sin(t * 1.3f) * 1.5f) { image(c, -a.rClosed.w / 2f, -a.rClosed.h, a.rClosed.w, a.rClosed.h) }
        }
        // the leaf: shut it carries the day and stirs now and then to be tapped; it swings on its hinge
        val nudge = bump(t % 4f, 0f, 0.12f, 0.2f, 0.5f) * step(0f - ot)
        gate(1f - step(ot - 0.3f), a.hinge, a.rShut.cy) {
            at(k(a.hinge), k(a.rShut.cy), null, cos(easeOut(swing) * 1.35f) - nudge * 0.1f, k(1f)) {
                image(a.doorShut, a.rShut.x - a.hinge, a.rShut.y - a.rShut.cy, a.rShut.w, a.rShut.h)
                if (spec.day in 1..31) {
                    val digits = if (spec.day >= 10) listOf(spec.day / 10, spec.day % 10) else listOf(spec.day)
                    val slots = if (digits.size == 1 && a.numSlot1 != null) listOf(a.numSlot1) else a.numSlots
                    digits.forEachIndexed { i, d -> slots.getOrNull(i)?.let { s -> image(a.num[d], s.x - a.hinge, s.y - a.rShut.cy, s.w, s.h) } }
                }
            }
        }
        gate(step(ot - 0.3f), a.hinge, a.rOpen.cy) {
            at(k(a.hinge), k(a.rOpen.cy), null, clamp01((ot - 0.3f) / 0.25f) * 0.8f + 0.2f + spring(ot - 0.55f, 18f, 5f) * 0.08f, k(1f)) {
                image(a.doorOpen, a.rOpen.x - a.hinge, a.rOpen.y - a.rOpen.cy, a.rOpen.w, a.rOpen.h)
            }
        }
    }

    /** The count on the board: paper digits picked by the launcher's own numbers. */
    private fun Ink.count(a: Art) {
        fun digit(set: List<Bitmap>, value: X, slot: R, dx: X = k(0f), on: X = k(1f)) {
            for (d in 0..9) only(on * (1f - step(abs(value - d.toFloat()) - 0.5f))) { at(dx, k(0f)) { image(set[d], slot.x, slot.y, slot.w, slot.h) } }
        }
        val days = Env.days
        if (a.caps.size == 3) {
            // Russian counts: 1 день, 2-4 дня, the rest (and 11-14) дней
            val last = floor(days) % 10f
            val teens = step(floor(days) % 100f - 10.5f) * step(14.5f - floor(days) % 100f)
            val one = (1f - step(abs(last - 1f) - 0.5f)) * (1f - teens)
            val few = step(last - 1.5f) * step(4.5f - last) * (1f - teens)
            listOf(one, few, 1f - one - few).forEachIndexed { i, on -> only(on) {
                val c = a.rCaption
                if (a.captionTilt == 0f) image(a.caps[i], c.x, c.y, c.w, c.h) else at(k(c.cx), k(c.cy), k(a.captionTilt)) { image(a.caps[i], -c.w / 2f, -c.h / 2f, c.w, c.h) }
            } }
        }
        // one, two or three digits: each has its own places on the board
        a.daySlots.forEachIndexed { n, slots ->
            val on = when (n) { 0 -> 1f - step(days - 9.5f); 1 -> step(days - 9.5f) * (1f - step(days - 99.5f)); else -> step(days - 99.5f) }
            slots.forEachIndexed { i, slot ->
                val value = when (slots.size - 1 - i) { 0 -> floor(days) % 10f; 1 -> floor(days / 10f) % 10f; else -> floor(days / 100f) }
                for (d in 0..9) only(on * (1f - step(abs(value - d.toFloat()) - 0.5f))) {
                    at(k(slot.cx), k(slot.cy), k(a.dayTilt.getOrNull(n)?.getOrNull(i) ?: 0f)) { image(a.day[d], -slot.w / 2f, -slot.h / 2f, slot.w, slot.h) }
                }
            }
        }
        if (a.flipSlots.size >= 6) listOf(Env.hh, Env.mm, Env.ss).forEachIndexed { i, v ->
            digit(a.flip, floor(v / 10f), a.flipSlots[i * 2])
            digit(a.flip, floor(v) % 10f, a.flipSlots[i * 2 + 1])
        }
    }
}
