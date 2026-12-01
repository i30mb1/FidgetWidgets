package n7.fidgetwidgets.sand

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import n7.fidgetwidgets.liquid.LiquidScene
import n7.fidgetwidgets.liquid.MatterSettings
import n7.fidgetwidgets.liquid.MatterStyle

/**
 * How sand looks: the grains of a [SandGrid] on the same dot grid and in the same styles as the
 * water. Each grain keeps its colour while it moves, so the picture changes only where sand
 * actually falls.
 */
object SandScene {
    private const val H = LiquidScene.H
    private const val MARGIN = LiquidScene.MARGIN
    private const val COLOR_BG = 0xFF141416.toInt()
    private const val COLOR_LABEL = 0xFF8A8A93.toInt()

    /** Grains of sand made per second, in cells of the 10-unit grid; finer grids step faster. */
    const val STEPS_PER_SECOND = 40f

    /** A colour of sand; only the DENSE style shows it. */
    class Fill(val name: String, val base: Int)

    val FILLS = listOf(
        Fill("Песок", 0xFFD4A04C.toInt()),
        Fill("Белый", 0xFFC4C4CA.toInt()),
        Fill("Марс", 0xFFC8553A.toInt()),
        Fill("Чёрный", 0xFF5C5C64.toInt()),
    )

    class Look(val style: MatterStyle, val base: Int) {
        /** Grids made for one look do not fit another. */
        val key get() = "$style/$base"

        companion object {
            fun load(context: Context): Look {
                val fill = MatterSettings.sand.fill(context).coerceIn(0, FILLS.lastIndex)
                return Look(MatterStyle.load(context), FILLS[fill].base)
            }
        }
    }

    fun newGrid(cols: Int, look: Look) = SandGrid(cols, look.style.rows)

    /** Steps the sand should make in [seconds]. */
    fun steps(seconds: Float, look: Look): Int = (seconds * STEPS_PER_SECOND * look.style.fine).toInt().coerceIn(0, 6)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /** Colour bucket of a grain of tone [tone] (0..3). Fixed for the grain's whole life. */
    private fun bucket(style: MatterStyle, tone: Int, onTop: Boolean): Int = when (style) {
        // Black and white: mostly light grains with a speckle of darker ones.
        MatterStyle.CLEAN -> intArrayOf(0, 1, 1, 2)[tone]
        MatterStyle.DENSE -> intArrayOf(1, 2, 2, 3)[tone]
        // Outline: the grains lying on top are bright, the body is a faint small dot.
        MatterStyle.LINE -> if (onTop) 0 else 2
    }

    /**
     * Draws the grains into [c], already scaled to design units with the origin at the card's
     * corner. [gx], [gy] is gravity on the screen: it tells which grains lie on top.
     */
    fun draw(c: Canvas, grid: SandGrid, look: Look, gx: Float, gy: Float, guest: SandGuest? = null) {
        val style = look.style
        val pitch = style.pitch
        val w = grid.cols * pitch + 2 * MARGIN
        c.save()
        c.translate(MARGIN, MARGIN)
        paint.style = Paint.Style.FILL
        val palette = style.palette(look.base)
        for (row in 0 until grid.rows) for (col in 0 until grid.cols) {
            val value = grid.cells[row * grid.cols + col]
            if (value == 0) continue
            val x = col * pitch + pitch / 2f
            val y = row * pitch + pitch / 2f
            // the odd grain: ultraviolet in every style, Glitch's treasure (the owner, 01.12.2026; SandTreasure)
            if (value == SandGrid.MARK) {
                paint.color = n7.fidgetwidgets.ui.Ds.ACCENT
                c.drawCircle(x, y, style.full, paint)
                continue
            }
            val tone = (value - 1).coerceIn(0, SandGrid.TONES - 1)
            val onTop = style == MatterStyle.LINE && grid.exposed(col, row, gx, gy)
            val bucket = bucket(style, tone, onTop)
            paint.color = palette[bucket]
            c.drawCircle(x, y, style.radius(bucket), paint)
        }
        guest?.draw(c, grid, style) { value -> grainColor(look, value) }
        c.restore()
        check(w > 0f)
    }

    /** The colour of a grain of [value] lying loose (a thrown one). */
    fun grainColor(look: Look, value: Int): Int {
        val tone = (value - 1).coerceIn(0, SandGrid.TONES - 1)
        return look.style.palette(look.base)[bucket(look.style, tone, true)]
    }

    /** The card size in design units for a grid of [cols] columns. */
    fun width(cols: Int, look: Look) = cols * look.style.pitch + 2 * MARGIN

    /** One frame as a bitmap, for the classic widget. */
    fun render(width: Int, height: Int, grid: SandGrid, look: Look, gx: Float, gy: Float, label: String = "", guest: SandGuest? = null): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val corner = minOf(width, height) * 0.17f
        c.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), corner, corner, Path.Direction.CW)
        })
        c.drawColor(COLOR_BG)
        val w = width(grid.cols, look)
        val s = minOf(width / w, height / H)
        c.translate((width - s * w) / 2f, (height - s * H) / 2f)
        c.scale(s, s)
        draw(c, grid, look, gx, gy, guest)
        if (label.isNotEmpty()) {
            paint.color = COLOR_LABEL
            paint.typeface = labelFace
            paint.textSize = 11.5f
            c.drawText(label, MARGIN + 2f, MARGIN - 6f, paint)
        }
        return bmp
    }

    /** A still picture: the sand at rest at the bottom. */
    fun picture(width: Int, height: Int, cols: Int, look: Look, label: String = ""): Bitmap =
        render(width, height, newGrid(cols, look), look, 0f, 1f, label)
}
