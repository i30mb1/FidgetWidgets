package n7.fidgetwidgets.liquid

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.abs
import androidx.compose.remote.creation.ceil
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.round
import androidx.compose.remote.creation.sign
import androidx.compose.remote.creation.sin
import n7.fidgetwidgets.engine.DocClock
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Water made of dots, drawn in two ways from the same idea — "everything below a surface that
 * is square to gravity":
 *  - into a bitmap from a [WaterSim] (classic variant: the app feeds it the tilt);
 *  - as a Remote Compose document (Android 16+: the launcher reads the accelerometer and
 *    animates by itself). The document has no memory, so it keeps the spring that makes water
 *    slosh but not the wave thrown up a wall.
 * Both work at any angle: on its side the water stands against the lower wall, upside down it
 * lies on the "ceiling".
 */
object LiquidScene {
    const val H = 260f
    const val MARGIN = 20f

    private const val COLOR_BG = 0xFF141416.toInt()
    private const val COLOR_LABEL = 0xFF8A8A93.toInt()

    /**
     * Pull along the screen (m/s²) below which the phone counts as lying flat and the water
     * settles as if the phone stood upright, and how fast the real tilt takes over above it.
     * Without this a phone on a table would throw the water around from the slightest lean.
     */
    const val LYING = 1.5f
    const val WAKE = 0.4f
    private const val G = 9.81f

    /** Gravity on the screen for a raw accelerometer reading: a vector of length about 1, y down. */
    fun gravity(ax: Float, ay: Float): FloatArray {
        val upright = ((maxOf(kotlin.math.abs(ax), kotlin.math.abs(ay)) - LYING) * WAKE).coerceIn(0f, 1f)
        return floatArrayOf(-ax * upright / G, (ay * upright + (1f - upright) * G) / G)
    }

    /** A colour of water; only the DENSE style shows it. */
    class Fill(val name: String, val base: Int)

    val FILLS = listOf(
        Fill("Белая", 0xFFB9B9BE.toInt()),
        Fill("Вода", 0xFF3D86EE.toInt()),
        Fill("Лава", 0xFFE2441C.toInt()),
        Fill("Кислота", 0xFF39C45A.toInt()),
    )

    /** SWIM: back and forth under the surface. FLOAT: bobs on it. DRIFT: back and forth, rising and sinking. */
    enum class Habit { SWIM, FLOAT, DRIFT }

    /** Sprites are drawn facing right. */
    class Pet(val name: String, val habit: Habit, val rows: List<String>) {
        val w get() = rows[0].length
        val h get() = rows.size
    }

    val PETS: List<Pet?> = listOf(
        null,
        Pet("Рыбка", Habit.SWIM, listOf("#...####.", "##.###.##", ".########", "##.######", "#...####.")),
        Pet("Уточка", Habit.FLOAT, listOf("....##..", "....####", "#...##..", "######..", ".####...")),
        Pet("Медуза", Habit.DRIFT, listOf(".###.", "#####", "#####", "#.#.#", "#.#.#", ".#.#.")),
    )
    val PET_NAMES = listOf("Никого", "Рыбка", "Уточка", "Медуза")

    /** What the user chose. */
    class Look(val style: MatterStyle, val base: Int, val pet: Pet?) {
        /** The CLEAN style keeps one red dot afloat when nobody lives in the water. */
        val buoy get() = pet == null && style == MatterStyle.CLEAN

        companion object {
            fun load(context: Context): Look {
                val settings = MatterSettings.liquid
                return Look(
                    MatterStyle.load(context),
                    FILLS[settings.fill(context).coerceIn(0, FILLS.lastIndex)].base,
                    PETS[settings.pet(context).coerceIn(0, PETS.lastIndex)],
                )
            }
        }
    }

    private fun jitter(col: Int, row: Int) = (col * 5 + row * 3) % 3

