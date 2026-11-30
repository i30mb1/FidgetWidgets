package n7.fidgetwidgets.real

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.HOUR
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkProvider
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.abs
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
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
import org.json.JSONObject

/**
 * The island, 4×2: a pop-up-book island in a paper sea (the art is built with the papercraft kit,
 * docs/mockups/paper-island, and cut into one sprite per card). Nothing here is a video: the home
 * screen draws the printed sea and then every card as its own picture, and moves the cards by
 * formulas — they sway in the wind, and fold flat and spring back up on their hinges.
 *
 * The island is a measure of rest from the phone (the owner's idea, his variant 2, "a living
 * balance"): while the home screen is not looked at, a card stands up for every three minutes away;
 * every return to the home screen costs a card and a half. So an hour away grows most of the island,
 * and checking the phone every few minutes keeps it bare. The level lives in the document's memory;
 * the app keeps the last level it heard of (with every tap) and the time, to start a new document from.
 * What the widget can tell is only whether the home screen is shown: time in another app counts as away.
 * A tap also presses down the cards near your finger; the rest quiver as the gust passes.
 */
class IslandWidget : InkProvider(IslandDef) {
    override fun onUpdate(context: Context, manager: android.appwidget.AppWidgetManager, ids: IntArray) {
        InkWidgets.atNextMinute(context, IslandWidget::class.java, 1191)   // the minute tick keeps the count (see IslandDef.level)
        super.onUpdate(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: android.content.Intent) {
        when (intent.action) {
            // the midnight resend is gone: the island no longer changes with the day, and a new document lost the cards folded since the last tap
            ACTION_DAY -> {}
            InkWidgets.ACTION_MINUTE -> if (InkWidgets.placed(context, IslandWidget::class.java)) IslandDef.tick(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        InkWidgets.cancel(context, IslandWidget::class.java, 1190, ACTION_DAY)
        InkWidgets.cancel(context, IslandWidget::class.java, 1191, InkWidgets.ACTION_MINUTE)
    }

    companion object {
        const val ACTION_DAY = "n7.fidgetwidgets.ISLAND_DAY"

        /** Just after midnight the island is a day older: the widget is sent again, with the new card lying on the page. */
        fun scheduleNextDay(context: Context) {
            val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
            val next = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_YEAR, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 5); set(java.util.Calendar.MILLISECOND, 0)
            }
            val intent = android.app.PendingIntent.getBroadcast(
                context, 1190, android.content.Intent(context, IslandWidget::class.java).setAction(ACTION_DAY),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
            alarms.setAndAllowWhileIdle(android.app.AlarmManager.RTC, next.timeInMillis, intent)
        }
    }
}

object IslandDef : InkDef("island", 520f, 260f, IslandWidget::class.java, 1100, 4410) {
    // Only what is remembered from frame to frame: which card the last tap lay on is one number, not a slot per card (88 slots
    // were too heavy for the home screen, 30.11.2026: CLAUDE.md, "ячеек памяти — как можно меньше").
    private const val HIT_AT = FIRST
    private const val GX = FIRST + 1
    private const val GY = FIRST + 2
    private const val UP_AT = FIRST + 3
    private const val PIECES = 30
    /** The card the last tap lay on (its order; the top one where cards overlap), -1 before any. */
    internal const val CARD = FIRST + 4
    /** How many cards stand (0..30, a fraction while one is on its way), the level being shown (it follows, so cards rise one by one), and the last frame's minute. */
    private const val LEVEL = FIRST + 5
    private const val SHOWN = FIRST + 6
    private const val LASTM = FIRST + 7
    private const val SLOTS = 8
    /** Minutes away for one card; cards a return costs; cards a second the shown level moves. */
    const val MINUTES = 1f      // the whole island (30 cards) grows in half an hour away (the owner, 29.11.2026)
    const val COST = 0f         // a return no longer costs cards: the time the home screen is looked at folds them, a card a minute
    private const val PACE = 2.5f
    /** The drawing's numbers: the clock, the last tap (how long ago, where), the pop-up, then each card's own tap. */
    private const val OWN = 5
    /** 1 at night (the lighthouse is lit). */
    private const val NIGHT = OWN + PIECES
    /** The level being shown. */
    private const val GROWN = NIGHT + 1
    /** These answer a tap in their own way; the rest fold down under the finger. */
    private val ACTORS = setOf("crab", "palm", "palm 2", "palm 3", "palm 4", "banana plant", "campfire", "boat", "dolphin", "buoy", "totem", "surfboard",
        "red flowers", "yellow flowers", "grass tuft", "grass tuft 2", "sprout", "flower bush", "hut", "lighthouse", "wave", "wave 2")
    const val LAST_DAY = 30

    /** One card: its picture, its shadow, where its hinge is (drawing units). */
    class Piece(
        val name: String, val order: Int, val day: Int, val kind: String, val sway: Float, val depth: Float, val hx: Float, val hy: Float,
        val x: Float, val y: Float, val w: Float, val h: Float, val bmp: Bitmap,
        val sx: Float, val sy: Float, val sw: Float, val sh: Float, val shadow: Bitmap?,
    )

    private class Art(val life: Map<String, Bitmap>, val ripples: Bitmap?, val ground: Bitmap, val pieces: List<Piece>, val pitch: Float)
    private var art: Art? = null

    private fun art(context: Context): Art = art ?: run {
        fun bmp(name: String): Bitmap? = try { context.assets.open("island/$name").use { BitmapFactory.decodeStream(it) } } catch (e: Exception) { null }
        val json = JSONObject(context.assets.open("island/pieces.json").bufferedReader().use { it.readText() })
        val u = w / json.getDouble("width").toFloat()          // the art's pixels to drawing units
        val list = json.getJSONArray("pieces")
        val pieces = (0 until list.length()).mapNotNull { i ->
            val p = list.getJSONObject(i)
            val id = p.getString("id")
            val b = bmp("p_$id.webp") ?: return@mapNotNull null
            fun f(key: String) = p.optDouble(key, 0.0).toFloat() * u
            Piece(p.optString("name"), i, p.getInt("day"), p.optString("kind", "prop"), p.optDouble("sway", 1.0).toFloat(), p.optDouble("depth", i.toDouble()).toFloat(),
                f("hx"), f("hy"), f("x"), f("y"), f("w"), f("h"), b, f("sx"), f("sy"), f("sw"), f("sh"), if (p.optDouble("sw", 0.0) > 1.0) bmp("s_$id.webp") else null)
        }.sortedBy { it.depth }
        val life = listOf("gull_a", "gull_b", "gull_shadow", "butterfly_a", "butterfly_b", "butterfly2_a", "butterfly2_b", "smoke_1", "smoke_2", "smoke_3",
            "fish_a", "splash", "turtle", "cloud_shadow", "lamp_glow", "crab_b").mapNotNull { n -> bmp("life_$n.webp")?.let { n to it } }.toMap()
        Art(life, bmp("ripples_a.webp"), bmp("ground.webp")!!, pieces, Math.toRadians(json.optDouble("pitch", 48.0)).toFloat())
    }.also { art = it }

    /** The day the island is at: 1..30. */
    fun day(context: Context): Int {
        val forced = Real.islandDay(context)
        return (if (forced > 0) forced else Real.islandDays(context)).coerceIn(1, LAST_DAY)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("island", Context.MODE_PRIVATE)
    /**
     * How many cards stand now, as far as the app can tell. With the honest count: from the screen's history. Without it, from
     * the minute tick ([tick]), which comes only while the phone is awake: a gap of about a minute was time in the phone (a card
     * folds a minute), a longer gap was a dark screen (a card grows a minute), all but the minute it woke in.
     */
    fun level(context: Context): Float {
        val forced = Real.islandDay(context)
        if (forced > 0) return forced.toFloat()
        if (IslandRest.on(context)) return IslandRest.level(context)
        val p = prefs(context)
        if (!p.contains("at")) { save(context, 6f); return 6f }
        val gap = ((System.currentTimeMillis() - p.getLong("at", System.currentTimeMillis())) / 60000f).coerceAtLeast(0f)
        val was = p.getFloat("level", 6f)
        val level = if (gap <= AWAKE_GAP) was - gap / IslandRest.ON_MINUTES else was + (gap - 1f) / IslandRest.OFF_MINUTES - 1f / IslandRest.ON_MINUTES
        save(context, level)
        return level.coerceIn(0f, LAST_DAY.toFloat())
    }
    /** Minute ticks this far apart (minutes) or closer: the phone was awake in between. */
    private const val AWAKE_GAP = 1.6f
    private fun save(context: Context, level: Float) = prefs(context).edit().putFloat("level", level.coerceIn(0f, LAST_DAY.toFloat())).putLong("at", System.currentTimeMillis()).apply()

    /** A card of level [day] is on the island: 1 once the shown level has reached it. */
    private fun grown(day: Int): X = step(V(GROWN) - day + (1f - RISE_FROM))

    /** The part of its level a card waits out unseen: it does not lie on the page, it comes up only near the end (the owner's wish of 29.11.2026). */
    private const val RISE_FROM = 0.6f

    /** A card rising on its hinge from the moment [u] passes 0: 0 flat, 1 up, with one overshoot and a quiver. */
    private fun rise(u0: X): X { val u = max(u0, 0f); return step(u0) * (1f - pow(2.7182817f, u * -6f) * (cos(u * 9f) + sin(u * 9f) * 0.55f)) }

    /** A small free card (a bird, a puff of smoke): its picture about its middle, or about ([px], [py]) of it. Half a unit per pixel. */
    private fun Ink.card(b: Bitmap, x: X, y: X, deg: X? = null, sx: X = k(1f), sy: X = sx, px: Float = b.width / 4f, py: Float = b.height / 4f) =
        at(x, y, deg, sx, sy) { image(b, -px, -py, b.width / 2f, b.height / 2f) }

    private fun draw(context: Context): Ink = Ink().apply {
        val a = art(context)
        val t = V(0)
        val since = V(1)
        val level = V(GROWN)
        image(a.ground, 0f, 0f, w, h)
        // glints on the open water, drifting slowly to and fro
        a.ripples?.let { r -> at(sin(t * 0.7f) * 2.7f, sin(t * 0.43f) * 0.5f) { image(r, 0f, 0f, w, h) } }
        val shown = a.pieces
        // a turtle paddles to and fro in the lagoon
        a.life["turtle"]?.let { b -> gate(grown(3)) { card(b, k(232f) + sin(t * 0.07f) * 82f, k(243f) + sin(t * 0.5f) * 1.5f, sin(t * 2.2f) * 4f, clamp(cos(t * 0.07f) * 30f, -1f, 1f), k(1f)) } }
        // the gulls' shadows slide over the page
        val gulls = listOf(Triple(34f, 300f, 46f), Triple(27f, 900f, 78f))      // speed, start, height
        fun gullX(g: Triple<Float, Float, Float>): X = (t * g.first + g.second) % 1500f - 90f
        a.life["gull_shadow"]?.let { b -> gate(grown(2)) { for (g in gulls) card(b, gullX(g) + 26f, k(g.third + 92f)) } }
        // each card: how flat it lies (0 up .. 1 flat), and its turn about the hinge
        val flat = ArrayList<X>()
        val turn = ArrayList<X>()
        // its own life: where it wanders to, and how it stretches
        val ox = ArrayList<X>()
        val oy = ArrayList<X>()
        val tall = ArrayList<X>()
        val wide = ArrayList<X>()
        // whether it is drawn at all: a card below its level is not there (no card lies flat on the page)
        val seen = ArrayList<X>()
        shown.forEachIndexed { i, p ->
            val dx = V(2) - p.hx
            val dy = V(3) - p.hy
            val d = pow(dx * dx + dy * dy, k(0.5f))
            val s = since - d / 700f                           // the gust reaches it later the farther it stands
            val near = if (p.name in ACTORS) k(0f) else smooth(1f - d / 80f)
            val own = V(OWN + p.order)                        // seconds since this very card was tapped
            val press = smooth(s / 0.1f) * (1f - rise(s - 0.26f)) * near
            var moveX: X = k(0f)
            var moveY: X = k(0f)
            var lean: X = k(0f)
            var stretch: X = k(1f)
            var dive: X = k(0f)
            var turnRound: X = k(1f)
            var away: X = k(0f)
            when (p.name) {
                "crab" -> {          // scuttles sideways to a new spot, waits, scuttles back; tapped, it bolts
                    val c = clamp(sin(t * 0.22f + 1f) * 4f, -1f, 1f)
                    val dash = bump(own, 0f, 0.2f, 1.4f, 2.2f)
                    moveX = c * 13f + dash * 26f
                    moveY = abs(sin(t * 10f)) * (1f - c * c) * -1.2f + abs(sin(own * 14f)) * dash * -3.5f
                    lean = sin(t * 10f) * (1f - c * c) * 4f + sin(own * 14f) * dash * 7f
                }
                "dolphin" -> {       // lies in the page; every so often, and at a tap, leaps out in an arc
                    val ph = (t + 6f) % 19f
                    val now1 = window(own, 0f, 1.6f)
                    val q = now1 * clamp01(own / 1.6f) + (1f - now1) * clamp01(ph / 1.6f)
                    val up1 = now1 * bump(own, 0f, 0.3f, 1.25f, 1.6f) + (1f - now1) * bump(ph, 0f, 0.3f, 1.25f, 1.6f)
                    dive = 1f - up1
                    away = step(0.03f - up1)                  // under the water between leaps, not lying on it
                    moveY = sin(q * 3.1416f) * -11f
                    moveX = q * -10f + 5f
                    lean = (q - 0.5f) * -46f
                }
                "boat" -> {          // drifts; tapped, it sails out and back
                    val q = clamp01(own / 5f)
                    moveX = sin(t * 0.13f) * 9f + sin(q * 3.1416f) * 24f
                    moveY = sin(q * 6.2832f) * -3f
                    lean = sin(t * 1.3f) * 2.5f + sin(q * 6.2832f) * 6f
                }
                "buoy" -> lean = sin(t * 1.4f + 2f) * 3.5f + spring(own, 9f, 1.4f) * 16f
                "campfire" -> { stretch = 1f + sin(t * 11f) * sin(t * 7.3f + 1f) * 0.06f + bump(own, 0f, 0.12f, 0.5f, 1.4f) * 0.5f; lean = sin(t * 8.3f) * 1.6f }
                "sprout" -> { stretch = 1f + sin(t * 1.9f) * 0.03f; lean = spring(own, 16f, 3f) * 12f }
                "palm", "palm 2", "palm 3", "palm 4", "banana plant" -> lean = spring(own, 11f, 1.8f) * 9f          // a good shake
                "red flowers", "yellow flowers", "grass tuft", "grass tuft 2", "flower bush" -> lean = spring(own, 16f, 3f) * 12f
                "totem" -> turnRound = cos(smooth(own / 0.9f) * 6.2832f)                                             // spins round once
                "surfboard" -> lean = bump(own, 0f, 0.3f, 1.3f, 1.7f) * 78f                                          // falls over, gets up
                "hut", "lighthouse" -> { stretch = 1f + spring(own, 14f, 4f) * 0.07f; moveY = bump(own, 0f, 0.1f, 0.18f, 0.42f) * -5f }   // a hop
                "wave", "wave 2" -> { val surge = bump(own, 0f, 0.2f, 0.4f, 0.9f); moveY = surge * -5f; stretch = 1f + surge * 0.4f }
            }
            // how far up the level has brought it: unseen below its level, then rising from flat with a small overshoot over the last part
            val u = clamp01((level - (p.day - 1f) - RISE_FROM) / (1f - RISE_FROM))
            val lying = 1f - smooth(u) * (sin(u * 3.1416f) * 0.22f + 1f)
            val f = lying + press
            seen += step(u - 0.02f) * (1f - away)
            val standing = 1f - clamp01(f)
            val wind = (sin(t * 0.9f + p.hx * 0.012f) * 0.6f + sin(t * 1.7f + p.hx * 0.02f + i) * 0.4f) * (0.55f + sin(t * 0.23f - p.hx * 0.006f) * 0.45f)
            val quiver = spring(max(s, 0f), 15f, 4.5f) * (1f - near)
            flat += f + dive
            ox += moveX; oy += moveY; tall += stretch; wide += turnRound
            turn += (wind * p.sway + quiver * (p.sway * 2.5f + 0.6f) + lean) * standing
        }
        // the shadows go down in the order the cards were cut: each holds only what it adds to the earlier ones
        shown.indices.sortedBy { shown[it].order }.forEach { i ->
            val p = shown[i]
            val sh = p.shadow ?: return@forEach
            val sc = clamp(1f - flat[i], 0f, 1.15f)
            gate(seen[i]) { at(k(p.hx) + ox[i], k(p.hy), null, sc, sc) { image(sh, p.sx - p.hx, p.sy - p.hy, p.sw, p.sh) } }
        }
        shown.forEachIndexed { i, p ->
            val sy = cos(n7.fidgetwidgets.ink.min(flat[i], 1f) * ((1.5708f - a.pitch) * 0.93f) + a.pitch) / kotlin.math.cos(a.pitch)   // folding forward on the hinge, as the camera sees it from above: flat is almost edge-on
            val afloat = p.kind == "sea"
            val tx = (if (afloat) k(p.hx) + sin(t * 0.7f + i) * 1.2f else k(p.hx)) + ox[i]
            val ty = (if (afloat) k(p.hy) + sin(t * 1.1f + i * 2) * 0.7f else k(p.hy)) + oy[i]
            val claws = a.life["crab_b"]
            if (p.name == "crab" && claws != null) gate(seen[i]) {
                // tapped, it throws its claws up while it bolts
                val alarm = window(V(OWN + p.order), 0f, 2.2f)
                at(tx, ty, turn[i], wide[i], sy * tall[i]) {
                    gate(1f - alarm) { image(p.bmp, p.x - p.hx, p.y - p.hy, p.w, p.h) }
                    gate(alarm) { image(claws, -92.2f / 3f, -109.2f / 3f, claws.width / 2f, claws.height / 2f) }
                }
            } else gate(seen[i]) { at(tx, ty, turn[i], wide[i], sy * tall[i]) { image(p.bmp, p.x - p.hx, p.y - p.hy, p.w, p.h) } }
        }
        // butterflies over the flowers
        val flutter = step(sin(t * 15f))
        listOf(Triple("red flowers", 322f, "butterfly"), Triple("yellow flowers", 262f, "butterfly2"), Triple("flower bush", 166f, "butterfly")).forEachIndexed { j, (flower, _, kind) ->
            val f = shown.firstOrNull { it.name == flower } ?: return@forEachIndexed
            val open = a.life[kind + "_a"] ?: return@forEachIndexed
            val shut = a.life[kind + "_b"] ?: return@forEachIndexed
            val x = k(f.hx) + sin(t * 0.9f + j * 2f) * 13f + sin(t * 2.3f + j) * 4f
            val y = k(f.hy - f.h * 0.9f) + sin(t * 1.3f + j * 1.7f) * 6f - abs(sin(t * 3.1f + j)) * 3f
            val tilt = sin(t * 1.1f + j) * 14f
            gate(flutter * grown(f.day)) { card(open, x, y, tilt) }
            gate((1f - flutter) * grown(f.day)) { card(shut, x, y, tilt) }
        }
        // smoke climbs from the fire in puffs, growing, then gone
        shown.firstOrNull { it.name == "campfire" }?.let { fire ->
            gate(grown(fire.day)) { for (j in 0..2) {
                val b = a.life["smoke_${j + 1}"] ?: continue
                val ph = (t / 3.9f + j / 3f) % 1f
                val size = (ph * 0.9f + 0.35f) * (1f - smooth((ph - 0.8f) / 0.2f)) * smooth(ph / 0.08f)
                card(b, k(fire.hx + 5f) + ph * 16f + sin(ph * 9f + j) * 3f, k(fire.hy - 32f) - ph * 50f, sin(ph * 5f + j) * 8f, size)
            } }
        }
        // a fish leaps out of the sea now and then
        a.life["fish_a"]?.let { fish -> gate(grown(6)) {
            val ph = (t + 3f) % 13f
            val q = clamp01(ph / 0.9f)
            a.life["splash"]?.let { sp ->
                val pop = bump(ph, 0f, 0.1f, 0.2f, 0.4f) + bump(ph, 0.8f, 0.9f, 1.0f, 1.3f)
                card(sp, k(24f) + step(ph - 0.6f) * 14f, k(146f), null, pop, pop, sp.width / 4f, sp.height / 2f - 0.5f)
            }
            gate(window(ph, 0.02f, 0.9f)) { card(fish, k(17f) + q * 14f, k(144f) - sin(q * 3.1416f) * 22f, (q - 0.5f) * 110f, k(1f), k(1f), fish.width / 4f, fish.height / 2f - 0.5f) }
        } }
        // the lighthouse lamp: lit at night, and it flashes when the lighthouse is tapped
        shown.firstOrNull { it.name == "lighthouse" }?.let { tower ->
            val b = a.life["lamp_glow"] ?: return@let
            val glow = grown(tower.day) * V(NIGHT) * (sin(t * 1.3f) * 0.12f + 0.9f) + grown(tower.day) * bump(V(OWN + tower.order), 0f, 0.1f, 0.5f, 1.3f) * 1.4f
            card(b, k(404.7f), k(36.7f) + oy[shown.indexOf(tower)], null, glow)
        }
        // gulls cross high over the island
        gate(grown(2)) {
            val up1 = a.life["gull_a"]
            val down = a.life["gull_b"]
            if (up1 != null && down != null) gulls.forEachIndexed { j, g ->
                val flap = step(sin(t * 6.5f + j * 2f))
                val x = gullX(g)
                val y = k(g.third) + sin(t * 0.8f + j * 3f) * 6f
                gate(flap) { card(up1, x, y, sin(t * 0.8f + j * 3f) * 5f) }
                gate(1f - flap) { card(down, x, y, sin(t * 0.8f + j * 3f) * 5f) }
            }
        }
        // a cloud's shadow drifts across everything
        a.life["cloud_shadow"]?.let { b -> card(b, (t * 7f + 200f) % 1500f - 400f, k(120f) + sin(t * 0.05f) * 40f) }
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val pieces = art(context).pieces
        return build(context, profile, homeScreen, pieces)
    }

    /** Debug self-check (DocSim): the document and each card's middle, in drawing units. */
    internal fun testDoc(context: Context): ByteArray = build(context, n7.fidgetwidgets.engine.WidgetEngine.profile(), false, art(context).pieces)
    internal fun testCards(context: Context): List<FloatArray> = art(context).pieces.sortedBy { it.order }.map { floatArrayOf(it.x + it.w / 2f, it.y + it.h / 2f, it.order.toFloat()) }

    private fun build(context: Context, profile: Profile, homeScreen: Boolean, pieces: List<Piece>): ByteArray {
        val start = level(context)
        val fixed = Real.islandDay(context) > 0
        // a new document starts where the island stands, in whole cards (it used to start three cards lower, and every new
        // document made those cards spring up again: the owner saw bushes and palms "jump", 29.11.2026)
        val from = kotlin.math.round(start)
        // the minute tick: it tells time in the phone from a dark screen, and sends the island again when the phone wakes
        if (homeScreen && !fixed) InkWidgets.atNextMinute(context, IslandWidget::class.java, 1191)
        return InkDoc.build(profile, w, h, "Island", SLOTS, draw(context), 0xFF4FA9A8.toInt(), if (homeScreen) touchActionId() else null,
            update = {
                with(c) {
                    fun cl(lo: Float, hi: Float, x: androidx.compose.remote.creation.RFloat) = androidx.compose.remote.creation.clamp(lo, hi, x)
                    fun rfloor(x: androidx.compose.remote.creation.RFloat) = androidx.compose.remote.creation.floor(x)
                    fun d(x: androidx.compose.remote.creation.RFloat) = rf(x.toFloat())   // a value beside the memory (32 items at most)
                    val init = d(eq(v(InkDoc.WARM), 2f))      // a formula of its own: written out in place it made the level's formula too long (42 > 32) and the island fell back to its picture
                    // the minute of the day now; how many minutes passed since the last frame; and whether that frame was long ago (we are back)
                    val nowm = d(rfloor(rf(androidx.compose.remote.core.RemoteContext.FLOAT_TIME_IN_HR)) * 60f + rfloor(rf(androidx.compose.remote.core.RemoteContext.FLOAT_TIME_IN_MIN)) % 60f)
                    val gapm = d((nowm - v(LASTM) + 1440f) % 1440f * step(v(LASTM) + 0.5f))
                    val backnow = d(step((clock - v(InkDoc.CLK) + HOUR) % HOUR - 2f) * (init * -1f + 1f))   // a gap forward in time: the clock starting again from 0 every hour is not a return (it cost a card and a half every hour)
                    set(LASTM, nowm)
                    // away: a card for every three minutes; each return costs a card and a half
                    if (fixed) set(LEVEL, rf(start))
                    else {
                        // while the home screen is looked at, a card folds every minute (as with the honest count): the seconds since the last frame, unless this frame is a return
                        val looked = rf((cl(0f, 2f, (clock - v(InkDoc.CLK) + HOUR) % HOUR) * (backnow * -1f + 1f) * (1f / (60f * IslandRest.ON_MINUTES))).toFloat())
                        // back on the home screen after a while: that while the screen was on (in another app), since a dark screen
                        // wakes the app, which sends a new document with the cards grown; so the minutes away fold cards too
                        set(LEVEL, init * start + (init * -1f + 1f) * cl(0f, LAST_DAY.toFloat(), v(LEVEL) - d(backnow * gapm) * (1f / IslandRest.ON_MINUTES) - looked))
                    }
                    // what is shown follows the level in whole cards, a few a second: a card falls (or springs up) at once when its minute
                    // comes, instead of folding slowly, shaking, over the whole minute (the owner, 29.11.2026)
                    val dt = cl(0f, 0.05f, clock - v(InkDoc.CLK)) * PACE
                    val keep = d(init * -1f + 1f)
                    // gain 8, not 50: at 50 a frame's step (50 * dt * PACE > 2 at 60 fps) overshot the target and SHOWN swung round it
                    // for ever, so the card on the boundary kept folding and springing up (the owner: "the palm jumps", 30.11.2026)
                    val move = d(cl(-1f, 1f, (rfloor(v(LEVEL) + 0.5f) - v(SHOWN)) * 8f) * dt)
                    set(SHOWN, (keep * -1f + 1f) * from + keep * (v(SHOWN) + move))
                    val hit = d(v(T1))
                    // every stored moment moves back an hour when the clock starts again from 0
                    set(HIT_AT, v(HIT_AT) + hit * (clock + SHIFT - v(HIT_AT)) - wrap * HOUR)
                    set(GX, v(GX) + hit * (v(TAPX) - v(GX)))
                    set(GY, v(GY) + hit * (v(TAPY) - v(GY)))
                    set(UP_AT, v(UP_AT) + step(androidx.compose.remote.creation.abs(v(UP_AT)) * -1f + 0.5f) * (clock + SHIFT) - wrap * HOUR)   // set once, on the first frame the island is shown: the new cards rise by themselves
                    // the card under the tap: the top one where cards overlap (its order + 1; 0 for none), a few cards to a formula
                    val tops = pieces.chunked(6).map { part ->
                        var m: androidx.compose.remote.creation.RFloat = d(inBox(part[0].x + part[0].w / 2f, part[0].y + part[0].h / 2f, part[0].w * 0.46f, part[0].h * 0.46f) * (part[0].order + 1f))
                        for (q in part.drop(1)) m = androidx.compose.remote.creation.max(m, d(inBox(q.x + q.w / 2f, q.y + q.h / 2f, q.w * 0.46f, q.h * 0.46f) * (q.order + 1f)))
                        d(m)
                    }
                    var top = tops[0]
                    for (t in tops.drop(1)) top = androidx.compose.remote.creation.max(top, t)
                    val under = d(top)
                    // a tap on no card leaves the last one; the first frame starts with none (-1)
                    set(CARD, v(CARD) + d(hit * step(under - 0.5f)) * (under - 1f - v(CARD)) + init * (rf(-1f) - v(CARD)))
                }
            },
            values = {
                with(c) {
                    val released = androidx.compose.remote.creation.clamp(0f, 1f, (androidx.compose.remote.creation.abs(v(UP_AT)) - 0.5f) * 1000f)
                    val back = wrap * HOUR
                    arrayOf(clock, stored(clock - v(HIT_AT) + SHIFT + back), v(GX), v(GY), stored(released * (clock + SHIFT - v(UP_AT) + 0.3f + back) - 1f)) +
                        // since each card was last tapped: the last card's tap, the others long ago
                        Array(PIECES) { stored(clock - v(HIT_AT) + SHIFT + back + androidx.compose.remote.creation.clamp(0f, 1f, androidx.compose.remote.creation.abs(v(CARD) - it.toFloat()) * 2f) * 1000f) } +
                        arrayOf(secOfDay.let { sec -> stored(androidx.compose.remote.creation.clamp(0f, 1f, (sec - 68400f) * 1000f) + androidx.compose.remote.creation.clamp(0f, 1f, (sec * -1f + 25200f) * 1000f)) }, v(SHOWN))
                }
            }, cover = true, extra = intArrayOf(LEVEL))
    }

    private var hitAt = -100f
    private var hitX = 0f
    private var hitY = 0f

    /**
     * The honest count's heartbeat: a tick that comes only while the phone is awake (and at once when it wakes).
     * The island is sent again when the level has moved by a whole card since it was last sent.
     */
    fun tick(context: Context) {
        if (Real.islandDay(context) != 0) return
        InkWidgets.atNextMinute(context, IslandWidget::class.java, 1191)
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val gap = (now - p.getLong("tick", now)) / 60000f
        p.edit().putLong("tick", now).apply()
        val level = level(context)
        android.util.Log.i("Island", "tick: level %.2f, gap %.1f min, screen %s".format(level, gap, if (context.getSystemService(android.os.PowerManager::class.java)?.isInteractive == true) "on" else "off"))
        // the phone has just woken after a dark spell: the island grew meanwhile, and the document (which was not drawn) cannot know it
        // older phones show a picture: it is drawn again every minute, so the cards fold while the phone is used
        val live = n7.fidgetwidgets.engine.WidgetEngine.useRemoteCompose(context) && android.os.Build.VERSION.SDK_INT >= 36
        if (gap > AWAKE_GAP || !live) refresh(context)
    }
    private val tappedAt = FloatArray(PIECES) { -100f }

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float) = floatArrayOf(t, t - hitAt, hitX, hitY, 0f) + FloatArray(PIECES) { t - tappedAt[it] } + floatArrayOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY).let { if (it >= 19 || it < 7) 1f else 0f }) + floatArrayOf(level(context))
    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        val t = now()
        fun at(since: Float, x: Float, y: Float, grown: Float, own: Float = 100f) = floatArrayOf(t, since, x, y, 0f) + FloatArray(PIECES) { own } + floatArrayOf(1f, grown)
        return listOf("пусто 0" to at(100f, 0f, 0f, 0f), "уровень 6" to at(100f, 0f, 0f, 6f), "встаёт 6.5" to at(100f, 0f, 0f, 6.5f), "уровень 15" to at(100f, 0f, 0f, 15f), "весь 30" to at(100f, 0f, 0f, 30f),
            "нажали 0.15" to at(0.15f, 180f, 205f, 30f), "все свои 0.4" to at(100f, 0f, 0f, 30f, 0.4f), "все свои 0.9" to at(100f, 0f, 0f, 30f, 0.9f))
    }
    override fun moving(t: Float) = t - hitAt < 5.2f

    /** From the home screen: the app's own count (the minute tick) is the one that is kept, the document only follows it. */
    override fun tapWith(context: Context, x: Float, y: Float, extra: FloatArray) = tap(context, x, y)

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        hitAt = t; hitX = x; hitY = y
        for (p in art(context).pieces) if (kotlin.math.abs(x - (p.x + p.w / 2f)) < p.w * 0.46f && kotlin.math.abs(y - (p.y + p.h / 2f)) < p.h * 0.46f) tappedAt[p.order] = t
        // a firm click, then the cards' flutter: 10 ms at 110 (and smaller after it) was too faint to feel (the owner, 30.11.2026)
        if (Real.haptics(context, key)) InkWidgets.buzz(context, listOf(Triple(0f, 14L, 200), Triple(0.26f, 10L, 120), Triple(0.34f, 8L, 90), Triple(0.45f, 7L, 60)))
    }
}
