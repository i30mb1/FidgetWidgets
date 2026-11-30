package n7.fidgetwidgets.lab.d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A compact port of the standard near-Earth SGP4 (Vallado's sgp4unit, WGS-72, no deep-space terms:
 * the ISS goes round in 92 minutes), plus what a pass needs: the observer's sky, the Sun, Earth's shadow.
 */
class Sgp4(line1: String, line2: String) {
    val epochMs: Long
    private val bstar: Double
    private val inclo: Double
    private val nodeo: Double
    private val ecco: Double
    private val argpo: Double
    private val mo: Double
    private val noKozai: Double

    // initialised terms
    private var isimp = 0
    private var no = 0.0; private var con41 = 0.0; private var x1mth2 = 0.0; private var x7thm1 = 0.0
    private var cc1 = 0.0; private var cc4 = 0.0; private var cc5 = 0.0; private var d2 = 0.0; private var d3 = 0.0; private var d4 = 0.0
    private var delmo = 0.0; private var eta = 0.0; private var argpdot = 0.0; private var omgcof = 0.0; private var sinmao = 0.0
    private var t2cof = 0.0; private var t3cof = 0.0; private var t4cof = 0.0; private var t5cof = 0.0
    private var xlcof = 0.0; private var aycof = 0.0; private var xmcof = 0.0; private var mdot = 0.0; private var nodedot = 0.0; private var nodecf = 0.0

