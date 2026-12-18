package n7.fidgetwidgets.toys

import android.content.Context
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.engine.withEncodedImages
import n7.fidgetwidgets.ghost.GhostArt
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.TAP
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.lerp
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import androidx.compose.remote.creation.max as rmax
import androidx.compose.remote.creation.min as rmin

/**
 * Creme brulee, 2×2 (the owner, 18.12.2026; mock-up and how its pictures are made: docs/mockups/brulee). A tap is a blow of the
 * spoon: the crust cracks where it fell, the fifth one sends it flying. Three more taps eat the cream, then the next portion
 * makes itself: cream, sugar, a gas torch. Easter egg: poke the torch three times while it works, and it turns on you: the
 * card is all fire, the crust burnt to coal, one blow breaks it.
 *
 * Pictures moved by formulas; it stands still between touches, so the document sleeps ([InkDoc.build] `busy`).
 */
class BruleeWidget : InkProvider(BruleeDef)

object BruleeDef : InkDef("brulee", 260f, 260f, BruleeWidget::class.java, 6300, 4770), ToyHost {
    private const val BG = 0xFF141416.toInt()

    // ---- the times, in seconds
    private const val AGAIN = 0.45f      // between two spoonfuls
    private const val EATEN = 1.15f      // since the last spoonful: the next portion begins
    private const val SUGAR = 1f         // .. its sugar, its torch, its end, since then
    private const val TORCH = 2.1f
    private const val BURNS = 2.5f
    const val COOKS = 5.2f
    const val EGG_LEN = 5.4f
    private const val BLACK = 2.4f       // into the egg: behind the fire the crust is coal
    private const val SMOKES = 12f

    // Glitch's visit: he knocks from below, comes out, sits; a spoon fetches him (by itself after a while), he is thrown out
    private const val G_OUT = 1.2f
    private const val G_SITS = 2f
    private const val G_WAITS = 9f
    private const val G_OFF = 2.6f

    private object E {
        const val T = 0; const val A = 1; const val P = 2; const val LX = 3; const val LZ = 4; const val ET = 5; const val BURNT = 6; const val BR = 7; const val COAL = 8
        const val SKIN = 9; const val PK = 10; const val POKES = 11; const val GT = 12; const val RT = 13; const val C = 14
    }

    const val P = FIRST              // 0..4: so many cracks; 5: the crust is off; 6, 7: spoonfuls eaten; 8: empty, the next portion is being made
    const val HIT = FIRST + 1        // the last blow or spoonful
    const val LX = FIRST + 2         // where the last blow fell, in the bowl's units
    const val LZ = FIRST + 3
    const val BROKE = FIRST + 4
    private const val COAL = FIRST + 5   // what flew off then was burnt
    const val BURNT = FIRST + 6
    const val SKIN = FIRST + 7       // which of the two crusts
    const val POKES = FIRST + 8
    private const val POKE = FIRST + 9
    const val EGG = FIRST + 10
    private const val LAST = FIRST + 11  // what the last tap did
    /** For the app, with a tap: what it does ([Did]). Between taps it says what one would do now: a quick tap hands over the value from before it. */
    const val TOLD = FIRST + 12
    const val CRACK = FIRST + 13     // four cracks, x and z each
    private const val BORN = FIRST + 21
    const val RIDE = FIRST + 22
    private const val SLOTS = 23

    /** 1..4 a crack, 5 the crust flies, 6 the burnt one does, 7..9 spoonfuls, 10 a poke at the torch, 11 the one too many, 20 Glitch is fetched. */
    private object Did { const val CRUMBLE = 6f; const val POKE = 10f; const val FETCH = 20f }

    // ---- the pictures, on a card of 200 × 200; the bowl's surface has its own units: x to the right, z to the viewer
    private const val K = 190f / 2.85f
    private const val KZ = K * 0.913f
    private const val CY = 102f - 0.126f * K
    private const val REACH = 0.74f      // a blow falls no further from the middle
    private fun sx(x: X) = x * K + 100f
    private fun sy(z: X) = z * KZ + CY
    private const val GX = -0.42f * K + 100f
    private const val GY = 0.18f * KZ + CY

    private class Piece(val s: Shiny, val x: Float, val y: Float, val w: Float, val h: Float)
    @Volatile private var boxes: Map<String, FloatArray>? = null
    private fun boxes(context: Context) = boxes ?: context.assets.open("brulee/boxes.txt").bufferedReader().readLines().filter { it.isNotBlank() }
        .associate { l -> l.split(' ').let { p -> p[0] to FloatArray(4) { p[it + 1].toFloat() } } }.also { boxes = it }
    private fun piece(context: Context, name: String, place: String = name): Piece {
        val b = boxes(context).getValue(place)
        return Piece(Shiny.of(context, "brulee/$name"), b[0], b[1], b[2], b[3])
    }
    private fun Ink.put(p: Piece, alpha: X? = null) = image(p.s.bmp, p.s.enc, p.x, p.y, p.w, p.h, alpha)
    private fun Ink.light(context: Context, name: String, x: X, y: X, r: X, alpha: X? = null) = at(x, y, null, r) { shiny(Shiny.of(context, "brulee/$name"), 0f, 0f, 2f, 2f, alpha) }

