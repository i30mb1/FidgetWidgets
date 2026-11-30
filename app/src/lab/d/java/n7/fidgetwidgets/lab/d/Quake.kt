package n7.fidgetwidgets.lab.d

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.remote.creation.profile.Profile
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.InkDef
import n7.fidgetwidgets.ink.InkDoc
import n7.fidgetwidgets.ink.InkDoc.FIRST
import n7.fidgetwidgets.ink.InkDoc.SHIFT
import n7.fidgetwidgets.ink.InkDoc.T1
import n7.fidgetwidgets.ink.InkDoc.TAPX
import n7.fidgetwidgets.ink.InkDoc.TAPY
import n7.fidgetwidgets.ink.InkDoc.BACK
import n7.fidgetwidgets.ink.InkDoc.WARM
import n7.fidgetwidgets.ink.InkWidgets
import n7.fidgetwidgets.ink.V
import n7.fidgetwidgets.ink.X
import n7.fidgetwidgets.ink.bump
import n7.fidgetwidgets.ink.clamp01
import n7.fidgetwidgets.ink.cos
import n7.fidgetwidgets.ink.easeOut
import n7.fidgetwidgets.ink.k
import n7.fidgetwidgets.ink.minus
import n7.fidgetwidgets.ink.plus
import n7.fidgetwidgets.ink.pow
import n7.fidgetwidgets.ink.sin
import n7.fidgetwidgets.ink.smooth
import n7.fidgetwidgets.ink.step
import n7.fidgetwidgets.ink.times
import n7.fidgetwidgets.ink.window
import org.json.JSONObject
import kotlin.math.PI

/**
 * 10 «Пульс Земли», 4×2: a dot map of the world; every M2.5+ earthquake of the last day (USGS,
 * hourly) beats rings at its place, the stronger the wider (M5+ red). A tap near a quake shows
 * «M 5,4 · Чили · 3 ч назад» for a few seconds (picked in the document). Egg: five taps on the
 * user's own city: the map rolls into a globe that turns its side to the viewer and lights a beacon
 * over the city, then unrolls back.
 */
class QuakeWidget : FeedProvider(QuakeDef, QuakeFeed)

object QuakeFeed : Feed(QuakeDef, 9494) {
    private const val URL = "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/2.5_day.geojson"

    override fun fetch(context: Context): Boolean {
        val p = Store.prefs(context)
        if (System.currentTimeMillis() - p.getLong("qAt", 0L) < 50 * 60_000L) return false
        val text = Net.get(URL) ?: return false
        val list = QuakeDef.parse(text) ?: return false
        p.edit().putString("quakes", QuakeDef.pack(list)).putLong("qAt", System.currentTimeMillis()).apply()
        return true
    }

    override fun next(context: Context) = System.currentTimeMillis() + 60 * 60_000L
}

object QuakeDef : InkDef("lab_quake", 540f, 260f, QuakeWidget::class.java, 9432, 9499) {
    const val EGG_LEN = 4.8f
    private const val MAX = 24
    private const val MX = 14f
    private const val MW = 512f
    private const val LAT0 = 80f
    private const val LAT1 = -60f
    private const val MY = 34f
    private val MH = MW * (LAT0 - LAT1) / 360f
    private const val GCX = 270f
    private const val GCY = 136f