    // ---------------------------------------------------------------- classic: bitmap

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /** One frame of [sim] as it is now; [label] is a caption at the top. */
    fun render(width: Int, height: Int, sim: WaterSim, look: Look, label: String = ""): Bitmap {
        val style = look.style
        val pitch = style.pitch
        val cols = sim.cols
        val rows = sim.rows
        val t = sim.seconds
        sim.settle(style.fine)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = minOf(width, height) * 0.17f
        c.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), corner, corner, Path.Direction.CW)
        })
        c.drawColor(COLOR_BG)
        val w = cols * pitch + 2 * MARGIN
        val s = minOf(width / w, height / H)
        c.translate((width - s * w) / 2f, (height - s * H) / 2f)
        c.scale(s, s)
        c.translate(MARGIN, MARGIN)
        paint.style = Paint.Style.FILL
        fun centre(index: Int) = index * pitch + pitch / 2f

        val palette = style.palette(look.base)
        var buoy = -1
        var buoyMiss = Float.MAX_VALUE
        val buoyAt = sin(t * 0.5f) * 0.35f
        for (row in 0 until rows) for (col in 0 until cols) {
            val index = row * cols + col
            val depth = sim.depth[index]
            if (depth < 0f) continue
            val bucket = style.bucket(depth, jitter(col, row))
            paint.color = palette[bucket]
            c.drawCircle(centre(col), centre(row), style.radius(bucket), paint)
            if (depth < 1f) {
                val miss = kotlin.math.abs(sim.along[index] - buoyAt)
                if (miss < buoyMiss) { buoyMiss = miss; buoy = index }
            }
        }
        paint.color = style.accent
        if (look.buoy && buoy >= 0) c.drawCircle(centre(buoy % cols), centre(buoy / cols), style.full, paint)

        // An inhabitant only makes sense while the phone is more or less upright.
        val pet = look.pet
        if (pet != null && sim.downY > 0.75f) {
            fun top(col: Int): Int {
                val x = col.coerceIn(0, cols - 1)
                for (row in 0 until rows) if (sim.depth[row * cols + x] >= 0f) return row
                return rows
            }
            val mid = (cols - 1) / 2f
            val phase = (t * 0.18f) % 2f
            val mirrored = pet.habit != Habit.FLOAT && phase < 1f
            val px = if (pet.habit == Habit.FLOAT) (mid - pet.w / 2f + 3f * sin(t * 0.5f)).roundToInt()
            else (kotlin.math.abs(phase - 1f) * (cols - pet.w - 2) + 1f).roundToInt()
            val under = top(px + pet.w / 2)
            val y = when (pet.habit) {
                Habit.FLOAT -> under - pet.h + 1
                Habit.SWIM -> (under + (rows - pet.h - under) * 0.5f).roundToInt()
                Habit.DRIFT -> (under + 2f + (rows - pet.h - 3 - under) * (0.5f + 0.5f * sin(t * 0.6f))).roundToInt()
            }
            pet.rows.forEachIndexed { ry, line ->
                for (cx in 0 until pet.w) {
                    if (line[if (mirrored) pet.w - 1 - cx else cx] != '#') continue
                    if (y + ry in 0 until rows && px + cx in 0 until cols) c.drawCircle(centre(px + cx), centre(y + ry), style.full, paint)
                }
            }
        }
        if (label.isNotEmpty()) {
            paint.color = COLOR_LABEL
            paint.typeface = labelFace
            paint.textSize = 11.5f
            c.drawText(label, 2f, 9f, paint)
        }
        return bmp
    }

    /** A still picture: water caught leaning a little. */
    fun picture(width: Int, height: Int, cols: Int, look: Look, label: String = ""): Bitmap {
        val sim = WaterSim(cols, look.style.rows)
        repeat(40) { sim.step(0.18f, 0.98f, 1f / 30f) }
        return render(width, height, sim, look, label)
    }

    // ---------------------------------------------------------------- Android 16+: document

    /**
     * The scene as a document. Water is drawn twice: as columns of dots hanging from the surface
     * (right while gravity is mostly along the height) and as rows (right while it is mostly
     * along the width); only the fitting set is shown, and each is mirrored when gravity points
     * the other way. At 45 degrees both describe the same picture, so the switch is not seen.
     */
    fun document(profile: Profile, cols: Int, look: Look): ByteArray {
        val style = look.style
        val pitch = style.pitch
        val rows = style.rows
        val fine = style.fine
        val w = cols * pitch + 2 * MARGIN
        val midC = (cols - 1) / 2f
        val midR = (rows - 1) / 2f
        // The surface passes this far from the centre, so that slightly less than half is water.
        val shift = (0.5f - WaterSim.FILL) * rows
        val shiftWide = (0.5f - WaterSim.FILL) * cols
        val palette = style.palette(look.base)
        fun centre(index: Int) = index * pitch + pitch / 2f
        val doc = RemoteComposeContextAndroid(w.toInt(), H.toInt(), "Water", profile) {
            root {
                box(
                    RecordingModifier()
                        .fillMaxSize()
                        .clip(RoundedRectShape(44f, 44f, 44f, 44f))
                        .background(COLOR_BG)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val cw = ComponentWidth()
                        val ch = ComponentHeight()
                        val s = min(cw / w, ch / H)
                        translate(((cw - s * w) / 2f).toFloat(), ((ch - s * H) / 2f).toFloat())
                        scale(s.toFloat(), s.toFloat())
                        translate(MARGIN, MARGIN)

                        // The clock starts again from 0 every hour. Nothing here remembers a moment, so it is
                        // enough that every wave makes a whole number of turns in an hour: then the jump is not seen.
                        val t = DocClock.clock(this@RemoteComposeContextAndroid)
                        fun rate(perSecond: Float, turn: Float = 6.2831855f): Float = maxOf(1f, Math.round(perSecond * DocClock.hour / turn).toFloat()) * turn / DocClock.hour
                        val ax = rf(RemoteContext.FLOAT_ACCELERATION_X)
                        val ay = rf(RemoteContext.FLOAT_ACCELERATION_Y)
                        // Gravity on the screen (see [gravity]); each value is stored on its own
                        // because one expression has a length limit.
                        val upright = rf(clamp(0f, 1f, (max(abs(ax), abs(ay)) - LYING) * WAKE).toFloat())
                        val gx = rf((ax * upright * -1f).toFloat())
                        val gy = rf((ay * upright + (upright * -1f + 1f) * G).toFloat())
                        // The surface follows gravity on a spring: that is the slosh.
                        val sx = rf(floatExpression(gx.toArray(), spring(WaterSim.STIFF, WaterSim.DAMP, 0.0005f, 0)))
                        val sy = rf(floatExpression(gy.toArray(), spring(WaterSim.STIFF, WaterSim.DAMP, 0.0005f, 0)))
                        // 1 while gravity is mostly along the height, 0 while mostly along the width.
                        val tall = rf(clamp(0f, 1f, (abs(sy) - abs(sx)) * 1000f + 0.5f).toFloat())
                        val wide = rf((tall * -1f + 1f).toFloat())
                        // How much the surface climbs per cell, in each of the two views.
                        val leanTall = rf(clamp(-1.05f, 1.05f, sx / max(abs(sy), 0.3f)).toFloat())
                        val leanWide = rf(clamp(-1.05f, 1.05f, sy / max(abs(sx), 0.3f)).toFloat())
                        fun swell(place: Int): RFloat = sin(t * rate(1.9f) + place * 0.6f / fine) * (WaterSim.SWELL * fine)

                        /** One strip of dots, brightest first; dots of one colour are drawn together. */
                        fun strip(length: Int, seed: Int, at: (Int) -> Pair<Float, Float>) {
                            for (bucket in 0 until style.buckets) {
                                var started = false
                                for (k in 0 until length) {
                                    if (style.bucket(k / fine, jitter(seed, k)) != bucket) continue
                                    if (!started) {
                                        painter.setColor(palette[bucket]).commit()
                                        started = true
                                    }
                                    val (x, y) = at(k)
                                    drawCircle(x, y, style.radius(bucket))
                                }
                            }
                        }

                        // ---- gravity along the height: columns
                        save()
                        scale(tall.toFloat(), tall.toFloat())
                        // Mirrored when gravity points up, so "down" in the drawing stays the real down.
                        scale(1f, sign(sy + 0.0003f).toFloat(), 0f, rows * pitch / 2f)
                        fun surfaceTall(x: RFloat): RFloat = (x - midC) * leanTall * -1f + (midR + shift)
                        for (col in 0 until cols) {
                            val first = ceil(leanTall * -(col - midC) + swell(col) + (midR + shift))
                            save()
                            clipRect(col * pitch, 0f, (col + 1) * pitch, rows * pitch)
                            translate(0f, (first * pitch).toFloat())
                            strip(rows, col) { k -> centre(col) to centre(k) }
                            restore()
                        }
                        painter.setColor(style.accent).commit()
                        look.pet?.let { pet ->
                            val phase = rf(((t * rate(0.18f, 2f)) % 2f).toFloat())
                            val px: RFloat = if (pet.habit == Habit.FLOAT) rf(round(sin(t * rate(0.5f)) * 3f + (midC - pet.w / 2f)).toFloat())
                            else rf(round(abs(phase - 1f) * (cols - pet.w - 2f) + 1f).toFloat())
                            val under = rf(surfaceTall(px + pet.w / 2f).toFloat())
                            val room = under * -1f + (rows - pet.h).toFloat()
                            val top = when (pet.habit) {
                                Habit.FLOAT -> ceil(under) + (1f - pet.h)
                                Habit.SWIM -> round(under + room * 0.5f)
                                Habit.DRIFT -> round(under + 2f + (room - 3f) * (sin(t * rate(0.6f)) * 0.5f + 0.5f))
                            }
                            save()
                            translate((px * pitch).toFloat(), (top * pitch).toFloat())
                            // Swimmers turn around at the walls: mirror the sprite while moving left.
                            if (pet.habit != Habit.FLOAT) scale(sign(phase - 1f).toFloat(), 1f, pet.w * pitch / 2f, 0f)
                            pet.rows.forEachIndexed { ry, row ->
                                row.forEachIndexed { cx, cell -> if (cell == '#') drawCircle(centre(cx), centre(ry), style.full) }
                            }
                            restore()
                        }
                        if (look.buoy) {
                            val px = rf(round(sin(t * rate(0.5f)) * (cols * 0.22f) + midC).toFloat())
                            val top = ceil(surfaceTall(px))
                            save()
                            translate((px * pitch).toFloat(), (top * pitch).toFloat())
                            drawCircle(centre(0), centre(0), style.full)
                            restore()
                        }
                        restore()

                        // ---- gravity along the width: rows
                        save()
                        scale(wide.toFloat(), wide.toFloat())
                        scale(sign(sx + 0.0003f).toFloat(), 1f, cols * pitch / 2f, 0f)
                        for (row in 0 until rows) {
                            val first = ceil(leanWide * -(row - midR) + swell(row) + (midC + shiftWide))
                            save()
                            clipRect(0f, row * pitch, cols * pitch, (row + 1) * pitch)
                            translate((first * pitch).toFloat(), 0f)
                            strip(cols, row) { k -> centre(k) to centre(row) }
                            restore()
                        }
                        restore()
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}
