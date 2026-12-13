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
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.easeIn
import n7.fidgetwidgets.ink.easeOut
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
 * No easter eggs any more: the paper aeroplane and the kite took the run away and were dropped (the owner, 30.11.2026).
 * Glitch (a visit, after three weak runs in a row): he runs your record as a pale "record ghost" and shields the run:
 * its first hit is forgiven, he catches the man and the run goes on.
 */
class RunnerWidget : InkProvider(RunnerDef)

object RunnerDef : InkDef("runner", 520f, 260f, RunnerWidget::class.java, 1200, 4460) {
    // ---- the world, in drawing units and seconds
    /** Where he runs. */
    const val PX = 110f
    const val GROUND = 206f
    /**
     * Speed: from V0 it grows towards the cap VMAX and slows its growth on the way (Chrome Dino goes ×2.2 in about two
     * minutes): speed = VMAX - (VMAX - V0)·e^(-t/K), so distance = VMAX·t - (VMAX - V0)·K·(1 - e^(-t/K)).
     */
    private const val V0 = 210f
    private const val VMAX = 460f
    private const val K = 73f
    /**
     * The course goes by time, not distance (the gaps used to shrink as he sped up): obstacle n stands where he is at
     * n·T + 0.4 + up to 0.55 s, so between two of them there are 0.8 to 1.9 s whatever the speed. Every 6th cell is a
     * breather (only a star), and the first two cells are empty (the first ~3 s of a run).
     */
    private const val T = 1.35f
    private const val T_AT = 0.4f
    private const val T_JIT = 0.55f
    /**
     * The jump (research of 30.11.2026: Mario, Celeste, Psychonauts fall about twice as fast as they rise): up in R,
     * down in F, H high. A tap in the air while still high is a dive: straight down in DF (Chrome Dino's "drop"); a tap
     * low in the fall is kept and jumps again the moment he lands (a jump buffer). A jump counts LAT earlier than the
     * tap, for the home screen's touch delay.
     */
    private const val R = 0.34f
    private const val F = 0.24f
    private const val H = 74f
    private const val DF = 0.12f
    private const val DIVE_ABOVE = 12f
    private const val LAT = 0.04f
    /** How much bigger he is drawn than his parts. */
    private const val MAN = 1.18f
    /** Cranes (do not be in the air under one: run, or dive) come after this many seconds; groups of three boxes after that. */
    private const val BIRD_FROM = 8f
    private const val THREE_FROM = 30f
    /** A crane's lowest point above the ground: a man running passes under it, a jump does not. */
    private const val BIRD_Y = 62f
    /** Stars: where in a cell (seconds), how likely, how many points. */
    private const val STAR_AT = 0.12f
    private const val STAR_P = 0.6f
    private const val STAR_PTS = 10f
    /** Units of distance per point; a change of the time of day every [DAY] points. */
    private const val POINT = 20f
    private const val DAY = 300f
    /** Glitch's shield (he is visiting): the first hit of a run is forgiven, and nothing hurts for SG after it. */
    const val SG = 1.0f

    private object E {
        const val T = 0; const val RUN = 1; const val JT = 2; const val DT = 3; const val ALIVE = 4; const val SEED = 5; const val SV = 6; const val BEST = 7
        const val DVT = 8; const val STARS = 9; const val LSTAR = 10; const val SU = 11; const val YD = 12; const val SIZE = 13
    }
    private val t = V(E.T)
    private val run = V(E.RUN)
    private val jt = V(E.JT)
    private val dt = V(E.DT)
    private val alive = V(E.ALIVE)
    private val seed = V(E.SEED)
    private val sv = V(E.SV)
    private val bestNow = V(E.BEST)
    private val dvt = V(E.DVT)
    private val ydive = V(E.YD)
    private val stars = V(E.STARS)
    private val lstar = V(E.LSTAR)
    private val shieldUsed = V(E.SU)

    private const val START = FIRST
    private const val JUMP = FIRST + 1
    private const val DEAD = FIRST + 2
    private const val ALIVE = FIRST + 3
    private const val D = FIRST + 4
    private const val TN = FIRST + 5
    private const val RT = FIRST + 6
    private const val HW = FIRST + 7
    private const val BIRD = FIRST + 8
    private const val Y = FIRST + 9
    private const val NEAR = FIRST + 10
    private const val DANGER = FIRST + 11
    private const val CALM = FIRST + 12
    private const val OK = FIRST + 13
    private const val SAVED = FIRST + 14
    private const val HIT = FIRST + 15
    private const val BEST = FIRST + 16
    private const val SEED = FIRST + 17
    private const val GO = FIRST + 18
    private const val GROUNDED = FIRST + 19
    private const val J1EV = FIRST + 20
    private const val FALL = FIRST + 21
    private const val TALL = FIRST + 22
    private const val SEX = FIRST + 23
    private const val SH = FIRST + 24
    private const val GOT = FIRST + 25
    private const val STARS = FIRST + 26
    private const val LSTAR = FIRST + 27
    private const val GAMES = FIRST + 28
    private const val LAST = FIRST + 29
    private const val SHIT = FIRST + 30
    private const val CELL = FIRST + 31
    private const val YN = FIRST + 32
    private const val DIVE = FIRST + 33
    private const val YD = FIRST + 34
    private const val DIVED = FIRST + 35
    private const val DVEV = FIRST + 36
    private const val BUFT = FIRST + 37
    private const val DN = FIRST + 38
    private const val GROUP = FIRST + 39
    private const val EMPTY = FIRST + 40
    private const val SLOTS = 41