    private val PIECES = arrayOf(0f to 0f, 0.429f to 0.106f, -0.139f to 0.416f, -0.475f to -0.232f, 0.16f to -0.516f, 0.844f to 0.076f, 0.518f to 0.746f, -0.284f to 0.805f, -0.772f to 0.328f, -0.705f to -0.484f, -0.093f to -0.755f, 0.662f to -0.627f)
    private fun rnd(n: Int): Float { val s = kotlin.math.sin(n * 127.1 + 11.7) * 43758.5453; return (s - kotlin.math.floor(s)).toFloat() }

    private fun draw(context: Context, guest: Boolean = here(context)): Ink = Ink().apply {
        val t = V(E.T); val a = V(E.A); val p = V(E.P); val et = V(E.ET); val burnt = V(E.BURNT)
        val gt = V(E.GT); val rt = V(E.RT)
        val br = if (guest) gt - G_OUT else V(E.BR)
        box(0f, 0f, w, h, 0f, BG)
        ops += Ink.Push(k(0f), k(0f), null, k(1.3f), k(1.3f))
        val crust = if (guest) step(G_OUT - gt) else step(4.5f - p)
        val whole = if (guest) crust else step(5.5f - p)      // the crust, or the blow that broke it
        val egg = step(EGG_LEN - et)
        val filling = if (guest) step(rt - G_OFF) else step(p - 7.5f)
        // a blow shakes the bowl, the fifth one more; so do his knocks from below
        val knock = if (guest) spring(gt - 0.35f, 60f, 12f) + spring(gt - 0.75f, 60f, 12f) * 1.4f else spring(a, 60f, 13f) * step(1.2f - a) * whole
        val jolt = knock * 1.6f + spring(br, 50f, 9f) * step(1.2f - br) * 3f
        at(jolt, jolt * 0.7f) {
            put(piece(context, "cream"))
            // ---- what is eaten
            if (guest) put(piece(context, "bite1"), smooth((rt - 0.15f) / 0.2f))
            else {
                val sinks = smooth((a - 0.2f) / 0.1f)
                val bites = List(3) { piece(context, "bite${it + 1}") }
                pick(p, 6) { put(bites[0], sinks) }
                pick(p, 7) { put(bites[0]); put(bites[1], sinks) }
                pick(p, 8) { put(bites[1]); put(bites[2], sinks) }
            }
            // ---- the crust
            only(crust) {
                if (!guest) pick(burnt, 1) { put(piece(context, "burnt")) }
                pick(burnt, 0) { pick(V(E.SKIN), 0) { put(piece(context, "crust")) }; if (!guest) pick(V(E.SKIN), 1) { put(piece(context, "crust2")) } }
                if (!guest) for (i in 0..3) only(step(p - (i + 0.5f))) {
                    val x = V(E.C + i * 2)
                    at(sx(x), sy(V(E.C + i * 2 + 1)), null, k(1f), k(0.913f)) {
                        // (each lies its own way round)
                        at(k(0f), k(0f), x * 700f + i * 97f, clamp01(1f - a * 9f) * step(i + 1.5f - p) * 0.14f + (1.02f + i * 0.06f)) { put(piece(context, "blow${i % 3}")) }
                    }
                }
            }
            // ---- the next portion
            // (the egg stops it where it was)
            val f = if (guest) rt - G_OFF else a - EATEN - et * egg
            val fire = if (guest) k(1f) else 1f - egg
            only(filling) { cook(context, f, guest) }
            put(piece(context, "frame"))
            only(filling) { torch(context, t, f, fire, guest) }
            // ---- bits of crust
            if (guest) { crumbs(gt - 0.35f, k(GX), k(GY), 4, k(1f)); crumbs(gt - 0.75f, k(GX), k(GY), 5, k(1f)) }
            else crumbs(a, sx(V(E.LX)), sy(V(E.LZ)), 12, whole)
            if (guest) bather(context, t, gt, rt) else scoop(context, a, p)
            shards(context, br, if (guest) k(GX) else sx(V(E.LX)), if (guest) k(GY) else sy(V(E.LZ)), guest)
            if (!guest) only(whole * step(0.5f - a) * (1f - egg)) {
                val l = smooth((a - 0.05f) / 0.45f)
                spoon(context, sx(V(E.LX)) + 8f + l * 120f, sy(V(E.LZ)) - 6f - l * 110f - sin(clamp01(a * 8f) * 3.1416f) * 5f, l * 1.1f, l * -14f - 35.5f)
            }
            if (!guest) only(burnt * step(SMOKES - et)) {
                for (i in 0..6) {
                    val u = (t * 0.22f + i / 7f) % 1f
                    light(context, "smoke", sin(u * 5f + i) * 10f + (60f + rnd(i) * 80f), 110f - u * 120f, u * 26f + 14f, sin(u * 3.1416f) * clamp01((SMOKES - et) * 0.3f))
                }
            }
        }
        if (guest) words(gt, rt) else egg(context, t, a, et)
        ops += Ink.Pop
    }