    init {
        val yy = line1.substring(18, 20).trim().toInt()
        val day = line1.substring(20, 32).trim().toDouble()
        val year = if (yy < 57) 2000 + yy else 1900 + yy
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(year, 0, 1, 0, 0, 0) }
        epochMs = cal.timeInMillis + ((day - 1.0) * 86400000.0).toLong()
        bstar = expo(line1.substring(53, 61))
        inclo = line2.substring(8, 16).trim().toDouble() * DEG
        nodeo = line2.substring(17, 25).trim().toDouble() * DEG
        ecco = ("0." + line2.substring(26, 33).trim()).toDouble()
        argpo = line2.substring(34, 42).trim().toDouble() * DEG
        mo = line2.substring(43, 51).trim().toDouble() * DEG
        noKozai = line2.substring(52, 63).trim().toDouble() * 2.0 * PI / 1440.0
        init()
    }

    /** "ddddd-d" with an implied point: " 93977-4" = 0.93977e-4. */
    private fun expo(s: String): Double {
        val t = s.trim()
        if (t.isEmpty()) return 0.0
        val sign = if (t.startsWith("-")) -1.0 else 1.0
        val body = t.trimStart('-', '+')
        val k = body.indexOfAny(charArrayOf('-', '+'), 1)
        if (k < 0) return sign * ("0.$body").toDouble()
        return sign * ("0." + body.substring(0, k)).toDouble() * 10.0.pow(body.substring(k).toInt())
    }

    private fun init() {
        val ss = 78.0 / RE + 1.0
        val qzms2t = ((120.0 - 78.0) / RE).pow(4)
        val x2o3 = 2.0 / 3.0
        val eccsq = ecco * ecco
        val omeosq = 1.0 - eccsq
        val rteosq = sqrt(omeosq)
        val cosio = cos(inclo)
        val cosio2 = cosio * cosio
        val ak = (XKE / noKozai).pow(x2o3)
        val d1 = 0.75 * J2 * (3.0 * cosio2 - 1.0) / (rteosq * omeosq)
        var del = d1 / (ak * ak)
        val adel = ak * (1.0 - del * del - del * (1.0 / 3.0 + 134.0 * del * del / 81.0))
        del = d1 / (adel * adel)
        no = noKozai / (1.0 + del)
        val ao = (XKE / no).pow(x2o3)
        val sinio = sin(inclo)
        val po = ao * omeosq
        val con42 = 1.0 - 5.0 * cosio2
        con41 = -con42 - cosio2 - cosio2
        val posq = po * po
        val rp = ao * (1.0 - ecco)
        isimp = if (rp < 220.0 / RE + 1.0) 1 else 0
        var sfour = ss
        var qzms24 = qzms2t
        val perige = (rp - 1.0) * RE
        if (perige < 156.0) {
            sfour = perige - 78.0
            if (perige < 98.0) sfour = 20.0
            qzms24 = ((120.0 - sfour) / RE).pow(4)
            sfour = sfour / RE + 1.0
        }
        val pinvsq = 1.0 / posq
        val tsi = 1.0 / (ao - sfour)
        eta = ao * ecco * tsi
        val etasq = eta * eta
        val eeta = ecco * eta
        val psisq = abs(1.0 - etasq)
        val coef = qzms24 * tsi.pow(4)
        val coef1 = coef / psisq.pow(3.5)
        val cc2 = coef1 * no * (ao * (1.0 + 1.5 * etasq + eeta * (4.0 + etasq)) + 0.375 * J2 * tsi / psisq * con41 * (8.0 + 3.0 * etasq * (8.0 + etasq)))
        cc1 = bstar * cc2
        val cc3 = if (ecco > 1.0e-4) -2.0 * coef * tsi * J3OJ2 * no * sinio / ecco else 0.0
        x1mth2 = 1.0 - cosio2
        cc4 = 2.0 * no * coef1 * ao * omeosq * (eta * (2.0 + 0.5 * etasq) + ecco * (0.5 + 2.0 * etasq) -
            J2 * tsi / (ao * psisq) * (-3.0 * con41 * (1.0 - 2.0 * eeta + etasq * (1.5 - 0.5 * eeta)) + 0.75 * x1mth2 * (2.0 * etasq - eeta * (1.0 + etasq)) * cos(2.0 * argpo)))
        cc5 = 2.0 * coef1 * ao * omeosq * (1.0 + 2.75 * (etasq + eeta) + eeta * etasq)
        val cosio4 = cosio2 * cosio2
        val temp1 = 1.5 * J2 * pinvsq * no
        val temp2 = 0.5 * temp1 * J2 * pinvsq
        val temp3 = -0.46875 * J4 * pinvsq * pinvsq * no
        mdot = no + 0.5 * temp1 * rteosq * con41 + 0.0625 * temp2 * rteosq * (13.0 - 78.0 * cosio2 + 137.0 * cosio4)
        argpdot = -0.5 * temp1 * con42 + 0.0625 * temp2 * (7.0 - 114.0 * cosio2 + 395.0 * cosio4) + temp3 * (3.0 - 36.0 * cosio2 + 49.0 * cosio4)
        val xhdot1 = -temp1 * cosio
        nodedot = xhdot1 + (0.5 * temp2 * (4.0 - 19.0 * cosio2) + 2.0 * temp3 * (3.0 - 7.0 * cosio2)) * cosio
        omgcof = bstar * cc3 * cos(argpo)
        xmcof = if (ecco > 1.0e-4) -x2o3 * coef * bstar / eeta else 0.0
        nodecf = 3.5 * omeosq * xhdot1 * cc1
        t2cof = 1.5 * cc1
        xlcof = if (abs(cosio + 1.0) > 1.5e-12) -0.25 * J3OJ2 * sinio * (3.0 + 5.0 * cosio) / (1.0 + cosio) else -0.25 * J3OJ2 * sinio * (3.0 + 5.0 * cosio) / 1.5e-12
        aycof = -0.5 * J3OJ2 * sinio
        delmo = (1.0 + eta * cos(mo)).pow(3)
        sinmao = sin(mo)
        x7thm1 = 7.0 * cosio2 - 1.0
        if (isimp != 1) {
            val cc1sq = cc1 * cc1
            d2 = 4.0 * ao * tsi * cc1sq
            val temp = d2 * tsi * cc1 / 3.0
            d3 = (17.0 * ao + sfour) * temp
            d4 = 0.5 * temp * ao * tsi * (221.0 * ao + 31.0 * sfour) * cc1
            t3cof = d2 + 2.0 * cc1sq
            t4cof = 0.25 * (3.0 * d3 + cc1 * (12.0 * d2 + 10.0 * cc1sq))
            t5cof = 0.2 * (3.0 * d4 + 12.0 * cc1 * d3 + 6.0 * d2 * d2 + 15.0 * cc1sq * (2.0 * d2 + cc1sq))
        }
    }

    /** Position in km (TEME) [minutes] after the epoch, or null if the orbit has decayed. */
    fun position(tsince: Double): DoubleArray? {
        val t = tsince
        val xmdf = mo + mdot * t
        val argpdf = argpo + argpdot * t
        val nodedf = nodeo + nodedot * t
        var argpm = argpdf
        var mm = xmdf
        val t2 = t * t
        var nodem = nodedf + nodecf * t2
        var tempa = 1.0 - cc1 * t
        var tempe = bstar * cc4 * t
        var templ = t2cof * t2
        if (isimp != 1) {
            val delomg = omgcof * t
            val delm = xmcof * ((1.0 + eta * cos(xmdf)).pow(3) - delmo)
            val temp = delomg + delm
            mm = xmdf + temp
            argpm = argpdf - temp
            val t3 = t2 * t
            val t4 = t3 * t
            tempa = tempa - d2 * t2 - d3 * t3 - d4 * t4
            tempe += bstar * cc5 * (sin(mm) - sinmao)
            templ += t3cof * t3 + t4 * (t4cof + t * t5cof)
        }
        val am = (XKE / no).pow(2.0 / 3.0) * tempa * tempa
        var em = ecco - tempe
        if (em >= 1.0 || em < -0.001 || am < 0.95) return null
        if (em < 1.0e-6) em = 1.0e-6
        mm += no * templ
        var xlm = mm + argpm + nodem
        nodem = rem2pi(nodem)
        argpm = rem2pi(argpm)
        xlm = rem2pi(xlm)
        mm = rem2pi(xlm - argpm - nodem)
        val sinim = sin(inclo)
        val cosim = cos(inclo)
        // long period periodics
        val axnl = em * cos(argpm)
        var temp = 1.0 / (am * (1.0 - em * em))
        val aynl = em * sin(argpm) + temp * aycof
        val xl = mm + argpm + nodem + temp * xlcof * axnl
        // Kepler's equation
        val u = rem2pi(xl - nodem)
        var eo1 = u
        var tem5 = 9999.9
        var ktr = 1
        var sineo1 = 0.0
        var coseo1 = 0.0
        while (abs(tem5) >= 1.0e-12 && ktr <= 10) {
            sineo1 = sin(eo1)
            coseo1 = cos(eo1)
            tem5 = 1.0 - coseo1 * axnl - sineo1 * aynl
            tem5 = (u - aynl * coseo1 + axnl * sineo1 - eo1) / tem5
            if (abs(tem5) >= 0.95) tem5 = if (tem5 > 0.0) 0.95 else -0.95
            eo1 += tem5
            ktr++
        }
        // short period periodics
        val ecose = axnl * coseo1 + aynl * sineo1
        val esine = axnl * sineo1 - aynl * coseo1
        val el2 = axnl * axnl + aynl * aynl
        val pl = am * (1.0 - el2)
        if (pl < 0.0) return null
        val rl = am * (1.0 - ecose)
        val betal = sqrt(1.0 - el2)
        temp = esine / (1.0 + betal)
        val sinu = am / rl * (sineo1 - aynl - axnl * temp)
        val cosu = am / rl * (coseo1 - axnl + aynl * temp)
        var su = atan2(sinu, cosu)
        val sin2u = (cosu + cosu) * sinu
        val cos2u = 1.0 - 2.0 * sinu * sinu
        temp = 1.0 / pl
        val temp1 = 0.5 * J2 * temp
        val temp2 = temp1 * temp
        val mrt = rl * (1.0 - 1.5 * temp2 * betal * con41) + 0.5 * temp1 * x1mth2 * cos2u
        su -= 0.25 * temp2 * x7thm1 * sin2u
        val xnode = nodem + 1.5 * temp2 * cosim * sin2u
        val xinc = inclo + 1.5 * temp2 * cosim * sinim * cos2u
        if (mrt < 1.0) return null
        val sinsu = sin(su); val cossu = cos(su)
        val snod = sin(xnode); val cnod = cos(xnode)
        val sini = sin(xinc); val cosi = cos(xinc)
        val xmx = -snod * cosi
        val xmy = cnod * cosi
        val ux = xmx * sinsu + cnod * cossu
        val uy = xmy * sinsu + snod * cossu
        val uz = sini * sinsu
        return doubleArrayOf(mrt * ux * RE, mrt * uy * RE, mrt * uz * RE)
    }

    fun positionAt(ms: Long): DoubleArray? = position((ms - epochMs) / 60000.0)

    companion object {
        const val DEG = PI / 180.0
        const val RE = 6378.135          // WGS-72
        private const val MU = 398600.8
        private val XKE = 60.0 / sqrt(RE * RE * RE / MU)
        private const val J2 = 0.001082616
        private const val J3 = -0.00000253881
        private const val J4 = -0.00000165597
        private const val J3OJ2 = J3 / J2

        private fun rem2pi(x: Double): Double { val r = x % (2 * PI); return if (r < 0) r + 2 * PI else r }

        fun jd(ms: Long) = ms / 86400000.0 + 2440587.5

        /** Greenwich mean sidereal time, radians. */
        fun gmst(ms: Long): Double {
            val tut1 = (jd(ms) - 2451545.0) / 36525.0
            var g = -6.2e-6 * tut1 * tut1 * tut1 + 0.093104 * tut1 * tut1 + (876600.0 * 3600 + 8640184.812866) * tut1 + 67310.54841
            g = (g * DEG / 240.0) % (2 * PI)
            return if (g < 0) g + 2 * PI else g
        }

        /** The Sun's direction, unit vector, in the same (inertial) frame as [position]. */
        fun sun(ms: Long): DoubleArray {
            val n = jd(ms) - 2451545.0
            val l = (280.460 + 0.9856474 * n) * DEG
            val g = (357.528 + 0.9856003 * n) * DEG
            val lam = l + (1.915 * sin(g) + 0.020 * sin(2 * g)) * DEG
            val eps = (23.439 - 0.0000004 * n) * DEG
            return doubleArrayOf(cos(lam), cos(eps) * sin(lam), sin(eps) * sin(lam))
        }

        /** Inertial → Earth-fixed at [ms]. */
        fun toEcef(r: DoubleArray, ms: Long): DoubleArray {
            val g = gmst(ms)
            val c = cos(g); val s = sin(g)
            return doubleArrayOf(c * r[0] + s * r[1], -s * r[0] + c * r[1], r[2])
        }

        /** True if the point [r] (km, inertial) is in Earth's shadow (cylindrical model). */
        fun shadow(r: DoubleArray, sun: DoubleArray): Boolean {
            val p = r[0] * sun[0] + r[1] * sun[1] + r[2] * sun[2]
            if (p > 0) return false
            val x = r[0] - p * sun[0]; val y = r[1] - p * sun[1]; val z = r[2] - p * sun[2]
            return sqrt(x * x + y * y + z * z) < 6371.0
        }
    }
}