    /** The mock-up's hand-made land mask: for each 5° band (top edge from 80N down to 55S), land longitude ranges. */
    private val LAND = arrayOf(
        intArrayOf(-120, -65, -70, -15, 10, 25, 45, 65, 90, 110),
        intArrayOf(-125, -70, -60, -20, 55, 62, 70, 75, 82, 140, 140, 150),
        intArrayOf(-165, -140, -130, -80, -55, -22, 18, 32, 40, 180),
        intArrayOf(-165, -140, -140, -95, -78, -62, -52, -38, -24, -14, 10, 32, 32, 180),
        intArrayOf(-160, -135, -135, -93, -78, -60, -50, -42, 5, 30, 28, 140, 155, 165),
        intArrayOf(-132, -95, -90, -58, -8, -1, 8, 22, 22, 140, 156, 162),
        intArrayOf(-127, -57, -10, 2, -4, 140, 142, 144),
        intArrayOf(-124, -64, -2, 30, 40, 47, 53, 135, 141, 145),
        intArrayOf(-124, -71, -9, 3, 8, 18, 20, 28, 27, 50, 53, 122, 125, 130, 139, 142),
        intArrayOf(-121, -77, -9, -1, -6, 11, 27, 44, 46, 120, 126, 129, 132, 140),
        intArrayOf(-117, -81, -10, 33, 35, 50, 50, 122, 130, 133),
        intArrayOf(-114, -98, -82, -80, -15, 35, 35, 56, 57, 67, 68, 121),
        intArrayOf(-106, -97, -85, -74, -17, 37, 39, 59, 68, 90, 92, 110, 120, 121),
        intArrayOf(-104, -87, -17, 40, 42, 52, 73, 86, 95, 108, 120, 123),
        intArrayOf(-92, -83, -17, 44, 44, 51, 74, 80, 98, 109, 122, 126),
        intArrayOf(-83, -60, -13, 48, 77, 81, 98, 104, 122, 126),
        intArrayOf(-80, -50, -8, 42, 95, 104, 109, 118, 120, 125),
        intArrayOf(-80, -35, 9, 40, 100, 106, 110, 116, 120, 123, 132, 150),
        intArrayOf(-80, -35, 12, 40, 105, 115, 140, 150),
        intArrayOf(-77, -37, 13, 40, 44, 50, 130, 142),
        intArrayOf(-75, -39, 12, 37, 44, 50, 122, 146),
        intArrayOf(-70, -41, 14, 35, 43, 48, 114, 152),
        intArrayOf(-71, -48, 15, 32, 114, 153),
        intArrayOf(-72, -52, 18, 28, 115, 130, 137, 151),
        intArrayOf(-73, -57, 140, 150, 174, 178),
        intArrayOf(-73, -63, 145, 148, 170, 176),
        intArrayOf(-75, -66, 167, 171),
        intArrayOf(-74, -68),
    )

    private fun land(lat: Float, lon: Float): Boolean {
        val r = ((LAT0 - lat) / 5f).toInt()
        if (r !in LAND.indices) return false
        val b = LAND[r]
        for (i in b.indices step 2) if (lon >= b[i] && lon <= b[i + 1]) return true
        return false
    }

    private fun mapX(lon: Float) = MX + (lon + 180f) / 360f * MW
    private fun mapY(lat: Float) = MY + (LAT0 - lat) / (LAT0 - LAT1) * MH

    class Quake(val lat: Float, val lon: Float, val mag: Float, val place: String, val time: Long)

    // ---- the feed

    fun parse(text: String): List<Quake>? = try {
        val f = JSONObject(text).getJSONArray("features")
        val out = ArrayList<Quake>()
        for (i in 0 until f.length()) {
            val o = f.getJSONObject(i)
            val p = o.getJSONObject("properties")
            val c = o.getJSONObject("geometry").getJSONArray("coordinates")
            val m = p.optDouble("mag", Double.NaN)
            if (m.isNaN()) continue
            out += Quake(c.getDouble(1).toFloat(), c.getDouble(0).toFloat(), m.toFloat(), p.optString("place", ""), p.optLong("time", 0L))
        }
        out
    } catch (t: Throwable) { null }

    fun pack(list: List<Quake>): String = list.joinToString("\n") { "${it.lat}\t${it.lon}\t${it.mag}\t${it.time}\t${it.place.replace('\t', ' ').replace('\n', ' ')}" }

    fun quakes(context: Context): List<Quake>? {
        val s = Store.prefs(context).getString("quakes", null) ?: return null
        return s.lines().filter { it.isNotBlank() }.mapNotNull { l ->
            val p = l.split('\t')
            if (p.size < 5) null else Quake(p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[4], p[3].toLong())
        }
    }