    // ---- the spoon

    /** [lift] 0: its bowl touches the surface at ([x], [y]); higher: nearer to the viewer, its shadow further off. */
    private fun Ink.spoon(context: Context, x: X, y: X, lift: X, deg: X, load: X? = null, big: X = k(1f)) {
        val s = (lift * 0.35f + 1f) * big * 0.34f
        at(x + lift * 22f + 6f, y + lift * 34f + 8f, deg, s) { put(piece(context, "shadow"), 1f - clamp01(lift) * 0.55f) }
        at(x, y, deg, s) { put(piece(context, "spoon")); if (load != null) only(load) { put(piece(context, "lump")) } }
    }

    /** A spoonful: dips, comes up full, goes to the one who looks. */
    private fun Ink.scoop(context: Context, a: X, p: X) = only(step(p - 5.5f) * step(EATEN - a)) {
        val second = step(p - 6.5f); val third = step(p - 7.5f)
        val bx = second * (0.78f * K) - third * (0.31f * K) + GX
        val by = second * (-0.48f * KZ) + third * (0.6f * KZ) + GY
        val down = smooth(a / 0.14f); val dig = smooth((a - 0.12f) / 0.22f)
        val up = clamp01((a - 0.34f) / 0.8f); val full = step(a - 0.34f)
        val e = up * up
        spoon(
            context,
            lerp(bx + (1f - down) * 28f + 12f - dig * 12f - sin(dig * 3.1416f) * third * 40f, lerp(bx, k(100f), smooth(up / 0.6f)), full),
            lerp(by - (1f - down) * 60f + dig * 3f, by - sin(clamp01(up * 1.7f) * 1.57f) * 34f + e * 210f, full),
            lerp((1f - down) * 0.9f, up * 1.1f + 0.1f, full), lerp(dig * 7f - 35.5f, up * -17f - 28.6f, full), full, e * full * 2.4f + 1f,
        )
    }

    // ---- what flies off

    private fun Ink.crumbs(q: X, x: X, y: X, n: Int, on: X) = only(window(q, 0f, 0.7f) * on) {
        val colors = intArrayOf(0xFFF0A02C.toInt(), 0xFFB4520E.toInt(), 0xFFFFD071.toInt(), 0xFF5C2408.toInt())
        val small = clamp01((0.7f - q) * 5f)
        for (i in 0 until n) {
            val an = i * 6.283f / n + rnd(i) * 0.6f; val v = 30f + rnd(i + 50) * 60f; val up = 0.5f + rnd(i + 7) * 0.6f
            at(x + q * (kotlin.math.cos(an) * v * 1.5f), y + q * (kotlin.math.sin(an) * v - 120f * up) + q * q * (330f * up), q * (800f * (rnd(i + 20) - 0.5f)) + i * 50f, small * (1.2f + rnd(i + 90) * 1.6f)) { box(-1f, -0.6f, 2f, 1.3f, 0.4f, colors[i % 4]) }
        }
    }

    private fun Ink.shards(context: Context, br: X, fromX: X, fromY: X, guest: Boolean) = only(window(br, 0f, 1.3f)) {
        val gone = clamp01((1.3f - br) * 5f)
        for (i in PIECES.indices.sortedBy { rnd(it + 5) }) {
            val (px, pz) = PIECES[i]
            val near = br * (0.4f + rnd(i) * 2f) + 1f
            val dx = (px * K + 100f - fromX) * 0.93f + (rnd(i + 9) - 0.5f) * 50f
            val dy = (pz * KZ + CY - fromY) * 0.75f - (95f + rnd(i + 30) * 70f)
            at(br * near * dx + (px * K + 100f), br * dy + br * br * 330f + (pz * KZ + CY), br * ((rnd(i + 60) - 0.5f) * 400f), near, near * cos(br * ((rnd(i + 80) - 0.5f) * 11f)) * 0.913f) {
                pick(V(E.COAL), 0) { put(piece(context, "shard_$i"), gone) }
                if (!guest) pick(V(E.COAL), 1) { put(piece(context, "ash_$i"), gone) }
            }
        }
    }

    // ---- the next portion: [f] seconds into it

    private class Spot(val x: X, val y: X)
    /** The flame's way over the sugar (the patches' times in boxes.txt are counted from it). */
    private fun flame(burn: X) = Spot(clamp01((burn - 0.06f) / 0.8f) * 156f + 22f, sin(burn * 34f) * 52f + (0.05f * KZ + CY))

