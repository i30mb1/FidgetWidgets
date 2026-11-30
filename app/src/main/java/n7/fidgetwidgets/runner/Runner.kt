package n7.fidgetwidgets.runner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.engine.withEncodedImages
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ghost.Visits
import n7.fidgetwidgets.ghost.ghostSay
import n7.fidgetwidgets.ghost.miniGhost
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.TAP
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.floor
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.max
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.spring
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import kotlin.math.PI

/**
 * The runner, 4×2: a little man runs; a tap makes him jump, a second tap in the air a double jump.
 * Each obstacle wants its own answer: a box or a crate — jump, a high wall — double jump, a crane —
 * stay on the ground (the owner dropped the slide, 30.11.2026). Stars hang high and low between
 * obstacles (+10 each). Every 300 points the day turns: day, sunset, night.
 *
 * The whole game lives in the document's memory (moments: the start, the two jumps, the fall),
 * so the home screen plays it by itself; the app keeps the record and counts runs for Glitch's visit.
 * The course is worked out from the distance run: obstacle n stands at n * [L] plus its own offset.
 *
 * Easter eggs: every 30 obstacles (the first time after 14) he folds into a paper aeroplane; three
 * double jumps in a row and he flies a kite above the clouds while the land sinks away below.
 * Glitch (a visit, after three weak runs in a row): he runs your record as a pale "record ghost".
 */
class RunnerWidget : InkProvider(RunnerDef)

object RunnerDef : InkDef("runner", 520f, 260f, RunnerWidget::class.java, 1200, 4460) {
    // ---- the world, in drawing units and seconds
    /** Where he runs. */
    const val PX = 110f
    const val GROUND = 206f
    /** Speed at the start, and how it grows: distance = V0 * t + B * t^1.5. */
    private const val V0 = 210f
    private const val B = 11f
    /** One obstacle every L units, pushed forward by up to JIT. */
    private const val L = 380f
    private const val JIT = 90f
    /** The jump and the second (double) jump: how long, how high. */
    private const val J = 0.62f
    private const val H = 74f
    private const val J2 = 0.5f
    private const val H2 = 56f
    /** Cranes (do not jump under one) come after this distance, high walls (double jump) after that. */
    private const val BIRD_FROM = 1500f
    private const val DBL_FROM = 2600f
    /** A crane's lowest point above the ground: a man running passes under it, a jump does not. */
    private const val BIRD_Y = 62f
    /** Stars: where in an obstacle's cell, how likely, how many points. */
    private const val STAR_AT = 45f
    private const val STAR_P = 0.6f
    private const val STAR_PTS = 10f
    /** Units of distance per point; a change of the time of day every [DAY] points. */
    private const val POINT = 20f
    private const val DAY = 300f
    const val EGG_LEN = 4.2f
    const val KITE_LEN = 4.6f
    /** Nothing can hurt him for an egg and this long after. */
    private const val GRACE = 0.7f
    private const val EGG_EVERY = 30f
    private const val EGG_FIRST = 14f

    private object E {
        const val T = 0; const val RUN = 1; const val JT = 2; const val DT = 3; const val ALIVE = 4; const val SEED = 5; const val ET = 6; const val BEST = 7
        const val J2T = 8; const val STARS = 9; const val LSTAR = 10; const val KT = 11; const val SIZE = 12
    }
    private val t = V(E.T)
    private val run = V(E.RUN)
    private val jt = V(E.JT)
    private val dt = V(E.DT)
    private val alive = V(E.ALIVE)
    private val seed = V(E.SEED)
    private val et = V(E.ET)
    private val bestNow = V(E.BEST)
    private val j2t = V(E.J2T)
    private val stars = V(E.STARS)
    private val lstar = V(E.LSTAR)
    private val kt = V(E.KT)

    private const val START = FIRST
    private const val JUMP = FIRST + 1
    private const val DEAD = FIRST + 2
    private const val ALIVE = FIRST + 3
    private const val D = FIRST + 4
    private const val RJ = FIRST + 5
    private const val RT = FIRST + 6
    private const val HW = FIRST + 7
    private const val BIRD = FIRST + 8
    private const val Y1 = FIRST + 9
    private const val NEAR = FIRST + 10
    private const val DANGER = FIRST + 11
    private const val CALM = FIRST + 12
    private const val OK = FIRST + 13
    private const val EGG = FIRST + 14
    private const val EGG_GO = FIRST + 15
    private const val BEST = FIRST + 16
    private const val SEED = FIRST + 17
    private const val GO = FIRST + 18
    private const val Y2 = FIRST + 19
    private const val JUMP2 = FIRST + 20
    private const val GROUNDED = FIRST + 21
    private const val INJ1 = FIRST + 22
    private const val NOTDBL = FIRST + 23
    private const val J1EV = FIRST + 24
    private const val J2EV = FIRST + 25
    private const val DJ = FIRST + 26
    private const val KITE = FIRST + 27
    private const val WALL = FIRST + 28
    private const val TALL = FIRST + 29
    private const val SEX = FIRST + 30
    private const val SH = FIRST + 31
    private const val GOT = FIRST + 32
    private const val STARS = FIRST + 33
    private const val LSTAR = FIRST + 34
    private const val GAMES = FIRST + 35
    private const val LAST = FIRST + 36
    private const val WBAND = FIRST + 37
    private const val SHIT = FIRST + 38
    private const val CELL = FIRST + 39
    private const val SAFE = FIRST + 40
    private const val YS = FIRST + 41
    private const val NEED = FIRST + 42
    private const val SLOTS = 43