    /** USGS place → a short Russian name: the common regions and countries are translated, the rest kept short. */
    private val NAMES = mapOf(
        "CA" to "Калифорния", "California" to "Калифорния", "Alaska" to "Аляска", "Hawaii" to "Гавайи", "Nevada" to "Невада",
        "Washington" to "Вашингтон", "Oregon" to "Орегон", "Utah" to "Юта", "Montana" to "Монтана", "Wyoming" to "Вайоминг",
        "Idaho" to "Айдахо", "Texas" to "Техас", "Oklahoma" to "Оклахома", "New Mexico" to "Нью-Мексико", "Puerto Rico" to "Пуэрто-Рико",
        "Indonesia" to "Индонезия", "Japan" to "Япония", "Japan region" to "Япония", "Chile" to "Чили", "Peru" to "Перу",
        "Mexico" to "Мексика", "New Zealand" to "Новая Зеландия", "Philippines" to "Филиппины", "Tonga" to "Тонга", "Fiji" to "Фиджи",
        "Vanuatu" to "Вануату", "Papua New Guinea" to "Папуа — Новая Гвинея", "Solomon Islands" to "Соломоновы о-ва",
        "Turkey" to "Турция", "Türkiye" to "Турция", "Greece" to "Греция", "Italy" to "Италия", "Iran" to "Иран", "China" to "Китай",
        "Taiwan" to "Тайвань", "Russia" to "Россия", "Kamchatka" to "Камчатка", "Tajikistan" to "Таджикистан", "Afghanistan" to "Афганистан",
        "Pakistan" to "Пакистан", "India" to "Индия", "Nepal" to "Непал", "Myanmar" to "Мьянма", "Kyrgyzstan" to "Киргизия",
        "Kazakhstan" to "Казахстан", "Argentina" to "Аргентина", "Bolivia" to "Боливия", "Ecuador" to "Эквадор", "Colombia" to "Колумбия",
        "Guatemala" to "Гватемала", "El Salvador" to "Сальвадор", "Nicaragua" to "Никарагуа", "Costa Rica" to "Коста-Рика",
        "Panama" to "Панама", "Honduras" to "Гондурас", "Dominican Republic" to "Доминикана", "Haiti" to "Гаити", "Cuba" to "Куба",
        "Canada" to "Канада", "Iceland" to "Исландия", "Norway" to "Норвегия", "Portugal" to "Португалия", "Spain" to "Испания",
        "Algeria" to "Алжир", "Morocco" to "Марокко", "Ethiopia" to "Эфиопия", "Kenya" to "Кения", "Australia" to "Австралия",
        "Samoa" to "Самоа", "American Samoa" to "Самоа", "Guam" to "Гуам", "Northern Mariana Islands" to "Марианские о-ва",
        "New Caledonia" to "Новая Каледония", "Mongolia" to "Монголия", "Georgia" to "Грузия", "Armenia" to "Армения", "Azerbaijan" to "Азербайджан",
        "Iraq" to "Ирак", "Syria" to "Сирия", "Venezuela" to "Венесуэла", "Vietnam" to "Вьетнам", "South Korea" to "Корея", "Romania" to "Румыния",
        "Albania" to "Албания", "Croatia" to "Хорватия", "Bosnia and Herzegovina" to "Босния", "Serbia" to "Сербия", "Cyprus" to "Кипр",
        "Mid-Atlantic Ridge" to "Срединно-Атлантический хребет", "central Mid-Atlantic Ridge" to "Срединно-Атлантический хребет",
        "northern Mid-Atlantic Ridge" to "Срединно-Атлантический хребет", "southern Mid-Atlantic Ridge" to "Срединно-Атлантический хребет",
        "Kermadec Islands" to "о-ва Кермадек", "Kuril Islands" to "Курилы", "Aleutian Islands" to "Алеуты", "Fiji region" to "Фиджи",
        "South Sandwich Islands" to "Юж. Сандвичевы о-ва", "Banda Sea" to "море Банда", "Molucca Sea" to "Молуккское море",
    )

    fun placeRu(usgs: String): String {
        val tail = usgs.substringAfterLast(", ").trim()
        NAMES[tail]?.let { return it }
        NAMES[usgs.trim()]?.let { return it }
        for ((en, ru) in NAMES) if (en.length > 3 && usgs.contains(en)) return ru
        val short = tail.removePrefix("near the coast of ").removePrefix("off the coast of ").removePrefix("south of ").removePrefix("north of ")
        return if (short.length > 22) short.take(21) + "…" else short
    }