    private fun Ink.cook(context: Context, f: X, guest: Boolean) {
        at(k(100f), k(CY), null, smooth(f / SUGAR)) { at(-100f, -CY) { put(piece(context, "cream")) } }
        put(piece(context, "sugar"), smooth((f - SUGAR - 0.1f) / 0.95f))
        val burn = (f - TORCH) * (1f / BURNS)
        // the crust comes in soft patches, each when the flame has passed it
        for (i in 0 until 22) {
            val on = clamp01((burn - boxes(context).getValue("when_$i")[0]) / 0.07f)
            pick(V(E.SKIN), 0) { put(piece(context, "p_$i"), on) }
            if (!guest) pick(V(E.SKIN), 1) { put(piece(context, "q_$i", "p_$i"), on) }
        }
        val done = smooth((burn - 0.8f) / 0.17f)
        pick(V(E.SKIN), 0) { put(piece(context, "crust"), done) }
        if (!guest) pick(V(E.SKIN), 1) { put(piece(context, "crust2"), done) }
        // the sugar boils where the flame has just been
        val x = flame(burn).x
        for (i in 0 until 14) {
            val r = kotlin.math.sqrt(rnd(i + 70)) * 0.95f; val an = rnd(i + 170) * 6.28f
            val bx = 100f + kotlin.math.cos(an) * r * K; val by = CY + kotlin.math.sin(an) * r * KZ
            val s = sin(clamp01((x - bx) * (1f / 40f)) * 3.1416f) * (1.2f + rnd(i) * 2.2f)
            circle(k(bx), k(by), s, 0x8CFFAA32.toInt()); circle(bx - s * 0.3f, by - s * 0.3f, s * 0.28f, 0xCCFFFFFF.toInt())
        }
    }

    private fun Ink.torch(context: Context, t: X, f: X, fire: X, guest: Boolean) {
        // grains on their way down
        val su = (f - SUGAR) * (1f / (TORCH - SUGAR))
        only(window(su, 0f, 1f)) {
            for (i in 0 until 30) {
                val r = kotlin.math.sqrt(rnd(i)) * 1.03f; val an = rnd(i + 300) * 6.28f
                val u = (su - i / 30f * 0.66f) * 3f
                val fell = clamp01(u)
                circle(k(100f + kotlin.math.cos(an) * r * K), fell * fell * 120f + (CY - 120f + kotlin.math.sin(an) * r * KZ), window(u, 0f, 1f) * 1.3f, if (i % 3 == 0) 0xFFE9D9B8.toInt() else 0xFFFFFFFF.toInt())
            }
        }
        val burn = (f - TORCH) * (1f / BURNS)
        only(window(burn, 0f, 1f)) {
            val on = smooth(burn / 0.07f) * (1f - smooth((burn - 0.88f) / 0.07f)) * fire
            for (i in 5 downTo 0) { val w = flame(burn - i * 0.022f); light(context, if (i < 2) "hot" else "ember", w.x, w.y, k(30f - i * 2f), on * (1f - i * 0.12f)) }
            val w = flame(burn)
            tongue(context, t, w.x, w.y + 8f, 34f, 42f, 1, -14f, on * 0.9f)
            tongue(context, t, w.x - 7f, w.y + 6f, 24f, 30f, 4, -29f, on * 0.8f)
            only(fire) {
                val at = nozzle(f)
                val jerk = if (guest) k(0f) else spring(V(E.PK), 45f, 7f)
                at(at.x + jerk * 5f, at.y - jerk * 4f, if (guest) k(LEAN) else V(E.POKES) * -5f + LEAN + jerk * 7f) {
                    at(k(0f), k(0f), null, on * (sin(t * 61f) * 0.06f + 1f), on) { put(piece(context, "jet")) }
                    put(piece(context, "torch"))
                }
            }
        }
    }
    private const val LEAN = -56.7f
    private fun nozzle(f: X): Spot {
        val burn = (f - TORCH) * (1f / BURNS)
        val away = 1f - smooth(burn / 0.07f) + smooth((burn - 0.9f) / 0.1f)
        val w = flame(burn)
        return Spot(w.x + 26f + away * 120f, w.y - 40f - away * 110f)
    }

    /** A tongue of fire standing at ([x], [y]): three pictures melting into one another, over and over. */
    private fun Ink.tongue(context: Context, t: X, x: X, y: X, wide: Float, tall: Float, n: Int, deg: Float, alpha: X, sx: X = k(1f), sy: X = k(1f)) {
        val u = t * 9f + n * 1.7f
        val i = floor(u % 3f); val part = u % 1f
        at(x, y, sin(t * 11f + n * 2f) * 5f + deg, sx, sy) {
            for (j in 0..2) pick(i, j) {
                val one = Shiny.of(context, "brulee/fire_$j"); val next = Shiny.of(context, "brulee/fire_${(j + 1) % 3}")
                image(one.bmp, one.enc, -wide / 2f, -tall, wide, tall, (1f - part * part) * alpha); image(next.bmp, next.enc, -wide / 2f, -tall, wide, tall, part * alpha)
            }
        }
    }

    // ---- the easter egg: the torch has had enough