    // ---- the course, as the drawing's formulas
    private fun dist(run: X): X = run * V0 + pow(max(run, 0f), k(1.5f)) * B
    private fun hash(x: X, salt: Float): X { val s = sin(x * 12.9898f + salt) * 43758.547f; return s - floor(s) }
    private fun arc(u: X, height: Float): X = u * (1f - u) * (4f * height)
    // ---- and the same in plain numbers, for the app's own copy of the game
    private fun distF(run: Float) = run * V0 + Math.pow(run.coerceAtLeast(0f).toDouble(), 1.5).toFloat() * B
    private fun hashF(x: Float, salt: Float): Float { val s = kotlin.math.sin(x * 12.9898f + salt) * 43758.547f; return s - kotlin.math.floor(s) }
    private fun arcF(since: Float, len: Float, height: Float): Float { val u = (since / len).coerceIn(0f, 1f); return u * (1f - u) * 4f * height }
    /** Kinds of obstacle from its random number: 0 box, 1 crate, 2 tall, 3 wall (double jump), 4 crane (stay down). */
    private fun kindF(r: Float, d: Float) = when {
        r > 0.74f && d > BIRD_FROM -> 4
        r > 0.62f && r <= 0.74f -> if (d > DBL_FROM) 3 else 2
        r > 0.48f && r <= 0.62f -> 2
        r > 0.30f && r <= 0.48f -> 1
        else -> 0
    }

    private const val SKY = 0xFF1B1D22.toInt()
    private const val INK = 0xFFF4F4F5.toInt()
    private const val DIM = 0xFF8A8A93.toInt()
    private const val RED = n7.fidgetwidgets.ui.Ds.ACCENT // brand accent (was red)
    private const val HILL = 0xFF26292F.toInt()

    // ---- the paper art (assets/runner, see docs/mockups/paper-runner): strips that slide by, a puppet in parts
    private class Pic(val bmp: Bitmap, val enc: EncodedImage, val w: Float, val h: Float)
    /** A part and its numbers from meta.json, in drawing units. */
    private class Part(val pic: Pic, val n: Map<String, Float>) { operator fun get(key: String) = n[key] ?: 0f }
    private class Art(val sky: Pic, val strips: Map<String, Part>, val clouds: List<Pic>, val puppet: Map<String, Part>, val obstacles: Map<String, Part>, val bits: Map<String, Pic>,
        val ink: Int, val dim: Int, val accent: Int, val scoreRight: Boolean)
    /** The looks, in the order of the settings: each a folder of assets/runner. */
    val STYLES = listOf("paper", "nothing", "clay")
    private val arts = HashMap<String, Art?>()

    private fun art(context: Context): Art? {
        val dir = "runner/" + STYLES[Runs.style(context)]
        if (arts.containsKey(dir)) return arts[dir]
        val art = try {
            val m = JSONObject(context.assets.open("$dir/meta.json").bufferedReader().use { it.readText() })
            val u = w / m.getDouble("frame").toFloat()
            // the size comes from meta where it has one (the packed picture is smaller than the art it was cut from)
            fun pic(name: String, o: JSONObject? = null): Pic {
                val bytes = context.assets.open("$dir/$name.webp").use { it.readBytes() }
                val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val pw = o?.optDouble("w", 0.0)?.toFloat() ?: 0f
                val ph = o?.optDouble("h", 0.0)?.toFloat() ?: 0f
                return Pic(b, EncodedImage(bytes, b.width, b.height), if (pw > 0f) pw * u else w, if (ph > 0f) ph * u else h)
            }
            fun parts(group: String, strips: Boolean = false, rename: (String) -> String = { it }): Map<String, Part> {
                val g = m.getJSONObject(group)
                return g.keys().asSequence().toList().associateWith { key ->
                    val o = g.getJSONObject(key)
                    Part(pic(rename(key), if (strips) null else o), o.keys().asSequence().toList().associateWith { o.getDouble(it).toFloat() * u })
                }
            }
            Art(pic("sky"), parts("strips", strips = true), listOf("cloud_a", "cloud_b").map { pic(it, m.getJSONObject("clouds").getJSONObject(it)) },
                parts("puppet") { if (it == "shadow") "runner_shadow" else it }, parts("obstacles"),
                listOf("plane", "dust", "star", "scrap").associateWith { pic(it, m.getJSONObject(it)) },
                android.graphics.Color.parseColor(m.optString("ink", "#45312A")), android.graphics.Color.parseColor(m.optString("dim", "#7A6A5E")),
                android.graphics.Color.parseColor(m.optString("accent", "#B8432F")), m.optString("score", "center") == "right")
        } catch (e: Exception) { android.util.Log.w("Runner", "no art in $dir, drawing plainly: $e"); null }
        arts[dir] = art
        return art
    }

    private fun Ink.pic(p: Pic, x: Float, y: Float, alpha: X? = null) = image(p.bmp, p.enc, x, y, p.w, p.h, alpha)