/** The observer on the ground: azimuth/elevation of anything, in degrees. */
class Observer(latDeg: Double, lonDeg: Double) {
    private val lat = latDeg * Sgp4.DEG
    private val lon = lonDeg * Sgp4.DEG
    private val pos: DoubleArray
    private val sl = sin(lat); private val cl = cos(lat); private val so = sin(lon); private val co = cos(lon)

    init {
        val a = 6378.137
        val f = 1 / 298.257223563
        val e2 = f * (2 - f)
        val n = a / sqrt(1 - e2 * sl * sl)
        pos = doubleArrayOf(n * cl * co, n * cl * so, n * (1 - e2) * sl)
    }

    /** (azimuth from north clockwise, elevation) of an Earth-fixed point. */
    fun look(ecef: DoubleArray): DoubleArray {
        val dx = ecef[0] - pos[0]; val dy = ecef[1] - pos[1]; val dz = ecef[2] - pos[2]
        val s = sl * co * dx + sl * so * dy - cl * dz
        val e = -so * dx + co * dy
        val z = cl * co * dx + cl * so * dy + sl * dz
        val range = sqrt(dx * dx + dy * dy + dz * dz)
        var az = atan2(e, -s) / Sgp4.DEG
        if (az < 0) az += 360.0
        return doubleArrayOf(az, asin(z / range) / Sgp4.DEG)
    }