    private fun Ink.egg(context: Context, t: X, a: X, et: X) = only(step(EGG_LEN - et)) {
        val turn = smooth((et - 0.5f) / 0.65f)
        val comes = smooth(et / 0.45f)
        only(step(1.15f - et)) {
            val from = nozzle(a - et - EATEN)
            at(lerp(from.x, k(128f), comes), lerp(from.y, k(70f), comes), turn * -14f + (LEAN - 15f) + sin(et * 50f) * (1f - turn) * 2.5f) {
                val seen = 1f - smooth((turn - 0.2f) / 0.4f)
                put(piece(context, "jet"), seen); put(piece(context, "torch"), seen)
            }
        }
        // its mouth, straight at you
        only(step(turn - 0.01f) * step(1.9f - et)) {
            at(turn * -28f + 128f, turn * 28f + 70f, null, turn * 36f + 10f + smooth((et - 1.1f) / 0.7f) * 40f) {
                val seen = smooth(turn / 0.35f)
                put(piece(context, "mouth"), seen)
                at(k(0f), k(0f), t * 115f, sin(t * 40f) * 0.04f + 1f) { put(piece(context, "mouthfire"), seen) }
            }
        }
        val blaze = smooth((et - 1.15f) / 0.45f) * (1f - smooth((et - 3f) / 0.7f))
        only(window(et, 1.15f, 3.7f)) {
            val red = Shiny.of(context, "brulee/red")
            image(red.bmp, red.enc, -60f, -60f, 320f, 320f, blaze * 0.8f)
            light(context, "ember", k(100f), k(150f), k(190f), blaze)
            for (i in 0 until 15) {
                val j = i * 7 % 15; val r = rnd(i + 2); val deep = i / 14f
                val u = (t * (0.75f + r * 0.5f) + r * 7f) % 1f
                tongue(
                    context, t, k(100f + (j / 14f - 0.5f) * 220f), 222f + deep * 18f - u * 30f, 105f * (0.7f + r * 0.6f), (290f - deep * 170f) * (0.8f + r * 0.35f), i, (j / 14f - 0.5f) * 23f,
                    blaze * sin(clamp01(u * 1.1f + 0.12f) * 3.1416f) * 0.9f, k(if (i % 2 == 0) 1f else -1f), blaze * (sin(u * 3.1416f) * 0.3f + 0.85f),
                )
            }
            light(context, "hot", k(100f), k(100f), (1f - smooth((et - 1.2f) / 0.8f)) * 90f + 1f, blaze * (1f - smooth((et - 1.4f) / 0.5f)))
            for (i in 0 until 16) {
                val u = (t * (0.6f + rnd(i) * 0.8f) + rnd(i + 44)) % 1f
                circle(sin(u * 9f + i) * 9f + (100f + (rnd(i + 12) - 0.5f) * 220f), 210f - u * 220f, blaze * (1f - u) * (1.2f + rnd(i + 5) * 1.8f), if (i % 2 == 0) 0xFFFFD45A.toInt() else 0xFFFFB13C.toInt())
            }
        }
        // soot on the glass
        put(piece(context, "soot"), smooth((et - 2.2f) / 0.8f) * (1f - smooth((et - 4.3f) / 1.1f)))
    }

    // ---- Glitch, in the cream as in a bath
    private const val GS = 19.5f / GhostArt.U
    private fun here(context: Context) = Visits.at(context, Visits.BRULEE, BruleeWidget::class.java)

    /** A piece of the crust he came out through. */
    private fun Ink.hat(context: Context) = at(k(GhostArt.U * 0.1f), k(GhostArt.U * 0.12f), k(9f), k(1.55f), k(0.85f)) { put(piece(context, "shard_2")) }

    private fun Ink.bather(context: Context, t: X, gt: X, rt: X) {
        val u = clamp01((gt - G_OUT - 0.1f) / 0.6f)
        val up = smooth(u) + sin(u * 3.1416f) * 0.14f
        only(step(gt - G_OUT) * step(rt * -1f)) {
            at(k(GX), GY + 12f - up * 37f + sin(t * 2.2f) * 1.2f, sin(t * 1.7f) * 3f) {
                toyGhost(GhostArt.CUSTARD, k(0f), k(0f), k(GS), t, gx = sin(t * 0.9f) * 0.6f, squeeze = window(gt, 4.6f, 6.6f), tail = k(0f))
                at(k(0f), k(0f), null, k(GS)) { hat(context) }
            }
            put(piece(context, "lip"))
        }
        // the spoon has him; a flick, and he is off over your head
        only(window(rt, 0f, G_OFF)) {
            val c = smooth(rt / 0.55f)
            val f = clamp01((rt - 0.75f) / 1.5f)
            val x = lerp(GX, 92f, c); val y = lerp(GY + 4f, 96f, c)
            val flick = sin(smooth((rt - 0.7f) / 0.25f) * 3.1416f); val leaves = smooth((rt - 0.8f) / 0.7f)
            only(step(1.5f - rt)) { spoon(context, x + leaves * 150f, y + 10f - flick * 26f + leaves * 40f, c * 0.5f + 0.2f, flick * -20f - 31.5f, null, k(1.35f)) }
            val s = sin(clamp01(f * 1.35f) * 3.1416f) * GS + GS
            at(x + f * f * 130f, y - 4f - sin(clamp01(f * 1.5f) * 1.948f) * 62f + f * f * 10f, smooth(f / 0.55f) * 360f + sin(t * 22f) * 6f * step(0.75f - rt)) {
                at(k(0f), s * -(GhostArt.U * 1.3f), null, s) {
                    toyGhost(GhostArt.CUSTARD, k(0f), k(0f), k(1f), t, squeeze = window(rt, 0.6f, 1.7f), mouth = window(rt, 0f, 1.8f))
                    hat(context)
                }
            }
        }
    }