    /** [best]: the record in points; [guest]: Glitch is visiting and runs that record as a pale ghost. */
    private fun draw(context: Context, best: Float, guest: Boolean): Ink = Ink().apply {
        val a = art(context)
        val d = dist(run)
        val egg = window(et, 0f, EGG_LEN)
        val kite = window(kt, 0f, KITE_LEN)
        // the kite lifts him and the land sinks away: 0 → 1 → 0 over the egg
        val lift = smooth(kt / 0.9f) * (1f - smooth((kt - (KITE_LEN - 0.9f)) / 0.9f)) * kite
        val dead = (1f - alive) * step(run - 0.01f)
        val score = floor(d / POINT) + stars * STAR_PTS

        // ---- the land sliding by, the far things slower (all of it sinks while he flies the kite)
        fun strip(name: String, speed: Float) {
            val s = a!!.strips[name] ?: return
            val x = (d * speed) % w * -1f
            at(x, k(0f)) { image(s.pic.bmp, s.pic.enc, 0f, s["y"], w, s["h"]) }
            at(x + (w - 0.4f), k(0f)) { image(s.pic.bmp, s.pic.enc, 0f, s["y"], w, s["h"]) }
        }
        if (a != null) pic(a.sky, 0f, 0f) else box(0f, 0f, w, h, 0f, SKY)
        a?.clouds?.forEachIndexed { i, c -> at(620f - (t * (5f + i * 3f) + d * 0.03f + i * 330f) % 760f, k(26f + i * 30f) + sin(t * 0.4f + i * 2f) * 2f + lift * 40f) { pic(c, -c.w / 2f, 0f) } }
        at(k(0f), lift * 120f) {
            if (a != null) {
                strip("far", 0.12f)
                strip("mid", 0.35f)
                strip("ground", 1f)
            } else {
                for (i in 0 until 4) circle(640f - (d * 0.18f + i * 190f) % 760f, k(GROUND + 60f), k(110f + (i % 2) * 30f), HILL)
                box(0f, GROUND, w, h - GROUND, 0f, 0xFF101114.toInt())
                for (i in 0 until 9) { val x = 556f - (d + i * 64f) % 576f; line(x, k(GROUND + 14f), x + 22f, k(GROUND + 14f), 3f, 0xFF2C2F36.toInt()) }
                line(k(0f), k(GROUND), k(w), k(GROUND), 3f, DIM)
            }

            // ---- what comes: the obstacle he is at, and the next one
            val n0 = floor(d / L)
            for (j in 0..1) {
                val n = n0 + j.toFloat() + seed
                val x = hash(n, 0f) * JIT + (L / 2f + j * L + PX) - d % L
                val r = hash(n, 7.7f)
                val here = d + j * L
                val bird = step(r - 0.74f) * step(here - BIRD_FROM)
                val wallBand = step(r - 0.62f) * step(0.74f - r)
                val wall = wallBand * step(here - DBL_FROM)
                val tall = step(r - 0.48f) * step(0.62f - r) + wallBand * (1f - step(here - DBL_FROM))
                val wide = step(r - 0.30f) * step(0.48f - r)
                val small = 1f - bird - wall - tall - wide
                if (a != null) {
                    for ((name, on) in listOf("ob_small" to small, "ob_tall" to tall, "ob_wide" to wide)) {
                        val o = a.obstacles[name] ?: continue
                        only(on) { at(x, k(GROUND)) { pic(o.pic, -o["bx"], -o["by"]) } }
                    }
                    // the wall: two tall stacks, one on the other
                    a.obstacles["ob_tall"]?.let { o ->
                        only(wall) { at(x, k(GROUND)) { pic(o.pic, -o["bx"], -o["by"]); pic(o.pic, -o["bx"], -o["by"] - o.pic.h * 0.9f) } }
                    }
                    val body = a.obstacles["bird_body"]
                    val wing = a.obstacles["bird_wing"]
                    if (body != null) only(bird) {
                        // its lowest point stays BIRD_Y above the ground
                        at(x, k(GROUND - BIRD_Y - (body.pic.h - body["cy"])) + sin(t * 3f) * 3f) {
                            pic(body.pic, -body["cx"], -body["cy"])
                            if (wing != null) at(k(wing["ax"] - body["cx"]), k(wing["ay"] - body["cy"]), sin(t * 13f) * 32f) { pic(wing.pic, -wing["px"], -wing["py"]) }
                        }
                    }
                } else {
                    only(small) { at(x, k(GROUND)) { box(-13f, -28f, 26f, 28f, 6f, INK) } }
                    only(tall) { at(x, k(GROUND)) { box(-13f, -46f, 26f, 46f, 6f, INK) } }
                    only(wall) { at(x, k(GROUND)) { box(-15f, -96f, 30f, 96f, 6f, INK) } }
                    only(wide) { at(x, k(GROUND)) { box(-30f, -28f, 60f, 28f, 8f, INK) } }
                    only(bird) {
                        at(x, k(GROUND - BIRD_Y - 11f) + sin(t * 3f) * 2f) {
                            box(-20f, -5f, 40f, 10f, 5f, RED)
                            line(k(0f), k(0f), k(8f), sin(t * 14f) * 14f, 4f, RED)
                        }
                    }
                }
            }

            // ---- stars between the obstacles: high ones want a jump, low ones a run or a slide
            for (j in 0..1) {
                val m = n0 + j.toFloat()
                val mm = m + seed
                val on = step(STAR_P - hash(mm, 3.3f)) * (1f - step(0.5f - abs(lstar - m)))
                val high = step(hash(mm, 5.5f) - 0.5f)
                val sx = k(PX + STAR_AT + j * L) - d % L
                val sy = k(GROUND - 8f - 14f) - high * 62f + sin(t * 4f + j * 2f) * 3f
                only(on) {
                    val p = a?.bits?.get("star")
                    if (p != null) at(sx, sy, t * 90f, k(1.5f)) { pic(p, -p.w / 2f, -p.h / 2f) }
                    else at(sx, sy, t * 90f) { box(-7f, -7f, 14f, 14f, 3f, a?.accent ?: RED) }
                }
            }
        }

        // ---- him: legs and arms swing with the ground covered; in the air they tuck; a fall lays him
        // on his back; the kite lifts him up with his arms high
        val u = clamp01(jt / J)
        val air = (arc(u, H) + arc(clamp01(j2t / J2), H2)) * alive
        val up = step(air - 1f)
        val swing = sin(d * (2f * PI.toFloat() / 84f)) * alive * (1f - up)
        val land = spring(jt - J, 22f, 9f) * alive
        val fall = smooth(dt / 0.35f) * dead
        // the second jump turns him over once
        val flip = window(j2t, 0f, J2) * step(jt - j2t) * smooth(j2t / J2) * -360f
        val legBack = swing * 36f + up * 24f
        val legFront = swing * -36f + up * -52f
        val armBack = swing * -42f + up * -150f + dead * -60f + kite * -150f
        val armFront = swing * 42f + up * -120f + dead * 50f + kite * -170f
        gate(1f - egg, PX, GROUND) {
            val shadow = a?.puppet?.get("shadow")
            if (shadow != null) at(k(PX), k(GROUND + 1f) + lift * 120f, null, k(1f) - air * 0.004f) { pic(shadow.pic, -shadow.pic.w / 2f, -shadow.pic.h / 2f, k(1f) - air * 0.006f) }
            else circle(k(PX), k(GROUND + 4f), k(15f) - air * 0.08f, 0x55000000)
            // a puff of dust where he lands
            a?.bits?.get("dust")?.let { p ->
                val since = jt - J
                gate(window(since, 0f, 0.45f) * alive, PX, GROUND) { at(k(PX - 6f) - since * 30f, k(GROUND - 2f), null, since * 2.2f + 0.5f) { pic(p, -p.w / 2f, -p.h, k(1f) - since * 2.2f) } }
            }
            // the kite above him, on its string
            gate(kite, PX, GROUND) {
                val kx = k(PX + 70f) + sin(t * 2.1f) * 8f
                val ky = k(GROUND - 150f) - lift * 30f + sin(t * 2.7f) * 6f
                line(k(PX + 6f), k(GROUND - 60f) - lift * 100f, kx, ky + 22f, 2f, a?.dim ?: DIM)
                at(kx, ky, sin(t * 2.1f) * 10f) {
                    box(-16f, -16f, 32f, 32f, 4f, a?.accent ?: RED)
                    line(k(-16f), k(-16f), k(16f), k(16f), 2f, 0x88FFFFFF.toInt())
                    line(k(16f), k(-16f), k(-16f), k(16f), 2f, 0x88FFFFFF.toInt())
                    for (i in 0 until 4) at(sin(t * 5f + i * 1.3f) * 5f, k(26f + i * 11f), t * 60f + i * 40f) { box(-4f, -3f, 8f, 6f, 2f, if (i % 2 == 0) (a?.accent ?: RED) else INK) }
                }
            }
            at(k(PX) - fall * 14f, k(GROUND) - air - spring(dt, 14f, 6f) * dead * 12f - lift * 100f,
                fall * -90f + alive * 6f + swing * 1.5f + flip, k(1f) + land * 0.06f, k(1f) - land * 0.1f) {
                val torso = a?.puppet?.get("torso")
                if (a != null && torso != null) {
                    val ox = -torso["feetX"]
                    val oy = -torso["feetY"]
                    fun limb(name: String, deg: X) { val l = a.puppet[name] ?: return; at(k(ox + l["ax"]), k(oy + l["ay"]), deg) { pic(l.pic, -l["px"], -l["py"]) } }
                    limb("arm_back", armBack)
                    limb("leg_back", legBack)
                    pic(torso.pic, ox, oy)
                    a.puppet["face_ouch"]?.let { f -> only(dead) { pic(f.pic, ox + f["ax"], oy + f["ay"]) } }
                    limb("leg_front", legFront)
                    limb("arm_front", armFront)
                } else {
                    at(k(-2f), k(-22f), legBack) { line(k(0f), k(0f), k(0f), k(22f), 6f, DIM) }
                    at(k(2f), k(-22f), legFront) { line(k(0f), k(0f), k(0f), k(22f), 6f, INK) }
                    line(k(0f), k(-22f), k(0f), k(-40f), 9f, INK)
                    at(k(0f), k(-38f), armFront) { line(k(0f), k(0f), k(0f), k(16f), 5f, INK) }
                    circle(0f, -48f, 9f, INK)
                    box(-9f, -42f, 18f, 5f, 2f, RED)
                }
            }
            // stars go round his head while he lies there
            a?.bits?.get("star")?.let { p ->
                gate(dead * window(dt, 0.3f, 2.6f), PX, GROUND) {
                    for (i in 0 until 3) { val ang = dt * 5f + i * 2.1f; at(k(PX - 62f) + n7.fidgetwidgets.ink.cos(ang) * 16f, k(GROUND - 22f) + sin(ang) * 6f, dt * 200f, k(0.8f)) { pic(p, -p.w / 2f, -p.h / 2f) } }
                }
            }
        }
        if (a != null) at(k(0f), lift * 120f) { strip("front", 1f) }

        // ---- above the clouds: puffs rush down past him while the kite flies
        a?.clouds?.let { cs ->
            gate(lift, w / 2f, h / 2f) {
                for (i in 0 until 4) { val c = cs[i % cs.size]; at(k(60f + i * 130f), (kt * 160f + i * 70f) % 340f - 60f) { pic(c, -c.w / 2f, 0f) } }
            }
        }
        gate(kite * step(kt - 0.6f) * (1f - step(kt - (KITE_LEN - 0.5f))), w / 2f + 90f, 200f) {
            at(k(w / 2f + 90f), k(196f), null, spring(kt - 0.6f, 9f, 3f) * 0.3f + 1f) { words("ВЫШЕ ОБЛАКОВ!", 0f, 0f, 24f, a?.accent ?: RED, anchor = 0f, bold = true) }
        }

        // ---- the time of day: a sunset film, then night with a moon (only looks, no rules change)
        val ph = floor(score / DAY) % 3f
        gate(step(ph - 0.5f) * step(1.5f - ph), w / 2f, h / 2f) { box(0f, 0f, w, h, 0f, 0x40FF7A3D) }
        gate(step(ph - 1.5f), w / 2f, h / 2f) {
            box(0f, 0f, w, h, 0f, 0x8A0E1636.toInt())
            circle(430f, 44f, 15f, 0xFFF3EBD0.toInt())
            circle(436f, 40f, 13f, 0x8A0E1636.toInt())
        }

        // ---- the egg: he is a paper aeroplane now: up, a loop towards you, and back down
        gate(egg, PX, GROUND) {
            val rise = smooth(et / 0.6f) * (1f - smooth((et - (EGG_LEN - 0.6f)) / 0.6f))
            val loop = smooth((et - 1.3f) / 1.5f)
            val ang = loop * (2f * PI.toFloat())
            val px = k(PX) + rise * 90f + sin(ang) * 46f
            val py = k(GROUND - 20f) - rise * 96f - (1f - n7.fidgetwidgets.ink.cos(ang)) * 30f
            val scrap = a?.bits?.get("scrap")
            for (i in 0 until 10) {
                val s = (et * 1.4f + i * 0.1f) % 1f
                val sx = px - s * 120f - i * 3f
                val sy = py + sin(et * 9f + i * 1.7f) * 8f + s * 30f
                if (scrap != null) at(sx, sy, et * (200f + i * 40f), 1f - s) { pic(scrap, -scrap.w / 2f, -scrap.h / 2f) }
                else circle(sx, sy, (1f - s) * 4f, if (i % 2 == 0) RED else INK)
            }
            at(px, py, loop * -360f + (1f - rise) * 20f, rise * 0.5f + 0.7f + sin(ang * 0.5f) * 0.5f) {
                val plane = a?.bits?.get("plane")
                if (plane != null) pic(plane, -plane.w / 2f, -plane.h / 2f)
                else {
                    line(k(-28f), k(6f), k(30f), k(0f), 6f, INK)
                    line(k(-28f), k(-10f), k(30f), k(0f), 6f, INK)
                    line(k(-28f), k(-10f), k(-28f), k(6f), 6f, INK)
                    line(k(-12f), k(-2f), k(-22f), k(12f), 5f, RED)
                }
            }
            at(k(w / 2f), k(62f), null, spring(et, 9f, 3f) * 0.3f + 1f) { words("ПОЛЕТЕЛИ!", 0f, 0f, 26f, a?.accent ?: RED, anchor = 0f, bold = true) }
        }

        // ---- Glitch, visiting: he runs your record, pale; you see how far it is, and he cheers when you pass
        if (guest) {
            val rec = max(bestNow, best)
            val gx = rec * POINT + PX - d
            val ahead = step(gx - (PX + 24f))
            val seen = alive * (1f - egg) * (1f - kite) * step(k(w + 30f) - gx) * step(gx + 30f) * step(rec - 1f)
            gate(seen, PX, GROUND) {
                val hop = abs(sin(t * 7f)) * 10f * (1f - ahead)
                miniGhost(context, gx, k(GROUND - 52f) + sin(t * 9f) * 2f * ahead - hop, 0.45f, t, k(0f), k(0.55f) + (1f - ahead) * 0.45f)
                at(gx - 4f, k(GROUND - 64f) - hop) {
                    only(ahead * step(k(PX + 320f) - gx)) { ghostSay("догоняй!") }
                    only(1f - ahead) { ghostSay("рекорд!") }
                }
            }
            gate(1f - alive, w - 60f, GROUND) {
                miniGhost(context, k(w - 60f), k(GROUND - 52f) + sin(t * 2f) * 3f, 0.45f, t, k(0f))
                at(k(w - 64f), k(GROUND - 64f)) { ghostSay("ещё забег?") }
            }
        }

        // ---- the score
        val ink = a?.ink ?: INK
        val dim = a?.dim ?: DIM
        if (a != null && !a.scoreRight) number(score, 5, true, k(w / 2f), k(42f), 28f, ink, anchor = 0f, weight = 700)
        else number(score, 5, true, k(w - 24f), k(40f), 26f, ink, anchor = 1f, weight = 500)
        words("рекорд", 24f, 38f, 15f, dim)
        number(max(bestNow, best), 5, false, k(82f), k(38f), 16f, dim)
        gate((1f - alive) * (1f - egg), w / 2f, 110f) {
            at(k(w / 2f), k(84f) + sin(t * 3f) * 2f) { words("тап — бежать", 0f, 0f, 22f, ink, anchor = 0f, bold = true) }
            box(w / 2f - 150f, 96f, 300f, 24f, 12f, 0xB3000000.toInt())
            words("тап — прыжок, ещё тап в воздухе — двойной", w / 2f, 113f, 13f, 0xFFFFFFFF.toInt(), anchor = 0f)
        }
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray =
        InkDoc.build(
            profile.withEncodedImages(), w, h, "Runner", SLOTS, draw(context, Runs.best(context), guest(context)), SKY, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    val now = clock + SHIFT
                    // a tap while he lies there (and not at once after the fall) starts a run with a course of its own
                    set(GO, v(TAP) * (v(ALIVE) * -1f + 1f) * step(now - v(DEAD) - 0.5f))
                    set(START, v(START) + v(GO) * (now - v(START)) - v(BACK))
                    set(SEED, v(SEED) + v(GO) * (rand(clock) * 50f - v(SEED)))
                    set(ALIVE, step(v(START) - v(DEAD)))
                    // where the feet are: on the ground (both jumps over), in the first jump, has the last jump had its second
                    set(INJ1, step((now - v(JUMP)) * -1f + J))
                    set(GROUNDED, step(now - v(JUMP) - J) * step(now - v(JUMP2) - J2))
                    set(NOTDBL, step(v(JUMP) - v(JUMP2)))
                    // a tap on the ground: a jump; a tap in the first jump: the second one
                    set(J1EV, v(TAP) * v(ALIVE) * v(GROUNDED))
                    set(J2EV, v(TAP) * v(ALIVE) * (v(GROUNDED) * -1f + 1f) * v(INJ1) * v(NOTDBL))
                    set(JUMP, v(JUMP) + v(J1EV) * (now - v(JUMP)) - v(BACK))
                    set(JUMP2, v(JUMP2) + v(J2EV) * (now - v(JUMP2)) - v(BACK))
                    // double jumps in a row (a plain jump ends the run of them); three — the kite
                    set(DJ, (v(DJ) * (v(J1EV) * v(NOTDBL) * -1f + 1f) + v(J2EV)) * (v(GO) * -1f + 1f) * step(now - v(KITE) - 0.05f))
                    set(KITE, v(KITE) + step(v(DJ) - 2.5f) * step(now - v(KITE) - 10f) * (now - v(KITE)) - v(BACK))
                    val run = now - v(START)
                    set(D, run * V0 + androidx.compose.remote.creation.pow(androidx.compose.remote.creation.max(run, rf(0f)), 1.5f) * B)
                    // the obstacle he is at: its offset, its kind, how wide the danger is, how high he must be
                    set(CELL, androidx.compose.remote.creation.floor(v(D) / L) + v(SEED))
                    set(RJ, rand(v(CELL)))
                    set(RT, rand(v(CELL), 7.7f))
                    set(BIRD, step(v(RT) - 0.74f) * step(v(D) - BIRD_FROM))
                    set(WBAND, step(v(RT) - 0.62f) * step(v(RT) * -1f + 0.74f))
                    set(WALL, v(WBAND) * step(v(D) - DBL_FROM))
                    set(TALL, step(v(RT) - 0.48f) * step(v(RT) * -1f + 0.62f) + v(WBAND) * step((v(D) - DBL_FROM) * -1f))
                    set(HW, step(v(RT) - 0.30f) * step(v(RT) * -1f + 0.48f) * 18f + 20f + v(BIRD) * 8f + v(WALL) * 4f)
                    set(Y1, androidx.compose.remote.creation.clamp(0f, 1f, (now - v(JUMP)) / J).let { u -> u * (u * -1f + 1f) * (4f * H) })
                    set(Y2, androidx.compose.remote.creation.clamp(0f, 1f, (now - v(JUMP2)) / J2).let { u -> u * (u * -1f + 1f) * (4f * H2) })
                    set(YS, v(Y1) + v(Y2))
                    set(NEED, v(TALL) * 18f + v(WALL) * 70f + 22f)
                    set(NEAR, step(androidx.compose.remote.creation.abs(v(RJ) * JIT + L / 2f - v(D) % L) * -1f + v(HW)))
                    set(DANGER, (v(BIRD) * -1f + 1f) * step(v(NEED) - v(YS)) + v(BIRD) * step(v(YS) - 14f))
                    // for a few frames after the clock starts again from 0 the times are off: nobody falls then; nor in an egg
                    set(CALM, androidx.compose.remote.creation.min(v(CALM) + 1f, rf(10f)) * (wrap * -1f + 1f))
                    set(SAFE, step(now - v(EGG) - (EGG_LEN + GRACE)) * step(now - v(KITE) - (KITE_LEN + GRACE)))
                    set(OK, step(v(CALM) - 5f) * v(SAFE))
                    set(DEAD, v(DEAD) + v(ALIVE) * v(NEAR) * v(DANGER) * v(OK) * (now - v(DEAD)) - v(BACK))
                    set(EGG_GO, v(ALIVE) * eq(androidx.compose.remote.creation.floor(v(D) / L) % EGG_EVERY, EGG_FIRST))
                    set(EGG, v(EGG) + v(EGG_GO) * step(now - v(EGG) - 10f) * (now - v(EGG)) - v(BACK))
                    // the star of this cell: is there one, how high, is he at it, has he got it (once)
                    set(SEX, step(rand(v(CELL), 3.3f) * -1f + STAR_P))
                    set(SH, step(rand(v(CELL), 5.5f) - 0.5f) * 62f + 8f)
                    set(SHIT, step(androidx.compose.remote.creation.abs(v(D) % L - STAR_AT) * -1f + 18f) * step(androidx.compose.remote.creation.abs(v(YS) - v(SH)) * -1f + 28f))
                    set(GOT, v(SHIT) * v(SEX) * v(ALIVE) * (eq(v(LSTAR) - androidx.compose.remote.creation.floor(v(D) / L), 0f) * -1f + 1f) * (v(GOT) * -1f + 1f))
                    set(STARS, (v(STARS) + v(GOT)) * (v(GO) * -1f + 1f))
                    set(LSTAR, v(LSTAR) + v(GOT) * (androidx.compose.remote.creation.floor(v(D) / L) - v(LSTAR)) - v(GO) * (v(LSTAR) + 1f))
                    set(BEST, androidx.compose.remote.creation.max(v(BEST), v(ALIVE) * (androidx.compose.remote.creation.floor(v(D) / POINT) + v(STARS) * STAR_PTS)))
                    // the fall (true for a frame or two): a run's number moves on, its score is kept, for Glitch's visit
                    set(GAMES, (v(GAMES) + v(ALIVE) * v(NEAR) * v(DANGER) * v(OK)) % 1000f)
                    set(LAST, v(LAST) + v(ALIVE) * v(NEAR) * v(DANGER) * v(OK) * (androidx.compose.remote.creation.floor(v(D) / POINT) + v(STARS) * STAR_PTS - v(LAST)))
                }
            },
            values = {
                with(c) {
                    val a = stored(androidx.compose.remote.creation.clamp(0f, 1f, (v(START) - v(DEAD)) * 1000f))
                    val since = stored(clock + SHIFT - v(START) + back)
                    val lay = stored(androidx.compose.remote.creation.max(v(DEAD) - v(START), rf(0f)))
                    arrayOf(
                        clock,
                        stored(a * since + (a * -1f + 1f) * lay),
                        stored(clock + SHIFT - v(JUMP) + back), stored(clock + SHIFT - v(DEAD) + back), a, v(SEED),
                        stored(clock + SHIFT - v(EGG) + back), v(BEST),
                        stored(clock + SHIFT - v(JUMP2) + back), v(STARS), v(LSTAR),
                        stored(clock + SHIFT - v(KITE) + back),
                    )
                }
            },
            cover = true, extra = intArrayOf(BEST, GAMES, LAST),
        )

    private fun guest(context: Context) = Visits.at(context, Visits.RUNNER, RunnerWidget::class.java)

    // ---- the app's own copy of the game: the picture on older phones
    private var startAt = -1000f
    private var jumpAt = -1000f
    private var jump2At = -1001f
    private var deadAt = -999f
    private var eggAt = -1000f
    private var kiteAt = -1000f
    private var seedNow = 0f
    private var checked = 0f
    private var bestRun = 0f
    private var starsNow = 0
    private var lastStar = -1f
    private var doubles = 0
    private var runs = 0
    private val isAlive get() = startAt > deadAt
    private fun heightAt(x: Float) = arcF(x - jumpAt, J, H) + arcF(x - jump2At, J2, H2)
    private fun grounded(x: Float) = x - jumpAt >= J && x - jump2At >= J2
    private fun scoreAt(d: Float) = kotlin.math.floor(d / POINT) + starsNow * STAR_PTS

    /** Plays the game on from the last look to [now]: stars taken, has he hit anything? */
    private fun sync(context: Context, now: Float) {
        var x = maxOf(checked, now - 2f)
        while (isAlive && x < now) {
            x = minOf(x + 1f / 60f, now)
            val d = distF(x - startAt)
            val n = kotlin.math.floor(d / L)
            val y = heightAt(x)
            // the star of this cell
            if (hashF(n + seedNow, 3.3f) < STAR_P && n != lastStar && kotlin.math.abs(d % L - STAR_AT) < 18f) {
                val sh = if (hashF(n + seedNow, 5.5f) > 0.5f) 70f else 8f
                if (kotlin.math.abs(y - sh) < 28f) { starsNow++; lastStar = n; if (Runs.haptics(context)) InkWidgets.click(context, 90) }
            }
            if (n % EGG_EVERY == EGG_FIRST && x - eggAt > 10f) { eggAt = x; if (Runs.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 60L, 200), Triple(1.3f, 1500L, 40))) }
            if (x - eggAt < EGG_LEN + GRACE || x - kiteAt < KITE_LEN + GRACE) continue
            val r = hashF(n + seedNow, 7.7f)
            val kind = kindF(r, d)
            val hw = 20f + (if (kind == 1) 18f else 0f) + (if (kind == 4) 8f else 0f) + (if (kind == 3) 4f else 0f)
            val need = when (kind) { 2 -> 40f; 3 -> 92f; else -> 22f }
            val dx = hashF(n + seedNow, 0f) * JIT + L / 2f - d % L
            if (kotlin.math.abs(dx) < hw && (if (kind == 4) y > 14f else y < need)) {
                deadAt = x
                val s = scoreAt(d)
                bestRun = maxOf(bestRun, s)
                runEnded(context, s)
                if (Runs.haptics(context)) InkWidgets.buzz(context, listOf(Triple(0f, 40L, 255), Triple(0.12f, 20L, 120)))
            }
        }
        checked = now
    }

    override fun ink(context: Context) = draw(context, Runs.best(context), guest(context))
    override fun env(context: Context, t: Float): FloatArray {
        sync(context, t)
        return FloatArray(E.SIZE).also {
            it[E.T] = t
            it[E.RUN] = if (isAlive) t - startAt else (deadAt - startAt).coerceAtLeast(0f)
            it[E.JT] = t - jumpAt; it[E.DT] = t - deadAt; it[E.ALIVE] = if (isAlive) 1f else 0f; it[E.SEED] = seedNow
            it[E.ET] = t - eggAt; it[E.BEST] = bestRun
            it[E.J2T] = t - jump2At
            it[E.STARS] = starsNow.toFloat(); it[E.LSTAR] = lastStar; it[E.KT] = t - kiteAt
        }
    }
    override fun moving(t: Float) = isAlive || t - deadAt < 1f

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        sync(context, t)
        if (isAlive) {
            when {
                grounded(t) -> {
                    if (jump2At < jumpAt) doubles = 0
                    jumpAt = t
                }
                t - jumpAt < J && jump2At < jumpAt -> {
                    jump2At = t
                    if (++doubles >= 3 && t - kiteAt > 10f) { kiteAt = t; doubles = 0 }
                }
                else -> return
            }
            if (Runs.haptics(context)) InkWidgets.click(context, 150)
        } else if (t - deadAt > 0.5f) {
            startAt = t; checked = t; seedNow = (t * 7.31f) % 50f; starsNow = 0; lastStar = -1f; doubles = 0
            if (Runs.haptics(context)) InkWidgets.click(context, 220)
        }
    }

    /** A run ended in the app's own copy: the record, and Glitch's visit. */
    private fun runEnded(context: Context, score: Float) {
        val before = Runs.best(context)
        if (score > before) Runs.setBest(context, score)
        visits(context, score, before, ++runs)
    }

    /** Glitch comes after three weak runs in a row (under 70% of the record) and goes home once you beat it. */
    private fun visits(context: Context, last: Float, bestBefore: Float, game: Int) {
        val v = Visits
        v.touch(context, v.RUNNER)
        if (bestBefore <= 0f) return
        val run = v.result(context, game, last < bestBefore * 0.7f, v.RUNNER)
        if (v.at(context, v.RUNNER)) { if (last > bestBefore) v.comeHomeLater(context, 2500L) }
        else if (run >= 3) v.want(context, v.RUNNER)
    }

    /** From the home screen: the document plays the game itself and sends its record, runs and last score along with every tap. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) {
        val best = extra.getOrElse(0) { 0f }
        val games = extra.getOrElse(1) { 0f }.toInt()
        val last = extra.getOrElse(2) { 0f }
        val before = Runs.best(context)
        if (best > before) Runs.setBest(context, best)
        val p = context.getSharedPreferences("runner", Context.MODE_PRIVATE)
        if (games != p.getInt("docGames", -1)) {
            p.edit().putInt("docGames", games).apply()
            if (games > 0) visits(context, last, before, games)
        } else Visits.touch(context, Visits.RUNNER)
        if (Runs.haptics(context)) InkWidgets.click(context, 150)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(run: Float, jt: Float = 10f, alive: Float = 1f, dt: Float = 100f, et: Float = 100f, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 10f + run; it[E.RUN] = run; it[E.JT] = jt; it[E.DT] = dt; it[E.ALIVE] = alive; it[E.SEED] = 3f; it[E.ET] = et; it[E.BEST] = 120f
            it[E.J2T] = 10f; it[E.LSTAR] = -1f; it[E.KT] = 100f
            body(it)
        }
        val out = arrayListOf("ждёт" to e(0f, alive = 0f), "бежит" to e(1.1f), "прыжок" to e(1.5f, 0.3f),
            "двойной" to e(1.5f, 0.35f) { it[E.J2T] = 0.2f }, "журавль" to e(9f),
            "бежит" to e(8f) { it[E.STARS] = 4f }, "далеко" to e(22f) { it[E.STARS] = 9f }, "закат" to e(14f) { it[E.STARS] = 8f },
            "ночь" to e(25f) { it[E.STARS] = 12f }, "догоняй" to e(9.5f), "рекорд" to e(10f), "упал" to e(12f, alive = 0f, dt = 0.2f), "лежит" to e(12f, alive = 0f, dt = 3f))
        for (x in listOf(0.3f, 1.2f, 2.0f, 2.8f, 3.9f)) out += "яйцо $x" to e(20f, et = x)
        for (x in listOf(0.5f, 1.5f, 2.6f, 4.0f)) out += "змей $x" to e(6f) { it[E.KT] = x }
        return out
    }
}

object Runs {
    private fun prefs(context: Context) = context.getSharedPreferences("runner", Context.MODE_PRIVATE)
    fun haptics(context: Context) = prefs(context).getBoolean("haptics", true)
    fun setHaptics(context: Context, value: Boolean) = prefs(context).edit().putBoolean("haptics", value).apply()
    /** Which look: an index into [RunnerDef.STYLES]. */
    fun style(context: Context) = prefs(context).getInt("style", 0).coerceIn(0, RunnerDef.STYLES.size - 1)
    fun setStyle(context: Context, value: Int) = prefs(context).edit().putInt("style", value).apply()
    fun best(context: Context) = prefs(context).getFloat("best", 0f)
    fun setBest(context: Context, value: Float) = prefs(context).edit().putFloat("best", value).apply()
}