    /** Elevation of a direction (unit vector, Earth-fixed), degrees: the Sun. */
    fun elevationOf(dir: DoubleArray): Double = asin((cl * co * dir[0] + cl * so * dir[1] + sl * dir[2]).coerceIn(-1.0, 1.0)) / Sgp4.DEG
}

/** One pass above 10°: the whole arc sampled, and the part that can be seen. */
class Pass(
    val rise: Long, val set: Long,
    /** Sampled evenly from rise to set: time, azimuth, elevation, sunlit, visible. */
    val t: LongArray, val az: DoubleArray, val el: DoubleArray, val lit: BooleanArray, val vis: BooleanArray,
) {
    val visible: Boolean get() = vis.any { it }
    val visFrom: Long get() = t[vis.indexOfFirst { it }.coerceAtLeast(0)]
    val visTo: Long get() = t[vis.indexOfLast { it }.coerceAtLeast(0)]
    /** Highest point of the visible part. */
    val peak: Int get() = vis.indices.filter { vis[it] }.maxByOrNull { el[it] } ?: el.indices.maxByOrNull { el[it] }!!
    val maxEl: Int get() = Math.round(el[peak]).toInt()
    val azFrom: Double get() = az[vis.indexOfFirst { it }.coerceAtLeast(0)]
    val azTo: Double get() = az[vis.indexOfLast { it }.coerceAtLeast(0)]
    /** Why the invisible part is not seen: true = Earth's shadow, false = a light sky. */
    val darkIsShadow: Boolean get() = lit.indices.any { !lit[it] }

    companion object {
        const val SAMPLES = 49
        const val MIN_EL = 10.0

        /** Every pass above 10° over [days] from [from], with what of it is visible. */
        fun find(sat: Sgp4, lat: Double, lon: Double, from: Long, days: Int = 3): List<Pass> {
            val obs = Observer(lat, lon)
            fun el(ms: Long): Double = sat.positionAt(ms)?.let { obs.look(Sgp4.toEcef(it, ms))[1] } ?: -90.0
            val out = ArrayList<Pass>()
            val step = 30_000L
            val end = from + days * 86400_000L
            var tm = from - 15 * 60_000L
            var prev = el(tm)
            var riseAt = -1L
            while (tm < end) {
                val next = tm + step
                val e = el(next)
                if (prev < MIN_EL && e >= MIN_EL) riseAt = edge(tm, next, ::el)
                if (prev >= MIN_EL && e < MIN_EL && riseAt > 0) {
                    val setAt = edge(tm, next, ::el)
                    if (setAt - riseAt > 20_000L) out += sample(sat, obs, riseAt, setAt)
                    riseAt = -1L
                }
                prev = e; tm = next
            }
            return out
        }

        /** Where the elevation crosses 10° between [a] and [b], to the second. */
        private fun edge(a0: Long, b0: Long, el: (Long) -> Double): Long {
            var a = a0; var b = b0
            val up = el(a) < MIN_EL
            while (b - a > 1000L) {
                val m = (a + b) / 2
                if ((el(m) < MIN_EL) == up) a = m else b = m
            }
            return (a + b) / 2
        }

        private fun sample(sat: Sgp4, obs: Observer, rise: Long, set: Long): Pass {
            val n = SAMPLES
            val t = LongArray(n); val az = DoubleArray(n); val el = DoubleArray(n); val lit = BooleanArray(n); val vis = BooleanArray(n)
            for (i in 0 until n) {
                val ms = rise + (set - rise) * i / (n - 1)
                val r = sat.positionAt(ms) ?: DoubleArray(3)
                val sun = Sgp4.sun(ms)
                val look = obs.look(Sgp4.toEcef(r, ms))
                t[i] = ms; az[i] = look[0]; el[i] = look[1]
                lit[i] = !Sgp4.shadow(r, sun)
                val sunEl = obs.elevationOf(Sgp4.toEcef(sun, ms))
                vis[i] = lit[i] && sunEl < -6.0 && look[1] > MIN_EL - 0.5
            }
            return Pass(rise, set, t, az, el, lit, vis)
        }

        /** Where the station is over the ground, (lat, lon) degrees. */
        fun subPoint(sat: Sgp4, ms: Long): DoubleArray? {
            val r = sat.positionAt(ms) ?: return null
            val e = Sgp4.toEcef(r, ms)
            return doubleArrayOf(atan2(e[2], sqrt(e[0] * e[0] + e[1] * e[1])) / Sgp4.DEG, atan2(e[1], e[0]) / Sgp4.DEG)
        }
    }
}