    private fun Ink.words(gt: X, rt: X) {
        fun says(text: String, x: Float, y: Float, on: X) = at(x, y, null, k(0.8f)) { toySay(text, k(0f), k(0f), on) }
        val sits = step(rt * -1f)
        says("занято!", GX + 20f, GY - 46f, window(gt, 2f, 3.9f) * sits)
        says("тёпленький…", GX + 26f, GY - 46f, window(gt, 4.7f, 6.6f) * sits)
        says("эй!", GX + 14f, GY - 42f, window(rt, 0f, 0.7f))
        says("я не десерт!", 112f, 108f, window(rt, 1f, 2.2f))
    }

    // ---- the document
    override val daily = true

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val guest = here(context)
        return InkDoc.build(
            profile.withEncodedImages(), w, h, "Brulee", SLOTS, draw(context, guest), BG, if (homeScreen) touchActionId() else null,
            update = {
                fun d(x: RFloat) = c.rf(x.toFloat())
                val now = d(clock + SHIFT)
                if (guest) {
                    set(BORN, with(c) { v(BORN) + step(v(InkDoc.WARM) * -1f + 2.5f) * (now - v(BORN)) - v(BACK) })
                    val gt = d(now - v(BORN))
                    val sits = d(step(v(BORN) - v(RIDE)) * step(v(BORN) - 1f) * step(gt - G_SITS))
                    val due = d(sits * rmax(v(TAP), step(gt - G_WAITS)))
                    set(RIDE, v(RIDE) + due * (now - v(RIDE)) - v(BACK))
                    set(TOLD, rmax(sits, step(v(RIDE) + 0.2f - now)) * Did.FETCH)
                } else {
                    val a = d(now - v(HIT))
                    val et = d(now - v(EGG))
                    val calm = d(step(et - EGG_LEN))
                    val crust = d(step(v(P) * -1f + 4.5f) * calm)
                    val cream = d(step(v(P) - 4.5f) * step(v(P) * -1f + 7.5f) * step(a - AGAIN) * calm)
                    val empty = d(step(v(P) - 7.5f) * calm)
                    val torch = d(empty * step(a - (EATEN + TORCH + 0.1f)) * step(a * -1f + (EATEN + TORCH + BURNS * 0.92f)))
                    val hit = d(v(TAP) * rmax(crust, cream))
                    val poke = d(v(TAP) * torch)
                    val third = d(step(v(POKES) - 1.5f))
                    val angry = d(poke * third)
                    val done = d(empty * step(a - (EATEN + COOKS)))
                    val black = d(step(et - BLACK) * step(et * -1f + (BLACK + 0.6f)))
                    val broke = d(hit * crust * rmax(step(v(P) - 3.5f), v(BURNT)))
                    // where the finger was, on the crust (not nearer to the rim than a blow can be)
                    val x0 = d((v(TAPX) / 1.3f - 100f) / K)
                    val z0 = d((v(TAPY) / 1.3f - CY) / KZ)
                    val far = d(with(c) { androidx.compose.remote.creation.pow(x0 * x0 + z0 * z0 + 0.0001f, 0.5f) })
                    val inner = d(rmin(c.rf(REACH) / far, c.rf(1f)))
                    val x = d(x0 * inner); val z = d(z0 * inner)
                    set(P, (v(P) + hit * (broke * (v(P) * -1f + 4f) + 1f)) * ((done + black) * -1f + 1f))
                    set(HIT, v(HIT) + hit * (now - v(HIT)) - v(BACK))
                    set(LX, v(LX) + hit * crust * (x - v(LX)))
                    set(LZ, v(LZ) + hit * crust * (z - v(LZ)))
                    for (i in 0..3) {
                        val here = d(hit * eq(v(P), i.toFloat()))
                        set(CRACK + i * 2, v(CRACK + i * 2) + here * (x - v(CRACK + i * 2)))
                        set(CRACK + i * 2 + 1, v(CRACK + i * 2 + 1) + here * (z - v(CRACK + i * 2 + 1)))
                    }
                    set(BROKE, v(BROKE) + broke * (now - v(BROKE)) - v(BACK))
                    set(COAL, v(COAL) + broke * (v(BURNT) - v(COAL)))
                    set(BURNT, rmax(v(BURNT) * (broke * -1f + 1f), black))
                    set(SKIN, v(SKIN) + hit * eq(v(P), 7f) * (v(SKIN) * -2f + 1f))
                    set(POKES, (v(POKES) + poke) * empty)
                    set(POKE, v(POKE) + poke * (now - v(POKE)) - v(BACK))
                    set(EGG, v(EGG) + angry * (now - v(EGG)) - v(BACK))
                    // what a tap does now
                    val would = d(crust * (v(P) + 1f + v(BURNT) * (v(P) * -1f + (Did.CRUMBLE - 1f))) + cream * (v(P) + 2f) + torch * (third + Did.POKE))
                    set(LAST, v(LAST) + rmax(hit, poke) * (would - v(LAST)))
                    val just = d(step(rmax(v(HIT), v(POKE)) + 0.2f - now))
                    set(TOLD, would + just * (v(LAST) - would))
                }
            },
            values = {
                val now = stored(clock + SHIFT + back)
                with(c) {
                    val none = c.rf(0f)
                    fun sure(x: RFloat) = androidx.compose.remote.creation.clamp(0f, 1f, x * 1000000f)
                    arrayOf(
                        clock, stored(now - v(HIT)), v(P), v(LX), v(LZ), stored(now - v(EGG)), v(BURNT), stored(now - v(BROKE)), v(COAL), v(SKIN), stored(now - v(POKE)), v(POKES),
                        if (guest) stored(now - v(BORN)) else none,
                        // (below 0 until the spoon comes)
                        if (guest) stored((now - v(RIDE)) * sure(v(RIDE) - v(BORN)) - sure(v(BORN) - v(RIDE))) else none,
                        *Array(8) { v(CRACK + it) },
                    )
                }
            },
            extra = intArrayOf(TOLD),
            busy = if (guest) null else { {
                val blow = c.rf(rmax(step(v(HIT) + (1.6f - SHIFT) - clock), step(v(P) - 7.5f)).toFloat())
                rmax(blow, step(v(EGG) + (SMOKES + 0.3f - SHIFT) - clock))
            } },
        )
    }

    // ---- the app's copy: the same play, for the picture on older phones
    private var n = 0
    private var hitAt = -100f
    private var lx = 0f
    private var lz = 0f
    private var brokeAt = -100f
    private var coal = false
    private var burnt = false
    private var skin = 0
    private var pokes = 0
    private var pokeAt = -100f
    private var eggAt = -100f
    private val cracks = FloatArray(8)
    private var cameAt = -100f
    private var rideAt = -200f

    @Synchronized private fun live(t: Float) {
        if (n != 8) return
        val et = t - eggAt
        if (eggAt > hitAt && et > BLACK) { n = 0; burnt = true; pokes = 0 }
        else if (et > EGG_LEN && t - hitAt > EATEN + COOKS) { n = 0; pokes = 0 }
    }

    /** What a tap at ([x], [z]) of the bowl does now ([Did]; 0: nothing). */
    @Synchronized private fun play(t: Float, x: Float, z: Float): Int {
        live(t)
        if (t - eggAt < EGG_LEN) return 0
        val a = t - hitAt
        if (n < 5) {
            hitAt = t; lx = x; lz = z
            if (burnt || n == 4) { val was = burnt; coal = was; burnt = false; n = 5; brokeAt = t; return if (was) 6 else 5 }
            cracks[n * 2] = x; cracks[n * 2 + 1] = z
            return ++n
        }
        if (n < 8) {
            if (a < AGAIN) return 0
            hitAt = t
            if (++n == 8) { skin = 1 - skin; pokes = 0 }
            return n + 1
        }
        if (a < EATEN + TORCH + 0.1f || a > EATEN + TORCH + BURNS * 0.92f) return 0
        pokes++; pokeAt = t
        if (pokes < 3) return 10
        eggAt = t
        return 11
    }

    override fun ink(context: Context): Ink = draw(context, guest(context))
    private fun guest(context: Context) = !still && here(context)

    override fun env(context: Context, t: Float): FloatArray {
        // the gallery's picture: three blows
        if (still) return sample(n = 3, a = 5f)
        live(t)
        if (guest(context)) {
            if (rideAt < cameAt && t - cameAt > G_WAITS) rideAt = cameAt + G_WAITS
            return sample(gt = t - cameAt, rt = if (rideAt >= cameAt) t - rideAt else -1f).also { it[E.T] = t }
        }
        return floatArrayOf(t, t - hitAt, n.toFloat(), lx, lz, t - eggAt, if (burnt) 1f else 0f, t - brokeAt, if (coal) 1f else 0f, skin.toFloat(), t - pokeAt, pokes.toFloat(), 0f, 0f) + cracks
    }
    override fun moving(t: Float) = t - hitAt < 1.6f || n == 8 || t - eggAt < SMOKES || t - cameAt < G_WAITS + G_OFF + COOKS

    private var told = -1f
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        told = extra.getOrElse(0) { -1f }
        try { tap(context, x, y) } finally { told = -1f }
    }

    override fun tap(context: Context, x: Float, y: Float) {
        Visits.touch(context, Visits.BRULEE)
        val t = now()
        // the home screen's copy says itself what the tap did; the picture's is worked out here
        val did = if (here(context)) {
            if (rideAt < cameAt && (System.currentTimeMillis() - Visits.startMs(context)) / 1000f > G_SITS) { rideAt = t; Did.FETCH.toInt() } else 0
        } else if (told >= 0f) Math.round(told)
        else {
            var bx = (x / 1.3f - 100f) / K; var bz = (y / 1.3f - CY) / KZ
            val far = kotlin.math.hypot(bx, bz)
            if (far > REACH) { bx *= REACH / far; bz *= REACH / far }
            play(t, bx, bz)
        }
        if (did == Did.FETCH.toInt()) Visits.comeHomeLater(context, ((G_OFF + COOKS + 0.4f) * 1000).toLong(), Visits.BRULEE)
        if (Toys.haptics(context, key)) InkWidgets.buzz(context, feel(did))
    }

    private fun feel(did: Int): List<Triple<Float, Long, Int>> = when (did) {
        0 -> listOf(Triple(0f, 10L, 70))
        in 1..4 -> listOf(Triple(0f, 14L, 150 + did * 20), Triple(0.04f, 8L, 90))
        // it flies to pieces: a crash and what rains down
        5, 6 -> listOf(Triple(0f, 34L, 255), Triple(0.07f, 16L, 190), Triple(0.13f, 12L, 140), Triple(0.2f, 10L, 110), Triple(0.3f, 8L, 80))
        7, 8 -> listOf(Triple(0.1f, 26L, 60))
        // the last spoonful; then, the new crust is done
        9 -> listOf(Triple(0.1f, 34L, 70), Triple(EATEN + COOKS - 0.3f, 12L, 120))
        10 -> listOf(Triple(0f, 12L, 160), Triple(0.07f, 10L, 100))
        11 -> buildList {
            add(Triple(0f, 20L, 200)); add(Triple(0.6f, 60L, 60)); add(Triple(0.9f, 60L, 110)); add(Triple(1.2f, 90L, 255))
            for (i in 0..8) add(Triple(1.4f + i * 0.2f, 70L, 170 - i * 14))
        }
        else -> listOf(Triple(0.1f, 24L, 120), Triple(0.78f, 34L, 240))
    }

    /** His whole visit; a tap only makes it shorter. */
    val VISIT_MS = ((G_WAITS + G_OFF + COOKS + 0.8f) * 1000).toLong()

    /** He came or went ([Visits]): the visit is played once and ends by itself, with a whole crust. */
    fun send(context: Context) {
        if (here(context)) {
            cameAt = now()
            Visits.comeHomeLater(context, VISIT_MS, Visits.BRULEE)
        }
        refresh(context)
    }

    // ---- for the self-check
    private fun sample(n: Int = 0, a: Float = 100f, et: Float = 100f, burnt: Boolean = false, br: Float = 100f, coal: Boolean = false, skin: Int = 0, pk: Float = 100f, pokes: Int = 0, gt: Float = 0f, rt: Float = 0f) =
        floatArrayOf(2f + a % 10f, a, n.toFloat(), 0.3f, -0.1f, et, if (burnt) 1f else 0f, br, if (coal) 1f else 0f, skin.toFloat(), pk, pokes.toFloat(), gt, rt, -0.42f, -0.3f, 0.4f, 0.35f, 0.1f, -0.5f, -0.35f, 0.42f)

    override fun samples(context: Context): List<Pair<String, FloatArray>> = buildList {
        add("целая" to sample()); for (x in listOf(0.03f, 0.2f)) add("удар $x" to sample(1, x)); add("4 удара" to sample(4))
        for (x in listOf(0.03f, 0.12f, 0.3f, 0.5f, 0.8f, 1.1f)) add("вдребезги $x" to sample(5, x, br = x))
        for (x in listOf(0.1f, 0.25f, 0.5f, 0.75f, 0.95f)) add("ложка $x" to sample(6, x)); add("ложка 2" to sample(7, 0.25f)); add("ложка 3" to sample(8, 0.5f))
        for (x in listOf(0.5f, 1.2f, 1.7f, 2.2f, 2.7f, 3.3f, 3.9f, 4.4f, 4.8f)) add("готовит $x" to sample(8, EATEN + x, skin = 1, pokes = if (x == 3.3f) 2 else 0, pk = if (x == 3.3f) 0.05f else 100f))
        for (x in listOf(0.05f, 0.3f, 0.7f, 1.1f, 1.4f, 1.8f, 2.3f)) add("злая $x" to sample(8, EATEN + 3.2f + x, et = x, skin = 1, pokes = 3))
        for (x in listOf(2.6f, 3.4f, 4.2f)) add("уголь $x" to sample(0, 10f, et = x, burnt = true)); add("дымится" to sample(0, 10f, et = 8f, burnt = true))
        add("уголь вдребезги" to sample(5, 0.2f, br = 0.2f, coal = true))
    }

    override fun guestSamples(): List<Pair<String, FloatArray>> = buildList {
        for (x in listOf(0.4f, 0.8f, 1.25f, 1.45f, 1.7f, 2.2f, 3.2f, 5.4f)) add("гость $x" to sample(gt = x, rt = -1f))
        for (x in listOf(0.1f, 0.4f, 0.7f, 0.95f, 1.2f, 1.5f, 1.9f, 2.3f, 3.1f, 5.4f, 6.4f, 7.7f)) add("ложка $x" to sample(gt = 6f + x, rt = x))
    }
}