    private fun ago(ms: Long, now: Long): String {
        val h = ((now - ms) / 3600_000L).toInt()
        return if (h < 1) "только что" else "$h ч назад"
    }

    private fun mag(m: Float) = String.format(java.util.Locale.US, "%.1f", m).replace('.', ',')

    // ---- the drawing

    private object E { const val T = 0; const val Q = 1; const val QT = 2; const val ET = 3; const val TX = 4; const val TY = 5; const val TT = 6; const val CH = 7; const val SIZE = 8 }
    private val t = V(E.T)
    private val qSel = V(E.Q)
    private val qt = V(E.QT)
    private val et = V(E.ET)
    private val ttx = V(E.TX)
    private val tty = V(E.TY)
    private val tt = V(E.TT)
    private val chain = V(E.CH)

    // memory: H0..H{MAX-1} one per quake (1 while the last touch is near it), then the picked one, the egg chain
    private const val H0 = FIRST
    private const val GROUPS = 4
    private const val G0 = FIRST + MAX
    private const val QS = G0 + GROUPS
    private const val QAT = QS + 1
    private const val HOMEHIT = QS + 2
    private const val AT = QS + 3
    private const val NEAR = QS + 4
    private const val CHAIN = QS + 5
    private const val EGG = QS + 6
    private const val TAPAT = QS + 7
    private const val START = QS + 8
    private const val SLOTS = MAX + GROUPS + 9