    // ---- the course, as the drawing's formulas
    private const val EK = 2.7182817f
    private const val CK = (VMAX - V0) * K
    private fun dist(run: X): X = run * VMAX - (1f - pow(EK, run * (-1f / K))) * CK
    private fun speedAt(run: X): X = VMAX - pow(EK, run * (-1f / K)) * (VMAX - V0)
    private fun hash(x: X, salt: Float): X { val s = sin(x * 12.9898f + salt) * 43758.547f; return s - floor(s) }
    /** When obstacle [n] stands (seconds into the run), and whether its cell is a breather or the empty start. */
    private fun tAt(n: X, seed: X): X = n * T + T_AT + hash(n + seed, 0f) * T_JIT
    private fun emptyAt(n: X): X = clamp01(1f - abs(n % 6f - 5f) * 2f) + step(1.5f - n)
    /** His height [jt] after the jump, [dvt] after a dive from [yd] (a dive newer than the jump wins). */
    private fun heightAt(jt: X, dvt: X, yd: X): X {
        val u1 = clamp01((R - jt) / R)
        val u2 = clamp01((jt - R) / F)
        val dived = step(jt - dvt)
        return (1f - u1 * u1 - u2 * u2) * H * (1f - dived) + dived * yd * (1f - clamp01(dvt / DF))
    }
    // ---- and the same in plain numbers, for the app's own copy of the game
    private fun distF(run: Float) = run * VMAX - (1f - kotlin.math.exp(-run / K)) * CK
    private fun hashF(x: Float, salt: Float): Float { val s = kotlin.math.sin(x * 12.9898f + salt) * 43758.547f; return s - kotlin.math.floor(s) }
    private fun tAtF(n: Float, seed: Float) = n * T + T_AT + hashF(n + seed, 0f) * T_JIT
    private fun emptyAtF(n: Float) = n < 1.5f || n % 6f == 5f
    private fun normalF(since: Float): Float { val u1 = ((R - since) / R).coerceIn(0f, 1f); val u2 = ((since - R) / F).coerceIn(0f, 1f); return (1f - u1 * u1 - u2 * u2) * H }
    /** Kinds of obstacle from its random number: 0 box, 1 group of boxes, 2 tall, 4 crane (not in the air under it); -1 none. */
    private fun kindF(r: Float, tn: Float) = when {
        r > 0.8f && tn > BIRD_FROM -> 4
        r > 0.55f && r <= 0.8f -> 2
        r > 0.3f && r <= 0.55f -> 1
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
    val STYLES = listOf("paper", "nothing")   // clay dropped by the owner, 30.11.2026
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
    /** Glitch visiting takes this world's look: paper in the paper style, 3D (glossy) in the 3D one (the owner, 30.11.2026). */
    private fun Ink.ghostHere(context: Context, x: X, y: X, s: Float, t: X, glitch: X, alpha: X? = null) =
        miniGhost(context, x, y, s, t, glitch, alpha, if (STYLES[Runs.style(context)] == "paper") n7.fidgetwidgets.ghost.GhostArt.PAPER else n7.fidgetwidgets.ghost.GhostArt.GLOSS)

    /** [best]: the record in points; [guest]: Glitch is visiting and runs that record as a pale ghost. */
    private fun draw(context: Context, best: Float, guest: Boolean): Ink = Ink().apply {
        val a = art(context)
        val d = dist(run)
        // (the paper aeroplane and the kite are gone, the owner, 30.11.2026: nothing takes the run away any more)
        val egg = k(0f)
        val kite = k(0f)
        val lift = k(0f)
        val saving = if (guest) window(sv, 0f, 1.2f) * alive else k(0f)
        // the shield is there (Glitch visiting, not used yet this run): a bubble round him and Glitch flying along beside him
        val guarded = if (guest) alive * (1f - shieldUsed) else k(0f)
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
        // the fall shakes the world for a moment
        val shake = spring(dt, 38f, 7f) * 7f * dead
        // how fast he runs now: speed lines come with it
        val speed = speedAt(run)
        val rush = clamp01((speed - 255f) / 90f) * alive
        a?.clouds?.forEachIndexed { i, c -> at(620f - (t * (5f + i * 3f) + d * 0.03f + i * 330f) % 760f, k(26f + i * 30f) + sin(t * 0.4f + i * 2f) * 2f + lift * 40f) { pic(c, -c.w / 2f, 0f) } }
        at(shake, lift * 120f) {
            if (a != null) {
                strip("far", 0.12f)
                // air between: the far land sits back in a light haze
                box(0f, 86f, w, 124f, 0f, 0x1CFFFFFF)
                strip("mid", 0.35f)
                // motes floating at middle depth
                for (i in 0 until 9) {
                    val mx = (w + 20f) - (d * 0.55f + t * 6f + i * 61f) % (w + 40f)
                    val my = k(70f + (i * 37f) % 110f) + sin(t * (0.8f + i * 0.13f) + i) * 6f
                    circle(mx, my, k(1.1f + (i % 3) * 0.5f), 0x59FFFFFF)
                }
                strip("ground", 1f)
            } else {
                for (i in 0 until 4) circle(640f - (d * 0.18f + i * 190f) % 760f, k(GROUND + 60f), k(110f + (i % 2) * 30f), HILL)
                box(0f, GROUND, w, h - GROUND, 0f, 0xFF101114.toInt())
                for (i in 0 until 9) { val x = 556f - (d + i * 64f) % 576f; line(x, k(GROUND + 14f), x + 22f, k(GROUND + 14f), 3f, 0xFF2C2F36.toInt()) }
                line(k(0f), k(GROUND), k(w), k(GROUND), 3f, DIM)
            }

            // ---- what comes: the obstacle of this cell and the next two (the course goes by time: see [T])
            val n0 = floor(run / T)
            for (j in 0..2) {
                val n = n0 + j.toFloat()
                val tn = tAt(n, seed)
                val x = dist(tn) - d + PX
                val r = hash(n + seed, 7.7f)
                val none = 1f - clamp01(emptyAt(n))
                val bird = step(r - 0.8f) * step(tn - BIRD_FROM) * none
                val tall = step(r - 0.55f) * step(0.8f - r) * none
                val group = step(r - 0.3f) * step(0.55f - r) * none
                val three = step(tn - THREE_FROM)
                val small = (1f - step(r - 0.3f) + step(r - 0.8f) * (1f - step(tn - BIRD_FROM))) * none
                // a soft contact shadow under what stands on the ground (wider under a group), a faint one under the crane
                at(x, k(GROUND + 2f), null, k(1f), k(0.22f)) {
                    circle(k(0f), k(0f), (group * (three * 30f + 24f) + 26f) * (1f - bird), 0x3A000000)
                    only(bird) { circle(0f, 0f, 18f, 0x22000000) }
                }
                // boxes are drawn a little bigger than they hit (the light halo behind them got in the way, the owner, 30.11.2026)
                fun boxAt(dx: Float, on: X, tallOne: Boolean) = only(on) {
                    at(x + dx, k(GROUND)) {
                        val o = a?.obstacles?.get(if (tallOne) "ob_tall" else "ob_small")
                        if (o != null) at(k(0f), k(0f), null, k(1.12f)) { pic(o.pic, -o["bx"], -o["by"]) }
                        else box(-13f, if (tallOne) -46f else -28f, 26f, if (tallOne) 46f else 28f, 6f, INK)
                    }
                }
                boxAt(0f, small, false)
                boxAt(0f, tall, true)
                // a group: two boxes, three from [THREE_FROM] on (one jump clears them, it must start early)
                for (dx in listOf(-22f, 22f)) boxAt(dx, group * (1f - three), false)
                for (dx in listOf(-52f, 0f, 52f)) boxAt(dx, group * three, false)
                if (a != null) {
                    val body = a.obstacles["bird_body"]
                    val wing = a.obstacles["bird_wing"]
                    if (body != null) only(bird) {
                        // its lowest point stays BIRD_Y above the ground
                        at(x, k(GROUND - BIRD_Y - (body.pic.h - body["cy"])) + sin(t * 3f) * 3f) {
                            pic(body.pic, -body["cx"], -body["cy"])
                            if (wing != null) at(k(wing["ax"] - body["cx"]), k(wing["ay"] - body["cy"]), sin(t * 13f) * 32f) { pic(wing.pic, -wing["px"], -wing["py"]) }
                        }
                    }
                } else only(bird) {
                    at(x, k(GROUND - BIRD_Y - 11f) + sin(t * 3f) * 2f) {
                        box(-20f, -5f, 40f, 10f, 5f, RED)
                        line(k(0f), k(0f), k(8f), sin(t * 14f) * 14f, 4f, RED)
                    }
                }
            }

            // ---- a star early in each cell (always in a breather): a high one wants a jump, a low one a run
            for (j in 0..2) {
                val m = n0 + j.toFloat()
                val mm = m + seed
                val taken = step(0.5f - abs(lstar - m))
                val on = clamp01(step(STAR_P - hash(mm, 3.3f)) + clamp01(emptyAt(m))) * (1f - taken)
                val high = step(hash(mm, 5.5f) - 0.5f)
                val sx = dist(m * T + STAR_AT) - d + PX
                val sy = k(GROUND - 8f - 14f) - high * 62f + sin(t * 4f + j * 2f) * 3f
                // taken: a little gold burst and "+10" floating up (small, not a ring round him)
                val pp = (k(PX) - sx) / 90f
                gate(taken * window(pp, 0f, 1f), PX, 120f) {
                    val bx = k(PX + 6f)
                    val by = sy - pp * 6f
                    val spread = easeOut(pp) * 22f
                    for (q in 0 until 6) { val ang = q * 1.047f + 0.3f; spark(bx + spread * kotlin.math.cos(ang), by + spread * kotlin.math.sin(ang), (1f - pp) * 2.6f, 0xFFFFE27A.toInt()) }
                    gate(1f - smooth((pp - 0.6f) / 0.4f), PX, 100f) { at(bx, by - 16f - pp * 22f) { words("+10", 0f, 0f, 13f, 0xFFE9B43C.toInt(), anchor = 0f, bold = true) } }
                }
                only(on) {
                    val p = a?.bits?.get("star")
                    if (p != null) at(sx, sy, t * 90f, k(1.5f)) { pic(p, -p.w / 2f, -p.h / 2f) }
                    else at(sx, sy, t * 90f) { box(-7f, -7f, 14f, 14f, 3f, a?.accent ?: RED) }
                }
            }
        }

        // ---- speed lines: the faster he runs, the more air rushes by
        gate(rush * (1f - egg) * (1f - kite), w / 2f, h / 2f) {
            for (i in 0 until 7) {
                val lx = (w + 80f) - (t * 820f + i * 149f) % (w + 160f)
                val ly = 70f + (i * 53f) % 120f
                line(lx, k(ly), lx + (34f + (i % 3) * 18f), k(ly), 1.6f, 0x4DFFFFFF)
            }
        }

        // ---- him: legs and arms swing with the ground covered; on the way up his knees come up, at the top he hangs
        // a moment, on the way down his legs reach for the ground; a dive tucks him and slams him down (dust and a
        // squash); a fall lays him on his back; the kite lifts him up with his arms high. A little bigger than before
        // (the owner found him small, 30.11.2026).
        val dived = step(jt - dvt) * alive
        val air = heightAt(jt, dvt, ydive) * alive
        val up = step(air - 1f)
        val diving = dived * window(dvt, 0f, DF)
        val rising = up * step(R - jt) * (1f - dived)
        // when he touched down last, and how hard (a dive lands harder)
        val landT = (jt - (R + F)) * (1f - dived) + (dvt - DF) * dived
        val land = spring(landT, 22f, 9f) * alive * (dived * 0.9f + 1f)
        val swing = sin(d * (2f * PI.toFloat() / 84f)) * alive * (1f - up)
        val bob = abs(sin(d * (2f * PI.toFloat() / 84f))) * 3f * alive * (1f - up)
        val fall = smooth(dt / 0.35f) * dead
        val flip = diving * 18f
        val tucked = (rising + diving) * up
        val reach = up * (1f - rising) * (1f - diving)
        val legBack = swing * 38f + tucked * 30f + reach * 14f
        val legFront = swing * -38f + tucked * -70f + reach * -24f
        val armBack = swing * -46f + rising * -40f + diving * -170f + reach * -120f + dead * -60f + kite * -150f
        val armFront = swing * 46f + rising * -30f + diving * -190f + reach * -150f + dead * 50f + kite * -170f
        gate(1f - egg, PX, GROUND) {
            val shadow = a?.puppet?.get("shadow")
            if (shadow != null) at(k(PX), k(GROUND + 1f) + lift * 120f, null, k(1f) - air * 0.004f) { pic(shadow.pic, -shadow.pic.w / 2f, -shadow.pic.h / 2f, k(1f) - air * 0.006f) }
            else circle(k(PX), k(GROUND + 4f), k(15f) - air * 0.08f, 0x55000000)
            // a puff of dust where he lands
            a?.bits?.get("dust")?.let { p ->
                val since = landT
                gate(window(since, 0f, 0.45f) * alive * (1f - dived), PX, GROUND) { at(k(PX - 6f) - since * 30f, k(GROUND - 2f), null, since * 2.2f + 0.5f) { pic(p, -p.w / 2f, -p.h, k(1f) - since * 2.2f) } }
            }
            fun man(alpha: X?) {
                val torso = a?.puppet?.get("torso")
                if (a != null && torso != null) {
                    val ox = -torso["feetX"]
                    val oy = -torso["feetY"]
                    fun limb(name: String, deg: X) { val l = a.puppet[name] ?: return; at(k(ox + l["ax"]), k(oy + l["ay"]), deg) { pic(l.pic, -l["px"], -l["py"], alpha) } }
                    limb("arm_back", armBack)
                    limb("leg_back", legBack)
                    pic(torso.pic, ox, oy, alpha)
                    if (alpha == null) a.puppet["face_ouch"]?.let { f -> only(dead) { pic(f.pic, ox + f["ax"], oy + f["ay"]) } }
                    limb("leg_front", legFront)
                    limb("arm_front", armFront)
                } else if (alpha == null) {
                    at(k(-2f), k(-22f), legBack) { line(k(0f), k(0f), k(0f), k(22f), 6f, DIM) }
                    at(k(2f), k(-22f), legFront) { line(k(0f), k(0f), k(0f), k(22f), 6f, INK) }
                    line(k(0f), k(-22f), k(0f), k(-40f), 9f, INK)
                    at(k(0f), k(-38f), armFront) { line(k(0f), k(0f), k(0f), k(16f), 5f, INK) }
                    circle(0f, -48f, 9f, INK)
                    box(-9f, -42f, 18f, 5f, 2f, RED)
                } else at(k(0f), k(-30f)) { circle(0f, 0f, 14f, 0x40FFFFFF) }
            }
            // the dive: streaks above him on the way down, and on landing a slam: a ring of dust out to both sides
            gate(diving, PX, GROUND) {
                for (q in 0 until 3) line(k(PX - 10f + q * 10f), k(GROUND - 70f) - air, k(PX - 10f + q * 10f), k(GROUND - 40f) - air - dvt * 120f, 2f, 0x99FFFFFF.toInt())
            }
            gate(dived * window(landT, 0f, 0.4f), PX, GROUND) {
                val pk = landT / 0.4f
                at(k(PX), k(GROUND + 2f), null, k(1f), k(0.36f)) { ring(k(0f), k(0f), easeOut(pk) * 34f + 8f, 3f, 0xCCFFFFFF.toInt()) }
                a?.bits?.get("dust")?.let { p ->
                    for (side in listOf(-1f, 1f)) at(k(PX) + easeOut(pk) * (26f * side), k(GROUND), null, pk * 1.3f + 0.5f) { pic(p, -p.w / 2f, -p.h, k(1f) - pk) }
                }
            }
            at(k(PX) - fall * 14f, k(GROUND) - air - bob - spring(dt, 14f, 6f) * dead * 12f - lift * 100f,
                fall * -90f + alive * 6f + swing * 1.5f + flip, (k(1f) + land * 0.06f - rising * 0.05f) * MAN, (k(1f) - land * 0.1f + rising * 0.08f) * MAN) {
                man(null)
            }
            // Glitch's shield, while it is there: a violet bubble round him, and Glitch flying along just behind and above
            // (the owner wants him in the picture while he guards, 30.11.2026)
            val heroY = k(GROUND - 34f) - air - bob
            if (guest) gate(guarded, PX, GROUND - 34f) {
                val wob = sin(t * 3.1f) * 1.5f
                circle(k(PX), heroY, wob + 36f, 0x1FB03DFF)
                ring(k(PX), heroY, wob + 36f, 2.5f, 0xB3B03DFF.toInt())
                circle(k(PX - 14f), heroY - 20f, k(4f), 0x99FFFFFF.toInt())
                circle(k(PX - 20f), heroY - 12f, k(1.8f), 0x80FFFFFF.toInt())
                ghostHere(context, k(PX - 52f) + sin(t * 1.7f) * 4f, k(GROUND - 104f) - air * 0.6f + sin(t * 2.4f) * 4f, 0.36f, t, k(0f))
            }
            // the hit: the bubble bursts, Glitch darts in and catches him ("держу!"), then flies off
            if (guest) gate(saving, PX, GROUND) {
                gate(1f - smooth(sv / 0.5f), PX, GROUND - 34f) {
                    ring(k(PX), heroY, easeOut(sv / 0.5f) * 30f + 36f, 3f, 0xCCB03DFF.toInt())
                    for (q in 0 until 8) {
                        val ang = q * 0.785f + 0.2f
                        val rr = easeOut(sv / 0.5f) * 30f + 36f
                        spark(k(PX) + rr * kotlin.math.cos(ang), heroY + rr * kotlin.math.sin(ang), k(3f), 0xFFD9A8FF.toInt())
                    }
                }
                val inn = easeOut(sv / 0.2f)
                val out = easeIn((sv - 0.75f) / 0.45f)
                val gx = k(PX - 52f) + inn * 82f + out * 200f
                val gy = k(GROUND - 104f) + inn * 40f - out * 120f - air * 0.5f
                ghostHere(context, gx, gy, 0.42f, t, k(0f))
                gate(window(sv, 0.1f, 0.85f), PX + 30f, GROUND - 80f) { at(gx - 4f, gy - 12f) { ghostSay("держу!") } }
            }
            // the bump of the fall: a flash and a burst of lines where he hit
            gate(dead * window(dt, 0f, 0.32f), PX + 18f, GROUND - 30f) {
                val pb = dt / 0.32f
                circle(k(PX + 18f), k(GROUND - 30f), (1f - pb) * 22f, 0x99FFFFFF.toInt())
                for (q in 0 until 8) {
                    val ang = q * 0.785f
                    val r0 = pb * 18f + 8f
                    val r1 = pb * 34f + 14f
                    val cs = kotlin.math.cos(ang)
                    val sn = kotlin.math.sin(ang)
                    line(r0 * cs + (PX + 18f), r0 * sn + (GROUND - 30f), r1 * cs + (PX + 18f), r1 * sn + (GROUND - 30f), 2.5f, 0xE6FFFFFF.toInt())
                }
            }
            // stars go round his head while he lies there
            a?.bits?.get("star")?.let { p ->
                gate(dead * window(dt, 0.3f, 2.6f), PX, GROUND) {
                    for (i in 0 until 3) { val ang = dt * 5f + i * 2.1f; at(k(PX - 62f) + n7.fidgetwidgets.ink.cos(ang) * 16f, k(GROUND - 22f) + sin(ang) * 6f, dt * 200f, k(0.8f)) { pic(p, -p.w / 2f, -p.h / 2f) } }
                }
            }
        }
        if (a != null) at(shake, lift * 120f) { strip("front", 1f) }

        // ---- the time of day: a sunset film, then night with a moon (only looks, no rules change)
        val ph = floor(score / DAY) % 3f
        gate(step(ph - 0.5f) * step(1.5f - ph), w / 2f, h / 2f) {
            box(0f, 0f, w, h, 0f, 0x38FF7A3D)
            // the low sun warms the bottom of the sky more than the top
            box(0f, 110f, w, 150f, 0f, 0x26FFB347)
        }
        gate(step(ph - 1.5f), w / 2f, h / 2f) {
            box(0f, 0f, w, h, 0f, 0x8A0E1636.toInt())
            for (i in 0 until 14) {
                val tw = sin(t * (2f + i * 0.37f) + i * 1.9f) * 0.5f + 0.5f
                circle(k(20f + (i * 97f) % 480f), k(14f + (i * 41f) % 92f), tw * 1.2f + 0.4f, 0xFFF3EBD0.toInt())
            }
            circle(430f, 44f, 15f, 0xFFF3EBD0.toInt())
            circle(436f, 40f, 13f, 0x8A0E1636.toInt())
        }

        // ---- Glitch, visiting: he runs your record, pale; you see how far it is, and he cheers when you pass
        if (guest) {
            val rec = max(bestNow, best)
            val gx = rec * POINT + PX - d
            val ahead = step(gx - (PX + 24f))
            val seen = alive * (1f - saving) * (1f - guarded) * step(k(w + 30f) - gx) * step(gx + 30f) * step(rec - 1f)
            gate(seen, PX, GROUND) {
                val hop = abs(sin(t * 7f)) * 10f * (1f - ahead)
                ghostHere(context, gx, k(GROUND - 52f) + sin(t * 9f) * 2f * ahead - hop, 0.45f, t, k(0f), k(0.55f) + (1f - ahead) * 0.45f)
                at(gx - 4f, k(GROUND - 64f) - hop) {
                    only(ahead * step(k(PX + 320f) - gx)) { ghostSay("догоняй!") }
                    only(1f - ahead) { ghostSay("рекорд!") }
                }
            }
            gate(1f - alive, w - 60f, GROUND) {
                ghostHere(context, k(w - 60f), k(GROUND - 52f) + sin(t * 2f) * 3f, 0.45f, t, k(0f))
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
            words("тап — прыжок, тап в воздухе — нырок вниз", w / 2f, 113f, 13f, 0xFFFFFFFF.toInt(), anchor = 0f)
        }
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val guest = guest(context)
        return InkDoc.build(
            profile.withEncodedImages(), w, h, "Runner", SLOTS, draw(context, Runs.best(context), guest), SKY, if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    val now = clock + SHIFT
                    // a tap while he lies there (and not soon after the fall: taps in rhythm used to restart at once) starts a run
                    set(GO, v(TAP) * (v(ALIVE) * -1f + 1f) * step(now - v(DEAD) - 0.8f))
                    set(START, v(START) + v(GO) * (now - v(START)) - v(BACK))
                    set(SEED, v(SEED) + v(GO) * (rand(clock) * 50f - v(SEED)))
                    set(ALIVE, step(v(START) - v(DEAD)))
                    // ---- the jump: up in R, down in F (falling faster than rising), or a dive straight down in DF
                    set(YN, (androidx.compose.remote.creation.pow(androidx.compose.remote.creation.max((v(JUMP) + (R - SHIFT) - clock) * (1f / R), rf(0f)), 2f) +
                        androidx.compose.remote.creation.pow(androidx.compose.remote.creation.clamp(0f, 1f, (now - v(JUMP) - R) * (1f / F)), 2f)) * -H + H)
                    set(DIVED, step(v(DIVE) - v(JUMP)))
                    set(Y, v(YN) * (v(DIVED) * -1f + 1f) + v(DIVED) * v(YD) * (androidx.compose.remote.creation.clamp(0f, 1f, (now - v(DIVE)) * (1f / DF)) * -1f + 1f))
                    set(GROUNDED, androidx.compose.remote.creation.max(step(now - v(JUMP) - (R + F)), v(DIVED) * step(now - v(DIVE) - DF)))
                    // a tap on the ground (or one kept from the fall): a jump, counted a little earlier than the tap
                    set(J1EV, v(ALIVE) * v(GROUNDED) * androidx.compose.remote.creation.max(v(TAP), step(v(BUFT) - v(JUMP)) * step(v(BUFT) + (0.35f - SHIFT) - clock)))
                    set(JUMP, v(JUMP) + v(J1EV) * (now - LAT - v(JUMP)) - v(BACK))
                    // a tap in the air while still high: the dive (once a jump); lower in the fall: kept for the landing (read a frame
                    // later through T1, so that it lines up with DVEV, which that same tap set)
                    set(DVEV, v(TAP) * v(ALIVE) * (v(GROUNDED) * -1f + 1f) * (v(DIVED) * -1f + 1f) * step(v(Y) - DIVE_ABOVE))
                    set(DIVE, v(DIVE) + v(DVEV) * (now - v(DIVE)) - v(BACK))
                    set(YD, v(YD) + v(DVEV) * (v(Y) - v(YD)))
                    set(BUFT, v(BUFT) + v(T1) * v(ALIVE) * (v(GROUNDED) * -1f + 1f) * (v(DVEV) * -1f + 1f) * (now - v(BUFT)) - v(BACK))
                    // ---- the course: by time; distance with the speed growing towards its cap
                    val run = now - v(START)
                    set(D, run * VMAX - (androidx.compose.remote.creation.pow(rf(EK), run * (-1f / K)) * -1f + 1f) * CK)
                    set(CELL, androidx.compose.remote.creation.floor(run * (1f / T)) + v(SEED))
                    set(TN, (v(CELL) - v(SEED)) * T + T_AT + rand(v(CELL)) * T_JIT)
                    set(DN, v(TN) * VMAX - (androidx.compose.remote.creation.pow(rf(EK), v(TN) * (-1f / K)) * -1f + 1f) * CK)
                    set(RT, rand(v(CELL), 7.7f))
                    set(EMPTY, eq((v(CELL) - v(SEED)) % 6f, 5f) + step((v(CELL) - v(SEED)) * -1f + 1.5f))
                    set(BIRD, step(v(RT) - 0.8f) * step(run - BIRD_FROM))
                    set(TALL, step(v(RT) - 0.55f) * step(v(RT) * -1f + 0.8f))
                    set(GROUP, step(v(RT) - 0.3f) * step(v(RT) * -1f + 0.55f))
                    // how far either side of it he can be hit (forgiving: smaller than drawn), a group wider
                    set(HW, v(BIRD) * 6f + 15f + v(GROUP) * (step(run - THREE_FROM) * 30f + 22f))
                    set(NEAR, step(androidx.compose.remote.creation.abs(v(DN) - v(D)) * -1f + v(HW)) * (v(EMPTY) * -1f + 1f))
                    // boxes: under 16 (6 below their top), tall ones under 34; a crane: anywhere above 14
                    set(DANGER, (v(BIRD) * -1f + 1f) * step(v(TALL) * 18f + 16f - v(Y)) + v(BIRD) * step(v(Y) - 14f))
                    // for a few frames after the clock starts again from 0 the times are off: nobody falls then; nor in an egg
                    set(CALM, androidx.compose.remote.creation.min(v(CALM) + 1f, rf(10f)) * (wrap * -1f + 1f))
                    set(OK, step(v(CALM) - 5f))
                    // a hit; with Glitch visiting the run's first one is forgiven (his shield), and nothing hurts for SG after it
                    set(HIT, v(ALIVE) * v(NEAR) * v(DANGER) * v(OK))
                    if (guest) {
                        set(SAVED, v(SAVED) + v(HIT) * step(v(START) - v(SAVED)) * (now - v(SAVED)) - v(BACK))
                        set(FALL, v(HIT) * step(v(SAVED) - v(START)) * step(now - v(SAVED) - SG))
                    } else set(FALL, v(HIT))
                    set(DEAD, v(DEAD) + v(FALL) * (now - v(DEAD)) - v(BACK))
                    // the star of this cell (always one in a breather): is there one, how high, is he at it, has he got it (once)
                    set(SEX, androidx.compose.remote.creation.max(step(rand(v(CELL), 3.3f) * -1f + STAR_P), v(EMPTY)))
                    set(SH, step(rand(v(CELL), 5.5f) - 0.5f) * 62f + 8f)
                    set(SHIT, step(androidx.compose.remote.creation.min(androidx.compose.remote.creation.abs(run % T - STAR_AT) * -1f + 0.07f, androidx.compose.remote.creation.abs(v(Y) - v(SH)) * -1f + 28f)))
                    set(GOT, v(SHIT) * v(SEX) * v(ALIVE) * (eq(v(LSTAR) - v(CELL) + v(SEED), 0f) * -1f + 1f) * (v(GOT) * -1f + 1f))
                    set(STARS, (v(STARS) + v(GOT)) * (v(GO) * -1f + 1f))
                    set(LSTAR, v(LSTAR) + v(GOT) * (v(CELL) - v(SEED) - v(LSTAR)) - v(GO) * (v(LSTAR) + 1f))
                    set(BEST, androidx.compose.remote.creation.max(v(BEST), v(ALIVE) * (androidx.compose.remote.creation.floor(v(D) / POINT) + v(STARS) * STAR_PTS)))
                    // the fall (true for a frame or two): a run's number moves on, its score is kept, for Glitch's visit
                    set(GAMES, (v(GAMES) + v(FALL)) % 1000f)
                    set(LAST, v(LAST) + v(FALL) * (androidx.compose.remote.creation.floor(v(D) / POINT) + v(STARS) * STAR_PTS - v(LAST)))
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
                        stored(clock + SHIFT - v(SAVED) + back), v(BEST),
                        stored(clock + SHIFT - v(DIVE) + back), v(STARS), v(LSTAR),
                        stored(androidx.compose.remote.creation.clamp(0f, 1f, (v(SAVED) - v(START)) * 1000f)), v(YD),
                    )
                }
            },
            cover = true, extra = intArrayOf(BEST, GAMES, LAST),
        )
    }

    private fun guest(context: Context) = Visits.at(context, Visits.RUNNER, RunnerWidget::class.java)

    // ---- the app's own copy of the game: the picture on older phones
    private var startAt = -1000f
    private var jumpAt = -1000f
    private var diveAt = -1001f
    private var diveFrom = 0f
    private var keptAt = -1002f
    private var deadAt = -999f
    private var savedAt = -1000f
    private var seedNow = 0f
    private var checked = 0f
    private var bestRun = 0f
    private var starsNow = 0
    private var lastStar = -1f
    private var runs = 0
    private val isAlive get() = startAt > deadAt
    private fun heightF(x: Float) = if (diveAt > jumpAt) diveFrom * (1f - ((x - diveAt) / DF).coerceIn(0f, 1f)) else normalF(x - jumpAt)
    private fun grounded(x: Float) = if (diveAt > jumpAt) x - diveAt >= DF else x - jumpAt >= R + F
    private fun scoreAt(d: Float) = kotlin.math.floor(d / POINT) + starsNow * STAR_PTS

    private fun jump(x: Float) {
        jumpAt = x - LAT
    }

    /** Plays the game on from the last look to [now]: a kept tap on landing, stars taken, has he hit anything? */
    private fun sync(context: Context, now: Float) {
        // steps counted, not summed: past ~6 days of uptime the Float clock no longer grows by 1/60 and a summing loop never
        // ended (ANRs on taps, Play vitals 11.12.2026, version 12; the same fix as engine/steps for the ghost, 03.12)
        val from = maxOf(checked, now - 2f)
        val span = now - from
        val n = if (span > 0f) kotlin.math.ceil(span * 60f).toInt().coerceAtLeast(1) else 0
        for (i in 1..n) {
            if (!isAlive) break
            val x = if (i == n) now else from + span * i / n
            if (keptAt > jumpAt && keptAt > diveAt && x - keptAt < 0.35f && grounded(x)) jump(x)
            val run = x - startAt
            val d = distF(run)
            val n = kotlin.math.floor(run / T)
            val y = heightF(x)
            // the star of this cell
            if ((hashF(n + seedNow, 3.3f) < STAR_P || emptyAtF(n)) && n != lastStar && kotlin.math.abs(run % T - STAR_AT) < 0.07f) {
                val sh = if (hashF(n + seedNow, 5.5f) > 0.5f) 70f else 8f
                if (kotlin.math.abs(y - sh) < 28f) { starsNow++; lastStar = n; if (Runs.haptics(context)) InkWidgets.click(context, 90) }
            }
            if (x - savedAt < SG || emptyAtF(n)) continue
            val tn = tAtF(n, seedNow)
            val kind = kindF(hashF(n + seedNow, 7.7f), tn)
            val hw = 15f + (if (kind == 4) 6f else 0f) + (if (kind == 1) (if (run > THREE_FROM) 52f else 22f) else 0f)
            val need = if (kind == 2) 34f else 16f
            if (kotlin.math.abs(distF(tn) - d) < hw && (if (kind == 4) y > 14f else y < need)) {
                if (guest(context) && savedAt < startAt) { savedAt = x; if (Runs.haptics(context)) InkWidgets.click(context, 200); continue }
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
            it[E.SV] = t - savedAt; it[E.BEST] = bestRun
            it[E.DVT] = t - diveAt; it[E.YD] = diveFrom
            it[E.STARS] = starsNow.toFloat(); it[E.LSTAR] = lastStar; it[E.SU] = if (savedAt > startAt) 1f else 0f
        }
    }
    override fun moving(t: Float) = isAlive || t - deadAt < 1f

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        sync(context, t)
        if (isAlive) {
            when {
                grounded(t) -> jump(t)
                diveAt < jumpAt && heightF(t) > DIVE_ABOVE -> {
                    diveFrom = heightF(t); diveAt = t
                }
                else -> keptAt = t
            }
            if (Runs.haptics(context)) InkWidgets.click(context, 150)
        } else if (t - deadAt > 0.8f) {
            startAt = t; checked = t; seedNow = (t * 7.31f) % 50f; starsNow = 0;  lastStar = -1f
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
        fun e(run: Float, jt: Float = 10f, alive: Float = 1f, dt: Float = 100f, sv: Float = 100f, body: (FloatArray) -> Unit = {}) = FloatArray(E.SIZE).also {
            it[E.T] = 10f + run; it[E.RUN] = run; it[E.JT] = jt; it[E.DT] = dt; it[E.ALIVE] = alive; it[E.SEED] = 3f; it[E.SV] = sv; it[E.BEST] = 120f
            it[E.DVT] = 11f; it[E.LSTAR] = -1f; it[E.SU] = 0f; it[E.YD] = 0f
            body(it)
        }
        // the 4th and 9th/10th frames are kept where they were: the store shots and Glitch's checks point at them
        val out = arrayListOf("ждёт" to e(0f, alive = 0f), "бежит" to e(4.1f), "прыжок" to e(4.5f, 0.3f),
            "нырок" to e(4.5f, 0.3f) { it[E.DVT] = 0.05f; it[E.YD] = 72f }, "журавль" to e(9f),
            "бежит" to e(8f) { it[E.STARS] = 4f }, "далеко" to e(40f) { it[E.STARS] = 9f }, "закат" to e(14f) { it[E.STARS] = 8f },
            "ночь" to e(25f) { it[E.STARS] = 12f }, "догоняй" to e(9.5f), "рекорд" to e(10f), "упал" to e(12f, alive = 0f, dt = 0.2f), "лежит" to e(12f, alive = 0f, dt = 3f))
        // Glitch's shield (drawn when he is visiting): he catches him, the ring flares, he flies off
        for (x in listOf(0.1f, 0.4f, 0.9f)) out += "щит $x" to e(9.6f, sv = x) { it[E.SU] = 1f }
        // the jump's arc (up slower than down) and the dive with its slam
        for (x in listOf(0.15f, 0.34f, 0.48f, 0.56f)) out += "дуга $x" to e(5f, x)
        for (x in listOf(0.06f, 0.14f, 0.3f)) out += "нырок $x" to e(5f, 0.2f + x) { it[E.DVT] = x; it[E.YD] = 66f }
        // a star just taken; a group of two and of three; the bump of a fall; fast
        out += "звезда +10" to e(8f * T + STAR_AT + 0.25f) { it[E.LSTAR] = 8f; it[E.STARS] = 3f }
        out += "группа 2" to e(20f); out += "группа 3" to e(45f)
        out += "удар" to e(12f, alive = 0f, dt = 0.08f)
        out += "быстро" to e(90f) { it[E.STARS] = 20f }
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