    val previewEgg = Preview()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }

    /** The quakes drawn: the strongest [MAX] of the day. */
    private fun shown(context: Context) = (quakes(context) ?: emptyList()).sortedByDescending { it.mag }.take(MAX)

    private fun draw(context: Context): Ink = Ink().apply {
        val all = quakes(context)
        val list = shown(context)
        val now = System.currentTimeMillis()
        val homeLat = Place.lat(context).toFloat()
        val homeLon = Place.lon(context).toFloat()
        val hx = mapX(homeLon); val hy = mapY(homeLat)

        val e = et
        val on = window(e, 0f, EGG_LEN)
        val roll = on * (smooth(e / 1.3f) - smooth((e - 3.7f) / 1.1f))

        // ---- the flat map (squeezes into the globe during the egg)
        at(k(GCX), k(GCY), null, 1f - roll * 0.92f, 1f - roll * 0.6f) { at(-GCX, -GCY) {
            var lat = LAT0 - 2.5f
            while (lat > LAT1) {
                var lon = -177.5f
                while (lon < 180f) {
                    if (land(lat, lon)) circle(mapX(lon), mapY(lat), 2.2f, Pal.FAINT) else circle(mapX(lon), mapY(lat), 1f, Pal.SEAT)
                    lon += 5f
                }
                lat -= 5f
            }
            // ---- the quakes: dotted rings that beat, stronger = wider and slower
            list.forEachIndexed { i, q ->
                val x = mapX(q.lon); val y = mapY(q.lat)
                val col = if (q.mag >= 5f) Pal.RED else Pal.FG
                val ageK = (1f - (now - q.time) / 3600_000f / 30f).coerceIn(0.35f, 1f)
                val rr = 5f + (q.mag - 2.5f) * 6.5f
                val per = 1.1f + q.mag * 0.42f
                val rings = if (q.mag >= 4.5f) 2 else 1
                for (ring in 0 until rings) {
                    val ph = (t * (1f / per) + ((i * 0.37f) % 1f + ring * 0.5f)) % 1f
                    val rad = ph * (2f - ph) * rr + 2f
                    val fade = (1f - ph) * (1f - ph) * ageK
                    val dot = fade * pow(rad, k(-1f)) * 1.1f
                    at(k(x), k(y), null, rad) {
                        for (d in 0 until 16) {
                            val th = d / 16f * 2f * PI.toFloat()
                            at(k(kotlin.math.cos(th)), k(kotlin.math.sin(th)), null, dot) { circle(0f, 0f, 1f, Pal.alpha(col, 0.85f)) }
                        }
                    }
                }
                circle(x, y, 2.1f, Pal.alpha(col, 0.6f + 0.4f * ageK))
            }
            // ---- you: a dim ring at your city, and quiet dots for the taps counted towards the egg
            ring(k(hx), k(hy), sin(t * 2f) * 0.6f + 4.5f, 1f, Pal.DIM)
            circle(hx, hy, 1.3f, Pal.DIM)
            for (n in 1..4) gate(step(chain - (n - 0.5f)) * (1f - on), hx - 10f + n * 4f, hy + 10f) { circle(hx - 10f + n * 4f, hy + 10f, 1f, Pal.DIM) }
            // the touch: a ring where the finger was
            val ta = clamp01(tt / 0.6f)
            ring(ttx, tty, (easeOut(ta) * 12f + 3f) * (1f - step(tt - 0.6f)), 1f, Pal.alpha(Pal.DIM, 0.7f))
        } }

        // ---- header
        only(1f - on) {
            if (all == null) words("нет данных · нужен интернет", 16f, 20f, 11f, Pal.DIM)
            else {
                val n = all.size
                words("сутки · $n " + plural(n, "толчок", "толчка", "толчков"), 16f, 20f, 11f, Pal.DIM)
                all.maxByOrNull { it.mag }?.let { words("макс M " + mag(it.mag), 524f, 20f, 11f, Pal.DIM, anchor = 1f) }
            }
        }

        // ---- the label of the quake tapped (the document picked it)
        list.forEachIndexed { i, q ->
            pick(qSel, i + 1) {
                gate(bump(qt, 0f, 0.15f, 2.6f, 3f) * (1f - on), mapX(q.lon), mapY(q.lat)) {
                    val txt = "M " + mag(q.mag) + " · " + placeRu(q.place) + " · " + ago(q.time, now)
                    val wd = paint.measureText(txt) + 20f
                    val x0 = (mapX(q.lon) - wd / 2f).coerceIn(14f, 526f - wd)
                    val y0 = if (mapY(q.lat) > 130f) mapY(q.lat) - 40f else mapY(q.lat) + 14f
                    box(x0, y0, wd, 24f, 8f, Pal.LINE)
                    box(x0 + 1f, y0 + 1f, wd - 2f, 22f, 7f, Pal.SEAT)
                    words(txt, x0 + 10f, y0 + 12f, 12f, if (q.mag >= 5f) Pal.RED else Pal.FG)
                }
            }
        }

        // ---- the egg: the globe
        globe(e, on, roll, homeLat, homeLon)
    }

    private fun Ink.globe(e: X, on: X, roll: X, homeLat: Float, homeLon: Float) {
        val tilt = (homeLat.coerceIn(-60f, 60f) * 0.75f) * (PI.toFloat() / 180f)
        val ct = kotlin.math.cos(tilt); val stl = kotlin.math.sin(tilt); val tt = kotlin.math.tan(tilt)
        val lon0 = (smooth((e - 0.3f) / 1.9f) * (homeLon + 150f) - 150f) * (PI.toFloat() / 180f)
        val c0 = cos(lon0); val s0 = sin(lon0)
        val r = bump(e, 2.0f, 2.8f, 3.4f, 3.8f) * 0.12f * 98f + 98f
        gate(clamp01(roll * 1.4f - 0.05f), GCX, GCY) {
            circle(GCX + 7f, GCY + 9f, 98f, 0x99000000.toInt())
            circle(GCX, GCY, 98f, Pal.OPEN)
            ring(k(GCX), k(GCY), k(98f), 1f, Pal.LINE)
            at(k(GCX), k(GCY), null, r * (1f / 98f)) {
                // one group per meridian: x = R·cos(lat)·sin(lon−lon0), y = −R(sin(lat)·cos(tilt) − cos(lat)·sin(tilt)·cos(lon−lon0)),
                // as a scale and a skew of the dots' fixed (cos lat, sin lat); a dot shows on the near side only
                var lon = -175f
                while (lon < 180f) {
                    val lr = lon * PI.toFloat() / 180f
                    val sl = kotlin.math.sin(lr); val cl = kotlin.math.cos(lr)
                    val sv = c0 * sl - s0 * cl
                    val cv = c0 * cl + s0 * sl
                    val dots = ArrayList<Float>()
                    var lat = 75f
                    while (lat > -60f) { if (land(lat, lon)) dots += lat; lat -= 10f }
                    if (dots.isNotEmpty()) at(k(0f), k(0f), null, sv * 98f, k(-98f * ct)) {
                        skew(cv * (-tt))
                        for (la in dots) {
                            val a = la * PI.toFloat() / 180f
                            val px = kotlin.math.cos(a); val py = kotlin.math.sin(a)
                            gate(step(cv + kotlin.math.tan(a) * tt), px, py) { circle(px, py, 2.4f / 98f, 0xFF565A62.toInt()) }
                        }
                    }
                    lon += 10f
                }
                // the beacon over your city
                val ha = homeLat * PI.toFloat() / 180f
                val hl = homeLon * PI.toFloat() / 180f
                val hs = c0 * kotlin.math.sin(hl) - s0 * kotlin.math.cos(hl)
                val hc = c0 * kotlin.math.cos(hl) + s0 * kotlin.math.sin(hl)
                val bx = hs * (98f * kotlin.math.cos(ha))
                val by = hc * (98f * kotlin.math.cos(ha) * stl) - 98f * kotlin.math.sin(ha) * ct
                val beacon = clamp01((e - 2.1f) / 0.25f) * (1f - clamp01((e - 3.4f) / 0.4f)) * on
                val up = easeOut(beacon) * -120f
                only(step(beacon - 0.02f)) { for (bl in 0 until 5) line(bx, by, bx, by + up, 1f + bl * 2.2f, Pal.alpha(Pal.FG, (0.5f - bl * 0.09f))) }
                val rp = ((e - 2.1f) / 0.9f) % 1f
                at(bx, by, null, k(1f), k(0.4f)) { ring(k(0f), k(0f), (easeOut(rp) * 26f + 4f) * beacon, 1.5f, Pal.alpha(Pal.RED, 0.8f)) }
                circle(bx, by, beacon * 3.2f, 0xFFFFFFFF.toInt())
            }
            circle(GCX - 34f, GCY - 39f, 44f, 0x0FF1EFE9)
            circle(GCX - 47f, GCY - 54f, 2.6f, Ink.GLINT)
        }
        only(window(e, 2.1f, 2.25f)) { box(0f, 0f, 540f, 260f, 0f, Pal.alpha(Pal.FG, 0.18f)) }
        only(window(e, 2.25f, 2.45f)) { box(0f, 0f, 540f, 260f, 0f, Pal.alpha(Pal.FG, 0.08f)) }
    }

    override fun document(context: Context, profile: Profile, homeScreen: Boolean): ByteArray {
        val pe = !homeScreen && previewEgg.take()
        val list = shown(context)
        val hx = mapX(Place.lon(context).toFloat()); val hy = mapY(Place.lat(context).toFloat())
        return InkDoc.build(
            profile, w, h, "Пульс Земли", SLOTS, draw(context), Pal.CARD, if (homeScreen) touchActionId() else null,
            update = {
                val mem = this
                set(START, c.run { v(START) + (mem.step(v(WARM) - 0.5f) * -1f + 1f) * (clock - v(START)) - v(BACK) })
                // which quake the last touch is near: one slot each, then the largest index of each group of six
                for (i in 0 until MAX) {
                    if (i < list.size) set(H0 + i, mem.inBox(mapX(list[i].lon), mapY(list[i].lat), 16f, 16f) * (1f - step0(i, list, hx, hy)))
                    else set(H0 + i, c.rf(0f))
                }
                for (g in 0 until GROUPS) set(G0 + g, c.run {
                    var m = v(H0 + g * 6) * (g * 6 + 1f)
                    for (i in g * 6 + 1 until g * 6 + 6) m = androidx.compose.remote.creation.max(m, v(H0 + i) * (i + 1f))
                    m
                })
                set(QS, c.run { androidx.compose.remote.creation.max(androidx.compose.remote.creation.max(v(G0), v(G0 + 1)), androidx.compose.remote.creation.max(v(G0 + 2), v(G0 + 3))) })
                set(QAT, c.run { v(QAT) + v(T1) * (clock + SHIFT - v(QAT)) - v(BACK) })
                set(TAPAT, c.run { v(TAPAT) + v(T1) * (clock + SHIFT - v(TAPAT)) - v(BACK) })
                set(HOMEHIT, c.run { v(T1) * mem.inBox(hx, hy, 14f, 14f) })
                eggChain(HOMEHIT, AT, NEAR, CHAIN, EGG, 5, 1.5f, EGG_LEN)
            },
            values = {
                with(c) {
                    val egg = if (pe) clock - v(START) - 0.5f else clock - v(EGG) + SHIFT
                    arrayOf(clock, v(QS), stored(clock - v(QAT) + SHIFT), stored(egg), v(InkDoc.TAPX), v(InkDoc.TAPY), stored(clock - v(TAPAT) + SHIFT), v(CHAIN))
                }
            },
        )
    }

    /** A quake right on your city does not take the tap: that one counts towards the egg. */
    private fun step0(i: Int, list: List<Quake>, hx: Float, hy: Float): Float =
        if (kotlin.math.hypot(mapX(list[i].lon) - hx, mapY(list[i].lat) - hy) < 10f) 1f else 0f

    // ---- the app's side: older phones and the click

    @Volatile private var sel = 0
    @Volatile private var selAt = -100f
    @Volatile private var tapAt = -100f
    @Volatile private var tapX = 0f
    @Volatile private var tapY = 0f
    private val homeChain = InkDoc.TapChain(5, 1.5f, EGG_LEN)
    private var homeTaps = 0

    override fun ink(context: Context) = draw(context)
    override fun env(context: Context, t: Float) = FloatArray(E.SIZE).also {
        it[E.T] = t; it[E.Q] = sel.toFloat(); it[E.QT] = if (still) 100f else t - selAt; it[E.ET] = if (still) 100f else t - homeChain.eggAt
        it[E.TX] = tapX; it[E.TY] = tapY; it[E.TT] = if (still) 100f else t - tapAt; it[E.CH] = homeTaps.toFloat()
    }
    override fun moving(t: Float) = t - selAt < 3.2f || t - tapAt < 0.8f || homeChain.playing(t)

    override fun tap(context: Context, x: Float, y: Float) {
        val t = now()
        tapAt = t; tapX = x; tapY = y
        val hx = mapX(Place.lon(context).toFloat()); val hy = mapY(Place.lat(context).toFloat())
        if (kotlin.math.abs(x - hx) < 14f && kotlin.math.abs(y - hy) < 14f) {
            homeTaps = if (t - homeChain.eggAt > 0 && homeTaps < 5) homeTaps + 1 else 1
            if (homeChain.hit(t)) {
                homeTaps = 0
                InkWidgets.buzz(context, listOf(Triple(0f, 12L, 140), Triple(2.1f, 45L, 255), Triple(2.2f, 25L, 120)))
                return
            }
        } else homeTaps = 0
        val list = shown(context)
        var best = 0
        list.forEachIndexed { i, q -> if (kotlin.math.abs(mapX(q.lon) - x) < 16f && kotlin.math.abs(mapY(q.lat) - y) < 16f) best = i + 1 }
        if (best > 0) { sel = best; selAt = t }
        InkWidgets.click(context, if (best > 0) 170 else 110)
    }

    override fun samples(context: Context): List<Pair<String, FloatArray>> {
        fun e(q: Float = 0f, qt: Float = 100f, et: Float = 100f) = FloatArray(E.SIZE).also { it[E.T] = 10f; it[E.Q] = q; it[E.QT] = qt; it[E.ET] = et; it[E.TT] = 100f }
        val out = arrayListOf("карта" to e(), "подпись" to e(1f, 1f))
        for (x in listOf(0.6f, 1.3f, 2.2f, 2.9f, 3.9f, 4.5f)) out += "яйцо $x" to e(et = x)
        return out
    }
}
